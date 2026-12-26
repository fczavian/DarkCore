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
   private volatile ScheduledTask task;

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

   private int cursor;

   @Override
   public void run() {
      var records = List.copyOf(storage.getAll().values());
      int budget = Math.min(records.size(), Math.max(1, config.getSpawnersPerTick()));
      for (int i = 0; i < budget; i++) {
         SpawnerData data = records.get(Math.floorMod(cursor++, records.size()));
         var at = me.better.darkcore.spawner.listener.SpawnerBlockListener.locationOf(data.getLocationKey());
         if (at == null || !at.isChunkLoaded() || data.getInstanceId() == null) continue;
         Bukkit.getRegionScheduler().execute(plugin, at, () -> {
            if (task == null || !at.isChunkLoaded() || data.getPending() != null
               || storage.get(data.getLocationKey()) != data
               || !me.better.darkcore.spawner.SpawnerAccess.matches(at.getBlock(), data)) return;
            MobDefinition mob = mobRegistry.get(data.getMobId()).orElse(null);
            if (mob == null) return;
            me.better.darkcore.spawner.SpawnerAccess.display(at.getBlock(), mob.getMobType());
            if (!me.better.darkcore.protection.LandAccess.allows(null, at, me.better.darkcore.protection.LandAccess.Action.PRODUCE)) return;
            long now = System.currentTimeMillis();
            int range = config.getActivationRange();
            if (now - data.getLastProductionMillis() < mob.getIntervalSeconds()*1000L
               || range > 0 && at.getNearbyPlayers(range).isEmpty()) return;
            synchronized (SpawnerData.class) {
               data.setLastProductionMillis(now);
               produce(data, mob);
               data.changed();
            }
            storage.save();
         });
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

}
