package me.better.darkcore.essentials.storage;

import java.io.File;
import java.util.UUID;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class PlayerDataStorage {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   private final YamlSaver saver;

   public PlayerDataStorage(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "database/essentials/playerdata.yml");
      this.saver = new YamlSaver(plugin, "PlayerDataStorage", this.file, () -> this.yaml);
   }

   public synchronized void load() {
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
   }

   public synchronized boolean isAcceptingTeleports(UUID uuid) {
      return this.yaml.getBoolean(uuid + ".tptoggle", true);
   }

   public synchronized void setAcceptingTeleports(UUID uuid, boolean accepting) {
      this.yaml.set(uuid + ".tptoggle", accepting);
      this.save();
   }

   public synchronized void setLastLocation(UUID uuid, String name, Location location) {
      String path = uuid + ".last-location";
      this.yaml.set(path + ".world", location.getWorld().getName());
      this.yaml.set(path + ".x", location.getX());
      this.yaml.set(path + ".y", location.getY());
      this.yaml.set(path + ".z", location.getZ());
      this.yaml.set(path + ".yaw", (double)location.getYaw());
      this.yaml.set(path + ".pitch", (double)location.getPitch());
      this.yaml.set(uuid + ".last-name", name);
      this.save();
   }

   public synchronized Location getLastLocation(UUID uuid) {
      String path = uuid + ".last-location";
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

   private synchronized void save() {
      this.saver.requestSave();
   }

   public synchronized void shutdown() {
      this.saver.shutdown();
   }
}
