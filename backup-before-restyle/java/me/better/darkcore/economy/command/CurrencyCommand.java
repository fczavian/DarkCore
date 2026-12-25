package me.better.darkcore.economy.command;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.economy.Currency;
import me.better.darkcore.economy.EconomyModule;
import me.better.darkcore.economy.EconomyService;
import me.better.darkcore.economy.LeaderboardEntry;
import me.better.darkcore.util.NumberFormatUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class CurrencyCommand extends Command {
   private final EconomyModule module;
   private final Currency currency;

   public CurrencyCommand(EconomyModule module, Currency currency, String name, List<String> aliases) {
      super(name, "Manage your " + currency.getName() + " balance.", "/" + name + " [pay|paytoggle|top|player]", aliases);
      this.module = module;
      this.currency = currency;
      TransferSuggestions.configure(this, this.currency);
   }

   private EconomyService service() {
      return this.module.getService();
   }

   public boolean execute(CommandSender sender, String commandLabel, String[] args) {
      if (!this.hasCurrencyPermission(sender)) {
         sender.sendMessage(this.module.getMessages().get("No_Permission_Use"));
         return true;
      } else if (args.length == 0) {
         if (sender instanceof Player player) {
            double var8 = this.service().getBalance(player.getUniqueId(), this.currency);
            sender.sendMessage(this.module.getMessages().get("Balance_Self", Map.of("%amount%", this.currency.format(var8))));
            return true;
         } else {
            sender.sendMessage(this.module.getMessages().get("Only_Players"));
            return true;
         }
      } else {
         String player = args[0].toLowerCase();
         switch (player) {
            case "pay":
               this.handlePay(sender, args, commandLabel);
               break;
            case "paytoggle":
               this.handlePayToggle(sender);
               break;
            case "top":
               this.handleTop(sender);
               break;
            case "reload":
               this.handleReload(sender);
               break;
            case "give":
               this.handleAdmin(sender, args, commandLabel, "give");
               break;
            case "take":
               this.handleAdmin(sender, args, commandLabel, "take");
               break;
            case "set":
               this.handleAdmin(sender, args, commandLabel, "set");
               break;
            case "reset":
               this.handleReset(sender, args, commandLabel);
               break;
            default:
               this.handleBalanceOther(sender, args[0]);
         }

         return true;
      }
   }

   private void handleBalanceOther(CommandSender sender, String targetName) {
      OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
      if (target != null && (target.hasPlayedBefore() || target.isOnline())) {
         double balance = this.service().getBalance(target.getUniqueId(), this.currency);
         sender.sendMessage(this.module.getMessages().get("Balance_Other", Map.of("%player%", target.getName(), "%amount%", this.currency.format(balance))));
      } else {
         sender.sendMessage(this.module.getMessages().get("Player_Not_Found"));
      }
   }

   private void handlePay(CommandSender sender, String[] args, String label) {
      String targetName = args.length >= 2 ? args[1] : null;
      String amountStr = args.length >= 3 ? args[2] : null;
      PayHandler.pay(this.module, this.currency, sender, targetName, amountStr, "Usage_Pay", label);
   }

   private void handlePayToggle(CommandSender sender) {
      if (sender instanceof Player player) {
         boolean accepting = !this.module.getPayToggleStorage().isAccepting(player.getUniqueId());
         this.module.getPayToggleStorage().setAccepting(player.getUniqueId(), accepting);
         sender.sendMessage(this.module.getMessages().get(accepting ? "PayToggle_Enabled" : "PayToggle_Disabled"));
      } else {
         sender.sendMessage(this.module.getMessages().get("Only_Players"));
      }
   }

   private void handleTop(CommandSender sender) {
      if (!this.currency.isLeaderboardEnabled()) {
         sender.sendMessage(this.module.getMessages().get("Leaderboard_Disabled"));
      } else {
         List<LeaderboardEntry> entries = this.service().getLeaderboard(this.currency.getId());
         if (entries.isEmpty()) {
            sender.sendMessage(this.module.getMessages().get("Leaderboard_Empty"));
         } else {
            for (String line : this.module.getMessages().getLines("Leaderboard_Header", Map.of("%currency%", this.currency.getName()))) {
               sender.sendMessage(line);
            }

            for (LeaderboardEntry entry : entries) {
               sender.sendMessage(
                  this.module
                     .getMessages()
                     .get(
                        "Leaderboard_Entry",
                        Map.of("%rank%", String.valueOf(entry.getRank()), "%player%", entry.getName(), "%amount%", this.currency.format(entry.getBalance()))
                     )
               );
            }
         }
      }
   }

   private void handleReload(CommandSender sender) {
      if (!sender.hasPermission("darkcore.economy.admin")) {
         sender.sendMessage(this.module.getMessages().get("No_Permission_Admin"));
      } else {
         this.module.reload();
         sender.sendMessage(this.module.getMessages().get("Reload_Success"));
      }
   }

   private void handleAdmin(CommandSender sender, String[] args, String label, String type) {
      if (!sender.hasPermission("darkcore.economy.admin")) {
         sender.sendMessage(this.module.getMessages().get("No_Permission_Admin"));
      } else if (args.length < 3) {
         sender.sendMessage(this.module.getMessages().get("Usage_Admin", Map.of("%command%", label, "%subcommand%", args[0])));
      } else if (!this.module.tryAdminCooldown(sender)) {
         sender.sendMessage(this.module.getMessages().get("Admin_Rate_Limited"));
      } else {
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
         if (target != null && (target.hasPlayedBefore() || target.isOnline())) {
            double amount;
            try {
               amount = NumberFormatUtil.parseAmount(args[2]);
            } catch (NumberFormatException var16) {
               sender.sendMessage(this.module.getMessages().get("Invalid_Amount"));
               return;
            }

            if (amount < 0.0) {
               sender.sendMessage(this.module.getMessages().get("Invalid_Amount"));
            } else {
               OfflinePlayer staff = sender instanceof Player p ? p : null;
               String by = staff == null ? "the server (menus, crates, votes)" : sender.getName();
               switch (type) {
                  case "give":
                     if (this.currency.hasMaxValue() && this.service().getBalance(target.getUniqueId(), this.currency) >= this.currency.getMaxValue()) {
                        sender.sendMessage(this.module.getMessages().get("Receiver_At_Max"));
                        return;
                     }

                     double beforeGive = this.service().getBalance(target.getUniqueId(), this.currency);
                     double afterGive = this.service().deposit(target.getUniqueId(), this.currency, amount, "ADMIN_GIVE", this.senderName(sender));
                     sender.sendMessage(
                        this.module
                           .getMessages()
                           .get(
                              "Admin_Give_Success",
                              Map.of("%amount%", this.currency.format(amount), "%player%", target.getName(), "%currency%", this.currency.getName())
                           )
                     );
                     this.notify(target, "Admin_Give_Received", Map.of("%amount%", this.currency.format(amount)));
                     break;
                  case "take":
                     double beforeTake = this.service().getBalance(target.getUniqueId(), this.currency);
                     double afterTake = this.service().withdraw(target.getUniqueId(), this.currency, amount, "ADMIN_TAKE", this.senderName(sender));
                     sender.sendMessage(
                        this.module
                           .getMessages()
                           .get(
                              "Admin_Take_Success",
                              Map.of("%amount%", this.currency.format(amount), "%player%", target.getName(), "%currency%", this.currency.getName())
                           )
                     );
                     this.notify(target, "Admin_Take_Received", Map.of("%amount%", this.currency.format(amount)));
                     break;
                  case "set":
                     double before = this.service().getBalance(target.getUniqueId(), this.currency);
                     this.service().setBalance(target.getUniqueId(), this.currency, amount, "ADMIN_SET", amount, this.senderName(sender));
                     sender.sendMessage(
                        this.module
                           .getMessages()
                           .get(
                              "Admin_Set_Success",
                              Map.of("%player%", target.getName(), "%amount%", this.currency.format(amount), "%currency%", this.currency.getName())
                           )
                     );
                     this.notify(target, "Admin_Set_Received", Map.of("%amount%", this.currency.format(amount)));
               }
            }
         } else {
            sender.sendMessage(this.module.getMessages().get("Player_Not_Found"));
         }
      }
   }

   private void handleReset(CommandSender sender, String[] args, String label) {
      if (!sender.hasPermission("darkcore.economy.admin")) {
         sender.sendMessage(this.module.getMessages().get("No_Permission_Admin"));
      } else if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("Usage_Reset", Map.of("%command%", label)));
      } else if (!this.module.tryAdminCooldown(sender)) {
         sender.sendMessage(this.module.getMessages().get("Admin_Rate_Limited"));
      } else {
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
         if (target != null && (target.hasPlayedBefore() || target.isOnline())) {
            this.service()
               .setBalance(
                  target.getUniqueId(), this.currency, this.currency.getStartValue(), "ADMIN_RESET", this.currency.getStartValue(), this.senderName(sender)
               );
            sender.sendMessage(this.module.getMessages().get("Admin_Reset_Success", Map.of("%player%", target.getName())));
            this.notify(target, "Admin_Reset_Received", Map.of("%amount%", this.currency.format(this.currency.getStartValue())));
         } else {
            sender.sendMessage(this.module.getMessages().get("Player_Not_Found"));
         }
      }
   }

   private void notify(OfflinePlayer target, String key, Map<String, String> placeholders) {
      if (target.isOnline() && target.getPlayer() != null) {
         Map<String, String> merged = new HashMap<>(placeholders);
         merged.put("%currency%", this.currency.getName());
         target.getPlayer().sendMessage(this.module.getMessages().get(key, merged));
      }
   }

   private String senderName(CommandSender sender) {
      return sender instanceof Player player ? player.getName() : "CONSOLE";
   }

   private boolean hasCurrencyPermission(CommandSender sender) {
      return !this.currency.isPermissionRequired() || sender.hasPermission(this.currency.permissionNode());
   }

   public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
      if (args.length == 1) {
         List<String> options = new ArrayList<>(List.of("pay", "paytoggle", "top"));
         if (sender.hasPermission("darkcore.economy.admin")) {
            options.addAll(List.of("give", "take", "set", "reset", "reload"));
         }

         List<String> out = new ArrayList<>();

         for (String option : options) {
            if (option.startsWith(args[0].toLowerCase())) {
               out.add(option);
            }
         }

         return TransferSuggestions.filter(out, this.currency, args);
      } else if (args.length == 2 && List.of("pay", "give", "take", "set", "reset").contains(args[0].toLowerCase())) {
         List<String> out = new ArrayList<>();

         for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
               out.add(online.getName());
            }
         }

         return TransferSuggestions.filter(out, this.currency, args);
      } else {
         return TransferSuggestions.filter(List.of(), this.currency, args);
      }
   }
}
