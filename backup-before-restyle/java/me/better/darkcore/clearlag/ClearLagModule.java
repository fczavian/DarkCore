package me.better.darkcore.clearlag;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class ClearLagModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig config;
   private ClearLagTask task;
   private ScheduledTask scheduledTask;
   private ClearLagCommand command;

   public ClearLagModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "clearlag";
   }

   @Override
   public void enable() {
      this.config = new ModuleConfig(this.plugin, "clearlag/config.yml");
      this.task = new ClearLagTask(this);
      this.scheduledTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this.plugin, tick -> this.task.run(), 20L, 20L);
      this.command = new ClearLagCommand(this);
      if (this.plugin.getCommand("clearlag") != null) {
         this.plugin.getCommand("clearlag").setExecutor(this.command);
         this.plugin.getCommand("clearlag").setTabCompleter(this.command);
      }
   }

   @Override
   public void disable() {
      if (this.task != null) {
         this.task.stop();
      }

      if (this.scheduledTask != null) {
         this.scheduledTask.cancel();
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.config.reload();
      this.task = new ClearLagTask(this);
      this.scheduledTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this.plugin, tick -> this.task.run(), 20L, 20L);
   }

   public ClearLagTask getTask() {
      return this.task;
   }

   public String color(String key) {
      return ColorUtil.color(this.getPrefix() + this.config.yaml().getString(key, ""));
   }

   public String getPrefix() {
      return this.config.yaml().getString("prefix", "");
   }

   public int getClearIntervalSeconds() {
      return this.config.yaml().getInt("clear-interval", 300);
   }

   public List<Integer> getWarningSeconds() {
      return this.config.yaml().getIntegerList("warnings");
   }

   public boolean isActionbarCountdownEnabled() {
      return this.config.yaml().getBoolean("actionbar-countdown", true);
   }

   public String getActionbarMessage() {
      return this.config.yaml().getString("actionbar-message", "");
   }

   public String getWarningMessage() {
      return this.config.yaml().getString("warning", "");
   }

   public String getClearedMessage() {
      return ColorUtil.color(this.getPrefix() + this.config.yaml().getString("cleared", ""));
   }

   public String formatCountdown(String template, int seconds) {
      String plural = seconds == 1 ? "" : "s";
      return ColorUtil.color(template.replace("{time}", String.valueOf(seconds)).replace("{plural}", plural));
   }

   public Sound getWarningSound() {
      return this.parseSound(this.config.yaml().getString("warning-sound", ""));
   }

   public Sound getClearSound() {
      return this.parseSound(this.config.yaml().getString("clear-sound", ""));
   }

   private Sound parseSound(String name) {
      if (name != null && !name.isBlank()) {
         try {
            return Sound.valueOf(name.toUpperCase());
         } catch (IllegalArgumentException var3) {
            return null;
         }
      } else {
         return null;
      }
   }

   public boolean isRemoveEnabled(String key) {
      return this.config.yaml().getBoolean("remove." + key, true);
   }

   public Set<String> getBlacklistedWorlds() {
      return new HashSet<>(this.config.yaml().getStringList("worlds-blacklist"));
   }

   public boolean hasAdminPermission(CommandSender sender) {
      return sender.hasPermission("clearlag.admin");
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }
}
