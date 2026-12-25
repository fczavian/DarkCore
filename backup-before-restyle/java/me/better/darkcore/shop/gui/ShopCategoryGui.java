package me.better.darkcore.shop.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.model.ShopCategory;
import me.better.darkcore.shop.model.ShopItem;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import me.better.darkcore.util.TitlePages;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class ShopCategoryGui {
   private final ShopModule module;

   public ShopCategoryGui(ShopModule module) {
      this.module = module;
   }

   public Inventory build(Player viewer, ShopCategory category, int page) {
      File file = new File(this.module.getPlugin().getDataFolder(), ConfigPaths.map("shop/shops/" + category.getId() + ".yml"));
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      int size = category.getSize();
      String title = ColorUtil.color(TitlePages.formatShop(category.getTitle(), category, page));
      ShopCategoryGui.Holder holder = new ShopCategoryGui.Holder();
      holder.categoryId = category.getId();
      holder.page = page;
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      if (yaml.isConfigurationSection("fillItem")) {
         Material material = this.matchMaterial(yaml.getString("fillItem.material", "BLACK_STAINED_GLASS_PANE"));
         ItemStack filler = ItemBuilder.of(material).name(yaml.getString("fillItem.name", " ")).build();

         for (int slot : yaml.getIntegerList("fillItem.slot")) {
            if (slot >= 0 && slot < size) {
               inventory.setItem(slot, filler);
            }
         }
      }

      int[] slots = category.getItemSlots();
      List<ShopItem> items = new ArrayList<>(category.getItems().values());
      int perPage = Math.max(1, slots.length);
      int start = page * perPage;

      for (int i = 0; i < slots.length; i++) {
         int index = start + i;
         if (index >= items.size()) {
            break;
         }

         int slotx = slots[i];
         if (slotx >= 0 && slotx < size) {
            ShopItem item = items.get(index);
            inventory.setItem(slotx, this.buildDisplayItem(item));
            holder.slotToItemKey.put(slotx, item.getId());
         }
      }

      if (yaml.isConfigurationSection("navigation.backButton")) {
         int slotx = yaml.getInt("navigation.backButton.slot", -1);
         if (slotx >= 0 && slotx < size) {
            this.placeBackButton(inventory, slotx);
            holder.backSlot = slotx;
         }
      }

      if (page > 0 && yaml.isConfigurationSection("navigation.prevPage")) {
         int slotx = yaml.getInt("navigation.prevPage.slot", -1);
         if (slotx >= 0 && slotx < size) {
            inventory.setItem(slotx, this.navButton(yaml, "navigation.prevPage"));
            holder.prevPageSlot = slotx;
         }
      }

      if (start + perPage < items.size() && yaml.isConfigurationSection("navigation.nextPage")) {
         int slotx = yaml.getInt("navigation.nextPage.slot", -1);
         if (slotx >= 0 && slotx < size) {
            inventory.setItem(slotx, this.navButton(yaml, "navigation.nextPage"));
            holder.nextPageSlot = slotx;
         }
      }

      this.module.getConfig().playSound(viewer, "SHOP_OPEN");
      return inventory;
   }

   private ItemStack navButton(YamlConfiguration yaml, String path) {
      Material material = this.matchMaterial(yaml.getString(path + ".material", "ARROW"));
      String name = yaml.getString(path + ".name", "&f");
      List<String> lore = yaml.get(path + ".lore") instanceof String single ? List.of(single) : yaml.getStringList(path + ".lore");
      return ItemBuilder.of(material).name(name).lore(lore).build();
   }

   private void placeBackButton(Inventory inventory, int slot) {
      Material material = this.matchMaterial(this.module.getConfig().getBackButtonMaterial());
      ItemStack item = ItemBuilder.of(material).name(this.module.getConfig().getBackButtonName()).lore(this.module.getConfig().getBackButtonLore()).build();
      inventory.setItem(slot, item);
   }

   private ItemStack buildDisplayItem(ShopItem item) {
      ItemStack display = item.toDisplayItem();
      ItemMeta meta = display.getItemMeta();
      if (meta != null) {
         if (item.getName() != null && !item.getName().isBlank()) {
            meta.setDisplayName(ColorUtil.color(item.getName()));
         }

         boolean isDummy = !item.isBuyable() && !item.isSellable();
         if (isDummy) {
            meta.setLore(new ArrayList());
            meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
         } else {
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) {
               lore.addAll(meta.getLore());
            }

            for (String line : this.module.getConfig().getBuyLoreFormat()) {
               lore.add(
                  ColorUtil.color(
                     line.replace("%buy_price%", this.format(item.getBuyPrice()))
                        .replace("%sell_price%", this.format(item.getSellPrice()))
                        .replace("%quantity%", String.valueOf(item.getQuantity()))
                  )
               );
            }

            meta.setLore(lore);
         }

         display.setItemMeta(meta);
      }

      return display;
   }

   private String format(double value) {
      if (value < 0.0) {
         return "N/A";
      } else {
         return value == Math.floor(value) ? String.valueOf((long)value) : String.valueOf(value);
      }
   }

   private Material matchMaterial(String name) {
      Material material = Material.matchMaterial(name);
      return material != null ? material : Material.STONE;
   }

   public static class Holder implements InventoryHolder {
      public String categoryId;
      public int page;
      public final Map<Integer, String> slotToItemKey = new HashMap<>();
      public int backSlot = -1;
      public int prevPageSlot = -1;
      public int nextPageSlot = -1;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
