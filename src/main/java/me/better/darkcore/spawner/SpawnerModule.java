package me.better.darkcore.spawner;

import java.io.File;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.spawner.command.SpawnerCommand;
import me.better.darkcore.spawner.gui.SpawnerGui;
import me.better.darkcore.spawner.listener.SpawnerBlockListener;
import me.better.darkcore.spawner.listener.SpawnerGuiListener;
import me.better.darkcore.spawner.service.SpawnerProductionTask;
import me.better.darkcore.spawner.storage.SpawnerStorage;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public class SpawnerModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private SpawnerConfig config;
   private MobRegistry mobRegistry;
   private SpawnerStorage storage;
   private SpawnerItemFactory itemFactory;
   private SpawnerGui gui;
   private SpawnerProductionTask productionTask;
   private SpawnerBlockListener blockListener;
   private SpawnerGuiListener guiListener;

   public SpawnerModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "spawner";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "spawners/config.yml");
      this.config = new SpawnerConfig(this.configFile);
      if (!new File(this.plugin.getDataFolder(), ConfigPaths.map("spawners/gui.yml")).exists()) {
         this.plugin.saveResource(ConfigPaths.map("spawners/gui.yml"), false);
      }

      this.mobRegistry = new MobRegistry(this.plugin);
      this.mobRegistry.loadAll();
      this.storage = new SpawnerStorage(this.plugin);
      this.storage.load();
      this.itemFactory = new SpawnerItemFactory(this);
      this.gui = new SpawnerGui(this);
      this.blockListener = new SpawnerBlockListener(this);
      this.guiListener = new SpawnerGuiListener(this);
      this.register(this.blockListener);
      this.register(this.guiListener);
      this.productionTask = new SpawnerProductionTask(this.plugin, this.config, this.mobRegistry, this.storage);
      this.productionTask.start();
      this.setExecutor("spawners", new SpawnerCommand(this));
   }

   private void register(Listener listener) {
      this.plugin.getServer().getPluginManager().registerEvents(listener, this.plugin);
   }

   private void setExecutor(String name, SpawnerCommand executor) {
      PluginCommand command = this.plugin.getCommand(name);
      if (command == null) {
         this.plugin.getLogger().warning("Spawner command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         command.setTabCompleter(executor);
      }
   }

   @Override
   public void disable() {
      if (this.blockListener != null) {
         HandlerList.unregisterAll(this.blockListener);
      }

      if (this.guiListener != null) {
         HandlerList.unregisterAll(this.guiListener);
      }

      if (this.productionTask != null) {
         this.productionTask.stop();
      }

      if (this.storage != null) {
         this.storage.save();
         this.storage.shutdown();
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

   public SpawnerConfig getConfig() {
      return this.config;
   }

   public MobRegistry getMobRegistry() {
      return this.mobRegistry;
   }

   public SpawnerStorage getStorage() {
      return this.storage;
   }

   public SpawnerItemFactory getItemFactory() {
      return this.itemFactory;
   }

   public SpawnerGui getGui() {
      return this.gui;
   }

   public void removeLabel(me.better.darkcore.spawner.model.SpawnerData data) {
      this.productionTask.removeLabel(data);
   }
}
