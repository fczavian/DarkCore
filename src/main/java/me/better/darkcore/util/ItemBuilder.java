package me.better.darkcore.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class ItemBuilder {
   private final ItemStack item;
   private final ItemMeta meta;

   public ItemBuilder(Material material) {
      this.item = new ItemStack(material);
      this.meta = this.item.getItemMeta();
   }

   public static ItemBuilder of(Material material) {
      return new ItemBuilder(material);
   }

   public ItemBuilder name(String name) {
      if (this.meta != null && name != null) {
         this.meta.setDisplayName(ColorUtil.color(name));
      }

      return this;
   }

   public ItemBuilder lore(List<String> lore) {
      if (this.meta != null && lore != null) {
         List<String> colored = new ArrayList<>();

         for (String line : lore) {
            colored.add(ColorUtil.color(line));
         }

         this.meta.setLore(colored);
      }

      return this;
   }

   public ItemBuilder amount(int amount) {
      this.item.setAmount(Math.max(1, amount));
      return this;
   }

   public ItemBuilder glow(boolean enable) {
      if (enable && this.meta != null) {
         this.meta.addEnchant(Enchantment.UNBREAKING, 1, true);
         this.meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ENCHANTS});
      }

      return this;
   }

   public ItemStack build() {
      this.item.setItemMeta(this.meta);
      return this.item;
   }

   public static String placeholders(String input, Map<String, String> placeholders) {
      if (input == null) {
         return "";
      } else {
         String result = input;

         for (Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
         }

         return result;
      }
   }
}
