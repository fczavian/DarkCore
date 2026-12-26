package me.better.darkcore.util;

import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class ModuleConfig {
   private final JavaPlugin plugin;
   private final String relativePath;
   private final File file;
   private YamlConfiguration yaml;

   public ModuleConfig(JavaPlugin plugin, String relativePath) {
      this.plugin = plugin;
      this.relativePath = relativePath;
      this.file = new File(plugin.getDataFolder(), ConfigPaths.map(relativePath));
      this.load();
   }

   public void load() {
      if (!this.file.exists()) {
         this.plugin.saveResource(ConfigPaths.map(this.relativePath), false);
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
   }

   public void reload() {
      this.load();
   }

   public void save() {
      this.trySave();
   }

   public boolean trySave() {
      try {
         this.yaml.save(this.file);
         return true;
      } catch (IOException var2) {
         this.plugin.getLogger().warning("Failed to save " + this.relativePath + ": " + var2.getMessage());
         return false;
      }
   }

   public JavaPlugin plugin() {
      return this.plugin;
   }

   public YamlConfiguration yaml() {
      return this.yaml;
   }
}
