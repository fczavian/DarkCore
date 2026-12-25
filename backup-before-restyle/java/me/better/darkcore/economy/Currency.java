package me.better.darkcore.economy;

import java.util.List;
import java.util.Locale;

public class Currency {
   private final String id;
   private final String name;
   private final List<String> aliases;
   private final String format;
   private final boolean permissionRequired;
   private final boolean decimal;
   private final double startValue;
   private final double maxValue;
   private final boolean transferAllowed;
   private final double transferMinAmount;
   private final boolean leaderboardEnabled;

   public Currency(
      String id,
      String name,
      List<String> aliases,
      String format,
      boolean permissionRequired,
      boolean decimal,
      double startValue,
      double maxValue,
      boolean transferAllowed,
      double transferMinAmount,
      boolean leaderboardEnabled
   ) {
      this.id = id;
      this.name = name;
      this.aliases = aliases;
      this.format = format;
      this.permissionRequired = permissionRequired;
      this.decimal = decimal;
      this.startValue = startValue;
      this.maxValue = maxValue;
      this.transferAllowed = transferAllowed;
      this.transferMinAmount = transferMinAmount;
      this.leaderboardEnabled = leaderboardEnabled;
   }

   public String getId() {
      return this.id;
   }

   public String getName() {
      return this.name;
   }

   public List<String> getAliases() {
      return this.aliases;
   }

   public String getFormat() {
      return this.format;
   }

   public boolean isPermissionRequired() {
      return this.permissionRequired;
   }

   public boolean isDecimal() {
      return this.decimal;
   }

   public double getStartValue() {
      return this.startValue;
   }

   public double getMaxValue() {
      return this.maxValue;
   }

   public boolean hasMaxValue() {
      return this.maxValue >= 0.0;
   }

   public boolean isTransferAllowed() {
      return this.transferAllowed;
   }

   public double getTransferMinAmount() {
      return this.transferMinAmount;
   }

   public boolean isLeaderboardEnabled() {
      return this.leaderboardEnabled;
   }

   public double clamp(double value) {
      double result = this.decimal ? value : Math.round(value);
      if (result < 0.0) {
         result = 0.0;
      }

      if (this.hasMaxValue() && result > this.maxValue) {
         result = this.maxValue;
      }

      return result;
   }

   public String format(double value) {
      String number;
      if (this.decimal) {
         number = value == Math.rint(value) ? String.valueOf((long)value) : String.format(Locale.ROOT, "%.2f", value);
      } else {
         number = String.valueOf(Math.round(value));
      }

      return this.format.replace("%amount%", number);
   }

   public String permissionNode() {
      return "darkcore.economy.use." + this.id;
   }
}
