package me.better.darkcore.spawner.model;

import org.bukkit.Material;

public class DropEntry {
   private final String id;
   private final Material material;
   private final int amount;
   private final double chance;
   private final double sellPrice;

   public DropEntry(String id, Material material, int amount, double chance, double sellPrice) {
      this.id = id;
      this.material = material;
      this.amount = amount;
      this.chance = chance;
      this.sellPrice = sellPrice;
   }

   public String getId() {
      return this.id;
   }

   public Material getMaterial() {
      return this.material;
   }

   public int getAmount() {
      return this.amount;
   }

   public double getChance() {
      return this.chance;
   }

   public double getSellPrice() {
      return this.sellPrice;
   }

   public boolean isSellable() {
      return this.sellPrice >= 0.0;
   }
}
