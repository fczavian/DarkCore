package me.better.darkcore.essentials;

import java.util.List;
import me.better.darkcore.util.ModuleConfig;

public class EssentialsConfig {
   private final ModuleConfig config;

   public EssentialsConfig(ModuleConfig config) {
      this.config = config;
   }

   public int getTeleportDelay() {
      return this.config.yaml().getInt("teleport.delay", 5);
   }

   public int getTpaTimeoutSeconds() {
      return this.config.yaml().getInt("teleport.tpa-timeout", 120);
   }

   public boolean isSpawnOnJoin() {
      return this.config.yaml().getBoolean("teleport.spawn-on-join", false);
   }

   public boolean isSpawnOnNewJoin() {
      return this.config.yaml().getBoolean("teleport.spawn-on-new-join", true);
   }

   public boolean isSpawnOnDeath() {
      return this.config.yaml().getBoolean("teleport.spawn-on-death", true);
   }

   public boolean isDisableJoinMessage() {
      return this.config.yaml().getBoolean("join-quit-messages.disable-join-message", true);
   }

   public boolean isDisableQuitMessage() {
      return this.config.yaml().getBoolean("join-quit-messages.disable-quit-message", true);
   }

   public long getCooldownSeconds(String key) {
      return Math.max(0L, this.config.yaml().getLong("cooldowns." + key, 0L));
   }

   public int getFlyMaxSpeed() {
      return Math.max(1, this.config.yaml().getInt("fly.max-speed", 10));
   }

   public int getAntiSpamMaxCommands() {
      return Math.max(1, this.config.yaml().getInt("anti-spam.max-commands", 8));
   }

   public long getAntiSpamWindowMs() {
      return Math.max(100L, this.config.yaml().getLong("anti-spam.window-ms", 3000L));
   }

   public boolean isVanishHideJoinMessage() {
      return this.config.yaml().getBoolean("vanish.hide-join-message", true);
   }

   public boolean isVanishHideQuitMessage() {
      return this.config.yaml().getBoolean("vanish.hide-quit-message", true);
   }

   public int getVanishBatchSize() {
      return Math.max(1, this.config.yaml().getInt("vanish.batch-size", 50));
   }

   public int getItemMaxEnchantLevel() {
      return Math.max(1, this.config.yaml().getInt("item.max-enchant-level", 255));
   }

   public long getItemCustomEffectCheckIntervalTicks() {
      return Math.max(1L, this.config.yaml().getLong("item.custom-effect.check-interval-ticks", 40L));
   }

   public long getItemCustomEffectDurationBufferTicks() {
      return Math.max(0L, this.config.yaml().getLong("item.custom-effect.duration-buffer-ticks", 60L));
   }

   public void reload() {
      this.config.reload();
   }

   public String getAnnouncementTitle() {
      return this.config.yaml().getString("announcement.title", "&#FF003E&lAnnouncement");
   }

   public String getAnnouncementMessageColor() {
      return this.config.yaml().getString("announcement.message-color", "&f");
   }

   public List<String> getAnnouncementStyles() {
      return this.config.yaml().getStringList("announcement.message-style");
   }

   public String getAnnouncementFont() {
      return this.config.yaml().getString("announcement.message-font", "default");
   }

   public String getAnnouncementTitleFont() {
      return this.config.yaml().getString("announcement.title-font", "default");
   }

   public boolean isAnnouncementChat() {
      return this.config.yaml().getBoolean("announcement.chat", true);
   }

   public String getAnnouncementSound() {
      return this.config.yaml().getString("announcement.sound", "UI_TOAST_CHALLENGE_COMPLETE");
   }

   public float getAnnouncementVolume() {
      return (float)this.config.yaml().getDouble("announcement.volume", 1.0);
   }

   public float getAnnouncementPitch() {
      return (float)this.config.yaml().getDouble("announcement.pitch", 1.0);
   }

   public int getAnnouncementLineLength() {
      return Math.max(10, this.config.yaml().getInt("announcement.max-line-length", 40));
   }

   public int getAnnouncementStaySeconds() {
      return Math.max(1, this.config.yaml().getInt("announcement.stay-seconds", 5));
   }
}
