package me.better.darkcore.spawner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.spawner.util.SoundSpec;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class SpawnerConfig {
   private final ModuleConfig config;
   private String hologram;
   private int hopperInterval;
   private int hopperAmount;
   private double xpMultiplier;

   public SpawnerConfig(ModuleConfig config) {
      this.config = config;
      this.loadSettings();
   }

   private void loadSettings() {
      var yaml = config.yaml();
      var lines = yaml.isList("hologram.lines") ? yaml.getStringList("hologram.lines") : List.of(
         "&#64E9FF&l%mob_name% &#FFD166&l%amount%x",
         "&#78F5AA&lXP &f%xp%&7/&f%max_xp%",
         "&#FFC66D&lɪᴛᴇᴍѕ &f%items%&7/&f%max_items%");
      var section = new org.bukkit.configuration.file.YamlConfiguration();
      if (!yaml.contains("xp-multiplier")) section.set("xp-multiplier", 10.0);
      if (!yaml.contains("hopper")) {
         section.set("hopper.enabled", true);
         section.set("hopper.interval-ticks", 20);
         section.set("hopper.amount", 64);
      }
      if (!yaml.contains("hologram")) {
         section.set("hologram.enabled", true);
         section.set("hologram.height", 0.25);
         section.set("hologram.spacing", 0);
         section.set("hologram.lines", lines);
      }
      if (!section.getKeys(false).isEmpty() && yaml.isConfigurationSection("general")) {
         var file = config.plugin().getDataFolder().toPath().resolve("spawners/config.yml");
         try {
            Files.writeString(file, "\n" + section.saveToString(), StandardOpenOption.APPEND);
         } catch (IOException ex) {
            config.plugin().getLogger().warning("Could not append spawner defaults: " + ex.getMessage());
         }
      }
      hopperInterval = yaml.getBoolean("hopper.enabled", true) ? Math.max(4, yaml.getInt("hopper.interval-ticks", 20)) : 0;
      hopperAmount = Math.clamp(yaml.getInt("hopper.amount", 64), 1, 320);
      double multiplier = yaml.getDouble("xp-multiplier", 10.0);
      xpMultiplier = Double.isFinite(multiplier) && multiplier >= 0 ? multiplier : 10.0;
      int gap = Math.clamp(yaml.getInt("hologram.spacing", 0), 0, 10);
      hologram = yaml.getBoolean("hologram.enabled", true) ? String.join("\n".repeat(gap + 1), lines) : "";
      this.config.yaml().addDefault("sounds.spawner-close.sound", "BLOCK_ENDER_CHEST_CLOSE");
      this.config.yaml().addDefault("sounds.error.sound", "BLOCK_NOTE_BLOCK_BASS");
   }

   public String hologram() {
      return hologram;
   }

   public int hopperInterval() { return hopperInterval; }
   public int hopperAmount() { return hopperAmount; }
   public double xpMultiplier() { return xpMultiplier; }

   public double hologramOffset() {
      return 0.5 + Math.clamp(config.yaml().getDouble("hologram.height", 0.25), -5.0, 16.0);
   }

   public boolean isAllowNaturalSpawner() {
      return this.config.yaml().getBoolean("general.Allow-Natural-Spawner", true);
   }

   public boolean isAllowBreakNaturalSpawner() {
      return this.config.yaml().getBoolean("general.Allow-Break-Natural-Spawner", true);
   }

   public boolean isSilkTouchRequired() {
      return this.config.yaml().getBoolean("general.Silk-Touch-Required", true);
   }

   public int getActivationRange() {
      return this.config.yaml().getInt("general.Player-Activation-Range", 32);
   }

   public int getMaxSpawnerStack() {
      return this.config.yaml().getInt("general.Max-Spawner-Stack", 512);
   }

   public int getMaxPerPlayer() {
      return this.config.yaml().getInt("limits.max-per-player", 10);
   }

   public int getSpawnersPerTick() {
      return this.config.yaml().getInt("limits.Spawners-Per-Tick", 50);
   }

   public List<String> getSpawnerItemLore() {
      return this.config.yaml().getStringList("spawner-item.lore");
   }

   public String getPrefix() {
      return this.config.yaml().getString("messages.prefix", "");
   }

   public String getMessage(String key) {
      return this.getMessage(key, Map.of());
   }

   public String getMessage(String key, Map<String, String> placeholders) {
      String raw = this.config.yaml().getString("messages." + key, key);
      String result = this.getPrefix() + raw;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public SoundSpec getSound(String key) {
      return SoundSpec.of(this.config.yaml().getConfigurationSection("sounds." + key));
   }

   public void reload() {
      this.config.reload();
      this.loadSettings();
   }
}
