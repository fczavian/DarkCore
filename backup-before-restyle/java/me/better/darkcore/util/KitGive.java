package me.better.darkcore.util;

import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.service.KitClaimService;
import org.bukkit.entity.Player;

public final class KitGive {
   private static final ThreadLocal<Boolean> GIVING = new ThreadLocal<>();

   private KitGive() {
   }

   public static KitClaimService.Result give(KitClaimService var0, Player var1, Kit var2, boolean var3, boolean var4) {
      GIVING.set(Boolean.TRUE);

      KitClaimService.Result var5;
      try {
         var5 = var0.claim(var1, var2, var3, var4);
      } finally {
         GIVING.remove();
      }

      return var5;
   }

   public static boolean allowed(Player var0, String var1) {
      return GIVING.get() != null || var0.hasPermission(var1);
   }

   public static String overflow(Kit var0) {
      return GIVING.get() != null ? "DROP" : var0.getOverflowAction();
   }
}
