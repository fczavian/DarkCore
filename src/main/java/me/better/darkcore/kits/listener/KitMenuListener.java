package me.better.darkcore.kits.listener;

import java.util.Map;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.kits.gui.KitEditorGui;
import me.better.darkcore.kits.gui.KitMainMenuGui;
import me.better.darkcore.kits.gui.KitPreviewGui;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class KitMenuListener implements Listener {
   private final KitModule module;

   public KitMenuListener(KitModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (holder instanceof KitMainMenuGui.Holder mainHolder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            int var17 = event.getRawSlot();
            String categoryKey = mainHolder.slotToCategory.get(var17);
            if (categoryKey != null) {
               this.module.getConfig().getSound("gui-click").play(player);
               Inventory menu = this.module.getMainMenuGui().buildCategory(player, categoryKey);
               if (menu != null) {
                  player.openInventory(menu);
               }
            } else if (var17 == mainHolder.backSlot) {
               this.module.getConfig().getSound("gui-click").play(player);
               if (mainHolder.category != null && this.module.getMainMenuGui().opensDirectly(mainHolder.category)) {
                  player.closeInventory();
               } else {
                  player.openInventory(this.module.getMainMenuGui().build(player));
               }
            } else {
               String kitKey = mainHolder.slotToKit.get(var17);
               if (kitKey != null) {
                  this.module.getConfig().getSound("gui-click").play(player);
                  Kit kit = this.module.getRegistry().get(kitKey).orElse(null);
                  if (kit == null) {
                     player.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", kitKey)));
                  } else {
                     if (event.getClick() == ClickType.RIGHT) {
                        this.module.getConfig().getSound("preview-open").play(player);
                        player.openInventory(this.module.getPreviewGui().build(player, kit, mainHolder.category));
                     } else {
                        player.closeInventory();
                        this.module.getClaimService().claim(player, kit, true, true);
                     }
                  }
               }
            }
         }
      } else if (holder instanceof KitPreviewGui.Holder previewHolder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player playerx) {
            if (event.getRawSlot() == previewHolder.backSlot) {
               this.module.getConfig().getSound("gui-click").play(playerx);
               Inventory categoryMenu = previewHolder.returnCategory == null
                  ? null
                  : this.module.getMainMenuGui().buildCategory(playerx, previewHolder.returnCategory);
               if (categoryMenu != null) {
                  playerx.openInventory(categoryMenu);
               } else if (this.module.getConfig().isMainMenuEnabled()) {
                  playerx.openInventory(this.module.getMainMenuGui().build(playerx));
               } else {
                  playerx.closeInventory();
               }
            }
         }
      } else {
         if (holder instanceof KitEditorGui.Holder editorHolder) {
            if (!(event.getWhoClicked() instanceof Player playerx)) {
               event.setCancelled(true);
               return;
            }

            int slot = event.getRawSlot();
            if (slot == editorHolder.saveSlot) {
               event.setCancelled(true);
               Kit kit = this.module.getRegistry().get(editorHolder.kitName).orElse(null);
               if (kit != null) {
                  this.module.getEditorGui().save(event.getInventory(), editorHolder, kit);
                  playerx.sendMessage(this.module.getMessages().get("editor-saved", Map.of("%kit%", kit.getDisplayName())));
               }

               editorHolder.resolved = true;
               this.module.getRegistry().unlock(editorHolder.kitName);
               playerx.closeInventory();
               return;
            }

            if (slot == editorHolder.cancelSlot) {
               event.setCancelled(true);
               editorHolder.resolved = true;
               this.module.getRegistry().unlock(editorHolder.kitName);
               playerx.sendMessage(this.module.getMessages().get("editor-cancelled", Map.of("%kit%", editorHolder.kitName)));
               playerx.closeInventory();
               return;
            }

            if (editorHolder.isProtectedSlot(slot) && slot < event.getInventory().getSize()) {
               event.setCancelled(true);
            }
         }
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent event) {
      if (event.getInventory().getHolder() instanceof KitEditorGui.Holder editorHolder) {
         if (!editorHolder.resolved) {
            editorHolder.resolved = true;
            this.module.getRegistry().unlock(editorHolder.kitName);
            if (event.getPlayer() instanceof Player player) {
               player.sendMessage(this.module.getMessages().get("editor-cancelled", Map.of("%kit%", editorHolder.kitName)));
            }
         }
      }
   }
}
