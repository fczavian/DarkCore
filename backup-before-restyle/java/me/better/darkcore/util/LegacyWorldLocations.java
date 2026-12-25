package me.better.darkcore.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;

public final class LegacyWorldLocations {
   private LegacyWorldLocations() {
   }

   public static World resolve(String var0) {
      World var1 = Bukkit.getWorld(var0);
      if (var1 != null) {
         return var1;
      } else if (var0.matches("[a-z0-9_-]+")) {
         var1 = Bukkit.getWorld(new NamespacedKey("darkcore", var0));
         return var1 != null ? var1 : Bukkit.getWorld(NamespacedKey.minecraft(var0));
      } else {
         NamespacedKey var2 = NamespacedKey.fromString(var0);
         return var2 == null ? null : Bukkit.getWorld(var2);
      }
   }

   public static Location destination(World var0) {
      NamespacedKey var1 = var0.getKey();
      return var1.getNamespace().equals("minecraft") && var1.getKey().equals("spawn") ? new Location(var0, 8.5, -1.0, 8.5) : var0.getSpawnLocation();
   }

   public static String display(World var0) {
      NamespacedKey var1 = var0.getKey();
      return !var1.getNamespace().equals("darkcore") && (!var1.getNamespace().equals("minecraft") || !var1.getKey().equals("spawn"))
         ? var0.getName()
         : var1.getKey();
   }
}
