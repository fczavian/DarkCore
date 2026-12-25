package me.better.darkcore.autofarm;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

public class AutoFarmConfig {
   private final ModuleConfig config;
   private List<Material> managedCropsCache;

   public AutoFarmConfig(ModuleConfig config) {
      this.config = config;
   }

   public boolean isEnabled() {
      return this.config.yaml().getBoolean("enabled", true);
   }

   public List<String> getRegions() {
      return this.config.yaml().getStringList("regions");
   }

   public boolean isGiveDirectlyToInventory() {
      return this.config.yaml().getBoolean("harvest.give-directly-to-inventory", true);
   }

   public boolean isAutoReplant() {
      return this.config.yaml().getBoolean("harvest.auto-replant", true);
   }

   public long getGrowthIntervalTicks() {
      return this.config.yaml().getLong("growth.interval-ticks", 8L);
   }

   public int getGrowthAmountPerTick() {
      return Math.max(1, this.config.yaml().getInt("growth.amount-per-cycle", 1));
   }

   public List<Material> getManagedCrops() {
      if (this.managedCropsCache != null) {
         return this.managedCropsCache;
      } else {
         List<Material> materials = new ArrayList<>();
         ConfigurationSection cropsSection = this.config.yaml().getConfigurationSection("crops");
         if (cropsSection != null) {
            for (String key : cropsSection.getKeys(false)) {
               Material material = Material.matchMaterial(key);
               if (material != null) {
                  materials.add(material);
               }
            }
         }

         this.managedCropsCache = materials;
         return materials;
      }
   }

   public ConfigurationSection getCropSection(Material material) {
      return this.config.yaml().getConfigurationSection("crops." + material.name());
   }

   public void reload() {
      this.config.reload();
   }
}
