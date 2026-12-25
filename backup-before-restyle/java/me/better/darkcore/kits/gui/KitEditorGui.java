package me.better.darkcore.kits.gui;

import java.io.File;
import java.util.HashSet;
import java.util.Set;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.kits.util.SlotUtil;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class KitEditorGui {
   private final KitModule module;
   private final File file;

   public KitEditorGui(KitModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("kits/menu/editor.yml"));
   }

   public Inventory build(Kit kit) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      int size = Math.max(9, (yaml.getInt("size", 54) + 8) / 9 * 9);
      String title = ColorUtil.color(yaml.getString("title", "Editing %kit%").replace("%kit%", kit.getDisplayName()));
      KitEditorGui.Holder holder = new KitEditorGui.Holder();
      holder.kitName = kit.getName();
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      if (yaml.isConfigurationSection("items.background")) {
         String path = "items.background";
         Material material = this.matchMaterial(yaml.getString(path + ".mat", "GRAY_STAINED_GLASS_PANE"));
         ItemStack filler = ItemBuilder.of(material).name(yaml.getString(path + ".name", "&f")).build();

         for (int slot : SlotUtil.parse(yaml.get(path + ".slots"))) {
            if (slot >= 0 && slot < size) {
               inventory.setItem(slot, filler);
               holder.protectedSlots.add(slot);
            }
         }
      }

      holder.saveSlot = this.placeButton(yaml, inventory, size, "items.save-button", holder.protectedSlots);
      holder.cancelSlot = this.placeButton(yaml, inventory, size, "items.cancel-button", holder.protectedSlots);
      int helmetSlot = yaml.getInt("items.armor-slots.helmet", 36);
      int chestplateSlot = yaml.getInt("items.armor-slots.chestplate", 37);
      int leggingsSlot = yaml.getInt("items.armor-slots.leggings", 38);
      int bootsSlot = yaml.getInt("items.armor-slots.boots", 39);
      int offhandSlot = yaml.getInt("items.armor-slots.offhand", 40);
      holder.helmetSlot = helmetSlot;
      holder.chestplateSlot = chestplateSlot;
      holder.leggingsSlot = leggingsSlot;
      holder.bootsSlot = bootsSlot;
      holder.offhandSlot = offhandSlot;
      ItemStack[] contents = kit.getContents();

      for (int i = 0; i < contents.length && i < size; i++) {
         if (!holder.protectedSlots.contains(i)) {
            inventory.setItem(i, contents[i]);
         }
      }

      ItemStack[] armor = kit.getArmor();
      this.setIfInBounds(inventory, size, helmetSlot, armor[0]);
      this.setIfInBounds(inventory, size, chestplateSlot, armor[1]);
      this.setIfInBounds(inventory, size, leggingsSlot, armor[2]);
      this.setIfInBounds(inventory, size, bootsSlot, armor[3]);
      this.setIfInBounds(inventory, size, offhandSlot, kit.getOffhand());
      return inventory;
   }

   private void setIfInBounds(Inventory inventory, int size, int slot, ItemStack item) {
      if (slot >= 0 && slot < size && item != null) {
         inventory.setItem(slot, item);
      }
   }

   private int placeButton(YamlConfiguration yaml, Inventory inventory, int size, String path, Set<Integer> protectedSlots) {
      if (!yaml.isConfigurationSection(path)) {
         return -1;
      } else {
         int slot = yaml.getInt(path + ".slot", -1);
         if (slot >= 0 && slot < size) {
            Material material = this.matchMaterial(yaml.getString(path + ".mat", "STONE"));
            ItemStack item = ItemBuilder.of(material).name(yaml.getString(path + ".name", "&f")).lore(yaml.getStringList(path + ".lore")).build();
            inventory.setItem(slot, item);
            protectedSlots.add(slot);
            return slot;
         } else {
            return -1;
         }
      }
   }

   public void save(Inventory inventory, KitEditorGui.Holder holder, Kit kit) {
      int mainSize = Math.min(36, inventory.getSize());
      ItemStack[] contents = new ItemStack[36];

      for (int i = 0; i < mainSize; i++) {
         if (!holder.protectedSlots.contains(i)) {
            contents[i] = inventory.getItem(i);
         }
      }

      kit.setContents(contents);
      ItemStack[] armor = new ItemStack[]{
         this.getSafe(inventory, holder.helmetSlot),
         this.getSafe(inventory, holder.chestplateSlot),
         this.getSafe(inventory, holder.leggingsSlot),
         this.getSafe(inventory, holder.bootsSlot)
      };
      kit.setArmor(armor);
      kit.setOffhand(this.getSafe(inventory, holder.offhandSlot));
      this.module.getRegistry().save(kit);
   }

   private ItemStack getSafe(Inventory inventory, int slot) {
      return slot >= 0 && slot < inventory.getSize() ? inventory.getItem(slot) : null;
   }

   private Material matchMaterial(String name) {
      Material material = Material.matchMaterial(name);
      return material != null ? material : Material.STONE;
   }

   public static class Holder implements InventoryHolder {
      public String kitName;
      public final Set<Integer> protectedSlots = new HashSet<>();
      public int saveSlot = -1;
      public int cancelSlot = -1;
      public int helmetSlot = -1;
      public int chestplateSlot = -1;
      public int leggingsSlot = -1;
      public int bootsSlot = -1;
      public int offhandSlot = -1;
      public boolean resolved = false;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }

      public boolean isProtectedSlot(int slot) {
         return this.protectedSlots.contains(slot);
      }
   }
}
