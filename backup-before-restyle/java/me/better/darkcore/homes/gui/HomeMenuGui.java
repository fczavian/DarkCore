package me.better.darkcore.homes.gui;

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.homes.Home;
import me.better.darkcore.homes.HomeModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class HomeMenuGui {
   private static final int[] BED_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16};
   private static final int[] DYE_SLOTS = new int[]{19, 20, 21, 22, 23, 24, 25};
   private final HomeModule module;
   private final File file;

   public HomeMenuGui(HomeModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("homes/menus/home.yml"));
   }

   public Inventory build(Player viewer, int page) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      int size = Math.max(9, (yaml.getInt("size", 36) + 8) / 9 * 9);
      String title = ColorUtil.color(yaml.getString("title", "Homes Menu"));
      HomeMenuGui.Holder holder = new HomeMenuGui.Holder();
      holder.page = page;
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      List<Home> homes = this.module.getStorage().getHomes(viewer.getUniqueId());
      Map<Integer, Home> bySlot = new HashMap<>();

      for (Home home : homes) {
         bySlot.put(home.getSlot(), home);
      }

      int maxHomes = this.module.getConfig().getMaxHomes(viewer);
      int startNumber = page * 7 + 1;

      for (int i = 0; i < BED_SLOTS.length; i++) {
         int homeNumber = startNumber + i;
         int bedSlot = BED_SLOTS[i];
         int dyeSlot = DYE_SLOTS[i];
         if (bedSlot < size && dyeSlot < size) {
            if (homeNumber > maxHomes) {
               inventory.setItem(bedSlot, this.buildItem(yaml, "items.home-limit", homeNumber));
               inventory.setItem(dyeSlot, this.buildItem(yaml, "items.dye-home-limit", homeNumber));
            } else {
               Home home = bySlot.get(homeNumber);
               if (home == null) {
                  inventory.setItem(bedSlot, this.buildItem(yaml, "items.home-not-set", homeNumber));
                  inventory.setItem(dyeSlot, this.buildItem(yaml, "items.dye-home-not-set", homeNumber));
               } else {
                  inventory.setItem(bedSlot, this.buildItem(yaml, "items.home-set", homeNumber));
                  inventory.setItem(dyeSlot, this.buildItem(yaml, "items.dye-home-set", homeNumber));
                  holder.dyeSlotToHomeNumber.put(dyeSlot, homeNumber);
               }

               holder.bedSlotToHomeNumber.put(bedSlot, homeNumber);
            }
         }
      }

      if (page > 0) {
         int slot = yaml.getInt("items.previous-page.slot", 27);
         if (slot >= 0 && slot < size) {
            inventory.setItem(slot, this.buildItem(yaml, "items.previous-page", -1));
            holder.previousPageSlot = slot;
         }
      }

      if ((page + 1) * 7 < maxHomes && page + 1 < this.module.getConfig().getMaxPages()) {
         int slot = yaml.getInt("items.next-page.slot", 35);
         if (slot >= 0 && slot < size) {
            inventory.setItem(slot, this.buildItem(yaml, "items.next-page", -1));
            holder.nextPageSlot = slot;
         }
      }

      return inventory;
   }

   private ItemStack buildItem(YamlConfiguration yaml, String path, int homeNumber) {
      ConfigurationSection section = yaml.getConfigurationSection(path);
      Material material = Material.STONE;
      String name = "&f";
      List<String> lore = Collections.emptyList();
      if (section != null) {
         material = this.matchMaterial(section.getString("material", "STONE"));
         name = section.getString("name", "&f");
         lore = section.getStringList("lore");
      }

      if (homeNumber > 0) {
         name = name.replace("{slot}", String.valueOf(homeNumber));
      }

      return ItemBuilder.of(material).name(name).lore(lore).build();
   }

   private Material matchMaterial(String name) {
      Material material = Material.matchMaterial(name);
      return material != null ? material : Material.STONE;
   }

   public static class Holder implements InventoryHolder {
      public int page;
      public final Map<Integer, Integer> bedSlotToHomeNumber = new HashMap<>();
      public final Map<Integer, Integer> dyeSlotToHomeNumber = new HashMap<>();
      public int previousPageSlot = -1;
      public int nextPageSlot = -1;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
