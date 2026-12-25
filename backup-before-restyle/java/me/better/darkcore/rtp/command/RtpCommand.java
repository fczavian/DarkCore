package me.better.darkcore.rtp.command;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.rtp.RtpModule;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class RtpCommand implements CommandExecutor, TabCompleter {
   private final RtpModule module;

   public RtpCommand(RtpModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
         if (!sender.hasPermission("darkcore.rtp.admin")) {
            sender.sendMessage(this.module.getConfig().getMessage("no-permission"));
            return true;
         } else {
            this.module.reload();
            sender.sendMessage(this.module.getConfig().getMessage("reloaded"));
            return true;
         }
      } else if (sender instanceof Player player) {
         if (!player.hasPermission("darkcore.rtp.use")) {
            sender.sendMessage(this.module.getConfig().getMessage("no-permission"));
            return true;
         } else if (args.length == 0) {
            player.openInventory(this.module.getMenuGui().build(player));
            return true;
         } else {
            World world = Bukkit.getWorld(args[0]);
            if (world == null) {
               sender.sendMessage(this.module.getConfig().getMessage("world-not-found"));
               return true;
            } else {
               this.module.getSearchService().requestRtp(player, world);
               return true;
            }
         }
      } else {
         sender.sendMessage(this.module.getConfig().getMessage("only-players"));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> result = new ArrayList<>();
      if (args.length == 1) {
         if (sender.hasPermission("darkcore.rtp.admin") && "reload".startsWith(args[0].toLowerCase())) {
            result.add("reload");
         }

         for (World world : Bukkit.getWorlds()) {
            if (world.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
               result.add(world.getName());
            }
         }
      }

      return result;
   }
}
