package me.better.darkcore.economy.command;

import java.util.List;
import me.better.darkcore.economy.Currency;
import org.bukkit.command.Command;

public final class TransferSuggestions {
   public static void configure(Command var0, Currency var1) {
      if (!var1.isTransferAllowed()) {
         var0.setUsage("/" + var0.getName() + " [top|player]");
      }
   }

   public static List<String> filter(List<String> var0, Currency var1, String[] var2) {
      if (var1.isTransferAllowed()) {
         return var0;
      } else {
         return var2.length < 2 || !var2[0].equalsIgnoreCase("pay") && !var2[0].equalsIgnoreCase("paytoggle")
            ? var0.stream().filter(var0x -> !var0x.equalsIgnoreCase("pay") && !var0x.equalsIgnoreCase("paytoggle")).toList()
            : List.of();
      }
   }
}
