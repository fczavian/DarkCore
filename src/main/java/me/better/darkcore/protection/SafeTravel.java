package me.better.darkcore.protection;

import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class SafeTravel {
   private SafeTravel() {}

   public enum Outcome {
      SUCCESS, UNSAFE, DENIED, CANCELLED, ERROR
   }

   public static CompletableFuture<Boolean> teleport(Plugin plugin, Player player, Location requested) {
      return teleport(plugin, player, requested, LandAccess.Action.ENTER);
   }

   public static CompletableFuture<Boolean> teleport(Plugin plugin, Player player, Location requested, LandAccess.Action action) {
      return checked(plugin, player, requested, action).handle((outcome, error) -> outcome == Outcome.SUCCESS);
   }

   public static CompletableFuture<Outcome> checked(Plugin plugin, Player player, Location requested, LandAccess.Action action) {
      if (requested == null || !requested.isWorldLoaded()) return CompletableFuture.completedFuture(Outcome.ERROR);
      if (!LandAccess.active(player)) return CompletableFuture.completedFuture(Outcome.DENIED);
      Location to = requested.clone();
      var world = to.getWorld();
      var result = new CompletableFuture<Outcome>();
      Runnable deny = () -> result.complete(Outcome.UNSAFE);
      try {
         world.getChunkAtAsync(to, false).whenComplete((chunk, error) -> {
            if (error != null) { result.completeExceptionally(error); return; }
            if (chunk == null || !plugin.isEnabled()) { deny.run(); return; }
            try {
               Bukkit.getRegionScheduler().execute(plugin, to, () -> {
                  try {
                     if (!safeLanding(to)) { deny.run(); return; }
                     if (player.getScheduler().run(plugin, task -> {
                        try {
                           if (!LandAccess.allows(player, to, action)) { result.complete(Outcome.DENIED); return; }
                           player.teleportAsync(to).whenComplete((ok, ex) -> result.complete(ex != null ? Outcome.ERROR : Boolean.TRUE.equals(ok) ? Outcome.SUCCESS : Outcome.CANCELLED));
                        } catch (RuntimeException ex) { result.completeExceptionally(ex); }
                     }, deny) == null) deny.run();
                  } catch (RuntimeException ex) { result.completeExceptionally(ex); }
               });
            } catch (RuntimeException ex) { result.completeExceptionally(ex); }
         });
      } catch (RuntimeException ex) { result.completeExceptionally(ex); }
      return result;
   }

   private static boolean safeLanding(Location to) {
      var world = to.getWorld();
      if (!to.isChunkLoaded() || !world.getWorldBorder().isInside(to)
         || to.getY() < world.getMinHeight() + 1 || to.getY() + 1.8 >= world.getMaxHeight()) return false;
      for (double dx : new double[]{-.3, .3}) for (double dz : new double[]{-.3, .3}) {
         Location corner = to.clone().add(dx, 0, dz);
         if (!Bukkit.isOwnedByCurrentRegion(corner) || !corner.isChunkLoaded()
            || !world.getWorldBorder().isInside(corner)) return false;
         for (double dy : new double[]{-.01, 0, .9, 1.79}) {
            var block = corner.clone().add(0, dy, 0).getBlock();
            if (dangerous(block.getType().name()) || (dy < 0 ? !block.getType().isSolid()
               : !block.isPassable() && block.getBoundingBox().getMaxY() > to.getY() + .001)) return false;
         }
      }
      return true;
   }

   // Called on the target's region after the warmup. Restrict fallback to the target's footprint.
   public static Location playerLanding(Location feet) {
      if (safeLanding(feet)) return feet;
      for (int x : footingColumns(feet.getX())) for (int z : footingColumns(feet.getZ())) {
         Location center = feet.clone();
         center.setX(x + 0.5);
         center.setZ(z + 0.5);
         if (!Bukkit.isOwnedByCurrentRegion(center) || !center.isChunkLoaded()) continue;
         for (int y = feet.getBlockY(); y >= feet.getBlockY() - 2; y--) {
            if (y < feet.getWorld().getMinHeight() || y >= feet.getWorld().getMaxHeight()) break;
            var floor = feet.getWorld().getBlockAt(x, y, z);
            if (dangerous(floor.getType().name())) break;
            if (floor.isPassable()) continue;
            double top = floor.getBoundingBox().getMaxY();
            if (top > feet.getY() + 0.01 || feet.getY() - top > 1.5) break;
            center.setY(top);
            if (safeLanding(center)) return center;
            break;
         }
      }
      return null;
   }

   static int[] footingColumns(double coordinate) {
      int base = (int) Math.floor(coordinate);
      double fraction = coordinate - base;
      if (fraction < 0.3) return new int[]{base, base - 1};
      if (fraction > 0.7) return new int[]{base, base + 1};
      return new int[]{base};
   }

   public static boolean dangerous(String name) {
      return switch (name) {
         case "LAVA", "FIRE", "SOUL_FIRE", "MAGMA_BLOCK", "CAMPFIRE", "SOUL_CAMPFIRE", "POWDER_SNOW",
              "CACTUS", "WITHER_ROSE", "SWEET_BERRY_BUSH", "POINTED_DRIPSTONE", "END_PORTAL", "NETHER_PORTAL" -> true;
         default -> false;
      };
   }
}
