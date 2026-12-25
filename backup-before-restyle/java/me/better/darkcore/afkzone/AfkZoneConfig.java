package me.better.darkcore.afkzone;

import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class AfkZoneConfig {
   private final ModuleConfig config;

   public AfkZoneConfig(ModuleConfig config) {
      this.config = config;
   }

   public String getPrefix() {
      return this.config.yaml().getString("prefix", "");
   }

   public String getEnteredMessage() {
      return ColorUtil.color(this.getPrefix() + this.config.yaml().getString("messages.entered", ""));
   }

   public String getLeftMessage() {
      return ColorUtil.color(this.getPrefix() + this.config.yaml().getString("messages.left", ""));
   }

   public String getInZoneTitle() {
      return this.config.yaml().getString("in-zone.title", "");
   }

   public String getInZoneSubtitle() {
      return this.config.yaml().getString("in-zone.subtitle", "");
   }

   public String getInZoneActionbar() {
      return this.config.yaml().getString("in-zone.actionbar", "");
   }

   public String formatActionbar(String timeText) {
      return ColorUtil.color(this.getInZoneActionbar().replace("%time%", timeText));
   }

   public String formatTitle(Map<String, String> placeholders) {
      return this.format(this.getInZoneTitle(), placeholders);
   }

   public String formatSubtitle(Map<String, String> placeholders) {
      return this.format(this.getInZoneSubtitle(), placeholders);
   }

   private String format(String raw, Map<String, String> placeholders) {
      String result = raw;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public long getRewardTimeSeconds() {
      return Math.max(1L, this.config.yaml().getLong("reward-time-seconds", 60L));
   }

   public int getBatchSize() {
      return Math.max(1, this.config.yaml().getInt("performance.batch-size", 50));
   }

   public int getRewardCommandsPerTick() {
      return Math.max(1, this.config.yaml().getInt("performance.reward-commands-per-tick", 50));
   }

   public int getMaxQueuedRewardCommands() {
      return Math.max(1, this.config.yaml().getInt("performance.max-queued-reward-commands", 5000));
   }

   public long getActionbarIntervalSeconds() {
      return Math.max(1L, this.config.yaml().getLong("performance.actionbar-interval-seconds", 1L));
   }

   public long getTitleIntervalSeconds() {
      return Math.max(1L, this.config.yaml().getLong("performance.title-interval-seconds", 3L));
   }

   public List<String> getRewardCommands() {
      return this.config.yaml().getStringList("rewards.commands");
   }

   public String getRegion() {
      return this.config.yaml().getString("region", "afkzone");
   }

   public void reload() {
      this.config.reload();
   }
}
