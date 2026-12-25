package me.better.darkcore.cosmetics.chatcolor;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import me.better.darkcore.cosmetics.CosmeticStorage;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.GradientUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class ChatColorModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private ModuleConfig guiFile;
   private CosmeticStorage storage;
   private ChatColorCommand command;
   private ChatColorGuiListener guiListener;
   private final Map<UUID, Long> lastChange = Collections.synchronizedMap(new HashMap<>());

   public ChatColorModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "chatcolor";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "chatcolor/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "chatcolor/messages.yml");
      this.guiFile = new ModuleConfig(this.plugin, "chatcolor/gui.yml");
      this.storage = new CosmeticStorage(this.plugin, "database/cosmetics/chatcolor/data.yml", "chatcolors");
      this.command = new ChatColorCommand(this);
      if (this.plugin.getCommand("chatcolor") != null) {
         this.plugin.getCommand("chatcolor").setExecutor(this.command);
      }

      this.guiListener = new ChatColorGuiListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.guiListener, this.plugin);
   }

   @Override
   public void disable() {
      if (this.guiListener != null) {
         HandlerList.unregisterAll(this.guiListener);
      }

      if (this.storage != null) {
         this.storage.shutdown();
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.configFile.reload();
      this.messagesFile.reload();
      this.guiFile.reload();
      this.enable();
   }

   public YamlConfiguration config() {
      return this.configFile.yaml();
   }

   public YamlConfiguration gui() {
      return this.guiFile.yaml();
   }

   public String message(String key) {
      String prefix = this.messagesFile.yaml().getString("prefix", "");
      return ColorUtil.color(this.messagesFile.yaml().getString(key, "").replace("%prefix%", prefix));
   }

   public CosmeticStorage getStorage() {
      return this.storage;
   }

   public ChatColorGuiListener getGuiListener() {
      return this.guiListener;
   }

   public ConfigurationSection getColorDefinition(String key) {
      return this.configFile.yaml().getConfigurationSection("chatcolors." + key);
   }

   public Optional<String> getEquippedKey(UUID player) {
      return Optional.ofNullable(this.storage.get(player));
   }

   public void equip(UUID player, String key) {
      this.storage.set(player, key);
   }

   public void clear(UUID player) {
      this.storage.set(player, null);
   }

   public int getCooldownSeconds() {
      return this.configFile.yaml().getInt("change-cooldown-seconds", 0);
   }

   public long checkCooldown(UUID player) {
      int cooldown = this.getCooldownSeconds();
      if (cooldown <= 0) {
         return 0L;
      } else {
         long now = System.currentTimeMillis();
         Long last = this.lastChange.get(player);
         return last != null && now - last < cooldown * 1000L ? (cooldown * 1000L - (now - last) + 999L) / 1000L : 0L;
      }
   }

   public void recordChange(UUID player) {
      this.lastChange.put(player, System.currentTimeMillis());
   }

   public String applyColor(UUID player, String plainMessage) {
      String key = this.getEquippedKey(player).orElse(null);
      if (key == null) {
         return plainMessage;
      } else {
         ConfigurationSection def = this.getColorDefinition(key);
         if (def == null) {
            return plainMessage;
         } else {
            String permission = def.getString("permission", "");
            Player online = Bukkit.getPlayer(player);
            if (permission.isEmpty() || online != null && online.hasPermission(permission)) {
               if (def.isConfigurationSection("gradient")) {
                  String start = def.getString("gradient.start");
                  String end = def.getString("gradient.end");
                  return GradientUtil.apply(plainMessage, start, end);
               } else {
                  String color = def.getString("color", "");
                  return color + plainMessage;
               }
            } else {
               return plainMessage;
            }
         }
      }
   }
}
