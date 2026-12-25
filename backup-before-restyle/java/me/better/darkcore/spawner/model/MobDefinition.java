package me.better.darkcore.spawner.model;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

public class MobDefinition {
   private final String id;
   private final EntityType mobType;
   private final Material material;
   private final String name;
   private final int intervalSeconds;
   private final int maxSlots;
   private final List<DropEntry> drops;
   private final int expAmount;
   private final int maxExp;

   public MobDefinition(
      String id, EntityType mobType, Material material, String name, int intervalSeconds, int maxSlots, List<DropEntry> drops, int expAmount, int maxExp
   ) {
      this.id = id;
      this.mobType = mobType;
      this.material = material;
      this.name = name;
      this.intervalSeconds = intervalSeconds;
      this.maxSlots = maxSlots;
      this.drops = drops;
      this.expAmount = expAmount;
      this.maxExp = maxExp;
   }

   public String getId() {
      return this.id;
   }

   public EntityType getMobType() {
      return this.mobType;
   }

   public Material getMaterial() {
      return this.material;
   }

   public String getName() {
      return this.name;
   }

   public int getIntervalSeconds() {
      return this.intervalSeconds;
   }

   public int getMaxSlots() {
      return this.maxSlots;
   }

   public List<DropEntry> getDrops() {
      return this.drops;
   }

   public int getExpAmount() {
      return this.expAmount;
   }

   public int getMaxExp() {
      return this.maxExp;
   }

   public DropEntry findDrop(Material material) {
      for (DropEntry drop : this.drops) {
         if (drop.getMaterial() == material) {
            return drop;
         }
      }

      return null;
   }
}
