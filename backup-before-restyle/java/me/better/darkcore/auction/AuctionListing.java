package me.better.darkcore.auction;

import java.util.UUID;

public class AuctionListing {
   private final int id;
   private final UUID sellerUuid;
   private final String sellerName;
   private final String itemData;
   private final double price;
   private final long listedTime;
   private final long expireTime;
   private final boolean sold;

   public AuctionListing(int id, UUID sellerUuid, String sellerName, String itemData, double price, long listedTime, long expireTime, boolean sold) {
      this.id = id;
      this.sellerUuid = sellerUuid;
      this.sellerName = sellerName;
      this.itemData = itemData;
      this.price = price;
      this.listedTime = listedTime;
      this.expireTime = expireTime;
      this.sold = sold;
   }

   public int getId() {
      return this.id;
   }

   public UUID getSellerUuid() {
      return this.sellerUuid;
   }

   public String getSellerName() {
      return this.sellerName;
   }

   public String getItemData() {
      return this.itemData;
   }

   public double getPrice() {
      return this.price;
   }

   public long getListedTime() {
      return this.listedTime;
   }

   public long getExpireTime() {
      return this.expireTime;
   }

   public boolean isSold() {
      return this.sold;
   }

   public boolean isExpired() {
      return System.currentTimeMillis() >= this.expireTime;
   }
}
