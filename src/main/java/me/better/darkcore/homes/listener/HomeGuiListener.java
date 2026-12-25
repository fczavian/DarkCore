package me.better.darkcore.homes.listener;

import java.util.Optional;
import me.better.darkcore.homes.Home;
import me.better.darkcore.homes.HomeModule;
import me.better.darkcore.homes.gui.HomeConfirmGui;
import me.better.darkcore.homes.gui.HomeMenuGui;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public class HomeGuiListener implements Listener {
   private final HomeModule module;

   public HomeGuiListener(HomeModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (holder instanceof HomeMenuGui.Holder menuHolder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            int slot = event.getRawSlot();
            if (slot == menuHolder.previousPageSlot) {
               this.module.getConfig().getSound("ui-click").play(player);
               player.openInventory(this.module.getMenuGui().build(player, menuHolder.page - 1));
            } else if (slot == menuHolder.nextPageSlot) {
               this.module.getConfig().getSound("ui-click").play(player);
               player.openInventory(this.module.getMenuGui().build(player, menuHolder.page + 1));
            } else {
               Integer dyeHomeNumber = menuHolder.dyeSlotToHomeNumber.get(slot);
               if (dyeHomeNumber != null) {
                  Optional<Home> home = this.findHome(player, dyeHomeNumber);
                  if (home.isPresent()) {
                     this.module.getConfig().getSound("ui-open").play(player);
                     player.openInventory(this.module.getConfirmGui().build(player, home.get(), menuHolder.page));
                  }
               } else {
                  Integer bedHomeNumber = menuHolder.bedSlotToHomeNumber.get(slot);
                  if (bedHomeNumber != null) {
                     Optional<Home> home = this.findHome(player, bedHomeNumber);
                     if (home.isEmpty()) {
                        this.module.getHomeService().setHome(player, bedHomeNumber);
                        player.closeInventory();
                     } else {
                        player.closeInventory();
                        this.module.getHomeService().teleportToHome(player, bedHomeNumber);
                     }
                  }
               }
            }
         }
      } else {
         if (holder instanceof HomeConfirmGui.Holder confirmHolder) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player playerx)) {
               return;
            }

            int slot = event.getRawSlot();
            if (slot == confirmHolder.confirmSlot) {
               this.module.getHomeService().deleteHome(playerx, confirmHolder.homeNumber);
               this.module.getConfig().getSound("ui-click").play(playerx);
               playerx.openInventory(this.module.getMenuGui().build(playerx, confirmHolder.returnPage));
            } else if (slot == confirmHolder.cancelSlot) {
               this.module.getConfig().getSound("ui-click").play(playerx);
               playerx.openInventory(this.module.getMenuGui().build(playerx, confirmHolder.returnPage));
            }
         }
      }
   }

   private Optional<Home> findHome(Player player, int number) {
      return this.module.getStorage().getHomes(player.getUniqueId()).stream().filter(home -> home.getSlot() == number).findFirst();
   }
}
