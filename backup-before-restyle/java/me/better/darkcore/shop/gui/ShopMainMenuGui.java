package me.better.darkcore.shop.gui;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.util.ShopSoundUtil;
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

public class ShopMainMenuGui {
   private final ShopModule module;
   private final File file;

   public ShopMainMenuGui(ShopModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("shop/main.yml"));
   }

   public Inventory build(Player viewer) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      int size = Math.max(9, (yaml.getInt("shopMenuSize", 36) + 8) / 9 * 9);
      String title = ColorUtil.color(yaml.getString("title", "Shop Menu"));
      ShopMainMenuGui.Holder holder = new ShopMainMenuGui.Holder();
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      if (yaml.isConfigurationSection("shopMenuFillItem")) {
         Material material = this.matchMaterial(yaml.getString("shopMenuFillItem.material", "BLACK_STAINED_GLASS_PANE"));
         ItemStack filler = ItemBuilder.of(material).name(yaml.getString("shopMenuFillItem.name", " ")).build();

         for (int slot : yaml.getIntegerList("shopMenuFillItem.slot")) {
            if (slot >= 0 && slot < size) {
               inventory.setItem(slot, filler);
            }
         }
      }

      if (yaml.isConfigurationSection("shopMenuItems")) {
         for (String key : yaml.getConfigurationSection("shopMenuItems").getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection("shopMenuItems." + key);
            if (section != null) {
               int slotx = section.getInt("slot", -1);
               String shopId = section.getString("shop");
               if (slotx >= 0 && slotx < size && shopId != null) {
                  Material material = this.matchMaterial(section.getString("item.material", "STONE"));
                  int quantity = Math.max(1, section.getInt("item.quantity", 1));
                  String name = section.getString("item.name", "&f");
                  ItemStack item = ItemBuilder.of(material).amount(quantity).name(name).lore(section.getStringList("item.lore")).build();
                  inventory.setItem(slotx, item);
                  holder.slotToShop.put(slotx, shopId);
               }
            }
         }
      }

      ShopSoundUtil.play(viewer, yaml, "sounds.MAIN_MENU_OPEN");
      return inventory;
   }

   private Material matchMaterial(String name) {
      Material material = Material.matchMaterial(name);
      return material != null ? material : Material.STONE;
   }

   public static class Holder implements InventoryHolder {
      public final Map<Integer, String> slotToShop = new HashMap<>();
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
