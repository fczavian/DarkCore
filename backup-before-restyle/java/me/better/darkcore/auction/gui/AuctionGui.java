package me.better.darkcore.auction.gui;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.auction.AuctionClaim;
import me.better.darkcore.auction.AuctionListing;
import me.better.darkcore.auction.AuctionModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemBuilder;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;

public class AuctionGui {
   private static final SimpleDateFormat EXPIRES_FORMAT = new SimpleDateFormat("MMM d, HH:mm");

   public static Inventory buildMain(AuctionModule module, Player viewer, int page) {
      ConfigurationSection cfg = module.menu("main");
      int rows = cfg.getInt("rows", 6);
      List<Integer> itemSlots = cfg.getIntegerList("item-slots");
      int pageSize = Math.min(cfg.getInt("page-size", itemSlots.size()), itemSlots.size());
      List<AuctionListing> listings = module.getService().getActiveListings();
      int maxPage = Math.max(1, (int)Math.ceil((double)listings.size() / pageSize));
      int clampedPage = Math.max(0, Math.min(page, maxPage - 1));
      String title = ColorUtil.color(
         cfg.getString("title", "Auction").replace("{page}", String.valueOf(clampedPage + 1)).replace("{max_page}", String.valueOf(maxPage))
      );
      AuctionGui.MainHolder holder = new AuctionGui.MainHolder();
      holder.page = clampedPage;
      Inventory inventory = Bukkit.createInventory(holder, rows * 9, ColorUtil.color(title));
      holder.inventory = inventory;
      fill(inventory, cfg.getConfigurationSection("fill-item"), rows);
      int start = clampedPage * pageSize;

      for (int i = 0; i < pageSize && start + i < listings.size(); i++) {
         AuctionListing listing = listings.get(start + i);
         int slot = itemSlots.get(i);
         ItemStack display = buildListingDisplay(module, listing, cfg.getConfigurationSection("listing-lore"));
         inventory.setItem(slot, display);
         holder.slotListings.put(slot, listing);
      }

      placeButton(inventory, cfg, "buttons.refresh");
      placeButton(inventory, cfg, "buttons.my-items");
      placeButton(inventory, cfg, "buttons.previous-page");
      placeButton(inventory, cfg, "buttons.next-page");
      return inventory;
   }

   private static ItemStack buildListingDisplay(AuctionModule module, AuctionListing listing, ConfigurationSection loreCfg) {
      ItemStack item = ItemSerializer.deserialize(listing.getItemData()).clone();
      List<String> lore = new ArrayList<>();
      ItemMeta meta = item.getItemMeta();
      if (meta != null && meta.hasLore() && meta.getLore() != null) {
         lore.addAll(meta.getLore());
      }

      lore.add("");
      if (loreCfg != null) {
         lore.add(ColorUtil.color(loreCfg.getString("seller", "").replace("{seller}", listing.getSellerName())));
         lore.add(ColorUtil.color(loreCfg.getString("price", "").replace("{price}", String.valueOf(listing.getPrice()))));
         lore.add(ColorUtil.color(loreCfg.getString("expires", "").replace("{expires}", EXPIRES_FORMAT.format(new Date(listing.getExpireTime())))));
         lore.add("");
         lore.add(ColorUtil.color(loreCfg.getString("buy-hint", "")));
         if (isShulker(item.getType())) {
            lore.add(ColorUtil.color(loreCfg.getString("preview-hint", "")));
         }
      }

      if (meta != null) {
         meta.setLore(lore);
         item.setItemMeta(meta);
      }

      return item;
   }

   public static Inventory buildMyItems(AuctionModule module, Player viewer, int page) {
      ConfigurationSection cfg = module.menu("myitems");
      int rows = cfg.getInt("rows", 6);
      List<Integer> itemSlots = cfg.getIntegerList("item-slots");
      int pageSize = Math.min(cfg.getInt("page-size", itemSlots.size()), itemSlots.size());
      List<AuctionListing> listings = module.getService().getActiveListings(viewer.getUniqueId());
      List<AuctionClaim> claims = module.getService().getPendingClaims(viewer.getUniqueId());
      int total = listings.size() + claims.size();
      int maxPage = Math.max(1, (int)Math.ceil((double)total / pageSize));
      int clampedPage = Math.max(0, Math.min(page, maxPage - 1));
      AuctionGui.MyItemsHolder holder = new AuctionGui.MyItemsHolder();
      holder.page = clampedPage;
      Inventory inventory = Bukkit.createInventory(holder, rows * 9, ColorUtil.color(cfg.getString("title", "My Items")));
      holder.inventory = inventory;
      fill(inventory, cfg.getConfigurationSection("fill-item"), rows);
      int start = clampedPage * pageSize;
      int index = 0;

      for (AuctionListing listing : listings) {
         if (index >= start && index < start + pageSize) {
            int slot = itemSlots.get(index - start);
            inventory.setItem(slot, buildActiveListingDisplay(listing, cfg.getConfigurationSection("active-lore")));
            holder.slotListings.put(slot, listing);
         }

         index++;
      }

      for (AuctionClaim claim : claims) {
         if (index >= start && index < start + pageSize) {
            int slot = itemSlots.get(index - start);
            inventory.setItem(slot, buildClaimDisplay(claim, module, cfg));
            holder.slotClaims.put(slot, claim);
         }

         index++;
      }

      placeButton(inventory, cfg, "buttons.back");
      return inventory;
   }

   private static ItemStack buildActiveListingDisplay(AuctionListing listing, ConfigurationSection loreCfg) {
      ItemStack item = ItemSerializer.deserialize(listing.getItemData()).clone();
      List<String> lore = new ArrayList<>();
      ItemMeta meta = item.getItemMeta();
      if (meta != null && meta.hasLore() && meta.getLore() != null) {
         lore.addAll(meta.getLore());
      }

      lore.add("");
      if (loreCfg != null) {
         lore.add(ColorUtil.color(loreCfg.getString("price", "").replace("{price}", String.valueOf(listing.getPrice()))));
         lore.add(ColorUtil.color(loreCfg.getString("expires", "").replace("{expires}", EXPIRES_FORMAT.format(new Date(listing.getExpireTime())))));
         lore.add("");
         lore.add(ColorUtil.color(loreCfg.getString("cancel-hint", "")));
      }

      if (meta != null) {
         meta.setLore(lore);
         item.setItemMeta(meta);
      }

      return item;
   }

   private static ItemStack buildClaimDisplay(AuctionClaim claim, AuctionModule module, ConfigurationSection cfg) {
      if (claim.getType() == AuctionClaim.Type.MONEY) {
         ConfigurationSection loreCfg = cfg.getConfigurationSection("money-claim-lore");
         List<String> lore = new ArrayList<>();
         if (loreCfg != null) {
            lore.add(ColorUtil.color(loreCfg.getString("amount", "").replace("{amount}", String.valueOf(claim.getAmount()))));
            lore.add(ColorUtil.color(loreCfg.getString("reason", "").replace("{reason}", claim.getReason())));
            lore.add("");
            lore.add(ColorUtil.color(loreCfg.getString("claim-hint", "")));
         }

         return ItemBuilder.of(Material.GOLD_NUGGET).name("&aMoney Claim").lore(lore).build();
      } else {
         ItemStack item = ItemSerializer.deserialize(claim.getItemData()).clone();
         ConfigurationSection loreCfg = cfg.getConfigurationSection("item-claim-lore");
         List<String> lore = new ArrayList<>();
         ItemMeta meta = item.getItemMeta();
         if (meta != null && meta.hasLore() && meta.getLore() != null) {
            lore.addAll(meta.getLore());
         }

         lore.add("");
         if (loreCfg != null) {
            lore.add(ColorUtil.color(loreCfg.getString("reason", "").replace("{reason}", claim.getReason())));
            lore.add(ColorUtil.color(loreCfg.getString("claim-hint", "")));
         }

         if (meta != null) {
            meta.setLore(lore);
            item.setItemMeta(meta);
         }

         return item;
      }
   }

   public static Inventory buildShulkerPreview(AuctionModule module, ItemStack shulkerItem) {
      ConfigurationSection cfg = module.menu("shulkerpreview");
      int rows = cfg.getInt("rows", 5);
      String title = ColorUtil.color(cfg.getString("title", "Previewing %item%").replace("%item%", shulkerItem.getType().name()));
      AuctionGui.ShulkerPreviewHolder holder = new AuctionGui.ShulkerPreviewHolder();
      Inventory inventory = Bukkit.createInventory(holder, rows * 9, title);
      holder.inventory = inventory;
      fill(inventory, cfg.getConfigurationSection("fill-item"), rows);
      inventory.setItem(4, shulkerItem.clone());
      if (isShulker(shulkerItem.getType())
         && shulkerItem.getItemMeta() instanceof BlockStateMeta blockStateMeta
         && blockStateMeta.getBlockState() instanceof ShulkerBox shulkerBox) {
         ItemStack[] contents = shulkerBox.getInventory().getContents();

         for (int i = 0; i < contents.length && i < 27; i++) {
            if (contents[i] != null) {
               inventory.setItem(9 + i, contents[i]);
            }
         }
      }

      placeButton(inventory, cfg, "buttons.back");
      return inventory;
   }

   public static boolean isShulker(Material material) {
      return material.name().endsWith("SHULKER_BOX");
   }

   static void fill(Inventory inventory, ConfigurationSection fillCfg, int rows) {
      if (fillCfg != null) {
         Material material = Material.matchMaterial(fillCfg.getString("material", "BLACK_STAINED_GLASS_PANE"));
         if (material != null) {
            ItemStack filler = ItemBuilder.of(material).name(fillCfg.getString("name", " ")).build();
            Object slotsValue = fillCfg.get("slots");
            int size = rows * 9;
            if ("border".equals(slotsValue)) {
               for (int i = 0; i < size; i++) {
                  int row = i / 9;
                  int col = i % 9;
                  if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                     inventory.setItem(i, filler);
                  }
               }
            } else if ("all".equals(slotsValue)) {
               for (int ix = 0; ix < size; ix++) {
                  inventory.setItem(ix, filler);
               }
            } else if (slotsValue instanceof List) {
               for (Object entry : (List)slotsValue) {
                  if (entry instanceof Number number) {
                     inventory.setItem(number.intValue(), filler);
                  }
               }
            }
         }
      }
   }

   static void placeButton(Inventory inventory, ConfigurationSection root, String path) {
      ConfigurationSection button = root.getConfigurationSection(path);
      if (button != null) {
         Material material = Material.matchMaterial(button.getString("material", "STONE"));
         if (material != null) {
            ItemStack item = ItemBuilder.of(material).name(button.getString("name", "")).lore(button.getStringList("lore")).build();
            inventory.setItem(button.getInt("slot"), item);
         }
      }
   }

   public static class MainHolder implements InventoryHolder {
      public int page;
      public final Map<Integer, AuctionListing> slotListings = new HashMap<>();
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }

   public static class MyItemsHolder implements InventoryHolder {
      public int page;
      public final Map<Integer, AuctionListing> slotListings = new HashMap<>();
      public final Map<Integer, AuctionClaim> slotClaims = new HashMap<>();
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }

   public static class ShulkerPreviewHolder implements InventoryHolder {
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
