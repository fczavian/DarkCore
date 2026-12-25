package me.better.darkcore.essentials.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TimeUtil {
   private static final Pattern PART = Pattern.compile("(\\d+)([smhdw])", 2);

   private TimeUtil() {
   }

   public static long parseDurationMs(String input) {
      if (input != null && !input.isBlank()) {
         Matcher matcher = PART.matcher(input.trim());
         long totalMs = 0L;
         boolean matchedAny = false;

         while (matcher.find()) {
            matchedAny = true;
            long amount = Long.parseLong(matcher.group(1));
            char unit = Character.toLowerCase(matcher.group(2).charAt(0));
            totalMs += amount * unitMs(unit);
         }

         return matchedAny ? totalMs : -1L;
      } else {
         return -1L;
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

   public static String formatRemaining(long expiresAtMs) {
      if (expiresAtMs < 0L) {
         return "Permanent";
      } else {
         long remaining = expiresAtMs - System.currentTimeMillis();
         return remaining <= 0L ? "Expired" : formatDuration(remaining);
      }
   }

   public static String formatDuration(long ms) {
      long seconds = ms / 1000L;
      long days = seconds / 86400L;
      seconds %= 86400L;
      long hours = seconds / 3600L;
      seconds %= 3600L;
      long minutes = seconds / 60L;
      seconds %= 60L;
      StringBuilder sb = new StringBuilder();
      if (days > 0L) {
         sb.append(days).append("d ");
      }

      if (hours > 0L) {
         sb.append(hours).append("h ");
      }

      if (minutes > 0L) {
         sb.append(minutes).append("m ");
      }

      if (sb.isEmpty() || seconds > 0L && days == 0L && hours == 0L) {
         sb.append(seconds).append("s");
      }

      return sb.toString().trim();
   }
}
