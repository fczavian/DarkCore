package me.better.darkcore.combat.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.better.darkcore.combat.CombatConfig;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class SafezoneExitSweepService {
   private static final long INTERVAL_TICKS = 20L;
   private final JavaPlugin plugin;
   private final CombatConfig config;
   private final CombatTagService tagService;
   private ScheduledTask task;

   public SafezoneExitSweepService(JavaPlugin plugin, CombatConfig config, CombatTagService tagService) {
      this.plugin = plugin;
      this.config = config;
      this.tagService = tagService;
   }

   public void start() {
      this.stop();
      this.task = FoliaTasks.globalTimer(this.plugin, this::tick, 20L, 20L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private void tick() {
      if (this.config.isSafezoneEnabled() && WorldGuardHook.isPresent()) {
         for (Player player : Bukkit.getOnlinePlayers()) {
            FoliaTasks.entity(this.plugin, player, () -> this.tickPlayer(player));
         }
      }
   }

   private void tickPlayer(Player player) {
      if (this.tagService.isInCombat(player.getUniqueId())) {
         if (this.config.getSafezoneWorlds().contains(player.getWorld().getName().toLowerCase())) {
            Location current = player.getLocation();
            if (WorldGuardHook.isPvpDenied(current)) {
               Location exit = this.findExit(current);
               if (exit != null) {
                  player.teleportAsync(exit);
               }
            }
         }
      }
   }

   private Location findExit(Location start) {
      int radius = this.config.getExitSearchRadius();

      for (int distance = 1; distance <= radius; distance++) {
         for (int dx = -distance; dx <= distance; dx++) {
            for (int dz = -distance; dz <= distance; dz++) {
               if (Math.max(Math.abs(dx), Math.abs(dz)) == distance) {
                  Location candidate = start.clone().add(dx, 0.0, dz);
                  Location safe = this.findSafeGround(candidate);
                  if (safe != null && !WorldGuardHook.isPvpDenied(safe)) {
                     return safe;
                  }
               }
            }
         }
      }

      return null;
   }

   private Location findSafeGround(Location var1) {
      return SafezoneBarrierService.safeGround(var1);
   }
}
