package me.better.darkcore.autofarm;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

public class CropHarvestService {
   public List<ItemStack> rollHarvest(ConfigurationSection section) {
      List<ItemStack> results = new ArrayList<>();
      ThreadLocalRandom random = ThreadLocalRandom.current();
      Material primary = Material.matchMaterial(section.getString("item", ""));
      if (primary != null) {
         int guaranteed = Math.max(0, section.getInt("min", 1));
         int maxExtra = Math.max(0, section.getInt("max-extra", 0));
         int amount = guaranteed + (maxExtra > 0 ? random.nextInt(maxExtra + 1) : 0);
         if (amount > 0) {
            results.add(new ItemStack(primary, amount));
         }
      }

      Material bonus = Material.matchMaterial(section.getString("bonus-item", ""));
      if (bonus != null) {
         double chance = section.getDouble("bonus-chance", 0.0);
         if (chance > 0.0 && random.nextDouble() < chance) {
            results.add(new ItemStack(bonus, Math.max(1, section.getInt("bonus-amount", 1))));
         }
      }

      return results;
   }
}
