package me.better.darkcore.shop.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.shop.util.GzipItemCodec;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.Material;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

public class ShopItem {
   private static final Map<String, String> ENCHANT_ALIASES = new HashMap<>();
   private static final String[] ROMAN_NUMERALS = new String[]{"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
   private final String id;
   private final Material material;
   private final String name;
   private final int quantity;
   private final double buyPrice;
   private final double sellPrice;
   private final String serializedItem;
   private final List<String> lore;
   private final List<String> enchantments;

   public ShopItem(
      String id,
      Material material,
      String name,
      int quantity,
      double buyPrice,
      double sellPrice,
      String serializedItem,
      List<String> lore,
      List<String> enchantments
   ) {
      this.id = id;
      this.material = material;
      this.name = name;
      this.quantity = quantity;
      this.buyPrice = buyPrice;
      this.sellPrice = sellPrice;
      this.serializedItem = serializedItem;
      this.lore = (List<String>)(lore != null ? lore : new ArrayList<>());
      this.enchantments = (List<String>)(enchantments != null ? enchantments : new ArrayList<>());
   }

   public String getId() {
      return this.id;
   }

   public Material getMaterial() {
      return this.material;
   }

   public String getName() {
      return this.name;
   }

   public int getQuantity() {
      return this.quantity;
   }

   public double getBuyPrice() {
      return this.buyPrice;
   }

   public double getSellPrice() {
      return this.sellPrice;
   }

   public List<String> getLore() {
      return this.lore;
   }

   public List<String> getEnchantments() {
      return this.enchantments;
   }

   public boolean isBuyable() {
      return this.buyPrice >= 0.0;
   }

   public boolean isSellable() {
      return this.sellPrice >= 0.0;
   }

   public ItemStack toGivableItem(int amount) {
      ItemStack item = buildItem(amount);
      // Reset only presentation components to their vanilla defaults.
      item.resetData(DataComponentTypes.CUSTOM_NAME);
      item.resetData(DataComponentTypes.ITEM_NAME);
      item.resetData(DataComponentTypes.LORE);
      item.resetData(DataComponentTypes.TOOLTIP_DISPLAY);
      return item;
   }

   private ItemStack buildItem(int amount) {
      ItemStack decoded = GzipItemCodec.decode(this.serializedItem);
      if (decoded != null) {
         ItemStack clone = decoded.clone();
         clone.setAmount(Math.max(1, amount));
         return clone;
      } else {
         ItemStack fallback = new ItemStack(this.material, Math.max(1, amount));
         ItemMeta meta = fallback.getItemMeta();
         if (meta != null) {
            if (this.name != null && !this.name.isBlank()) {
               meta.setDisplayName(ColorUtil.color(this.name));
            }

            this.applyEnchantsAndLore(fallback, meta);
            fallback.setItemMeta(meta);
         }

         return fallback;
      }
   }

   public ItemStack toDisplayItem() {
      return buildItem(this.quantity);
   }

   private void applyEnchantsAndLore(ItemStack stack, ItemMeta meta) {
      List<Entry<Enchantment, Integer>> resolved = this.resolveEnchantments();
      if (!resolved.isEmpty()) {
         boolean isBook = this.material == Material.ENCHANTED_BOOK;

         for (Entry<Enchantment, Integer> entry : resolved) {
            if (isBook && meta instanceof EnchantmentStorageMeta storageMeta) {
               storageMeta.addStoredEnchant(entry.getKey(), entry.getValue(), true);
            } else {
               meta.addEnchant(entry.getKey(), entry.getValue(), true);
            }
         }

         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ENCHANTS});
      }

      if (!this.lore.isEmpty()) {
         List<String> colored = new ArrayList<>();

         for (String line : this.lore) {
            colored.add(ColorUtil.color(line));
         }

         meta.setLore(colored);
      } else if (!resolved.isEmpty()) {
         List<String> autoLore = new ArrayList<>();

         for (Entry<Enchantment, Integer> entryx : resolved) {
            String line = "&7" + this.enchantDisplayName(entryx.getKey());
            if (entryx.getValue() != 1) {
               line = line + " " + this.roman(entryx.getValue());
            }

            autoLore.add(ColorUtil.color(line));
         }

         meta.setLore(autoLore);
      }
   }

   private List<Entry<Enchantment, Integer>> resolveEnchantments() {
      List<Entry<Enchantment, Integer>> resolved = new ArrayList<>();

      for (String raw : this.enchantments) {
         if (raw != null && !raw.isBlank()) {
            String[] parts = raw.split(":", 2);
            String rawName = parts[0].trim().toUpperCase(Locale.ROOT);
            int level = 1;
            if (parts.length > 1) {
               try {
                  level = Integer.parseInt(parts[1].trim());
               } catch (NumberFormatException var9) {
                  level = 1;
               }
            }

            String key = ENCHANT_ALIASES.getOrDefault(rawName, rawName.toLowerCase(Locale.ROOT));
            Enchantment enchantment = Enchantment.getByKey(NamespacedKey.minecraft(key));
            if (enchantment != null) {
               resolved.add(Map.entry(enchantment, level));
            }
         }
      }

      return resolved;
   }

   private String enchantDisplayName(Enchantment enchantment) {
      String[] parts = enchantment.getKey().getKey().split("_");
      StringBuilder builder = new StringBuilder();

      for (String part : parts) {
         if (!part.isEmpty()) {
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
         }
      }

      return builder.toString().trim();
   }

   private String roman(int value) {
      return value >= 1 && value <= ROMAN_NUMERALS.length ? ROMAN_NUMERALS[value - 1] : String.valueOf(value);
   }

   static {
      ENCHANT_ALIASES.put("FIREASPECT", "fire_aspect");
      ENCHANT_ALIASES.put("QUICKCHARGE", "quick_charge");
   }
}
