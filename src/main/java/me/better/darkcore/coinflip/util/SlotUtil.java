package me.better.darkcore.coinflip.util;

import java.util.ArrayList;
import java.util.List;

public final class SlotUtil {
   private SlotUtil() {
   }

   public static List<Integer> parse(Object raw) {
      List<Integer> slots = new ArrayList<>();
      if (raw == null) {
         return slots;
      } else {
         String text = String.valueOf(raw).trim();
         if (text.startsWith("[") && text.endsWith("]")) {
            text = text.substring(1, text.length() - 1);
         }

         for (String part : text.split(",")) {
            part = part.trim();
            if (!part.isEmpty()) {
               if (part.contains("-")) {
                  String[] bounds = part.split("-", 2);

                  try {
                     int from = Integer.parseInt(bounds[0].trim());
                     int to = Integer.parseInt(bounds[1].trim());

                     for (int i = Math.min(from, to); i <= Math.max(from, to); i++) {
                        slots.add(i);
                     }
                  } catch (NumberFormatException var12) {
                  }
               } else {
                  try {
                     slots.add(Integer.parseInt(part));
                  } catch (NumberFormatException var11) {
                  }
               }
            }
         }

         return slots;
      }
   }
}
