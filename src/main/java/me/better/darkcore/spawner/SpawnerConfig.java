package me.better.darkcore.spawner;

import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.spawner.util.SoundSpec;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class SpawnerConfig {
   private final ModuleConfig config;

   public SpawnerConfig(ModuleConfig config) {
      this.config = config;
      this.soundDefaults();
   }

   private void soundDefaults() {
      this.config.yaml().addDefault("sounds.spawner-close.sound", "BLOCK_ENDER_CHEST_CLOSE");
      this.config.yaml().addDefault("sounds.error.sound", "BLOCK_NOTE_BLOCK_BASS");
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
      this.soundDefaults();
   }
}
