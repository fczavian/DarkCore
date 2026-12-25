package me.better.darkcore.economy;

import java.util.List;
import me.better.darkcore.economy.util.RateLimiter;
import me.better.darkcore.util.DarkGuards;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class VaultEconomyProvider implements Economy {
   private final EconomyModule module;
   private final Currency currency;
   private final RateLimiter rateLimiter = new RateLimiter();

   public VaultEconomyProvider(EconomyModule module, Currency currency) {
      this.module = module;
      this.currency = currency;
   }

   private EconomyService service() {
      return this.module.getService();
   }

   private boolean rateLimited(OfflinePlayer player) {
      return !this.rateLimiter.tryAcquire(player.getUniqueId(), this.module.getConfig().getVaultRateLimit());
   }

   public boolean withdrawInternal(OfflinePlayer player, double amount) {
      if (!(amount < 0.0) && !Double.isNaN(amount) && !Double.isInfinite(amount)) {
         synchronized (this.service()) {
            if (!this.has(player, amount)) {
               return false;
            } else {
               this.service().withdraw(player.getUniqueId(), this.currency, amount, "VAULT_WITHDRAW", "DarkCore");
               return true;
            }
         }
      } else {
         return false;
      }
   }

   public boolean depositInternal(OfflinePlayer player, double amount) {
      if (!(amount < 0.0) && !Double.isNaN(amount) && !Double.isInfinite(amount)) {
         this.service().deposit(player.getUniqueId(), this.currency, amount, "VAULT_DEPOSIT", "DarkCore");
         return true;
      } else {
         return false;
      }
   }

   public boolean isEnabled() {
      return true;
   }

   public String getName() {
      return "DarkCore";
   }

   public boolean hasBankSupport() {
      return false;
   }

   public int fractionalDigits() {
      return this.currency.isDecimal() ? 2 : 0;
   }

   public String format(double amount) {
      return this.currency.format(amount);
   }

   public String currencyNamePlural() {
      return this.currency.getName();
   }

   public String currencyNameSingular() {
      return this.currency.getName();
   }

   public boolean hasAccount(String playerName) {
      return this.hasAccount(this.offline(playerName));
   }

   public boolean hasAccount(OfflinePlayer player) {
      return true;
   }

   public boolean hasAccount(String playerName, String worldName) {
      return this.hasAccount(playerName);
   }

   public boolean hasAccount(OfflinePlayer player, String worldName) {
      return this.hasAccount(player);
   }

   public double getBalance(String playerName) {
      return this.getBalance(this.offline(playerName));
   }

   public double getBalance(OfflinePlayer player) {
      return this.service().getBalance(player.getUniqueId(), this.currency);
   }

   public double getBalance(String playerName, String world) {
      return this.getBalance(playerName);
   }

   public double getBalance(OfflinePlayer player, String world) {
      return this.getBalance(player);
   }

   public boolean has(String playerName, double amount) {
      return this.has(this.offline(playerName), amount);
   }

   public boolean has(OfflinePlayer player, double amount) {
      return this.service().has(player.getUniqueId(), this.currency, amount);
   }

   public boolean has(String playerName, String worldName, double amount) {
      return this.has(playerName, amount);
   }

   public boolean has(OfflinePlayer player, String worldName, double amount) {
      return this.has(player, amount);
   }

   public EconomyResponse withdrawPlayer(String playerName, double amount) {
      return this.withdrawPlayer(this.offline(playerName), amount);
   }

   public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) {
      if (amount < 0.0) {
         return new EconomyResponse(0.0, this.getBalance(player), ResponseType.FAILURE, "Cannot withdraw a negative amount");
      } else if (this.rateLimited(player)) {
         return new EconomyResponse(0.0, this.getBalance(player), ResponseType.FAILURE, "Rate limited");
      } else if (!this.withdrawInternal(player, amount)) {
         return new EconomyResponse(0.0, this.getBalance(player), ResponseType.FAILURE, "Insufficient funds");
      } else {
         double newBalance = DarkGuards.alreadyPaid(this.service(), player.getUniqueId(), this.currency, amount, "VAULT_WITHDRAW", "Vault");
         return new EconomyResponse(amount, newBalance, ResponseType.SUCCESS, null);
      }
   }

   public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
      return this.withdrawPlayer(playerName, amount);
   }

   public EconomyResponse withdrawPlayer(OfflinePlayer player, String worldName, double amount) {
      return this.withdrawPlayer(player, amount);
   }

   public EconomyResponse depositPlayer(String playerName, double amount) {
      return this.depositPlayer(this.offline(playerName), amount);
   }

   public EconomyResponse depositPlayer(OfflinePlayer player, double amount) {
      if (amount < 0.0) {
         return new EconomyResponse(0.0, this.getBalance(player), ResponseType.FAILURE, "Cannot deposit a negative amount");
      } else if (this.rateLimited(player)) {
         return new EconomyResponse(0.0, this.getBalance(player), ResponseType.FAILURE, "Rate limited");
      } else {
         double newBalance = this.service().deposit(player.getUniqueId(), this.currency, amount, "VAULT_DEPOSIT", "Vault");
         return new EconomyResponse(amount, newBalance, ResponseType.SUCCESS, null);
      }
   }

   public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
      return this.depositPlayer(playerName, amount);
   }

   public EconomyResponse depositPlayer(OfflinePlayer player, String worldName, double amount) {
      return this.depositPlayer(player, amount);
   }

   public EconomyResponse createBank(String name, String player) {
      return this.notImplemented();
   }

   public EconomyResponse createBank(String name, OfflinePlayer player) {
      return this.notImplemented();
   }

   public EconomyResponse deleteBank(String name) {
      return this.notImplemented();
   }

   public EconomyResponse bankBalance(String name) {
      return this.notImplemented();
   }

   public EconomyResponse bankHas(String name, double amount) {
      return this.notImplemented();
   }

   public EconomyResponse bankWithdraw(String name, double amount) {
      return this.notImplemented();
   }

   public EconomyResponse bankDeposit(String name, double amount) {
      return this.notImplemented();
   }

   public EconomyResponse isBankOwner(String name, String playerName) {
      return this.notImplemented();
   }

   public EconomyResponse isBankOwner(String name, OfflinePlayer player) {
      return this.notImplemented();
   }

   public EconomyResponse isBankMember(String name, String playerName) {
      return this.notImplemented();
   }

   public EconomyResponse isBankMember(String name, OfflinePlayer player) {
      return this.notImplemented();
   }

   public List<String> getBanks() {
      return List.of();
   }

   public boolean createPlayerAccount(String playerName) {
      return true;
   }

   public boolean createPlayerAccount(OfflinePlayer player) {
      return true;
   }

   public boolean createPlayerAccount(String playerName, String worldName) {
      return true;
   }

   public boolean createPlayerAccount(OfflinePlayer player, String worldName) {
      return true;
   }

   private EconomyResponse notImplemented() {
      return new EconomyResponse(0.0, 0.0, ResponseType.NOT_IMPLEMENTED, "Banks are not supported");
   }

   private OfflinePlayer offline(String name) {
      Player online = Bukkit.getPlayerExact(name);
      return (OfflinePlayer)(online != null ? online : Bukkit.getOfflinePlayer(name));
   }
}
