package me.better.darkcore.autofarm.listener;

import me.better.darkcore.protection.LandAccess;

import java.util.List;
import java.util.Map;
import me.better.darkcore.autofarm.AutoFarmModule;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;

public class AutoFarmHarvestListener implements Listener {
   private final AutoFarmModule module;
   private final Map<Location, Object> regrowth = new java.util.concurrent.ConcurrentHashMap<>();
   private volatile boolean stopped;

   public void stop() {
      stopped = true;
      regrowth.clear();
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void invalidate(BlockPlaceEvent event) {
      regrowth.remove(event.getBlockPlaced().getLocation());
      if (event instanceof org.bukkit.event.block.BlockMultiPlaceEvent multi)
         multi.getReplacedBlockStates().forEach(state -> regrowth.remove(state.getLocation()));
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void flow(org.bukkit.event.block.BlockFromToEvent event) {
      regrowth.remove(event.getToBlock().getLocation());
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void unload(org.bukkit.event.world.ChunkUnloadEvent event) {
      if (!regrowth.isEmpty()) regrowth.keySet().removeIf(at -> at.getWorld() == event.getWorld()
         && (at.getBlockX() >> 4) == event.getChunk().getX() && (at.getBlockZ() >> 4) == event.getChunk().getZ());
   }

   public AutoFarmHarvestListener(AutoFarmModule module) {
      this.module = module;
   }

   @EventHandler(
      priority = EventPriority.HIGHEST, ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent event) {
      if (this.module.getConfig().isEnabled()) {
         Block block = event.getBlock();
         Material type = block.getType();
         if (!module.getConfig().getManagedCrops().contains(type)
            || !WorldGuardHook.isInAnyRegion(block.getLocation(), module.getConfig().getRegions())) return;
         if (!LandAccess.allows(event.getPlayer(), block.getLocation(), LandAccess.Action.BREAK)
            || !LandAccess.allows(null, block.getLocation(), LandAccess.Action.GROW)) {
            event.setCancelled(true);
            return;
         }
         if (this.module.getConfig().getManagedCrops().contains(type)) {
            if (!(block.getBlockData() instanceof Ageable)) {
               this.harvestRegrowing(event, block, type);
               return;
            }
            if (block.getBlockData() instanceof Ageable ageable && ageable.getAge() >= ageable.getMaximumAge()) {
               if (WorldGuardHook.isInAnyRegion(block.getLocation(), this.module.getConfig().getRegions())) {
                  ConfigurationSection section = this.module.getConfig().getCropSection(type);
                  if (section != null) {
                     event.setCancelled(true);
                     Player player = event.getPlayer();
                     List<ItemStack> harvested = this.module.getHarvestService().rollHarvest(section);
                     boolean replant = this.module.getConfig().isAutoReplant();
                     if (replant) {
                        ageable.setAge(0);
                        block.setBlockData(ageable, false);
                     } else {
                        block.setType(Material.AIR, true);
                        this.module.getCropTracker().untrack(block);
                     }

                     if (!this.module.getConfig().isGiveDirectlyToInventory() && !replant) {
                        World world = block.getWorld();

                        for (ItemStack item : harvested) {
                           DarkGuards.drop(world, block.getLocation(), item);
                        }
                     } else {
                        for (ItemStack item : harvested) {
                           this.giveOrDrop(player, item, block.getLocation());
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent event) {
      if (this.module.getConfig().isEnabled()) {
         Block block = event.getBlock();
         if (this.module.getConfig().getManagedCrops().contains(block.getType())) {
            if (WorldGuardHook.isInAnyRegion(block.getLocation(), this.module.getConfig().getRegions())) {
               this.module.getCropTracker().track(block);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onBreakUntrack(BlockBreakEvent event) {
      Block block = event.getBlock();
      if (this.module.getConfig().getManagedCrops().contains(block.getType())) {
         this.module.getCropTracker().untrack(block);
      }
   }

   /**
    * Blocks without growth stages (MELON, PUMPKIN): harvest into the inventory, leave air,
    * and put the block back after "regrow-seconds".
    */
   private void harvestRegrowing(BlockBreakEvent event, Block block, Material type) {
      if (!WorldGuardHook.isInAnyRegion(block.getLocation(), this.module.getConfig().getRegions())) {
         return;
      }
      ConfigurationSection section = this.module.getConfig().getCropSection(type);
      if (section == null) {
         return;
      }
      event.setCancelled(true);
      Player player = event.getPlayer();
      for (ItemStack item : this.module.getHarvestService().rollHarvest(section)) {
         this.giveOrDrop(player, item, block.getLocation());
      }
      block.setType(Material.AIR, false);
      long delay = Math.max(1L, section.getLong("regrow-seconds", 5L)) * 20L;
      Location location = block.getLocation();
      Object ticket = new Object();
      regrowth.put(location, ticket);
      var support = block.getRelative(0, -1, 0).getBlockData();
      org.bukkit.Bukkit.getRegionScheduler().runDelayed(this.module.getPlugin(), location, task -> {
         if (!regrowth.remove(location, ticket) || stopped || !location.isChunkLoaded()) return;
         Block current = location.getBlock();
         if (!support.equals(current.getRelative(0, -1, 0).getBlockData())) return;
         if (current.getType().isAir() && module.getConfig().isEnabled()
            && WorldGuardHook.isInAnyRegion(location, module.getConfig().getRegions())
            && LandAccess.allows(null, location, LandAccess.Action.GROW)) {
            current.setType(type, false);
         }
      }, delay);
   }

   private void giveOrDrop(Player player, ItemStack item, Location fallbackLocation) {
      Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack[]{item});
      if (!leftover.isEmpty()) {
         World world = fallbackLocation.getWorld();
         if (world != null) {
            for (ItemStack remaining : leftover.values()) {
               DarkGuards.drop(world, fallbackLocation, remaining);
            }
         }
      }
   }
}
