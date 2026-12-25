package me.better.darkcore.shop.gui;

import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class ShopSellGui {
   private final ShopModule module;

   public ShopSellGui(ShopModule module) {
      this.module = module;
   }

   public Inventory build(Player viewer) {
      int size = Math.max(9, (this.module.getConfig().getSellGuiSize() + 8) / 9 * 9);
      String title = ColorUtil.color(this.module.getConfig().getSellGuiTitle());
      ShopSellGui.Holder holder = new ShopSellGui.Holder();
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      this.module.getConfig().playSellSound(viewer, "open");
      return inventory;
   }

   public static class Holder implements InventoryHolder {
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
