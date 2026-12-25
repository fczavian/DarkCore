package me.better.darkcore.auction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import me.better.darkcore.auction.gui.AuctionGui;
import me.better.darkcore.auction.gui.ConfirmGui;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemSerializer;
import me.better.darkcore.util.NumberFormatUtil;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class AuctionCommand implements CommandExecutor, TabCompleter {
   private final AuctionModule module;

   public AuctionCommand(AuctionModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (!player.hasPermission("darkcore.auction.use")) {
            sender.sendMessage(this.module.getMessages().get("admin.no-permission"));
            return true;
         } else if (args.length == 0) {
            this.module.playSound(player, "open-ah");
            player.openInventory(AuctionGui.buildMain(this.module, player, this.module.getLastMainPage(player.getUniqueId())));
            return true;
         } else {
            String var6 = args[0].toLowerCase();
            switch (var6) {
               case "sell":
                  this.handleSell(player, args);
                  break;
               case "myitems":
                  this.module.playSound(player, "open-my-items");
                  player.openInventory(AuctionGui.buildMyItems(this.module, player, 0));
                  break;
               case "search":
                  this.handleSearch(player, args);
                  break;
               case "claimall":
                  this.handleClaimAll(player);
                  break;
               case "admin":
                  this.handleAdmin(player, args);
                  break;
               default:
                  player.sendMessage(this.module.getMessages().get("errors.generic"));
            }

            return true;
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("errors.player-only"));
         return true;
      }
   }

   private void handleSell(Player player, String[] args) {
      DarkGuards.closePendingSell(this.module, player);
      if (args.length < 2) {
         player.sendMessage(this.module.getMessages().get("sell.no-item"));
      } else {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && !hand.getType().isAir()) {
            double price;
            try {
               price = NumberFormatUtil.parseAmount(args[1]);
            } catch (NumberFormatException var8) {
               player.sendMessage(this.module.getMessages().get("sell.invalid-price-format"));
               return;
            }

            AuctionService.SellResult validation = this.validateSell(player, hand, price);
            if (validation != AuctionService.SellResult.SUCCESS) {
               this.sendSellError(player, validation, price);
            } else {
               ItemStack pending = hand.clone();
               player.getInventory().setItemInMainHand(null);
               this.module.pendingSells().put(player.getUniqueId(), new AuctionModule.PendingSell(pending, price));
               this.module.playSound(player, "open-confirm");
               player.openInventory(ConfirmGui.build(this.module, ConfirmGui.Type.SELL, pending, String.valueOf(price), null));
            }
         } else {
            player.sendMessage(this.module.getMessages().get("sell.no-item"));
         }
      }
   }

   private AuctionService.SellResult validateSell(Player player, ItemStack item, double price) {
      if (player.getGameMode() == GameMode.CREATIVE) {
         return AuctionService.SellResult.CREATIVE_MODE;
      } else {
         return !(price < this.module.getConfig().getMinPrice()) && !(price > this.module.getConfig().getMaxPrice())
            ? AuctionService.SellResult.SUCCESS
            : AuctionService.SellResult.INVALID_PRICE;
      }
   }

   private void sendSellError(Player player, AuctionService.SellResult result, double price) {
      this.module.sendSellError(player, result, price);
   }

   private void handleSearch(Player player, String[] args) {
      if (args.length < 2) {
         player.sendMessage(this.module.getMessages().get("search.usage"));
      } else {
         String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).toLowerCase();
         List<AuctionListing> matches = new ArrayList<>();

         for (AuctionListing listing : this.module.getService().getActiveListings()) {
            ItemStack item = ItemSerializer.deserialize(listing.getItemData());
            String name = item.getItemMeta() != null && item.getItemMeta().hasDisplayName()
               ? ColorUtil.strip(item.getItemMeta().getDisplayName())
               : item.getType().name();
            if (name.toLowerCase().contains(query)) {
               matches.add(listing);
            }
         }

         if (matches.isEmpty()) {
            player.sendMessage(this.module.getMessages().get("search.no-results", Map.of("{query}", query)));
         } else {
            for (AuctionListing listingx : matches) {
               ItemStack item = ItemSerializer.deserialize(listingx.getItemData());
               String name = item.getItemMeta() != null && item.getItemMeta().hasDisplayName() ? item.getItemMeta().getDisplayName() : item.getType().name();
               player.sendMessage(
                  ColorUtil.color("&7#" + listingx.getId() + " &f" + name + " &7- &b$" + listingx.getPrice() + " &7(" + listingx.getSellerName() + ")")
               );
            }
         }
      }
   }

   private void handleClaimAll(Player player) {
      int claimed = this.module.getService().claimAll(player);
      if (claimed == 0) {
         player.sendMessage(this.module.getMessages().get("claim.none-to-claim"));
      } else {
         player.sendMessage(this.module.getMessages().get("claim.all-items-success", Map.of("{count}", String.valueOf(claimed))));
      }
   }

   private void handleAdmin(Player player, String[] args) {
      if (!player.hasPermission("darkcore.auction.admin")) {
         player.sendMessage(this.module.getMessages().get("admin.no-permission"));
      } else if (args.length < 2) {
         player.sendMessage(this.module.getMessages().get("errors.generic"));
      } else if (args[1].equalsIgnoreCase("reload")) {
         this.module.reload();
         player.sendMessage(this.module.getMessages().get("admin.reload"));
      } else {
         if (args[1].equalsIgnoreCase("remove")) {
            if (args.length < 3) {
               player.sendMessage(this.module.getMessages().get("errors.generic"));
               return;
            }

            int id;
            try {
               id = Integer.parseInt(args[2]);
            } catch (NumberFormatException var6) {
               player.sendMessage(this.module.getMessages().get("errors.generic"));
               return;
            }

            AuctionListing listing = this.module.getService().getListing(id);
            if (listing == null || listing.isSold()) {
               player.sendMessage(this.module.getMessages().get("cancel.not-found"));
               return;
            }

            this.module.pendingAdminRemoves().put(player.getUniqueId(), id);
            ItemStack item = ItemSerializer.deserialize(listing.getItemData());
            this.module.playSound(player, "open-confirm");
            player.openInventory(ConfirmGui.build(this.module, ConfirmGui.Type.ADMIN_REMOVE, item, null, listing.getSellerName()));
         }
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 1) {
         List<String> options = sender.hasPermission("darkcore.auction.admin")
            ? List.of("sell", "myitems", "search", "claimall", "admin")
            : List.of("sell", "myitems", "search", "claimall");
         return this.filter(options, args[0]);
      } else {
         return (List<String>)(args.length == 2 && args[0].equalsIgnoreCase("admin") && sender.hasPermission("darkcore.auction.admin")
            ? this.filter(List.of("reload", "remove"), args[1])
            : new ArrayList<>());
      }
   }

   private List<String> filter(List<String> options, String prefix) {
      List<String> result = new ArrayList<>();

      for (String option : options) {
         if (option.startsWith(prefix.toLowerCase())) {
            result.add(option);
         }
      }

      return result;
   }
}
