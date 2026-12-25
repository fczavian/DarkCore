package me.better.darkcore.shop.util;

import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class ShopSoundUtil {
   private ShopSoundUtil() {
   }

   public static void play(Player player, YamlConfiguration yaml, String path) {
      String name = yaml.getString(path, null);
      if (name != null && !name.isBlank()) {
         try {
            player.playSound(player.getLocation(), Sound.valueOf(name.toUpperCase()), 1.0F, 1.0F);
         } catch (IllegalArgumentException var5) {
         }
      }
   }
}
