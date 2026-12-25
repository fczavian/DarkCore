package me.better.darkcore.drills;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.drills.model.DrillType;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class DrillRegistry {
   private final JavaPlugin plugin;
   private final NamespacedKey typeKey;
   private final NamespacedKey expiryKey;
   private Map<String, DrillType> types = new LinkedHashMap<>();

   public DrillRegistry(JavaPlugin var1) {
      this.plugin = var1;
      this.typeKey = new NamespacedKey(var1, "drill_type");
      this.expiryKey = new NamespacedKey(var1, "drill_expiry");
   }

   public void load(Map<String, DrillType> var1) {
      this.types = var1;
   }

   public DrillType get(String var1) {
      return var1 == null ? null : this.types.get(var1.toLowerCase());
   }

   public Map<String, DrillType> getTypes() {
      return Collections.unmodifiableMap(this.types);
   }

   public ItemStack build(DrillType var1, long var2) {
      ItemStack var4 = new ItemStack(var1.getMaterial());
      ItemMeta var5 = var4.getItemMeta();
      if (var5 == null) {
         return var4;
      } else {
         for (Entry var7 : var1.getEnchantments().entrySet()) {
            var5.addEnchant((Enchantment)var7.getKey(), (Integer)var7.getValue(), true);
         }

         var5.setUnbreakable(true);
         var5.getPersistentDataContainer().set(this.typeKey, PersistentDataType.STRING, var1.getId());
         if (var1.getDefaultTimeSeconds() > 0L) {
            var5.getPersistentDataContainer().set(this.expiryKey, PersistentDataType.LONG, var2);
         }

         var4.setItemMeta(var5);
         this.applyDisplay(var4, var1, var2);
         return var4;
      }
   }

   public boolean isDrill(ItemStack var1) {
      return this.identifyType(var1) != null;
   }

   public DrillType identifyType(ItemStack var1) {
      if (var1 != null && var1.hasItemMeta()) {
         ItemMeta var2 = var1.getItemMeta();
         if (var2 == null) {
            return null;
         } else {
            String var3 = (String)var2.getPersistentDataContainer().get(this.typeKey, PersistentDataType.STRING);
            return var3 == null ? null : this.get(var3);
         }
      } else {
         return null;
      }
   }

   public Long getExpiry(ItemStack var1) {
      DrillRegistry.DrillSnapshot var2 = this.inspect(var1);
      return var2 == null ? null : var2.expiry();
   }

   public void refreshDisplay(ItemStack var1) {
      DrillRegistry.DrillSnapshot var2 = this.inspect(var1);
      if (var2 != null) {
         this.refreshDisplay(var1, var2);
      }
   }

   public DrillRegistry.DrillSnapshot inspect(ItemStack var1) {
      if (var1 != null && var1.hasItemMeta()) {
         ItemMeta var2 = var1.getItemMeta();
         if (var2 == null) {
            return null;
         } else {
            String var3 = (String)var2.getPersistentDataContainer().get(this.typeKey, PersistentDataType.STRING);
            DrillType var4 = var3 == null ? null : this.get(var3);
            if (var4 == null) {
               return null;
            } else {
               Long var5 = (Long)var2.getPersistentDataContainer().get(this.expiryKey, PersistentDataType.LONG);
               return new DrillRegistry.DrillSnapshot(var4, var4.getDefaultTimeSeconds() > 0L ? var5 : null, var2);
            }
         }
      } else {
         return null;
      }
   }

   public void refreshDisplay(ItemStack var1, DrillRegistry.DrillSnapshot var2) {
      if (var2.type().getDefaultTimeSeconds() <= 0L) {
         if (var2.meta().getPersistentDataContainer().has(this.expiryKey)) {
            var2.meta().getPersistentDataContainer().remove(this.expiryKey);
            this.applyDisplay(var1, var2.type(), 0L, var2.meta());
         }
      } else if (var2.expiry() != null) {
         this.applyDisplay(var1, var2.type(), var2.expiry(), var2.meta());
      }
   }

   private void applyDisplay(ItemStack var1, DrillType var2, long var3) {
      ItemMeta var5 = var1.getItemMeta();
      if (var5 != null) {
         this.applyDisplay(var1, var2, var3, var5);
      }
   }

   private void applyDisplay(ItemStack var1, DrillType var2, long var3, ItemMeta var5) {
      String var6 = var2.getDefaultTimeSeconds() <= 0L ? "Permanent" : formatRemaining(var3 - System.currentTimeMillis());
      var5.setDisplayName(ColorUtil.color(var2.getDisplayName().replace("{time}", var6)));
      ArrayList var7 = new ArrayList();

      for (String var9 : var2.getLore()) {
         var7.add(ColorUtil.color(var9.replace("{time}", var6)));
      }

      var5.setLore(var7);
      var1.setItemMeta(var5);
   }

   public static String formatRemaining(long var0) {
      if (var0 <= 0L) {
         return "Expired";
      } else {
         long var2 = var0 / 1000L;
         long var4 = var2 / 86400L;
         long var6 = var2 % 86400L / 3600L;
         long var8 = var2 % 3600L / 60L;
         long var10 = var2 % 60L;
         if (var4 > 0L) {
            return var4 + "d " + var6 + "h";
         } else if (var6 > 0L) {
            return var6 + "h " + var8 + "m";
         } else {
            return var8 > 0L ? var8 + "m " + var10 + "s" : var10 + "s";
         }
      }
   }

   public record DrillSnapshot(DrillType type, Long expiry, ItemMeta meta) {
   }
}
