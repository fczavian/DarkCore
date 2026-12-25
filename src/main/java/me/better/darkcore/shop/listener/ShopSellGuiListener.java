package me.better.darkcore.shop.listener;

import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.gui.ShopSellGui;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;

public class ShopSellGuiListener implements Listener {
   private final ShopModule module;

   public ShopSellGuiListener(ShopModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClose(InventoryCloseEvent event) {
      if (event.getInventory().getHolder() instanceof ShopSellGui.Holder) {
         if (event.getPlayer() instanceof Player player) {
            this.module.getSellService().processClose(player, event.getInventory());
         }
      }
   }
}
