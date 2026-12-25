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
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class WorldGuardHook {
   private static Boolean present;

   private WorldGuardHook() {
   }

   public static boolean isPresent() {
      if (present == null) {
         Plugin worldGuard = Bukkit.getPluginManager().getPlugin("WorldGuard");
         present = worldGuard != null && worldGuard.isEnabled();
      }

      return present;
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

   public static boolean canAccessChest(Player player, Location location) {
      if (!isPresent()) {
         return true;
      } else {
         try {
            LocalPlayer local = WorldGuardPlugin.inst().wrapPlayer(player);
            if (WorldGuard.getInstance().getPlatform().getSessionManager().hasBypass(local, BukkitAdapter.adapt(location.getWorld()))) {
               return true;
            } else {
               RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
               return query.testBuild(BukkitAdapter.adapt(location), local, new StateFlag[]{Flags.CHEST_ACCESS});
            }
         } catch (Throwable var4) {
            return true;
         }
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
