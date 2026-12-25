package me.better.darkcore.combat.command;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import me.better.darkcore.combat.CombatModule;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class CombatCommand implements CommandExecutor, TabCompleter {
   private final CombatModule module;

   public CombatCommand(CombatModule var1) {
      this.module = var1;
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (var4.length == 0) {
         var1.sendMessage(this.module.getConfig().getHelpMessage());
         return true;
      } else if (!var1.hasPermission("darkcore.combat.admin")) {
         var1.sendMessage(this.module.getConfig().getMessage("no_permission"));
         return true;
      } else {
         String var5 = var4[0].toLowerCase(Locale.ROOT);
         switch (var5) {
            case "reload":
               this.module.reload();
               var1.sendMessage(this.module.getConfig().getMessage("config_reloaded"));
               break;
            case "status":
               this.status(var1, var4);
               break;
            case "tag":
               this.tag(var1, var4);
               break;
            default:
               var1.sendMessage(this.module.getConfig().getHelpMessage());
         }

         return true;
      }
   }

   private Player target(CommandSender var1, String[] var2) {
      if (var2.length < 2) {
         var1.sendMessage(this.module.getConfig().getHelpMessage());
         return null;
      } else {
         Player var3 = Bukkit.getPlayerExact(var2[1]);
         if (var3 == null) {
            var1.sendMessage(this.module.getConfig().getMessage("player_not_found", Map.of("%player%", var2[1])));
         }

         return var3;
      }
   }

   private void status(CommandSender var1, String[] var2) {
      Player var3 = this.target(var1, var2);
      if (var3 != null) {
         HashMap var4 = new HashMap();
         var4.put("%player%", var3.getName());
         if (this.module.getTagService().isInCombat(var3.getUniqueId())) {
            var4.put("%time%", String.valueOf(this.module.getTagService().getRemainingSeconds(var3.getUniqueId())));
            var1.sendMessage(this.module.getConfig().getMessage("combat_status_in_combat", var4));
         } else {
            var1.sendMessage(this.module.getConfig().getMessage("combat_status_not_in_combat", var4));
         }
      }
   }

   public static long duration(String var0, long var1) {
      long var3 = var0 == null ? var1 : Long.parseLong(var0);
      if (var3 >= 1L && var3 <= 600L) {
         return var3;
      } else {
         throw new IllegalArgumentException("Duration must be 1-600 seconds.");
      }
   }

   private void tag(CommandSender var1, String[] var2) {
      if (var2.length >= 2 && var2.length <= 3) {
         long var3;
         try {
            var3 = duration(var2.length == 3 ? var2[2] : null, this.module.getConfig().getCombatDurationSeconds());
         } catch (IllegalArgumentException var8) {
            var1.sendMessage("Usage: /combat tag <player> [seconds] (1-600 seconds)");
            return;
         }

         Player var5 = this.target(var1, var2);
         if (var5 != null) {
            String var6 = var5.getName();
            ScheduledTask var7 = var5.getScheduler().run(this.module.getPlugin(), var6x -> {
               if (var5.isOnline()) {
                  boolean var7x = this.module.getTagService().isInCombat(var5.getUniqueId());
                  long var8x = Math.max(var3, this.module.getTagService().getRemainingSeconds(var5.getUniqueId()));
                  if (!var7x) {
                     this.module.getTagService().untag(var5.getUniqueId());
                  }

                  this.module.getTagService().tag(var5.getUniqueId(), var8x);
                  if (!var7x) {
                     this.module.getItemRestrictionService().handleCombatStart(var5);
                  }

                  this.module.getSafezoneBarrierService().showNow(var5);
                  var5.sendMessage("Combat tagged for " + var8x + " seconds by an administrator.");
                  this.reply(var1, "Combat tagged " + var6 + " for " + var8x + " seconds.");
               }
            }, () -> this.module.getPlugin().getLogger().info("Combat tag request skipped because " + var6 + " disconnected."));
            if (var7 == null) {
               this.reply(var1, "Player is no longer online: " + var6);
            }
         }
      } else {
         var1.sendMessage("Usage: /combat tag <player> [seconds]");
      }
   }

   private void reply(CommandSender var1, String var2) {
      if (var1 instanceof Player var3) {
         var3.getScheduler().run(this.module.getPlugin(), var2x -> var3.sendMessage(var2), null);
      } else {
         var1.sendMessage(var2);
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!var1.hasPermission("darkcore.combat.admin")) {
         return List.of();
      } else if (var4.length == 1) {
         return List.of("reload", "status", "tag").stream().filter(var1x -> var1x.startsWith(var4[0].toLowerCase(Locale.ROOT))).toList();
      } else if (var4.length != 2 || !var4[0].equalsIgnoreCase("tag") && !var4[0].equalsIgnoreCase("status")) {
         return var4.length == 3 && var4[0].equalsIgnoreCase("tag")
            ? List.of("15", "30", "60").stream().filter(var1x -> var1x.startsWith(var4[2])).toList()
            : List.of();
      } else {
         return Bukkit.getOnlinePlayers()
            .stream()
            .<String>map(Player::getName)
            .filter(var1x -> var1x.toLowerCase(Locale.ROOT).startsWith(var4[1].toLowerCase(Locale.ROOT)))
            .toList();
      }
   }
}
