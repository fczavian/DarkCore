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

   public static CompletableFuture<Boolean> back(Plugin plugin, Player player, Location requested) {
      if (requested == null || !requested.isWorldLoaded() || !LandAccess.active(player))
         return CompletableFuture.completedFuture(false);
      Location origin = player.getLocation();
      Location saved = requested.clone();
      return checked(plugin, player, saved, LandAccess.Action.ENTER).exceptionally(error -> Outcome.ERROR).thenCompose(outcome -> {
         if (outcome == Outcome.SUCCESS) return CompletableFuture.completedFuture(true);
         if (!plugin.isEnabled() || !saved.isWorldLoaded()) return CompletableFuture.completedFuture(false);
         var scans = new java.util.ArrayList<CompletableFuture<java.util.List<Location>>>();
         int x = saved.getBlockX(), z = saved.getBlockZ();
         for (int cx=(x-5)>>4; cx<=(x+5)>>4; cx++)
            for (int cz=(z-5)>>4; cz<=(z+5)>>4; cz++)
               scans.add(scanBackChunk(plugin, saved, cx, cz));
         return CompletableFuture.allOf(scans.toArray(CompletableFuture[]::new)).thenCompose(ignored -> {
            var candidates = scans.stream().flatMap(scan -> scan.join().stream())
               .sorted(java.util.Comparator.comparingDouble(saved::distanceSquared)).toList();
            var result = new CompletableFuture<Boolean>();
            Runnable stop = () -> result.complete(false);
            if (player.getScheduler().run(plugin, task -> {
               try {
                  if (!LandAccess.active(player) || player.getWorld() != origin.getWorld()
                        || player.getLocation().distanceSquared(origin)>1) { stop.run(); return; }
                  for (Location point : candidates) {
                     if (!LandAccess.allows(player, point, LandAccess.Action.ENTER)) continue;
                     teleport(plugin, player, point).whenComplete((ok, error) -> result.complete(Boolean.TRUE.equals(ok)));
                     return;
                  }
                  stop.run();
               } catch (RuntimeException ex) { result.completeExceptionally(ex); }
            }, stop) == null) stop.run();
            return result;
         });
      });
   }

   private static CompletableFuture<java.util.List<Location>> scanBackChunk(Plugin plugin, Location saved, int cx, int cz) {
      var world = saved.getWorld();
      var result = new CompletableFuture<java.util.List<Location>>();
      var found = new java.util.ArrayList<Location>();
      world.getChunkAtAsync(cx, cz, false).whenComplete((chunk, error) -> {
         if (chunk == null || error != null || !plugin.isEnabled()) { result.complete(found); return; }
         try {
            Bukkit.getRegionScheduler().execute(plugin, world, cx, cz, () -> {
               try {
                  int base = Math.clamp(saved.getBlockY(), world.getMinHeight()+1, world.getMaxHeight()-2);
                  for (int x=Math.max(cx*16,saved.getBlockX()-5); x<=Math.min(cx*16+15,saved.getBlockX()+5); x++) {
                     for (int z=Math.max(cz*16,saved.getBlockZ()-5); z<=Math.min(cz*16+15,saved.getBlockZ()+5); z++) {
                        for (int y=Math.max(world.getMinHeight(),base-7); y<=Math.min(world.getMaxHeight()-3,base+15); y++) {
                           var floor = world.getBlockAt(x,y,z);
                           if (!floor.getType().isSolid() || floor.isPassable() || dangerous(floor.getType().name())
                                 || floor.getType() == org.bukkit.Material.BARRIER) continue;
                           double top = floor.getBoundingBox().getMaxY();
                           Location point = new Location(world,x+.5,top,z+.5,saved.getYaw(),saved.getPitch());
                           if (point.distanceSquared(saved) > .0001 && safeLanding(point)) found.add(point);
                        }
                     }
                  }
                  result.complete(found);
               } catch (RuntimeException ex) { result.completeExceptionally(ex); }
            });
         } catch (RuntimeException ex) { result.completeExceptionally(ex); }
      });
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
