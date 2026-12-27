package me.better.darkcore.auction.gui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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
   private static final DateTimeFormatter EXPIRES_FORMAT = DateTimeFormatter.ofPattern("MMM d, HH:mm").withZone(ZoneId.systemDefault());

   public static Inventory buildMain(AuctionModule module, Player viewer, int page) {
      return buildMain(module, viewer, new View(page, false, null));
   }

   public static Inventory buildSearch(AuctionModule module, Player viewer, List<AuctionListing> results) {
      Set<Integer> ids = results.stream().map(AuctionListing::getId).collect(Collectors.toUnmodifiableSet());
      return buildMain(module, viewer, new View(0, false, ids), results);
   }

   public static Inventory buildMain(AuctionModule module, Player viewer, View view) {
      List<AuctionListing> listings = module.getService().getActiveListings().stream()
         .filter(listing -> !listing.isExpired() && (view.matches == null || view.matches.contains(listing.getId())))
         .toList();
      return buildMain(module, viewer, view, listings);
   }

   private static Inventory buildMain(AuctionModule module, Player viewer, View view, List<AuctionListing> listings) {
      ConfigurationSection cfg = module.menu("main");
      int rows = cfg.getInt("rows", 6);
      List<Integer> itemSlots = cfg.getIntegerList("item-slots");
      int pageSize = Math.min(cfg.getInt("page-size", itemSlots.size()), itemSlots.size());
      int maxPage = Math.max(1, (int)Math.ceil((double)listings.size() / pageSize));
      int clampedPage = Math.max(0, Math.min(view.page, maxPage - 1));
      String title = view.admin ? cfg.getString("admin-title", "&cAuction Admin &8({page}/{max_page})")
         : view.matches != null ? cfg.getString("search-title", "&3Search &8({page}/{max_page})")
         : cfg.getString("title", "Auction");
      title = title.replace("{page}", String.valueOf(clampedPage + 1)).replace("{max_page}", String.valueOf(maxPage));
      AuctionGui.MainHolder holder = new AuctionGui.MainHolder();
      holder.page = clampedPage;
      holder.view = view.at(clampedPage);
      if (!view.admin && view.matches == null) module.setLastMainPage(viewer.getUniqueId(), clampedPage);
      Inventory inventory = Bukkit.createInventory(holder, rows * 9, ColorUtil.color(title));
      holder.inventory = inventory;
      fill(inventory, cfg.getConfigurationSection("fill-item"), rows);
      int start = clampedPage * pageSize;

      for (int i = 0; i < pageSize && start + i < listings.size(); i++) {
         AuctionListing listing = listings.get(start + i);
         int slot = itemSlots.get(i);
         ItemStack display = buildListingDisplay(listing, cfg.getConfigurationSection("listing-lore"), view.admin);
         inventory.setItem(slot, display);
         holder.slotListings.put(slot, listing);
      }

      placeButton(inventory, cfg, "buttons.refresh");
      if (view.matches != null && cfg.isConfigurationSection("buttons.refresh")) {
         ItemStack refresh = inventory.getItem(cfg.getInt("buttons.refresh.slot"));
         if (refresh != null) {
            refresh.setLore(List.of(ColorUtil.color(cfg.getString("search-refresh", "&eClick to clear search and show all listings"))));
         }
      }
      placeButton(inventory, cfg, "buttons.my-items");
      placeButton(inventory, cfg, "buttons.previous-page");
      placeButton(inventory, cfg, "buttons.next-page");
      return inventory;
   }

   private static ItemStack buildListingDisplay(AuctionListing listing, ConfigurationSection loreCfg, boolean admin) {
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
         lore.add(ColorUtil.color(loreCfg.getString("expires", "").replace("{expires}", EXPIRES_FORMAT.format(Instant.ofEpochMilli(listing.getExpireTime())))));
         lore.add("");
         lore.add(ColorUtil.color(admin
            ? loreCfg.getString("admin-hint", "&cClick to remove listing #{id}").replace("{id}", String.valueOf(listing.getId()))
            : loreCfg.getString("buy-hint", "")));
         if (isShulker(item.getType())) {
            lore.add(ColorUtil.color(loreCfg.getString("preview-hint", "")));
            lore.add(ColorUtil.color(loreCfg.getString("shift-preview-hint", "&bShift + left: &f4s preview &8| &bShift + right: &fPin")));
         }
      }

      if (meta != null) {
         meta.setLore(lore);
         item.setItemMeta(meta);
      }

      return item;
   }

   public static Inventory buildMyItems(AuctionModule module, Player viewer, int page) {
      return buildMyItems(module, viewer, page, new View(module.getLastMainPage(viewer.getUniqueId()), false, null));
   }

   static Inventory buildMyItems(AuctionModule module, Player viewer, int page, View back) {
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
      holder.back = back;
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
         lore.add(ColorUtil.color(loreCfg.getString("expires", "").replace("{expires}", EXPIRES_FORMAT.format(Instant.ofEpochMilli(listing.getExpireTime())))));
         lore.add("");
         lore.add(ColorUtil.color(loreCfg.getString("cancel-hint", "")));
         if (isShulker(item.getType())) lore.add(ColorUtil.color(loreCfg.getString("shift-preview-hint", "&bShift + left: &f4s preview &8| &bShift + right: &fPin")));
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
            if (isShulker(item.getType())) lore.add(ColorUtil.color(loreCfg.getString("shift-preview-hint", "&bShift + left: &f4s preview &8| &bShift + right: &fPin")));
         }

         if (meta != null) {
            meta.setLore(lore);
            item.setItemMeta(meta);
         }

         return item;
      }
   }

   public static Inventory buildShulkerPreview(AuctionModule module, ItemStack shulkerItem) {
      return buildShulkerPreview(module, shulkerItem, null);
   }

   static Inventory buildShulkerPreview(AuctionModule module, ItemStack shulkerItem, View back) {
      ConfigurationSection cfg = module.menu("shulkerpreview");
      int rows = cfg.getInt("rows", 5);
      String title = ColorUtil.color(cfg.getString("title", "Previewing %item%").replace("%item%", shulkerItem.getType().name()));
      AuctionGui.ShulkerPreviewHolder holder = new AuctionGui.ShulkerPreviewHolder();
      holder.back = back;
      Inventory inventory = Bukkit.createInventory(holder, rows * 9, title);
      holder.inventory = inventory;
      fill(inventory, cfg.getConfigurationSection("fill-item"), rows);
      inventory.setItem(4, shulkerItem.clone());
      if (isShulker(shulkerItem.getType())
         && shulkerItem.getItemMeta() instanceof BlockStateMeta blockStateMeta
         && blockStateMeta.getBlockState() instanceof ShulkerBox shulkerBox) {
         ItemStack[] contents = shulkerBox.getSnapshotInventory().getContents();

         for (int i = 0; i < contents.length && i < 27; i++) {
            if (contents[i] != null) {
               inventory.setItem(9 + i, contents[i].clone());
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

   // Keep search IDs with the open menu. Paging rechecks availability without decoding every item again.
   public record View(int page, boolean admin, Set<Integer> matches) {
      View at(int page) {
         return new View(page, admin, matches);
      }

      View refresh() {
         return new View(matches == null ? page : 0, admin, null);
      }
   }

   public static class MainHolder implements InventoryHolder {
      public int page;
      View view;
      public final Map<Integer, AuctionListing> slotListings = new HashMap<>();
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }

   public static class MyItemsHolder implements InventoryHolder {
      public int page;
      View back;
      public final Map<Integer, AuctionListing> slotListings = new HashMap<>();
      public final Map<Integer, AuctionClaim> slotClaims = new HashMap<>();
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }

   public static class ShulkerPreviewHolder implements InventoryHolder {
      View back;
      int myPage = -1;
      boolean pinned = true;
      private Inventory inventory;

      boolean shouldReturn(InventoryHolder current) {
         return !pinned && current == this;
      }

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
