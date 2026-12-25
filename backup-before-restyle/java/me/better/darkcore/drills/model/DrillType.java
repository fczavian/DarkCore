package me.better.darkcore.drills.model;

import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;

public class DrillType {
   private final String id;
   private final Material material;
   private final String displayName;
   private final List<String> lore;
   private final Map<Enchantment, Integer> enchantments;
   private final long defaultTimeSeconds;
   private final int size;

   public DrillType(
      String id, Material material, String displayName, List<String> lore, Map<Enchantment, Integer> enchantments, long defaultTimeSeconds, int size
   ) {
      this.id = id;
      this.material = material;
      this.displayName = displayName;
      this.lore = lore;
      this.enchantments = enchantments;
      this.defaultTimeSeconds = defaultTimeSeconds;
      this.size = size;
   }

   public String getId() {
      return this.id;
   }

   public Material getMaterial() {
      return this.material;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public List<String> getLore() {
      return this.lore;
   }

   public Map<Enchantment, Integer> getEnchantments() {
      return this.enchantments;
   }

   public long getDefaultTimeSeconds() {
      return this.defaultTimeSeconds;
   }

   public int getSize() {
      return this.size;
   }
}
