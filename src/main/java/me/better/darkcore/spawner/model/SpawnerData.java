package me.better.darkcore.spawner.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;

public class SpawnerData {
   private final String locationKey;
   private String worldId;
   private String instanceId;
   private volatile String pending;
   private long revision;

   public void bind(String worldId, String instanceId) {
      this.worldId = worldId;
      this.instanceId = instanceId;
   }

   public String getInstanceId() { return instanceId; }
   public String getWorldId() { return worldId; }
   public String getPending() { return pending; }
   public void setPending(String pending) { this.pending = pending; }
   public long revision() { return revision; }
   public void changed() { revision++; }

   private String mobId;
   private volatile int amount;
   private UUID owner;
   private int exp;
   private long lastProductionMillis;
   private final List<ItemStack> items = new ArrayList<>();
   private String cachedWorldName;
   private double cachedCenterX;
   private double cachedCenterY;
   private double cachedCenterZ;
   private boolean locationParsed;

   public SpawnerData(String locationKey, String mobId, int amount, UUID owner) {
      this.locationKey = locationKey;
      this.mobId = mobId;
      this.amount = amount;
      this.owner = owner;
      this.lastProductionMillis = System.currentTimeMillis();
   }

   public String getLocationKey() {
      return this.locationKey;
   }

   public String getMobId() {
      return this.mobId;
   }

   public void setMobId(String mobId) {
      this.mobId = mobId;
   }

   public int getAmount() {
      return this.amount;
   }

   public void setAmount(int amount) {
      this.amount = amount;
   }

   public UUID getOwner() {
      return this.owner;
   }

   public void setOwner(UUID owner) {
      this.owner = owner;
   }

   public int getExp() {
      return this.exp;
   }

   public void setExp(int exp) {
      this.exp = Math.max(0, exp);
   }

   public long getLastProductionMillis() {
      return this.lastProductionMillis;
   }

   public void setLastProductionMillis(long lastProductionMillis) {
      this.lastProductionMillis = lastProductionMillis;
   }

   public List<ItemStack> getItems() {
      return this.items;
   }

   public String getWorldName() {
      this.ensureLocationParsed();
      return this.cachedWorldName;
   }

   public double getCenterX() {
      this.ensureLocationParsed();
      return this.cachedCenterX;
   }

   public double getCenterY() {
      this.ensureLocationParsed();
      return this.cachedCenterY;
   }

   public double getCenterZ() {
      this.ensureLocationParsed();
      return this.cachedCenterZ;
   }

   private void ensureLocationParsed() {
      if (!this.locationParsed) {
         this.locationParsed = true;
         String[] parts = this.locationKey.split(";");
         if (parts.length == 4) {
            try {
               this.cachedCenterX = Double.parseDouble(parts[1]) + 0.5;
               this.cachedCenterY = Double.parseDouble(parts[2]) + 0.5;
               this.cachedCenterZ = Double.parseDouble(parts[3]) + 0.5;
               this.cachedWorldName = parts[0];
            } catch (NumberFormatException var3) {
               this.cachedWorldName = null;
            }
         }
      }
   }
}
