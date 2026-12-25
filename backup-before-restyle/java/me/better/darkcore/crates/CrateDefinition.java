package me.better.darkcore.crates;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class CrateDefinition {
   private final String name;
   private String keyName;
   private final Set<String> locations = new LinkedHashSet<>();
   private final List<String> rewards = new ArrayList<>();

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
}
