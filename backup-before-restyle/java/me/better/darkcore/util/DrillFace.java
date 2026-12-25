package me.better.darkcore.util;

import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

public final class DrillFace {
   private DrillFace() {
   }

   public static BlockFace of(Player var0) {
      try {
         RayTraceResult var1 = var0.rayTraceBlocks(7.0);
         if (var1 != null && var1.getHitBlockFace() != null) {
            return var1.getHitBlockFace();
         }
      } catch (RuntimeException var2) {
      }

      return var0.getFacing();
   }
}
