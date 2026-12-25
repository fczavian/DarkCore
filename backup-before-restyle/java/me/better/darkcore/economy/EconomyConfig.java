package me.better.darkcore.economy;

import me.better.darkcore.util.ModuleConfig;

public class EconomyConfig {
   private final ModuleConfig config;

   public EconomyConfig(ModuleConfig config) {
      this.config = config;
   }

   public boolean isVaultEnabled() {
      return this.config.yaml().getBoolean("Integration.Vault.Enabled", true);
   }

   public String getVaultCurrency() {
      return this.config.yaml().getString("Integration.Vault.EconomyCurrency", "money");
   }

   public int getVaultRateLimit() {
      return Math.max(1, this.config.yaml().getInt("Integration.Vault.RateLimit", 100));
   }

   public int getLeaderboardRefreshSeconds() {
      return Math.max(30, this.config.yaml().getInt("Leaderboard.RefreshIntervalSeconds", 300));
   }

   public int getLeaderboardTopSize() {
      return Math.min(5000, Math.max(1, this.config.yaml().getInt("Leaderboard.TopSize", 5000)));
   }

   public double getLeaderboardMinimumBalance() {
      return Math.max(0.0, this.config.yaml().getDouble("Leaderboard.MinimumBalance", 100000.0));
   }

   public long getPayCooldownMs() {
      return Math.max(0L, this.config.yaml().getLong("PayCooldownMs", 1000L));
   }

   public long getAdminCooldownMs() {
      long value = this.config.yaml().getLong("AdminCooldownMs", 500L);
      return value <= 0L ? 0L : Math.max(50L, value);
   }

   public int getCacheMaxSize() {
      return Math.max(100, this.config.yaml().getInt("Cache.MaxSize", 20000));
   }

   public int getFlushIntervalSeconds() {
      return this.clamp(this.config.yaml().getInt("Flush.IntervalSeconds", 5), 1, 60);
   }

   public int getFlushBatchChunkSize() {
      return this.clamp(this.config.yaml().getInt("Flush.BatchChunkSize", 500), 50, 5000);
   }

   public int getShutdownTimeoutSeconds() {
      return this.clamp(this.config.yaml().getInt("Flush.ShutdownTimeoutSeconds", 10), 5, 120);
   }

   public boolean isTransactionLogDatabaseEnabled() {
      return this.config.yaml().getBoolean("TransactionLog.DatabaseEnabled", true);
   }

   public boolean isTransactionLogFileEnabled() {
      return this.config.yaml().getBoolean("TransactionLog.FileEnabled", true);
   }

   private int clamp(int value, int min, int max) {
      return Math.min(max, Math.max(min, value));
   }

   public void reload() {
      this.config.reload();
   }
}
