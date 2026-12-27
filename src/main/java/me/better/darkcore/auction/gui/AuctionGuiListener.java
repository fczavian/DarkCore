package me.better.darkcore.auction.gui;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.auction.AuctionClaim;
import me.better.darkcore.auction.AuctionListing;
import me.better.darkcore.auction.AuctionModule;
import me.better.darkcore.auction.AuctionService;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.ItemSerializer;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class AuctionGuiListener implements Listener {
   private final AuctionModule module;
   private final Map<UUID, Boolean> resolved = Collections.synchronizedMap(new HashMap<>());

   public AuctionGuiListener(AuctionModule module) {
      this.module = module;
   }

   @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (holder instanceof AuctionGui.MainHolder
         || holder instanceof AuctionGui.MyItemsHolder
         || holder instanceof ConfirmGui.ConfirmHolder
         || holder instanceof AuctionGui.ShulkerPreviewHolder) {
         event.setCancelled(true);
         if (!(event.getWhoClicked() instanceof Player player) || event.getRawSlot() < 0
            || event.getRawSlot() >= event.getInventory().getSize()) return;
         int slot = event.getRawSlot();
         ClickType click = event.getClick();
         boolean shifted = click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT;
         if (!shifted && click != ClickType.LEFT && click != ClickType.RIGHT) return;
         if (!(holder instanceof AuctionGui.ShulkerPreviewHolder) && !module.tryClick(player)) return;
         FoliaTasks.entity(this.module.getPlugin(), player, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() != holder) return;
            boolean adminOnly = holder instanceof AuctionGui.MainHolder main && main.view.admin()
               || holder instanceof AuctionGui.ShulkerPreviewHolder preview && preview.back != null && preview.back.admin()
               || holder instanceof ConfirmGui.ConfirmHolder confirm && confirm.type == ConfirmGui.Type.ADMIN_REMOVE;
            if (!player.hasPermission("darkcore.auction.use") || adminOnly && !player.hasPermission("darkcore.auction.admin")) {
               player.closeInventory();
               player.sendMessage(this.module.getMessages().get("admin.no-permission"));
               return;
            }
            boolean myShulker = click == ClickType.RIGHT && holder instanceof AuctionGui.MyItemsHolder
               && holder.getInventory().getItem(slot) != null && AuctionGui.isShulker(holder.getInventory().getItem(slot).getType());
            if (shifted || myShulker) {
               if (holder instanceof AuctionGui.ShulkerPreviewHolder preview) {
                  if (click == ClickType.SHIFT_RIGHT) {
                     preview.pinned = true;
                     player.sendActionBar(net.kyori.adventure.text.Component.text("Preview pinned • Hover to inspect", net.kyori.adventure.text.format.NamedTextColor.AQUA));
                  }
               } else if (holder instanceof AuctionGui.MainHolder main) {
                  var listing = main.slotListings.get(slot);
                  if (listing != null) openPreview(player, listing.getItemData(), main.view, -1, click == ClickType.SHIFT_RIGHT);
               } else if (holder instanceof AuctionGui.MyItemsHolder items) {
                  var listing = items.slotListings.get(slot);
                  var claim = items.slotClaims.get(slot);
                  if (listing != null) openPreview(player, listing.getItemData(), items.back, items.page, myShulker || click == ClickType.SHIFT_RIGHT);
                  else if (claim != null && claim.getType() != AuctionClaim.Type.MONEY)
                     openPreview(player, claim.getItemData(), items.back, items.page, myShulker || click == ClickType.SHIFT_RIGHT);
               }
               return;
            }
            if (holder instanceof AuctionGui.MainHolder main) {
               this.handleMainClick(player, main, slot, click == ClickType.RIGHT);
            } else if (holder instanceof AuctionGui.MyItemsHolder items) {
               this.handleMyItemsClick(player, items, slot);
            } else if (holder instanceof ConfirmGui.ConfirmHolder confirm) {
               this.handleConfirmClick(player, confirm, slot);
            } else if (holder instanceof AuctionGui.ShulkerPreviewHolder preview) {
               this.handleShulkerPreviewClick(player, preview, slot);
            }
         });
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent event) {
      if (event.getInventory().getHolder() instanceof ConfirmGui.ConfirmHolder confirmHolder) {
         if (event.getPlayer() instanceof Player player) {
            UUID var9 = player.getUniqueId();
            if (!Boolean.TRUE.equals(this.resolved.remove(var9))) {
               if (confirmHolder.type == ConfirmGui.Type.SELL) {
                  AuctionModule.PendingSell pending = this.module.pendingSells().remove(var9);
                  if (pending != null) {
                     for (ItemStack overflow : player.getInventory().addItem(new ItemStack[]{pending.item()}).values()) {
                        DarkGuards.drop(player.getWorld(), player.getLocation(), overflow);
                     }
                  }
               } else if (confirmHolder.type == ConfirmGui.Type.ADMIN_REMOVE) {
                  this.module.pendingAdminRemoves().remove(var9);
               } else {
                  this.module.pendingBuys().remove(var9);
               }
            }
         }
      }
   }

   private void handleMainClick(Player player, AuctionGui.MainHolder holder, int slot, boolean rightClick) {
      ConfigurationSection cfg = this.module.menu("main");
      String action = this.buttonAction(cfg, slot);
      if (action != null) {
         switch (action) {
            case "REFRESH":
               this.module.playSound(player, "button-click");
               player.openInventory(AuctionGui.buildMain(this.module, player, holder.view.refresh()));
               break;
            case "OPEN_MY_ITEMS":
               this.module.playSound(player, "open-my-items");
               player.openInventory(AuctionGui.buildMyItems(this.module, player, 0, holder.view));
               break;
            case "PREV_PAGE":
            case "NEXT_PAGE":
               this.module.playSound(player, "page-turn");
               int page = holder.page + ("PREV_PAGE".equals(action) ? -1 : 1);
               player.openInventory(AuctionGui.buildMain(this.module, player, holder.view.at(page)));
         }
      } else {
         AuctionListing listing = holder.slotListings.get(slot);
         if (listing != null) {
            if (rightClick) {
               openPreview(player, listing.getItemData(), holder.view, -1, true);
            } else if (holder.view.admin()) {
               ConfirmGui.openRemoval(this.module, player, listing, holder.view);
            } else {
               ItemStack item = ItemSerializer.deserialize(listing.getItemData());
               var menu = ConfirmGui.build(this.module, ConfirmGui.Type.BUY, item, String.valueOf(listing.getPrice()), listing.getSellerName());
               if (holder.view.matches() != null) ((ConfirmGui.ConfirmHolder)menu.getHolder()).back = holder.view;
               this.module.playSound(player, "open-confirm");
               if (player.openInventory(menu) != null) this.module.pendingBuys().put(player.getUniqueId(), listing.getId());
            }
         }
      }
   }

   private void handleMyItemsClick(Player player, AuctionGui.MyItemsHolder holder, int slot) {
      ConfigurationSection cfg = this.module.menu("myitems");
      String action = this.buttonAction(cfg, slot);
      if ("BACK".equals(action)) {
         this.module.playSound(player, "button-click");
         player.openInventory(AuctionGui.buildMain(this.module, player, holder.back));
      } else {
         AuctionListing listing = holder.slotListings.get(slot);
         if (listing != null) {
            boolean cancelled = this.module.getService().cancel(player, listing);
            if (cancelled) {
               this.module.playSound(player, "cancel-listing");
               player.sendMessage(this.module.getMessages().get("cancel.success"));
            } else {
               this.module.playSound(player, "error");
               player.sendMessage(this.module.getMessages().get("cancel.not-found"));
            }

            player.openInventory(AuctionGui.buildMyItems(this.module, player, holder.page, holder.back));
         } else {
            AuctionClaim claim = holder.slotClaims.get(slot);
            if (claim != null) {
               AuctionService.ClaimResult result = this.module.getService().claim(player, claim);
               switch (result) {
                  case ITEM_SUCCESS:
                     this.module.playSound(player, "claim-item");
                     player.sendMessage(this.module.getMessages().get("claim.item-success"));
                     break;
                  case MONEY_SUCCESS:
                     this.module.playSound(player, "claim-money");
                     player.sendMessage(this.module.getMessages().get("claim.money-success", Map.of("{amount}", String.valueOf(claim.getAmount()))));
                     break;
                  case INVENTORY_FULL:
                     this.module.playSound(player, "error");
                     player.sendMessage(this.module.getMessages().get("claim.inventory-full"));
                     break;
                  case NOT_FOUND:
                     this.module.playSound(player, "error");
               }

               player.openInventory(AuctionGui.buildMyItems(this.module, player, holder.page, holder.back));
            }
         }
      }
   }

   private void handleConfirmClick(Player player, ConfirmGui.ConfirmHolder holder, int slot) {
      ConfigurationSection cfg = this.module.menu("confirm");
      String action = this.buttonAction(cfg, slot);
      if (action != null) {
         UUID uuid = player.getUniqueId();
         if ("CANCEL".equals(action)) {
            this.resolved.put(uuid, true);
            this.module.playSound(player, "button-click");
            player.closeInventory();
            switch (holder.type) {
               case SELL:
                  AuctionModule.PendingSell pending = this.module.pendingSells().remove(uuid);
                  if (pending != null) {
                     this.giveBack(player, pending.item());
                  }
                  break;
               case ADMIN_REMOVE:
                  this.module.pendingAdminRemoves().remove(uuid);
                  break;
               case BUY:
                  this.module.pendingBuys().remove(uuid);
            }
            if (holder.back != null) player.openInventory(AuctionGui.buildMain(this.module, player, holder.back));
         } else if ("CONFIRM".equals(action)) {
            this.resolved.put(uuid, true);
            switch (holder.type) {
               case SELL:
                  this.confirmSell(player);
                  break;
               case ADMIN_REMOVE:
                  this.confirmAdminRemove(player);
                  break;
               case BUY:
                  this.confirmBuy(player);
            }

            player.closeInventory();
            if (holder.back != null) player.openInventory(AuctionGui.buildMain(this.module, player, holder.back));
         }
      }
   }

   private void confirmSell(Player player) {
      AuctionModule.PendingSell pending = this.module.pendingSells().remove(player.getUniqueId());
      if (pending != null) {
         AuctionService.SellResult result = this.module.getService().sell(player, pending.item(), pending.price());
         if (result == AuctionService.SellResult.SUCCESS) {
            this.module.playSound(player, "list-success");
            player.sendMessage(
               this.module.getMessages().get("sell.success", Map.of("{item}", pending.item().getType().name(), "{price}", String.valueOf(pending.price())))
            );
            this.module.broadcastListing(player, pending.item(), pending.price());
         } else {
            this.module.playSound(player, "error");
            this.giveBack(player, pending.item());
            this.module.sendSellError(player, result, pending.price());
         }
      }
   }

   private void giveBack(Player player, ItemStack item) {
      for (ItemStack overflow : player.getInventory().addItem(new ItemStack[]{item}).values()) {
         DarkGuards.drop(player.getWorld(), player.getLocation(), overflow);
      }
   }

   private void confirmBuy(Player player) {
      Integer listingId = this.module.pendingBuys().remove(player.getUniqueId());
      if (listingId != null) {
         AuctionListing listing = this.module.getService().getListing(listingId);
         AuctionService.BuyResult result = this.module.getService().buy(player, listing);
         switch (result) {
            case SUCCESS:
            case ITEM_SAVED_TO_CLAIMS:
               this.module.playSound(player, "purchase-success");
               ItemStack item = ItemSerializer.deserialize(listing.getItemData());
               player.sendMessage(
                  this.module.getMessages().get("buy.success", Map.of("{item}", item.getType().name(), "{price}", String.valueOf(listing.getPrice())))
               );
               this.module.broadcastActionBar(this.module.getConfig().getActionBarBoughtFormat(), player, item, listing.getPrice());
               if (result == AuctionService.BuyResult.ITEM_SAVED_TO_CLAIMS) {
                  player.sendMessage(this.module.getMessages().get("buy.item-saved-claims"));
               }
               break;
            case INSUFFICIENT_FUNDS:
               this.module.playSound(player, "purchase-fail");
               player.sendMessage(this.module.getMessages().get("buy.insufficient-funds", Map.of("{price}", String.valueOf(listing.getPrice()))));
               break;
            case OWN_LISTING:
               this.module.playSound(player, "purchase-fail");
               player.sendMessage(this.module.getMessages().get("buy.own-listing"));
               break;
            case ALREADY_SOLD:
            case NOT_FOUND:
               this.module.playSound(player, "purchase-fail");
               player.sendMessage(this.module.getMessages().get("buy.already-sold"));
         }
      }
   }

   private void confirmAdminRemove(Player player) {
      Integer listingId = this.module.pendingAdminRemoves().remove(player.getUniqueId());
      if (listingId != null) {
         AuctionListing listing = this.module.getService().getListing(listingId);
         if (listing == null || listing.isSold() || listing.isExpired()) {
            player.sendMessage(this.module.getMessages().get("cancel.not-found"));
         } else {
            ItemStack item = ItemSerializer.deserialize(listing.getItemData());
            int empty = player.getInventory().firstEmpty();
            if (empty < 0 || empty >= player.getInventory().getStorageContents().length || item.getAmount() > item.getMaxStackSize()) {
               player.sendMessage(this.module.getMessages().get("claim.inventory-full"));
               return;
            }
            if (this.module.getService().adminRemove(listing)) {
               player.getInventory().setItem(empty, item);
               player.sendMessage(this.module.getMessages().get("admin.removed"));
            } else {
               player.sendMessage(this.module.getMessages().get("cancel.not-found"));
            }
         }
      }
   }

   private void openPreview(Player player, String data, AuctionGui.View back, int myPage, boolean pinned) {
      ItemStack item = ItemSerializer.deserialize(data);
      if (item == null || !AuctionGui.isShulker(item.getType())) return;
      var inventory = AuctionGui.buildShulkerPreview(module, item, back);
      var preview = (AuctionGui.ShulkerPreviewHolder)inventory.getHolder();
      preview.myPage = myPage;
      preview.pinned = pinned;
      if (player.openInventory(inventory) == null || pinned) return;
      player.sendActionBar(net.kyori.adventure.text.Component.text("Quick preview • Shift + right-click to pin", net.kyori.adventure.text.format.NamedTextColor.YELLOW));
      FoliaTasks.entityLater(module.getPlugin(), player, () -> {
         if (preview.shouldReturn(player.getOpenInventory().getTopInventory().getHolder())) {
            returnFromPreview(player, preview);
         }
      }, 80L);
   }

   private void returnFromPreview(Player player, AuctionGui.ShulkerPreviewHolder holder) {
      if (!player.hasPermission("darkcore.auction.use") || holder.back != null && holder.back.admin()
         && !player.hasPermission("darkcore.auction.admin")) {
         player.closeInventory();
         return;
      }
      if (holder.myPage >= 0) player.openInventory(AuctionGui.buildMyItems(module, player, holder.myPage, holder.back));
      else if (holder.back != null) player.openInventory(AuctionGui.buildMain(module, player, holder.back));
      else player.openInventory(AuctionGui.buildMain(module, player, module.getLastMainPage(player.getUniqueId())));
   }

   private void handleShulkerPreviewClick(Player player, AuctionGui.ShulkerPreviewHolder holder, int slot) {
      ConfigurationSection cfg = this.module.menu("shulkerpreview");
      String action = this.buttonAction(cfg, slot);
      if ("BACK".equals(action)) {
         this.module.playSound(player, "button-click");
         returnFromPreview(player, holder);
      }
   }

   private String buttonAction(ConfigurationSection cfg, int slot) {
      ConfigurationSection buttons = cfg.getConfigurationSection("buttons");
      if (buttons == null) {
         return null;
      } else {
         for (String key : buttons.getKeys(false)) {
            ConfigurationSection button = buttons.getConfigurationSection(key);
            if (button != null && button.getInt("slot") == slot) {
               return button.getString("action");
            }
         }

         return null;
      }
   }
}
