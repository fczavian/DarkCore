package me.better.darkcore.shop.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.model.ShopCategory;
import me.better.darkcore.shop.model.ShopItem;
import me.better.darkcore.util.NumberFormatUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class ShopCommand implements CommandExecutor, TabCompleter {
   private static final List<String> SUBCOMMANDS = Arrays.asList("sell", "sellall", "sellhand", "reload", "additem", "removeitem", "items");
   private static final List<String> ADMIN_SUBCOMMANDS = List.of("additem", "removeitem", "items");
   private final ShopModule module;

   public ShopCommand(ShopModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
         if (!sender.hasPermission("darkcore.shop.admin")) {
            sender.sendMessage(this.module.getMessages().get("general.no-permission"));
            return true;
         } else {
            this.module.reload();
            sender.sendMessage(this.module.getMessages().get("commands.reload-success"));
            return true;
         }
      } else if (args.length > 0 && args[0].equalsIgnoreCase("additem")) {
         this.handleAddItem(sender, args);
         return true;
      } else if (args.length > 0 && args[0].equalsIgnoreCase("removeitem")) {
         this.handleRemoveItem(sender, args);
         return true;
      } else if (args.length > 0 && args[0].equalsIgnoreCase("items")) {
         this.handleListItems(sender, args);
         return true;
      } else if (sender instanceof Player player) {
         if (!player.hasPermission("darkcore.shop.use")) {
            sender.sendMessage(this.module.getMessages().get("general.no-permission"));
            return true;
         }
         String action = command.getName();
         if (action.equalsIgnoreCase("shop") && args.length > 0) action = args[0];
         if (action.equalsIgnoreCase("sellhand")) {
            module.getSellService().sellHand(player);
         } else if (action.equalsIgnoreCase("sellall")) {
            module.getSellService().sellAll(player);
         } else if (action.equalsIgnoreCase("sellgui") || action.equalsIgnoreCase("sell")) {
            if (module.getConfig().isSellGuiEnabled()) player.openInventory(module.getSellGui().build(player));
         } else {
            player.openInventory(module.getMainMenuGui().build(player));
         }
         return true;
      } else {
         sender.sendMessage(this.module.getMessages().get("general.players-only"));
         return true;
      }
   }

   private void handleAddItem(CommandSender sender, String[] args) {
      if (!sender.hasPermission("darkcore.shop.admin")) {
         sender.sendMessage(this.module.getMessages().get("general.no-permission"));
      } else if (sender instanceof Player player) {
         if (args.length < 4) {
            sender.sendMessage(this.module.getMessages().get("commands.additem.usage"));
         } else {
            String shopId = args[1];
            if (this.module.getRegistry().getCategory(shopId).isEmpty()) {
               sender.sendMessage(this.module.getMessages().get("commands.additem.unknown-shop", Map.of("%shop%", shopId)));
            } else {
               ItemStack held = player.getInventory().getItemInMainHand();
               if (held.getType().isAir()) {
                  sender.sendMessage(this.module.getMessages().get("commands.additem.no-item"));
               } else {
                  double sellPrice;
                  double buyPrice;
                  try {
                     sellPrice = NumberFormatUtil.parseAmount(args[2]);
                     buyPrice = NumberFormatUtil.parseAmount(args[3]);
                  } catch (NumberFormatException var11) {
                     sender.sendMessage(this.module.getMessages().get("commands.additem.invalid-price"));
                     return;
                  }

                  boolean saved = this.module.getRegistry().addItem(shopId, held, sellPrice, buyPrice);
                  if (!saved) {
                     sender.sendMessage(this.module.getMessages().get("commands.additem.save-error"));
                  } else {
                     sender.sendMessage(this.module.getMessages().get("commands.additem.success", Map.of("%item%", held.getType().name(), "%shop%", shopId)));
                  }
               }
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("general.players-only"));
      }
   }

   private void handleRemoveItem(CommandSender sender, String[] args) {
      if (!sender.hasPermission("darkcore.shop.admin")) {
         sender.sendMessage(this.module.getMessages().get("general.no-permission"));
         return;
      }
      if (args.length < 3) {
         sender.sendMessage(this.module.getMessages().get("commands.removeitem.usage"));
         return;
      }
      String shopId = args[1].toLowerCase();
      int number;
      try {
         number = Integer.parseInt(args[2]);
      } catch (NumberFormatException e) {
         sender.sendMessage(this.module.getMessages().get("commands.removeitem.invalid-number", Map.of("%number%", args[2])));
         return;
      }
      Optional<ShopCategory> category = this.module.getRegistry().getCategory(shopId);
      ShopItem removed = category.map(c -> c.getItems().get(String.valueOf(number))).orElse(null);
      switch (this.module.getRegistry().removeItem(shopId, number)) {
         case REMOVED -> sender.sendMessage(this.module.getMessages().get("commands.removeitem.success", Map.of(
            "%number%", String.valueOf(number),
            "%item%", removed != null ? removed.getMaterial().name() : "item",
            "%shop%", shopId)));
         case NO_SHOP -> sender.sendMessage(this.module.getMessages().get("commands.additem.unknown-shop", Map.of("%shop%", shopId)));
         case NO_ITEM -> sender.sendMessage(this.module.getMessages().get("commands.removeitem.no-item", Map.of("%number%", String.valueOf(number), "%shop%", shopId)));
         case SAVE_ERROR -> sender.sendMessage(this.module.getMessages().get("commands.additem.save-error"));
      }
   }

   private void handleListItems(CommandSender sender, String[] args) {
      if (!sender.hasPermission("darkcore.shop.admin")) {
         sender.sendMessage(this.module.getMessages().get("general.no-permission"));
         return;
      }
      if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("commands.items.usage"));
         return;
      }
      Optional<ShopCategory> category = this.module.getRegistry().getCategory(args[1]);
      if (category.isEmpty()) {
         sender.sendMessage(this.module.getMessages().get("commands.additem.unknown-shop", Map.of("%shop%", args[1])));
         return;
      }
      sender.sendMessage(this.module.getMessages().get("commands.items.header", Map.of("%shop%", category.get().getId())));
      for (ShopItem item : category.get().getItems().values()) {
         sender.sendMessage(this.module.getMessages().getRaw("commands.items.entry", Map.of(
            "%number%", item.getId(),
            "%item%", item.getMaterial().name(),
            "%quantity%", String.valueOf(item.getQuantity()),
            "%buy%", item.isBuyable() ? NumberFormatUtil.abbreviate(item.getBuyPrice()) : "-",
            "%sell%", item.isSellable() ? NumberFormatUtil.abbreviate(item.getSellPrice()) : "-")));
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!command.getName().equalsIgnoreCase("shop")) return List.of();
      List<String> result = new ArrayList<>();
      if (args.length == 1) {
         boolean isAdmin = sender.hasPermission("darkcore.shop.admin");

         for (String sub : SUBCOMMANDS) {
            if ((isAdmin || !sub.equals("reload") && !ADMIN_SUBCOMMANDS.contains(sub)) && sub.startsWith(args[0].toLowerCase())) {
               result.add(sub);
            }
         }
      } else if (args.length == 2 && ADMIN_SUBCOMMANDS.contains(args[0].toLowerCase()) && sender.hasPermission("darkcore.shop.admin")) {
         for (String shopId : this.module.getRegistry().getCategories().keySet()) {
            if (shopId.toLowerCase().startsWith(args[1].toLowerCase())) {
               result.add(shopId);
            }
         }
      } else if (args.length == 3 && args[0].equalsIgnoreCase("removeitem") && sender.hasPermission("darkcore.shop.admin")) {
         this.module.getRegistry().getCategory(args[1]).ifPresent(category -> {
            for (String key : category.getItems().keySet()) {
               if (key.startsWith(args[2])) {
                  result.add(key);
               }
            }
         });
      }

      return result;
   }
}
