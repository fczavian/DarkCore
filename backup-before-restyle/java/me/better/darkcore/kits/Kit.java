package me.better.darkcore.kits;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.inventory.ItemStack;

public class Kit {
   private String name;
   private boolean enabled = true;
   private String displayName;
   private String permission;
   private long cooldownSeconds;
   private boolean firstJoin = false;
   private String overflowAction;
   private final List<String> commands = new ArrayList<>();
   private ItemStack[] contents = new ItemStack[36];
   private ItemStack[] armor = new ItemStack[4];
   private ItemStack offhand;

   public Kit(String name) {
      this.name = name;
      this.displayName = name;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public String getPermission() {
      return this.permission;
   }

   public void setPermission(String permission) {
      this.permission = permission;
   }

   public long getCooldownSeconds() {
      return this.cooldownSeconds;
   }

   public void setCooldownSeconds(long cooldownSeconds) {
      this.cooldownSeconds = cooldownSeconds;
   }

   public boolean isFirstJoin() {
      return this.firstJoin;
   }

   public void setFirstJoin(boolean firstJoin) {
      this.firstJoin = firstJoin;
   }

   public String getOverflowAction() {
      return this.overflowAction;
   }

   public void setOverflowAction(String overflowAction) {
      this.overflowAction = overflowAction;
   }

   public List<String> getCommands() {
      return this.commands;
   }

   public ItemStack[] getContents() {
      return this.contents;
   }

   public void setContents(ItemStack[] contents) {
      this.contents = contents;
   }

   public ItemStack[] getArmor() {
      return this.armor;
   }

   public void setArmor(ItemStack[] armor) {
      this.armor = armor;
   }

   public ItemStack getOffhand() {
      return this.offhand;
   }

   public void setOffhand(ItemStack offhand) {
      this.offhand = offhand;
   }
}
