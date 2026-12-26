package me.better.darkcore.rtp;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;

public class RtpConfig {
   private final ModuleConfig config;

   public RtpConfig(ModuleConfig config) {
      this.config = config;
   }

   public boolean isDatabaseEnabled() {
      return this.config.yaml().getBoolean("database.enabled", false);
   }

   public long getCooldownSeconds() {
      return this.config.yaml().getLong("settings.cooldown", 60L);
   }

   public int getDelaySeconds() {
      return this.config.yaml().getInt("settings.delay", 5);
   }

   public int getMaxAttempts() {
      return Math.max(1, this.config.yaml().getInt("settings.max-attempts", 80));
   }

   public int getMaxConcurrentSearches() {
      return Math.max(1, this.config.yaml().getInt("settings.max-concurrent-searches", 6));
   }

   public boolean isAllowChunkGeneration() {
      return allowGeneration(config.yaml());
   }

   static boolean allowGeneration(org.bukkit.configuration.ConfigurationSection yaml) {
      // Older installations do not merge new settings from the bundled YAML.
      return yaml.getBoolean("settings.allow-chunk-generation", true);
   }

   public List<String> getAllowedWorlds() {
      return this.config.yaml().getStringList("settings.allowed-worlds");
   }

   public int getRadiusMin() {
      return this.config.yaml().getInt("settings.radius.min", 500);
   }

   public int getRadiusMax() {
      return this.config.yaml().getInt("settings.radius.max", 2000);
   }

   public Set<Material> getBlockedBlocks() {
      Set<Material> materials = EnumSet.noneOf(Material.class);

      for (String name : this.config.yaml().getStringList("blocked-blocks")) {
         Material material = Material.matchMaterial(name);
         if (material != null) {
            materials.add(material);
         }
      }

      return materials;
   }

   public Set<Biome> getBlockedBiomes() {
      Set<Biome> biomes = new HashSet<>();

      for (String name : this.config.yaml().getStringList("blocked-biomes")) {
         Biome biome = (Biome)Registry.BIOME.get(NamespacedKey.minecraft(name.toLowerCase()));
         if (biome != null) {
            biomes.add(biome);
         }
      }

      return biomes;
   }

   public String getPrefix() {
      return this.config.yaml().getString("prefix", "");
   }

   public String messageOrDefault(String key, String fallback) {
      return ColorUtil.color(getPrefix() + " " + config.yaml().getString("messages." + key, fallback));
   }

   public String getMessage(String key) {
      return this.getMessage(key, Map.of());
   }

   public String getMessage(String key, Map<String, String> placeholders) {
      String raw = this.config.yaml().getString("messages." + key, key);
      return ColorUtil.color(substitute(this.getPrefix() + " " + raw, placeholders));
   }

   static String substitute(String result, Map<String, String> placeholders) {

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return result;
   }

   public void reload() {
      this.config.reload();
   }
}
