package me.better.darkcore.chats.command;

import java.util.Map;
import me.better.darkcore.chats.ChatsModule;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class MuteChatCommand implements CommandExecutor {
   private final ChatsModule module;

   public MuteChatCommand(ChatsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("darkcore.chats.mutechat")) {
         sender.sendMessage(this.module.message("mutechat.no-permission"));
         return true;
      } else {
         boolean nowMuted = !this.module.isChatMuted();
         this.module.setChatMuted(nowMuted);
         String name = sender instanceof Player player ? player.getName() : "Console";
         String messageKey = nowMuted ? "mutechat.muted" : "mutechat.unmuted";
         Bukkit.broadcastMessage(this.module.message(messageKey, Map.of("{player}", name)));
         return true;
      }
   }
}
