package me.better.darkcore.crates;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import me.better.darkcore.util.ConfigPaths;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class CrateRegistry {
   private final JavaPlugin plugin;
   private final File dataDir;
   private final File previewsDir;
   private final Map<String, CrateDefinition> crates = new HashMap<>();
   private final Map<String, String> locationIndex = new HashMap<>();

   public CrateRegistry(JavaPlugin plugin) {
      this.plugin = plugin;
      this.dataDir = new File(plugin.getDataFolder(), ConfigPaths.map("crates/data"));
      this.previewsDir = new File(plugin.getDataFolder(), ConfigPaths.map("crates/previews"));
      // DarkCore ships no premade crates: make them in-game with /crate create.
      this.dataDir.mkdirs();
      this.previewsDir.mkdirs();
   }

   public void loadAll() {
      this.crates.clear();
      this.locationIndex.clear();
      File[] files = this.dataDir.listFiles((dir, namex) -> namex.endsWith(".yml"));
      if (files != null) {
         for (File file : files) {
            String name = file.getName().substring(0, file.getName().length() - 4);
            CrateDefinition crate = new CrateDefinition(name);
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            crate.setKeyName(yaml.getString("key"));
            crate.getLocations().addAll(yaml.getStringList("locations"));
            crate.getRewards().addAll(yaml.getStringList("rewards"));
            CrateItemFactory.load(this.plugin, yaml, crate);
            this.crates.put(name.toLowerCase(), crate);

            for (String location : crate.getLocations()) {
               this.locationIndex.put(location, name.toLowerCase());
            }
         }
      }
   }

   public boolean exists(String name) {
      return this.crates.containsKey(name.toLowerCase());
   }

   public Optional<CrateDefinition> get(String name) {
      return Optional.ofNullable(this.crates.get(name.toLowerCase()));
   }

   public Optional<CrateDefinition> getByLocation(String locationKey) {
      String name = this.locationIndex.get(locationKey);
      return name == null ? Optional.empty() : this.get(name);
   }

   public Map<String, CrateDefinition> getAll() {
      return this.crates;
   }

   public CrateDefinition create(String name) {
      CrateDefinition crate = new CrateDefinition(name);
      this.crates.put(name.toLowerCase(), crate);
      this.save(crate);
      this.copyDefaultPreview(name);
      return crate;
   }

   public void delete(String name) {
      CrateDefinition crate = this.crates.remove(name.toLowerCase());
      if (crate != null) {
         for (String location : crate.getLocations()) {
            this.locationIndex.remove(location);
         }
      }

      new File(this.dataDir, name + ".yml").delete();
      new File(this.previewsDir, name + ".yml").delete();
   }

   public void addLocation(CrateDefinition crate, String locationKey) {
      crate.getLocations().add(locationKey);
      this.locationIndex.put(locationKey, crate.getName().toLowerCase());
      this.save(crate);
   }

   public void removeLocation(CrateDefinition crate, String locationKey) {
      crate.getLocations().remove(locationKey);
      this.locationIndex.remove(locationKey);
      this.save(crate);
   }

   public void save(CrateDefinition crate) {
      File file = new File(this.dataDir, crate.getName() + ".yml");
      // Load first so the hand-written items: and rarities: sections survive.
      YamlConfiguration yaml = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
      yaml.set("key", crate.getKeyName());
      yaml.set("locations", new ArrayList<>(crate.getLocations()));
      yaml.set("rewards", crate.getRewards().stream().filter(r -> !crate.isBuilt(r)).toList());

      try {
         yaml.save(file);
      } catch (IOException var4) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to save crate " + crate.getName(), (Throwable)var4);
      }
   }

   public File getPreviewFile(String crateName) {
      return new File(this.previewsDir, crateName + ".yml");
   }

   public void setPreviewOverride(String crateName, int slot, String serializedItem) {
      File file = this.getPreviewFile(crateName);
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      yaml.set("Reward.Custom." + slot, serializedItem);

      try {
         yaml.save(file);
      } catch (IOException var7) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to save preview override for " + crateName, (Throwable)var7);
      }
   }

   public void removePreviewOverride(String crateName, int slot) {
      File file = this.getPreviewFile(crateName);
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      yaml.set("Reward.Custom." + slot, null);

      try {
         yaml.save(file);
      } catch (IOException var6) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to save preview override for " + crateName, (Throwable)var6);
      }
   }

   private void copyDefaultPreview(String crateName) {
      File target = this.getPreviewFile(crateName);
      if (!target.exists()) {
         try {
            try (InputStream in = this.plugin.getResource(ConfigPaths.map("crates/preview-default.yml"))) {
               if (in != null) {
                  Files.copy(in, target.toPath());
                  return;
               }
            }
         } catch (IOException var8) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to create preview for crate " + crateName, (Throwable)var8);
         }
      }
   }
}
