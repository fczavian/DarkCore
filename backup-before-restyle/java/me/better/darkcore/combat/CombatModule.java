package me.better.darkcore.combat;

import me.better.darkcore.combat.command.CombatCommand;
import me.better.darkcore.combat.listener.CombatCommandBlockListener;
import me.better.darkcore.combat.listener.CombatDamageListener;
import me.better.darkcore.combat.listener.CombatEnderpearlListener;
import me.better.darkcore.combat.listener.CombatItemRestrictionListener;
import me.better.darkcore.combat.listener.CombatKnockbackListener;
import me.better.darkcore.combat.listener.CombatLogoutListener;
import me.better.darkcore.combat.listener.CombatMovementListener;
import me.better.darkcore.combat.listener.CombatTeleportListener;
import me.better.darkcore.combat.service.CombatCountdownService;
import me.better.darkcore.combat.service.CombatTagService;
import me.better.darkcore.combat.service.EnderpearlCooldownService;
import me.better.darkcore.combat.service.ItemRestrictionService;
import me.better.darkcore.combat.service.SafezoneBarrierService;
import me.better.darkcore.combat.service.SafezoneExitSweepService;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public class CombatModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private CombatConfig config;
   private CombatTagService tagService;
   private CombatCountdownService countdownService;
   private ItemRestrictionService itemRestrictionService;
   private EnderpearlCooldownService enderpearlCooldownService;
   private SafezoneBarrierService safezoneBarrierService;
   private SafezoneExitSweepService safezoneExitSweepService;
   private CombatDamageListener damageListener;
   private CombatCommandBlockListener commandBlockListener;
   private CombatMovementListener movementListener;
   private CombatItemRestrictionListener itemRestrictionListener;
   private CombatTeleportListener teleportListener;
   private CombatEnderpearlListener enderpearlListener;
   private CombatLogoutListener logoutListener;
   private CombatKnockbackListener knockbackListener;

   public CombatModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "combat";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "combat/config.yml");
      this.config = new CombatConfig(this.configFile);
      this.tagService = new CombatTagService();
      this.itemRestrictionService = new ItemRestrictionService(this.config);
      this.enderpearlCooldownService = new EnderpearlCooldownService();
      this.countdownService = new CombatCountdownService(this.plugin, this.config, this.tagService);
      this.countdownService.start();
      this.safezoneBarrierService = new SafezoneBarrierService(this.plugin, this.config, this.tagService);
      this.safezoneBarrierService.start();
      this.safezoneExitSweepService = new SafezoneExitSweepService(this.plugin, this.config, this.tagService);
      this.safezoneExitSweepService.start();
      this.registerListeners();
      this.setExecutor("combat", new CombatCommand(this));
   }

   private void registerListeners() {
      PluginManager pluginManager = this.plugin.getServer().getPluginManager();
      this.damageListener = new CombatDamageListener(this);
      pluginManager.registerEvent(EntityDamageEvent.class, this.damageListener, this.config.getCombatDamagePriority(), (listener, event) -> {
         if (event instanceof EntityDamageByEntityEvent damageEvent) {
            this.damageListener.onDamage(damageEvent);
         }
      }, this.plugin);
      this.commandBlockListener = new CombatCommandBlockListener(this);
      pluginManager.registerEvent(
         PlayerCommandPreprocessEvent.class,
         this.commandBlockListener,
         this.config.getCommandBlockingPriority(),
         (listener, event) -> this.commandBlockListener.onCommand((PlayerCommandPreprocessEvent)event),
         this.plugin
      );
      this.movementListener = new CombatMovementListener(this);
      pluginManager.registerEvent(
         PlayerMoveEvent.class,
         this.movementListener,
         this.config.getPlayerMovementPriority(),
         (listener, event) -> this.movementListener.onMove((PlayerMoveEvent)event),
         this.plugin
      );
      this.itemRestrictionListener = new CombatItemRestrictionListener(this);
      this.teleportListener = new CombatTeleportListener(this);
      this.enderpearlListener = new CombatEnderpearlListener(this);
      this.logoutListener = new CombatLogoutListener(this);
      this.knockbackListener = new CombatKnockbackListener(this);
      pluginManager.registerEvents(this.itemRestrictionListener, this.plugin);
      pluginManager.registerEvents(this.teleportListener, this.plugin);
      pluginManager.registerEvents(this.enderpearlListener, this.plugin);
      pluginManager.registerEvents(this.logoutListener, this.plugin);
      pluginManager.registerEvents(this.knockbackListener, this.plugin);
   }

   private void setExecutor(String name, CommandExecutor executor) {
      PluginCommand command = this.plugin.getCommand(name);
      if (command == null) {
         this.plugin.getLogger().warning("Combat command '" + name + "' is missing from plugin.yml!");
      } else {
         command.setExecutor(executor);
         if (executor instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
         }
      }
   }

   @Override
   public void disable() {
      if (this.damageListener != null) {
         HandlerList.unregisterAll(this.damageListener);
      }

      if (this.commandBlockListener != null) {
         HandlerList.unregisterAll(this.commandBlockListener);
      }

      if (this.movementListener != null) {
         HandlerList.unregisterAll(this.movementListener);
      }

      if (this.itemRestrictionListener != null) {
         HandlerList.unregisterAll(this.itemRestrictionListener);
      }

      if (this.teleportListener != null) {
         HandlerList.unregisterAll(this.teleportListener);
      }

      if (this.enderpearlListener != null) {
         HandlerList.unregisterAll(this.enderpearlListener);
      }

      if (this.logoutListener != null) {
         HandlerList.unregisterAll(this.logoutListener);
      }

      if (this.knockbackListener != null) {
         HandlerList.unregisterAll(this.knockbackListener);
      }

      if (this.countdownService != null) {
         this.countdownService.stop();
      }

      if (this.safezoneBarrierService != null) {
         this.safezoneBarrierService.stop();
      }

      if (this.safezoneExitSweepService != null) {
         this.safezoneExitSweepService.stop();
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

   public CombatConfig getConfig() {
      return this.config;
   }

   public CombatTagService getTagService() {
      return this.tagService;
   }

   public ItemRestrictionService getItemRestrictionService() {
      return this.itemRestrictionService;
   }

   public EnderpearlCooldownService getEnderpearlCooldownService() {
      return this.enderpearlCooldownService;
   }

   public SafezoneBarrierService getSafezoneBarrierService() {
      return this.safezoneBarrierService;
   }

   public SafezoneExitSweepService getSafezoneExitSweepService() {
      return this.safezoneExitSweepService;
   }
}
