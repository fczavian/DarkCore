package me.better.darkcore.gems;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** /gems give <player> [amount] | /gems reload */
final class GemsCommand implements CommandExecutor, TabCompleter {
   private final GemsModule module;

   GemsCommand(GemsModule module) {
      this.module = module;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("darkcore.gems.admin")) {
         sender.sendMessage(this.module.message("no-permission"));
         return true;
      }
      String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
      switch (sub) {
         case "give" -> this.give(sender, args);
         case "reload" -> {
            this.module.reload();
            sender.sendMessage(this.module.message("reloaded"));
         }
         default -> sender.sendMessage(this.module.message("usage"));
      }
      return true;
   }

   private void give(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(this.module.message("usage"));
         return;
      }
      Player target = Bukkit.getPlayerExact(args[1]);
      if (target == null) {
         sender.sendMessage(this.module.message("player-not-found", Map.of("<player>", args[1])));
         return;
      }
      int amount = 1;
      if (args.length >= 3) {
         try {
            amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
         } catch (NumberFormatException ignored) {
            amount = 1;
         }
      }
      ItemStack gem = this.module.createPuffGem(amount);
      final int given = amount;
      target.getScheduler().run(this.module.getPlugin(), task -> {
         for (ItemStack overflow : target.getInventory().addItem(gem).values()) {
            DarkGuards.drop(target.getWorld(), target.getLocation(), overflow);
         }
         target.sendMessage(this.module.message("received", Map.of("<amount>", String.valueOf(given))));
      }, null);
      sender.sendMessage(this.module.message("given", Map.of("<amount>", String.valueOf(given), "<player>", target.getName())));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission("darkcore.gems.admin")) {
         return List.of();
      }
      Stream<String> options;
      if (args.length == 1) {
         options = Stream.of("give", "reload");
      } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
         options = Bukkit.getOnlinePlayers().stream().map(Player::getName);
      } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
         options = Stream.of("1", "8", "16", "64");
      } else {
         return List.of();
      }
      String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
      return options.filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
   }
}
