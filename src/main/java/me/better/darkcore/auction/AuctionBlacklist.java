package me.better.darkcore.auction;

import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public class AuctionBlacklist {
   private final AuctionConfig config;

   public AuctionBlacklist(AuctionConfig config) {
      this.config = config;
   }

   public boolean isBlacklisted(ItemStack item) {
      if (this.config.getBlacklistedMaterials().contains(item.getType().name())) {
         return true;
      } else {
         ItemMeta meta = item.getItemMeta();
         if (meta == null) {
            return false;
         } else {
            if (meta.hasDisplayName()) {
               String plainName = meta.getDisplayName();

               for (String substring : this.config.getBlacklistedNameSubstrings()) {
                  if (plainName.contains(substring)) {
                     return true;
                  }
               }
            }

            if (meta.hasCustomModelData() && this.config.getBlacklistedCustomModelData().contains(meta.getCustomModelData())) {
               return true;
            } else {
               for (Enchantment enchantment : meta.getEnchants().keySet()) {
                  if (this.config.getBlacklistedEnchantments().contains(enchantment.getKey().getKey())) {
                     return true;
                  }
               }

               for (String rawKey : this.config.getBlacklistedNbtKeys()) {
                  String[] parts = rawKey.split(":", 2);
                  if (parts.length == 2) {
                     NamespacedKey key = new NamespacedKey(parts[0], parts[1]);
                     if (meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)
                        || meta.getPersistentDataContainer().has(key, PersistentDataType.INTEGER)
                        || meta.getPersistentDataContainer().has(key, PersistentDataType.BYTE)) {
                        return true;
                     }
                  }
               }

               return false;
            }
         }
      }
   }
}
