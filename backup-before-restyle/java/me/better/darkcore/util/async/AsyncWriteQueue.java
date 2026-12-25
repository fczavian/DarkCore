package me.better.darkcore.util.async;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

public class AsyncWriteQueue {
   private final JavaPlugin plugin;
   private final String name;
   private final BlockingQueue<AsyncWriteQueue.QueuedWrite> writeQueue;
   private final ExecutorService executor;
   private final AtomicBoolean shutdown = new AtomicBoolean(false);
   private final AtomicLong totalWritesEnqueued = new AtomicLong();
   private final AtomicLong totalWritesCompleted = new AtomicLong();

   public AsyncWriteQueue(JavaPlugin plugin, String name) {
      this.plugin = plugin;
      this.name = name;
      this.writeQueue = new LinkedBlockingQueue<>();
      this.executor = Executors.newSingleThreadExecutor(r -> {
         Thread t = new Thread(r, name + "-Write-Thread");
         t.setDaemon(true);
         t.setUncaughtExceptionHandler((thread, ex) -> plugin.getLogger().log(Level.SEVERE, "[" + name + "] Uncaught exception in write thread", ex));
         return t;
      });
      this.executor.execute(this::writeWorkerLoop);
   }

   private void writeWorkerLoop() {
      while (!this.shutdown.get()) {
         try {
            AsyncWriteQueue.QueuedWrite work = this.writeQueue.poll(100L, TimeUnit.MILLISECONDS);
            if (work != null) {
               try {
                  work.execute();
               } catch (Exception var7) {
                  this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] Write '" + work.label + "' failed", (Throwable)var7);
               } finally {
                  this.totalWritesCompleted.incrementAndGet();
               }
            }
         } catch (InterruptedException var9) {
            Thread.currentThread().interrupt();
         }
      }

      this.drainRemaining();
   }

   private void drainRemaining() {
      AsyncWriteQueue.QueuedWrite remaining;
      while ((remaining = this.writeQueue.poll()) != null) {
         try {
            remaining.execute();
         } catch (Exception var6) {
            this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] Shutdown drain: write '" + remaining.label + "' failed", (Throwable)var6);
         } finally {
            this.totalWritesCompleted.incrementAndGet();
         }
      }
   }

   public void enqueue(String label, Runnable task) {
      if (this.shutdown.get()) {
         this.plugin.getLogger().warning("[" + this.name + "] Attempted to enqueue '" + label + "' after shutdown");
      } else {
         this.writeQueue.offer(new AsyncWriteQueue.QueuedWrite(label, task));
         this.totalWritesEnqueued.incrementAndGet();
      }
   }

   public void enqueueWithFallback(String label, Runnable task, Runnable onFailure) {
      this.enqueue(label, () -> {
         try {
            task.run();
         } catch (Exception var7) {
            this.plugin.getLogger().log(Level.WARNING, "[" + this.name + "] Write '" + label + "' failed, running fallback", (Throwable)var7);

            try {
               onFailure.run();
            } catch (Exception var6) {
               this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] Fallback also failed", (Throwable)var6);
            }
         }
      });
   }

   public boolean awaitCompletion(int timeoutSeconds) {
      long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;

      while (this.totalWritesCompleted.get() < this.totalWritesEnqueued.get()) {
         if (System.currentTimeMillis() > deadline) {
            this.plugin
               .getLogger()
               .warning(
                  "["
                     + this.name
                     + "] Write queue shutdown timeout: "
                     + (this.totalWritesEnqueued.get() - this.totalWritesCompleted.get())
                     + " writes not completed"
               );
            return false;
         }

         try {
            Thread.sleep(50L);
         } catch (InterruptedException var5) {
            Thread.currentThread().interrupt();
            return false;
         }
      }

      this.plugin.getLogger().info("[" + this.name + "] All " + this.totalWritesCompleted + " writes completed");
      return true;
   }

   public void shutdown() {
      if (!this.shutdown.getAndSet(true)) {
         this.plugin
            .getLogger()
            .info("[" + this.name + "] Shutting down: " + this.totalWritesEnqueued + " enqueued, " + this.totalWritesCompleted + " completed");
         boolean completed = this.awaitCompletion(60);
         this.executor.shutdown();

         try {
            if (!this.executor.awaitTermination(5L, TimeUnit.SECONDS)) {
               this.plugin.getLogger().warning("[" + this.name + "] Executor didn't terminate; forcing shutdown");
               this.executor.shutdownNow();
            }
         } catch (InterruptedException var3) {
            this.executor.shutdownNow();
            Thread.currentThread().interrupt();
         }

         if (!completed) {
            this.plugin.getLogger().severe("[" + this.name + "] WARNING: Some writes may not have completed!");
         }
      }
   }

   public boolean isRunning() {
      return !this.shutdown.get();
   }

   public long getPendingWrites() {
      return this.totalWritesEnqueued.get() - this.totalWritesCompleted.get();
   }

   public long getStats() {
      return this.totalWritesCompleted.get();
   }

   private static class QueuedWrite {
      final String label;
      final Runnable task;

      QueuedWrite(String label, Runnable task) {
         this.label = label;
         this.task = task;
      }

      void execute() {
         this.task.run();
      }
   }
}
