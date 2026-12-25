package me.better.darkcore.autofarm;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class AutoFarmCommand implements CommandExecutor {
   private final AutoFarmModule module;

   public AutoFarmCommand(AutoFarmModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("darkcore.autofarm.admin")) {
         sender.sendMessage(this.module.message("no-permission"));
         return true;
      } else if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
         this.module.reload();
         sender.sendMessage(this.module.message("reloaded"));
         return true;
      } else {
         sender.sendMessage(this.module.message("usage"));
         return true;
      }
   }
}
