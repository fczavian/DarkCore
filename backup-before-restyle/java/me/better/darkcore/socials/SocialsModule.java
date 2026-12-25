package me.better.darkcore.socials;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

public class SocialsModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig config;
   private final Map<String, SocialsCommand> commands = Collections.synchronizedMap(new HashMap<>());
   private final Map<String, Long> lastUse = Collections.synchronizedMap(new HashMap<>());
   private final Map<String, Long> lastNotify = Collections.synchronizedMap(new HashMap<>());

   public SocialsModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "socials";
   }

   @Override
   public void enable() {
      this.config = new ModuleConfig(this.plugin, "socials/config.yml");

      // Every top-level section with a 'command' is a social (discord, store, ip ...).
      // The command itself must also be listed in plugin.yml.
      for (String key : this.config.yaml().getKeys(false)) {
         ConfigurationSection section = this.config.yaml().getConfigurationSection(key);
         if (section != null && section.isString("command")) {
            SocialsCommand executor = new SocialsCommand(this, key);
            this.commands.put(key, executor);
            String commandLabel = section.getString("command", key);
            if (this.plugin.getCommand(commandLabel) != null) {
               this.plugin.getCommand(commandLabel).setExecutor(executor);
            } else {
               this.plugin.getLogger().warning("Social command /" + commandLabel + " is not in plugin.yml, so it can't be used.");
            }
         }
      }
   }

   @Override
   public void disable() {
      this.commands.clear();
   }

   @Override
   public void reload() {
      this.config.reload();
   }

   public ConfigurationSection getSection(String key) {
      return this.config.yaml().getConfigurationSection(key);
   }

   public String getConsoleOnlyMessage() {
      return ColorUtil.color(this.config.yaml().getString("console-only-players", ""));
   }

   public long getNotifyIntervalMs() {
      return this.config.yaml().getLong("cooldown-notify-interval-ms", 6000L);
   }

   public synchronized long checkCooldown(UUID player, String section, int cooldownSeconds) {
      String key = player + ":" + section;
      long now = System.currentTimeMillis();
      Long last = this.lastUse.get(key);
      if (last == null) {
         this.lastUse.put(key, now);
         return 0L;
      } else {
         long elapsed = now - last;
         long cooldownMs = cooldownSeconds * 1000L;
         if (elapsed >= cooldownMs) {
            this.lastUse.put(key, now);
            return 0L;
         } else {
            return (cooldownMs - elapsed + 999L) / 1000L;
         }
      }
   }

   public synchronized boolean shouldNotifyCooldown(UUID player, String section) {
      String key = player + ":" + section;
      long now = System.currentTimeMillis();
      Long last = this.lastNotify.get(key);
      if (last != null && now - last < this.getNotifyIntervalMs()) {
         return false;
      } else {
         this.lastNotify.put(key, now);
         return true;
      }
   }
}
