package me.better.darkcore.essentials.command;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.util.DarkGuards;
import me.better.darkcore.invrestore.InventoryRestoreModule;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

public class UtilityCommand implements CommandExecutor, TabCompleter {
   private final EssentialsModule module;

   public UtilityCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String var5 = command.getName().toLowerCase();
      switch (var5) {
         case "hat":
            this.hat(sender);
            break;
         case "enderchest":
            this.enderchest(sender, args);
            break;
         case "feed":
            this.feed(sender, args);
            break;
         case "heal":
            this.heal(sender, args);
            break;
         case "clear":
            if (args.length > 1 || (args.length == 1 && args[0].startsWith("@"))) {
               return Bukkit.dispatchCommand(sender, "minecraft:clear " + String.join(" ", args));
            }
            this.clearinventory(sender, args);
            break;
         case "clearinventory":
            if (args.length > 1) return false;
            this.clearinventory(sender, args);
            break;
         case "whois":
            this.whois(sender, args);
            break;
         case "repair":
            this.repair(sender);
            break;
         case "repairall":
            this.repairall(sender);
            break;
         case "gamemode":
            this.gamemode(sender, args);
            break;
         case "gmc":
            this.gamemodeShortcut(sender, GameMode.CREATIVE, args);
            break;
         case "gms":
            this.gamemodeShortcut(sender, GameMode.SURVIVAL, args);
            break;
         case "gmsp":
            this.gamemodeShortcut(sender, GameMode.SPECTATOR, args);
            break;
         case "god":
            this.god(sender, args);
            break;
         case "fly":
            this.fly(sender, args);
            break;
         case "flyspeed":
            this.flyspeed(sender, args);
            break;
         case "vanish":
            this.vanish(sender);
            break;
         default:
            return false;
      }

      return true;
   }

   private void hat(CommandSender sender) {
      if (sender instanceof Player player) {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && !hand.getType().isAir()) {
            ItemStack currentHelmet = player.getInventory().getHelmet();
            player.getInventory().setHelmet(hand.clone());
            player.getInventory().setItemInMainHand(currentHelmet);
            player.sendMessage(this.module.getMessages().get("hat-success"));
         } else {
            player.sendMessage(this.module.getMessages().get("hat-fail"));
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void enderchest(CommandSender sender, String[] args) {
      args = DarkGuards.enderArgs(sender, args);
      if (sender instanceof Player player) {
         if (args.length >= 1) {
            Player target = this.module.visiblePlayer(sender, args[0]);
            if (target == null) {
               sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
            } else {
               player.openInventory(target.getEnderChest());
               player.sendMessage(this.module.getMessages().get("enderchest-opened-other", Map.of("%player%", target.getName())));
            }
         } else {
            player.openInventory(player.getEnderChest());
            player.sendMessage(this.module.getMessages().get("enderchest-opened"));
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void feed(CommandSender sender, String[] args) {
      if (args.length >= 1) {
         Player target = this.module.visiblePlayer(sender, args[0]);
         if (target == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         } else {
            target.setFoodLevel(20);
            target.setSaturation(20.0F);
            sender.sendMessage(this.module.getMessages().get("feed-other", Map.of("%player%", target.getName())));
            if (!(sender instanceof Player p && p.getUniqueId().equals(target.getUniqueId()))) {
               target.sendMessage(this.module.getMessages().get("feed-by-other", Map.of("%player%", sender.getName())));
            }
         }
      } else if (sender instanceof Player player) {
         player.setFoodLevel(20);
         player.setSaturation(20.0F);
         player.sendMessage(this.module.getMessages().get("feed-self"));
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void heal(CommandSender sender, String[] args) {
      if (args.length >= 1) {
         Player target = this.module.visiblePlayer(sender, args[0]);
         if (target == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         } else {
            target.setHealth(target.getMaxHealth());
            target.setFoodLevel(20);
            sender.sendMessage(this.module.getMessages().get("heal-other", Map.of("%player%", target.getName())));
            if (!(sender instanceof Player p && p.getUniqueId().equals(target.getUniqueId()))) {
               target.sendMessage(this.module.getMessages().get("heal-by-other", Map.of("%player%", sender.getName())));
            }
         }
      } else if (sender instanceof Player player) {
         player.setHealth(player.getMaxHealth());
         player.setFoodLevel(20);
         player.sendMessage(this.module.getMessages().get("heal-self"));
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void clearinventory(CommandSender sender, String[] args) {
      if (args.length == 0 && !(sender instanceof Player)) {
         sender.sendMessage(this.module.getMessages().get("player-only"));
         return;
      }
      Player target = args.length == 0 ? (Player) sender : this.module.visiblePlayer(sender, args[0]);
      if (target == null) {
         sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         return;
      }
      Runnable clear = () -> {
         target.getInventory().clear();
         if (sender == target) {
            target.sendMessage(this.module.getMessages().get("clearinventory-self"));
         } else {
            sender.sendMessage(this.module.getMessages().get("clearinventory-other", Map.of("%player%", target.getName())));
            target.sendMessage(this.module.getMessages().get("clearinventory-by-other", Map.of("%player%", sender.getName())));
         }
      };
      var backups = DarkGuards.module("invrestore", InventoryRestoreModule.class);
      if (backups != null) backups.clearWithBackup(sender, target, clear);
      else clear.run();
   }

   private void whois(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("whois-usage"));
      } else {
         Player target = this.module.visiblePlayer(sender, args[0]);
         if (target == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         } else {
            String ip = target.getAddress() != null ? target.getAddress().getAddress().getHostAddress() : "unknown";
            String location = String.format(
               "%s (%.0f, %.0f, %.0f)", target.getWorld().getName(), target.getLocation().getX(), target.getLocation().getY(), target.getLocation().getZ()
            );
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player%", target.getName());
            placeholders.put("%uuid%", target.getUniqueId().toString());
            placeholders.put("%ip%", ip);
            placeholders.put("%location%", location);
            placeholders.put("%gamemode%", target.getGameMode().name());
            placeholders.put("%health%", String.format("%.1f", target.getHealth()));
            placeholders.put("%hunger%", String.valueOf(target.getFoodLevel()));
            placeholders.put("%fly%", target.getAllowFlight() ? "&aYes" : "&cNo");
            placeholders.put("%god%", this.module.isGod(target.getUniqueId()) ? "&aYes" : "&cNo");
            placeholders.put("%vanish%", this.module.isVanished(target.getUniqueId()) ? "&aYes" : "&cNo");
            placeholders.put("%alts%", this.module.getModerationService().formatAltsInline(target.getUniqueId()));

            for (String line : this.module.getMessages().getLines("whois-info", placeholders)) {
               sender.sendMessage(line);
            }
         }
      }
   }

   private void repair(CommandSender sender) {
      if (sender instanceof Player player) {
         ItemStack item = player.getInventory().getItemInMainHand();
         if (item == null || item.getType().isAir()) {
            player.sendMessage(this.module.getMessages().get("repair-no-item"));
         } else if (!this.repairItem(item)) {
            player.sendMessage(this.module.getMessages().get("repair-not-repairable"));
         } else {
            player.sendMessage(this.module.getMessages().get("repair-success"));
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void repairall(CommandSender sender) {
      if (sender instanceof Player player) {
         boolean any = false;

         for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && this.repairItem(item)) {
               any = true;
            }
         }

         player.sendMessage(this.module.getMessages().get(any ? "repair-all-success" : "repair-all-none"));
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private boolean repairItem(ItemStack item) {
      if (item.getItemMeta() instanceof Damageable damageable && item.getType().getMaxDurability() > 0) {
         damageable.setDamage(0);
         item.setItemMeta(damageable);
         return true;
      } else {
         return false;
      }
   }

   private void gamemode(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/gamemode <mode> [player]")));
      } else {
         GameMode mode = this.parseGameMode(args[0]);
         if (mode != null && !this.canUseGameMode(sender, mode)) {
            sender.sendMessage(this.module.getMessages().get("no-permission"));
         } else if (mode == null) {
            sender.sendMessage(this.module.getMessages().get("gamemode-invalid", Map.of("%mode%", args[0])));
         } else if (args.length >= 2) {
            Player target = this.module.visiblePlayer(sender, args[1]);
            if (target == null) {
               sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[1])));
            } else {
               target.setGameMode(mode);
               sender.sendMessage(this.module.getMessages().get("gamemode-set-other", Map.of("%mode%", mode.name(), "%player%", target.getName())));
            }
         } else if (sender instanceof Player player) {
            player.setGameMode(mode);
            player.sendMessage(this.module.getMessages().get("gamemode-set", Map.of("%mode%", mode.name())));
         } else {
            sender.sendMessage(this.module.getMessages().get("player-only"));
         }
      }
   }

   private void gamemodeShortcut(CommandSender sender, GameMode mode, String[] args) {
      if (!this.canUseGameMode(sender, mode)) {
         sender.sendMessage(this.module.getMessages().get("no-permission"));
      } else if (args.length >= 1) {
         Player target = this.module.visiblePlayer(sender, args[0]);
         if (target == null) {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         } else {
            target.setGameMode(mode);
            sender.sendMessage(this.module.getMessages().get("gamemode-set-other", Map.of("%mode%", mode.name(), "%player%", target.getName())));
         }
      } else if (sender instanceof Player player) {
         player.setGameMode(mode);
         player.sendMessage(this.module.getMessages().get("gamemode-set", Map.of("%mode%", mode.name())));
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private boolean canUseGameMode(CommandSender sender, GameMode mode) {
      return sender.hasPermission("darkcore.essentials.gamemode." + mode.name().toLowerCase());
   }

   private GameMode parseGameMode(String input) {
      String var2 = input.toLowerCase();

      return switch (var2) {
         case "0", "survival", "s" -> GameMode.SURVIVAL;
         case "1", "creative", "c" -> GameMode.CREATIVE;
         case "2", "adventure", "a" -> GameMode.ADVENTURE;
         case "3", "spectator", "sp" -> GameMode.SPECTATOR;
         default -> null;
      };
   }

   private void god(CommandSender sender, String[] args) {
      Player target;
      boolean self;
      if (args.length >= 1) {
         target = this.module.visiblePlayer(sender, args[0]);
         self = false;
      } else {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(this.module.getMessages().get("player-only"));
            return;
         }

         target = player;
         self = true;
      }

      if (target == null) {
         sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args.length >= 1 ? args[0] : "?")));
      } else {
         boolean now = !this.module.isGod(target.getUniqueId());
         this.module.setGod(target.getUniqueId(), now);
         if (self) {
            target.sendMessage(this.module.getMessages().get(now ? "god-enabled" : "god-disabled"));
         } else {
            sender.sendMessage(this.module.getMessages().get(now ? "god-enabled-other" : "god-disabled-other", Map.of("%player%", target.getName())));
         }
      }
   }

   private void fly(CommandSender sender, String[] args) {
      Player target;
      boolean self;
      if (args.length >= 1) {
         target = this.module.visiblePlayer(sender, args[0]);
         self = false;
      } else {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(this.module.getMessages().get("player-only"));
            return;
         }

         target = player;
         self = true;
      }

      if (target == null) {
         sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args.length >= 1 ? args[0] : "?")));
      } else {
         boolean now = !target.getAllowFlight();
         target.setAllowFlight(now);
         if (!now) {
            target.setFlying(false);
         }

         if (self) {
            target.sendMessage(this.module.getMessages().get(now ? "fly-enabled" : "fly-disabled"));
         } else {
            sender.sendMessage(this.module.getMessages().get(now ? "fly-enabled-other" : "fly-disabled-other", Map.of("%player%", target.getName())));
         }
      }
   }

   private void flyspeed(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/flyspeed <1-10> [player]")));
      } else {
         int speed;
         try {
            speed = Integer.parseInt(args[0]);
         } catch (NumberFormatException var7) {
            sender.sendMessage(this.module.getMessages().get("invalid-number", Map.of("%value%", args[0])));
            return;
         }

         int max = this.module.getConfig().getFlyMaxSpeed();
         if (speed >= 1 && speed <= max) {
            float bukkitSpeed = speed / 10.0F;
            if (args.length >= 2) {
               Player target = this.module.visiblePlayer(sender, args[1]);
               if (target == null) {
                  sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[1])));
               } else {
                  target.setFlySpeed(bukkitSpeed);
                  sender.sendMessage(
                     this.module.getMessages().get("flyspeed-set-other", Map.of("%speed%", String.valueOf(speed), "%player%", target.getName()))
                  );
               }
            } else if (sender instanceof Player player) {
               player.setFlySpeed(bukkitSpeed);
               player.sendMessage(this.module.getMessages().get("flyspeed-set", Map.of("%speed%", String.valueOf(speed))));
            } else {
               sender.sendMessage(this.module.getMessages().get("player-only"));
            }
         } else {
            sender.sendMessage(this.module.getMessages().get("flyspeed-invalid"));
         }
      }
   }

   private void vanish(CommandSender sender) {
      if (sender instanceof Player player) {
         boolean now = !this.module.isVanished(player.getUniqueId());
         this.module.setVanished(player, now);
         player.sendMessage(this.module.getMessages().get(now ? "vanish-enabled" : "vanish-disabled"));
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      String name = command.getName().toLowerCase();
      String partial = args.length > 0 ? args[args.length - 1].toLowerCase() : "";

      return switch (name) {
         case "enderchest", "feed", "heal", "clear", "clearinventory", "whois", "god", "fly", "gmc", "gms", "gmsp" -> args.length == 1
            ? onlinePlayers(sender, partial)
            : List.of();
         case "gamemode" -> {
            switch (args.length) {
               case 1:
                  yield startsWith(List.of("survival", "creative", "adventure", "spectator"), partial);
               case 2:
                  yield onlinePlayers(sender, partial);
               default:
                  yield List.of();
            }
         }
         case "flyspeed" -> {
            switch (args.length) {
               case 1:
                  yield startsWith(List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"), partial);
               case 2:
                  yield onlinePlayers(sender, partial);
               default:
                  yield List.of();
            }
         }
         default -> List.of();
      };
   }

   private List<String> onlinePlayers(CommandSender sender, String partial) {
      return Bukkit.getOnlinePlayers().stream().filter(p -> module.canView(sender, p)).map(Player::getName).filter(n -> n.toLowerCase().startsWith(partial)).collect(Collectors.toList());
   }

   private static List<String> startsWith(List<String> options, String partial) {
      return options.stream().filter(o -> o.startsWith(partial)).collect(Collectors.toList());
   }
}
