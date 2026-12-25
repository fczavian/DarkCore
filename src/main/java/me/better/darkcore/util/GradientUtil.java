package me.better.darkcore.util;

public final class GradientUtil {
   private GradientUtil() {
   }

   public static String apply(String text, String startHex, String endHex) {
      if (text.isEmpty()) {
         return text;
      } else {
         int[] start = parseHex(startHex);
         int[] end = parseHex(endHex);
         StringBuilder result = new StringBuilder();
         int length = text.length();

         for (int i = 0; i < length; i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
               result.append(c);
            } else {
               double ratio = length == 1 ? 0.0 : (double)i / (length - 1);
               int r = (int)(start[0] + ratio * (end[0] - start[0]));
               int g = (int)(start[1] + ratio * (end[1] - start[1]));
               int b = (int)(start[2] + ratio * (end[2] - start[2]));
               result.append(String.format("&#%02X%02X%02X", r, g, b)).append(c);
            }
         }

         return result.toString();
      }
   }

   private static int[] parseHex(String hex) {
      String clean = hex.startsWith("#") ? hex.substring(1) : hex;
      return new int[]{Integer.parseInt(clean.substring(0, 2), 16), Integer.parseInt(clean.substring(2, 4), 16), Integer.parseInt(clean.substring(4, 6), 16)};
   }
}
