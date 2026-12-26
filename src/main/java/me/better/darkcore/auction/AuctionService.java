package me.better.darkcore.auction;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.auction.storage.AuctionStorage;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class AuctionService {
   private final AuctionStorage storage;
   private final AuctionConfig config;
   private final AuctionBlacklist blacklist;
   private final AuctionMessages messages;

   public AuctionService(AuctionStorage storage, AuctionConfig config, AuctionBlacklist blacklist, AuctionMessages messages) {
      this.storage = storage;
      this.config = config;
      this.blacklist = blacklist;
      this.messages = messages;
   }

   public AuctionService.SellResult sell(Player seller, ItemStack item, double price) {
      if (seller.getGameMode() == GameMode.CREATIVE) {
         return AuctionService.SellResult.CREATIVE_MODE;
      } else if (item == null || item.getType().isAir()) {
         return AuctionService.SellResult.NO_ITEM;
      } else if (!Double.isFinite(price) || price < this.config.getMinPrice() || price > this.config.getMaxPrice()) {
         return AuctionService.SellResult.INVALID_PRICE;
      } else if (this.blacklist.isBlacklisted(item)) {
         return AuctionService.SellResult.BLACKLISTED;
      } else {
         int limit = this.config.getListingLimit(seller);
         if (limit > 0 && this.storage.getActiveListingsBySeller(seller.getUniqueId()).size() >= limit) {
            return AuctionService.SellResult.LIMIT_REACHED;
         } else {
            double fee = price * (this.config.getListingFeePercent() / 100.0);
            if (fee > 0.0) {
               if (!EconomyHook.has(seller, fee)) {
                  return AuctionService.SellResult.LISTING_FEE_INSUFFICIENT;
               }

               if (!EconomyHook.withdraw(seller, fee)) {
                  return AuctionService.SellResult.LISTING_FEE_INSUFFICIENT;
               }
            }

            String itemData = ItemSerializer.reward(item.clone());
            long now = System.currentTimeMillis();
            this.storage.insertListing(seller.getUniqueId(), seller.getName(), itemData, price, now, now + this.config.getExpiryMillis());
            return AuctionService.SellResult.SUCCESS;
         }
      }
   }

   public List<AuctionListing> getActiveListings() {
      return this.storage.getActiveListings();
   }

   public List<AuctionListing> getActiveListings(UUID seller) {
      return this.storage.getActiveListingsBySeller(seller);
   }

   public AuctionListing getListing(int id) {
      return this.storage.getListing(id);
   }

   public AuctionService.BuyResult buy(Player buyer, AuctionListing listing) {
      if (listing != null && !listing.isSold() && !listing.isExpired()) {
         ItemStack item = ItemSerializer.deserialize(listing.getItemData());
         double payout = listing.getPrice() * (1 - config.getTaxPercent() / 100.0);
         if (!Double.isFinite(payout) || payout < 0 || payout > listing.getPrice() || item == null
            || item.getType().isAir() || item.getAmount() > item.getMaxStackSize()) return BuyResult.NOT_FOUND;
         if (listing.getSellerUuid().equals(buyer.getUniqueId())) {
            return AuctionService.BuyResult.OWN_LISTING;
         } else if (!EconomyHook.has(buyer, listing.getPrice())) {
            return AuctionService.BuyResult.INSUFFICIENT_FUNDS;
         } else if (!EconomyHook.withdraw(buyer, listing.getPrice())) {
            return AuctionService.BuyResult.INSUFFICIENT_FUNDS;
         } else {
            AuctionClaim receipt = storage.purchase(listing, buyer.getUniqueId(), payout, config.getClaimReason("SOLD"));
            if (receipt == null) {
               if (!EconomyHook.deposit(buyer, listing.getPrice()))
                  storage.insertMoneyClaim(buyer.getUniqueId(), listing.getPrice(), "Refund", System.currentTimeMillis());
               return BuyResult.NOT_FOUND;
            }
            Player sellerOnline = Bukkit.getPlayer(listing.getSellerUuid());
            BuyResult result = claim(buyer, receipt) == ClaimResult.ITEM_SUCCESS ? BuyResult.SUCCESS : BuyResult.ITEM_SAVED_TO_CLAIMS;

            if (sellerOnline != null) {
               String itemName = item.getItemMeta() != null && item.getItemMeta().hasDisplayName()
                  ? ColorUtil.strip(item.getItemMeta().getDisplayName())
                  : this.formatMaterial(item.getType().name());
               Map<String, String> placeholders = new HashMap<>();
               placeholders.put("{item}", itemName);
               placeholders.put("{buyer}", buyer.getName());
               placeholders.put("{price}", String.valueOf(listing.getPrice()));
               sellerOnline.sendMessage(this.messages.get("sell.sold-notification", placeholders));
            }

            return result;
         }
      } else {
         return AuctionService.BuyResult.NOT_FOUND;
      }
   }

   public boolean cancel(Player player, AuctionListing listing) {
      if (listing == null || !listing.getSellerUuid().equals(player.getUniqueId())) {
         return false;
      } else if (!this.storage.deleteListingIfUnsold(listing.getId())) {
         return false;
      } else {
         this.storage.insertItemClaim(player.getUniqueId(), listing.getItemData(), this.config.getClaimReason("REMOVED"), System.currentTimeMillis());
         return true;
      }
   }

   public boolean adminRemove(AuctionListing listing) {
      if (listing == null) {
         return false;
      } else {
         boolean removed = this.storage.deleteListingIfUnsold(listing.getId());
         if (removed) {
         }

         return removed;
      }
   }

   public List<AuctionClaim> getPendingClaims(UUID owner) {
      return this.storage.getPendingClaims(owner);
   }

   public AuctionService.ClaimResult claim(Player player, AuctionClaim claim) {
      if (claim == null || !player.getUniqueId().equals(claim.getOwnerUuid())) return ClaimResult.NOT_FOUND;
      boolean money = claim.getType() == AuctionClaim.Type.MONEY;
      ItemStack item = money ? null : ItemSerializer.deserialize(claim.getItemData());
      if (!money && (item == null || item.getType().isAir() || item.getAmount() > item.getMaxStackSize()
         || player.getInventory().firstEmpty() == -1)) return ClaimResult.INVENTORY_FULL;
      UUID token = UUID.randomUUID();
      if (!storage.transition(claim, token, true, false)) return ClaimResult.NOT_FOUND;
      // Exceptions leave PAYING for reconciliation. Only a definite rejection permits retry.
      boolean delivered;
      if (money) delivered = EconomyHook.deposit(player, claim.getAmount());
      else {
         player.getInventory().setItem(player.getInventory().firstEmpty(), item);
         delivered = true;
      }
      if (!storage.transition(claim, token, false, delivered)) {
         Bukkit.getLogger().severe("Review auction claim " + claim.getId() + " token " + token + " delivered=" + delivered);
      }
      if (!delivered) return ClaimResult.NOT_FOUND;
      return money ? ClaimResult.MONEY_SUCCESS : ClaimResult.ITEM_SUCCESS;
   }

   public int claimAll(Player player) {
      int claimed = 0;

      for (AuctionClaim claim : this.storage.getPendingClaims(player.getUniqueId())) {
         AuctionService.ClaimResult result = this.claim(player, claim);
         if (result == AuctionService.ClaimResult.ITEM_SUCCESS || result == AuctionService.ClaimResult.MONEY_SUCCESS) {
            claimed++;
         }
      }

      return claimed;
   }

   public Map<Integer, ItemStack> resolveItems(List<AuctionListing> listings) {
      Map<Integer, ItemStack> map = new HashMap<>();

      for (AuctionListing listing : listings) {
         map.put(listing.getId(), ItemSerializer.deserialize(listing.getItemData()));
      }

      return map;
   }

   private String formatMaterial(String materialName) {
      String[] words = materialName.toLowerCase().split("_");
      StringBuilder builder = new StringBuilder();

      for (String word : words) {
         if (!word.isEmpty()) {
            builder.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(' ');
         }
      }

      return builder.toString().trim();
   }

   public static enum BuyResult {
      SUCCESS,
      INSUFFICIENT_FUNDS,
      ALREADY_SOLD,
      OWN_LISTING,
      ITEM_SAVED_TO_CLAIMS,
      NOT_FOUND;
   }

   public static enum ClaimResult {
      ITEM_SUCCESS,
      MONEY_SUCCESS,
      INVENTORY_FULL,
      NOT_FOUND;
   }

   public static enum SellResult {
      SUCCESS,
      NO_ITEM,
      INVALID_PRICE,
      BLACKLISTED,
      LIMIT_REACHED,
      LISTING_FEE_INSUFFICIENT,
      CREATIVE_MODE;
   }
}
