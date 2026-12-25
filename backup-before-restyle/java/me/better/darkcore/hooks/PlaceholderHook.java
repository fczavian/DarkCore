package me.better.darkcore.hooks;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

public final class PlaceholderHook {
   private static Boolean present;

   private PlaceholderHook() {
   }

   public static boolean isPresent() {
      if (present == null) {
         Plugin papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
         present = papi != null && papi.isEnabled();
      }

      return present;
   }

   public static String parse(OfflinePlayer player, String text) {
      if (isPresent() && text != null) {
         try {
            return PlaceholderAPI.setPlaceholders(player, text);
         } catch (Throwable var3) {
            return text;
         }
      } else {
         return text;
      }
   }
}
