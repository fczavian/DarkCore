package me.better.darkcore.protection.service;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.protection.ProtectionModule;
import me.better.darkcore.util.ColorUtil;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class ZoneAlertService implements Listener {
   private final ProtectionModule module;
   private final JavaPlugin plugin;
   private final Map<UUID, ZoneAlertService.CrossingGate> states = new ConcurrentHashMap<>();
   private volatile boolean running;

   public ZoneAlertService(ProtectionModule var1) {
      this.module = var1;
      this.plugin = var1.getPlugin();
   }

   public void start() {
      this.stop();
      this.running = this.module.yaml().getBoolean("zone-alerts.enabled", false);
   }

   public void stop() {
      this.running = false;
      this.states.clear();
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent var1) {
      this.states.remove(var1.getPlayer().getUniqueId());
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDeath(PlayerDeathEvent var1) {
      this.states.remove(var1.getEntity().getUniqueId());
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onMove(PlayerMoveEvent var1) {
      if (!(var1 instanceof PlayerTeleportEvent)) {
         this.transition(var1.getPlayer(), var1.getFrom(), var1.getTo());
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onTeleport(PlayerTeleportEvent var1) {
      this.transition(var1.getPlayer(), var1.getFrom(), var1.getTo());
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onRespawn(PlayerRespawnEvent var1) {
      this.states.remove(var1.getPlayer().getUniqueId());
   }

   private void transition(Player var1, Location var2, Location var3) {
      if (this.running && var3 != null && WorldGuardHook.isPresent() && !sameBlock(var2, var3)) {
         String var4 = this.module.yaml().getString("zone-alerts.region", "");
         if (var4 != null && !var4.isBlank()) {
            UUID var5 = var1.getUniqueId();
            ZoneAlertService.CrossingGate var6 = this.states.computeIfAbsent(var5, var3x -> new ZoneAlertService.CrossingGate(this.contains(var2, var4)));
            boolean var7 = this.contains(var3, var4);
            long var8 = Math.max(0L, this.module.yaml().getLong("zone-alerts.notification-cooldown-ms", 2000L)) * 1000000L;
            long var10 = Math.max(1000L, this.module.yaml().getLong("zone-alerts.burst-window-ms", 10000L)) * 1000000L;
            int var12 = Math.max(1, this.module.yaml().getInt("zone-alerts.max-alerts-per-window", 2));
            if (var6.cross(var7, System.nanoTime(), var8, var10, var12)) {
               this.fire(var1, var7 ? "zone-alerts.enter" : "zone-alerts.leave");
            }
         }
      }
   }

   public static boolean sameBlock(Location var0, Location var1) {
      return var0.getWorld() == var1.getWorld()
         && var0.getBlockX() == var1.getBlockX()
         && var0.getBlockY() == var1.getBlockY()
         && var0.getBlockZ() == var1.getBlockZ();
   }

   private boolean contains(Location var1, String var2) {
      if (var1.getWorld() == null) {
         return false;
      } else {
         RegionManager var3 = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(var1.getWorld()));
         if (var3 == null) {
            return false;
         } else {
            ProtectedRegion var4 = var3.getRegion(var2);
            return var4 != null && var4.contains(var1.getBlockX(), var1.getBlockY(), var1.getBlockZ());
         }
      }
   }

   private void fire(Player var1, String var2) {
      String var3 = ColorUtil.color(this.module.yaml().getString(var2 + ".title", ""));
      String var4 = ColorUtil.color(this.module.yaml().getString(var2 + ".subtitle", ""));
      String var5 = ColorUtil.color(this.module.yaml().getString(var2 + ".actionbar", ""));
      if (!var3.isEmpty() || !var4.isEmpty()) {
         var1.sendTitle(
            var3,
            var4,
            this.module.yaml().getInt("zone-alerts.fade-in", 0),
            this.module.yaml().getInt("zone-alerts.stay", 40),
            this.module.yaml().getInt("zone-alerts.fade-out", 10)
         );
      }

      if (!var5.isEmpty()) {
         var1.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(var5));
      }

      String var6 = this.module.yaml().getString(var2 + ".sound", "");
      if (var6 != null && !var6.isBlank()) {
         try {
            var1.playSound(
               var1.getLocation(),
               Sound.valueOf(var6.toUpperCase(Locale.ROOT)),
               (float)this.module.yaml().getDouble(var2 + ".sound-volume", 1.0),
               (float)this.module.yaml().getDouble(var2 + ".sound-pitch", 1.0)
            );
         } catch (IllegalArgumentException var8) {
            this.plugin.getLogger().warning("[Protection] Unknown zone alert sound: " + var6);
         }
      }
   }

   public static final class CrossingGate {
      private boolean inside;
      private boolean shown;
      private long lastShown;
      private long windowStart;
      private int inWindow;

      public CrossingGate(boolean var1) {
         this.inside = var1;
      }

      public synchronized boolean cross(boolean var1, long var2, long var4, long var6, int var8) {
         boolean var9 = this.inside != var1;
         this.inside = var1;
         if (!var9) {
            return false;
         } else if (this.shown && var2 - this.lastShown < var4) {
            return false;
         } else {
            if (!this.shown || var2 - this.windowStart >= var6) {
               this.windowStart = var2;
               this.inWindow = 0;
            }

            if (this.inWindow >= var8) {
               return false;
            } else {
               this.shown = true;
               this.lastShown = var2;
               this.inWindow++;
               return true;
            }
         }
      }
   }
}
