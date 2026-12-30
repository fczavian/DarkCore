package me.better.darkcore.crates;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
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
   private final Map<String, CrateDefinition> crates = new java.util.concurrent.ConcurrentHashMap<>();
   private final Map<String, String> locationIndex = new java.util.concurrent.ConcurrentHashMap<>();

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
            restoreOrder(crate, yaml);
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

   public synchronized void editReward(CrateDefinition crate, org.bukkit.entity.Player player, String id,
         me.better.darkcore.essentials.command.ItemCommand editor, String[] args) {
      File file = new File(dataDir, crate.getName() + ".yml");
      try {
         YamlConfiguration yaml = new YamlConfiguration();
         yaml.load(file);
         var rewards = yaml.getStringList("rewards");
         int index = -1;
         org.bukkit.inventory.ItemStack original;
         if (id.startsWith("#")) {
            index = Integer.parseInt(id.substring(1));
            if (index < 0 || index >= rewards.size()) {
               player.sendMessage("Unknown reward. Use #0 for the first in-game reward.");
               return;
            }
            original = me.better.darkcore.util.ItemSerializer.deserialize(rewards.get(index));
         } else {
            var items = yaml.getConfigurationSection("items");
            if (items == null || !items.getKeys(false).contains(id)) {
               player.sendMessage("Unknown item ID. Use a configured item name or #0, #1, ...");
               return;
            }
            original = CrateItemFactory.buildItem(plugin, yaml, crate.getName(), id);
         }
         boolean fromHand = args.length == 1 && args[0].equalsIgnoreCase("hand");
         if (!fromHand && original == null) {
            player.sendMessage("Cannot load that reward.");
            return;
         }
         var edited = fromHand ? player.getInventory().getItemInMainHand().clone() : original.clone();
         if (!fromHand) {
            editor.edit(player, edited, args);
            if (edited.equals(original)) return;
         }
         if (edited.getType().isAir() || edited.getAmount() < 1 || edited.getAmount() > edited.getMaxStackSize()) {
            player.sendMessage("Invalid reward stack. No changes saved.");
            return;
         }
         String encoded = me.better.darkcore.util.ItemSerializer.reward(edited);
         if (!edited.equals(me.better.darkcore.util.ItemSerializer.deserialize(encoded))) {
            player.sendMessage("Item data changed during serialization. No changes saved.");
            return;
         }
         if (index >= 0) {
            rewards.set(index, encoded);
            yaml.set("rewards", rewards);
         } else {
            yaml.set("items." + id + ".editor-stack", encoded);
         }
         commit(crate, yaml, file);
         player.sendMessage("Saved reward " + id + " in " + crate.getName() + ".");
      } catch (NumberFormatException ex) {
         player.sendMessage("Invalid reward number. Use #0, #1, ...");
      } catch (Exception ex) {
         plugin.getLogger().log(Level.SEVERE, "Failed to edit crate " + crate.getName(), ex);
         player.sendMessage("Reward edit failed. Check the server log.");
      }
   }

   private static String token(String reward) {
      int end = reward.startsWith("built:") ? reward.indexOf(':', 6) : -1;
      return end < 0 ? "manual" : reward.substring(0, end);
   }

   private static void restoreOrder(CrateDefinition crate, YamlConfiguration yaml) {
      if (!yaml.isList("reward-order")) return;
      var remaining = new ArrayList<>(crate.getRewards());
      var ordered = crate.getRewards();
      ordered.clear();
      for (String id : yaml.getStringList("reward-order")) {
         for (int i = 0; i < remaining.size(); i++) {
            if (token(remaining.get(i)).equals(id)) {
               ordered.add(remaining.remove(i));
               break;
            }
         }
      }
      ordered.addAll(remaining);
   }

   synchronized void activate(CrateDefinition crate, String id, int to) throws Exception {
      File file = new File(dataDir, crate.getName() + ".yml");
      var yaml = new YamlConfiguration();
      yaml.load(file);
      var items = yaml.getConfigurationSection("items");
      if (items == null || !items.getKeys(false).contains(id)) throw new IllegalArgumentException("Unknown configured item");
      String key = "built:" + java.util.UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      var order = new ArrayList<>(crate.getRewards().stream().map(CrateRegistry::token).toList());
      if (order.contains(key)) throw new IllegalArgumentException("Already active. Use moveitem.");
      if (CrateItemFactory.buildItem(plugin, yaml, crate.getName(), id) == null) throw new IllegalArgumentException("Invalid item");
      order.add(to, key);
      yaml.set("reward-order", order);
      items.set(id + ".reward", true);
      commit(crate, yaml, file);
   }

   synchronized void change(CrateDefinition crate, int from, int to, org.bukkit.inventory.ItemStack stack) throws Exception {
      File file = new File(dataDir, crate.getName() + ".yml");
      var yaml = new YamlConfiguration();
      yaml.load(file);
      var list = new ArrayList<>(crate.getRewards());
      if (from < 0) {
         if (stack == null || stack.getType().isAir() || stack.getAmount() > stack.getMaxStackSize()) throw new IllegalArgumentException();
         String encoded = me.better.darkcore.util.ItemSerializer.reward(stack);
         if (!stack.equals(me.better.darkcore.util.ItemSerializer.deserialize(encoded))) throw new IllegalArgumentException();
         list.add(to, encoded);
      } else {
         String removed = list.remove(from);
         if (to >= 0) list.add(to, removed);
         else if (crate.isBuilt(removed)) {
            var items = yaml.getConfigurationSection("items");
            String key = items.getKeys(false).stream().filter(k -> token(removed).equals("built:" +
               java.util.UUID.nameUUIDFromBytes(k.getBytes(java.nio.charset.StandardCharsets.UTF_8)))).findFirst().orElseThrow();
            items.set(key + ".reward", false);
         }
      }
      yaml.set("rewards", list.stream().filter(r -> !crate.isBuilt(r)).toList());
      yaml.set("reward-order", list.stream().map(CrateRegistry::token).toList());
      commit(crate, yaml, file);
   }

   static double weight(double others, double percent) {
      if (!Double.isFinite(percent) || percent < 0 || percent > 100 || !Double.isFinite(others) || others < 0)
         throw new IllegalArgumentException();
      if (others == 0 && percent == 100) return 1;
      if (others == 0 || percent == 100) throw new IllegalArgumentException();
      double result = others * (percent / (100 - percent));
      if (!Double.isFinite(others + result)) throw new IllegalArgumentException();
      return result;
   }

   synchronized void settings(CrateDefinition crate, int index, String rarity, Double percent) throws Exception {
      File file = new File(dataDir, crate.getName() + ".yml");
      var yaml = new YamlConfiguration();
      yaml.load(file);
      var rewards = crate.getRewards();
      String encoded = rewards.get(index);
      String id;
      if (crate.isBuilt(encoded)) {
         id = yaml.getConfigurationSection("items").getKeys(false).stream().filter(k -> token(encoded).equals("built:" +
            java.util.UUID.nameUUIDFromBytes(k.getBytes(java.nio.charset.StandardCharsets.UTF_8)))).findFirst().orElseThrow();
      } else {
         // Promote only this occurrence, even when multiple slots contain identical items.
         id = "edited_" + java.util.UUID.randomUUID();
         var manual = new ArrayList<String>();
         var order = new ArrayList<String>();
         for (int i=0; i<rewards.size(); i++) {
            String reward = rewards.get(i);
            if (i != index && !crate.isBuilt(reward)) manual.add(reward);
            order.add(i == index ? "built:" + java.util.UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8)) : token(reward));
         }
         yaml.set("rewards", manual);
         yaml.set("reward-order", order);
         yaml.set("items." + id + ".editor-stack", encoded);
         yaml.set("items." + id + ".rarity", id);
         yaml.set("items." + id + ".editor-rarity", "custom");
         yaml.set("items." + id + ".chance", crate.getChance(encoded));
      }
      if (rarity != null) yaml.set("items." + id + ".editor-rarity", rarity);
      if (percent != null) {
         double others = 0;
         for (int i=0; i<rewards.size(); i++) if (i != index) others += crate.getChance(rewards.get(i));
         yaml.set("items." + id + ".chance", weight(others, percent));
      }
      commit(crate, yaml, file);
   }

   private void commit(CrateDefinition crate, YamlConfiguration yaml, File file) throws Exception {
      if (get(crate.getName()).orElse(null) != crate) throw new IllegalStateException("Stale crate editor");
      var replacement = new CrateDefinition(crate.getName());
      replacement.setKeyName(crate.getKeyName());
      replacement.getLocations().addAll(crate.getLocations());
      replacement.getRewards().addAll(yaml.getStringList("rewards"));
      CrateItemFactory.load(plugin, yaml, replacement);
      restoreOrder(replacement, yaml);
      var tmp = java.nio.file.Files.createTempFile(dataDir.toPath(), "reward-", ".tmp");
      try {
         yaml.save(tmp.toFile());
         java.nio.file.Files.move(tmp, file.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } finally {
         java.nio.file.Files.deleteIfExists(tmp);
      }
      crates.put(crate.getName().toLowerCase(), replacement);
   }

   public synchronized void save(CrateDefinition crate) {
      if (get(crate.getName()).orElse(null) != crate) return;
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
