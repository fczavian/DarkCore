package me.better.darkcore.chats;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import me.better.darkcore.chats.command.MsgCommand;
import me.better.darkcore.chats.command.MuteChatCommand;
import me.better.darkcore.chats.command.ReplyCommand;
import me.better.darkcore.chats.command.StaffChatCommand;
import me.better.darkcore.chats.command.ToggleChatCommand;
import me.better.darkcore.chats.command.ToggleMsgCommand;
import me.better.darkcore.chats.listener.ChatListener;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.command.CommandExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class ChatsModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private WordFilter wordFilter;
   private AntiAdFilter antiAdFilter;
   private ChatCooldown cooldown;
   private PapiPrefetchCache papiCache;
   private MsgManager msgManager;
   private ChatListener chatListener;
   private ChatPreviews previews;
   private final Set<UUID> staffChatMode = new HashSet<>();
   private final Set<UUID> chatHidden = new HashSet<>();
   private boolean chatMuted = false;

   public ChatsModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "chats";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "chats/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "chats/messages.yml");
      this.wordFilter = new WordFilter(this.configFile.yaml().getStringList("word-filter.blocked"));
      this.antiAdFilter = new AntiAdFilter(
         this.configFile.yaml().getBoolean("anti-ad.enabled", true),
         this.configFile.yaml().getBoolean("anti-ad.block-discord", true),
         this.configFile.yaml().getBoolean("anti-ad.block-websites", true),
         this.configFile.yaml().getBoolean("anti-ad.block-ips", true),
         this.configFile.yaml().getStringList("anti-ad.whitelist")
      );
      this.cooldown = new ChatCooldown();
      this.cooldown
         .configure(
            this.configFile.yaml().getBoolean("cooldown.enabled", true),
            this.configFile.yaml().getLong("cooldown.time", 3L),
            this.configFile.yaml().getBoolean("flood-detection.enabled", true),
            this.configFile.yaml().getInt("flood-detection.max-messages", 5),
            this.configFile.yaml().getLong("flood-detection.window-ms", 4000L)
         );
      this.papiCache = new PapiPrefetchCache(this.plugin);
      this.papiCache
         .start(
            List.of(
               this.configFile.yaml().getString("chat-format.default.message", ""),
               this.configFile.yaml().getString("chat-format.staffchat.message", ""),
               this.configFile.yaml().getString("chat-format.msg.message", "")
            ),
            this.configFile.yaml().getBoolean("papi-prefetch.enabled", true),
            this.configFile.yaml().getLong("papi-prefetch.refresh-interval-ticks", 100L),
            this.configFile.yaml().getInt("papi-prefetch.max-players-per-run", 20)
         );
      this.msgManager = new MsgManager(this.plugin);
      this.msgManager.load();
      previews = new ChatPreviews(this);
      registerCommand("chatpreview", previews);
      this.chatListener = new ChatListener(this, previews);
      this.plugin.getServer().getPluginManager().registerEvents(this.chatListener, this.plugin);
      this.registerCommand("msg", new MsgCommand(this));
      this.registerCommand("reply", new ReplyCommand(this));
      this.registerCommand("togglemsg", new ToggleMsgCommand(this));
      this.registerCommand("togglechat", new ToggleChatCommand(this));
      this.registerCommand("staffchat", new StaffChatCommand(this));
      this.registerCommand("mutechat", new MuteChatCommand(this));
   }

   private void registerCommand(String name, CommandExecutor executor) {
      if (this.plugin.getCommand(name) != null) {
         this.plugin.getCommand(name).setExecutor(executor);
      }
   }

   @Override
   public void disable() {
      if (previews != null) previews.stop();
      if (this.chatListener != null) {
         HandlerList.unregisterAll(this.chatListener);
      }

      if (this.papiCache != null) {
         this.papiCache.stop();
      }

      this.staffChatMode.clear();
      this.chatHidden.clear();
      this.chatMuted = false;
   }

   @Override
   public void reload() {
      this.disable();
      this.configFile.reload();
      this.messagesFile.reload();
      this.enable();
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public YamlConfiguration config() {
      return this.configFile.yaml();
   }

   public WordFilter getWordFilter() {
      return this.wordFilter;
   }

   public AntiAdFilter getAntiAdFilter() {
      return this.antiAdFilter;
   }

   public ChatCooldown getCooldown() {
      return this.cooldown;
   }

   public PapiPrefetchCache getPapiCache() {
      return this.papiCache;
   }

   public MsgManager getMsgManager() {
      return this.msgManager;
   }

   public String message(String key) {
      return this.message(key, Map.of());
   }

   public String toggleMessage(String section, boolean on) {
      String[] keys = on
         ? new String[]{section + ".on", section + ".true", section + ".enabled"}
         : new String[]{section + ".off", section + ".false", section + ".disabled"};

      for (String key : keys) {
         String text = this.messagesFile.yaml().getString(key);
         if (text != null && !text.isBlank()) {
            return this.message(key);
         }
      }

      return ColorUtil.color(
         this.messagesFile.yaml().getString("prefix", "")
            + " &f"
            + (section.equals("togglemsg") ? "Private messages " : "Public chat ")
            + (on ? "&aenabled" : "&cdisabled")
            + "&f."
      );
   }

   public String message(String key, Map<String, String> placeholders) {
      String result = this.messagesFile.yaml().getString("prefix", "") + " " + this.messagesFile.yaml().getString(key, "");

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public boolean bypassesCooldown(Player player) {
      return player.hasPermission(this.configFile.yaml().getString("cooldown.bypass-permission", "darkcore.chats.cooldown.bypass"));
   }

   public boolean isStaffChatMode(UUID player) {
      return this.staffChatMode.contains(player);
   }

   public boolean toggleStaffChatMode(UUID player) {
      if (this.staffChatMode.contains(player)) {
         this.staffChatMode.remove(player);
         return false;
      } else {
         this.staffChatMode.add(player);
         return true;
      }
   }

   public boolean isChatHidden(UUID player) {
      return this.chatHidden.contains(player);
   }

   public boolean toggleChatHidden(UUID player) {
      if (this.chatHidden.contains(player)) {
         this.chatHidden.remove(player);
         return false;
      } else {
         this.chatHidden.add(player);
         return true;
      }
   }

   public boolean isChatMuted() {
      return this.chatMuted;
   }

   public void setChatMuted(boolean muted) {
      this.chatMuted = muted;
   }
}
