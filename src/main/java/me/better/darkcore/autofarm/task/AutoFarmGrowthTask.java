package me.better.darkcore.autofarm.task;

import me.better.darkcore.autofarm.AutoFarmModule;
import org.bukkit.scheduler.BukkitRunnable;

public class AutoFarmGrowthTask extends BukkitRunnable {
   private final AutoFarmModule module;

   public AutoFarmGrowthTask(AutoFarmModule module) {
      this.module = module;
   }

   public void run() {
      if (this.module.getConfig().isEnabled()) {
         this.module.getCropTracker().advanceAll(this.module.getConfig().getGrowthAmountPerTick());
      }
   }
}
