package me.better.darkcore.cosmetics.tag;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import me.better.darkcore.cosmetics.CosmeticStorage;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class TagModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private ModuleConfig guiFile;
   private CosmeticStorage storage;
   private TagCommand command;
   private TagGuiListener guiListener;

   public TagModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "tag";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "tag/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "tag/messages.yml");
      this.guiFile = new ModuleConfig(this.plugin, "tag/gui.yml");
      this.storage = new CosmeticStorage(this.plugin, "database/cosmetics/tag/data.yml", "tags");
      this.command = new TagCommand(this);
      if (this.plugin.getCommand("tag") != null) {
         this.plugin.getCommand("tag").setExecutor(this.command);
      }

      this.guiListener = new TagGuiListener(this);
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

   public TagGuiListener getGuiListener() {
      return this.guiListener;
   }

   public ConfigurationSection getTagDefinition(String key) {
      return this.configFile.yaml().getConfigurationSection("tags." + key);
   }

   public boolean equip(UUID player, String key) {
      this.storage.set(player, key);
      return true;
   }

   public void clear(UUID player) {
      this.storage.set(player, null);
   }

   public Optional<String> getEquippedKey(UUID player) {
      return Optional.ofNullable(this.storage.get(player));
   }

   public Optional<String> getEquippedDisplay(UUID player) {
      return this.getEquippedKey(player).map(this::getTagDefinition).filter(Objects::nonNull).map(section -> section.getString("displayname"));
   }

   public String getTabSuffix(UUID player) {
      Optional<String> display = this.getEquippedDisplay(player);
      if (display.isEmpty()) {
         return "";
      } else {
         String format = this.configFile.yaml().getString("tab-format", " &8[%tag%&8]");
         return format.replace("%tag%", display.get());
      }
   }
}
