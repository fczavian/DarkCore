package me.better.darkcore.kits.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.better.darkcore.kits.KitConfig;

public final class KitTimeUtil {
   private static final Pattern PART = Pattern.compile("(\\d+)([smhdw])", 2);

   private KitTimeUtil() {
   }

   public static long parseDurationMs(String input) {
      if (input != null && !input.isBlank()) {
         String trimmed = input.trim();
         if (trimmed.matches("\\d+")) {
            return Long.parseLong(trimmed) * 1000L;
         } else {
            Matcher matcher = PART.matcher(trimmed);
            long totalMs = 0L;
            boolean matchedAny = false;

            while (matcher.find()) {
               matchedAny = true;
               long amount = Long.parseLong(matcher.group(1));
               char unit = Character.toLowerCase(matcher.group(2).charAt(0));
               totalMs += amount * unitMs(unit);
            }

            return matchedAny ? totalMs : -1L;
         }
      } else {
         return 0L;
      }
   }

   private static long unitMs(char unit) {
      return switch (unit) {
         case 'd' -> 86400000L;
         case 'h' -> 3600000L;
         case 'm' -> 60000L;
         case 's' -> 1000L;
         case 'w' -> 604800000L;
         default -> 0L;
      };
   }

   public static String formatRemaining(KitConfig config, long nextClaimMillis) {
      long remaining = nextClaimMillis - System.currentTimeMillis();
      if (remaining <= 0L) {
         return config.getTimeAvailableText();
      } else {
         long seconds = remaining / 1000L;
         long days = seconds / 86400L;
         seconds %= 86400L;
         long hours = seconds / 3600L;
         seconds %= 3600L;
         long minutes = seconds / 60L;
         seconds %= 60L;
         List<String> parts = new ArrayList<>();
         if (days > 0L) {
            parts.add(config.getTimeFormat("days").replace("%value%", String.valueOf(days)));
         }

         if (hours > 0L) {
            parts.add(config.getTimeFormat("hours").replace("%value%", String.valueOf(hours)));
         }

         if (minutes > 0L) {
            parts.add(config.getTimeFormat("minutes").replace("%value%", String.valueOf(minutes)));
         }

         if (seconds > 0L || parts.isEmpty()) {
            parts.add(config.getTimeFormat("seconds").replace("%value%", String.valueOf(seconds)));
         }

         int max = config.getTimeMaxComponents();
         if (parts.size() > max) {
            parts = parts.subList(0, max);
         }

         return String.join(" ", parts);
      }
   }
}
