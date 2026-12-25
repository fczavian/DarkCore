package me.better.darkcore.crates;

public class KeyDefinition {
   private final String name;
   private String displayName;
   private boolean physical;
   private String itemTemplate;

   public KeyDefinition(String name, String displayName) {
      this.name = name;
      this.displayName = displayName;
   }

   public String getName() {
      return this.name;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public boolean isPhysical() {
      return this.physical;
   }

   public void setPhysical(boolean physical) {
      this.physical = physical;
   }

   public String getItemTemplate() {
      return this.itemTemplate;
   }

   public void setItemTemplate(String itemTemplate) {
      this.itemTemplate = itemTemplate;
   }
}
