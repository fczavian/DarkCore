package me.better.darkcore.shop.listener;

import java.util.Optional;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.gui.ShopCategoryGui;
import me.better.darkcore.shop.gui.ShopConfirmGui;
import me.better.darkcore.shop.gui.ShopMainMenuGui;
import me.better.darkcore.shop.model.ShopCategory;
import me.better.darkcore.shop.model.ShopItem;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public class ShopGuiListener implements Listener {
   private final ShopModule module;

   public ShopGuiListener(ShopModule module) {
      this.module = module;
   }

   @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (holder instanceof ShopMainMenuGui.Holder mainHolder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            String shopId = mainHolder.slotToShop.get(event.getRawSlot());
            if (shopId != null) {
               Optional<ShopCategory> category = this.module.getRegistry().getCategory(shopId);
               if (!category.isEmpty()) {
                  if (category.get().hasPermission() && !player.hasPermission(category.get().getPermission())) {
                     player.sendMessage(this.module.getMessages().get("shop.no-category-permission"));
                  } else {
                     this.module.getConfig().playSound(player, "SHOP_SELECT_ITEM");
                     player.openInventory(this.module.getCategoryGui().build(player, category.get(), 0));
                  }
               }
            }
         }
      } else if (holder instanceof ShopCategoryGui.Holder categoryHolder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player playerx) {
            Optional<ShopCategory> categoryOpt = this.module.getRegistry().getCategory(categoryHolder.categoryId);
            if (!categoryOpt.isEmpty()) {
               ShopCategory category = categoryOpt.get();
               int slot = event.getRawSlot();
               if (slot == categoryHolder.backSlot) {
                  playerx.openInventory(this.module.getMainMenuGui().build(playerx));
               } else if (slot == categoryHolder.prevPageSlot) {
                  playerx.openInventory(this.module.getCategoryGui().build(playerx, category, categoryHolder.page - 1));
               } else if (slot == categoryHolder.nextPageSlot) {
                  playerx.openInventory(this.module.getCategoryGui().build(playerx, category, categoryHolder.page + 1));
               } else {
                  String itemKey = categoryHolder.slotToItemKey.get(slot);
                  if (itemKey != null) {
                     ShopItem item = category.getItems().get(itemKey);
                     if (item != null && item.isBuyable()) {
                        playerx.openInventory(this.module.getConfirmGui().build(playerx, category, item, categoryHolder.page));
                     }
                  }
               }
            }
         }
      } else {
         if (holder instanceof ShopConfirmGui.Holder confirmHolder) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player playerxx)) {
               return;
            }

            Optional<ShopCategory> categoryOpt = this.module.getRegistry().getCategory(confirmHolder.categoryId);
            if (categoryOpt.isEmpty()) {
               return;
            }

            ShopCategory category = categoryOpt.get();
            ShopItem item = category.getItems().get(confirmHolder.itemKey);
            int slot = event.getRawSlot();
            if (slot == confirmHolder.confirmSlot && item != null) {
               int stacks = confirmHolder.stacks;
               playerxx.getScheduler().run(this.module.getPlugin(), task -> {
                  this.module.getPurchaseService().buy(playerxx, item, stacks);
                  if (playerxx.isOnline()) {
                     this.module.getConfirmGui().renderItem(event.getInventory(), confirmHolder, item);
                  }
               }, null);
               return;
            }

            if (slot == confirmHolder.cancelSlot) {
               playerxx.openInventory(this.module.getCategoryGui().build(playerxx, category, confirmHolder.returnPage));
               return;
            }

            if (item == null) {
               return;
            }

            Integer decreaseAmount = confirmHolder.decreaseSlotToAmount.get(slot);
            Integer increaseAmount = confirmHolder.increaseSlotToAmount.get(slot);
            if (decreaseAmount != null || increaseAmount != null) {
               int delta = decreaseAmount != null ? -decreaseAmount : increaseAmount;
               int quantityPerStack = Math.max(1, item.getQuantity());
               int maxStacks = Math.max(1, this.module.getConfig().getConfirmMaxTotalItems() / quantityPerStack);
               confirmHolder.stacks = Math.max(1, Math.min(maxStacks, confirmHolder.stacks + delta));
               this.module.getConfirmGui().renderItem(event.getInventory(), confirmHolder, item);
            }
         }
      }
   }
}
