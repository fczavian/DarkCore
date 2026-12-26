package me.better.darkcore.util.async;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

public abstract class OptimizedStorage {
   private static final int MAX_BATCH = 500;
   private static final long SYNC_WAIT_SECONDS = 10L;
   private static final long SHUTDOWN_WAIT_SECONDS = 30L;
   protected final JavaPlugin plugin;
   protected final File databaseFile;
   private final String name;
   protected Connection readConnection;
   private Connection writeConnection;
   private final LinkedBlockingQueue<OptimizedStorage.PendingWrite> queue = new LinkedBlockingQueue<>();
   private final AtomicLong enqueued = new AtomicLong();
   private final AtomicLong completed = new AtomicLong();
   private volatile boolean running;
   private volatile Thread writerThread;
   private final Object inlineLock = new Object();
   private static final OptimizedStorage.PendingWrite POISON = new OptimizedStorage.PendingWrite("<stop>", null, null);

   public OptimizedStorage(JavaPlugin plugin, File databaseFile, String writeQueueName) {
      this.plugin = plugin;
      this.databaseFile = databaseFile;
      this.name = writeQueueName;
   }

   public synchronized void connect() {
      if (!this.running) {
         try {
            Class.forName("org.sqlite.JDBC");
            File parent = this.databaseFile.getParentFile();
            if (parent != null && !parent.exists()) {
               parent.mkdirs();
            }

            String url = "jdbc:sqlite:" + this.databaseFile.getAbsolutePath();
            this.writeConnection = DriverManager.getConnection(url);
            applyPragmas(this.writeConnection, true);
            this.readConnection = DriverManager.getConnection(url);
            applyPragmas(this.readConnection, false);
            this.createTables();
         } catch (SQLException | ClassNotFoundException var3) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to connect to database: " + this.databaseFile.getName(), (Throwable)var3);
            return;
         }

         this.running = true;
         Thread thread = new Thread(this::writerLoop, "DarkCore-" + this.name + "-Writer");
         thread.setDaemon(true);
         thread.setUncaughtExceptionHandler((t, ex) -> this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] writer thread crashed", ex));
         this.writerThread = thread;
         thread.start();
         this.plugin.getLogger().info("Storage connected: " + this.databaseFile.getName());
      }
   }

   private static void applyPragmas(Connection connection, boolean writer) throws SQLException {
      try (Statement st = connection.createStatement()) {
         st.execute("PRAGMA busy_timeout = 10000");
         if (writer) {
            st.execute("PRAGMA journal_mode = WAL");
         }

         st.execute("PRAGMA synchronous = NORMAL");
         st.execute("PRAGMA temp_store = MEMORY");
         st.execute("PRAGMA cache_size = -8000");
      }
   }

   protected abstract void createTables() throws SQLException;

   public void disconnect() {
      Thread thread = this.writerThread;
      if (this.running && thread != null) {
         this.running = false;
         this.queue.offer(POISON);

         try {
            thread.join(TimeUnit.SECONDS.toMillis(30L));
         } catch (InterruptedException var7) {
            Thread.currentThread().interrupt();
         }

         if (thread.isAlive()) {
            this.plugin.getLogger().severe("[" + this.name + "] writer did not finish within 30s -- " + this.getPendingWrites() + " write(s) may be lost.");
         }
      }

      boolean writerDone = thread == null || !thread.isAlive();
      this.writerThread = null;

      OptimizedStorage.PendingWrite leftover;
      while (writerDone && this.writeConnection != null && (leftover = this.queue.poll()) != null) {
         if (leftover != POISON) {
            this.runInline(leftover.label(), leftover.op());
            leftover.future().complete(null);
            this.completed.incrementAndGet();
         }
      }

      if (this.writeConnection != null && writerDone) {
         this.closeQuietly(this.writeConnection);
         this.writeConnection = null;
      }

      synchronized (this) {
         this.closeQuietly(this.readConnection);
      }

      this.plugin.getLogger().info("Storage disconnected: " + this.databaseFile.getName() + " (" + this.completed.get() + " writes this session)");
   }

   private void closeQuietly(Connection connection) {
      if (connection != null) {
         try {
            connection.close();
         } catch (SQLException var3) {
            this.plugin.getLogger().log(Level.WARNING, "[" + this.name + "] error closing connection", (Throwable)var3);
         }
      }
   }

   protected void asyncWrite(String label, OptimizedStorage.WriteOperation writeOp) {
      this.submit(label, writeOp);
   }

   protected CompletableFuture<Void> transaction(String label, WriteOperation operation) {
      if (!running || Thread.currentThread() == writerThread) {
         return CompletableFuture.failedFuture(new IllegalStateException("Writer unavailable: " + label));
      }
      var result = submit(label, connection -> {
         if (connection.getAutoCommit()) throw new SQLException("Transaction required");
         operation.execute(connection);
      });
      return result != null ? result : CompletableFuture.failedFuture(new IllegalStateException("Storage unavailable: " + label));
   }

   /** A timeout is indeterminate, never a successful payment or a reason to retry. */
   protected void confirmedWrite(String label, WriteOperation operation) {
      try {
         transaction(label, operation).get(10, TimeUnit.SECONDS);
      } catch (InterruptedException ex) {
         Thread.currentThread().interrupt();
         throw new IllegalStateException("Check interrupted transaction: " + label, ex);
      } catch (ExecutionException | TimeoutException ex) {
         throw new IllegalStateException("Check transaction: " + label, ex);
      }
   }

   protected void syncWrite(String label, OptimizedStorage.WriteOperation writeOp) {
      if (Thread.currentThread() == this.writerThread) {
         this.runInline(label, writeOp);
      } else {
         CompletableFuture<Void> future = this.submit(label, writeOp);
         if (future != null) {
            try {
               future.get(10L, TimeUnit.SECONDS);
            } catch (TimeoutException var5) {
               this.plugin
                  .getLogger()
                  .warning("[" + this.name + "] '" + label + "' still queued after 10s; continuing without waiting (it will still be saved).");
            } catch (InterruptedException var6) {
               Thread.currentThread().interrupt();
            } catch (ExecutionException var7) {
               throw new RuntimeException("Critical write failed: " + label, var7.getCause());
            }
         }
      }
   }

   protected void asyncWriteWithFallback(String label, OptimizedStorage.WriteOperation writeOp, Runnable onFailure) {
      CompletableFuture<Void> future = this.submit(label, writeOp);
      if (future != null) {
         future.whenComplete((ok, ex) -> {
            if (ex != null) {
               try {
                  onFailure.run();
               } catch (Exception var6) {
                  this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] fallback for '" + label + "' failed", (Throwable)var6);
               }
            }
         });
      }
   }

   private CompletableFuture<Void> submit(String label, OptimizedStorage.WriteOperation writeOp) {
      Thread writer = this.writerThread;
      if (writer != null && writer.isAlive()) {
         CompletableFuture<Void> future = new CompletableFuture<>();
         this.enqueued.incrementAndGet();
         this.queue.offer(new OptimizedStorage.PendingWrite(label, writeOp, future));
         return future;
      } else if (this.writeConnection != null) {
         this.runInline(label, writeOp);
         return CompletableFuture.completedFuture(null);
      } else {
         this.plugin.getLogger().warning("[" + this.name + "] write '" + label + "' ignored: storage is not connected");
         return null;
      }
   }

   private void runInline(String label, OptimizedStorage.WriteOperation writeOp) {
      try {
         if (Thread.currentThread() == this.writerThread) {
            writeOp.execute(this.writeConnection);
         } else {
            synchronized (this.inlineLock) {
               writeOp.execute(this.writeConnection);
            }
         }
      } catch (SQLException var6) {
         this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] write failed: " + label, (Throwable)var6);
      }
   }

   private void writerLoop() {
      List<OptimizedStorage.PendingWrite> batch = new ArrayList<>(500);
      boolean stop = false;

      while (!stop) {
         try {
            OptimizedStorage.PendingWrite first = this.queue.take();
            if (first == POISON) {
               stop = true;
            } else {
               batch.add(first);
            }

            OptimizedStorage.PendingWrite next;
            while (batch.size() < 500 && (next = this.queue.poll()) != null) {
               if (next == POISON) {
                  stop = true;
               } else {
                  batch.add(next);
               }
            }

            if (!batch.isEmpty()) {
               this.commitBatch(batch);
               batch.clear();
            }

            if (stop) {
               while ((next = this.queue.poll()) != null) {
                  if (next != POISON) {
                     batch.add(next);
                  }

                  if (batch.size() >= 500) {
                     this.commitBatch(batch);
                     batch.clear();
                  }
               }

               if (!batch.isEmpty()) {
                  this.commitBatch(batch);
                  batch.clear();
               }
            }
         } catch (InterruptedException var5) {
         }
      }
   }

   private void commitBatch(List<OptimizedStorage.PendingWrite> batch) {
      Connection conn = this.writeConnection;
      List<Throwable> failures = new ArrayList<>(batch.size());
      boolean transactional = true;

      try {
         conn.setAutoCommit(false);
      } catch (SQLException var25) {
         transactional = false;
      }

      for (OptimizedStorage.PendingWrite write : batch) {
         Throwable failure = null;
         Savepoint savepoint = null;

         try {
            if (transactional) {
               savepoint = conn.setSavepoint();
            }

            write.op.execute(conn);
            if (savepoint != null) {
               conn.releaseSavepoint(savepoint);
            }
         } catch (Throwable var28) {
            failure = var28;
            if (savepoint != null) {
               try {
                  conn.rollback(savepoint);
               } catch (SQLException var24) {
               }
            }

            this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] write failed: " + write.label, var28);
         }

         failures.add(failure);
      }

      if (transactional) {
         try {
            conn.commit();
         } catch (SQLException var26) {
            SQLException e = var26;
            this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] commit of " + batch.size() + " write(s) failed", (Throwable)var26);

            try {
               conn.rollback();
            } catch (SQLException var23) {
            }

            for (int i = 0; i < failures.size(); i++) {
               if (failures.get(i) == null) {
                  failures.set(i, e);
               }
            }
         } finally {
            try {
               conn.setAutoCommit(true);
            } catch (SQLException var22) {
            }
         }
      }

      for (int ix = 0; ix < batch.size(); ix++) {
         OptimizedStorage.PendingWrite write = batch.get(ix);
         Throwable failure = failures.get(ix);
         if (failure == null) {
            write.future.complete(null);
         } else {
            write.future.completeExceptionally(failure);
         }

         this.completed.incrementAndGet();
      }
   }

   public long getPendingWrites() {
      return this.enqueued.get() - this.completed.get();
   }

   private record PendingWrite(String label, OptimizedStorage.WriteOperation op, CompletableFuture<Void> future) {
   }

   @FunctionalInterface
   protected interface WriteOperation {
      void execute(Connection var1) throws SQLException;
   }
}
