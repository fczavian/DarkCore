package me.better.darkcore.cosmetics;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class CosmeticStorage {
   private final JavaPlugin plugin;
   private final File file;
   private final String rootKey;
   private YamlConfiguration yaml;
   private final Map<UUID, String> cache = new HashMap<>();
   private final YamlSaver saver;

   public CosmeticStorage(JavaPlugin plugin, String relativePath, String rootKey) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), ConfigPaths.map(relativePath));
      this.rootKey = rootKey;
      this.saver = new YamlSaver(plugin, "CosmeticStorage-" + rootKey, this.file, () -> this.yaml);
      this.load();
   }

   public synchronized void load() {
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      this.cache.clear();
      if (this.yaml.isConfigurationSection(this.rootKey)) {
         for (String key : this.yaml.getConfigurationSection(this.rootKey).getKeys(false)) {
            try {
               this.cache.put(UUID.fromString(key), this.yaml.getString(this.rootKey + "." + key));
            } catch (IllegalArgumentException var4) {
            }
         }
      }
   }

   public synchronized String get(UUID uuid) {
      return this.cache.get(uuid);
   }

   public synchronized void set(UUID uuid, String value) {
      if (value == null) {
         this.cache.remove(uuid);
         this.yaml.set(this.rootKey + "." + uuid, null);
      } else {
         this.cache.put(uuid, value);
         this.yaml.set(this.rootKey + "." + uuid, value);
      }

      this.save();
   }

   private synchronized void save() {
      this.saver.requestSave();
   }

   public synchronized void shutdown() {
      this.saver.shutdown();
   }
}
