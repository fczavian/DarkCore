package me.better.darkcore.rtp.queue.listener;

import me.better.darkcore.rtp.queue.RtpQueueModule;
import me.better.darkcore.rtp.queue.gui.RtpQueueMenuGui;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public class RtpQueueMenuListener implements Listener {
   private final RtpQueueModule module;

   public RtpQueueMenuListener(RtpQueueModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof RtpQueueMenuGui.Holder holder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            String action = holder.slotToAction.get(event.getRawSlot());
            if (action != null) {
               if (action.equalsIgnoreCase("join")) {
                  player.closeInventory();
                  this.module.getQueueService().join(player);
               }
            }
         }
      }
   }
}
