package me.better.darkcore.cosmetics.tag;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class TagCommand implements CommandExecutor {
   private final TagModule module;

   public TagCommand(TagModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         player.openInventory(this.module.getGuiListener().build(player));
         return true;
      } else {
         sender.sendMessage(this.module.message("player-only"));
         return true;
      }
   }
}
