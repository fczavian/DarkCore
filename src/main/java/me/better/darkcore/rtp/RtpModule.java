package me.better.darkcore.rtp;

import java.io.File;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.rtp.command.RtpCommand;
import me.better.darkcore.rtp.gui.RtpMenuGui;
import me.better.darkcore.rtp.listener.CombatTagListener;
import me.better.darkcore.rtp.listener.RtpMenuListener;
import me.better.darkcore.rtp.listener.RtpTeleportGuardListener;
import me.better.darkcore.rtp.queue.RtpQueueModule;
import me.better.darkcore.rtp.service.CombatService;
import me.better.darkcore.rtp.service.RtpSearchService;
import me.better.darkcore.rtp.storage.RtpStorage;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class RtpModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private RtpConfig config;
   private RtpStorage storage;
   private CombatService combatService;
   private RtpSearchService searchService;
   private RtpMenuGui menuGui;
   private RtpMenuListener menuListener;
   private RtpTeleportGuardListener guardListener;
   private CombatTagListener combatTagListener;
   private final RtpQueueModule queueModule;

   public RtpModule(JavaPlugin plugin) {
      this.plugin = plugin;
      this.combatService = new CombatService();
      this.queueModule = new RtpQueueModule(plugin, this);
   }

   @Override
   public String getName() {
      return "rtp";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "rtp/config.yml");
      this.config = new RtpConfig(this.configFile);
      this.ensureResource("rtp/rtp-menu.yml");
      this.storage = new RtpStorage(this.plugin, DatabaseFolder.root(this.plugin), this.config.isDatabaseEnabled());
      this.storage.connect();
      this.combatService = new CombatService();
      this.searchService = new RtpSearchService(this);
      this.menuGui = new RtpMenuGui(this);
      this.menuListener = new RtpMenuListener(this);
      this.guardListener = new RtpTeleportGuardListener(this);
      this.combatTagListener = new CombatTagListener(this.combatService);
      this.plugin.getServer().getPluginManager().registerEvents(this.menuListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.guardListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.combatTagListener, this.plugin);
      RtpCommand rtpCommand = new RtpCommand(this);
      this.setExecutor("rtp", rtpCommand);
      this.queueModule.enable();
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
         this.plugin.getLogger().warning("Rtp command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
         }
      }
   }

   @Override
   public void disable() {
      this.queueModule.disable();
      if (this.menuListener != null) {
         HandlerList.unregisterAll(this.menuListener);
      }

      if (this.guardListener != null) {
         HandlerList.unregisterAll(this.guardListener);
      }

      if (this.combatTagListener != null) {
         HandlerList.unregisterAll(this.combatTagListener);
      }

      if (this.storage != null) {
         this.storage.disconnect();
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

   public RtpConfig getConfig() {
      return this.config;
   }

   public RtpStorage getStorage() {
      return this.storage;
   }

   public CombatService getCombatService() {
      return this.combatService;
   }

   public RtpSearchService getSearchService() {
      return this.searchService;
   }

   public RtpMenuGui getMenuGui() {
      return this.menuGui;
   }

   public RtpQueueModule getQueueModule() {
      return this.queueModule;
   }
}
