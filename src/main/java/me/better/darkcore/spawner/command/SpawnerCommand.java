package me.better.darkcore.spawner.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.spawner.gui.SpawnerBrowser;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class SpawnerCommand implements CommandExecutor, TabCompleter {
   private final SpawnerModule module;

   public SpawnerCommand(SpawnerModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
         if (!(sender instanceof Player player)) sender.sendMessage("Use /spawners list in-game.");
         else if (args.length > 2) sender.sendMessage("/spawners list [player]");
         else if (args.length == 2) {
            org.bukkit.OfflinePlayer owner = Bukkit.getPlayerExact(args[1]);
            if (owner == null) owner = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (owner == null) sender.sendMessage(module.getConfig().getMessage("player-not-found", Map.of("%player%", args[1])));
            else SpawnerBrowser.open(module, player, 0, owner.getUniqueId());
         } else SpawnerBrowser.open(this.module, player, 0, null);
         return true;
      } else {
         String var5 = args[0].toLowerCase();
         switch (var5) {
            case "give":
               this.handleGive(sender, args);
               break;
            case "reload":
               this.handleReload(sender);
               break;
            default:
               sender.sendMessage(this.module.getConfig().getMessage("usage-main"));
         }

         return true;
      }
   }

   private void handleGive(CommandSender sender, String[] args) {
      if (!sender.hasPermission("darkcore.spawner.admin")) {
         sender.sendMessage(this.module.getConfig().getMessage("no-permission"));
      } else if (args.length < 3) {
         sender.sendMessage(this.module.getConfig().getMessage("usage-give"));
      } else {
         Player target = Bukkit.getPlayerExact(args[1]);
         if (target == null) {
            sender.sendMessage(this.module.getConfig().getMessage("player-not-found", Map.of("%player%", args[1])));
         } else {
            MobDefinition mob = this.module.getMobRegistry().get(args[2]).orElse(null);
            if (mob == null) {
               sender.sendMessage(this.module.getConfig().getMessage("invalid-mob", Map.of("%types%", this.validTypes())));
            } else {
               int amount = 1;
               if (args.length >= 4) {
                  try {
                     amount = Math.max(1, Integer.parseInt(args[3]));
                  } catch (NumberFormatException var10) {
                  }
               }

               ItemStack item = this.module.getItemFactory().build(mob, amount);
               Map<Integer, ItemStack> leftover = target.getInventory().addItem(new ItemStack[]{item});

               for (ItemStack overflow : leftover.values()) {
                  DarkGuards.drop(target.getWorld(), target.getLocation(), overflow);
               }

               sender.sendMessage(
                  this.module
                     .getConfig()
                     .getMessage("gave-spawner", Map.of("%amount%", String.valueOf(amount), "%mob_type%", mob.getName(), "%player%", target.getName()))
               );
            }
         }
      }
   }

   private void handleReload(CommandSender sender) {
      if (!sender.hasPermission("darkcore.spawner.admin")) {
         sender.sendMessage(this.module.getConfig().getMessage("no-permission"));
      } else {
         this.module.reload();
         sender.sendMessage(this.module.getConfig().getMessage("reload"));
      }
   }

   private String validTypes() {
      return String.join(", ", this.module.getMobRegistry().getAll().keySet());
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> out = new ArrayList<>();
      if (!sender.hasPermission("darkcore.spawner.admin")) {
         return out;
      } else {
         if (args.length == 1) {
            for (String option : List.of("list", "give", "reload")) {
               if (option.startsWith(args[0].toLowerCase())) {
                  out.add(option);
               }
            }
         } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("list"))) {
            for (Player online : Bukkit.getOnlinePlayers()) {
               if (online.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                  out.add(online.getName());
               }
            }
         } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            for (String mobId : this.module.getMobRegistry().getAll().keySet()) {
               if (mobId.startsWith(args[2].toLowerCase())) {
                  out.add(mobId);
               }
            }
         }

         return out;
      }
   }
}
