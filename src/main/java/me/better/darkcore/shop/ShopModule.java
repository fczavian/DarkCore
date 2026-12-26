package me.better.darkcore.shop;

import java.io.File;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.shop.command.ShopCommand;
import me.better.darkcore.shop.gui.ShopCategoryGui;
import me.better.darkcore.shop.gui.ShopConfirmGui;
import me.better.darkcore.shop.gui.ShopMainMenuGui;
import me.better.darkcore.shop.gui.ShopSellGui;
import me.better.darkcore.shop.listener.ShopGuiListener;
import me.better.darkcore.shop.listener.ShopSellGuiListener;
import me.better.darkcore.shop.service.ShopPurchaseService;
import me.better.darkcore.shop.service.ShopSellService;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class ShopModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private ShopConfig config;
   private ShopMessages messages;
   private ShopRegistry registry;
   private ShopPurchaseService purchaseService;
   private ShopSellService sellService;
   private ShopMainMenuGui mainMenuGui;
   private ShopCategoryGui categoryGui;
   private ShopConfirmGui confirmGui;
   private ShopSellGui sellGui;
   private ShopGuiListener guiListener;
   private ShopSellGuiListener sellGuiListener;

   public ShopModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "shop";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "shop/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "shop/messages.yml");
      this.config = new ShopConfig(this.configFile);
      this.messages = new ShopMessages(this.messagesFile);
      this.ensureResource("shop/main.yml");

      for (String shopId : new String[]{"blocks", "enchants", "farm", "food", "potions", "redstone", "spawner", "ores"}) {
         this.ensureResource("shop/shops/" + shopId + ".yml");
      }

      this.registry = new ShopRegistry(this.plugin);
      this.registry.load();
      this.purchaseService = new ShopPurchaseService(this);
      this.sellService = new ShopSellService(this);
      this.mainMenuGui = new ShopMainMenuGui(this);
      this.categoryGui = new ShopCategoryGui(this);
      this.confirmGui = new ShopConfirmGui(this);
      this.sellGui = new ShopSellGui(this);
      this.guiListener = new ShopGuiListener(this);
      this.sellGuiListener = new ShopSellGuiListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.guiListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.sellGuiListener, this.plugin);
      ShopCommand shopCommand = new ShopCommand(this);
      this.setExecutor("shop", shopCommand);
      this.setExecutor("sellgui", shopCommand);
      this.setExecutor("sellall", shopCommand);
      this.setExecutor("sellhand", shopCommand);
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
         this.plugin.getLogger().warning("Shop command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
         }
      }
   }

   @Override
   public void disable() {
      for (Player player : this.plugin.getServer().getOnlinePlayers()) {
         if (player.getOpenInventory().getTopInventory().getHolder() instanceof ShopSellGui.Holder) {
            player.closeInventory();
         }
      }

      if (this.guiListener != null) {
         HandlerList.unregisterAll(this.guiListener);
      }

      if (this.sellGuiListener != null) {
         HandlerList.unregisterAll(this.sellGuiListener);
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

   public ShopConfig getConfig() {
      return this.config;
   }

   public ShopMessages getMessages() {
      return this.messages;
   }

   public ShopRegistry getRegistry() {
      return this.registry;
   }

   public ShopPurchaseService getPurchaseService() {
      return this.purchaseService;
   }

   public ShopSellService getSellService() {
      return this.sellService;
   }

   public ShopMainMenuGui getMainMenuGui() {
      return this.mainMenuGui;
   }

   public ShopCategoryGui getCategoryGui() {
      return this.categoryGui;
   }

   public ShopConfirmGui getConfirmGui() {
      return this.confirmGui;
   }

   public ShopSellGui getSellGui() {
      return this.sellGui;
   }
}
