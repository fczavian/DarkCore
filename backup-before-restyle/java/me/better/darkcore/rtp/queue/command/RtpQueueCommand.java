package me.better.darkcore.rtp.queue.command;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.rtp.queue.RtpQueueModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class RtpQueueCommand implements CommandExecutor, TabCompleter {
   private final RtpQueueModule module;

   public RtpQueueCommand(RtpQueueModule module) {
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
         if (!player.hasPermission("darkcore.rtp.queue.use")) {
            sender.sendMessage(this.module.getConfig().getMessage("no-permission"));
            return true;
         } else {
            if (this.module.getQueueService().isQueued(player.getUniqueId())) {
               this.module.getQueueService().leave(player);
            } else {
               player.openInventory(this.module.getMenuGui().build(player));
            }

            return true;
         }
      } else {
         sender.sendMessage(this.module.getConfig().getMessage("only-players"));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> result = new ArrayList<>();
      if (args.length == 1 && sender.hasPermission("darkcore.rtp.admin") && "reload".startsWith(args[0].toLowerCase())) {
         result.add("reload");
      }

      return result;
   }
}
