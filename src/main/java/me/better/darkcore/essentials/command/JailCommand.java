package me.better.darkcore.essentials.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.service.JailService;
import me.better.darkcore.essentials.util.TimeUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** /jail <player> [duration] [reason], /unjail <player>, /setjail, /deljail, /jaillist. */
public class JailCommand implements CommandExecutor, TabCompleter {
   private final EssentialsModule module;
   private final JailService jail;

   public JailCommand(EssentialsModule module, JailService jail) {
      this.module = module;
      this.jail = jail;
   }

   private String msg(String key, String def, Map<String, String> ph) {
      return this.module.getMessages().getOrDefault(key, def, ph);
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      switch (command.getName().toLowerCase(Locale.ROOT)) {
         case "setjail" -> this.setJail(sender);
         case "deljail" -> sender.sendMessage(this.jail.deleteJail() ? this.msg("jail-deleted", "&fJail location deleted.", Map.of()) : this.msg("jail-not-set", "&fNo jail is set yet. Use &#0BE1FB/setjail &ffirst.", Map.of()));
         case "unjail" -> this.unjail(sender, args);
         case "jaillist" -> this.list(sender);
         default -> this.jail(sender, args);
      }
      return true;
   }

   private void setJail(CommandSender sender) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(this.module.getMessages().get("player-only"));
         return;
      }
      this.jail.setJail(player.getLocation());
      player.sendMessage(this.msg("jail-set", "&fJail location set to your position.", Map.of()));
   }

   @SuppressWarnings("deprecation")
   private void jail(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.msg("jail-usage", "&fUsage: &#0BE1FB/jail <player> [time] [reason]", Map.of()));
         return;
      }
      if (this.jail.getJail() == null) {
         sender.sendMessage(this.msg("jail-not-set", "&fNo jail is set yet. Use &#0BE1FB/setjail &ffirst.", Map.of()));
         return;
      }
      OfflinePlayer target = Bukkit.getPlayerExact(args[0]);
      if (target == null) {
         target = Bukkit.getOfflinePlayer(args[0]);
         if (!target.hasPlayedBefore()) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
            return;
         }
      }
      if (target.isOnline() && target.getPlayer() != null && target.getPlayer().hasPermission("darkcore.jail.exempt") && sender instanceof Player) {
         sender.sendMessage(this.msg("jail-exempt", "&fYou can't jail &#0BE1FB%player%&f.", Map.of("%player%", target.getName())));
         return;
      }
      long duration = 0L;
      int reasonStart = 1;
      if (args.length >= 2) {
         long parsed = TimeUtil.parseDurationMs(args[1]);
         if (parsed > 0L) {
            duration = parsed;
            reasonStart = 2;
         }
      }
      String reason = args.length > reasonStart ? String.join(" ", Arrays.copyOfRange(args, reasonStart, args.length)) : "";
      String name = target.getName() == null ? args[0] : target.getName();
      this.jail.jail(target.getUniqueId(), name, duration, reason, sender.getName());
      String time = duration > 0L ? "for " + TimeUtil.formatDuration(duration) : "permanently";
      sender.sendMessage(this.msg("jail-success", "&fJailed &#0BE1FB%player% &f%time%.", Map.of("%player%", name, "%time%", time)));
      if (target.isOnline() && target.getPlayer() != null) {
         this.jail.remind(target.getPlayer());
      }
   }

   private void unjail(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.msg("unjail-usage", "&fUsage: &#0BE1FB/unjail <player>", Map.of()));
         return;
      }
      UUID id = this.jail.findByName(args[0]);
      if (id == null || !this.jail.release(id, false)) {
         sender.sendMessage(this.msg("jail-not-jailed", "&#0BE1FB%player% &fis not in jail.", Map.of("%player%", args[0])));
         return;
      }
      sender.sendMessage(this.msg("jail-released", "&fReleased &#0BE1FB%player% &ffrom jail.", Map.of("%player%", args[0])));
   }

   private void list(CommandSender sender) {
      if (this.jail.jailedNames().isEmpty()) {
         sender.sendMessage(this.msg("jail-list-empty", "&fNobody is in jail.", Map.of()));
         return;
      }
      sender.sendMessage(this.msg("jail-list", "&fJailed: &#0BE1FB%players%", Map.of("%players%", String.join("&f, &#0BE1FB", this.jail.jailedNames()))));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> out = new ArrayList<>();
      String name = command.getName().toLowerCase(Locale.ROOT);
      if (args.length == 1 && name.equals("jail")) {
         for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
               out.add(p.getName());
            }
         }
      } else if (args.length == 1 && name.equals("unjail")) {
         for (String n : this.jail.jailedNames()) {
            if (n.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
               out.add(n);
            }
         }
      } else if (args.length == 2 && name.equals("jail")) {
         out.addAll(List.of("10m", "30m", "1h", "1d"));
      }
      return out;
   }
}
