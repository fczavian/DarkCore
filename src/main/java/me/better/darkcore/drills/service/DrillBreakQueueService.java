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
      Player player = Bukkit.getPlayer(pending.playerUuid());
      if (task == null || player == null || !Bukkit.isOwnedByCurrentRegion(player)
         || pending.center().isCancelled() || !pending.center().isDropItems()
         || !me.better.darkcore.protection.LandAccess.near(player, pending.location())
         || !Bukkit.isOwnedByCurrentRegion(pending.center().getBlock().getLocation())
         || !pending.center().getBlock().getType().isAir()) return;
      Block block = pending.location().getBlock();
      ItemStack held = player.getInventory().getItemInMainHand();
      var module = DarkGuards.module("drills", me.better.darkcore.drills.DrillModule.class);
      if (module == null || module.getBreakQueueService() != this || module.getRegistry().identifyType(held) == null) return;
      Long expiry = module.getRegistry().getExpiry(held);
      if (expiry != null && expiry <= System.currentTimeMillis()) return;
      var snapshot = pending.toolSnapshot().clone();
      if (snapshot.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable damage
         && held.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable current) {
         damage.setDamage(current.getDamage());
         snapshot.setItemMeta(damage);
      }
      if (!snapshot.isSimilar(held) || blacklisted.contains(block.getType()) || block.getType().getHardness() < 0
         || !pending.expected().equals(block.getBlockData()) || block.getState(false) instanceof org.bukkit.block.TileState
         || !me.better.darkcore.protection.LandAccess.allows(player, pending.location(), me.better.darkcore.protection.LandAccess.Action.BREAK)) return;
      var crates = DarkGuards.module("crates", me.better.darkcore.crates.CrateModule.class);
      if (crates != null && crates.getRegistry().getByLocation(me.better.darkcore.crates.CrateModule.locationKey(block)).isPresent()) return;
      DarkGuards.drill(player, block);
   }

   public record PendingBreak(Location location, UUID playerUuid, ItemStack toolSnapshot,
                              org.bukkit.event.block.BlockBreakEvent center, org.bukkit.block.data.BlockData expected) {}
}
