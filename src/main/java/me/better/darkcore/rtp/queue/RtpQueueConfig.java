package me.better.darkcore.rtp.queue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class RtpQueueConfig {
   private final ModuleConfig config;

   public RtpQueueConfig(ModuleConfig config) {
      this.config = config;
   }

   public String getMatchWorld() {
      return this.config.yaml().getString("settings.match-world", "world");
   }

   public long getLevitationTicks() {
      return this.config.yaml().getLong("settings.levitation-ticks", 60L);
   }

   public int getLevitationAmplifier() {
      return this.config.yaml().getInt("settings.levitation-amplifier", 0);
   }

   public int getQueueExpireSeconds() {
      return this.config.yaml().getInt("settings.queue-expire-seconds", 60);
   }

   public int getMatchCountdownSeconds() {
      return this.config.yaml().getInt("settings.match-countdown-seconds", 5);
   }

   public int getRadiusMin() {
      return this.config.yaml().getInt("radius.min", 500);
   }

   public int getRadiusMax() {
      return this.config.yaml().getInt("radius.max", 2000);
   }

   public String getOnMatchFailure() {
      return this.config.yaml().getString("on-match-failure", "notify");
   }

   public String getPrefix() {
      return this.config.yaml().getString("prefix", "");
   }

   public String getMessage(String key) {
      return this.getMessage(key, Map.of());
   }

   public String getMessage(String key, Map<String, String> placeholders) {
      String raw = this.config.yaml().getString("messages." + key, key);
      String result = this.getPrefix() + " " + raw;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public List<String> getBroadcastJoin(String playerName) {
      List<String> lines = new ArrayList<>();

      for (String line : this.config.yaml().getStringList("messages.broadcast-join")) {
         lines.add(ColorUtil.color(line.replace("%player%", playerName)));
      }

      return lines;
   }

   public boolean isZoneEnabled() {
      return this.config.yaml().getBoolean("zone.enabled", true);
   }

   public List<String> getZoneRegions() {
      List<String> regions = this.config.yaml().getStringList("zone.regions");
      return regions.isEmpty() ? List.of("rtpzone") : regions;
   }

   public int getZoneIntervalSeconds() {
      return Math.max(5, this.config.yaml().getInt("zone.interval-seconds", 30));
   }

   public String getZoneWorldDisplay() {
      return ColorUtil.color(this.config.yaml().getString("zone.world-display", "&aWorld"));
   }

   public String getZoneOddPlayer() {
      return this.config.yaml().getString("zone.odd-player", "wait");
   }

   public String getRaw(String key, String fallback, Map<String, String> placeholders) {
      String result = this.config.yaml().getString("messages." + key, fallback);

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public void reload() {
      this.config.reload();
   }
}
