package me.better.darkcore.hooks;

import me.better.darkcore.economy.VaultEconomyProvider;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class EconomyHook {
   private static Economy economy;

   private EconomyHook() {
   }

   public static boolean isPresent() {
      if (economy == null && Bukkit.getPluginManager().getPlugin("Vault") != null) {
         RegisteredServiceProvider<Economy> provider = Bukkit.getServicesManager().getRegistration(Economy.class);
         if (provider != null) {
            economy = (Economy)provider.getProvider();
         }
      }

      return economy != null;
   }

   public static double getBalance(OfflinePlayer player) {
      return isPresent() ? economy.getBalance(player) : 0.0;
   }

   public static boolean has(OfflinePlayer player, double amount) {
      return isPresent() && economy.has(player, amount);
   }

   public static boolean withdraw(OfflinePlayer player, double amount) {
      if (!isPresent()) {
         return false;
      } else {
         return economy instanceof VaultEconomyProvider own
            ? own.withdrawInternal(player, amount)
            : economy.withdrawPlayer(player, amount).transactionSuccess();
      }
   }

   public static boolean deposit(OfflinePlayer player, double amount) {
      if (!isPresent()) {
         return false;
      } else {
         return economy instanceof VaultEconomyProvider own ? own.depositInternal(player, amount) : economy.depositPlayer(player, amount).transactionSuccess();
      }
   }
}
