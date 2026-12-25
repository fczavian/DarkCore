package me.better.darkcore.crates;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CrateDefinition {
   private final String name;
   private String keyName;
   private final Set<String> locations = new LinkedHashSet<>();
   private final List<String> rewards = new ArrayList<>();
   // Rewards built from the crate file's "items:" section (not saved back into "rewards:").
   private final Set<String> builtRewards = new LinkedHashSet<>();
   private final Map<String, Double> chances = new HashMap<>();
   private final Map<String, String> rarityNames = new HashMap<>();
   private final Map<String, String> rarityKeys = new HashMap<>();

   public CrateDefinition(String name) {
      this.name = name;
   }

   public String getName() {
      return this.name;
   }

   public String getKeyName() {
      return this.keyName;
   }

   public void setKeyName(String keyName) {
      this.keyName = keyName;
   }

   public Set<String> getLocations() {
      return this.locations;
   }

   public List<String> getRewards() {
      return this.rewards;
   }

   public void addBuiltReward(String encoded, double chance, String rarityName) {
      this.rewards.add(encoded);
      this.builtRewards.add(encoded);
      this.chances.put(encoded, chance);
      this.rarityNames.put(encoded, rarityName);
   }

   public void addBuiltReward(String encoded, double chance, String rarityName, String rarityKey) {
      this.addBuiltReward(encoded, chance, rarityName);
      this.rarityKeys.put(encoded, rarityKey);
   }

   /** The rarity id from the crate file (common, rare, epic, legendary...), or empty. */
   public String getRarityKey(String encoded) {
      return this.rarityKeys.getOrDefault(encoded, "");
   }

   public boolean isBuilt(String encoded) {
      return this.builtRewards.contains(encoded);
   }

   /** True when rewards have rarity chances, so opening uses weighted odds. */
   public boolean isWeighted() {
      return !this.chances.isEmpty();
   }

   /** Chance in percent; rewards added in-game with /crate additem have none (0) on a weighted crate. */
   public double getChance(String encoded) {
      return this.chances.getOrDefault(encoded, 0.0);
   }

   public String getRarityName(String encoded) {
      return this.rarityNames.getOrDefault(encoded, "");
   }
}
