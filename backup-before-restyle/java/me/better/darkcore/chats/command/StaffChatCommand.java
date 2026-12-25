package me.better.darkcore.chats.command;

import me.better.darkcore.chats.ChatsModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class StaffChatCommand implements CommandExecutor {
   private final ChatsModule module;

   public StaffChatCommand(ChatsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         String permission = this.module.config().getString("staffchat.permission", "darkcore.chats.staffchat");
         if (!player.hasPermission(permission)) {
            player.sendMessage(this.module.message("staffchat.no-permission"));
            return true;
         } else {
            boolean nowOn = this.module.toggleStaffChatMode(player.getUniqueId());
            player.sendMessage(this.module.message(nowOn ? "staffchat.toggled-on" : "staffchat.toggled-off"));
            return true;
         }
      } else {
         sender.sendMessage(this.module.message("general.players-only"));
         return true;
      }
   }
}
