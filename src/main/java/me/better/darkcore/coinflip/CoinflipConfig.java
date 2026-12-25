package me.better.darkcore.coinflip;

import me.better.darkcore.coinflip.util.SoundSpec;
import me.better.darkcore.util.ModuleConfig;

public class CoinflipConfig {
   private final ModuleConfig config;

   public CoinflipConfig(ModuleConfig config) {
      this.config = config;
   }

   public double getMaxAmount() {
      return this.config.yaml().getDouble("settings.max-amount", 100000.0);
   }

   public double getMinAmount() {
      return this.config.yaml().getDouble("settings.min-amount", 100.0);
   }

   public boolean isSameIpCheck() {
      return this.config.yaml().getBoolean("settings.same-ip-check", true);
   }

   public boolean isBroadcastWin() {
      return this.config.yaml().getBoolean("settings.broadcast-win", true);
   }

   public boolean isBroadcastCreate() {
      return this.config.yaml().getBoolean("settings.broadcast-create", true);
   }

   public int getMaxActiveEntries() {
      return Math.max(1, this.config.yaml().getInt("settings.max-active-entries", 500));
   }

   public long getMenuOpenCooldownMs() {
      return Math.max(0L, this.config.yaml().getLong("settings.menu-open-cooldown-ms", 250L));
   }

   public boolean isUsePlayerHeads() {
      return this.config.yaml().getBoolean("settings.use-player-heads", false);
   }

   public SoundSpec getSound(String key) {
      return SoundSpec.of(this.config.yaml().getConfigurationSection("sounds." + key));
   }

   public void reload() {
      this.config.reload();
   }
}
