package me.better.darkcore.auction;

import me.better.darkcore.auction.storage.AuctionStorage;
import org.bukkit.scheduler.BukkitRunnable;

public class AuctionExpiryTask extends BukkitRunnable {
   private final AuctionStorage storage;
   private final AuctionConfig config;

   public AuctionExpiryTask(AuctionStorage storage, AuctionConfig config) {
      this.storage = storage;
      this.config = config;
   }

   public void run() {
      long now = System.currentTimeMillis();

      for (AuctionListing listing : this.storage.getExpiredListings(now)) {
         if (this.storage.deleteListingIfUnsold(listing.getId())) {
            this.storage.insertItemClaim(listing.getSellerUuid(), listing.getItemData(), this.config.getClaimReason("EXPIRED"), now);
         }
      }
   }
}
