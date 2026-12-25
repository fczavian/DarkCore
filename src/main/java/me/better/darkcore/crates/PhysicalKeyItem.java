package me.better.darkcore.crates;

import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class PhysicalKeyItem {
   private PhysicalKeyItem() {
   }

   public static NamespacedKey pdcKey(JavaPlugin plugin) {
      return new NamespacedKey(plugin, "crate_key_id");
   }

   public static ItemStack build(JavaPlugin plugin, KeyRegistry registry, String keyName) {
      KeyDefinition def = registry.get(keyName);
      ItemStack item;
      if (def != null && def.getItemTemplate() != null) {
         item = ItemSerializer.deserialize(def.getItemTemplate()).clone();
      } else {
         item = new ItemStack(Material.TRIPWIRE_HOOK);
      }

      item.setAmount(1);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         if (!meta.hasDisplayName()) {
            String display = def != null ? def.getDisplayName() : keyName;
            meta.setDisplayName(ColorUtil.color("&e" + display + " Key"));
         }

         meta.getPersistentDataContainer().set(pdcKey(plugin), PersistentDataType.STRING, keyName.toLowerCase());
         item.setItemMeta(meta);
      }

      return item;
   }

   public static String readKeyName(JavaPlugin plugin, ItemStack item) {
      return item != null && !item.getType().isAir() && item.getItemMeta() != null
         ? (String)item.getItemMeta().getPersistentDataContainer().get(pdcKey(plugin), PersistentDataType.STRING)
         : null;
   }
}
