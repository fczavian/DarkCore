package me.better.darkcore.drills;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import me.better.darkcore.drills.model.DrillType;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;

public class DrillConfig {
   private static final String ONLY_DRILL_TYPE = "3x3";
   private final ModuleConfig config;
   private Set<Material> blacklistedBlocksCache;

   public DrillConfig(ModuleConfig config) {
      this.config = config;
   }

   public String getPrefix() {
      return this.config.yaml().getString("prefix", "");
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

   public Set<Material> getBlacklistedBlocks() {
      if (this.blacklistedBlocksCache != null) {
         return this.blacklistedBlocksCache;
      } else {
         Set<Material> materials = new HashSet<>();

         for (String name : this.config.yaml().getStringList("blacklisted-blocks")) {
            Material material = Material.matchMaterial(name);
            if (material != null) {
               materials.add(material);
            }
         }

         this.blacklistedBlocksCache = materials;
         return materials;
      }
   }

   public int getMaxBlocksPerBreak() {
      return Math.max(1, this.config.yaml().getInt("performance.max-blocks-per-break", 81));
   }

   public int getBlocksPerTickBudget() {
      return Math.max(1, this.config.yaml().getInt("performance.blocks-per-tick-budget", 500));
   }

   public int getMaxQueuedBlocks() {
      return Math.max(1, this.config.yaml().getInt("performance.max-queued-blocks", 10000));
   }

   public Map<String, DrillType> loadDrillTypes() {
      Map<String, DrillType> types = new LinkedHashMap<>();
      ConfigurationSection root = this.config.yaml().getConfigurationSection("drill_types");
      if (root == null) {
         return types;
      } else {
         ConfigurationSection section = root.getConfigurationSection("3x3");
         if (section == null) {
            return types;
         } else {
            Material material = Material.matchMaterial(section.getString("type", "NETHERITE_PICKAXE"));
            if (material == null) {
               material = Material.NETHERITE_PICKAXE;
            }

            String displayName = section.getString("display_name", "&fDrill");
            List<String> lore = section.getStringList("lore");
            Map<Enchantment, Integer> enchantments = new HashMap<>();

            for (String entry : section.getStringList("enchantments")) {
               String[] split = entry.split(":");
               if (split.length == 2) {
                  Enchantment enchantment = this.matchEnchant(split[0]);
                  if (enchantment != null) {
                     try {
                        enchantments.put(enchantment, Integer.parseInt(split[1].trim()));
                     } catch (NumberFormatException var13) {
                     }
                  }
               }
            }

            long defaultTimeSeconds = parseDuration(section.getString("default_time", "24H"));
            int size = this.parseSize(section.getString("range", "3x3"));
            types.put("3x3", new DrillType("3x3", material, displayName, lore, enchantments, defaultTimeSeconds, size));
            return types;
         }
      }
   }

   private Enchantment matchEnchant(String input) {
      try {
         return Enchantment.getByKey(NamespacedKey.minecraft(input.toLowerCase()));
      } catch (Exception var3) {
         return null;
      }
   }

   public static long parseDuration(String input) {
      if (input != null && !input.isEmpty()) {
         String trimmed = input.trim();
         char unit = Character.toUpperCase(trimmed.charAt(trimmed.length() - 1));
         String numberPart = trimmed.substring(0, trimmed.length() - 1);

         long value;
         try {
            value = Long.parseLong(numberPart.trim());
         } catch (NumberFormatException var7) {
            return 0L;
         }
         return switch (unit) {
            case 'D' -> value * 86400L;
            case 'H' -> value * 3600L;
            case 'M' -> value * 60L;
            case 'S' -> value;
            default -> value;
         };
      } else {
         return 0L;
      }
   }

   private int parseSize(String range) {
      if (range == null) {
         return 3;
      } else {
         String[] split = range.toLowerCase().split("x");

         try {
            return Integer.parseInt(split[0].trim());
         } catch (Exception var4) {
            return 3;
         }
      }
   }

   public void reload() {
      this.config.reload();
      this.blacklistedBlocksCache = null;
   }
}
