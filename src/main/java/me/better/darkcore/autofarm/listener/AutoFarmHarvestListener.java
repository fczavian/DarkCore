package me.better.darkcore.autofarm.listener;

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

   public AutoFarmHarvestListener(AutoFarmModule module) {
      this.module = module;
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onBreak(BlockBreakEvent event) {
      if (this.module.getConfig().isEnabled()) {
         Block block = event.getBlock();
         Material type = block.getType();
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
      org.bukkit.Bukkit.getRegionScheduler().runDelayed(this.module.getPlugin(), location, task -> {
         Block current = location.getBlock();
         if (current.getType().isAir()) {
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
