package me.better.darkcore.drills.listener;

import me.better.darkcore.protection.LandAccess;

import me.better.darkcore.drills.DrillModule;
import me.better.darkcore.drills.model.DrillType;
import me.better.darkcore.drills.service.DrillBreakQueueService;
import me.better.darkcore.util.DrillFace;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

public class DrillBreakListener implements Listener {
   private final DrillModule module;

   public DrillBreakListener(DrillModule module) {
      this.module = module;
   }

   @EventHandler(
      priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent event) {
      if (!DarkGuards.drilling()) {
         Player player = event.getPlayer();
         ItemStack tool = player.getInventory().getItemInMainHand();
         DrillType type = this.module.getRegistry().identifyType(tool);
         if (type != null) {
            Long expiry = this.module.getRegistry().getExpiry(tool);
            if (expiry != null && expiry <= System.currentTimeMillis()) {
               event.setCancelled(true);
               player.getInventory().setItemInMainHand(null);
               player.sendMessage(this.module.getConfig().getMessage("drill-expired"));
            } else {
               Block center = event.getBlock();
               if (this.module.getConfig().getBlacklistedBlocks().contains(center.getType())) {
                  event.setCancelled(true);
                  player.sendMessage(this.module.getConfig().getMessage("blacklisted-block"));
               } else {
                  ItemStack toolSnapshot = tool.clone();
                  int half = Math.max(0, type.getSize() / 2);
                  BlockFace facing = DrillFace.of(player);
                  int queued = 0;
                  int maxExtra = this.module.getConfig().getMaxBlocksPerBreak() - 1;

                  for (int a = -half; a <= half; a++) {
                     for (int b = -half; b <= half; b++) {
                        if (a != 0 || b != 0) {
                           if (queued >= maxExtra) {
                              break;
                           }

                           Location offset = this.planeOffset(center.getLocation(), facing, a, b);
                           if (!LandAccess.near(player, offset) || offset.getBlockY() < offset.getWorld().getMinHeight()
                              || offset.getBlockY() >= offset.getWorld().getMaxHeight()) continue;
                           Block target = offset.getBlock();
                           if (target.getType() != Material.AIR && !this.module.getConfig().getBlacklistedBlocks().contains(target.getType())) {
                              boolean accepted = this.module
                                 .getBreakQueueService()
                                 .offer(new DrillBreakQueueService.PendingBreak(target.getLocation(), player.getUniqueId(), toolSnapshot, event, target.getBlockData()));
                              if (accepted) {
                                 queued++;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private Location planeOffset(Location center, BlockFace facing, int a, int b) {
      return switch (facing) {
         case UP, DOWN -> center.clone().add(a, 0.0, b);
         case NORTH, SOUTH -> center.clone().add(a, b, 0.0);
         default -> center.clone().add(0.0, b, a);
      };
   }
}
