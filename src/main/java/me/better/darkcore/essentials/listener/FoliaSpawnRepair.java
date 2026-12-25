package me.better.darkcore.essentials.listener;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

public final class FoliaSpawnRepair implements Listener {
   private static final Map<EssentialsModule, FoliaSpawnRepair> INSTALLED = new IdentityHashMap<>();
   private final Plugin plugin;
   private final BooleanSupplier enabled;
   private final Supplier<Location> spawn;
   private final Map<UUID, FoliaSpawnRepair.Pending> pending = new ConcurrentHashMap<>();

   public FoliaSpawnRepair(Plugin var1, BooleanSupplier var2, Supplier<Location> var3) {
      this.plugin = var1;
      this.enabled = var2;
      this.spawn = var3;
   }

   public static synchronized void install(EssentialsModule var0) {
      uninstall(var0);
      FoliaSpawnRepair var1 = new FoliaSpawnRepair(var0.getPlugin(), () -> var0.getConfig().isSpawnOnDeath(), () -> var0.getLocationStorage().getSpawn());
      var0.getPlugin().getServer().getPluginManager().registerEvents(var1, var0.getPlugin());
      INSTALLED.put(var0, var1);
   }

   public static synchronized void uninstall(EssentialsModule var0) {
      FoliaSpawnRepair var1 = INSTALLED.remove(var0);
      if (var1 != null) {
         HandlerList.unregisterAll(var1);
         var1.close();
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDeath(PlayerDeathEvent var1) {
      this.queue(var1.getEntity());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent var1) {
      this.cancel(var1.getPlayer().getUniqueId());
   }

   public void queue(Player var1) {
      if (this.enabled.getAsBoolean()) {
         Location var2 = this.spawn.get();
         if (var2 != null && var2.getWorld() != null) {
            var2 = var2.clone();
            UUID var3 = var1.getUniqueId();
            this.cancel(var3);
            FoliaSpawnRepair.Pending var4 = new FoliaSpawnRepair.Pending();
            this.pending.put(var3, var4);
            Location var5 = var2;

            try {
               var4.task = var1.getScheduler()
                  .runAtFixedRate(
                     this.plugin,
                     var5x -> {
                        if (this.pending.get(var3) != var4 || !this.enabled.getAsBoolean() || !var1.isOnline()) {
                           var5x.cancel();
                           this.pending.remove(var3, var4);
                        } else if (!var1.isDead()) {
                           var5x.cancel();
                           this.pending.remove(var3, var4);

                           try {
                              var1.teleportAsync(var5)
                                 .whenComplete(
                                    (var2xx, var3xx) -> {
                                       if (var3xx != null || !Boolean.TRUE.equals(var2xx)) {
                                          this.plugin
                                             .getLogger()
                                             .warning(
                                                "Death-spawn teleport did not complete for "
                                                   + var3
                                                   + ": "
                                                   + (var3xx == null ? "cancelled by a teleport handler" : var3xx)
                                             );
                                       }
                                    }
                                 );
                           } catch (RuntimeException var7x) {
                              this.plugin.getLogger().warning("Death-spawn teleport failed for " + var3 + ": " + var7x);
                           }
                        }
                     },
                     () -> this.pending.remove(var3, var4),
                     1L,
                     1L
                  );
               if (var4.task == null) {
                  this.pending.remove(var3, var4);
               }
            } catch (RuntimeException var7) {
               this.pending.remove(var3, var4);
               throw var7;
            }
         }
      }
   }

   public void cancel(UUID var1) {
      FoliaSpawnRepair.Pending var2 = this.pending.remove(var1);
      if (var2 != null && var2.task != null) {
         var2.task.cancel();
      }
   }

   public void close() {
      for (UUID var2 : new ArrayList<>(this.pending.keySet())) {
         this.cancel(var2);
      }
   }

   private static final class Pending {
      volatile ScheduledTask task;
   }
}
