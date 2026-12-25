package me.better.darkcore.coinflip.listener;

import me.better.darkcore.coinflip.CoinflipModule;
import me.better.darkcore.coinflip.gui.CoinflipAnimationGui;
import me.better.darkcore.coinflip.gui.CoinflipMenuGui;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public class CoinflipGuiListener implements Listener {
   private final CoinflipModule module;

   public CoinflipGuiListener(CoinflipModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof CoinflipAnimationGui.Holder) {
         event.setCancelled(true);
      } else if (event.getInventory().getHolder() instanceof CoinflipMenuGui.Holder holder) {
         event.setCancelled(true);
         if (event.getClickedInventory() != null && event.getWhoClicked() instanceof Player player) {
            int var7 = event.getRawSlot();
            if (holder.slotEntryIds.containsKey(var7)) {
               int id = holder.slotEntryIds.get(var7);
               this.module.getService().get(id).ifPresent(entry -> {
                  if (entry.getCreator().equals(player.getUniqueId())) {
                     this.module.getService().cancel(player);
                  } else {
                     this.module.getService().join(player, id);
                  }
               });
            } else {
               if (var7 == holder.statsSlot) {
                  this.module.getConfig().getSound("refresh").play(player);
                  player.openInventory(this.module.getMenuGui().build(player, holder.page));
               } else if (var7 == holder.nextSlot) {
                  this.module.getConfig().getSound("next-page").play(player);
                  player.openInventory(this.module.getMenuGui().build(player, holder.page + 1));
               } else if (var7 == holder.previousSlot) {
                  this.module.getConfig().getSound("previous-page").play(player);
                  player.openInventory(this.module.getMenuGui().build(player, holder.page - 1));
               } else if (var7 == holder.refreshSlot) {
                  this.module.getConfig().getSound("refresh").play(player);
                  player.openInventory(this.module.getMenuGui().build(player, holder.page));
               }
            }
         }
      }
   }
}
