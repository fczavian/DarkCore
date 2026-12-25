package me.better.darkcore.kits;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.kits.command.KitCommand;
import me.better.darkcore.kits.gui.KitEditorGui;
import me.better.darkcore.kits.gui.KitMainMenuGui;
import me.better.darkcore.kits.gui.KitPreviewGui;
import me.better.darkcore.kits.listener.KitMenuListener;
import me.better.darkcore.kits.listener.KitPlayerListener;
import me.better.darkcore.kits.service.DeliveryQueueService;
import me.better.darkcore.kits.service.KitClaimService;
import me.better.darkcore.kits.storage.KitStorage;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public class KitModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private KitConfig config;
   private KitMessages messages;
   private KitRegistry registry;
   private KitStorage storage;
   private KitClaimService claimService;
   private DeliveryQueueService deliveryQueueService;
   private KitMainMenuGui mainMenuGui;
   private KitPreviewGui previewGui;
   private KitEditorGui editorGui;
   private KitMenuListener menuListener;
   private KitPlayerListener playerListener;
   private final List<String> registeredKitPermissions = new ArrayList<>();
   public static final String COOLDOWN_BYPASS_PERMISSION = "darkcore.kits.cooldown.bypass";

   public KitModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "kits";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "kits/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "kits/messages.yml");
      this.config = new KitConfig(this.configFile);
      this.messages = new KitMessages(this.messagesFile);
      this.ensureResource("kits/menu/main.yml");
      this.ensureResource("kits/menu/preview.yml");
      this.ensureResource("kits/menu/editor.yml");
      this.registry = new KitRegistry(this.plugin);
      this.registry.load();
      this.registerKitPermissions();
      this.storage = new KitStorage(this.plugin, DatabaseFolder.root(this.plugin));
      this.storage.connect();
      this.claimService = new KitClaimService(this);
      this.deliveryQueueService = new DeliveryQueueService(this);
      this.mainMenuGui = new KitMainMenuGui(this);
      this.previewGui = new KitPreviewGui(this);
      this.editorGui = new KitEditorGui(this);
      this.menuListener = new KitMenuListener(this);
      this.playerListener = new KitPlayerListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.menuListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.playerListener, this.plugin);
      KitCommand kitCommand = new KitCommand(this);
      this.setExecutor("kits", kitCommand);
   }

   private void registerKitPermissions() {
      PluginManager pluginManager = this.plugin.getServer().getPluginManager();

      for (Kit kit : this.registry.getAll().values()) {
         String node = kit.getPermission();
         if (node != null && !node.isBlank() && pluginManager.getPermission(node) == null) {
            Permission permission = new Permission(node, "Allows claiming the '" + kit.getName() + "' kit.", PermissionDefault.OP);
            pluginManager.addPermission(permission);
            this.registeredKitPermissions.add(node);
         }
      }
   }

   private void unregisterKitPermissions() {
      PluginManager pluginManager = this.plugin.getServer().getPluginManager();

      for (String node : this.registeredKitPermissions) {
         pluginManager.removePermission(node);
      }

      this.registeredKitPermissions.clear();
   }

   private void ensureResource(String relativePath) {
      File file = new File(this.plugin.getDataFolder(), ConfigPaths.map(relativePath));
      if (!file.exists()) {
         this.plugin.saveResource(ConfigPaths.map(relativePath), false);
      }
   }

   private void setExecutor(String name, KitCommand executor) {
      PluginCommand command = this.plugin.getCommand(name);
      if (command == null) {
         this.plugin.getLogger().warning("Kits command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         command.setTabCompleter(executor);
      }
   }

   @Override
   public void disable() {
      if (this.menuListener != null) {
         HandlerList.unregisterAll(this.menuListener);
      }

      if (this.playerListener != null) {
         HandlerList.unregisterAll(this.playerListener);
      }

      if (this.deliveryQueueService != null) {
         this.deliveryQueueService.shutdown();
      }

      if (this.storage != null) {
         this.storage.disconnect();
      }

      this.unregisterKitPermissions();
   }

   @Override
   public void reload() {
      this.disable();
      this.enable();
   }

   public static boolean bypassesCooldown(Player player) {
      return player.isOp() || player.hasPermission("darkcore.kits.cooldown.bypass");
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public KitConfig getConfig() {
      return this.config;
   }

   public KitMessages getMessages() {
      return this.messages;
   }

   public KitRegistry getRegistry() {
      return this.registry;
   }

   public KitStorage getStorage() {
      return this.storage;
   }

   public KitClaimService getClaimService() {
      return this.claimService;
   }

   public DeliveryQueueService getDeliveryQueueService() {
      return this.deliveryQueueService;
   }

   public KitMainMenuGui getMainMenuGui() {
      return this.mainMenuGui;
   }

   public KitPreviewGui getPreviewGui() {
      return this.previewGui;
   }

   public KitEditorGui getEditorGui() {
      return this.editorGui;
   }
}
