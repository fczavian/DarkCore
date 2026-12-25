package me.better.darkcore.homes.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.homes.Home;
import me.better.darkcore.homes.HomeModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class HomeConfirmGui {
   private final HomeModule module;
   private final File file;

   public HomeConfirmGui(HomeModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("homes/menus/confirm.yml"));
   }

   public Inventory build(Player viewer, Home home, int returnPage) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      int size = Math.max(9, (yaml.getInt("size", 27) + 8) / 9 * 9);
      String title = ColorUtil.color(yaml.getString("title", "Confirm Menu"));
      HomeConfirmGui.Holder holder = new HomeConfirmGui.Holder();
      holder.homeNumber = home.getSlot();
      holder.returnPage = returnPage;
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      if (yaml.isConfigurationSection("filler")) {
         Material material = this.matchMaterial(yaml.getString("filler.material", "BLACK_STAINED_GLASS_PANE"));
         ItemStack filler = ItemBuilder.of(material).name(yaml.getString("filler.name", " ")).build();

         for (int i = 0; i < size; i++) {
            inventory.setItem(i, filler);
         }
      }

      int previewSlot = yaml.getInt("preview-slot", 13);
      if (previewSlot >= 0 && previewSlot < size) {
         Material material = this.matchMaterial(yaml.getString("items.preview.material", "PINK_BED"));
         String name = yaml.getString("items.preview.name", "&dHome #{slot}").replace("{slot}", String.valueOf(home.getSlot()));
         List<String> lore = new ArrayList<>();

         for (String line : yaml.getStringList("items.preview.lore")) {
            lore.add(
               line.replace("{world}", home.getWorld())
                  .replace("{x}", String.valueOf((int)home.getX()))
                  .replace("{y}", String.valueOf((int)home.getY()))
                  .replace("{z}", String.valueOf((int)home.getZ()))
            );
         }

         inventory.setItem(previewSlot, ItemBuilder.of(material).name(name).lore(lore).build());
      }

      int confirmSlot = yaml.getInt("items.confirm.slot", 15);
      if (confirmSlot >= 0 && confirmSlot < size) {
         Material material = this.matchMaterial(yaml.getString("items.confirm.material", "LIME_STAINED_GLASS_PANE"));
         inventory.setItem(
            confirmSlot,
            ItemBuilder.of(material).name(yaml.getString("items.confirm.name", "&aConfirm")).lore(yaml.getStringList("items.confirm.lore")).build()
         );
         holder.confirmSlot = confirmSlot;
      }

      int cancelSlot = yaml.getInt("items.cancel.slot", 11);
      if (cancelSlot >= 0 && cancelSlot < size) {
         Material material = this.matchMaterial(yaml.getString("items.cancel.material", "RED_STAINED_GLASS_PANE"));
         inventory.setItem(
            cancelSlot, ItemBuilder.of(material).name(yaml.getString("items.cancel.name", "&cCancel")).lore(yaml.getStringList("items.cancel.lore")).build()
         );
         holder.cancelSlot = cancelSlot;
      }

      return inventory;
   }

   private Material matchMaterial(String name) {
      Material material = Material.matchMaterial(name);
      return material != null ? material : Material.STONE;
   }

   public static class Holder implements InventoryHolder {
      public int homeNumber;
      public int returnPage;
      public int confirmSlot = -1;
      public int cancelSlot = -1;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
