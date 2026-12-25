package me.better.darkcore.afkzone.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.afkzone.AfkZoneConfig;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.util.FoliaTasks;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class AfkZoneTrackerService {
   private final JavaPlugin plugin;
   private final AfkZoneConfig config;
   private final AfkZoneRewardQueueService rewardQueue;
   private final Map<UUID, Boolean> inZone = new ConcurrentHashMap<>();
   private final Map<UUID, Long> rewardCountdown = new ConcurrentHashMap<>();
   private final Map<UUID, Long> actionbarCounter = new ConcurrentHashMap<>();
   private final Map<UUID, Long> titleCounter = new ConcurrentHashMap<>();
   private ScheduledTask task;
   private List<WorldGuardHook.RegionBounds> regionBounds = List.of();

   public AfkZoneTrackerService(JavaPlugin plugin, AfkZoneConfig config, AfkZoneRewardQueueService rewardQueue) {
      this.plugin = plugin;
      this.config = config;
      this.rewardQueue = rewardQueue;
   }

   public void start() {
      this.stop();
      this.resolveRegionBoundsWithRetry();
      this.task = FoliaTasks.globalTimer(this.plugin, this::tick, 20L, 20L);
   }

   private void resolveRegionBoundsWithRetry() {
      this.regionBounds = WorldGuardHook.resolveRegionBounds(List.of(this.config.getRegion()));
      if (this.regionBounds.isEmpty() && WorldGuardHook.isPresent()) {
         FoliaTasks.globalLater(this.plugin, () -> {
            if (this.task != null) {
               this.resolveRegionBoundsWithRetry();
            }
         }, 40L);
      }
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      this.inZone.clear();
      this.rewardCountdown.clear();
      this.actionbarCounter.clear();
      this.titleCounter.clear();
   }

   public void handleQuit(UUID uuid) {
      this.inZone.remove(uuid);
      this.rewardCountdown.remove(uuid);
      this.actionbarCounter.remove(uuid);
      this.titleCounter.remove(uuid);
   }

   private void tick() {
      if (WorldGuardHook.isPresent() && !this.regionBounds.isEmpty()) {
         for (Player player : Bukkit.getOnlinePlayers()) {
            FoliaTasks.entity(this.plugin, player, () -> this.tickPlayer(player));
         }
      }
   }

   private void tickPlayer(Player player) {
      UUID uuid = player.getUniqueId();
      boolean nowInZone = this.isInCachedBounds(player);
      boolean wasInZone = this.inZone.getOrDefault(uuid, false);
      if (nowInZone && !wasInZone) {
         player.sendMessage(this.config.getEnteredMessage());
         this.rewardCountdown.put(uuid, this.config.getRewardTimeSeconds());
         this.actionbarCounter.put(uuid, 0L);
         this.titleCounter.put(uuid, 0L);
      } else if (!nowInZone && wasInZone) {
         player.sendMessage(this.config.getLeftMessage());
         this.rewardCountdown.remove(uuid);
         this.actionbarCounter.remove(uuid);
         this.titleCounter.remove(uuid);
      }

      this.inZone.put(uuid, nowInZone);
      if (nowInZone) {
         this.processInZone(player, uuid);
      }
   }

   private boolean isInCachedBounds(Player player) {
      World world = player.getWorld();
      int x = (int)Math.floor(player.getX());
      int y = (int)Math.floor(player.getY());
      int z = (int)Math.floor(player.getZ());

      for (WorldGuardHook.RegionBounds bounds : this.regionBounds) {
         if (world.equals(bounds.world()) && bounds.contains(x, y, z)) {
            return true;
         }
      }

      return false;
   }

   private void processInZone(Player player, UUID uuid) {
      long remaining = this.rewardCountdown.getOrDefault(uuid, this.config.getRewardTimeSeconds()) - 1L;
      if (remaining <= 0L) {
         this.rollReward(player);
         remaining = this.config.getRewardTimeSeconds();
      }

      this.rewardCountdown.put(uuid, remaining);
      long actionbarTicks = this.actionbarCounter.merge(uuid, 1L, Long::sum);
      if (!this.config.getInZoneActionbar().isEmpty() && actionbarTicks % this.config.getActionbarIntervalSeconds() == 0L) {
         player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(this.config.formatActionbar(this.formatTime(remaining))));
      }

      long titleTicks = this.titleCounter.merge(uuid, 1L, Long::sum);
      if (titleTicks % this.config.getTitleIntervalSeconds() == 0L) {
         String title = this.config.formatTitle(Map.of("%time%", this.formatTime(remaining)));
         String subtitle = this.config.formatSubtitle(Map.of("%time%", this.formatTime(remaining)));
         if (!title.isEmpty() || !subtitle.isEmpty()) {
            player.sendTitle(title, subtitle, 10, 40, 10);
         }
      }
   }

   private void rollReward(Player player) {
      Map<String, String> placeholders = new ConcurrentHashMap<>();
      placeholders.put("%player%", player.getName());

      for (String command : this.config.getRewardCommands()) {
         String resolved = command;

         for (Entry<String, String> entry : placeholders.entrySet()) {
            resolved = resolved.replace(entry.getKey(), entry.getValue());
         }

         this.rewardQueue.offer(resolved);
      }
   }

   private String formatTime(long seconds) {
      long minutes = seconds / 60L;
      long secs = seconds % 60L;
      return minutes > 0L ? minutes + "m " + secs + "s" : secs + "s";
   }
}
