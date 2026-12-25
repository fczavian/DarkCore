package me.better.darkcore.economy;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import me.better.darkcore.economy.command.CurrencyCommand;
import me.better.darkcore.economy.command.PayCommand;
import me.better.darkcore.economy.command.PayToggleCommand;
import me.better.darkcore.economy.storage.BalanceCache;
import me.better.darkcore.economy.storage.EconomyStorage;
import me.better.darkcore.economy.storage.PayToggleStorage;
import me.better.darkcore.economy.util.CommandRegistrar;
import me.better.darkcore.economy.util.TransactionFileLogger;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.ModuleConfig;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public class EconomyModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private EconomyConfig config;
   private EconomyMessages messages;
   private CurrencyRegistry currencies;
   private EconomyStorage storage;
   private BalanceCache cache;
   private TransactionFileLogger fileLogger;
   private EconomyService service;
   private PayToggleStorage payToggleStorage;
   private final List<CurrencyCommand> registeredCommands = new ArrayList<>();
   private PayCommand payCommand;
   private PayToggleCommand payToggleCommand;
   private VaultEconomyProvider vaultProvider;
   private ScheduledTask flushTask;
   private ScheduledTask leaderboardTask;
   private final Map<UUID, Long> payCooldown = Collections.synchronizedMap(new HashMap<>());
   private final Map<String, Long> adminCooldown = Collections.synchronizedMap(new HashMap<>());

   public EconomyModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "economy";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "economy/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "economy/messages.yml");
      this.config = new EconomyConfig(this.configFile);
      this.messages = new EconomyMessages(this.messagesFile);
      this.currencies = new CurrencyRegistry(this.plugin);
      this.currencies.load();
      this.storage = new EconomyStorage(this.plugin, DatabaseFolder.root(this.plugin));
      this.storage.connect();
      this.cache = new BalanceCache(this.config.getCacheMaxSize());
      this.fileLogger = new TransactionFileLogger(this.plugin);
      this.service = new EconomyService(this.config, this.currencies, this.storage, this.cache, this.fileLogger);
      this.payToggleStorage = new PayToggleStorage(this.plugin);
      this.payToggleStorage.load();
      this.recoverPendingFlushes();
      this.registeredCommands.clear();

      for (Currency currency : this.currencies.getAll()) {
         List<String> aliases = currency.getAliases();
         String name = aliases.isEmpty() ? currency.getId() : aliases.get(0);
         List<String> rest = new ArrayList<>(aliases.size() > 1 ? aliases.subList(1, aliases.size()) : List.of());
         if (!name.equalsIgnoreCase(currency.getId())) {
            rest.add(currency.getId());
         }

         CurrencyCommand command = new CurrencyCommand(this, currency, name, rest);
         CommandRegistrar.register(this.plugin, command);
         this.registeredCommands.add(command);
      }

      this.payCommand = new PayCommand(this);
      CommandRegistrar.register(this.plugin, this.payCommand);
      this.payToggleCommand = new PayToggleCommand(this);
      CommandRegistrar.register(this.plugin, this.payToggleCommand);
      if (this.config.isVaultEnabled()) {
         this.currencies
            .get(this.config.getVaultCurrency())
            .ifPresentOrElse(
               currencyx -> {
                  if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
                     this.vaultProvider = new VaultEconomyProvider(this, currencyx);
                     Bukkit.getServicesManager().register(Economy.class, this.vaultProvider, this.plugin, ServicePriority.Highest);
                  } else {
                     this.plugin.getLogger().info("Vault integration enabled in economy/config.yml but Vault isn't installed -- skipping.");
                  }
               },
               () -> this.plugin
                  .getLogger()
                  .warning(
                     "Integration.Vault.EconomyCurrency '"
                        + this.config.getVaultCurrency()
                        + "' does not match any loaded currency -- Vault integration disabled."
                  )
            );
      }

      long flushTicks = this.config.getFlushIntervalSeconds() * 20L;
      this.flushTask = FoliaTasks.asyncTimer(this.plugin, this::flushDirty, flushTicks, flushTicks);
      long leaderboardTicks = this.config.getLeaderboardRefreshSeconds() * 20L;
      this.leaderboardTask = FoliaTasks.asyncTimer(this.plugin, this::refreshLeaderboards, 20L, leaderboardTicks);
   }

   private synchronized void flushDirty() {
      if (this.storage != null && this.cache != null) {
         int chunkSize = this.config.getFlushBatchChunkSize();

         while (true) {
            Map<String, Double> chunk = this.cache.drainDirty(chunkSize);
            if (chunk.isEmpty()) {
               return;
            }

            try {
               this.storage.saveBalances(chunk);
               this.cache.flushSucceeded(chunk);
            } catch (RuntimeException var4) {
               this.cache.flushFailed(chunk);
               this.plugin.getLogger().log(Level.SEVERE, "Economy flush failed; " + chunk.size() + " balance(s) will be retried", (Throwable)var4);
               return;
            }
         }
      }
   }

   private void refreshLeaderboards() {
      for (Currency currency : this.currencies.getAll()) {
         this.service.refreshLeaderboard(currency);
      }
   }

   @Override
   public void disable() {
      if (this.flushTask != null) {
         this.flushTask.cancel();
         this.flushTask = null;
      }

      if (this.leaderboardTask != null) {
         this.leaderboardTask.cancel();
         this.leaderboardTask = null;
      }

      if (this.vaultProvider != null) {
         Bukkit.getServicesManager().unregister(Economy.class, this.vaultProvider);
         this.vaultProvider = null;
      }

      for (CurrencyCommand command : this.registeredCommands) {
         CommandRegistrar.unregister(this.plugin, command);
      }

      this.registeredCommands.clear();
      if (this.payCommand != null) {
         CommandRegistrar.unregister(this.plugin, this.payCommand);
         this.payCommand = null;
      }

      if (this.payToggleCommand != null) {
         CommandRegistrar.unregister(this.plugin, this.payToggleCommand);
         this.payToggleCommand = null;
      }

      if (this.cache != null && this.storage != null) {
         this.flushAllWithDeadline();
      }

      if (this.storage != null) {
         this.storage.disconnect();
      }

      if (this.payToggleStorage != null) {
         this.payToggleStorage.shutdown();
      }
   }

   private synchronized void flushAllWithDeadline() {
      long deadline = System.currentTimeMillis() + this.config.getShutdownTimeoutSeconds() * 1000L;
      int chunkSize = this.config.getFlushBatchChunkSize();
      Map<String, Double> unsaved = new HashMap<>();

      while (true) {
         Map<String, Double> chunk = this.cache.drainDirty(chunkSize);
         if (chunk.isEmpty()) {
            break;
         }

         if (System.currentTimeMillis() > deadline) {
            unsaved.putAll(chunk);
            unsaved.putAll(this.cache.drainAllDirty());
            break;
         }

         try {
            this.storage.saveBalances(chunk);
            this.cache.flushSucceeded(chunk);
         } catch (RuntimeException var7) {
            this.plugin.getLogger().log(Level.SEVERE, "Economy shutdown flush failed", (Throwable)var7);
            unsaved.putAll(chunk);
            unsaved.putAll(this.cache.drainAllDirty());
            break;
         }
      }

      if (!unsaved.isEmpty()) {
         this.writeRecoveryFile(unsaved);
         this.plugin
            .getLogger()
            .warning("Economy shutdown flush could not save " + unsaved.size() + " balance(s); wrote them to a recovery file to be replayed on next start.");
      }
   }

   private void writeRecoveryFile(Map<String, Double> entries) {
      File dir = DatabaseFolder.of(this.plugin, "economy");
      if (!dir.exists()) {
         dir.mkdirs();
      }

      File file = new File(dir, "recovery-" + System.currentTimeMillis() + ".yml");
      YamlConfiguration yaml = new YamlConfiguration();

      for (Entry<String, Double> entry : entries.entrySet()) {
         yaml.set(entry.getKey().replace('|', '.'), entry.getValue());
      }

      try {
         yaml.save(file);
      } catch (IOException var7) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to write economy recovery file (balances lost): " + entries, (Throwable)var7);
      }
   }

   private void recoverPendingFlushes() {
      File dir = DatabaseFolder.of(this.plugin, "economy");
      File[] files = dir.listFiles((d, name) -> name.startsWith("recovery-") && name.endsWith(".yml"));
      if (files != null && files.length != 0) {
         for (File file : files) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

            for (String uuidKey : yaml.getKeys(true)) {
               if (yaml.isDouble(uuidKey) || yaml.isInt(uuidKey)) {
                  int lastDot = uuidKey.lastIndexOf(46);
                  if (lastDot > 0) {
                     String uuidPart = uuidKey.substring(0, lastDot);
                     String currencyPart = uuidKey.substring(lastDot + 1);

                     try {
                        UUID uuid = UUID.fromString(uuidPart);
                        this.cache.put(uuid, currencyPart, yaml.getDouble(uuidKey), true);
                     } catch (IllegalArgumentException var14) {
                     }
                  }
               }
            }

            file.delete();
         }

         this.plugin.getLogger().info("Replayed " + files.length + " economy recovery file(s) from a previous shutdown.");
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.enable();
   }

   public EconomyConfig getConfig() {
      return this.config;
   }

   public EconomyMessages getMessages() {
      return this.messages;
   }

   public CurrencyRegistry getCurrencies() {
      return this.currencies;
   }

   public EconomyService getService() {
      return this.service;
   }

   public PayToggleStorage getPayToggleStorage() {
      return this.payToggleStorage;
   }

   public EconomyStorage getStorage() {
      return this.storage;
   }

   public boolean tryPayCooldown(Player player) {
      long cooldownMs = this.config.getPayCooldownMs();
      if (cooldownMs <= 0L) {
         return true;
      } else {
         long now = System.currentTimeMillis();
         Long last = this.payCooldown.get(player.getUniqueId());
         if (last != null && now - last < cooldownMs) {
            return false;
         } else {
            this.payCooldown.put(player.getUniqueId(), now);
            return true;
         }
      }
   }

   public boolean tryAdminCooldown(CommandSender sender) {
      long cooldownMs = this.config.getAdminCooldownMs();
      if (cooldownMs <= 0L) {
         return true;
      } else if (sender instanceof Player player) {
         String key = player.getUniqueId().toString();
         long now = System.currentTimeMillis();
         Long last = this.adminCooldown.get(key);
         if (last != null && now - last < cooldownMs) {
            return false;
         } else {
            this.adminCooldown.put(key, now);
            return true;
         }
      } else {
         return true;
      }
   }
}
