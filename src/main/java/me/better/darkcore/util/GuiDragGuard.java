package me.better.darkcore.util;

import java.util.Set;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

public class GuiDragGuard implements Listener {
   private static final Set<String> INPUT_MENUS = Set.of(
      "me.better.darkcore.shop.gui.ShopSellGui$Holder",
      "me.better.darkcore.essentials.command.TrashCommand$Holder",
      "me.better.darkcore.kits.gui.KitEditorGui$Holder",
      "me.better.darkcore.gifts.GiftsModule$Holder"
   );

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onDrag(InventoryDragEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (holder != null && holder.getClass().getName().startsWith("me.better.darkcore.")) {
         if (!INPUT_MENUS.contains(holder.getClass().getName())) {
            int topSize = event.getInventory().getSize();

            for (int raw : event.getRawSlots()) {
               if (raw < topSize) {
                  event.setCancelled(true);
                  return;
               }
            }
         }
      }
   }
}
