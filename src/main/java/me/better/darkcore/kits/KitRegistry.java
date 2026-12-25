package me.better.darkcore.kits;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import me.better.darkcore.util.ConfigPaths;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class KitRegistry {
   private final JavaPlugin plugin;
   private final File file;
   private final Map<String, Kit> kits = new LinkedHashMap<>();
   private final Set<String> busy = ConcurrentHashMap.newKeySet();

   public KitRegistry(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), ConfigPaths.map("kits/kit.yml"));
   }

   public void load() {
      this.kits.clear();
      if (!this.file.getParentFile().exists()) {
         this.file.getParentFile().mkdirs();
      }

      if (!this.file.exists()) {
         this.plugin.saveResource(ConfigPaths.map("kits/kit.yml"), false);
      }

      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      if (yaml.isConfigurationSection("kits")) {
         for (String name : yaml.getConfigurationSection("kits").getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection("kits." + name);
            this.kits.put(name.toLowerCase(), this.fromSection(name, section));
         }
      }
   }

   private Kit fromSection(String name, ConfigurationSection section) {
      Kit kit = new Kit(name);
      kit.setEnabled(section.getBoolean("enabled", true));
      kit.setDisplayName(section.getString("display-name", name));
      kit.setPermission(section.getString("permission", null));
      kit.setCooldownSeconds(section.getLong("cooldown", 0L));
      kit.setFirstJoin(section.getBoolean("first-join", false));
      kit.setOverflowAction(section.getString("claim.overflow-action", null));
      kit.getCommands().addAll(section.getStringList("commands"));
      List<?> rawContents = section.getList("inventory.contents");
      ItemStack[] contents = new ItemStack[36];
      if (rawContents != null) {
         for (int i = 0; i < contents.length && i < rawContents.size(); i++) {
            contents[i] = rawContents.get(i) instanceof ItemStack stack ? stack : null;
         }
      }

      kit.setContents(contents);
      List<?> rawArmor = section.getList("inventory.armor");
      ItemStack[] armor = new ItemStack[4];
      if (rawArmor != null) {
         for (int i = 0; i < armor.length && i < rawArmor.size(); i++) {
            armor[i] = rawArmor.get(i) instanceof ItemStack stack ? stack : null;
         }
      }

      kit.setArmor(armor);
      kit.setOffhand(section.getItemStack("inventory.offhand"));
      return kit;
   }

   public boolean exists(String name) {
      return this.kits.containsKey(name.toLowerCase());
   }

   public Optional<Kit> get(String name) {
      return Optional.ofNullable(this.kits.get(name.toLowerCase()));
   }

   public Map<String, Kit> getAll() {
      return this.kits;
   }

   public Kit create(String name, long defaultCooldownSeconds) {
      Kit kit = new Kit(name);
      kit.setCooldownSeconds(defaultCooldownSeconds);
      this.kits.put(name.toLowerCase(), kit);
      this.saveAll();
      return kit;
   }

   public void delete(String name) {
      this.kits.remove(name.toLowerCase());
      this.saveAll();
   }

   public void rename(String oldName, String newName) {
      Kit kit = this.kits.remove(oldName.toLowerCase());
      if (kit != null) {
         kit.setName(newName);
         if (kit.getDisplayName() == null || kit.getDisplayName().equalsIgnoreCase(oldName)) {
            kit.setDisplayName(newName);
         }

         String oldPerm = "darkcore.kits.kit." + oldName.toLowerCase();
         if (kit.getPermission() != null && kit.getPermission().equalsIgnoreCase(oldPerm)) {
            kit.setPermission("darkcore.kits.kit." + newName.toLowerCase());
         }

         this.kits.put(newName.toLowerCase(), kit);
         this.saveAll();
      }
   }

   public void save(Kit kit) {
      this.saveAll();
   }

   public boolean isBusy(String name) {
      return this.busy.contains(name.toLowerCase());
   }

   public boolean lock(String name) {
      return this.busy.add(name.toLowerCase());
   }

   public void unlock(String name) {
      this.busy.remove(name.toLowerCase());
   }

   public void saveAll() {
      YamlConfiguration yaml = new YamlConfiguration();

      for (Kit kit : this.kits.values()) {
         String base = "kits." + kit.getName();
         yaml.set(base + ".enabled", kit.isEnabled());
         yaml.set(base + ".display-name", kit.getDisplayName());
         yaml.set(base + ".permission", kit.getPermission());
         yaml.set(base + ".cooldown", kit.getCooldownSeconds());
         yaml.set(base + ".first-join", kit.isFirstJoin());
         if (kit.getOverflowAction() != null) {
            yaml.set(base + ".claim.overflow-action", kit.getOverflowAction());
         }

         yaml.set(base + ".commands", kit.getCommands());
         yaml.set(base + ".inventory.contents", new ArrayList<>(Arrays.asList(kit.getContents())));
         yaml.set(base + ".inventory.armor", new ArrayList<>(Arrays.asList(kit.getArmor())));
         if (kit.getOffhand() != null) {
            yaml.set(base + ".inventory.offhand", kit.getOffhand());
         }
      }

      try {
         yaml.save(this.file);
      } catch (IOException var5) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to save kits/kit.yml", (Throwable)var5);
      }
   }
}
