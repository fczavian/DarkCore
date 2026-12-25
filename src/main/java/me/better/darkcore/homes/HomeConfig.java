package me.better.darkcore.homes;

import java.io.File;
import me.better.darkcore.homes.util.HomeSoundSpec;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.plugin.java.JavaPlugin;

public class HomeConfig {
   public static final int SLOTS_PER_PAGE = 7;
   private final JavaPlugin plugin;
   private final ModuleConfig config;

   public HomeConfig(JavaPlugin plugin, ModuleConfig config) {
      this.plugin = plugin;
      this.config = config;
   }

   public int getTeleportCountdown() {
      return Math.max(0, this.config.yaml().getInt("home-teleport-countdown", 5));
   }

   public String getTeleportMessageType() {
      return this.config.yaml().getString("home-teleport-message-type", "ACTIONBAR");
   }

   public HomeSoundSpec getSound(String key) {
      return HomeSoundSpec.of(this.config.yaml().getConfigurationSection("home-sounds." + key));
   }

   public int getMaxPages() {
      File file = new File(this.plugin.getDataFolder(), ConfigPaths.map("homes/menus/home.yml"));
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      return Math.max(1, yaml.getInt("max-pages", 2));
   }

   public int getDefaultMaxHomes() {
      return Math.max(0, this.config.yaml().getInt("default-max-homes", 1));
   }

   public int getMaxHomes(Player player) {
      int limit = this.getDefaultMaxHomes();

      for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
         String node = info.getPermission();
         if (info.getValue() && node.toLowerCase().startsWith("darkcore.homes.limit.")) {
            String suffix = node.substring("darkcore.homes.limit.".length());

            try {
               int value = Integer.parseInt(suffix);
               if (value > limit) {
                  limit = value;
               }
            } catch (NumberFormatException var8) {
            }
         }
      }

      int hardCap = this.getMaxPages() * 7;
      return Math.min(limit, hardCap);
   }

   public void reload() {
      this.config.reload();
   }
}
