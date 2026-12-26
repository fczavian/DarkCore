package me.better.darkcore.homes;

import java.io.File;
import me.better.darkcore.homes.command.HomeCommand;
import me.better.darkcore.homes.gui.HomeConfirmGui;
import me.better.darkcore.homes.gui.HomeMenuGui;
import me.better.darkcore.homes.listener.HomeGuiListener;
import me.better.darkcore.homes.listener.HomeTeleportGuardListener;
import me.better.darkcore.homes.service.HomeService;
import me.better.darkcore.homes.service.HomeTeleportService;
import me.better.darkcore.homes.storage.HomeStorage;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class HomeModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private HomeConfig config;
   private HomeMessages messages;
   private HomeStorage storage;
   private HomeService homeService;
   private HomeTeleportService teleportService;
   private HomeMenuGui menuGui;
   private HomeConfirmGui confirmGui;
   private HomeCommand homeCommand;
   private HomeGuiListener guiListener;
   private HomeTeleportGuardListener guardListener;

   public HomeModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "homes";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "homes/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "homes/messages.yml");
      this.config = new HomeConfig(this.plugin, this.configFile);
      this.messages = new HomeMessages(this.messagesFile);
      this.ensureResource("homes/menus/home.yml");
      this.ensureResource("homes/menus/confirm.yml");
      this.storage = new HomeStorage(this.plugin, DatabaseFolder.root(this.plugin));
      this.storage.connect();
      this.homeService = new HomeService(this);
      this.teleportService = new HomeTeleportService(this);
      this.menuGui = new HomeMenuGui(this);
      this.confirmGui = new HomeConfirmGui(this);
      this.guiListener = new HomeGuiListener(this);
      this.guardListener = new HomeTeleportGuardListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.guiListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.guardListener, this.plugin);
      homeCommand = new HomeCommand(this);
      plugin.getServer().getPluginManager().registerEvents(homeCommand, plugin);
      homeCommand.loadPlayers();
      this.setExecutor("home", homeCommand);
      this.setExecutor("adminhome", homeCommand);
      this.setExecutor("sethome", homeCommand);
      this.setExecutor("delhome", homeCommand);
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
         this.plugin.getLogger().warning("Homes command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         if ("adminhome".equals(name)) plugin.getLogger().info("Registered /adminhome and /home admin (darkcore.homes.admin)");
         if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
         }
      }
   }

   @Override
   public void disable() {
      if (homeCommand != null) HandlerList.unregisterAll(homeCommand);
      if (this.guiListener != null) {
         HandlerList.unregisterAll(this.guiListener);
      }

      if (this.guardListener != null) {
         HandlerList.unregisterAll(this.guardListener);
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

   public HomeConfig getConfig() {
      return this.config;
   }

   public HomeMessages getMessages() {
      return this.messages;
   }

   public HomeStorage getStorage() {
      return this.storage;
   }

   public HomeService getHomeService() {
      return this.homeService;
   }

   public HomeTeleportService getTeleportService() {
      return this.teleportService;
   }

   public HomeMenuGui getMenuGui() {
      return this.menuGui;
   }

   public HomeConfirmGui getConfirmGui() {
      return this.confirmGui;
   }
}
