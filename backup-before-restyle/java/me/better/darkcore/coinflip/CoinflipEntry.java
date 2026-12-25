package me.better.darkcore.coinflip;

import java.util.UUID;

public class CoinflipEntry {
   private final int id;
   private final UUID creator;
   private final String creatorName;
   private final double amount;
   private final long createdAt;
   private CoinflipEntry.State state = CoinflipEntry.State.WAITING;
   private UUID opponent;
   private String opponentName;

   public CoinflipEntry(int id, UUID creator, String creatorName, double amount, long createdAt) {
      this.id = id;
      this.creator = creator;
      this.creatorName = creatorName;
      this.amount = amount;
      this.createdAt = createdAt;
   }

   public int getId() {
      return this.id;
   }

   public UUID getCreator() {
      return this.creator;
   }

   public String getCreatorName() {
      return this.creatorName;
   }

   public double getAmount() {
      return this.amount;
   }

   public long getCreatedAt() {
      return this.createdAt;
   }

   public CoinflipEntry.State getState() {
      return this.state;
   }

   public void setState(CoinflipEntry.State state) {
      this.state = state;
   }

   public UUID getOpponent() {
      return this.opponent;
   }

   public void setOpponent(UUID opponent) {
      this.opponent = opponent;
   }

   public String getOpponentName() {
      return this.opponentName;
   }

   public void setOpponentName(String opponentName) {
      this.opponentName = opponentName;
   }

   public static enum State {
      WAITING,
      IN_PROGRESS;
   }
}
