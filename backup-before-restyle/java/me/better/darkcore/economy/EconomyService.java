package me.better.darkcore.economy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.economy.storage.BalanceCache;
import me.better.darkcore.economy.storage.EconomyStorage;
import me.better.darkcore.economy.util.TransactionFileLogger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

public class EconomyService {
   private final EconomyConfig config;
   private final CurrencyRegistry currencies;
   private final EconomyStorage storage;
   private final BalanceCache cache;
   private final TransactionFileLogger fileLogger;
   private final Map<String, List<LeaderboardEntry>> leaderboards = new ConcurrentHashMap<>();

   public EconomyService(EconomyConfig config, CurrencyRegistry currencies, EconomyStorage storage, BalanceCache cache, TransactionFileLogger fileLogger) {
      this.config = config;
      this.currencies = currencies;
      this.storage = storage;
      this.cache = cache;
      this.fileLogger = fileLogger;
   }

   public synchronized double getBalance(UUID uuid, Currency currency) {
      Double cached = this.cache.get(uuid, currency.getId());
      if (cached != null) {
         return cached;
      } else {
         Double stored = this.storage.getBalance(uuid, currency.getId());
         double value = stored != null ? stored : currency.getStartValue();
         this.cache.put(uuid, currency.getId(), value, false);
         return value;
      }
   }

   public boolean has(UUID uuid, Currency currency, double amount) {
      return this.getBalance(uuid, currency) >= amount;
   }

   public synchronized void setBalance(UUID uuid, Currency currency, double newValue, String type, double logAmount, String actor) {
      double clamped = currency.clamp(newValue);
      this.cache.put(uuid, currency.getId(), clamped, true);
      this.log(uuid, currency, type, logAmount, clamped, actor);
   }

   public synchronized double deposit(UUID uuid, Currency currency, double amount, String type, String actor) {
      double newValue = this.getBalance(uuid, currency) + amount;
      double clamped = currency.clamp(newValue);
      this.cache.put(uuid, currency.getId(), clamped, true);
      this.log(uuid, currency, type, amount, clamped, actor);
      return clamped;
   }

   public synchronized double withdraw(UUID uuid, Currency currency, double amount, String type, String actor) {
      double newValue = this.getBalance(uuid, currency) - amount;
      double clamped = currency.clamp(newValue);
      this.cache.put(uuid, currency.getId(), clamped, true);
      this.log(uuid, currency, type, -amount, clamped, actor);
      return clamped;
   }

   public synchronized boolean transfer(UUID from, UUID to, Currency currency, double amount, String actorName) {
      if (!this.has(from, currency, amount)) {
         return false;
      } else {
         this.withdraw(from, currency, amount, "PAY_SEND", actorName);
         this.deposit(to, currency, amount, "PAY_RECEIVE", actorName);
         return true;
      }
   }

   private void log(UUID uuid, Currency currency, String type, double amount, double balanceAfter, String actor) {
      if (this.config.isTransactionLogDatabaseEnabled()) {
         this.storage.insertLog(uuid, currency.getId(), type, amount, balanceAfter, actor, System.currentTimeMillis());
      }

      if (this.config.isTransactionLogFileEnabled()) {
         this.fileLogger.log(uuid, currency.getId(), type, amount, balanceAfter, actor);
      }
   }

   public BalanceCache getCache() {
      return this.cache;
   }

   public EconomyStorage getStorage() {
      return this.storage;
   }

   public List<LeaderboardEntry> getLeaderboard(String currencyId) {
      return this.leaderboards.getOrDefault(currencyId, List.of());
   }

   public void refreshLeaderboard(Currency currency) {
      if (currency.isLeaderboardEnabled()) {
         List<Entry<UUID, Double>> top = this.storage
            .getTopAbove(currency.getId(), this.config.getLeaderboardMinimumBalance(), this.config.getLeaderboardTopSize());
         List<LeaderboardEntry> entries = new ArrayList<>();
         int rank = 1;

         for (Entry<UUID, Double> entry : top) {
            OfflinePlayer player = Bukkit.getOfflinePlayer(entry.getKey());
            String name = player.getName() != null ? player.getName() : entry.getKey().toString().substring(0, 8);
            entries.add(new LeaderboardEntry(rank++, entry.getKey(), name, entry.getValue()));
         }

         this.leaderboards.put(currency.getId(), entries);
      }
   }
}
