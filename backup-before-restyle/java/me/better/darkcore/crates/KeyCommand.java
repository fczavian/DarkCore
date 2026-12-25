package me.better.darkcore.crates;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class KeyCommand implements CommandExecutor, TabCompleter {
   private static final List<String> PLAYER_SUBCOMMANDS = Arrays.asList("balance");
   private static final List<String> ADMIN_SUBCOMMANDS = Arrays.asList(
      "create", "delete", "give", "set", "remove", "reset", "giveall", "setphysical", "setitem"
   );
   private final CrateModule module;

   public KeyCommand(CrateModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 0) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
         return true;
      } else {
         String sub = args[0].toLowerCase();
         if (sub.equals("balance")) {
            this.handleBalance(sender, args);
            return true;
         } else if (!sender.hasPermission("darkcore.crate.admin")) {
            sender.sendMessage(this.module.getMessages().get("no-permission"));
            return true;
         } else {
            switch (sub) {
               case "create":
                  this.handleCreate(sender, args);
                  break;
               case "delete":
                  this.handleDelete(sender, args);
                  break;
               case "give":
                  this.handleGive(sender, args);
                  break;
               case "set":
                  this.handleSet(sender, args);
                  break;
               case "remove":
                  this.handleRemove(sender, args);
                  break;
               case "reset":
                  this.handleReset(sender, args);
                  break;
               case "giveall":
                  this.handleGiveAll(sender, args);
                  break;
               case "setphysical":
                  this.handleSetPhysical(sender, args);
                  break;
               case "setitem":
                  this.handleSetItem(sender, args);
                  break;
               default:
                  sender.sendMessage(this.module.getMessages().get("key-usage"));
            }

            return true;
         }
      }
   }

   private void handleCreate(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         String name = args[1];
         if (this.module.getKeyRegistry().exists(name)) {
            sender.sendMessage(this.module.getMessages().get("key-exists"));
         } else {
            String displayName = args.length > 2 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : name;
            this.module.getKeyRegistry().create(name, displayName);
            sender.sendMessage(this.module.getMessages().get("key-created", Map.of("%key%", name)));
         }
      }
   }

   private void handleDelete(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         String name = args[1];
         if (!this.module.getKeyRegistry().exists(name)) {
            sender.sendMessage(this.module.getMessages().get("key-not-found"));
         } else {
            this.module.getKeyRegistry().delete(name);
            sender.sendMessage(this.module.getMessages().get("key-deleted", Map.of("%key%", name)));
         }
      }
   }

   private void handleGive(CommandSender sender, String[] args) {
      if (args.length < 4) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         OfflinePlayer target = this.resolvePlayer(sender, args[1]);
         if (target != null) {
            String key = args[2];
            if (!this.module.getKeyRegistry().exists(key)) {
               sender.sendMessage(this.module.getMessages().get("key-not-found"));
            } else {
               int amount = this.parseAmount(sender, args[3]);
               if (amount >= 0) {
                  if (!this.module.getKeyRegistry().isPhysical(key) || target.isOnline() && target.getPlayer() != null) {
                     this.module.giveKeys(target, key, amount);
                     sender.sendMessage(this.module.getMessages().get("key-given", Map.of("%amount%", String.valueOf(amount), "%player%", target.getName())));
                     this.notifyReceived(target, key, amount);
                  } else {
                     sender.sendMessage(this.module.getMessages().get("key-physical-requires-online"));
                  }
               }
            }
         }
      }
   }

   private void handleSet(CommandSender sender, String[] args) {
      if (args.length < 4) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         OfflinePlayer target = this.resolvePlayer(sender, args[1]);
         if (target != null) {
            String key = args[2];
            if (!this.module.getKeyRegistry().exists(key)) {
               sender.sendMessage(this.module.getMessages().get("key-not-found"));
            } else if (this.module.getKeyRegistry().isPhysical(key)) {
               sender.sendMessage(this.module.getMessages().get("key-physical-no-balance"));
            } else {
               int amount = this.parseAmount(sender, args[3]);
               if (amount >= 0) {
                  this.module.getKeyStorage().setBalance(target.getUniqueId(), key, Math.min(amount, this.module.getConfig().getMaxBalance()));
                  sender.sendMessage(this.module.getMessages().get("key-set", Map.of("%player%", target.getName(), "%amount%", String.valueOf(amount))));
               }
            }
         }
      }
   }

   private void handleRemove(CommandSender sender, String[] args) {
      if (args.length < 4) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         OfflinePlayer target = this.resolvePlayer(sender, args[1]);
         if (target != null) {
            String key = args[2];
            if (!this.module.getKeyRegistry().exists(key)) {
               sender.sendMessage(this.module.getMessages().get("key-not-found"));
            } else if (this.module.getKeyRegistry().isPhysical(key)) {
               sender.sendMessage(this.module.getMessages().get("key-physical-no-balance"));
            } else {
               int amount = this.parseAmount(sender, args[3]);
               if (amount >= 0) {
                  int current = this.module.getKeyStorage().getBalance(target.getUniqueId(), key);
                  this.module.getKeyStorage().setBalance(target.getUniqueId(), key, current - amount);
                  sender.sendMessage(this.module.getMessages().get("key-removed", Map.of("%amount%", String.valueOf(amount), "%player%", target.getName())));
               }
            }
         }
      }
   }

   private void handleReset(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         OfflinePlayer target = this.resolvePlayer(sender, args[1]);
         if (target != null) {
            this.module.getKeyStorage().reset(target.getUniqueId());
            sender.sendMessage(this.module.getMessages().get("key-reset", Map.of("%player%", target.getName())));
         }
      }
   }

   private void handleGiveAll(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         String key = args[1];
         if (!this.module.getKeyRegistry().exists(key)) {
            sender.sendMessage(this.module.getMessages().get("key-not-found"));
         } else {
            int amount = this.parseAmount(sender, args[2]);
            if (amount >= 0) {
               for (Player online : Bukkit.getOnlinePlayers()) {
                  this.module.giveKeys(online, key, amount);
                  this.notifyReceived(online, key, amount);
               }

               sender.sendMessage(this.module.getMessages().get("key-given-all", Map.of("%amount%", String.valueOf(amount), "%key%", key)));
            }
         }
      }
   }

   private void handleSetPhysical(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(this.module.getMessages().get("key-usage"));
      } else {
         String key = args[1];
         if (!this.module.getKeyRegistry().exists(key)) {
            sender.sendMessage(this.module.getMessages().get("key-not-found"));
         } else {
            boolean physical = Boolean.parseBoolean(args[2]);
            this.module.getKeyRegistry().setPhysical(key, physical);
            sender.sendMessage(this.module.getMessages().get("key-physical-set", Map.of("%key%", key, "%state%", String.valueOf(physical))));
         }
      }
   }

   private void handleSetItem(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         if (args.length < 2) {
            sender.sendMessage(this.module.getMessages().get("key-usage"));
         } else {
            String key = args[1];
            if (!this.module.getKeyRegistry().exists(key)) {
               sender.sendMessage(this.module.getMessages().get("key-not-found"));
            } else {
               ItemStack hand = player.getInventory().getItemInMainHand();
               if (hand != null && !hand.getType().isAir()) {
                  this.module.getKeyRegistry().setItemTemplate(key, ItemSerializer.serialize(hand));
                  player.sendMessage(this.module.getMessages().get("key-item-set", Map.of("%key%", key)));
               } else {
                  player.sendMessage(this.module.getMessages().get("crate-hold-item"));
               }
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void handleBalance(CommandSender sender, String[] args) {
      OfflinePlayer target;
      if (args.length > 1) {
         if (!sender.hasPermission("darkcore.crate.admin")) {
            sender.sendMessage(this.module.getMessages().get("no-permission"));
            return;
         }

         target = this.resolvePlayer(sender, args[1]);
         if (target == null) {
            return;
         }
      } else {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(this.module.getMessages().get("player-only"));
            return;
         }

         target = player;
      }

      for (String line : this.module.getMessages().getLines("key-balance-header", Map.of())) {
         sender.sendMessage(line);
      }

      for (String key : this.module.getKeyRegistry().getKeyNames()) {
         String countText;
         if (this.module.getKeyRegistry().isPhysical(key)) {
            countText = target.isOnline() && target.getPlayer() != null ? String.valueOf(this.module.getKeyCount(target.getPlayer(), key)) : "N/A";
         } else {
            countText = String.valueOf(this.module.getKeyStorage().getBalance(target.getUniqueId(), key));
         }

         sender.sendMessage(
            this.module.getMessages().get("key-balance-format", Map.of("%key%", this.module.getKeyRegistry().getDisplayName(key), "%balance%", countText))
         );
      }

      for (String line : this.module.getMessages().getLines("key-balance-footer", Map.of())) {
         sender.sendMessage(line);
      }
   }

   private void notifyReceived(OfflinePlayer target, String key, int amount) {
      if (target.isOnline() && target.getPlayer() != null) {
         target.getPlayer()
            .sendMessage(
               this.module
                  .getMessages()
                  .get("key-received", Map.of("%amount%", String.valueOf(amount), "%key%", this.module.getKeyRegistry().getDisplayName(key)))
            );
      }
   }

   private OfflinePlayer resolvePlayer(CommandSender sender, String name) {
      OfflinePlayer target = Bukkit.getOfflinePlayer(name);
      if (target != null && (target.hasPlayedBefore() || target.isOnline())) {
         return target;
      } else {
         sender.sendMessage(this.module.getMessages().get("player-not-found"));
         return null;
      }
   }

   private int parseAmount(CommandSender sender, String raw) {
      try {
         int amount = Integer.parseInt(raw);
         if (amount < 0) {
            sender.sendMessage(this.module.getMessages().get("invalid-amount"));
            return -1;
         } else {
            return amount;
         }
      } catch (NumberFormatException var4) {
         sender.sendMessage(this.module.getMessages().get("invalid-amount"));
         return -1;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      boolean isAdmin = sender.hasPermission("darkcore.crate.admin");
      if (args.length == 1) {
         List<String> out = new ArrayList<>();
         List<String> all = new ArrayList<>(PLAYER_SUBCOMMANDS);
         if (isAdmin) {
            all.addAll(ADMIN_SUBCOMMANDS);
         }

         for (String sub : all) {
            if (sub.startsWith(args[0].toLowerCase())) {
               out.add(sub);
            }
         }

         return out;
      } else if (!isAdmin) {
         return new ArrayList<>();
      } else if (args.length == 2 && List.of("give", "set", "remove", "reset", "balance").contains(args[0].toLowerCase())) {
         List<String> out = new ArrayList<>();

         for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
               out.add(online.getName());
            }
         }

         return out;
      } else if (args.length == 2 && List.of("setphysical", "setitem", "delete", "giveall").contains(args[0].toLowerCase())) {
         List<String> out = new ArrayList<>();

         for (String key : this.module.getKeyRegistry().getKeyNames()) {
            if (key.startsWith(args[1].toLowerCase())) {
               out.add(key);
            }
         }

         return out;
      } else if (args.length == 3 && List.of("give", "set", "remove").contains(args[0].toLowerCase())) {
         List<String> out = new ArrayList<>();

         for (String keyx : this.module.getKeyRegistry().getKeyNames()) {
            if (keyx.startsWith(args[2].toLowerCase())) {
               out.add(keyx);
            }
         }

         return out;
      } else {
         return (List<String>)(args.length == 3 && args[0].equalsIgnoreCase("setphysical") ? List.of("true", "false") : new ArrayList<>());
      }
   }
}
