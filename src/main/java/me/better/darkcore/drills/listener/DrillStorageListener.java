package me.better.darkcore.drills.listener;

import me.better.darkcore.drills.DrillModule;
import me.better.darkcore.util.DarkFixes;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

public class DrillStorageListener implements Listener {
   private final DrillModule module;

   public DrillStorageListener(DrillModule module) {
      this.module = module;
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onClick(InventoryClickEvent event) {
      if (!DarkFixes.drillShift(this.module, event)) {
         if (event.getClickedInventory() != null) {
            if (this.isRestrictedTarget(event.getClickedInventory().getType())) {
               ItemStack moving = this.resolveMovingItem(event);
               if (moving != null && this.module.getRegistry().isDrill(moving)) {
                  event.setCancelled(true);
                  if (event.getWhoClicked() instanceof Player player) {
                     player.sendMessage(this.module.getConfig().getMessage("drill-storage-restricted"));
                  }
               }
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDrag(InventoryDragEvent event) {
      if (this.isRestrictedTarget(event.getInventory().getType())) {
         if (this.module.getRegistry().isDrill(event.getOldCursor())) {
            boolean touchesTop = event.getRawSlots().stream().anyMatch(slot -> slot < event.getView().getTopInventory().getSize());
            if (touchesTop) {
               event.setCancelled(true);
               if (event.getWhoClicked() instanceof Player player) {
                  player.sendMessage(this.module.getConfig().getMessage("drill-storage-restricted"));
               }
            }
         }
      }
   }

   private boolean isRestrictedTarget(InventoryType type) {
      return type != InventoryType.PLAYER && type != InventoryType.ENDER_CHEST && type != InventoryType.CRAFTING;
   }

   private ItemStack resolveMovingItem(InventoryClickEvent event) {
      if (event.getAction() == InventoryAction.HOTBAR_SWAP || event.getClick() == ClickType.NUMBER_KEY) {
         int hotbarButton = event.getHotbarButton();
         if (hotbarButton >= 0 && event.getWhoClicked() instanceof Player player) {
            return player.getInventory().getItem(hotbarButton);
         }
      }

      return event.getCursor() != null && !event.getCursor().getType().isAir() ? event.getCursor() : event.getCurrentItem();
   }
}
