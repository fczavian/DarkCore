package me.better.darkcore.economy.command;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.economy.Currency;
import me.better.darkcore.economy.EconomyModule;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class PayCommand extends Command {
   private final EconomyModule module;

   public PayCommand(EconomyModule module) {
      super("pay", "Send money to another player.", "/pay <player> <amount>", List.of());
      this.module = module;
      this.setPermission("darkcore.economy.pay");
   }

   private Currency currency() {
      String id = this.module.getConfig().getVaultCurrency();
      return this.module.getCurrencies().get(id).or(() -> this.module.getCurrencies().getAll().stream().findFirst()).orElse(null);
   }

   public boolean execute(CommandSender sender, String commandLabel, String[] args) {
      if (!this.testPermissionSilent(sender)) {
         sender.sendMessage(this.module.getMessages().get("No_Permission_Use"));
         return true;
      } else {
         Currency currency = this.currency();
         if (currency == null) {
            sender.sendMessage(this.module.getMessages().get("Player_Not_Found"));
            return true;
         } else {
            String targetName = args.length >= 1 ? args[0] : null;
            String amountStr = args.length >= 2 ? args[1] : null;
            PayHandler.pay(this.module, currency, sender, targetName, amountStr, "Usage_Pay_Standalone", commandLabel);
            return true;
         }
      }
   }

   public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
      if (args.length == 1) {
         List<String> out = new ArrayList<>();

         for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
               out.add(online.getName());
            }
         }

         return out;
      } else {
         return List.of();
      }
   }
}
