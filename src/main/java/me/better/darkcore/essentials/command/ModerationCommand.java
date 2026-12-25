package me.better.darkcore.essentials.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.storage.PunishmentStorage;
import me.better.darkcore.essentials.util.TimeUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class ModerationCommand implements CommandExecutor, TabCompleter {
   private final EssentialsModule module;

   public ModerationCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String var5 = command.getName().toLowerCase();
      switch (var5) {
         case "ban":
            this.ban(sender, args);
            break;
         case "tempban":
            this.tempban(sender, args);
            break;
         case "unban":
            this.unban(sender, args);
            break;
         case "banip":
            this.banip(sender, args);
            break;
         case "unbanip":
            this.unbanip(sender, args);
            break;
         case "banlist":
            this.module.getModerationService().banlist(sender);
            break;
         case "checkban":
            this.checkban(sender, args);
            break;
         case "mute":
            this.mute(sender, args);
            break;
         case "tempmute":
            this.tempmute(sender, args);
            break;
         case "unmute":
            this.unmute(sender, args);
            break;
         case "mutelist":
            this.module.getModerationService().mutelist(sender);
            break;
         case "checkmute":
            this.checkmute(sender, args);
            break;
         case "warn":
            this.warn(sender, args);
            break;
         case "unwarn":
            this.unwarn(sender, args);
            break;
         case "warnlist":
            this.warnlist(sender, args);
            break;
         case "checkwarn":
            this.checkwarn(sender, args);
            break;
         case "kick":
            this.kick(sender, args);
            break;
         case "kickall":
            this.kickall(sender, args);
            break;
         case "alts":
            this.alts(sender, args);
            break;
         default:
            return false;
      }

      return true;
   }

   private OfflinePlayer target(CommandSender sender, String[] args, String usage) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", usage)));
         return null;
      } else {
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
         if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage(this.module.getMessages().get("warn-never-joined", Map.of("%player%", args[0])));
            return null;
         } else {
            return target;
         }
      }
   }

   private String reason(String[] args, int fromIndex, String defaultKey) {
      return args.length <= fromIndex ? this.module.getMessages().getRaw(defaultKey) : String.join(" ", Arrays.copyOfRange(args, fromIndex, args.length));
   }

   private void ban(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/ban <player> [reason]");
      if (t != null) {
         this.module.getModerationService().ban(sender, t, this.reason(args, 1, "ban-default-reason"));
      }
   }

   private void tempban(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/tempban <player> <duration> [reason]")));
      } else {
         OfflinePlayer t = this.target(sender, args, "/tempban <player> <duration> [reason]");
         if (t != null) {
            long durationMs = TimeUtil.parseDurationMs(args[1]);
            if (durationMs <= 0L) {
               sender.sendMessage(this.module.getMessages().get("invalid-number", Map.of("%value%", args[1])));
            } else {
               this.module.getModerationService().tempban(sender, t, this.reason(args, 2, "ban-default-reason"), durationMs);
            }
         }
      }
   }

   private void unban(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/unban <player>")));
      } else {
         this.module.getModerationService().unban(sender, Bukkit.getOfflinePlayer(args[0]), args[0]);
      }
   }

   private void banip(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/banip <ip|player> [reason]")));
      } else {
         String ip = this.resolveIp(args[0]);
         if (ip == null) {
            sender.sendMessage(this.module.getMessages().get("ban-ip-invalid"));
         } else {
            this.module.getModerationService().banIp(sender, ip, this.reason(args, 1, "ban-default-reason"));
         }
      }
   }

   private void unbanip(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/unbanip <ip|player>")));
      } else {
         String ip = this.resolveIp(args[0]);
         if (ip == null) {
            sender.sendMessage(this.module.getMessages().get("ban-ip-invalid"));
         } else {
            this.module.getModerationService().unbanIp(sender, ip);
         }
      }
   }

   private String resolveIp(String input) {
      if (input.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
         return input;
      } else {
         OfflinePlayer player = Bukkit.getOfflinePlayer(input);
         return !player.hasPlayedBefore() && !player.isOnline() ? null : this.module.getPunishmentStorage().getLatestIp(player.getUniqueId());
      }
   }

   private void checkban(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/checkban <player>")));
      } else {
         this.module.getModerationService().checkban(sender, Bukkit.getOfflinePlayer(args[0]), args[0]);
      }
   }

   private void mute(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/mute <player> [reason]");
      if (t != null) {
         this.module.getModerationService().mute(sender, t, this.reason(args, 1, "mute-default-reason"));
      }
   }

   private void tempmute(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/tempmute <player> <duration> [reason]")));
      } else {
         OfflinePlayer t = this.target(sender, args, "/tempmute <player> <duration> [reason]");
         if (t != null) {
            long durationMs = TimeUtil.parseDurationMs(args[1]);
            if (durationMs <= 0L) {
               sender.sendMessage(this.module.getMessages().get("invalid-number", Map.of("%value%", args[1])));
            } else {
               this.module.getModerationService().tempmute(sender, t, this.reason(args, 2, "mute-default-reason"), durationMs);
            }
         }
      }
   }

   private void unmute(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/unmute <player>");
      if (t != null) {
         this.module.getModerationService().unmute(sender, t);
      }
   }

   private void checkmute(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/checkmute <player>");
      if (t != null) {
         this.module.getModerationService().checkmute(sender, t);
      }
   }

   private void warn(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/warn <player> [reason]");
      if (t != null) {
         this.module.getModerationService().warn(sender, t, this.reason(args, 1, "warn-default-reason"));
      }
   }

   private void unwarn(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/unwarn <player>");
      if (t != null) {
         this.module.getModerationService().unwarn(sender, t);
      }
   }

   private void warnlist(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/warnlist <player>");
      if (t != null) {
         this.module.getModerationService().warnlist(sender, t);
      }
   }

   private void checkwarn(CommandSender sender, String[] args) {
      OfflinePlayer t = this.target(sender, args, "/checkwarn <player>");
      if (t != null) {
         this.module.getModerationService().checkwarn(sender, t);
      }
   }

   private void kick(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/kick <player> [reason]")));
      } else {
         Player target = Bukkit.getPlayerExact(args[0]);
         if (target == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         } else {
            String reason = this.reason(args, 1, "kick-default-reason");
            this.module.getModerationService().recordKick(sender, target, reason);
            target.kickPlayer(this.module.getMessages().get("kick-reason", Map.of("%reason%", reason)));
            sender.sendMessage(this.module.getMessages().get("kick-player", Map.of("%player%", target.getName())));
         }
      }
   }

   private void kickall(CommandSender sender, String[] args) {
      String reason = this.reason(args, 0, "kick-default-reason");
      String kickMessage = this.module.getMessages().get("kick-reason", Map.of("%reason%", reason));

      for (Player online : new ArrayList<Player>(Bukkit.getOnlinePlayers())) {
         if (!(sender instanceof Player p && p.getUniqueId().equals(online.getUniqueId()))) {
            online.kickPlayer(kickMessage);
         }
      }

      sender.sendMessage(this.module.getMessages().get("kick-all"));
   }

   private void alts(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("alts-usage"));
      } else {
         OfflinePlayer t = this.target(sender, args, "/alts <player>");
         if (t != null) {
            List<PunishmentStorage.AltEntry> alts = this.module.getModerationService().getAlts(t.getUniqueId());
            if (alts.isEmpty()) {
               sender.sendMessage(this.module.getMessages().get("alts-none", Map.of("%player%", t.getName())));
            } else {
               sender.sendMessage(this.module.getMessages().get("alts-header", Map.of("%player%", t.getName())));

               for (PunishmentStorage.AltEntry alt : alts) {
                  sender.sendMessage(this.module.getMessages().get("alts-entry", Map.of("%player%", alt.name())));
               }
            }
         }
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      String name = command.getName().toLowerCase();
      String partial = args.length > 0 ? args[args.length - 1].toLowerCase() : "";
      if (!name.equals("kickall") && !name.equals("banlist") && !name.equals("mutelist")) {
         if (args.length == 1) {
            List<String> names = switch (name) {
               case "unban" -> this.punishedNames("BAN");
               case "unmute" -> this.punishedNames("MUTE");
               default -> (List)Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            };
            return names.stream().filter(n -> n.toLowerCase().startsWith(partial)).collect(Collectors.toList());
         } else {
            return (List<String>)(args.length != 2 || !name.equals("tempban") && !name.equals("tempmute")
               ? new ArrayList<>()
               : List.of("30m", "1h", "6h", "12h", "1d", "3d", "7d", "14d", "30d").stream().filter(d -> d.startsWith(partial)).collect(Collectors.toList()));
         }
      } else {
         return new ArrayList<>();
      }
   }

   private List<String> punishedNames(String type) {
      return this.module.getPunishmentStorage().listActive(type).stream().map(PunishmentStorage.PunishmentRecord::name).distinct().collect(Collectors.toList());
   }
}
