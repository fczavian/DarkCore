package me.better.darkcore.crates;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class KeyStorage {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   private final YamlSaver saver;

   public KeyStorage(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "database/crates/keydata.yml");
      this.saver = new YamlSaver(plugin, "KeyStorage", this.file, () -> this.yaml);
   }

   public synchronized void load() {
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
   }

   public synchronized int getBalance(UUID player, String key) {
      return this.yaml.getInt("players." + player + "." + key.toLowerCase(), 0);
   }

   public synchronized Map<String, Integer> getBalances(UUID player) {
      Map<String, Integer> result = new HashMap<>();
      ConfigurationSection section = this.yaml.getConfigurationSection("players." + player);
      if (section != null) {
         for (String key : section.getKeys(false)) {
            result.put(key, section.getInt(key));
         }
      }

      return result;
   }

   public synchronized void setBalance(UUID player, String key, int amount) {
      this.yaml.set("players." + player + "." + key.toLowerCase(), Math.max(0, amount));
      this.save();
   }

   public synchronized void addBalance(UUID player, String key, int amount) {
      this.setBalance(player, key, this.getBalance(player, key) + amount);
   }

   public synchronized boolean consume(UUID player, String key) {
      int balance = this.getBalance(player, key);
      if (balance <= 0) {
         return false;
      } else {
         this.setBalance(player, key, balance - 1);
         return true;
      }
   }

   public synchronized void reset(UUID player) {
      this.yaml.set("players." + player, null);
      this.save();
   }

   private synchronized void save() {
      this.saver.requestSave();
   }

   public synchronized void shutdown() {
      this.saver.shutdown();
   }
}
