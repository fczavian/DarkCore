package me.better.darkcore.commands;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import me.better.darkcore.DarkCore;
import me.better.darkcore.module.HuntModule;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public class DarkMCCommand implements CommandExecutor, TabCompleter {
   private static final String PREFIX = ChatColor.of("#55FFAA") + "[DarkCore] " + ChatColor.RESET;
   private final DarkCore plugin;

   public DarkMCCommand(DarkCore plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 1 && args[0].equalsIgnoreCase("claims")) {
         if (sender.hasPermission("darkcore.reload")) me.better.darkcore.protection.ClaimDiagnostics.report(sender);
         return true;
      }
      if (args.length == 0) {
         sender.sendMessage(PREFIX + "DarkCore v" + this.plugin.getDescription().getVersion() + " by betterspider.");
         return true;
      } else if (args[0].equalsIgnoreCase("reload")) {
         if (!sender.hasPermission("darkcore.reload")) {
            sender.sendMessage(PREFIX + ChatColor.RED + "You don't have permission to do that.");
            return true;
         } else if (args.length >= 2) {
            String moduleName = args[1];
            HuntModule module = this.plugin.getModuleManager().get(moduleName).orElse(null);
            if (module == null) {
               sender.sendMessage(PREFIX + ChatColor.RED + "Unknown module '" + moduleName + "'.");
               return true;
            } else {
               module.reload();
               sender.sendMessage(PREFIX + "Reloaded module " + ChatColor.YELLOW + module.getName() + ChatColor.RESET + ".");
               return true;
            }
         } else {
            this.plugin.reloadConfig();
            this.plugin.getModuleManager().reloadAll();
            sender.sendMessage(PREFIX + "DarkCore has been fully reloaded.");
            return true;
         }
      } else {
         sender.sendMessage(PREFIX + ChatColor.RED + "Unknown subcommand. Usage: /darkcore reload [module]");
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("darkcore.reload")) {
         return new ArrayList<>();
      } else if (args.length == 1) {
         return this.filter(List.of("reload", "claims"), args[0]);
      } else if (args.length == 2 && args[0].equalsIgnoreCase("reload")) {
         List<String> names = new ArrayList<>(this.plugin.getModuleManager().getModules().keySet());
         return this.filter(names, args[1]);
      } else {
         return new ArrayList<>();
      }
   }

   private List<String> filter(List<String> options, String prefix) {
      return options.stream().filter(o -> o.toLowerCase().startsWith(prefix.toLowerCase())).collect(Collectors.toList());
   }
}
