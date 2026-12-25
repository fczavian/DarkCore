package me.better.darkcore.coinflip;

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.coinflip.command.CoinflipCommand;
import me.better.darkcore.coinflip.gui.CoinflipAnimationGui;
import me.better.darkcore.coinflip.gui.CoinflipMenuGui;
import me.better.darkcore.coinflip.listener.CoinflipGuiListener;
import me.better.darkcore.coinflip.storage.CoinflipStatsStorage;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ModuleConfig;
import me.better.darkcore.util.DarkFixes;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class CoinflipModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private CoinflipConfig config;
   private CoinflipMessages messages;
   private CoinflipService service;
   private CoinflipStatsStorage stats;
   private CoinflipMenuGui menuGui;
   private CoinflipAnimationGui animationGui;
   private CoinflipGuiListener guiListener;
   private final Map<UUID, Long> menuCooldown = Collections.synchronizedMap(new HashMap<>());

   public CoinflipModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "coinflip";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "coinflip/config.yml");
      this.config = new CoinflipConfig(this.configFile);
      this.messages = new CoinflipMessages(this.configFile);
      this.ensureResource("coinflip/coinflip-menu.yml");
      this.ensureResource("coinflip/coinflip-animation.yml");
      this.stats = new CoinflipStatsStorage(this.plugin);
      this.stats.load();
      this.service = new CoinflipService(this);
      this.menuGui = new CoinflipMenuGui(this);
      this.animationGui = new CoinflipAnimationGui(this);
      this.guiListener = new CoinflipGuiListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.guiListener, this.plugin);
      PluginCommand command = this.plugin.getCommand("coinflip");
      if (command != null) {
         CoinflipCommand executor = new CoinflipCommand(this);
         command.setExecutor(executor);
         command.setTabCompleter(executor);
      }

      DarkFixes.recover(this.plugin, "coinflip");
   }

   private void ensureResource(String relativePath) {
      File file = new File(this.plugin.getDataFolder(), ConfigPaths.map(relativePath));
      if (!file.exists()) {
         this.plugin.saveResource(ConfigPaths.map(relativePath), false);
      }
   }

   @Override
   public void disable() {
      if (this.service != null) {
         this.service.refundAllAndClear();
      }

      if (this.guiListener != null) {
         HandlerList.unregisterAll(this.guiListener);
      }

      if (this.stats != null) {
         this.stats.shutdown();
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

   public CoinflipConfig getConfig() {
      return this.config;
   }

   public CoinflipMessages getMessages() {
      return this.messages;
   }

   public CoinflipService getService() {
      return this.service;
   }

   public CoinflipStatsStorage getStats() {
      return this.stats;
   }

   public CoinflipMenuGui getMenuGui() {
      return this.menuGui;
   }

   public CoinflipAnimationGui getAnimationGui() {
      return this.animationGui;
   }

   public boolean tryMenuCooldown(Player player) {
      long cooldownMs = this.config.getMenuOpenCooldownMs();
      if (cooldownMs <= 0L) {
         return true;
      } else {
         long now = System.currentTimeMillis();
         Long last = this.menuCooldown.get(player.getUniqueId());
         if (last != null && now - last < cooldownMs) {
            return false;
         } else {
            this.menuCooldown.put(player.getUniqueId(), now);
            return true;
         }
      }
   }
}
