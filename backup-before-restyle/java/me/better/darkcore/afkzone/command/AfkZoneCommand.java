package me.better.darkcore.afkzone.command;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.afkzone.AfkZoneModule;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public class AfkZoneCommand implements CommandExecutor, TabCompleter {
   private final AfkZoneModule module;

   public AfkZoneCommand(AfkZoneModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length < 1 || !args[0].equalsIgnoreCase("reload")) {
         sender.sendMessage(ColorUtil.color("&fUsage: /afkzone reload"));
         return true;
      } else if (!sender.hasPermission("darkcore.afkzone.admin")) {
         sender.sendMessage(ColorUtil.color("&cYou do not have permission."));
         return true;
      } else {
         this.module.reload();
         sender.sendMessage(ColorUtil.color("&aAfkzone configuration reloaded."));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> result = new ArrayList<>();
      if (args.length == 1 && sender.hasPermission("darkcore.afkzone.admin") && "reload".startsWith(args[0].toLowerCase())) {
         result.add("reload");
      }

      return result;
   }
}
