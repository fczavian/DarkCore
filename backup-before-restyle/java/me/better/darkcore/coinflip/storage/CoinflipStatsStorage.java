package me.better.darkcore.coinflip.storage;

import java.io.File;
import java.util.UUID;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class CoinflipStatsStorage {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   private final YamlSaver saver;

   public CoinflipStatsStorage(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "database/coinflip/stats.yml");
      this.saver = new YamlSaver(plugin, "CoinflipStatsStorage", this.file, () -> this.yaml);
   }

   public synchronized void load() {
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
   }

   public synchronized int getWins(UUID uuid) {
      return this.yaml.getInt(uuid + ".wins", 0);
   }

   public synchronized int getLosses(UUID uuid) {
      return this.yaml.getInt(uuid + ".losses", 0);
   }

   public synchronized double getTotalProfit(UUID uuid) {
      return this.yaml.getDouble(uuid + ".total-profit", 0.0);
   }

   public synchronized double getTotalLoss(UUID uuid) {
      return this.yaml.getDouble(uuid + ".total-loss", 0.0);
   }

   public synchronized void setStats(UUID uuid, int wins, int losses, double totalProfit, double totalLoss) {
      this.yaml.set(uuid + ".wins", wins);
      this.yaml.set(uuid + ".losses", losses);
      this.yaml.set(uuid + ".total-profit", totalProfit);
      this.yaml.set(uuid + ".total-loss", totalLoss);
      this.save();
   }

   public synchronized void recordWin(UUID uuid, double profit) {
      this.yaml.set(uuid + ".wins", this.getWins(uuid) + 1);
      this.yaml.set(uuid + ".total-profit", this.getTotalProfit(uuid) + profit);
      this.save();
   }

   public synchronized void recordLoss(UUID uuid, double loss) {
      this.yaml.set(uuid + ".losses", this.getLosses(uuid) + 1);
      this.yaml.set(uuid + ".total-loss", this.getTotalLoss(uuid) + loss);
      this.save();
   }

   private synchronized void save() {
      this.saver.requestSave();
   }

   public synchronized void shutdown() {
      this.saver.shutdown();
   }
}
