package me.better.darkcore.chats.command;

import me.better.darkcore.chats.ChatsModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ToggleChatCommand implements CommandExecutor {
   private final ChatsModule module;

   public ToggleChatCommand(ChatsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         boolean nowHidden = this.module.toggleChatHidden(player.getUniqueId());
         player.sendMessage(this.module.toggleMessage("togglechat", !nowHidden));
         return true;
      } else {
         sender.sendMessage(this.module.message("general.players-only"));
         return true;
      }
   }
}
