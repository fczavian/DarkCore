package me.better.darkcore.drills;

import me.better.darkcore.drills.command.DrillCommand;
import me.better.darkcore.drills.listener.DrillBreakListener;
import me.better.darkcore.drills.listener.DrillStorageListener;
import me.better.darkcore.drills.service.DrillBreakQueueService;
import me.better.darkcore.drills.service.DrillDisplayService;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class DrillModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private DrillConfig config;
   private DrillRegistry registry;
   private DrillBreakQueueService breakQueueService;
   private DrillDisplayService displayService;
   private DrillBreakListener breakListener;
   private DrillStorageListener storageListener;

   public DrillModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "drills";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "drills/config.yml");
      this.config = new DrillConfig(this.configFile);
      this.registry = new DrillRegistry(this.plugin);
      this.registry.load(this.config.loadDrillTypes());
      this.breakQueueService = new DrillBreakQueueService(this.plugin, this.config);
      this.breakQueueService.start();
      this.displayService = new DrillDisplayService(this.plugin, this.config, this.registry);
      this.displayService.start();
      this.breakListener = new DrillBreakListener(this);
      this.storageListener = new DrillStorageListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.breakListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.storageListener, this.plugin);
      this.setExecutor("drill", new DrillCommand(this));
   }

   private void setExecutor(String name, DrillCommand executor) {
      PluginCommand command = this.plugin.getCommand(name);
      if (command == null) {
         this.plugin.getLogger().warning("Drill command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         command.setTabCompleter(executor);
      }
   }

   @Override
   public void disable() {
      if (this.breakListener != null) {
         HandlerList.unregisterAll(this.breakListener);
      }

      if (this.storageListener != null) {
         HandlerList.unregisterAll(this.storageListener);
      }

      if (this.breakQueueService != null) {
         this.breakQueueService.stop();
      }

      if (this.displayService != null) {
         this.displayService.stop();
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.enable();
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public DrillConfig getConfig() {
      return this.config;
   }

   public DrillRegistry getRegistry() {
      return this.registry;
   }

   public DrillBreakQueueService getBreakQueueService() {
      return this.breakQueueService;
   }

   public DrillDisplayService getDisplayService() {
      return this.displayService;
   }
}
