package me.better.darkcore.auction.gui;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.auction.AuctionListing;
import me.better.darkcore.auction.AuctionModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class ConfirmGui {
   public static void openRemoval(AuctionModule module, Player player, AuctionListing listing, AuctionGui.View back) {
      if (!player.hasPermission("darkcore.auction.admin")) {
         player.sendMessage(module.getMessages().get("admin.no-permission"));
         return;
      }
      if (listing == null || listing.isSold() || listing.isExpired()) {
         player.sendMessage(module.getMessages().get("cancel.not-found"));
         return;
      }
      Inventory menu = build(module, Type.ADMIN_REMOVE, ItemSerializer.deserialize(listing.getItemData()), null, listing.getSellerName());
      ((ConfirmHolder) menu.getHolder()).back = back;
      if (player.openInventory(menu) != null) {
         module.pendingAdminRemoves().put(player.getUniqueId(), listing.getId());
         module.playSound(player, "open-confirm");
      }
   }

   public static Inventory build(AuctionModule module, ConfirmGui.Type type, ItemStack preview, String price, String seller) {
      ConfigurationSection cfg = module.menu("confirm");
      int rows = cfg.getInt("rows", 3);

      String titleKey = switch (type) {
         case BUY -> "title.buy";
         case SELL -> "title.sell";
         case ADMIN_REMOVE -> "title.admin-remove";
      };

      String loreKey = switch (type) {
         case BUY -> "preview-lore.buy";
         case SELL -> "preview-lore.sell";
         case ADMIN_REMOVE -> "preview-lore.admin-remove";
      };
      ConfirmGui.ConfirmHolder holder = new ConfirmGui.ConfirmHolder(type);
      Inventory inventory = Bukkit.createInventory(holder, rows * 9, ColorUtil.color(cfg.getString(titleKey, "Confirm")));
      holder.inventory = inventory;
      AuctionGui.fill(inventory, cfg.getConfigurationSection("fill-item"), rows);
      ItemStack display = preview.clone();
      ItemMeta meta = display.getItemMeta();
      if (meta != null) {
         List<String> lore = new ArrayList<>();
         if (meta.hasLore() && meta.getLore() != null) {
            lore.addAll(meta.getLore());
         }

         for (String line : cfg.getStringList(loreKey)) {
            lore.add(ColorUtil.color(line.replace("{price}", price == null ? "" : price).replace("{seller}", seller == null ? "" : seller)));
         }

         meta.setLore(lore);
         display.setItemMeta(meta);
      }

      inventory.setItem(cfg.getInt("display-slot", 13), display);
      AuctionGui.placeButton(inventory, cfg, "buttons.confirm");
      AuctionGui.placeButton(inventory, cfg, "buttons.cancel");
      return inventory;
   }

   public static class ConfirmHolder implements InventoryHolder {
      public final ConfirmGui.Type type;
      AuctionGui.View back;
      private Inventory inventory;

      public ConfirmHolder(ConfirmGui.Type type) {
         this.type = type;
      }

      public Inventory getInventory() {
         return this.inventory;
      }
   }

   public static enum Type {
      BUY,
      SELL,
      ADMIN_REMOVE;
   }
}
