package me.better.darkcore.homes.command;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.homes.Home;
import me.better.darkcore.homes.HomeModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class HomeCommand implements CommandExecutor, TabCompleter {
   private final HomeModule module;

   public HomeCommand(HomeModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String var5 = command.getName().toLowerCase();
      switch (var5) {
         case "sethome":
            this.handleSetHome(sender, args);
            break;
         case "delhome":
            this.handleDelHome(sender, args);
            break;
         default:
            this.handleHome(sender, args);
      }

      return true;
   }

   private void handleHome(CommandSender sender, String[] args) {
      if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
         if (!sender.hasPermission("darkcore.homes.admin")) {
            this.sendNoPermission(sender);
         } else {
            this.module.reload();
            sender.sendMessage(this.module.getMessages().get("home-console-reloaded"));
         }
      } else if (args.length > 0 && args[0].equalsIgnoreCase("viewhome")) {
         if (!sender.hasPermission("darkcore.homes.admin")) {
            this.sendNoPermission(sender);
         } else if (args.length < 2) {
            sender.sendMessage(this.module.getMessages().get("home-admin-usage"));
         } else {
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
            List<Home> homes = this.module.getStorage().getHomes(target.getUniqueId());
            if (homes.isEmpty()) {
               sender.sendMessage(this.module.getMessages().get("home-player-not-found"));
            } else if (args.length >= 3) {
               this.teleportToPlayerHome(sender, target, homes, args[2]);
            } else {
               String targetName = target.getName() != null ? target.getName() : args[1];

               for (Home home : homes) {
                  this.sendHomeLine(sender, targetName, home);
               }
            }
         }
      } else if (sender instanceof Player player) {
         if (!player.hasPermission("darkcore.homes.use")) {
            this.sendNoPermission(sender);
         } else if (args.length == 0) {
            this.module.getConfig().getSound("ui-open").play(player);
            player.openInventory(this.module.getMenuGui().build(player, 0));
         } else {
            Integer number = this.parseNumber(args[0]);
            if (number == null) {
               sender.sendMessage(this.module.getMessages().get("home-console-usage"));
            } else {
               this.module.getHomeService().teleportToHome(player, number);
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("home-console-only-players"));
      }
   }

   private void handleSetHome(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         if (!player.hasPermission("darkcore.homes.use")) {
            this.sendNoPermission(sender);
         } else {
            int slot = 0;
            if (args.length > 0) {
               Integer number = this.parseNumber(args[0]);
               if (number == null) {
                  return;
               }

               slot = number;
            }

            this.module.getHomeService().setHome(player, slot);
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("home-console-only-players"));
      }
   }

   private void handleDelHome(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         if (!player.hasPermission("darkcore.homes.use")) {
            this.sendNoPermission(sender);
         } else if (args.length >= 1) {
            Integer number = this.parseNumber(args[0]);
            if (number != null) {
               this.module.getHomeService().deleteHome(player, number);
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("home-console-only-players"));
      }
   }

   private void sendHomeLine(CommandSender sender, String targetName, Home home) {
      String coords = "#" + home.getSlot() + " - " + home.getWorld() + " " + (int)home.getX() + ", " + (int)home.getY() + ", " + (int)home.getZ();
      if (!(sender instanceof Player)) {
         sender.sendMessage(coords);
      } else {
         Component line = ((TextComponent)Component.text(coords, NamedTextColor.GRAY)
               .clickEvent(ClickEvent.runCommand("/home viewhome " + targetName + " " + home.getSlot())))
            .hoverEvent(HoverEvent.showText(Component.text("Click to teleport", NamedTextColor.YELLOW)));
         sender.sendMessage(line);
      }
   }

   private void teleportToPlayerHome(CommandSender sender, OfflinePlayer target, List<Home> homes, String rawNumber) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(this.module.getMessages().get("home-console-only-players"));
      } else {
         Integer number = this.parseNumber(rawNumber);
         Home match = null;
         if (number != null) {
            for (Home home : homes) {
               if (home.getSlot() == number) {
                  match = home;
                  break;
               }
            }
         }

         if (match == null) {
            sender.sendMessage(this.module.getMessages().get("home-not-found"));
         } else {
            Location destination = match.toLocation();
            if (destination == null) {
               sender.sendMessage(this.module.getMessages().get("home-not-found"));
            } else {
               this.module.getTeleportService().teleportWithDelay(player, destination);
            }
         }
      }
   }

   private void sendNoPermission(CommandSender sender) {
      sender.sendMessage(this.module.getMessages().get("home-console-no-permission"));
   }

   private Integer parseNumber(String raw) {
      try {
         return Integer.parseInt(raw);
      } catch (NumberFormatException var3) {
         return null;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> result = new ArrayList<>();
      if (command.getName().equalsIgnoreCase("home") && args.length == 1) {
         if (sender.hasPermission("darkcore.homes.admin")) {
            if ("reload".startsWith(args[0].toLowerCase())) {
               result.add("reload");
            }

            if ("viewhome".startsWith(args[0].toLowerCase())) {
               result.add("viewhome");
            }
         }

         this.addHomeNumbers(sender, result, args[0]);
      } else if (command.getName().equalsIgnoreCase("home")
         && args.length == 2
         && args[0].equalsIgnoreCase("viewhome")
         && sender.hasPermission("darkcore.homes.admin")) {
         for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
               result.add(player.getName());
            }
         }
      } else if (command.getName().equalsIgnoreCase("home")
         && args.length == 3
         && args[0].equalsIgnoreCase("viewhome")
         && sender.hasPermission("darkcore.homes.admin")) {
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);

         for (Home home : this.module.getStorage().getHomes(target.getUniqueId())) {
            String slot = String.valueOf(home.getSlot());
            if (slot.startsWith(args[2])) {
               result.add(slot);
            }
         }
      } else if (!command.getName().equalsIgnoreCase("home") && args.length == 1) {
         this.addHomeNumbers(sender, result, args[0]);
      }

      return result;
   }

   private void addHomeNumbers(CommandSender sender, List<String> result, String prefix) {
      if (sender instanceof Player player) {
         for (int i = 0; i < this.module.getConfig().getMaxHomes(player); i++) {
            if (String.valueOf(i).startsWith(prefix)) {
               result.add(String.valueOf(i));
            }
         }
      }
   }
}
