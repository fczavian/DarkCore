package me.better.darkcore.essentials.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import me.better.darkcore.DarkCore;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.leaderboard.LeaderboardModule;
import me.better.darkcore.leaderboard.LeaderboardService;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class ResetStatsCommand implements CommandExecutor, TabCompleter {
   private static final List<String> STATS = List.of("kills", "deaths", "blockmined", "playtime");
   private final EssentialsModule module;

   public ResetStatsCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("darkcore.essentials.resetstats")) {
         sender.sendMessage(this.module.getMessages().get("no-permission"));
         return true;
      } else if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("resetstats-usage", Map.of("%command%", "/" + label)));
         return true;
      } else {
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
         if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage(this.module.getMessages().get("warn-never-joined", Map.of("%player%", args[0])));
            return true;
         } else {
            String targetName = target.getName() != null ? target.getName() : args[0];
            String stat = args[1].toLowerCase(Locale.ROOT);
            if (!stat.equals("all") && !STATS.contains(stat)) {
               sender.sendMessage(this.module.getMessages().get("resetstats-invalid-stat", Map.of("%stat%", args[1])));
               return true;
            } else {
               Optional<LeaderboardService> service = this.leaderboardService();
               if (service.isEmpty()) {
                  sender.sendMessage(this.module.getMessages().get("resetstats-unavailable"));
                  return true;
               } else {
                  if (stat.equals("all")) {
                     for (String each : STATS) {
                        service.get().setValue(target.getUniqueId(), each, 0.0);
                     }

                     sender.sendMessage(this.module.getMessages().get("resetstats-success-all", Map.of("%player%", targetName)));
                  } else {
                     service.get().setValue(target.getUniqueId(), stat, 0.0);
                     sender.sendMessage(this.module.getMessages().get("resetstats-success", Map.of("%player%", targetName, "%stat%", stat)));
                  }

                  return true;
               }
            }
         }
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         String partial = args[0].toLowerCase(Locale.ROOT);
         return Bukkit.getOnlinePlayers()
            .stream()
            .<String>map(Player::getName)
            .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(partial))
            .collect(Collectors.toList());
      } else if (args.length == 2) {
         String partial = args[1].toLowerCase(Locale.ROOT);
         List<String> options = new ArrayList<>(STATS);
         options.add("all");
         return options.stream().filter(opt -> opt.startsWith(partial)).collect(Collectors.toList());
      } else {
         return new ArrayList<>();
      }
   }

   private Optional<LeaderboardService> leaderboardService() {
      return this.module.getPlugin() instanceof DarkCore core
         ? core.getModuleManager()
            .get("leaderboard")
            .filter(LeaderboardModule.class::isInstance)
            .map(LeaderboardModule.class::cast)
            .map(LeaderboardModule::getService)
         : Optional.empty();
   }
}
