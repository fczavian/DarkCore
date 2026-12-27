package me.better.darkcore.essentials.command;

import me.better.darkcore.util.LegacyWorldLocations;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.util.TeleportBypass;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class TeleportCommand implements CommandExecutor, TabCompleter {
   private final EssentialsModule module;

   public TeleportCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String var5 = command.getName().toLowerCase();
      switch (var5) {
         case "tp":
            this.tp(sender, args);
            break;
         case "tphere":
            this.tphere(sender, args);
            break;
         case "tpall":
            this.tpall(sender);
            break;
         case "back":
            this.back(sender);
            break;
         case "spawn":
            this.spawn(sender, args);
            break;
         case "setspawn":
            this.setspawn(sender);
            break;
         case "otp":
            this.otp(sender, args);
            break;
         case "warp":
            this.warp(sender, args);
            break;
         case "setwarp":
            this.setwarp(sender, args);
            break;
         case "delwarp":
            this.delwarp(sender, args);
            break;
         case "warps":
            this.warps(sender);
            break;
         case "world":
            this.world(sender, args);
            break;
         case "worlds":
            this.worlds(sender);
            break;
         default:
            return false;
      }

      return true;
   }

   private void tp(CommandSender sender, String[] args) {
      if (args.length == 1) {
         if (sender instanceof Player player) {
            Player target = this.module.visiblePlayer(sender, args[0]);
            if (target == null) {
               sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
            } else {
               TeleportBypass.adminTeleport(this.module.getPlugin(), player, target);
               player.sendMessage(this.module.getMessages().get("tp-self", Map.of("%player%", target.getName())));
            }
         } else {
            sender.sendMessage(this.module.getMessages().get("player-only"));
         }
      } else if (args.length >= 2) {
         Player from = this.module.visiblePlayer(sender, args[0]);
         Player to = this.module.visiblePlayer(sender, args[1]);
         if (from == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         } else if (to == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[1])));
         } else {
            TeleportBypass.adminTeleport(this.module.getPlugin(), from, to);
            sender.sendMessage(this.module.getMessages().get("tp-other", Map.of("%player%", from.getName(), "%target%", to.getName())));
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/tp <player> [target]")));
      }
   }

   private void tphere(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         if (args.length < 1) {
            sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/tphere <player>")));
         } else {
            Player target = this.module.visiblePlayer(sender, args[0]);
            if (target == null) {
               sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
            } else {
               TeleportBypass.adminTeleport(this.module.getPlugin(), target, player);
               sender.sendMessage(this.module.getMessages().get("tp-here", Map.of("%player%", target.getName())));
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void tpall(CommandSender sender) {
      if (sender instanceof Player player) {
         for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.getUniqueId().equals(player.getUniqueId()) && module.canView(sender, online)) {
               TeleportBypass.adminTeleport(this.module.getPlugin(), online, player);
            }
         }

         sender.sendMessage(this.module.getMessages().get("tp-all"));
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void back(CommandSender sender) {
      if (sender instanceof Player player) {
         Location location = this.module.getTeleportService().getBack(player);
         if (location == null) {
            player.sendMessage(this.module.getMessages().get("back-no-location"));
         } else {
            this.module.getTeleportService().teleportWithDelay(player, location, "back-success", "teleport-failed", Map.of());
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void spawn(CommandSender sender, String[] args) {
      Location spawn = this.module.getLocationStorage().getSpawn();
      if (spawn == null) {
         sender.sendMessage(this.module.getMessages().get("spawn-not-set"));
      } else if (args.length >= 1) {
         Player target = this.module.visiblePlayer(sender, args[0]);
         if (target == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         } else {
            TeleportBypass.adminTeleport(this.module.getPlugin(), target, spawn);
            target.sendMessage(this.module.getMessages().get("spawn-teleport"));
         }
      } else if (sender instanceof Player player) {
         this.module.getTeleportService().teleportWithDelay(player, spawn, "spawn-teleport", "teleport-failed", Map.of());
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void setspawn(CommandSender sender) {
      if (sender instanceof Player player) {
         this.module.getLocationStorage().setSpawn(player.getLocation());
         player.sendMessage(this.module.getMessages().get("spawn-set"));
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void otp(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("otp-usage"));
      } else if (sender instanceof Player player) {
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
         Player online = target.getPlayer();
         if (online == null ? !target.hasPlayedBefore() : !module.canView(sender, online)) {
            sender.sendMessage(this.module.getMessages().get("otp-never-joined", Map.of("%player%", args[0])));
         } else {
            Location location = this.module.getDataStorage().getLastLocation(target.getUniqueId());
            if (location == null) {
               sender.sendMessage(this.module.getMessages().get("otp-no-location", Map.of("%player%", args[0])));
            } else {
               TeleportBypass.adminTeleport(this.module.getPlugin(), player, location);
               player.sendMessage(this.module.getMessages().get("otp-success", Map.of("%player%", target.getName() != null ? target.getName() : args[0])));
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void warp(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/warp <name>")));
      } else if (sender instanceof Player player) {
         if (!this.module.getLocationStorage().hasWarp(args[0])) {
            player.sendMessage(this.module.getMessages().get("warp-not-found", Map.of("%warp%", args[0])));
         } else {
            Location location = this.module.getLocationStorage().getWarp(args[0]);
            if (location != null && location.getWorld() != null) {
               this.module.getTeleportService().teleportWithDelay(player, location, "warp-teleport", "teleport-failed", Map.of("%warp%", args[0]));
            } else {
               player.sendMessage(this.module.getMessages().get("world-not-found", Map.of("%world%", "?")));
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void setwarp(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/setwarp <name>")));
      } else if (sender instanceof Player player) {
         String name = args[0];
         if (!name.matches("[A-Za-z0-9_-]{1,32}")) {
            player.sendMessage(this.module.getMessages().get("warp-name-invalid"));
         } else if (this.module.getLocationStorage().hasWarp(name)) {
            player.sendMessage(this.module.getMessages().get("warp-already-exists", Map.of("%warp%", name)));
         } else {
            this.module.getLocationStorage().setWarp(name, player.getLocation());
            player.sendMessage(this.module.getMessages().get("warp-set", Map.of("%warp%", name)));
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void delwarp(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/delwarp <name>")));
      } else if (!this.module.getLocationStorage().hasWarp(args[0])) {
         sender.sendMessage(this.module.getMessages().get("warp-not-found", Map.of("%warp%", args[0])));
      } else {
         this.module.getLocationStorage().deleteWarp(args[0]);
         sender.sendMessage(this.module.getMessages().get("warp-deleted", Map.of("%warp%", args[0])));
      }
   }

   private void warps(CommandSender sender) {
      Set<String> names = this.module.getLocationStorage().getWarpNames();
      if (names.isEmpty()) {
         sender.sendMessage(this.module.getMessages().get("warp-list-empty"));
      } else {
         sender.sendMessage(this.module.getMessages().get("warp-list-header"));

         for (String name : names) {
            sender.sendMessage(this.module.getMessages().get("warp-list-entry", Map.of("%warp%", name)));
         }
      }
   }

   private void world(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/world <world> [player]")));
      } else {
         World world = LegacyWorldLocations.resolve(args[0]);
         if (world == null) {
            sender.sendMessage(this.module.getMessages().get("world-not-found", Map.of("%world%", args[0])));
         } else {
            Location destination = LegacyWorldLocations.destination(world);
            if (args.length >= 2) {
               Player target = this.module.visiblePlayer(sender, args[1]);
               if (target == null) {
                  sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[1])));
               } else {
                  TeleportBypass.adminTeleport(this.module.getPlugin(), target, destination);
                  target.sendMessage(this.module.getMessages().get("world-teleport", Map.of("%world%", LegacyWorldLocations.display(world))));
                  if (!(sender instanceof Player senderPlayer && senderPlayer.getUniqueId().equals(target.getUniqueId()))) {
                     sender.sendMessage(this.module.getMessages().get("world-teleport-other", Map.of("%player%", target.getName(), "%world%", world.getName())));
                  }
               }
            } else if (sender instanceof Player player) {
               TeleportBypass.adminTeleport(this.module.getPlugin(), player, destination);
               player.sendMessage(this.module.getMessages().get("world-teleport", Map.of("%world%", LegacyWorldLocations.display(world))));
            } else {
               sender.sendMessage(this.module.getMessages().get("player-only"));
            }
         }
      }
   }

   private void worlds(CommandSender sender) {
      sender.sendMessage(this.module.getMessages().get("world-list-header"));

      for (World world : Bukkit.getWorlds()) {
         sender.sendMessage(this.module.getMessages().get("world-list-entry", Map.of("%world%", LegacyWorldLocations.display(world))));
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      String label = command.getName().toLowerCase();
      if (label.equals("world")) {
         if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return Bukkit.getWorlds().stream().map(LegacyWorldLocations::display).filter(n -> n.toLowerCase().startsWith(partial)).collect(Collectors.toList());
         } else if (args.length == 2) {
            String partial = args[1].toLowerCase();
            return Bukkit.getOnlinePlayers()
               .stream()
               .filter(p -> module.canView(sender, p)).map(Player::getName)
               .filter(n -> n.toLowerCase().startsWith(partial))
               .collect(Collectors.toList());
         } else {
            return new ArrayList<>();
         }
      } else if (label.equals("tp") && args.length == 2) {
         String second = args[1].toLowerCase();
         return Bukkit.getOnlinePlayers()
            .stream()
            .filter(p -> module.canView(sender, p)).map(Player::getName)
            .filter(n -> n.toLowerCase().startsWith(second) && !n.equalsIgnoreCase(args[0]))
            .collect(Collectors.toList());
      } else if (args.length != 1) {
         return new ArrayList<>();
      } else {
         String partial = args[0].toLowerCase();
         switch (label) {
            case "tp":
            case "tphere":
            case "spawn":
            case "otp":
               return Bukkit.getOnlinePlayers()
                  .stream()
                  .filter(p -> module.canView(sender, p)).map(Player::getName)
                  .filter(n -> n.toLowerCase().startsWith(partial))
                  .collect(Collectors.toList());
            case "warp":
            case "delwarp":
               return this.module.getLocationStorage().getWarpNames().stream().filter(n -> n.toLowerCase().startsWith(partial)).collect(Collectors.toList());
            default:
               return new ArrayList<>();
         }
      }
   }
}
