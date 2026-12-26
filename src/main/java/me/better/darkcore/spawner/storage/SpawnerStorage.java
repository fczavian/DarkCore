package me.better.darkcore.spawner.storage;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class SpawnerStorage {
   private final JavaPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   private final Map<String, SpawnerData> spawners = new LinkedHashMap<>();
   private final YamlSaver saver;

   public SpawnerStorage(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "database/spawners/data.yml");
      this.saver = new YamlSaver(plugin, "SpawnerStorage", this.file, () -> this.yaml, this::writeToYaml);
   }

   private void load$locked() {
      this.spawners.clear();
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      ConfigurationSection root = this.yaml.getConfigurationSection("spawners");
      if (root != null) {
         for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section != null) {
               String mobId = section.getString("mob-id", "");
               int amount = section.getInt("amount", 1);
               String ownerRaw = section.getString("owner", null);
               UUID owner = null;
               if (ownerRaw != null) {
                  try {
                     owner = UUID.fromString(ownerRaw);
                  } catch (IllegalArgumentException var14) {
                  }
               }

               SpawnerData data = new SpawnerData(key, mobId, amount, owner);
               data.bind(section.getString("world-id"), section.getString("instance-id"));
               data.setPending(section.getString("pending-transfer"));
               if (data.getInstanceId() != null && ("place " + data.getInstanceId()).equals(data.getPending()))
                  data.setPending("recover-place " + data.getInstanceId());
               if (data.getPending() != null) {
                  this.plugin.getLogger().warning("Spawner locked for reconciliation: " + key + " " + data.getPending());
               }
               data.setExp(section.getInt("exp", 0));

               for (Object raw : section.getList("items", List.of())) {
                  if (raw instanceof ItemStack stack) {
                     data.getItems().add(stack);
                  }
               }

               this.spawners.put(key, data);
            }
         }
      }
   }

   private void save$locked() {
      this.saver.requestSave();
   }

   private void writeToYaml$locked() {
      this.yaml.set("spawners", null);

      for (SpawnerData data : this.spawners.values()) {
         String path = "spawners." + this.keyPath(data.getLocationKey());
         this.yaml.set(path + ".mob-id", data.getMobId());
         this.yaml.set(path + ".world-id", data.getWorldId());
         this.yaml.set(path + ".instance-id", data.getInstanceId());
         this.yaml.set(path + ".pending-transfer", data.getPending());
         this.yaml.set(path + ".amount", data.getAmount());
         this.yaml.set(path + ".owner", data.getOwner() == null ? null : data.getOwner().toString());
         this.yaml.set(path + ".exp", data.getExp());
         this.yaml.set(path + ".items", data.getItems().stream().map(ItemStack::clone).toList());
      }
   }

   private String keyPath$locked(String locationKey) {
      return locationKey.replace(".", ";");
   }

   private Map<String, SpawnerData> getAll$locked() {
      return new LinkedHashMap<>(this.spawners);
   }

   private SpawnerData get$locked(String locationKey) {
      return this.spawners.get(locationKey);
   }

   private void put$locked(SpawnerData data) {
      this.spawners.put(data.getLocationKey(), data);
   }

   private void remove$locked(String locationKey) {
      this.spawners.remove(locationKey);
   }

   private int countByOwner$locked(UUID owner) {
      int count = 0;

      for (SpawnerData data : this.spawners.values()) {
         if (owner.equals(data.getOwner())) {
            count++;
         }
      }

      return count;
   }

   private void shutdown$locked() {
      this.saver.shutdown();
   }

   public void load() {
      synchronized (SpawnerData.class) {
         this.load$locked();
      }
   }

   public java.util.concurrent.CompletableFuture<Boolean> checkpoint() {
      return this.saver.checkpoint();
   }

   public void save() {
      synchronized (SpawnerData.class) {
         this.save$locked();
      }
   }

   private void writeToYaml() {
      synchronized (SpawnerData.class) {
         this.writeToYaml$locked();
      }
   }

   private String keyPath(String var1) {
      String var10000;
      synchronized (SpawnerData.class) {
         var10000 = this.keyPath$locked(var1);
      }

      return var10000;
   }

   public Map<String, SpawnerData> getAll() {
      Map var10000;
      synchronized (SpawnerData.class) {
         var10000 = this.getAll$locked();
      }

      return var10000;
   }

   public SpawnerData get(String var1) {
      SpawnerData var10000;
      synchronized (SpawnerData.class) {
         var10000 = this.get$locked(var1);
      }

      return var10000;
   }

   public void put(SpawnerData var1) {
      synchronized (SpawnerData.class) {
         this.put$locked(var1);
      }
   }

   public void remove(String var1) {
      synchronized (SpawnerData.class) {
         this.remove$locked(var1);
      }
   }

   public int countByOwner(UUID var1) {
      int var10000;
      synchronized (SpawnerData.class) {
         var10000 = this.countByOwner$locked(var1);
      }

      return var10000;
   }

   public void shutdown() {
      this.shutdown$locked();
   }
}
