package me.better.darkcore.afkzone;

import me.better.darkcore.afkzone.command.AfkZoneCommand;
import me.better.darkcore.afkzone.listener.AfkZoneQuitListener;
import me.better.darkcore.afkzone.service.AfkZoneRewardQueueService;
import me.better.darkcore.afkzone.service.AfkZoneTrackerService;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class AfkZoneModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private AfkZoneConfig config;
   private AfkZoneRewardQueueService rewardQueueService;
   private AfkZoneTrackerService trackerService;
   private AfkZoneQuitListener quitListener;

   public AfkZoneModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "afkzone";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "afkzone/config.yml");
      this.config = new AfkZoneConfig(this.configFile);
      this.rewardQueueService = new AfkZoneRewardQueueService(this.plugin, this.config);
      this.rewardQueueService.start();
      this.trackerService = new AfkZoneTrackerService(this.plugin, this.config, this.rewardQueueService);
      this.trackerService.start();
      this.quitListener = new AfkZoneQuitListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.quitListener, this.plugin);
      this.setExecutor("afkzone", new AfkZoneCommand(this));
   }

   private void setExecutor(String name, CommandExecutor executor) {
      PluginCommand command = this.plugin.getCommand(name);
      if (command == null) {
         this.plugin.getLogger().warning("Afkzone command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
         }
      }
   }

   @Override
   public void disable() {
      if (this.quitListener != null) {
         HandlerList.unregisterAll(this.quitListener);
      }

      if (this.trackerService != null) {
         this.trackerService.stop();
      }

      if (this.rewardQueueService != null) {
         this.rewardQueueService.stop();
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

   public AfkZoneConfig getConfig() {
      return this.config;
   }

   public AfkZoneRewardQueueService getRewardQueueService() {
      return this.rewardQueueService;
   }

   public AfkZoneTrackerService getTrackerService() {
      return this.trackerService;
   }
}
