package me.better.darkcore.autofarm;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.better.darkcore.autofarm.listener.AutoFarmChunkListener;
import me.better.darkcore.autofarm.listener.AutoFarmHarvestListener;
import me.better.darkcore.autofarm.task.AutoFarmGrowthTask;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public class AutoFarmModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private AutoFarmConfig config;
   private CropHarvestService harvestService;
   private final AutoFarmCropTracker cropTracker;
   private AutoFarmCommand command;
   private AutoFarmHarvestListener harvestListener;
   private AutoFarmChunkListener chunkListener;
   private AutoFarmGrowthTask growthTask;
   private ScheduledTask growthTaskHandle;
   private ScheduledTask initialRefreshHandle;

   public AutoFarmModule(JavaPlugin plugin) {
      this.plugin = plugin;
      this.cropTracker = new AutoFarmCropTracker(plugin);
   }

   @Override
   public String getName() {
      return "autofarm";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "autofarm/config.yml");
      this.config = new AutoFarmConfig(this.configFile);
      this.harvestService = new CropHarvestService();
      this.command = new AutoFarmCommand(this);
      if (this.plugin.getCommand("autofarm") != null) {
         this.plugin.getCommand("autofarm").setExecutor(this.command);
      }

      this.harvestListener = new AutoFarmHarvestListener(this);
      this.register(this.harvestListener);
      this.chunkListener = new AutoFarmChunkListener(this);
      this.register(this.chunkListener);
      this.initialRefreshHandle = FoliaTasks.globalLater(this.plugin, () -> this.cropTracker.refresh(this.config), 40L);
      this.growthTask = new AutoFarmGrowthTask(this);
      this.growthTaskHandle = FoliaTasks.globalTimer(this.plugin, this.growthTask, 20L, this.config.getGrowthIntervalTicks());
   }

   private void register(Listener listener) {
      this.plugin.getServer().getPluginManager().registerEvents(listener, this.plugin);
   }

   @Override
   public void disable() {
      if (this.initialRefreshHandle != null) {
         this.initialRefreshHandle.cancel();
         this.initialRefreshHandle = null;
      }

      if (this.growthTaskHandle != null) {
         this.growthTaskHandle.cancel();
         this.growthTaskHandle = null;
      }

      if (this.harvestListener != null) {
         this.harvestListener.stop();
         HandlerList.unregisterAll(this.harvestListener);
      }

      if (this.chunkListener != null) {
         HandlerList.unregisterAll(this.chunkListener);
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.configFile.reload();
      this.enable();
   }

   public AutoFarmConfig getConfig() {
      return this.config;
   }

   public CropHarvestService getHarvestService() {
      return this.harvestService;
   }

   public AutoFarmCropTracker getCropTracker() {
      return this.cropTracker;
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public String message(String key) {
      return ColorUtil.color(this.configFile.yaml().getString("messages." + key, ""));
   }
}
