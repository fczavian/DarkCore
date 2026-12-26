package me.better.darkcore.rtp.service;
import java.util.*;
import java.util.concurrent.*;

class RtpLoadChecks {
   public static void main(String[] args) {
      var q = new RtpLoadQueue<Integer>(6);
      var started = new ArrayList<Integer>();
      var loads = new ArrayList<CompletableFuture<Integer>>();
      var done = new ArrayList<CompletableFuture<Integer>>();
      for (int i=0; i<500; i++) {
         int n = i;
         loads.add(new CompletableFuture<>());
         done.add(q.submit(new Object(), () -> { started.add(n); return loads.get(n); }));
      }
      q.tick();
      q.tick();
      assert started.size() == 6;
      for (int i=0; i<500; i++) {
         assert started.get(i) == i;
         loads.get(i).complete(i);
         assert done.get(i).join() == i;
         q.tick();
         assert started.size() == Math.min(i + 7, 500);
      }
      var quit = new Object();
      q.submit(quit, () -> { throw new AssertionError(); });
      q.cancel(quit);
      for (int i=0;i<6;i++) q.submit(new Object(), () -> { throw new IllegalStateException(); });
      var next = q.submit(new Object(), () -> CompletableFuture.completedFuture(42));
      q.tick();
      assert !next.isDone();
      q.tick();
      assert next.join()==42;
      q.close();
      assert q.submit(quit, () -> null).isCancelled();
      System.out.println("500 FIFO loads, concurrency, disconnect, errors and shutdown passed");
   }
}
