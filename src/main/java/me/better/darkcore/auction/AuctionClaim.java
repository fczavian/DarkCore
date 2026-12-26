package me.better.darkcore.auction;

import java.util.UUID;

public class AuctionClaim {
   private final int id;
   private final UUID ownerUuid;
   private final AuctionClaim.Type type;
   private final String itemData;
   private final double amount;
   private final String reason;
   private final long createdAt;
   private final AuctionClaim.PayoutState payoutState;

   public AuctionClaim(
      int id, UUID ownerUuid, AuctionClaim.Type type, String itemData, double amount, String reason, long createdAt, AuctionClaim.PayoutState payoutState
   ) {
      this.id = id;
      this.ownerUuid = ownerUuid;
      this.type = type;
      this.itemData = itemData;
      this.amount = amount;
      this.reason = reason;
      this.createdAt = createdAt;
      this.payoutState = payoutState;
   }

   public int getId() {
      return this.id;
   }

   public UUID getOwnerUuid() {
      return this.ownerUuid;
   }

   public AuctionClaim.Type getType() {
      return this.type;
   }

   public String getItemData() {
      return this.itemData;
   }

   public double getAmount() {
      return this.amount;
   }

   public String getReason() {
      return this.reason;
   }

   public long getCreatedAt() {
      return this.createdAt;
   }

   public AuctionClaim.PayoutState getPayoutState() {
      return this.payoutState;
   }

   public static enum PayoutState {
      PENDING,
      PAYING,
      CLAIMED;
   }

   public static enum Type {
      ITEM,
      MONEY;
   }
}
