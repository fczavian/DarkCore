package me.better.darkcore.shop;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import me.better.darkcore.shop.model.ShopCategory;
import me.better.darkcore.shop.model.ShopItem;
import me.better.darkcore.shop.util.GzipItemCodec;
import me.better.darkcore.util.ConfigPaths;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public class ShopRegistry {
   private final JavaPlugin plugin;
   private final File shopsDir;
   private final Map<String, ShopCategory> categories = new LinkedHashMap<>();

   public ShopRegistry(JavaPlugin plugin) {
      this.plugin = plugin;
      this.shopsDir = new File(plugin.getDataFolder(), ConfigPaths.map("shop/shops"));
   }

   public void load() {
      this.categories.clear();
      if (this.shopsDir.exists()) {
         File[] files = this.shopsDir.listFiles((dir, name) -> name.endsWith(".yml") && !name.equalsIgnoreCase("main.yml"));
         if (files != null) {
            for (File file : files) {
               String id = file.getName().substring(0, file.getName().length() - 4);
               this.categories.put(id.toLowerCase(), this.loadCategory(id, file));
            }
         }
      }
   }

   private ShopCategory loadCategory(String id, File file) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      String title = yaml.getString("title", id);
      int size = Math.max(9, (yaml.getInt("size", 54) + 8) / 9 * 9);
      String permission = yaml.getString("permission", null);
      int[] itemSlots = yaml.getIntegerList("itemSlots").stream().mapToInt(Integer::intValue).toArray();
      ShopCategory category = new ShopCategory(id, title, size, permission, itemSlots);
      if (yaml.isConfigurationSection("items")) {
         for (String key : yaml.getConfigurationSection("items").getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection("items." + key);
            if (section != null) {
               Material material = Material.matchMaterial(section.getString("material", "STONE"));
               if (material == null) {
                  material = Material.STONE;
               }

               String name = section.getString("name", "");
               int quantity = Math.max(1, section.getInt("quantity", 1));
               double buyPrice = section.getDouble("buyPrice", -1.0);
               double sellPrice = section.getDouble("sellPrice", -1.0);
               String serializedItem = section.getString("serializedItem", null);
               String potionId = section.getString("potion", null);
               if (potionId != null && !potionId.isBlank()) {
                  org.bukkit.potion.PotionType potionType = org.bukkit.Registry.POTION.get(org.bukkit.NamespacedKey.minecraft(potionId.toLowerCase()));
                  if (potionType != null) {
                     org.bukkit.inventory.ItemStack potionStack = new org.bukkit.inventory.ItemStack(material);
                     if (potionStack.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta potionMeta) {
                        potionMeta.setBasePotionType(potionType);
                        String potionName = section.getString("name", "");
                        if (!potionName.isBlank()) {
                           potionMeta.setDisplayName(me.better.darkcore.util.ColorUtil.color(potionName));
                        }
                        potionStack.setItemMeta(potionMeta);
                        serializedItem = me.better.darkcore.shop.util.GzipItemCodec.encode(potionStack);
                     }
                  } else {
                     this.plugin.getLogger().warning("[Shop] Unknown potion type " + potionId + " in " + file.getName());
                  }
               }
               String spawnerMob = section.getString("spawner", null);
               if (spawnerMob != null && !spawnerMob.isBlank()) {
                  org.bukkit.inventory.ItemStack spawnerStack = me.better.darkcore.crates.CrateItemFactory.spawnerItem(this.plugin, spawnerMob.toLowerCase(), 1);
                  if (spawnerStack != null) {
                     serializedItem = me.better.darkcore.shop.util.GzipItemCodec.encode(spawnerStack);
                     material = spawnerStack.getType();
                  }
               }
               List<String> lore = section.getStringList("lore");
               List<String> enchantments = section.getStringList("enchantments");
               category.getItems().put(key, new ShopItem(key, material, name, quantity, buyPrice, sellPrice, serializedItem, lore, enchantments));
            }
         }
      }

      return category;
   }

   public Optional<ShopCategory> getCategory(String id) {
      return Optional.ofNullable(this.categories.get(id.toLowerCase()));
   }

   public Map<String, ShopCategory> getCategories() {
      return this.categories;
   }

   public Optional<ShopItem> findSellableByMaterial(Material material) {
      for (ShopCategory category : this.categories.values()) {
         for (ShopItem item : category.getItems().values()) {
            if (item.getMaterial() == material && item.isSellable()) {
               return Optional.of(item);
            }
         }
      }

      return Optional.empty();
   }

   public double findMinBuyPrice(Material material) {
      double min = -1.0;

      for (ShopCategory category : this.categories.values()) {
         for (ShopItem item : category.getItems().values()) {
            if (item.getMaterial() == material && item.isBuyable()) {
               double each = item.getBuyPrice() / Math.max(1, item.getQuantity());
               if (min < 0.0 || each < min) {
                  min = each;
               }
            }
         }
      }

      return min;
   }

   public boolean addItem(String categoryId, ItemStack heldItem, double sellPrice, double buyPrice) {
      File file = new File(this.shopsDir, categoryId.toLowerCase() + ".yml");
      if (!file.exists()) {
         return false;
      } else {
         YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
         int nextId = 1;
         if (yaml.isConfigurationSection("items")) {
            for (String key : yaml.getConfigurationSection("items").getKeys(false)) {
               try {
                  int value = Integer.parseInt(key);
                  if (value >= nextId) {
                     nextId = value + 1;
                  }
               } catch (NumberFormatException var16) {
               }
            }
         }

         String base = "items." + nextId;
         ItemMeta meta = heldItem.getItemMeta();
         String name = meta != null && meta.hasDisplayName() ? meta.getDisplayName() : "&f" + this.prettyMaterialName(heldItem.getType());
         yaml.set(base + ".material", heldItem.getType().name());
         yaml.set(base + ".name", name);
         yaml.set(base + ".quantity", heldItem.getAmount());
         yaml.set(base + ".buyPrice", buyPrice);
         yaml.set(base + ".sellPrice", sellPrice);
         String serialized = GzipItemCodec.encode(heldItem);
         if (serialized != null) {
            yaml.set(base + ".serializedItem", serialized);
         }

         try {
            yaml.save(file);
         } catch (IOException var15) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to save shop category " + categoryId, (Throwable)var15);
            return false;
         }

         this.categories.put(categoryId.toLowerCase(), this.loadCategory(categoryId, file));
         return true;
      }
   }

   /** Result of {@link #removeItem}. */
   public enum RemoveResult {
      REMOVED, NO_SHOP, NO_ITEM, SAVE_ERROR
   }

   /**
    * Removes item {@code number} from a shop file and renumbers the numbered items after it,
    * so removing 3 from 1,2,3,4 leaves 1,2,3 (old 4 becomes 3). Items with non-number keys are kept as-is.
    */
   public RemoveResult removeItem(String categoryId, int number) {
      File file = new File(this.shopsDir, categoryId.toLowerCase() + ".yml");
      if (!file.exists()) {
         return RemoveResult.NO_SHOP;
      }
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      ConfigurationSection items = yaml.getConfigurationSection("items");
      if (items == null || !items.isConfigurationSection(String.valueOf(number))) {
         return RemoveResult.NO_ITEM;
      }

      java.util.TreeMap<Integer, Map<String, Object>> numbered = new java.util.TreeMap<>();
      Map<String, Map<String, Object>> named = new LinkedHashMap<>();
      for (String key : items.getKeys(false)) {
         ConfigurationSection section = items.getConfigurationSection(key);
         if (section == null) {
            continue;
         }
         Map<String, Object> values = section.getValues(true);
         try {
            numbered.put(Integer.parseInt(key), values);
         } catch (NumberFormatException e) {
            named.put(key, values);
         }
      }
      numbered.remove(number);

      yaml.set("items", null);
      int next = 1;
      for (Map<String, Object> values : numbered.values()) {
         writeSection(yaml, "items." + next++, values);
      }
      for (Map.Entry<String, Map<String, Object>> entry : named.entrySet()) {
         writeSection(yaml, "items." + entry.getKey(), entry.getValue());
      }

      try {
         yaml.save(file);
      } catch (IOException e) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to save shop category " + categoryId, e);
         return RemoveResult.SAVE_ERROR;
      }
      this.categories.put(categoryId.toLowerCase(), this.loadCategory(categoryId, file));
      return RemoveResult.REMOVED;
   }

   private static void writeSection(YamlConfiguration yaml, String base, Map<String, Object> deepValues) {
      yaml.createSection(base);
      for (Map.Entry<String, Object> value : deepValues.entrySet()) {
         if (!(value.getValue() instanceof ConfigurationSection)) {
            yaml.set(base + "." + value.getKey(), value.getValue());
         }
      }
   }

   private String prettyMaterialName(Material material) {
      String[] parts = material.name().toLowerCase().split("_");
      StringBuilder builder = new StringBuilder();

      for (String part : parts) {
         if (!part.isEmpty()) {
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
         }
      }

      return builder.toString().trim();
   }
}
