package me.better.darkcore.leaderboard;

import me.better.darkcore.util.ModuleConfig;

public class LeaderboardConfig {
   private final ModuleConfig config;

   public LeaderboardConfig(ModuleConfig config) {
      this.config = config;
   }

   public boolean isKillsEnabled() {
      return this.config.yaml().getBoolean("Stats.Kills.Enabled", true);
   }

   public boolean isDeathsEnabled() {
      return this.config.yaml().getBoolean("Stats.Deaths.Enabled", true);
   }

   public boolean isBlockMinedEnabled() {
      return this.config.yaml().getBoolean("Stats.BlockMined.Enabled", true);
   }

   public boolean isPlaytimeEnabled() {
      return this.config.yaml().getBoolean("Stats.Playtime.Enabled", true);
   }

   public boolean isCountCreativeBlocks() {
      return this.config.yaml().getBoolean("Stats.BlockMined.CountCreative", false);
   }

   public int getLeaderboardTopSize() {
      return this.clamp(this.config.yaml().getInt("Leaderboard.TopSize", 10), 1, 100);
   }

   public int getLeaderboardRefreshSeconds() {
      return Math.max(1, this.config.yaml().getInt("Leaderboard.RefreshIntervalSeconds", 1));
   }

   public int getCacheMaxSize() {
      return Math.max(100, this.config.yaml().getInt("Cache.MaxSize", 20000));
   }

   public int getFlushIntervalSeconds() {
      return this.clamp(this.config.yaml().getInt("Flush.IntervalSeconds", 1), 1, 60);
   }

   public int getFlushBatchChunkSize() {
      return this.clamp(this.config.yaml().getInt("Flush.BatchChunkSize", 500), 50, 5000);
   }

   public int getPlaytimeAccrueIntervalSeconds() {
      return Math.max(10, this.config.yaml().getInt("Stats.Playtime.AccrueIntervalSeconds", 60));
   }

   private int clamp(int value, int min, int max) {
      return Math.min(max, Math.max(min, value));
   }

   public void reload() {
      this.config.reload();
   }
}
