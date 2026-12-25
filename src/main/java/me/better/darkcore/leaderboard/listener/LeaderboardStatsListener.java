package me.better.darkcore.leaderboard.listener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.leaderboard.LeaderboardModule;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class LeaderboardStatsListener implements Listener {
   private final LeaderboardModule module;
   private final Map<UUID, Long> lastAccrue = new ConcurrentHashMap<>();

   public LeaderboardStatsListener(LeaderboardModule module) {
      this.module = module;
   }

   @EventHandler(
      ignoreCancelled = true,
      priority = EventPriority.MONITOR
   )
   public void onBlockBreak(BlockBreakEvent event) {
      if (this.module.getConfig().isBlockMinedEnabled()) {
         Player player = event.getPlayer();
         if (this.module.getConfig().isCountCreativeBlocks() || player.getGameMode() != GameMode.CREATIVE) {
            this.module.getService().increment(player.getUniqueId(), "blockmined", 1.0);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onPlayerDeath(PlayerDeathEvent event) {
      Player victim = event.getEntity();
      if (this.module.getConfig().isDeathsEnabled()) {
         this.module.getService().increment(victim.getUniqueId(), "deaths", 1.0);
      }

      Player killer = victim.getKiller();
      if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId()) && this.module.getConfig().isKillsEnabled()) {
         this.module.getService().increment(killer.getUniqueId(), "kills", 1.0);
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      UUID uuid = event.getPlayer().getUniqueId();
      this.lastAccrue.put(uuid, System.currentTimeMillis());
      FoliaTasks.async(this.module.getPlugin(), () -> this.module.getService().prewarm(uuid));
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.accrue(event.getPlayer());
      this.lastAccrue.remove(event.getPlayer().getUniqueId());
   }

   public void accrueAll(Iterable<? extends Player> online) {
      if (this.module.getConfig().isPlaytimeEnabled()) {
         for (Player player : online) {
            this.accrue(player);
         }
      }
   }

   private void accrue(Player player) {
      if (this.module.getConfig().isPlaytimeEnabled()) {
         UUID uuid = player.getUniqueId();
         long now = System.currentTimeMillis();
         Long last = this.lastAccrue.put(uuid, now);
         if (last != null) {
            double elapsedSeconds = Math.max(0.0, (now - last) / 1000.0);
            if (elapsedSeconds > 0.0) {
               this.module.getService().increment(uuid, "playtime", elapsedSeconds);
            }
         }
      }
   }

   public void clear() {
      this.lastAccrue.clear();
   }
}
