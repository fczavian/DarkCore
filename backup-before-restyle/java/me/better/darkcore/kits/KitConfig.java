package me.better.darkcore.kits;

import me.better.darkcore.kits.util.KitTimeUtil;
import me.better.darkcore.kits.util.SoundSpec;
import me.better.darkcore.util.ModuleConfig;

public class KitConfig {
   private final ModuleConfig config;

   public KitConfig(ModuleConfig config) {
      this.config = config;
   }

   public boolean isMainMenuEnabled() {
      return this.config.yaml().getBoolean("main-menu.enabled", true);
   }

   public long getDefaultCooldownSeconds() {
      return KitTimeUtil.parseDurationMs(this.config.yaml().getString("default-kit-settings.cooldown", "7d")) / 1000L;
   }

   public String getGlobalOverflowAction() {
      return this.config.yaml().getString("claim.overflow-action", "DENY");
   }

   public String getCommandExecution() {
      return this.config.yaml().getString("claim.command-execution", "AFTER_ITEMS");
   }

   public boolean isPreventDoubleClaim() {
      return this.config.yaml().getBoolean("claim.prevent-double-claim", true);
   }

   public int getDeliveryMaxPending() {
      return Math.max(1, this.config.yaml().getInt("claim.delivery-queue.max-pending", 4096));
   }

   public int getDeliveryMaxPerTick() {
      return Math.max(1, this.config.yaml().getInt("claim.delivery-queue.max-per-tick", 10));
   }

   public long getDeliveryTimeBudgetMillis() {
      return Math.max(1L, this.config.yaml().getLong("claim.delivery-queue.time-budget-millis", 5L));
   }

   public int getMaxWorldDropsPerTick() {
      return Math.max(1, this.config.yaml().getInt("claim.delivery-queue.max-world-drops-per-tick", 64));
   }

   public boolean isFirstJoinEnabled() {
      return this.config.yaml().getBoolean("first-join.enabled", true);
   }

   public String getFirstJoinKit() {
      return this.config.yaml().getString("first-join.kit", "starter");
   }

   public long getFirstJoinDelayTicks() {
      return this.config.yaml().getLong("first-join.delay-ticks", 20L);
   }

   public boolean isFirstJoinRequirePermission() {
      return this.config.yaml().getBoolean("first-join.require-permission", true);
   }

   public boolean isFirstJoinApplyCooldown() {
      return this.config.yaml().getBoolean("first-join.apply-cooldown", true);
   }

   public boolean isAdminGiveApplyCooldownByDefault() {
      return this.config.yaml().getBoolean("admin-give.apply-cooldown-by-default", false);
   }

   public int getAdminGivePlayersPerTick() {
      return Math.max(1, this.config.yaml().getInt("admin-give.players-per-tick", 20));
   }

   public int getAdminGiveMaxDropEntities() {
      return Math.max(1, this.config.yaml().getInt("admin-give.max-drop-entities", 256));
   }

   public SoundSpec getSound(String key) {
      return SoundSpec.of(this.config.yaml().getConfigurationSection("sounds." + key));
   }

   public String getTimeFormat(String unit) {
      return this.config.yaml().getString("time-format." + unit, "%value%" + unit.charAt(0));
   }

   public String getTimeAvailableText() {
      return this.config.yaml().getString("time-format.available", "Available now");
   }

   public int getTimeMaxComponents() {
      return Math.max(1, this.config.yaml().getInt("time-format.maximum-components", 2));
   }

   public boolean isDebug() {
      return this.config.yaml().getBoolean("debug", false);
   }

   public void reload() {
      this.config.reload();
   }
}
