package me.better.darkcore.economy.storage;

import java.io.File;
import java.util.UUID;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class PayToggleStorage {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   private final YamlSaver saver;

   public PayToggleStorage(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "database/economy/paytoggle.yml");
      this.saver = new YamlSaver(plugin, "PayToggleStorage", this.file, () -> this.yaml);
   }

   public synchronized void load() {
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
   }

   public synchronized boolean isAccepting(UUID uuid) {
      return this.yaml.getBoolean(uuid.toString(), true);
   }

   public synchronized void setAccepting(UUID uuid, boolean accepting) {
      this.yaml.set(uuid.toString(), accepting);
      this.saver.requestSave();
   }

   public synchronized void shutdown() {
      this.saver.shutdown();
   }
}
