package me.better.darkcore.autofarm;

import me.better.darkcore.protection.LandAccess;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.hooks.WorldGuardHook;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.plugin.Plugin;

public class AutoFarmCropTracker {
   private final Plugin plugin;
   private final Set<AutoFarmCropTracker.CropLocation> tracked = ConcurrentHashMap.newKeySet();
   private volatile List<WorldGuardHook.RegionBounds> bounds = new ArrayList<>();
   private volatile List<String> regions = List.of();
   private volatile List<Material> managedCrops = List.of();

   public AutoFarmCropTracker(Plugin plugin) {
      this.plugin = plugin;
   }

   public void refresh(AutoFarmConfig config) {
      this.regions = config.getRegions();
      this.bounds = WorldGuardHook.resolveRegionBounds(config.getRegions());
      this.managedCrops = config.getManagedCrops();
      this.tracked.clear();
      if (!this.bounds.isEmpty() && !this.managedCrops.isEmpty()) {
         for (WorldGuardHook.RegionBounds region : this.bounds) {
            this.scanRegionLoadedChunks(region);
         }
      }
   }

   private void scanRegionLoadedChunks(WorldGuardHook.RegionBounds region) {
      World world = region.world();
      if (world != null && Bukkit.getWorlds().contains(world)) {
         int minChunkX = region.minX() >> 4;
         int maxChunkX = region.maxX() >> 4;
         int minChunkZ = region.minZ() >> 4;
         int maxChunkZ = region.maxZ() >> 4;

         for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
               if (world.isChunkLoaded(cx, cz)) {
                  int chunkX = cx;
                  int chunkZ = cz;
                  Bukkit.getRegionScheduler().execute(this.plugin, world, chunkX, chunkZ, () -> {
                     if (world.isChunkLoaded(chunkX, chunkZ)) {
                        this.scanChunkIntersection(world, chunkX, chunkZ, region);
                     }
                  });
               }
            }
         }
      }
   }

   public void onChunkLoad(Chunk chunk) {
      if (!this.bounds.isEmpty() && !this.managedCrops.isEmpty()) {
         World world = chunk.getWorld();

         for (WorldGuardHook.RegionBounds region : this.bounds) {
            if (world.equals(region.world())) {
               int minChunkX = region.minX() >> 4;
               int maxChunkX = region.maxX() >> 4;
               int minChunkZ = region.minZ() >> 4;
               int maxChunkZ = region.maxZ() >> 4;
               if (chunk.getX() >= minChunkX && chunk.getX() <= maxChunkX && chunk.getZ() >= minChunkZ && chunk.getZ() <= maxChunkZ) {
                  this.scanChunkIntersection(world, chunk.getX(), chunk.getZ(), region);
               }
            }
         }
      }
   }

   private void scanChunkIntersection(World world, int chunkX, int chunkZ, WorldGuardHook.RegionBounds region) {
      int baseX = chunkX << 4;
      int baseZ = chunkZ << 4;
      int minX = Math.max(region.minX(), baseX);
      int maxX = Math.min(region.maxX(), baseX + 15);
      int minZ = Math.max(region.minZ(), baseZ);
      int maxZ = Math.min(region.maxZ(), baseZ + 15);
      if (minX <= maxX && minZ <= maxZ) {
         for (int x = minX; x <= maxX; x++) {
            for (int y = Math.max(region.minY(), world.getMinHeight()); y <= region.maxY() && y < world.getMaxHeight(); y++) {
               for (int z = minZ; z <= maxZ; z++) {
                  Block block = world.getBlockAt(x, y, z);
                  if (this.managedCrops.contains(block.getType())) {
                     this.tracked.add(new AutoFarmCropTracker.CropLocation(world, x, y, z));
                  }
               }
            }
         }
      }
   }

   public void track(Block block) {
      this.tracked.add(new AutoFarmCropTracker.CropLocation(block.getWorld(), block.getX(), block.getY(), block.getZ()));
   }

   public void untrack(Block block) {
      this.tracked.remove(new AutoFarmCropTracker.CropLocation(block.getWorld(), block.getX(), block.getY(), block.getZ()));
   }

   public int size() {
      return this.tracked.size();
   }

   public void advanceAll(int amountPerCycle) {
      if (!this.tracked.isEmpty()) {
         Iterator<AutoFarmCropTracker.CropLocation> it = this.tracked.iterator();

         while (it.hasNext()) {
            AutoFarmCropTracker.CropLocation loc = it.next();
            World world = loc.world();
            if (world != null && Bukkit.getWorlds().contains(world)) {
               int chunkX = loc.x() >> 4;
               int chunkZ = loc.z() >> 4;
               if (world.isChunkLoaded(chunkX, chunkZ)) {
                  Bukkit.getRegionScheduler().execute(this.plugin, world, chunkX, chunkZ, () -> {
                     if (this.tracked.contains(loc) && world.isChunkLoaded(chunkX, chunkZ)) {
                        Block block = world.getBlockAt(loc.x(), loc.y(), loc.z());
                        if (!this.managedCrops.contains(block.getType()) || !WorldGuardHook.isInAnyRegion(block.getLocation(), regions) || !LandAccess.allows(null, block.getLocation(), LandAccess.Action.GROW)) {
                           this.tracked.remove(loc);
                        } else if (block.getBlockData() instanceof Ageable ageable && ageable.getAge() < ageable.getMaximumAge()) {
                           ageable.setAge(Math.min(ageable.getMaximumAge(), ageable.getAge() + amountPerCycle));
                           block.setBlockData(ageable, false);
                        }
                     }
                  });
               }
            } else {
               it.remove();
            }
         }
      }
   }

   public record CropLocation(World world, int x, int y, int z) {
   }
}
