package me.better.darkcore.spawner;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.better.darkcore.spawner.model.DropEntry;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.util.ConfigPaths;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.java.JavaPlugin;

public class MobRegistry {
   private static final String[] BUNDLED_MOBS = new String[]{"blaze", "cow", "creeper", "enderman", "skeleton", "spider", "zombie", "breeze", "evoker", "iron_golem", "witch", "magma_cube", "guardian", "slime", "drowned", "sheep", "pig", "chicken"};
   private final JavaPlugin plugin;
   private final File mobsDir;
   private final Map<String, MobDefinition> mobs = new LinkedHashMap<>();

   public MobRegistry(JavaPlugin plugin) {
      this.plugin = plugin;
      this.mobsDir = new File(plugin.getDataFolder(), ConfigPaths.map("spawners/mobs"));
      if (!this.mobsDir.exists()) {
         this.mobsDir.mkdirs();
      }
   }

   public void loadAll() {
      for (String name : BUNDLED_MOBS) {
         String relative = "spawners/mobs/" + name + ".yml";
         if (!new File(this.plugin.getDataFolder(), ConfigPaths.map(relative)).exists()) {
            this.plugin.saveResource(ConfigPaths.map(relative), false);
         }
      }

      this.mobs.clear();
      File[] files = this.mobsDir.listFiles((dir, namex) -> namex.toLowerCase().endsWith(".yml"));
      if (files != null) {
         for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4).toLowerCase();
            MobDefinition definition = this.load(id, file);
            if (definition != null) {
               this.mobs.put(id, definition);
            }
         }
      }
   }

   private MobDefinition load(String id, File file) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

      EntityType mobType;
      try {
         mobType = EntityType.valueOf(yaml.getString("mob-type", "ZOMBIE").toUpperCase());
      } catch (IllegalArgumentException var20) {
         mobType = EntityType.ZOMBIE;
      }

      Material material = Material.matchMaterial(yaml.getString("material", "SPAWNER"));
      if (material == null) {
         material = Material.SPAWNER;
      }

      String name = yaml.getString("name", id);
      int interval = Math.max(1, yaml.getInt("production.interval", 10));
      int maxSlots = Math.max(1, yaml.getInt("production.max-slots", 45));
      List<DropEntry> drops = new ArrayList<>();
      ConfigurationSection dropsSection = yaml.getConfigurationSection("drops");
      if (dropsSection != null) {
         for (String dropId : dropsSection.getKeys(false)) {
            ConfigurationSection dropSection = dropsSection.getConfigurationSection(dropId);
            if (dropSection != null) {
               Material dropMaterial = Material.matchMaterial(dropSection.getString("material", "STONE"));
               if (dropMaterial != null) {
                  int amount = Math.max(1, dropSection.getInt("amount", 1));
                  double chance = dropSection.getDouble("chance", 100.0);
                  double sellPrice = dropSection.getDouble("sell-price", -1.0);
                  drops.add(new DropEntry(dropId, dropMaterial, amount, chance, sellPrice));
               }
            }
         }
      }

      int expAmount = yaml.getInt("exp.amount", 0);
      int maxExp = Math.max(0, yaml.getInt("exp.max", 0));
      return new MobDefinition(id, mobType, material, name, interval, maxSlots, drops, expAmount, maxExp);
   }

   public Optional<MobDefinition> get(String id) {
      return id == null ? Optional.empty() : Optional.ofNullable(this.mobs.get(id.toLowerCase()));
   }

   public Map<String, MobDefinition> getAll() {
      return this.mobs;
   }
}
