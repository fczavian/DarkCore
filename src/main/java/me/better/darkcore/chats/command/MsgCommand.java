package me.better.darkcore.chats.command;

import java.util.Arrays;
import java.util.Map;
import me.better.darkcore.chats.ChatsModule;
import me.better.darkcore.util.ColorUtil;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class MsgCommand implements CommandExecutor {
   private final ChatsModule module;

   public MsgCommand(ChatsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (args.length < 2) {
            player.sendMessage(this.module.message("msg.no-target"));
            return true;
         } else {
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
               player.sendMessage(this.module.message("msg.player-not-found", Map.of("{player}", args[0])));
               return true;
            } else if (target.equals(player)) {
               player.sendMessage(this.module.message("msg.self-msg"));
               return true;
            } else if (this.module.getMsgManager().isToggledOff(target.getUniqueId()) && !player.hasPermission("darkcore.chats.msg.bypass")) {
               player.sendMessage(this.module.message("msg.msg-toggled", Map.of("{player}", target.getName())));
               return true;
            } else {
               long cooldownMs = this.module.config().getLong("msg.cooldown-ms", 500L);
               if (!player.hasPermission("darkcore.chats.msg.cooldown.bypass")) {
                  long remaining = this.module.getMsgManager().checkCooldown(player.getUniqueId(), cooldownMs);
                  if (remaining > 0L) {
                     player.sendMessage(this.module.message("msg.pm-cooldown", Map.of("{remaining}", String.valueOf((remaining + 999L) / 1000L))));
                     return true;
                  }
               }

               this.module.getMsgManager().recordSend(player.getUniqueId());
               String content = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
               this.send(player, target, content);
               this.module.getMsgManager().recordConversation(player, target);
               this.module.getMsgManager().recordConversation(target, player);
               return true;
            }
         }
      } else {
         sender.sendMessage(this.module.message("general.players-only"));
         return true;
      }
   }

   private void send(Player from, Player to, String content) {
      String template = this.module.config().getString("chat-format.msg.message", "&b&lMSG &7- &f{message}");
      template = this.module.getPapiCache().apply(from, template).replace("{receiver}", to.getName()).replace("{message}", content);
      String formatted = ColorUtil.color(template);
      TextComponent component = LegacyComponentSerializer.legacySection().deserialize(formatted);
      from.sendMessage(component);
      to.sendMessage(component);
      if (this.module.config().getBoolean("msg.sound.enabled", true)) {
         try {
            Sound sound = Sound.valueOf(this.module.config().getString("msg.sound.name", "BLOCK_NOTE_BLOCK_PLING").toUpperCase().replace('.', '_'));
            to.playSound(to.getLocation(), sound, 1.0F, 1.0F);
         } catch (IllegalArgumentException var8) {
         }
      }
   }
}
