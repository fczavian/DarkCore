package me.better.darkcore.leaderboard;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.logging.Level;
import me.better.darkcore.leaderboard.listener.LeaderboardStatsListener;
import me.better.darkcore.leaderboard.storage.LeaderboardStorage;
import me.better.darkcore.leaderboard.storage.StatCache;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class LeaderboardModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private LeaderboardConfig config;
   private LeaderboardStorage storage;
   private StatCache cache;
   private LeaderboardService service;
   private LeaderboardStatsListener listener;
   private ScheduledTask flushTask;
   private ScheduledTask leaderboardTask;
   private ScheduledTask playtimeTask;

   public LeaderboardModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "leaderboard";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "leaderboard/config.yml");
      this.config = new LeaderboardConfig(this.configFile);
      this.storage = new LeaderboardStorage(this.plugin, DatabaseFolder.root(this.plugin));
      this.storage.connect();
      this.cache = new StatCache(this.config.getCacheMaxSize());
      this.service = new LeaderboardService(this.storage, this.cache);
      this.listener = new LeaderboardStatsListener(this);
      Bukkit.getServer().getPluginManager().registerEvents(this.listener, this.plugin);
      long flushTicks = this.config.getFlushIntervalSeconds() * 20L;
      this.flushTask = FoliaTasks.asyncTimer(this.plugin, this::flushDirty, flushTicks, flushTicks);
      long leaderboardTicks = this.config.getLeaderboardRefreshSeconds() * 20L;
      this.leaderboardTask = FoliaTasks.asyncTimer(this.plugin, this::refreshTopLists, 20L, leaderboardTicks);
      long playtimeTicks = this.config.getPlaytimeAccrueIntervalSeconds() * 20L;
      this.playtimeTask = FoliaTasks.globalTimer(this.plugin, () -> this.listener.accrueAll(Bukkit.getOnlinePlayers()), playtimeTicks, playtimeTicks);
   }

   private synchronized void flushDirty() {
      if (this.storage != null && this.cache != null) {
         int chunkSize = this.config.getFlushBatchChunkSize();

         while (true) {
            Map<String, Double> chunk = this.cache.drainDirty(chunkSize);
            if (chunk.isEmpty()) {
               return;
            }

            try {
               this.storage.saveValues(chunk);
               this.cache.flushSucceeded(chunk);
            } catch (RuntimeException var4) {
               this.cache.flushFailed(chunk);
               this.plugin.getLogger().log(Level.SEVERE, "Leaderboard flush failed; " + chunk.size() + " value(s) will be retried", (Throwable)var4);
               return;
            }
         }
      }
   }

   private void refreshTopLists() {
      int size = this.config.getLeaderboardTopSize();
      if (this.config.isKillsEnabled()) {
         this.service.refreshTop("kills", size);
      }

      if (this.config.isDeathsEnabled()) {
         this.service.refreshTop("deaths", size);
      }

      if (this.config.isBlockMinedEnabled()) {
         this.service.refreshTop("blockmined", size);
      }

      if (this.config.isPlaytimeEnabled()) {
         this.service.refreshTop("playtime", size);
      }
   }

   @Override
   public void disable() {
      if (this.flushTask != null) {
         this.flushTask.cancel();
         this.flushTask = null;
      }

      if (this.leaderboardTask != null) {
         this.leaderboardTask.cancel();
         this.leaderboardTask = null;
      }

      if (this.playtimeTask != null) {
         this.playtimeTask.cancel();
         this.playtimeTask = null;
      }

      if (this.listener != null) {
         this.listener.accrueAll(Bukkit.getOnlinePlayers());
         HandlerList.unregisterAll(this.listener);
         this.listener.clear();
      }

      if (this.cache != null && this.storage != null) {
         this.flushDirty();
      }

      if (this.storage != null) {
         this.storage.disconnect();
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.enable();
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public LeaderboardConfig getConfig() {
      return this.config;
   }

   public LeaderboardService getService() {
      return this.service;
   }
}
