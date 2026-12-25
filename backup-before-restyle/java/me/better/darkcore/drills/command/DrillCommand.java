package me.better.darkcore.drills.command;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import me.better.darkcore.drills.DrillModule;
import me.better.darkcore.drills.model.DrillType;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class DrillCommand implements CommandExecutor, TabCompleter {
   private final DrillModule module;

   public DrillCommand(DrillModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length != 0 && args[0].equalsIgnoreCase("give")) {
         if (!sender.hasPermission("darkcore.drills.admin")) {
            sender.sendMessage(ColorUtil.color("&cYou do not have permission to use this command."));
            return true;
         } else if (args.length < 2) {
            sender.sendMessage("Usage: /drill give <player> [amount] [type]");
            return true;
         } else {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
               sender.sendMessage(this.module.getConfig().getMessage("player-not-found"));
               return true;
            } else {
               int amount = 1;
               if (args.length >= 3) {
                  try {
                     amount = Math.max(1, Integer.parseInt(args[2]));
                  } catch (NumberFormatException var15) {
                     sender.sendMessage(this.module.getConfig().getMessage("invalid-amount"));
                     return true;
                  }
               }

               String typeId = args.length >= 4 ? args[3] : "3x3";
               DrillType type = this.module.getRegistry().get(typeId);
               if (type == null) {
                  sender.sendMessage(this.module.getConfig().getMessage("invalid-drill"));
                  return true;
               } else {
                  for (int i = 0; i < amount; i++) {
                     long expiry = System.currentTimeMillis() + type.getDefaultTimeSeconds() * 1000L;
                     ItemStack drill = this.module.getRegistry().build(type, expiry);

                     for (ItemStack overflow : target.getInventory().addItem(new ItemStack[]{drill}).values()) {
                        DarkGuards.drop(target.getWorld(), target.getLocation(), overflow);
                     }
                  }

                  Map<String, String> placeholders = new HashMap<>();
                  placeholders.put("{amount}", String.valueOf(amount));
                  placeholders.put("{player}", target.getName());
                  sender.sendMessage(this.module.getConfig().getMessage("drill-given", placeholders));
                  Map<String, String> receivedPlaceholders = new HashMap<>();
                  receivedPlaceholders.put("{amount}", String.valueOf(amount));
                  target.sendMessage(this.module.getConfig().getMessage("drill-received", receivedPlaceholders));
                  return true;
               }
            }
         }
      } else {
         sender.sendMessage("Usage: /drill give <player> [amount] [type]");
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return (List<String>)(!sender.hasPermission("darkcore.drills.admin")
            ? new ArrayList<>()
            : List.of("give").stream().filter(option -> option.startsWith(args[0].toLowerCase())).collect(Collectors.toList()));
      } else if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission("darkcore.drills.admin")) {
         return Bukkit.getOnlinePlayers()
            .stream()
            .<String>map(Player::getName)
            .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
            .collect(Collectors.toList());
      } else {
         return (List<String>)(args.length == 4 && args[0].equalsIgnoreCase("give") && sender.hasPermission("darkcore.drills.admin")
            ? this.module.getRegistry().getTypes().keySet().stream().filter(option -> option.startsWith(args[3].toLowerCase())).collect(Collectors.toList())
            : new ArrayList<>());
      }
   }
}
