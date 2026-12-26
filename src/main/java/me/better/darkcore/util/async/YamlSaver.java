package me.better.darkcore.util.async;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.logging.Level;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class YamlSaver {
   private static final long DEBOUNCE_TICKS = 10L;
   private final JavaPlugin plugin;
   private final String name;
   private final File file;
   private final Supplier<YamlConfiguration> yaml;
   private final Runnable beforeSave;
   private final ExecutorService io;
   private final AtomicBoolean pending = new AtomicBoolean(false);
   private volatile ScheduledTask scheduled;
   private volatile boolean closed;

   public YamlSaver(JavaPlugin plugin, String name, File file, Supplier<YamlConfiguration> yaml) {
      this(plugin, name, file, yaml, null);
   }

   public YamlSaver(JavaPlugin plugin, String name, File file, Supplier<YamlConfiguration> yaml, Runnable beforeSave) {
      this.plugin = plugin;
      this.name = name;
      this.file = file;
      this.yaml = yaml;
      this.beforeSave = beforeSave;
      this.io = Executors.newSingleThreadExecutor(r -> {
         Thread t = new Thread(r, "DarkCore-" + name + "-Saver");
         t.setDaemon(true);
         return t;
      });
   }

   public void requestSave() {
      if (!this.closed) {
         if (this.pending.compareAndSet(false, true)) {
            if (this.plugin.isEnabled()) {
               try {
                  this.scheduled = FoliaTasks.globalLater(this.plugin, this::flushFromMainThread, 10L);
                  return;
               } catch (IllegalArgumentException | IllegalStateException var2) {
               }
            }

            this.saveNow();
         }
      }
   }

   private synchronized void flushFromMainThread() {
      this.scheduled = null;
      if (this.pending.getAndSet(false)) {
         String data = this.serialize();
         if (data != null) {
            this.io.execute(() -> this.write(data));
         }
      }
   }

   /** Ordered with normal saves. Nothing may pay out until this snapshot was written. */
   public synchronized java.util.concurrent.CompletableFuture<Boolean> checkpoint() {
      String data = closed ? null : serialize();
      if (data == null) return java.util.concurrent.CompletableFuture.completedFuture(false);
      return java.util.concurrent.CompletableFuture.supplyAsync(() -> write(data), io);
   }

   public synchronized void saveNow() {
      this.pending.set(false);
      String data = this.serialize();
      if (data != null) {
         try {
            this.io.submit(() -> this.write(data)).get(10L, TimeUnit.SECONDS);
         } catch (Exception var3) {
            this.write(data);
         }
      }
   }

   public void shutdown() {
      if (!this.closed) {
         ScheduledTask task = this.scheduled;
         if (task != null) {
            task.cancel();
            this.scheduled = null;
         }

         if (this.pending.get()) {
            this.saveNow();
         }

         this.closed = true;
         this.io.shutdown();

         try {
            if (!this.io.awaitTermination(10L, TimeUnit.SECONDS)) {
               this.plugin.getLogger().warning("[" + this.name + "] save thread did not finish in time");
            }
         } catch (InterruptedException var3) {
            Thread.currentThread().interrupt();
         }
      }
   }

   private String serialize() {
      return DarkGuards.serialize(this.beforeSave, this.yaml, this.name);
   }

   private boolean write(String data) {
      try {
         File parent = this.file.getParentFile();
         if (parent != null && !parent.exists()) {
            parent.mkdirs();
         }

         File tmp = new File(parent, this.file.getName() + ".tmp");
         Files.writeString(tmp.toPath(), data, StandardCharsets.UTF_8);

         try {
            Files.move(tmp.toPath(), this.file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException var5) {
            Files.move(tmp.toPath(), this.file.toPath(), StandardCopyOption.REPLACE_EXISTING);
         }
         return true;
      } catch (IOException var6) {
         this.plugin.getLogger().log(Level.SEVERE, "[" + this.name + "] failed to save " + this.file.getName(), (Throwable)var6);
         return false;
      }
   }
}
