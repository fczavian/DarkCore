package me.better.darkcore.crates;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import me.better.darkcore.util.ConfigPaths;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class KeyRegistry {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   private final Map<String, KeyDefinition> keys = new HashMap<>();

   public KeyRegistry(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), ConfigPaths.map("crates/keys.yml"));
   }

   public void load() {
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      if (!this.file.exists() && this.plugin.getResource(ConfigPaths.map("crates/keys.yml")) != null) {
         this.plugin.saveResource(ConfigPaths.map("crates/keys.yml"), false);
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      this.keys.clear();

      for (String key : this.yaml.getKeys(false)) {
         String lower = key.toLowerCase();
         if (this.yaml.isConfigurationSection(key)) {
            ConfigurationSection section = this.yaml.getConfigurationSection(key);
            KeyDefinition def = new KeyDefinition(lower, section.getString("display", key));
            def.setPhysical(section.getBoolean("physical", false));
            def.setItemTemplate(section.getString("item", null));
            this.keys.put(lower, def);
         } else {
            this.keys.put(lower, new KeyDefinition(lower, this.yaml.getString(key, key)));
         }
      }
   }

   public boolean exists(String name) {
      return this.keys.containsKey(name.toLowerCase());
   }

   public KeyDefinition get(String name) {
      return this.keys.get(name.toLowerCase());
   }

   public String getDisplayName(String name) {
      KeyDefinition def = this.keys.get(name.toLowerCase());
      return def == null ? name : def.getDisplayName();
   }

   public boolean isPhysical(String name) {
      KeyDefinition def = this.keys.get(name.toLowerCase());
      return def != null && def.isPhysical();
   }

   public Set<String> getKeyNames() {
      return this.keys.keySet();
   }

   public void create(String name, String displayName) {
      KeyDefinition def = new KeyDefinition(name.toLowerCase(), displayName);
      this.keys.put(def.getName(), def);
      this.save(def);
   }

   public void delete(String name) {
      this.keys.remove(name.toLowerCase());
      this.yaml.set(name.toLowerCase(), null);
      this.persist();
   }

   public void setPhysical(String name, boolean physical) {
      KeyDefinition def = this.get(name);
      if (def != null) {
         def.setPhysical(physical);
         this.save(def);
      }
   }

   public void setItemTemplate(String name, String serializedItem) {
      KeyDefinition def = this.get(name);
      if (def != null) {
         def.setItemTemplate(serializedItem);
         this.save(def);
      }
   }

   private void save(KeyDefinition def) {
      this.yaml.set(def.getName() + ".display", def.getDisplayName());
      this.yaml.set(def.getName() + ".physical", def.isPhysical());
      this.yaml.set(def.getName() + ".item", def.getItemTemplate());
      this.persist();
   }

   private void persist() {
      try {
         this.yaml.save(this.file);
      } catch (IOException var2) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to save keys.yml", (Throwable)var2);
      }
   }
}
