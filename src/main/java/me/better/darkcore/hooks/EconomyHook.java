package me.better.darkcore.hooks;

import me.better.darkcore.economy.VaultEconomyProvider;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class EconomyHook {


   private EconomyHook() {
   }

   public static boolean isPresent() { return provider() != null; }

   private static Economy provider() {
      if (Bukkit.getPluginManager().isPluginEnabled("Vault")) {
         RegisteredServiceProvider<Economy> provider = Bukkit.getServicesManager().getRegistration(Economy.class);
         if (provider != null) {
            return provider.getPlugin().isEnabled() && provider.getProvider().isEnabled() ? provider.getProvider() : null;
         }
      }

      return null;
   }

   public static double getBalance(OfflinePlayer player) {
      Economy economy = provider();
      return economy != null ? economy.getBalance(player) : 0.0;
   }

   public static boolean has(OfflinePlayer player, double amount) {
      if (!Double.isFinite(amount) || amount < 0) return false;
      Economy economy = provider();
      return economy != null && economy.has(player, amount);
   }

   public static boolean withdraw(OfflinePlayer player, double amount) {
      if (!Double.isFinite(amount) || amount < 0) return false;
      Economy economy = provider();
      if (economy == null) {
         return false;
      } else {
         return economy instanceof VaultEconomyProvider own
            ? own.withdrawInternal(player, amount)
            : economy.withdrawPlayer(player, amount).transactionSuccess();
      }
   }

   public static boolean deposit(OfflinePlayer player, double amount) {
      if (!Double.isFinite(amount) || amount < 0) return false;
      Economy economy = provider();
      if (economy == null) {
         return false;
      } else {
         return economy instanceof VaultEconomyProvider own ? own.depositInternal(player, amount) : economy.depositPlayer(player, amount).transactionSuccess();
      }
   }
}
