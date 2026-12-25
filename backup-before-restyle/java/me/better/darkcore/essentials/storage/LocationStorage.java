package me.better.darkcore.essentials.storage;

import me.better.darkcore.util.LegacyWorldLocations;
import java.io.File;
import java.util.LinkedHashSet;
import java.util.Set;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class LocationStorage {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   private volatile Location spawnSnapshot;
   private final YamlSaver saver;

   public LocationStorage(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "database/essentials/locations.yml");
      this.saver = new YamlSaver(plugin, "LocationStorage", this.file, () -> this.yaml);
   }

   public synchronized void load() {
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      this.spawnSnapshot = this.getSpawn();
   }

   public synchronized Location getSpawn() {
      Location configured = this.readLocation("spawn");
      if (configured != null) {
         return configured;
      } else {
         World spawnWorld = Bukkit.getWorld(NamespacedKey.minecraft("spawn"));
         return spawnWorld == null ? null : LegacyWorldLocations.destination(spawnWorld);
      }
   }

   public synchronized void setSpawn(Location location) {
      this.writeLocation("spawn", location);
      this.spawnSnapshot = location.clone();
      this.save();
   }

   public synchronized Location getSpawnForLogin() {
      Location snapshot = this.spawnSnapshot;
      return snapshot == null ? null : snapshot.clone();
   }

   public synchronized boolean hasWarp(String name) {
      return this.yaml.contains("warps." + name.toLowerCase());
   }

   public synchronized Location getWarp(String name) {
      return this.readLocation("warps." + name.toLowerCase());
   }

   public synchronized void setWarp(String name, Location location) {
      this.writeLocation("warps." + name.toLowerCase(), location);
      this.save();
   }

   public synchronized void deleteWarp(String name) {
      this.yaml.set("warps." + name.toLowerCase(), null);
      this.save();
   }

   public synchronized Set<String> getWarpNames() {
      Set<String> names = new LinkedHashSet<>();
      if (this.yaml.isConfigurationSection("warps")) {
         names.addAll(this.yaml.getConfigurationSection("warps").getKeys(false));
      }

      return names;
   }

   private synchronized Location readLocation(String path) {
      if (!this.yaml.contains(path + ".world")) {
         return null;
      } else {
         World world = Bukkit.getWorld(this.yaml.getString(path + ".world"));
         return world == null
            ? null
            : new Location(
               world,
               this.yaml.getDouble(path + ".x"),
               this.yaml.getDouble(path + ".y"),
               this.yaml.getDouble(path + ".z"),
               (float)this.yaml.getDouble(path + ".yaw"),
               (float)this.yaml.getDouble(path + ".pitch")
            );
      }
   }

   private synchronized void writeLocation(String path, Location location) {
      this.yaml.set(path + ".world", location.getWorld().getName());
      this.yaml.set(path + ".x", location.getX());
      this.yaml.set(path + ".y", location.getY());
      this.yaml.set(path + ".z", location.getZ());
      this.yaml.set(path + ".yaw", (double)location.getYaw());
      this.yaml.set(path + ".pitch", (double)location.getPitch());
   }

   private synchronized void save() {
      this.saver.requestSave();
   }

   public synchronized void shutdown() {
      this.saver.shutdown();
   }
}
