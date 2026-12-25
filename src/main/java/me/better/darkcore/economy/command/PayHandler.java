package me.better.darkcore.economy.command;

import java.util.Map;
import me.better.darkcore.economy.Currency;
import me.better.darkcore.economy.EconomyModule;
import me.better.darkcore.util.NumberFormatUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class PayHandler {
   private PayHandler() {
   }

   static void pay(
      EconomyModule module, Currency currency, CommandSender sender, String targetName, String amountStr, String usageMessageKey, String usageLabel
   ) {
      if (sender instanceof Player player) {
         if (!currency.isTransferAllowed()) {
            sender.sendMessage(module.getMessages().get("Transfers_Disabled"));
         } else if (targetName != null && amountStr != null) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
            if (target != null && (target.hasPlayedBefore() || target.isOnline())) {
               if (target.getUniqueId().equals(player.getUniqueId())) {
                  sender.sendMessage(module.getMessages().get("Pay_Self"));
               } else {
                  double amount;
                  try {
                     amount = NumberFormatUtil.parseAmount(amountStr);
                  } catch (NumberFormatException var12) {
                     sender.sendMessage(module.getMessages().get("Invalid_Amount"));
                     return;
                  }

                  if (amount <= 0.0) {
                     sender.sendMessage(module.getMessages().get("Invalid_Amount"));
                  } else if (amount < currency.getTransferMinAmount()) {
                     sender.sendMessage(module.getMessages().get("Min_Transfer", Map.of("%amount%", currency.format(currency.getTransferMinAmount()))));
                  } else if (!module.getPayToggleStorage().isAccepting(target.getUniqueId())) {
                     sender.sendMessage(module.getMessages().get("PayToggle_Target_Disabled", Map.of("%player%", target.getName())));
                  } else if (!module.tryPayCooldown(player)) {
                     sender.sendMessage(module.getMessages().get("Pay_Cooldown"));
                  } else if (!module.getService().has(player.getUniqueId(), currency, amount)) {
                     sender.sendMessage(module.getMessages().get("Not_Enough_Balance"));
                  } else if (!module.getService().transfer(player.getUniqueId(), target.getUniqueId(), currency, amount, player.getName())) {
                     sender.sendMessage(module.getMessages().get("Not_Enough_Balance"));
                  } else {
                     sender.sendMessage(
                        module.getMessages()
                           .get(
                              "Pay_Success_Sender", Map.of("%amount%", currency.format(amount), "%player%", target.getName(), "%currency%", currency.getName())
                           )
                     );
                     if (target.isOnline() && target.getPlayer() != null) {
                        target.getPlayer()
                           .sendMessage(
                              module.getMessages()
                                 .get(
                                    "Pay_Success_Receiver",
                                    Map.of("%amount%", currency.format(amount), "%player%", player.getName(), "%currency%", currency.getName())
                                 )
                           );
                     }
                  }
               }
            } else {
               sender.sendMessage(module.getMessages().get("Player_Not_Found"));
            }
         } else {
            sender.sendMessage(module.getMessages().get(usageMessageKey, Map.of("%command%", usageLabel)));
         }
      } else {
         sender.sendMessage(module.getMessages().get("Only_Players"));
      }
   }
}
