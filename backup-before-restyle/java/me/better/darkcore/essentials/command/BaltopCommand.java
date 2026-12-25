package me.better.darkcore.essentials.command;

import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class BaltopCommand implements CommandExecutor {
   private final EssentialsModule module;

   public BaltopCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         player.openInventory(this.module.getBaltopGui().build(player, 1));
         return true;
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
         return true;
      }
   }
}
