package me.better.darkcore.crates;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.better.darkcore.crates.listener.RewardPicker;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class CrateCommand implements CommandExecutor, TabCompleter {
   private static final List<String> SUBCOMMANDS = Arrays.asList(
      "create",
      "delete",
      "setlocation",
      "removelocation",
      "additem",
      "edititem",
      "removeitem",
      "setkey",
      "removekey",
      "setpreview",
      "removepreview",
      "preview",
      "open",
      "list",
      "reload",
      "setmode"
   );
   private final CrateModule module;

   public CrateCommand(CrateModule var1) {
      this.module = var1;
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!var1.hasPermission("darkcore.crate.admin")) {
         var1.sendMessage(this.module.getMessages().get("no-permission"));
         return true;
      } else if (var4.length == 0) {
         var1.sendMessage(this.module.getMessages().get("usage"));
         return true;
      } else {
         String var5 = var4[0].toLowerCase();
         switch (var5) {
            case "giveitem":
               this.handleGiveItem(var1, var4);
               break;
            case "setmode":
               this.handleMode(var1, var4);
               break;
            case "create":
               this.handleCreate(var1, var4);
               break;
            case "delete":
               this.handleDelete(var1, var4);
               break;
            case "setlocation":
               this.handleSetLocation(var1, var4);
               break;
            case "removelocation":
               this.handleRemoveLocation(var1, var4);
               break;
            case "edititem":
               handleEditItem(var1, var4);
               break;
            case "additem":
               this.handleAddItem(var1, var4);
               break;
            case "removeitem":
               this.handleRemoveItem(var1, var4);
               break;
            case "setkey":
               this.handleSetKey(var1, var4);
               break;
            case "removekey":
               this.handleRemoveKey(var1, var4);
               break;
            case "setpreview":
               this.handleSetPreview(var1, var4);
               break;
            case "removepreview":
               this.handleRemovePreview(var1, var4);
               break;
            case "preview":
               this.handlePreview(var1, var4);
               break;
            case "open":
               this.handleOpen(var1, var4);
               break;
            case "list":
               this.handleList(var1);
               break;
            case "reload":
               this.handleReload(var1);
               break;
            default:
               var1.sendMessage(this.module.getMessages().get("usage"));
         }

         return true;
      }
   }

   /** /crate giveitem <crate> <item> <player> [amount] - gives a reward item straight from crates/data/<crate>.yml. */
   private void handleGiveItem(CommandSender sender, String[] args) {
      if (args.length < 4) {
         sender.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', "&fUsage: /crate giveitem <crate> <item> <player> [amount]"));
         return;
      }
      java.io.File file = new java.io.File(this.module.getPlugin().getDataFolder(), "crates/data/" + args[1].toLowerCase() + ".yml");
      if (!file.exists()) {
         sender.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', "&fNo crate file &c" + args[1] + "&f."));
         return;
      }
      org.bukkit.entity.Player target = org.bukkit.Bukkit.getPlayerExact(args[3]);
      if (target == null) {
         sender.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', "&c" + args[3] + " &fis not online."));
         return;
      }
      org.bukkit.inventory.ItemStack item = CrateItemFactory.buildItem(this.module.getPlugin(),
         org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file), args[1], args[2]);
      if (item == null) {
         sender.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', "&fNo item &c" + args[2] + " &fin crate " + args[1] + "."));
         return;
      }
      int amount = 1;
      if (args.length >= 5) {
         try {
            amount = Math.max(1, Integer.parseInt(args[4]));
         } catch (NumberFormatException ignored) {
         }
      }
      final org.bukkit.inventory.ItemStack give = item;
      final int times = amount;
      target.getScheduler().run(this.module.getPlugin(), task -> {
         for (int i = 0; i < times; i++) {
            for (org.bukkit.inventory.ItemStack left : target.getInventory().addItem(give.clone()).values()) {
               target.getWorld().dropItemNaturally(target.getLocation(), left);
            }
         }
      }, null);
      sender.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', "&fGave &a" + amount + "x " + args[2] + " &fto &a" + target.getName() + "&f."));
   }

   private void handleMode(CommandSender var1, String[] var2) {
      if (var2.length == 3 && (var2[2].equalsIgnoreCase("random") || var2[2].equalsIgnoreCase("selection"))) {
         this.requireCrate(var1, var2, 1).ifPresent(var3 -> {
            this.module.getConfig().setSelection(var3.getName(), var2[2].equalsIgnoreCase("selection"));
            var1.sendMessage(var3.getName() + " opening mode: " + var2[2]);
         });
      } else {
         var1.sendMessage("Usage: /crate setmode <crate> <random|selection>");
      }
   }

   private void handleCreate(CommandSender var1, String[] var2) {
      if (var2.length < 2) {
         var1.sendMessage(this.module.getMessages().get("usage"));
      } else {
         String var3 = var2[1];
         if (this.module.getRegistry().exists(var3)) {
            var1.sendMessage(this.module.getMessages().get("crate-exists"));
         } else {
            this.module.getRegistry().create(var3);
            var1.sendMessage(this.module.getMessages().get("crate-created", Map.of("%crate%", var3)));
         }
      }
   }

   private void handleDelete(CommandSender var1, String[] var2) {
      Optional var3 = this.requireCrate(var1, var2, 1);
      if (!var3.isEmpty()) {
         this.module.getConfig().setSelection(((CrateDefinition)var3.get()).getName(), false);
         this.module.getRegistry().delete(((CrateDefinition)var3.get()).getName());
         var1.sendMessage(this.module.getMessages().get("crate-deleted", Map.of("%crate%", ((CrateDefinition)var3.get()).getName())));
      }
   }

   private void handleSetLocation(CommandSender var1, String[] var2) {
      Player var3 = this.requirePlayer(var1);
      Optional var4 = this.requireCrate(var1, var2, 1);
      if (var3 != null && !var4.isEmpty()) {
         Block var5 = var3.getTargetBlockExact(10);
         if (var5 != null && !var5.getType().isAir()) {
            this.module.getRegistry().addLocation((CrateDefinition)var4.get(), CrateModule.locationKey(var5));
            var3.sendMessage(this.module.getMessages().get("crate-location-set"));
         } else {
            var3.sendMessage(this.module.getMessages().get("crate-look-at-block"));
         }
      }
   }

   private void handleRemoveLocation(CommandSender var1, String[] var2) {
      Player var3 = this.requirePlayer(var1);
      Optional var4 = this.requireCrate(var1, var2, 1);
      if (var3 != null && !var4.isEmpty()) {
         Block var5 = var3.getTargetBlockExact(10);
         if (var5 != null && !var5.getType().isAir()) {
            this.module.getRegistry().removeLocation((CrateDefinition)var4.get(), CrateModule.locationKey(var5));
            var3.sendMessage(this.module.getMessages().get("crate-location-removed"));
         } else {
            var3.sendMessage(this.module.getMessages().get("crate-look-at-block"));
         }
      }
   }

   private void handleEditItem(CommandSender sender, String[] args) {
      if (!sender.hasPermission("darkcore.essentials.item")) {
         sender.sendMessage(module.getMessages().get("no-permission"));
         return;
      }
      Player player = requirePlayer(sender);
      if (player == null) return;
      if (args.length < 4) {
         player.sendMessage("Usage: /crate edititem <crate> <item-id|#index> <hand|item command> [arguments]");
         return;
      }
      var crate = requireCrate(player, args, 1).orElse(null);
      if (crate == null) return;
      var essentials = me.better.darkcore.util.DarkGuards.module("essentials", me.better.darkcore.essentials.EssentialsModule.class);
      if (essentials == null) {
         player.sendMessage("Item editor unavailable.");
         return;
      }
      module.getRegistry().editReward(crate, player, args[2], new me.better.darkcore.essentials.command.ItemCommand(essentials),
         Arrays.copyOfRange(args, 3, args.length));
   }

   private void handleAddItem(CommandSender var1, String[] var2) {
      Player var3 = this.requirePlayer(var1);
      Optional var4 = this.requireCrate(var1, var2, 1);
      if (var3 != null && !var4.isEmpty()) {
         ItemStack var5 = var3.getInventory().getItemInMainHand();
         if (var5 != null && !var5.getType().isAir()) {
            if (((CrateDefinition)var4.get()).getRewards().size() >= this.module.getConfig().getMaxRewardsPerCrate()) {
               var3.sendMessage(this.module.getMessages().get("open-error"));
            } else {
               this.module.getRegistry().addHeldReward((CrateDefinition)var4.get(), var3);
            }
         } else {
            var3.sendMessage(this.module.getMessages().get("crate-hold-item"));
         }
      }
   }

   private void handleRemoveItem(CommandSender var1, String[] var2) {
      Optional var3 = this.requireCrate(var1, var2, 1);
      if (!var3.isEmpty()) {
         if (var2.length < 3) {
            var1.sendMessage(this.module.getMessages().get("usage"));
         } else {
            int var4;
            try {
               var4 = Integer.parseInt(var2[2]);
            } catch (NumberFormatException var6) {
               var1.sendMessage(this.module.getMessages().get("invalid-amount"));
               return;
            }

            List var5 = ((CrateDefinition)var3.get()).getRewards();
            if (var4 >= 0 && var4 < var5.size()) {
               var5.remove(var4);
               this.module.getRegistry().save((CrateDefinition)var3.get());
               var1.sendMessage(this.module.getMessages().get("crate-item-removed", Map.of("%slot%", String.valueOf(var4))));
            } else {
               var1.sendMessage(this.module.getMessages().get("invalid-amount"));
            }
         }
      }
   }

   private void handleSetKey(CommandSender var1, String[] var2) {
      Optional var3 = this.requireCrate(var1, var2, 1);
      if (!var3.isEmpty()) {
         if (var2.length < 3) {
            var1.sendMessage(this.module.getMessages().get("usage"));
         } else {
            String var4 = var2[2];
            if (!this.module.getKeyRegistry().exists(var4)) {
               var1.sendMessage(this.module.getMessages().get("key-not-found"));
            } else {
               ((CrateDefinition)var3.get()).setKeyName(var4);
               this.module.getRegistry().save((CrateDefinition)var3.get());
               var1.sendMessage(this.module.getMessages().get("crate-key-set", Map.of("%key%", var4, "%crate%", ((CrateDefinition)var3.get()).getName())));
            }
         }
      }
   }

   private void handleRemoveKey(CommandSender var1, String[] var2) {
      Optional var3 = this.requireCrate(var1, var2, 1);
      if (!var3.isEmpty()) {
         ((CrateDefinition)var3.get()).setKeyName(null);
         this.module.getRegistry().save((CrateDefinition)var3.get());
         var1.sendMessage(this.module.getMessages().get("crate-key-removed", Map.of("%crate%", ((CrateDefinition)var3.get()).getName())));
      }
   }

   private void handleSetPreview(CommandSender var1, String[] var2) {
      Player var3 = this.requirePlayer(var1);
      Optional var4 = this.requireCrate(var1, var2, 1);
      if (var3 != null && !var4.isEmpty()) {
         if (var2.length < 3) {
            var1.sendMessage(this.module.getMessages().get("usage"));
         } else {
            int var5;
            try {
               var5 = Integer.parseInt(var2[2]);
            } catch (NumberFormatException var7) {
               var1.sendMessage(this.module.getMessages().get("invalid-amount"));
               return;
            }

            ItemStack var6 = var3.getInventory().getItemInMainHand();
            if (var6 != null && !var6.getType().isAir()) {
               this.module.getRegistry().setPreviewOverride(((CrateDefinition)var4.get()).getName(), var5, ItemSerializer.serialize(var6));
               var3.sendMessage(
                  this.module
                     .getMessages()
                     .get("crate-preview-set", Map.of("%slot%", String.valueOf(var5), "%crate%", ((CrateDefinition)var4.get()).getName()))
               );
            } else {
               var3.sendMessage(this.module.getMessages().get("crate-hold-item"));
            }
         }
      }
   }

   private void handleRemovePreview(CommandSender var1, String[] var2) {
      Optional var3 = this.requireCrate(var1, var2, 1);
      if (!var3.isEmpty()) {
         if (var2.length < 3) {
            var1.sendMessage(this.module.getMessages().get("usage"));
         } else {
            int var4;
            try {
               var4 = Integer.parseInt(var2[2]);
            } catch (NumberFormatException var6) {
               var1.sendMessage(this.module.getMessages().get("invalid-amount"));
               return;
            }

            this.module.getRegistry().removePreviewOverride(((CrateDefinition)var3.get()).getName(), var4);
            var1.sendMessage(
               this.module
                  .getMessages()
                  .get("crate-preview-removed", Map.of("%slot%", String.valueOf(var4), "%crate%", ((CrateDefinition)var3.get()).getName()))
            );
         }
      }
   }

   private void handlePreview(CommandSender var1, String[] var2) {
      Player var3 = this.requirePlayer(var1);
      Optional var4 = this.requireCrate(var1, var2, 1);
      if (var3 != null && !var4.isEmpty()) {
         this.module.getPreviewGui().open(var3, (CrateDefinition)var4.get());
      }
   }

   private void handleOpen(CommandSender var1, String[] var2) {
      Player var3 = this.requirePlayer(var1);
      Optional var4 = this.requireCrate(var1, var2, 1);
      if (var3 != null && !var4.isEmpty()) {
         if (this.module.getConfig().isSelection(((CrateDefinition)var4.get()).getName())) {
            RewardPicker.open(this.module, var3, (CrateDefinition)var4.get());
         } else {
            ItemStack var5 = this.module.rollAndGive(var3, (CrateDefinition)var4.get());
            if (var5 == null) {
               var3.sendMessage(this.module.getMessages().get("open-no-rewards"));
            }
         }
      }
   }

   private void handleList(CommandSender var1) {
      String var2 = String.join(", ", this.module.getRegistry().getAll().keySet());
      var1.sendMessage(this.module.getMessages().get("crate-list", Map.of("%crates%", var2)));
   }

   private void handleReload(CommandSender var1) {
      this.module.reload();
      var1.sendMessage(this.module.getMessages().get("config-reloaded"));
   }

   private Player requirePlayer(CommandSender var1) {
      if (var1 instanceof Player var2) {
         return var2;
      } else {
         var1.sendMessage(this.module.getMessages().get("player-only"));
         return null;
      }
   }

   private Optional<CrateDefinition> requireCrate(CommandSender var1, String[] var2, int var3) {
      if (var2.length <= var3) {
         var1.sendMessage(this.module.getMessages().get("usage"));
         return Optional.empty();
      } else {
         Optional var4 = this.module.getRegistry().get(var2[var3]);
         if (var4.isEmpty()) {
            var1.sendMessage(this.module.getMessages().get("crate-not-found"));
         }

         return var4;
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!var1.hasPermission("darkcore.crate.admin")) {
         return new ArrayList<>();
      } else if (var4.length == 1) {
         ArrayList var9 = new ArrayList();

         for (String var13 : SUBCOMMANDS) {
            if (var13.startsWith(var4[0].toLowerCase())) {
               var9.add(var13);
            }
         }

         return var9;
      } else if (var4.length == 2 && !var4[0].equalsIgnoreCase("create")) {
         ArrayList var8 = new ArrayList();

         for (String var12 : this.module.getRegistry().getAll().keySet()) {
            if (var12.startsWith(var4[1].toLowerCase())) {
               var8.add(var12);
            }
         }

         return var8;
      } else if (var4.length >= 4 && var4[0].equalsIgnoreCase("edititem") && var1.hasPermission("darkcore.essentials.item")) {
         var essentials = me.better.darkcore.util.DarkGuards.module("essentials", me.better.darkcore.essentials.EssentialsModule.class);
         if (essentials == null) return List.of();
         var completions = new me.better.darkcore.essentials.command.ItemCommand(essentials)
            .onTabComplete(var1, var2, var3, Arrays.copyOfRange(var4, 3, var4.length));
         if (var4.length == 4 && "hand".startsWith(var4[3].toLowerCase(java.util.Locale.ROOT))) {
            var choices = new ArrayList<String>(completions);
            choices.add("hand");
            return choices;
         }
         return completions;
      } else if (var4.length == 3 && var4[0].equalsIgnoreCase("setmode")) {
         return List.of("random", "selection").stream().filter(var1x -> var1x.startsWith(var4[2].toLowerCase())).toList();
      } else if (var4.length == 3 && var4[0].equalsIgnoreCase("setkey")) {
         ArrayList var5 = new ArrayList();

         for (String var7 : this.module.getKeyRegistry().getKeyNames()) {
            if (var7.startsWith(var4[2].toLowerCase())) {
               var5.add(var7);
            }
         }

         return var5;
      } else {
         return new ArrayList<>();
      }
   }
}
