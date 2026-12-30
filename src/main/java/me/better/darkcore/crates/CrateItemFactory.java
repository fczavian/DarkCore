package me.better.darkcore.crates;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.ShulkerBox;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Builds crate rewards written as plain YAML in crates/data/&lt;crate&gt;.yml, so crates can be made
 * without holding every item in-game:
 *
 * <pre>
 * rarities:
 *   common: { chance: 15, name: '&amp;7Common' }
 * items:
 *   dark_sword:
 *     rarity: rare
 *     material: NETHERITE_SWORD
 *     amount: 1
 *     name: '&amp;6&amp;lDARK SWORD'
 *     lore: [ '...' ]
 *     enchants: { sharpness: 5, fire_aspect: 3 }   # levels above vanilla max are allowed
 *     ability: dark_sword                           # special effect, see CrateItemAbilities
 *     contents: [ dark_helmet, 'TOTEM_OF_UNDYING:27' ]  # for shulker boxes: item keys or MATERIAL:amount
 *     reward: true                                  # false = only used inside other items
 * </pre>
 *
 * The chance of a rarity is shared evenly by the rewards in it.
 */
public final class CrateItemFactory {
   private CrateItemFactory() {
   }

   public static NamespacedKey abilityKey(JavaPlugin plugin) {
      return new NamespacedKey(plugin, "crate_ability");
   }

   /** Builds one item from a crate's items: list (e.g. dark / void_walkers), or null when it isn't there. */
   public static ItemStack buildItem(JavaPlugin plugin, YamlConfiguration yaml, String crateName, String itemKey) {
      ConfigurationSection items = yaml.getConfigurationSection("items");
      if (items == null) {
         return null;
      }
      Logger log = plugin.getLogger();
      Map<String, ItemStack> built = new LinkedHashMap<>();
      for (int pass = 0; pass < 2; pass++) {
         for (String key : items.getKeys(false)) {
            ConfigurationSection s = items.getConfigurationSection(key);
            if (s != null && s.isList("contents") == (pass == 1)) {
               ItemStack item = build(plugin, s, built, log, crateName + "." + key);
               if (item != null) {
                  built.put(key.toLowerCase(Locale.ROOT), item);
               }
            }
         }
      }
      ItemStack item = built.get(itemKey.toLowerCase(Locale.ROOT));
      return item == null ? null : item.clone();
   }

   public static void load(JavaPlugin plugin, YamlConfiguration yaml, CrateDefinition crate) {
      Logger log = plugin.getLogger();
      ConfigurationSection items = yaml.getConfigurationSection("items");
      if (items == null) {
         return;
      }

      Map<String, ItemStack> built = new LinkedHashMap<>();
      // Two passes so shulker contents can point at items defined anywhere in the file.
      for (String key : items.getKeys(false)) {
         ConfigurationSection s = items.getConfigurationSection(key);
         if (s != null && !s.isList("contents")) {
            ItemStack item = build(plugin, s, built, log, crate.getName() + "." + key);
            if (item != null) {
               built.put(key.toLowerCase(Locale.ROOT), item);
            }
         }
      }

      for (String key : items.getKeys(false)) {
         ConfigurationSection s = items.getConfigurationSection(key);
         if (s != null && s.isList("contents")) {
            ItemStack item = build(plugin, s, built, log, crate.getName() + "." + key);
            if (item != null) {
               built.put(key.toLowerCase(Locale.ROOT), item);
            }
         }
      }

      ConfigurationSection rarities = yaml.getConfigurationSection("rarities");
      Map<String, Integer> perRarity = new LinkedHashMap<>();
      for (String key : items.getKeys(false)) {
         ConfigurationSection s = items.getConfigurationSection(key);
         if (s != null && s.getBoolean("reward", true) && built.containsKey(key.toLowerCase(Locale.ROOT))) {
            perRarity.merge(s.getString("rarity", "common").toLowerCase(Locale.ROOT), 1, Integer::sum);
         }
      }

      for (String key : items.getKeys(false)) {
         ConfigurationSection s = items.getConfigurationSection(key);
         ItemStack item = built.get(key.toLowerCase(Locale.ROOT));
         if (s == null || item == null || !s.getBoolean("reward", true)) {
            continue;
         }

         String rarity = s.getString("rarity", "common").toLowerCase(Locale.ROOT);
         double rarityChance = rarities != null ? rarities.getDouble(rarity + ".chance", 0.0) : 0.0;
         String displayRarity = s.getString("editor-rarity", rarity);
         String rarityName = rarities != null ? rarities.getString(displayRarity + ".name", displayRarity) : displayRarity;
         double chance = s.isDouble("chance") || s.isInt("chance") ? s.getDouble("chance") : rarityChance / Math.max(1, perRarity.getOrDefault(rarity, 1));
         // Keep named rewards distinct from identical held items and from other rarity entries.
         String encoded = "built:" + java.util.UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ":" + ItemSerializer.reward(item);
         crate.addBuiltReward(encoded, chance, ColorUtil.color(rarityName), displayRarity);
      }
   }

   private static ItemStack build(JavaPlugin plugin, ConfigurationSection s, Map<String, ItemStack> built, Logger log, String where) {
      if (s.isString("editor-stack")) {
         return ItemSerializer.deserialize(s.getString("editor-stack"));
      }
      if (s.isString("spawner")) {
         return spawner(plugin, s.getString("spawner").toLowerCase(Locale.ROOT), Math.max(1, s.getInt("amount", 1)), log, where);
      }
      Material material = Material.matchMaterial(s.getString("material", "STONE"));
      if (material == null) {
         log.warning("[Crates] Unknown material for " + where + ": " + s.getString("material"));
         return null;
      }

      ItemStack item = new ItemStack(material, Math.max(1, s.getInt("amount", 1)));
      ItemMeta meta = item.getItemMeta();
      if (meta == null) {
         return item;
      }

      if (s.isString("name")) {
         meta.setDisplayName(ColorUtil.color(s.getString("name")));
      }

      List<String> lore = new ArrayList<>();
      for (String line : s.getStringList("lore")) {
         lore.add(ColorUtil.color(line));
      }
      if (!lore.isEmpty()) {
         meta.setLore(lore);
      }

      ConfigurationSection enchants = s.getConfigurationSection("enchants");
      if (enchants != null) {
         for (String name : enchants.getKeys(false)) {
            Enchantment ench = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name.toLowerCase(Locale.ROOT)));
            if (ench == null) {
               log.warning("[Crates] Unknown enchantment for " + where + ": " + name);
            } else {
               meta.addEnchant(ench, enchants.getInt(name, 1), true);
            }
         }
      }

      if (s.isString("potion") && meta instanceof org.bukkit.inventory.meta.PotionMeta pm) {
         try {
            pm.setBasePotionType(org.bukkit.potion.PotionType.valueOf(s.getString("potion").toUpperCase(Locale.ROOT)));
         } catch (IllegalArgumentException ex) {
            log.warning("[Crates] Unknown potion for " + where + ": " + s.getString("potion"));
         }
      }
      if (s.isString("ability")) {
         meta.getPersistentDataContainer().set(abilityKey(plugin), PersistentDataType.STRING, s.getString("ability").toLowerCase(Locale.ROOT));
      }

      if (s.getBoolean("hide-attributes", false)) {
         meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
      }

      if (s.isList("contents") && meta instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof ShulkerBox box) {
         int slot = 0;
         for (String entry : s.getStringList("contents")) {
            for (ItemStack stack : contents(entry, built, log, where)) {
               if (slot < 27) {
                  box.getInventory().setItem(slot++, stack);
               }
            }
         }
         bsm.setBlockState(box);
      }

      item.setItemMeta(meta);
      return item;
   }

   private static List<ItemStack> contents(String entry, Map<String, ItemStack> built, Logger log, String where) {
      List<ItemStack> out = new ArrayList<>();
      ItemStack ref = built.get(entry.toLowerCase(Locale.ROOT));
      if (ref != null) {
         out.add(ref.clone());
         return out;
      }

      String[] parts = entry.split(":");
      Material material = Material.matchMaterial(parts[0].trim());
      if (material == null) {
         log.warning("[Crates] Unknown shulker content for " + where + ": " + entry);
         return out;
      }

      int amount = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 1;
      int max = material.getMaxStackSize();
      while (amount > 0) {
         int n = Math.min(max, amount);
         out.add(new ItemStack(material, n));
         amount -= n;
      }
      return out;
   }
   /** Same item the spawners module gives with /spawner give: placeable, with the module's mob id tag. */
   public static ItemStack spawnerItem(JavaPlugin plugin, String mob, int amount) {
      return spawner(plugin, mob, amount, plugin.getLogger(), "shop");
   }

   private static ItemStack spawner(JavaPlugin plugin, String mob, int amount, Logger log, String where) {
      java.io.File mobFile = new java.io.File(plugin.getDataFolder(), me.better.darkcore.util.ConfigPaths.map("spawners/mobs/" + mob + ".yml"));
      if (!mobFile.exists()) {
         log.warning("[Crates] No spawner mob file spawners/mobs/" + mob + ".yml for " + where);
         return null;
      }

      YamlConfiguration m = YamlConfiguration.loadConfiguration(mobFile);
      YamlConfiguration cfg = YamlConfiguration.loadConfiguration(
         new java.io.File(plugin.getDataFolder(), me.better.darkcore.util.ConfigPaths.map("spawners/config.yml")));
      Material material = Material.matchMaterial(m.getString("material", "SPAWNER"));
      ItemStack item = new ItemStack(material == null ? Material.SPAWNER : material, amount);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         String name = m.getString("name", mob);
         meta.setDisplayName(ColorUtil.color(name));
         List<String> lore = new ArrayList<>();
         for (String line : cfg.getStringList("spawner-item.lore")) {
            lore.add(ColorUtil.color(line.replace("%level%", name)
               .replace("%interval%", String.valueOf(Math.max(1, m.getInt("production.interval", 10))))
               .replace("%exp_amount%", String.valueOf(m.getInt("exp.amount", 0)))
               .replace("%max_exp%", String.valueOf(Math.max(0, m.getInt("exp.max", 0))))
               .replace("%max_slots%", String.valueOf(Math.max(1, m.getInt("production.max-slots", 45))))));
         }
         meta.setLore(lore);
         meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "spawner_mob_id"), PersistentDataType.STRING, mob);
         item.setItemMeta(meta);
      }
      return item;
   }}
