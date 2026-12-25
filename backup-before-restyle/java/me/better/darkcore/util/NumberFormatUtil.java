package me.better.darkcore.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NumberFormatUtil {
   private static final Pattern SUFFIXED_AMOUNT = Pattern.compile("^\\s*(-?[0-9]*\\.?[0-9]+)\\s*([kKmMbBtT]?)\\s*$");

   private NumberFormatUtil() {
   }

   public static double parseAmount(String raw) {
      if (raw == null) {
         throw new NumberFormatException("null");
      } else {
         Matcher matcher = SUFFIXED_AMOUNT.matcher(raw);
         if (!matcher.matches()) {
            throw new NumberFormatException("Not a valid amount: " + raw);
         } else {
            double base = Double.parseDouble(matcher.group(1));
            String suffix = matcher.group(2);
            if (suffix != null && !suffix.isEmpty()) {
               double multiplier = switch (Character.toLowerCase(suffix.charAt(0))) {
                  case 'b' -> 1.0E9;
                  case 'k' -> 1000.0;
                  case 'm' -> 1000000.0;
                  case 't' -> 1.0E12;
                  default -> 1.0;
               };
               return base * multiplier;
            } else {
               return base;
            }
         }
      }
   }

   public static String abbreviate(double value) {
      double abs = Math.abs(value);
      double divisor;
      String suffix;
      if (abs >= 1.0E12) {
         divisor = 1.0E12;
         suffix = "T";
      } else if (abs >= 1.0E9) {
         divisor = 1.0E9;
         suffix = "B";
      } else if (abs >= 1000000.0) {
         divisor = 1000000.0;
         suffix = "M";
      } else {
         if (!(abs >= 1000.0)) {
            return value == Math.floor(value) ? String.valueOf((long)value) : String.format(Locale.ROOT, "%.2f", value);
         }

         divisor = 1000.0;
         suffix = "K";
      }

      String formatted = String.format(Locale.ROOT, "%.2f", value / divisor);
      if (formatted.endsWith("00")) {
         formatted = formatted.substring(0, formatted.length() - 3);
      } else if (formatted.endsWith("0")) {
         formatted = formatted.substring(0, formatted.length() - 1);
      }

      return formatted + suffix;
   }
}
