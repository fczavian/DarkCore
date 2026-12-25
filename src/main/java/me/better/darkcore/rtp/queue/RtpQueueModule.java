package me.better.darkcore.rtp.queue;

import java.io.File;
import me.better.darkcore.rtp.RtpModule;
import me.better.darkcore.rtp.queue.command.RtpQueueCommand;
import me.better.darkcore.rtp.queue.gui.RtpQueueMenuGui;
import me.better.darkcore.rtp.queue.listener.RtpQueueMenuListener;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class RtpQueueModule {
   private final JavaPlugin plugin;
   private final RtpModule rtpModule;
   private ModuleConfig configFile;
   private RtpQueueConfig config;
   private RtpQueueService queueService;
   private RtpQueueMenuGui menuGui;
   private RtpQueueMenuListener menuListener;
   private RtpZoneService zoneService;

   public RtpQueueModule(JavaPlugin plugin, RtpModule rtpModule) {
      this.plugin = plugin;
      this.rtpModule = rtpModule;
   }

   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "rtp/rtp-queue.yml");
      this.config = new RtpQueueConfig(this.configFile);
      this.ensureResource("rtp/rtp-queue-menu.yml");
      this.queueService = new RtpQueueService(this.rtpModule, this);
      this.queueService.start();
      this.zoneService = new RtpZoneService(this.rtpModule, this);
      this.zoneService.start();
      this.menuGui = new RtpQueueMenuGui(this);
      this.menuListener = new RtpQueueMenuListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.menuListener, this.plugin);
      RtpQueueCommand queueCommand = new RtpQueueCommand(this);
      this.setExecutor("rtpqueue", queueCommand);
   }

   private void ensureResource(String relativePath) {
      File file = new File(this.plugin.getDataFolder(), ConfigPaths.map(relativePath));
      if (!file.exists()) {
         this.plugin.saveResource(ConfigPaths.map(relativePath), false);
      }
   }

   private void setExecutor(String name, CommandExecutor executor) {
      PluginCommand command = this.plugin.getCommand(name);
      if (command == null) {
         this.plugin.getLogger().warning("Rtp queue command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
         }
      }
   }

   public void disable() {
      if (this.menuListener != null) {
         HandlerList.unregisterAll(this.menuListener);
      }

      if (this.zoneService != null) {
         this.zoneService.stop();
      }

      if (this.queueService != null) {
         this.queueService.stop();
      }
   }

   public RtpZoneService getZoneService() {
      return this.zoneService;
   }

   public void reload() {
      this.disable();
      this.enable();
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public RtpQueueConfig getConfig() {
      return this.config;
   }

   public RtpQueueService getQueueService() {
      return this.queueService;
   }

   public RtpQueueMenuGui getMenuGui() {
      return this.menuGui;
   }
}
