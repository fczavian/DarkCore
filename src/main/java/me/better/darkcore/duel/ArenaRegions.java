package me.better.darkcore.duel;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import org.bukkit.Location;

final class ArenaRegions {
   private static BlockVector3 point(Location at) {
      return BlockVector3.at(at.getBlockX(), at.getBlockY(), at.getBlockZ());
   }

   static void sync(Arena arena, boolean creating, boolean delete) throws Exception {
      var manager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(arena.low.getWorld()));
      if (manager == null) throw new IllegalStateException("WorldGuard region manager is unavailable.");
      var existing = manager.getRegion(arena.id());
      if (existing != null && (creating || !(existing instanceof ProtectedCuboidRegion)
            || !existing.getMinimumPoint().equals(point(arena.low)) || !existing.getMaximumPoint().equals(point(arena.high)))) {
         throw new IllegalStateException("Conflicting WorldGuard region " + arena.id());
      }
      if (delete) {
         if (existing != null) manager.removeRegion(arena.id());
      } else if (existing == null) {
         var region = new ProtectedCuboidRegion(arena.id(), point(arena.low), point(arena.high));
         for (var flag : new StateFlag[]{Flags.PVP, Flags.HUNGER_DRAIN, Flags.BLOCK_BREAK, Flags.BLOCK_PLACE,
               Flags.ITEM_DROP, Flags.ITEM_PICKUP}) region.setFlag(flag, StateFlag.State.ALLOW);
         manager.addRegion(region);
      } else return;
      manager.saveChanges();
   }
}
