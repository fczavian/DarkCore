package me.better.darkcore.chats.command;

import me.better.darkcore.chats.ChatsModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ToggleMsgCommand implements CommandExecutor {
   private final ChatsModule module;

   public ToggleMsgCommand(ChatsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         boolean nowOff = this.module.getMsgManager().toggle(player.getUniqueId());
         player.sendMessage(this.module.toggleMessage("togglemsg", !nowOff));
         return true;
      } else {
         sender.sendMessage(this.module.message("general.players-only"));
         return true;
      }
   }
}
