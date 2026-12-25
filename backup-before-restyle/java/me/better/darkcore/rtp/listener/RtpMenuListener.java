package me.better.darkcore.rtp.listener;

import me.better.darkcore.rtp.RtpModule;
import me.better.darkcore.rtp.gui.RtpMenuGui;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public class RtpMenuListener implements Listener {
   private final RtpModule module;

   public RtpMenuListener(RtpModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof RtpMenuGui.Holder holder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            String worldName = holder.slotToWorld.get(event.getRawSlot());
            if (worldName != null) {
               World world = Bukkit.getWorld(worldName);
               if (world == null) {
                  player.sendMessage(this.module.getConfig().getMessage("world-not-found"));
               } else {
                  player.closeInventory();
                  this.module.getSearchService().requestRtp(player, world);
               }
            }
         }
      }
   }
}
