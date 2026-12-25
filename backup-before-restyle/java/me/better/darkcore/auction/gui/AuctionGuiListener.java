package me.better.darkcore.auction.gui;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.auction.AuctionClaim;
import me.better.darkcore.auction.AuctionListing;
import me.better.darkcore.auction.AuctionModule;
import me.better.darkcore.auction.AuctionService;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemSerializer;
import me.better.darkcore.util.DarkGuards;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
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

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (holder instanceof AuctionGui.MainHolder
         || holder instanceof AuctionGui.MyItemsHolder
         || holder instanceof ConfirmGui.ConfirmHolder
         || holder instanceof AuctionGui.ShulkerPreviewHolder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            if (event.getClickedInventory() != null && event.getClickedInventory() == event.getInventory()) {
               if (this.module.tryClick(player)) {
                  int slot = event.getSlot();
                  if (holder instanceof AuctionGui.MainHolder mainHolder) {
                     this.handleMainClick(player, mainHolder, slot, event.isRightClick());
                  } else if (holder instanceof AuctionGui.MyItemsHolder myItemsHolder) {
                     this.handleMyItemsClick(player, myItemsHolder, slot);
                  } else if (holder instanceof ConfirmGui.ConfirmHolder confirmHolder) {
                     this.handleConfirmClick(player, confirmHolder, slot);
                  } else if (holder instanceof AuctionGui.ShulkerPreviewHolder) {
                     this.handleShulkerPreviewClick(player, slot);
                  }
               }
            }
         }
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
               player.openInventory(AuctionGui.buildMain(this.module, player, holder.page));
               break;
            case "OPEN_MY_ITEMS":
               this.module.playSound(player, "open-my-items");
               player.openInventory(AuctionGui.buildMyItems(this.module, player, 0));
               break;
            case "PREV_PAGE":
               this.module.playSound(player, "page-turn");
               this.module.setLastMainPage(player.getUniqueId(), Math.max(0, holder.page - 1));
               player.openInventory(AuctionGui.buildMain(this.module, player, holder.page - 1));
               break;
            case "NEXT_PAGE":
               this.module.playSound(player, "page-turn");
               this.module.setLastMainPage(player.getUniqueId(), holder.page + 1);
               player.openInventory(AuctionGui.buildMain(this.module, player, holder.page + 1));
         }
      } else {
         AuctionListing listing = holder.slotListings.get(slot);
         if (listing != null) {
            this.module.setLastMainPage(player.getUniqueId(), holder.page);
            if (rightClick) {
               ItemStack item = ItemSerializer.deserialize(listing.getItemData());
               if (AuctionGui.isShulker(item.getType())) {
                  player.openInventory(AuctionGui.buildShulkerPreview(this.module, item));
               }
            } else {
               this.module.pendingBuys().put(player.getUniqueId(), listing.getId());
               ItemStack item = ItemSerializer.deserialize(listing.getItemData());
               this.module.playSound(player, "open-confirm");
               player.openInventory(ConfirmGui.build(this.module, ConfirmGui.Type.BUY, item, String.valueOf(listing.getPrice()), listing.getSellerName()));
            }
         }
      }
   }

   private void handleMyItemsClick(Player player, AuctionGui.MyItemsHolder holder, int slot) {
      ConfigurationSection cfg = this.module.menu("myitems");
      String action = this.buttonAction(cfg, slot);
      if ("BACK".equals(action)) {
         this.module.playSound(player, "button-click");
         player.openInventory(AuctionGui.buildMain(this.module, player, this.module.getLastMainPage(player.getUniqueId())));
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

            player.openInventory(AuctionGui.buildMyItems(this.module, player, holder.page));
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

               player.openInventory(AuctionGui.buildMyItems(this.module, player, holder.page));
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
            if (this.module.getConfig().isActionBarEnabled()) {
               String message = this.module
                  .getConfig()
                  .getActionBarFormat()
                  .replace("{player}", player.getName())
                  .replace("{item}", pending.item().getType().name())
                  .replace("{price}", String.valueOf(pending.price()));

               for (Player online : player.getServer().getOnlinePlayers()) {
                  online.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ColorUtil.color(message)));
               }
            }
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
         if (listing == null) {
            player.sendMessage(this.module.getMessages().get("cancel.not-found"));
         } else {
            if (this.module.getService().adminRemove(listing)) {
               player.getInventory().addItem(new ItemStack[]{ItemSerializer.deserialize(listing.getItemData())});
               player.sendMessage(this.module.getMessages().get("admin.removed"));
            } else {
               player.sendMessage(this.module.getMessages().get("cancel.not-found"));
            }
         }
      }
   }

   private void handleShulkerPreviewClick(Player player, int slot) {
      ConfigurationSection cfg = this.module.menu("shulkerpreview");
      String action = this.buttonAction(cfg, slot);
      if ("BACK".equals(action)) {
         this.module.playSound(player, "button-click");
         player.openInventory(AuctionGui.buildMain(this.module, player, this.module.getLastMainPage(player.getUniqueId())));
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
