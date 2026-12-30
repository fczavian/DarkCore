package me.better.darkcore.chats.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import me.better.darkcore.DarkCore;
import me.better.darkcore.chats.ChatsModule;
import me.better.darkcore.chats.ChatPreviews;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.cosmetics.chatcolor.ChatColorModule;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.util.ColorUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public class ChatListener implements Listener {
   private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
   private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
   private final ChatsModule module;

   private final ChatPreviews previews;

   public ChatListener(ChatsModule module, ChatPreviews previews) {
      this.previews = previews;
      this.module = module;
   }

   @EventHandler
   public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
      previews.revoke(event.getPlayer().getUniqueId());
   }

   @EventHandler(
      ignoreCancelled = true, priority = EventPriority.LOW
   )
   public void onChat(AsyncChatEvent event) {
      Player player = event.getPlayer();
      String raw = PLAIN.serialize(event.message());
      String staffPrefix = this.module.config().getString("staffchat.prefix", "!");
      boolean staffChatEnabled = this.module.config().getBoolean("staffchat.enabled", true);
      boolean explicitStaffChat = staffChatEnabled && !staffPrefix.isEmpty() && raw.startsWith(staffPrefix);
      boolean toggledStaffChat = staffChatEnabled && this.module.isStaffChatMode(player.getUniqueId());
      if (!explicitStaffChat && !toggledStaffChat) {
         event.setCancelled(true);
         String muteBlock = this.essentialsMuteBlock(player);
         if (muteBlock != null) {
            player.sendMessage(muteBlock);
         } else if (this.module.isChatMuted() && !player.hasPermission("darkcore.chats.mutechat.bypass")) {
            player.sendMessage(this.module.message("mutechat.blocked"));
         } else {
            boolean bypass = this.module.bypassesCooldown(player);
            if (!bypass) {
               long remaining = this.module.getCooldown().checkCooldown(player.getUniqueId());
               if (remaining > 0L) {
                  player.sendMessage(this.module.message("cooldown.blocked", Map.of("{remaining}", String.valueOf(remaining))));
                  return;
               }

               if (this.module.getCooldown().isFlooding(player.getUniqueId())) {
                  player.sendMessage(this.module.message("flood-detection.blocked"));
                  return;
               }
            }

            if (this.module.config().getBoolean("word-filter.enabled", true) && this.module.getWordFilter().isBlocked(raw)) {
               player.sendMessage(this.module.message("filter.blocked"));
            } else if (this.module.getAntiAdFilter().isBlocked(raw)) {
               player.sendMessage(this.module.message("anti-ad.blocked"));
            } else {
               this.module.getCooldown().recordMessage(player.getUniqueId());
               if (ChatPreviews.contains(raw)) {
                  FoliaTasks.entity(module.getPlugin(), player, () ->
                     broadcast(previews.render(player, raw, marked -> format(player, marked))));
               } else broadcast(format(player, raw));
            }
         }
      } else {
         event.setCancelled(true);
         String permission = this.module.config().getString("staffchat.permission", "darkcore.chats.staffchat");
         if (!player.hasPermission(permission)) {
            player.sendMessage(this.module.message("staffchat.no-permission"));
         } else {
            String content = explicitStaffChat ? raw.substring(staffPrefix.length()).trim() : raw;
            if (!content.isBlank()) {
               this.broadcastStaffChat(player, content, permission);
            }
         }
      }
   }

   private Component format(Player player, String raw) {
      String processed = applyChatColor(player, applyMentions(player, raw));
      String template = module.config().getString("chat-format.default.message", "{player}: {message}");
      template = module.getPapiCache().apply(player, template);
      String formatted = template.replace("{player}", player.getDisplayName()).replace("{message}", processed);
      return LEGACY.deserialize(ColorUtil.color(formatted));
   }

   private void broadcast(Component component) {
      for (Player viewer : Bukkit.getOnlinePlayers()) {
         if (!module.isChatHidden(viewer.getUniqueId())) viewer.sendMessage(component);
      }
      Bukkit.getConsoleSender().sendMessage(component);
   }

   private void broadcastStaffChat(Player sender, String content, String permission) {
      String template = this.module.config().getString("chat-format.staffchat.message", "&#25c8fa&lSTAFF {player} - {message}");
      template = this.module.getPapiCache().apply(sender, template);
      String formatted = template.replace("{player}", sender.getName()).replace("{message}", content);
      Component component = LEGACY.deserialize(ColorUtil.color(formatted));

      for (Player viewer : Bukkit.getOnlinePlayers()) {
         if (viewer.hasPermission(permission)) {
            viewer.sendMessage(component);
         }
      }

      Bukkit.getConsoleSender().sendMessage(component);
   }

   private String essentialsMuteBlock(Player sender) {
      return this.module.getPlugin() instanceof DarkCore core
         ? core.getModuleManager()
            .get("essentials")
            .filter(EssentialsModule.class::isInstance)
            .map(EssentialsModule.class::cast)
            .map(essentials -> essentials.getModerationService().getMuteBlockMessage(sender.getUniqueId()))
            .orElse(null)
         : null;
   }

   private String applyChatColor(Player sender, String message) {
      return this.module.getPlugin() instanceof DarkCore core
         ? core.getModuleManager()
            .get("chatcolor")
            .filter(ChatColorModule.class::isInstance)
            .map(ChatColorModule.class::cast)
            .map(chatColor -> chatColor.applyColor(sender.getUniqueId(), message))
            .orElse(message)
         : message;
   }

   private String applyMentions(Player sender, String message) {
      if (!this.module.config().getBoolean("mentions.enabled", false)) {
         return message;
      } else {
         String mentionPrefix = this.module.config().getString("mentions.prefix", "&b@%p%&r");
         int maxPerMessage = this.module.config().getInt("mentions.max-per-message", 5);
         boolean soundEnabled = this.module.config().getBoolean("mentions.sound.enabled", false);
         Sound sound = this.parseSound(this.module.config().getString("mentions.sound.name", ""));
         StringBuilder result = new StringBuilder(message.length());
         int mentioned = 0;
         int wordStart = 0;

         for (int i = 0; i <= message.length(); i++) {
            if (i == message.length() || message.charAt(i) == ' ') {
               if (i > wordStart) {
                  String word = message.substring(wordStart, i);
                  if (result.length() > 0) {
                     result.append(' ');
                  }

                  if (mentioned < maxPerMessage && word.length() > 1 && word.charAt(0) == '@') {
                     String name = word.substring(1);
                     Player target = Bukkit.getPlayerExact(name);
                     if (target != null && !target.equals(sender)) {
                        result.append(ColorUtil.color(mentionPrefix.replace("%p%", target.getName())));
                        mentioned++;
                        if (soundEnabled && sound != null) {
                           target.playSound(target.getLocation(), sound, 1.0F, 1.0F);
                        }

                        wordStart = i + 1;
                        continue;
                     }
                  }

                  result.append(word);
               }

               wordStart = i + 1;
            }
         }

         return result.toString();
      }
   }

   private Sound parseSound(String name) {
      if (name != null && !name.isBlank()) {
         try {
            return Sound.valueOf(name.toUpperCase().replace('.', '_'));
         } catch (IllegalArgumentException var3) {
            return null;
         }
      } else {
         return null;
      }
   }
}
