package me.better.darkcore.essentials.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class AdminCommand implements CommandExecutor, TabCompleter {
   private final EssentialsModule module;

   public AdminCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String var5 = command.getName().toLowerCase();
      switch (var5) {
         case "whitelist":
            this.whitelist(sender, args);
            break;
         case "essentialsreload":
            this.reload(sender);
            break;
         case "essentialsversion":
            this.version(sender);
            break;
         default:
            return false;
      }

      return true;
   }

   private void whitelist(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("whitelist-usage"));
      } else {
         String var3 = args[0].toLowerCase();
         switch (var3) {
            case "on":
               Bukkit.setWhitelist(true);
               sender.sendMessage(this.module.getMessages().get("whitelist-on"));
               break;
            case "off":
               Bukkit.setWhitelist(false);
               sender.sendMessage(this.module.getMessages().get("whitelist-off"));
               break;
            case "reload":
               Bukkit.reloadWhitelist();
               sender.sendMessage(this.module.getMessages().get("whitelist-reloaded"));
               break;
            case "add":
               if (args.length < 2) {
                  sender.sendMessage(this.module.getMessages().get("whitelist-usage"));
                  return;
               }

               OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
               target.setWhitelisted(true);
               sender.sendMessage(this.module.getMessages().get("whitelist-added", Map.of("%player%", args[1])));
               break;
            case "remove":
               if (args.length < 2) {
                  sender.sendMessage(this.module.getMessages().get("whitelist-usage"));
                  return;
               }

               OfflinePlayer removed = Bukkit.getOfflinePlayer(args[1]);
               removed.setWhitelisted(false);
               sender.sendMessage(this.module.getMessages().get("whitelist-removed", Map.of("%player%", args[1])));
               break;
            case "list":
               String names = Bukkit.getWhitelistedPlayers()
                  .stream()
                  .map(p -> p.getName() != null ? p.getName() : p.getUniqueId().toString())
                  .collect(Collectors.joining(", "));
               sender.sendMessage(
                  this.module
                     .getMessages()
                     .get("whitelist-list-info", Map.of("%count%", String.valueOf(Bukkit.getWhitelistedPlayers().size()), "%players%", names))
               );
               break;
            default:
               sender.sendMessage(this.module.getMessages().get("whitelist-usage"));
         }
      }
   }

   private void reload(CommandSender sender) {
      this.module.reload();
      sender.sendMessage(this.module.getMessages().get("reload-success"));
   }

   private void version(CommandSender sender) {
      String version = this.module.getPlugin().getDescription().getVersion();
      sender.sendMessage(this.module.getMessages().get("version-info", Map.of("%version%", version)));
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      String name = command.getName().toLowerCase();
      String partial = args.length > 0 ? args[args.length - 1] : "";
      if (name.equals("whitelist")) {
         if (args.length == 1) {
            return this.filter(Arrays.asList("on", "off", "add", "remove", "list", "reload"), partial);
         } else if (args.length == 2 && args[0].equalsIgnoreCase("add")) {
            return this.filter(Bukkit.getOnlinePlayers().stream().<String>map(Player::getName).collect(Collectors.toList()), partial);
         } else {
            return (List<String>)(args.length == 2 && args[0].equalsIgnoreCase("remove")
               ? this.filter(
                  Bukkit.getWhitelistedPlayers().stream().<String>map(OfflinePlayer::getName).filter(Objects::nonNull).collect(Collectors.toList()), partial
               )
               : new ArrayList<>());
         }
      } else {
         return new ArrayList<>();
      }
   }

   private List<String> filter(List<String> options, String partial) {
      String lower = partial.toLowerCase();
      return options.stream().filter(o -> o.toLowerCase().startsWith(lower)).collect(Collectors.toList());
   }
}
