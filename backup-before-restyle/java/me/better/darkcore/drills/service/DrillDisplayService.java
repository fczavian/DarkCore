package me.better.darkcore.drills.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.better.darkcore.drills.DrillConfig;
import me.better.darkcore.drills.DrillRegistry;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;

public class DrillDisplayService {
   private static final long INTERVAL_TICKS = 20L;
   private final JavaPlugin plugin;
   private final DrillConfig config;
   private final DrillRegistry registry;
   private ScheduledTask task;

   public DrillDisplayService(JavaPlugin plugin, DrillConfig config, DrillRegistry registry) {
      this.plugin = plugin;
      this.config = config;
      this.registry = registry;
   }

   public void start() {
      this.stop();
      this.task = FoliaTasks.globalTimer(this.plugin, this::tick, 20L, 20L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private void tick() {
      for (Player player : Bukkit.getOnlinePlayers()) {
         FoliaTasks.entity(this.plugin, player, () -> {
            this.scan(player, player.getInventory());
            this.scan(player, player.getEnderChest());
         });
      }
   }

   private void scan(Player player, Inventory inventory) {
      ItemStack[] contents = inventory.getContents();

      for (int slot = 0; slot < contents.length; slot++) {
         ItemStack item = contents[slot];
         DrillRegistry.DrillSnapshot snapshot = this.registry.inspect(item);
         if (snapshot != null) {
            if (snapshot.expiry() != null && snapshot.expiry() <= System.currentTimeMillis()) {
               inventory.setItem(slot, null);
               player.sendMessage(this.config.getMessage("drill-expired"));
            } else {
               this.registry.refreshDisplay(item, snapshot);
            }
         }
      }

      if (inventory instanceof PlayerInventory playerInventory) {
         ItemStack offHand = playerInventory.getItemInOffHand();
         DrillRegistry.DrillSnapshot snapshot = this.registry.inspect(offHand);
         if (snapshot != null) {
            if (snapshot.expiry() != null && snapshot.expiry() <= System.currentTimeMillis()) {
               playerInventory.setItemInOffHand(null);
               player.sendMessage(this.config.getMessage("drill-expired"));
            } else {
               this.registry.refreshDisplay(offHand, snapshot);
            }
         }
      }
   }
}
