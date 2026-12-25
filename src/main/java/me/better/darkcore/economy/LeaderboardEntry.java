package me.better.darkcore.economy;

import java.util.UUID;

public class LeaderboardEntry {
   private final int rank;
   private final UUID uuid;
   private final String name;
   private final double balance;

   public LeaderboardEntry(int rank, UUID uuid, String name, double balance) {
      this.rank = rank;
      this.uuid = uuid;
      this.name = name;
      this.balance = balance;
   }

   public int getRank() {
      return this.rank;
   }

   public UUID getUuid() {
      return this.uuid;
   }

   public String getName() {
      return this.name;
   }

   public double getBalance() {
      return this.balance;
   }
}
