package me.better.darkcore.spawner.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import me.better.darkcore.spawner.MobRegistry;
import me.better.darkcore.spawner.SpawnerConfig;
import me.better.darkcore.spawner.model.DropEntry;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.spawner.storage.SpawnerStorage;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class SpawnerProductionTask extends BukkitRunnable {
   private final JavaPlugin plugin;
   private final SpawnerConfig config;
   private final MobRegistry mobRegistry;
   private final SpawnerStorage storage;
   private boolean dirty;
   private ScheduledTask task;

   public SpawnerProductionTask(JavaPlugin plugin, SpawnerConfig config, MobRegistry mobRegistry, SpawnerStorage storage) {
      this.plugin = plugin;
      this.config = config;
      this.mobRegistry = mobRegistry;
      this.storage = storage;
   }

   public void start() {
      this.task = FoliaTasks.globalTimer(this.plugin, this, 20L, 20L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      if (this.dirty) {
         this.storage.save();
         this.dirty = false;
      }
   }

   private void run$locked() {
      int budget = Math.max(1, this.config.getSpawnersPerTick());
      long now = System.currentTimeMillis();

      for (SpawnerData data : this.storage.getAll().values()) {
         if (budget <= 0) {
            break;
         }

         MobDefinition mob = this.mobRegistry.get(data.getMobId()).orElse(null);
         if (mob != null) {
            long intervalMillis = mob.getIntervalSeconds() * 1000L;
            if (now - data.getLastProductionMillis() >= intervalMillis && this.isNearActivePlayer(data)) {
               budget--;
               data.setLastProductionMillis(now);
               this.produce(data, mob);
               this.dirty = true;
            }
         }
      }

      if (this.dirty) {
         this.storage.save();
         this.dirty = false;
      }
   }

   private void produce(SpawnerData data, MobDefinition mob) {
      List<ItemStack> items = data.getItems();
      int units = Math.max(1, data.getAmount());

      for (int unit = 0; unit < units; unit++) {
         for (DropEntry drop : mob.getDrops()) {
            if (!(ThreadLocalRandom.current().nextDouble(100.0) >= drop.getChance())) {
               this.addToStorage(items, drop, mob.getMaxSlots());
            }
         }

         if (mob.getExpAmount() > 0) {
            int newExp = data.getExp() + mob.getExpAmount();
            if (mob.getMaxExp() > 0) {
               newExp = Math.min(newExp, mob.getMaxExp());
            }

            data.setExp(newExp);
         }
      }
   }

   private void addToStorage(List<ItemStack> items, DropEntry drop, int maxSlots) {
      int remaining = drop.getAmount();

      for (ItemStack stack : items) {
         if (stack.getType() == drop.getMaterial()) {
            int space = stack.getMaxStackSize() - stack.getAmount();
            if (space > 0) {
               int add = Math.min(space, remaining);
               stack.setAmount(stack.getAmount() + add);
               remaining -= add;
               if (remaining <= 0) {
                  return;
               }
            }
         }
      }

      while (remaining > 0 && items.size() < maxSlots) {
         ItemStack fresh = new ItemStack(drop.getMaterial());
         int add = Math.min(fresh.getMaxStackSize(), remaining);
         fresh.setAmount(add);
         items.add(fresh);
         remaining -= add;
      }
   }

   private boolean isNearActivePlayer(SpawnerData data) {
      int range = this.config.getActivationRange();
      if (range <= 0) {
         return true;
      } else {
         String worldName = data.getWorldName();
         if (worldName == null) {
            return false;
         } else {
            World world = Bukkit.getWorld(worldName);
            if (world == null) {
               return false;
            } else {
               double x = data.getCenterX();
               double y = data.getCenterY();
               double z = data.getCenterZ();
               double rangeSquared = (double)range * range;

               for (Player player : world.getPlayers()) {
                  double dx = player.getX() - x;
                  double dy = player.getY() - y;
                  double dz = player.getZ() - z;
                  if (dx * dx + dy * dy + dz * dz <= rangeSquared) {
                     return true;
                  }
               }

               return false;
            }
         }
      }
   }

   public void run() {
      synchronized (SpawnerData.class) {
         this.run$locked();
      }
   }
}
