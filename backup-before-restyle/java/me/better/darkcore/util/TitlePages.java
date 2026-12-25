package me.better.darkcore.util;

import java.lang.reflect.Method;
import java.util.Map;

public final class TitlePages {
   private TitlePages() {
   }

   public static String format(String var0, int var1, int var2) {
      return var0.replace("<page>", Integer.toString(var1 + 1)).replace("<page_max>", Integer.toString(Math.max(1, var2)));
   }

   public static String formatShop(String var0, Object var1, int var2) {
      try {
         Method var3 = var1.getClass().getMethod("getItems");
         Method var4 = var1.getClass().getMethod("getItemSlots");
         int var5 = ((Map)var3.invoke(var1)).size();
         int var6 = Math.max(1, ((int[])var4.invoke(var1)).length);
         int var7 = Math.max(1, (var5 + var6 - 1) / var6);
         return format(var0, var2, var7);
      } catch (ClassCastException | ReflectiveOperationException var8) {
         return format(var0, var2, 1);
      }
   }
}
