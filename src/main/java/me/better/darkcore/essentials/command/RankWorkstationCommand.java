package me.better.darkcore.essentials.command;

import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;

public final class RankWorkstationCommand implements CommandExecutor {
   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (var1 instanceof Player var5) {
         if (var4.length != 0) {
            var5.sendMessage("§cUsage: /" + var3);
            return true;
         } else {
            String var6 = var2.getName().toLowerCase(Locale.ROOT);

            String var7 = switch (var6) {
               case "craft", "recipe" -> "darkranks.craft";
               case "smithingtable" -> "darkranks.smithingtable";
               case "anvil" -> "darkranks.anvil";
               case "stonecutter" -> "darkranks.stonecutter";
               default -> null;
            };
            if (var7 == null) {
               return false;
            } else if (!var5.hasPermission(var7)) {
               var5.sendMessage("§cYou do not have permission to use this.");
               return true;
            } else {
               InventoryView var8 = switch (var6) {
                  case "craft", "recipe" -> var5.openWorkbench(var5.getLocation(), true);
                  case "smithingtable" -> var5.openSmithingTable(var5.getLocation(), true);
                  case "anvil" -> var5.openAnvil(var5.getLocation(), true);
                  case "stonecutter" -> var5.openStonecutter(var5.getLocation(), true);
                  default -> null;
               };
               if (var8 == null) {
                  var5.sendMessage("§cCould not open that workstation here.");
               }

               return true;
            }
         }
      } else {
         var1.sendMessage("This command is for players.");
         return true;
      }
   }
}
