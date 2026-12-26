package me.better.darkcore.rtp.service;

import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** FIFO per chunk request. Retries join the tail, and warmups hold no permits. */
final class RtpLoadQueue<T> {
   private final ArrayDeque<Job<T>> pending = new ArrayDeque<>();
   private final int limit;
   private int active;
   private boolean closed;

   private record Job<T>(Object owner, Supplier<CompletableFuture<T>> load, CompletableFuture<T> result) {}

   RtpLoadQueue(int limit) { this.limit = Math.max(1, limit); }

   synchronized CompletableFuture<T> submit(Object owner, Supplier<CompletableFuture<T>> load) {
      var result = new CompletableFuture<T>();
      if (closed) result.cancel(false);
      else pending.addLast(new Job<>(owner, load, result));
      return result;
   }

   synchronized int ahead() { return Math.max(0, pending.size() + active - limit + 1); }

   synchronized void cancel(Object owner) {
      pending.removeIf(job -> job.owner == owner);
   }

   synchronized void close() {
      closed = true;
      pending.clear();
   }

   // Cap starts per tick even if all chunks are already in memory.
   void tick() {
      for (int i = 0; i < limit; i++) {
         Job<T> job;
         synchronized (this) {
            if (closed || active >= limit || pending.isEmpty()) return;
            job = pending.removeFirst();
            active++;
         }
         try {
            job.load.get().copy().orTimeout(30, TimeUnit.SECONDS)
               .whenComplete((value, error) -> complete(job, value, error));
         } catch (RuntimeException error) {
            complete(job, null, error);
         }
      }
   }

   private void complete(Job<T> job, T value, Throwable error) {
      synchronized (this) {
         active--;
         if (closed) return;
      }
      if (error == null) job.result.complete(value);
      else job.result.completeExceptionally(error);
   }
}
