package me.better.darkcore.clearlag;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public class ClearLagCommand implements CommandExecutor, TabCompleter {
   private final ClearLagModule module;

   public ClearLagCommand(ClearLagModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!this.module.hasAdminPermission(sender)) {
         sender.sendMessage(this.module.color("no-permission"));
         return true;
      } else if (args.length == 0) {
         sender.sendMessage(this.module.color("usage"));
         return true;
      } else if (args[0].equalsIgnoreCase("clear")) {
         Bukkit.getGlobalRegionScheduler().execute(this.module.getPlugin(), () -> {
            this.module.getTask().performClear();
            this.module.getTask().resetCountdown();
         });
         return true;
      } else if (args[0].equalsIgnoreCase("reload")) {
         this.module.reload();
         sender.sendMessage(this.module.color("reload"));
         return true;
      } else {
         sender.sendMessage(this.module.color("usage"));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
      List<String> options = new ArrayList<>();
      if (!this.module.hasAdminPermission(sender)) {
         return options;
      } else {
         if (args.length == 1) {
            for (String option : List.of("clear", "reload")) {
               if (option.startsWith(args[0].toLowerCase())) {
                  options.add(option);
               }
            }
         }

         return options;
      }
   }
}
