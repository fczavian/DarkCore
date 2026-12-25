package me.better.darkcore.drills.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Deque;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import me.better.darkcore.drills.DrillConfig;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class DrillBreakQueueService {
   private final JavaPlugin plugin;
   private final DrillConfig config;
   private final Deque<DrillBreakQueueService.PendingBreak> queue = new ConcurrentLinkedDeque<>();
   private ScheduledTask task;

   public DrillBreakQueueService(JavaPlugin plugin, DrillConfig config) {
      this.plugin = plugin;
      this.config = config;
   }

   public void start() {
      this.stop();
      this.task = FoliaTasks.globalTimer(this.plugin, this::tick, 1L, 1L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      this.queue.clear();
   }

   public boolean offer(DrillBreakQueueService.PendingBreak pendingBreak) {
      if (this.queue.size() >= this.config.getMaxQueuedBlocks()) {
         return false;
      } else {
         this.queue.addLast(pendingBreak);
         return true;
      }
   }

   public int size() {
      return this.queue.size();
   }

   private void tick() {
      if (!this.queue.isEmpty()) {
         int budget = this.config.getBlocksPerTickBudget();
         Set<Material> blacklisted = this.config.getBlacklistedBlocks();

         for (int i = 0; i < budget && !this.queue.isEmpty(); i++) {
            DrillBreakQueueService.PendingBreak pending = this.queue.poll();
            if (pending == null) {
               break;
            }

            Bukkit.getRegionScheduler().execute(this.plugin, pending.location(), () -> this.breakBlock(pending, blacklisted));
         }
      }
   }

   private void breakBlock(DrillBreakQueueService.PendingBreak pending, Set<Material> blacklisted) {
      if (DarkGuards.mayDrill(pending.location(), pending.playerUuid())) {
         Block block = pending.location().getBlock();
         if (block.getType() != Material.AIR && !blacklisted.contains(block.getType())) {
            for (ItemStack drop : block.getDrops(pending.toolSnapshot())) {
               this.giveOrDrop(pending, drop);
            }

            block.setType(Material.AIR, false);
         }
      }
   }

   private void giveOrDrop(DrillBreakQueueService.PendingBreak pending, ItemStack drop) {
      Player player = Bukkit.getPlayer(pending.playerUuid());
      if (player != null && player.isOnline()) {
         player.getScheduler()
            .run(
               this.plugin,
               tick -> player.getInventory()
                  .addItem(new ItemStack[]{drop})
                  .values()
                  .forEach(leftover -> DarkGuards.drop(player.getWorld(), player.getLocation(), leftover)),
               () -> Bukkit.getRegionScheduler()
                  .execute(this.plugin, pending.location(), () -> DarkGuards.drop(pending.location().getWorld(), pending.location(), drop))
            );
      } else {
         DarkGuards.drop(pending.location().getWorld(), pending.location(), drop);
      }
   }

   public record PendingBreak(Location location, UUID playerUuid, ItemStack toolSnapshot) {
   }
}
