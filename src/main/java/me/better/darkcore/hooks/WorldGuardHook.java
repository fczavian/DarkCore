package me.better.darkcore.hooks;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.StateFlag.State;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import me.better.darkcore.protection.LandAccess.Action;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class WorldGuardHook {
   private WorldGuardHook() {}

   public static boolean isPresent() {
      Plugin plugin = Bukkit.getPluginManager().getPlugin("WorldGuard");
      return plugin != null && plugin.isEnabled();
   }

   private static RegionQuery query() {
      return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
   }

   public static java.util.Set<String> regionIds(Location at) {
      var regions = query().getApplicableRegions(BukkitAdapter.adapt(at));
      if (regions.isVirtual()) throw new IllegalStateException("No region data for " + at.getWorld().getName());
      java.util.Set<String> result = new java.util.HashSet<>();
      for (ProtectedRegion region : regions) result.add(region.getId());
      return result;
   }

   public static boolean clearForPaste(World world, me.better.darkcore.protection.PasteArea area) {
      var manager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world));
      if (manager == null) return false;
      for (var region : manager.getRegions().values()) {
         if ("__global__".equalsIgnoreCase(region.getId())) continue;
         var min = region.getMinimumPoint();
         var max = region.getMaximumPoint();
         if (min.y() <= area.maxY() && max.y() >= area.y()
            && area.intersects(min.x(), min.z(), max.x(), max.z())) return false;
      }
      return true;
   }

   public static boolean sameRegions(Location from, Location to) {
      return regionIds(from).equals(regionIds(to));
   }

   public static boolean allows(Player player, Location at, Action action) {
      RegionQuery query = query();
      var location = BukkitAdapter.adapt(at);
      if (query.getApplicableRegions(location).isVirtual()) return false;
      LocalPlayer local = player == null ? null : WorldGuardPlugin.inst().wrapPlayer(player);
      if (action == Action.GROW) return query.queryState(location, local, Flags.CROP_GROWTH) != State.DENY;
      if (action == Action.PRODUCE) return true;
      if (action == Action.MATCH && query.queryState(location, local, Flags.PVP) == State.DENY) return false;
      if (local != null && WorldGuard.getInstance().getPlatform().getSessionManager()
            .hasBypass(local, BukkitAdapter.adapt(at.getWorld()))) return true;
      return switch (action) {
         case STORAGE -> query.testBuild(location, local, Flags.CHEST_ACCESS)
            && query.queryState(location, local, Flags.INTERACT) != State.DENY;
         case INTERACT -> query.testBuild(location, local, Flags.INTERACT);
         case PLACE -> query.testBuild(location, local, Flags.BLOCK_PLACE);
         case BREAK -> query.testBuild(location, local, Flags.BLOCK_BREAK);
         case RANDOM, MATCH, ENTER -> query.queryState(location, local, Flags.ENTRY) != State.DENY;
         default -> false;
      };
   }

   public static boolean isInAnyRegion(Location location, List<String> regionIds) {
      if (isPresent() && regionIds != null && !regionIds.isEmpty()) {
         try {
            RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();

            for (ProtectedRegion region : query.getApplicableRegions(BukkitAdapter.adapt(location))) {
               if (regionIds.contains(region.getId())) {
                  return true;
               }
            }
         } catch (Throwable var6) {
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean hasAnyRegion(Location location) {
      if (!isPresent()) {
         return false;
      } else {
         try {
            RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
            return query.getApplicableRegions(BukkitAdapter.adapt(location)).size() > 0;
         } catch (Throwable var2) {
            return false;
         }
      }
   }

   public static List<WorldGuardHook.RegionBounds> resolveRegionBounds(List<String> regionIds) {
      List<WorldGuardHook.RegionBounds> result = new ArrayList<>();
      if (isPresent() && regionIds != null && !regionIds.isEmpty()) {
         try {
            for (World world : Bukkit.getWorlds()) {
               RegionManager manager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world));
               if (manager != null) {
                  for (String id : regionIds) {
                     ProtectedRegion region = manager.getRegion(id);
                     if (region != null) {
                        BlockVector3 min = region.getMinimumPoint();
                        BlockVector3 max = region.getMaximumPoint();
                        result.add(new WorldGuardHook.RegionBounds(world, min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ()));
                     }
                  }
               }
            }
         } catch (Throwable var10) {
         }

         return result;
      } else {
         return result;
      }
   }

   public static boolean isPvpDenied(Location location) {
      if (!isPresent()) {
         return false;
      } else {
         try {
            RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
            State state = query.queryState(BukkitAdapter.adapt(location), (LocalPlayer)null, new StateFlag[]{Flags.PVP});
            return state == State.DENY;
         } catch (Throwable var3) {
            return false;
         }
      }
   }

   public record RegionBounds(World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
      public boolean contains(int x, int y, int z) {
         return x >= this.minX && x <= this.maxX && y >= this.minY && y <= this.maxY && z >= this.minZ && z <= this.maxZ;
      }
   }
}
