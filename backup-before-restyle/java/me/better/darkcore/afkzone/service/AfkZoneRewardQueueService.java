package me.better.darkcore.afkzone.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Deque;
import java.util.concurrent.ConcurrentLinkedDeque;
import me.better.darkcore.afkzone.AfkZoneConfig;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class AfkZoneRewardQueueService {
   private final JavaPlugin plugin;
   private final AfkZoneConfig config;
   private final Deque<String> queue = new ConcurrentLinkedDeque<>();
   private ScheduledTask task;

   public AfkZoneRewardQueueService(JavaPlugin plugin, AfkZoneConfig config) {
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

   public boolean offer(String command) {
      if (this.queue.size() >= this.config.getMaxQueuedRewardCommands()) {
         return false;
      } else {
         this.queue.addLast(command);
         return true;
      }
   }

   public int size() {
      return this.queue.size();
   }

   private void tick() {
      if (!this.queue.isEmpty()) {
         int budget = this.config.getRewardCommandsPerTick();

         for (int i = 0; i < budget && !this.queue.isEmpty(); i++) {
            String command = this.queue.poll();
            DarkGuards.dispatch(Bukkit.getConsoleSender(), command);
         }
      }
   }
}
