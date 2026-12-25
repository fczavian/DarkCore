package me.better.darkcore.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;

public final class ColorUtil {
   private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");

   private ColorUtil() {
   }

   public static String color(String input) {
      if (input == null) {
         return "";
      } else {
         Matcher matcher = HEX_PATTERN.matcher(input);
         StringBuilder buffer = new StringBuilder();

         while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("§x");

            for (char c : hex.toCharArray()) {
               replacement.append('§').append(c);
            }

            matcher.appendReplacement(buffer, replacement.toString());
         }

         matcher.appendTail(buffer);
         return ChatColor.translateAlternateColorCodes('&', buffer.toString());
      }
   }

   public static String strip(String input) {
      return ChatColor.stripColor(color(input));
   }
}
