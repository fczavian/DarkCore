package me.better.darkcore.shop.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.model.ShopCategory;
import me.better.darkcore.shop.model.ShopItem;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class ShopConfirmGui {
   private final ShopModule module;

   public ShopConfirmGui(ShopModule module) {
      this.module = module;
   }

   public Inventory build(Player viewer, ShopCategory category, ShopItem item, int returnPage) {
      int size = Math.max(9, (this.module.getConfig().getConfirmGuiSize() + 8) / 9 * 9);
      String title = ColorUtil.color(this.module.getConfig().getConfirmGuiTitle());
      ShopConfirmGui.Holder holder = new ShopConfirmGui.Holder();
      holder.categoryId = category.getId();
      holder.itemKey = item.getId();
      holder.returnPage = returnPage;
      holder.stacks = 1;
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      Material fillMaterial = this.matchMaterial(this.module.getConfig().getConfirmFillMaterial());
      ItemStack filler = ItemBuilder.of(fillMaterial).name(this.module.getConfig().getConfirmFillName()).build();

      for (int i = 0; i < size; i++) {
         inventory.setItem(i, filler);
      }

      holder.itemSlot = this.module.getConfig().getConfirmItemSlot();
      holder.confirmSlot = this.placeButton(inventory, size, this.module.getConfig().getConfirmButtonSection());
      holder.cancelSlot = this.placeButton(inventory, size, this.module.getConfig().getCancelButtonSection());
      if (this.isStackable(item)) {
         for (Map<?, ?> raw : this.module.getConfig().getConfirmDecreaseButtons()) {
            this.placeStepButton(inventory, size, raw, holder.decreaseSlotToAmount);
         }

         for (Map<?, ?> raw : this.module.getConfig().getConfirmIncreaseButtons()) {
            this.placeStepButton(inventory, size, raw, holder.increaseSlotToAmount);
         }
      }

      this.renderItem(inventory, holder, item);
      return inventory;
   }

   public void renderItem(Inventory inventory, ShopConfirmGui.Holder holder, ShopItem item) {
      if (holder.itemSlot >= 0 && holder.itemSlot < inventory.getSize()) {
         ItemStack icon = item.toDisplayItem();
         icon.setAmount(Math.min(64, Math.max(1, holder.stacks)));
         ItemMeta meta = icon.getItemMeta();
         if (meta != null) {
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) {
               lore.addAll(meta.getLore());
            }

            int totalItems = item.getQuantity() * holder.stacks;
            double totalPrice = item.getBuyPrice() * holder.stacks;

            for (String line : this.module.getConfig().getConfirmQuantityLoreFormat()) {
               lore.add(
                  ColorUtil.color(
                     line.replace("%stacks%", String.valueOf(holder.stacks))
                        .replace("%total_items%", String.valueOf(totalItems))
                        .replace("%total_price%", this.format(totalPrice))
                  )
               );
            }

            meta.setLore(lore);
            icon.setItemMeta(meta);
         }

         inventory.setItem(holder.itemSlot, icon);
      }
   }

   private void placeStepButton(Inventory inventory, int size, Map<?, ?> raw, Map<Integer, Integer> slotToAmount) {
      int slot = this.intValue(raw.get("slot"), -1);
      int amount = this.intValue(raw.get("amount"), 1);
      if (slot >= 0 && slot < size && amount > 0) {
         Object materialRaw = raw.get("material");
         Material material = this.matchMaterial(materialRaw != null ? String.valueOf(materialRaw) : "STONE");
         Object nameRaw = raw.get("name");
         String name = nameRaw != null ? String.valueOf(nameRaw) : "&f";
         List<String> lore = new ArrayList<>();
         Object var13 = raw.get("lore");
         if (var13 instanceof List) {
            for (Object line : (List)var13) {
               lore.add(String.valueOf(line));
            }
         }

         ItemStack item = ItemBuilder.of(material).name(name).lore(lore).build();
         inventory.setItem(slot, item);
         slotToAmount.put(slot, amount);
      }
   }

   private boolean isStackable(ShopItem item) {
      return item.toDisplayItem().getMaxStackSize() > 1;
   }

   private int intValue(Object raw, int fallback) {
      return raw instanceof Number number ? number.intValue() : fallback;
   }

   private int placeButton(Inventory inventory, int size, ConfigurationSection section) {
      if (section == null) {
         return -1;
      } else {
         int slot = section.getInt("slot", -1);
         if (slot >= 0 && slot < size) {
            Material material = this.matchMaterial(section.getString("material", "STONE"));
            ItemStack item = ItemBuilder.of(material).name(section.getString("name", "&f")).lore(section.getStringList("lore")).build();
            inventory.setItem(slot, item);
            return slot;
         } else {
            return -1;
         }
      }
   }

   private String format(double value) {
      return value == Math.floor(value) ? String.valueOf((long)value) : String.valueOf(value);
   }

   private Material matchMaterial(String name) {
      Material material = Material.matchMaterial(name);
      return material != null ? material : Material.STONE;
   }

   public static class Holder implements InventoryHolder {
      public String categoryId;
      public String itemKey;
      public int returnPage;
      public int stacks = 1;
      public int itemSlot = -1;
      public int confirmSlot = -1;
      public int cancelSlot = -1;
      public final Map<Integer, Integer> decreaseSlotToAmount = new HashMap<>();
      public final Map<Integer, Integer> increaseSlotToAmount = new HashMap<>();
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
