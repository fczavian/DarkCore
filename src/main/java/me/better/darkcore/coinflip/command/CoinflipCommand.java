package me.better.darkcore.coinflip.command;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.coinflip.CoinflipModule;
import me.better.darkcore.util.NumberFormatUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class CoinflipCommand implements CommandExecutor, TabCompleter {
   private static final List<String> SUBCOMMANDS = List.of("create", "cancel", "menu");
   private static final List<String> ADMIN_SUBCOMMANDS = List.of("reload");
   private final CoinflipModule module;

   public CoinflipCommand(CoinflipModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         if (args.length == 0) {
            this.openMenu(player);
            return true;
         } else {
            String var6 = args[0].toLowerCase();
            switch (var6) {
               case "create":
                  this.handleCreate(player, args);
                  break;
               case "cancel":
                  this.module.getService().cancel(player);
                  break;
               case "menu":
                  this.openMenu(player);
                  break;
               case "reload":
                  this.handleReload(player);
                  break;
               default:
                  player.sendMessage(this.module.getMessages().get("usage"));
            }

            return true;
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
         return true;
      }
   }

   private void handleCreate(Player player, String[] args) {
      if (args.length < 2) {
         player.sendMessage(this.module.getMessages().get("usage"));
      } else {
         double amount;
         try {
            amount = NumberFormatUtil.parseAmount(args[1]);
         } catch (NumberFormatException var6) {
            player.sendMessage(this.module.getMessages().get("invalid-number"));
            return;
         }

         this.module.getService().create(player, amount);
      }
   }

   private void handleReload(Player player) {
      if (!player.hasPermission("darkcore.coinflip.admin")) {
         player.sendMessage(this.module.getMessages().get("usage"));
      } else {
         this.module.reload();
         player.sendMessage(this.module.getMessages().get("reload-success"));
      }
   }

   private void openMenu(Player player) {
      if (this.module.tryMenuCooldown(player)) {
         player.openInventory(this.module.getMenuGui().build(player, 0));
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         List<String> out = new ArrayList<>();

         for (String sub : SUBCOMMANDS) {
            if (sub.startsWith(args[0].toLowerCase())) {
               out.add(sub);
            }
         }

         return out;
      } else {
         return new ArrayList<>();
      }
   }
}
