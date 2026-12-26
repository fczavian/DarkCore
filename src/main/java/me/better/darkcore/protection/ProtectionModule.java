package me.better.darkcore.protection;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.protection.service.ZoneAlertService;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public class ProtectionModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig config;
   private File uniqueJoinsFile;
   private YamlConfiguration uniqueJoinsYaml;
   private final List<Listener> listeners = new ArrayList<>();
   private ZoneAlertService zoneAlertService;

   public ProtectionModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "protection";
   }

   @Override
   public void enable() {
      this.config = new ModuleConfig(this.plugin, "protection/config.yml");
      LandAccess.configure(this);
      this.plugin.getLogger().info(ClaimDiagnostics.summary());
      this.register(new StorageProtectionListener(this));
      this.loadUniqueJoins();
      this.register(new CreativeProtectionListener(this));
      this.register(new WeaponRegionListener(this));
      this.register(new FirstJoinListener(this));
      this.zoneAlertService = new ZoneAlertService(this);
      this.register(this.zoneAlertService);
      this.zoneAlertService.start();
   }

   private void register(Listener listener) {
      this.listeners.add(listener);
      this.plugin.getServer().getPluginManager().registerEvents(listener, this.plugin);
   }

   @Override
   public void disable() {
      if (this.zoneAlertService != null) {
         this.zoneAlertService.stop();
         this.zoneAlertService = null;
      }

      for (Listener listener : this.listeners) {
         HandlerList.unregisterAll(listener);
      }

      this.listeners.clear();
   }

   @Override
   public void reload() {
      this.disable();
      this.config.reload();
      this.enable();
   }

   private void loadUniqueJoins() {
      this.uniqueJoinsFile = new File(this.plugin.getDataFolder(), "database/protection/uniquejoins.yml");
      if (!this.uniqueJoinsFile.getParentFile().exists()) {
         this.uniqueJoinsFile.getParentFile().mkdirs();
      }

      this.uniqueJoinsYaml = YamlConfiguration.loadConfiguration(this.uniqueJoinsFile);
   }

   public int incrementAndGetUniqueJoins() {
      int count = this.uniqueJoinsYaml.getInt("count", 0) + 1;
      this.uniqueJoinsYaml.set("count", count);

      try {
         this.uniqueJoinsYaml.save(this.uniqueJoinsFile);
      } catch (IOException var3) {
         this.plugin.getLogger().warning("Failed to save unique join count: " + var3.getMessage());
      }

      return count;
   }

   public void setUniqueJoins(int count) {
      this.uniqueJoinsYaml.set("count", count);

      try {
         this.uniqueJoinsYaml.save(this.uniqueJoinsFile);
      } catch (IOException var3) {
         this.plugin.getLogger().warning("Failed to save unique join count: " + var3.getMessage());
      }
   }

   public String message(String key) {
      return ColorUtil.color(this.config.yaml().getString("messages." + key, ""));
   }

   public YamlConfiguration yaml() {
      return this.config.yaml();
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }
}
