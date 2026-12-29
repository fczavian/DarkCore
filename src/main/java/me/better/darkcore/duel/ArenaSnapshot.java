package me.better.darkcore.duel;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;

// A match owns its chunk snapshots until all affected regions have finished restoring.
final class ArenaSnapshot {
   private final Arena arena;
   private final Map<Long,ChunkSnapshot> chunks = new ConcurrentHashMap<>();
   private final Map<Location,BlockState> tiles = new ConcurrentHashMap<>();

   ArenaSnapshot(Arena arena) { this.arena = arena; }

   // Keep the tall shell outside the match snapshot and adapt it to the world's build limit.
   void upgrade(DuelModule module) {
      if (!arena.generated) return;
      arena.updating = true;
      visit(module, chunk -> {
         if (module.arenas.get(arena.name) != arena) return;
         int top = arena.high.getBlockY(), roof = arena.roofY();
         for (int x=0; x<16; x++) for (int z=0; z<16; z++) {
            int dx = (chunk.getX()<<4) + x - arena.low.getBlockX() - ArenaMaps.CENTER;
            int dz = (chunk.getZ()<<4) + z - arena.low.getBlockZ() - ArenaMaps.CENTER;
            int radius = dx*dx + dz*dz;
            if (radius >= 34*34) continue;
            if (radius < 32*32) {
               for (int y=top-1; y<=top && y<roof; y++) {
                  var old = chunk.getBlock(x,y,z);
                  if (old.getType() == Material.BARRIER) old.setType(Material.AIR, false);
               }
            }
            for (int y=radius < 32*32 ? roof : top+1; y<=roof+1; y++) {
               var block = chunk.getBlock(x,y,z);
               if (block.getType().isAir()) block.setType(Material.BARRIER, false);
            }
         }
      }).whenComplete((unused, error) -> {
         if (error == null) arena.updating = false;
         else module.plugin.getLogger().severe("Boundary upgrade failed for " + arena.name + ": " + error);
      });
   }

   CompletableFuture<Void> capture(DuelModule module, Match match) {
      return visit(module, chunk -> {
         if (match.phase != Match.Phase.STARTING) return;
         for (var entity : chunk.getEntities()) {
            if (entity instanceof Player p && !DuelModule.bypass(p) && arena.contains(p.getLocation(), 0)) {
               if (module.playing.get(p.getUniqueId()) == match) continue;
               module.sendHome(p);
            }
         }
         for (BlockState tile : chunk.getTileEntities()) {
            if (arena.contains(tile.getLocation(), 0)) tiles.put(tile.getLocation(), tile);
         }
         chunks.put(chunk.getChunkKey(), chunk.getChunkSnapshot(false, false, false));
      });
   }

   CompletableFuture<Void> restore(DuelModule module) {
      return visit(module, chunk -> restoreChunk(chunk, module));
   }

   void restoreOnShutdown() {
      World world = arena.low.getWorld();
      for (var snapshot : chunks.values()) {
         int x = snapshot.getX(), z = snapshot.getZ();
         if (Bukkit.isOwnedByCurrentRegion(world, x, z)) restoreChunk(world.getChunkAt(x, z), null);
         else Bukkit.getLogger().warning("Stop duels before shutdown. Could not restore " + arena.name + " at chunk " + x + "," + z);
      }
   }

   private void restoreChunk(Chunk chunk, DuelModule module) {
      var saved = chunks.get(chunk.getChunkKey());
      if (saved == null) return;
      for (var entity : chunk.getEntities()) {
         if (!arena.contains(entity.getLocation(), 0)) continue;
         if (entity instanceof Item) entity.remove();
         if (module != null && entity instanceof Player p && !DuelModule.bypass(p) && !p.isDead() && !module.playing.containsKey(p.getUniqueId())) module.sendHome(p);
      }
      int x0 = chunk.getX() << 4, z0 = chunk.getZ() << 4;
      for (int x = Math.max(x0, arena.low.getBlockX()); x <= Math.min(x0 + 15, arena.high.getBlockX()); x++) {
         for (int z = Math.max(z0, arena.low.getBlockZ()); z <= Math.min(z0 + 15, arena.high.getBlockZ()); z++) {
            for (int y = arena.low.getBlockY(); y <= arena.high.getBlockY(); y++) {
               var block = chunk.getBlock(x & 15, y, z & 15);
               if (saved.getBlockType(x & 15, y, z & 15).isAir() && block.getType().isAir()) continue;
               var data = saved.getBlockData(x & 15, y, z & 15);
               if (!data.equals(block.getBlockData())) block.setBlockData(data, false);
            }
         }
      }
      for (var tile : tiles.values()) {
         if (tile.getX() >> 4 == chunk.getX() && tile.getZ() >> 4 == chunk.getZ() && !tile.update(true, false))
            throw new IllegalStateException("Could not restore " + tile.getLocation());
      }
   }

   private CompletableFuture<Void> visit(DuelModule module, Consumer<Chunk> action) {
      World world = arena.low.getWorld();
      var tasks = new ArrayList<CompletableFuture<Void>>();
      for (int x = arena.low.getBlockX() >> 4; x <= arena.high.getBlockX() >> 4; x++) {
         for (int z = arena.low.getBlockZ() >> 4; z <= arena.high.getBlockZ() >> 4; z++) {
            int cx = x, cz = z;
            var task = new CompletableFuture<Void>();
            tasks.add(task);
            FoliaTasks.globalLater(module.plugin, () -> world.getChunkAtAsync(cx, cz).whenComplete((chunk, error) -> {
               if (error != null) { task.completeExceptionally(error); return; }
               Bukkit.getRegionScheduler().execute(module.plugin, world, cx, cz, () -> {
                  try {
                     action.accept(chunk);
                     task.complete(null);
                  } catch (RuntimeException failure) {
                     task.completeExceptionally(failure);
                  }
               });
            }), 1 + (tasks.size()-1)/4);
         }
      }
      return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new));
   }
}
