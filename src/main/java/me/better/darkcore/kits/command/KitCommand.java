package me.better.darkcore.kits.command;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.kits.service.KitClaimService;
import me.better.darkcore.kits.util.KitTimeUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.KitGive;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public class KitCommand implements CommandExecutor, TabCompleter {
   private static final List<String> ADMIN_SUBCOMMANDS = Arrays.asList(
      "create", "delete", "rename", "give", "reset", "setinv", "setcooldown", "enable", "disable", "cmd"
   );
   private final KitModule module;

   public KitCommand(KitModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length > 0 && ADMIN_SUBCOMMANDS.contains(args[0].toLowerCase())) {
         if (!sender.hasPermission("darkcore.kits.admin")) {
            sender.sendMessage(this.module.getMessages().get("no-permission"));
            return true;
         } else {
            this.handleAdmin(sender, args);
            return true;
         }
      } else if (sender instanceof Player player) {
         if (args.length != 0) {
            if (args[0].equalsIgnoreCase("preview")) {
               if (args.length < 2) {
                  return true;
               } else {
                  Kit kit = this.module.getRegistry().get(args[1]).orElse(null);
                  if (kit == null) {
                     player.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[1])));
                     return true;
                  } else {
                     player.openInventory(this.module.getPreviewGui().build(player, kit));
                     return true;
                  }
               }
            } else {
               Kit kit = this.module.getRegistry().get(args[0]).orElse(null);
               if (kit == null) {
                  player.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[0])));
                  return true;
               } else {
                  this.module.getClaimService().claim(player, kit, true, true);
                  return true;
               }
            }
         } else {
            if (this.module.getConfig().isMainMenuEnabled()) {
               player.openInventory(this.module.getMainMenuGui().build(player));
            } else {
               for (Kit kit : this.module.getRegistry().getAll().values()) {
                  if (kit.isEnabled()) {
                     player.sendMessage("- " + kit.getDisplayName());
                  }
               }
            }

            return true;
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
         return true;
      }
   }

   private void handleAdmin(CommandSender sender, String[] args) {
      String var3 = args[0].toLowerCase();
      switch (var3) {
         case "create":
            this.handleCreate(sender, args);
            break;
         case "delete":
            this.handleDelete(sender, args);
            break;
         case "rename":
            this.handleRename(sender, args);
            break;
         case "give":
            this.handleGive(sender, args);
            break;
         case "reset":
            this.handleReset(sender, args);
            break;
         case "setinv":
            this.handleSetInv(sender, args);
            break;
         case "setcooldown":
            this.handleSetCooldown(sender, args);
            break;
         case "enable":
            this.handleEnable(sender, args, true);
            break;
         case "disable":
            this.handleEnable(sender, args, false);
            break;
         case "cmd":
            this.handleCmd(sender, args);
      }
   }

   private void handleCreate(CommandSender sender, String[] args) {
      if (args.length >= 2) {
         String name = args[1];
         if (this.module.getRegistry().exists(name)) {
            sender.sendMessage(this.module.getMessages().get("admin-kit-exists", Map.of("%kit%", name)));
         } else {
            this.module.getRegistry().create(name, this.module.getConfig().getDefaultCooldownSeconds());
            sender.sendMessage(this.module.getMessages().get("admin-kit-created", Map.of("%kit%", name)));
         }
      }
   }

   private void handleDelete(CommandSender sender, String[] args) {
      if (args.length >= 2) {
         Optional<Kit> kit = this.module.getRegistry().get(args[1]);
         if (kit.isEmpty()) {
            sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[1])));
         } else {
            boolean confirmed = args.length >= 3 && args[2].equalsIgnoreCase("--confirm");
            if (!confirmed) {
               sender.sendMessage(this.module.getMessages().get("admin-delete-confirm", Map.of("%kit%", kit.get().getName())));
            } else {
               String kitKey = kit.get().getName();
               this.module.getRegistry().delete(kitKey);
               this.module.getStorage().resetAllPlayersForKit(kitKey.toLowerCase());
               sender.sendMessage(this.module.getMessages().get("admin-kit-deleted", Map.of("%kit%", kitKey)));
            }
         }
      }
   }

   private void handleRename(CommandSender sender, String[] args) {
      if (args.length >= 3) {
         String oldName = args[1];
         String newName = args[2];
         Optional<Kit> existing = this.module.getRegistry().get(oldName);
         if (existing.isEmpty()) {
            sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", oldName)));
         } else if (this.module.getRegistry().exists(newName)) {
            sender.sendMessage(this.module.getMessages().get("admin-kit-exists", Map.of("%kit%", newName)));
         } else if (this.module.getRegistry().isBusy(oldName)) {
            sender.sendMessage(this.module.getMessages().get("admin-kit-rename-busy", Map.of("%kit%", oldName)));
         } else {
            this.module.getRegistry().lock(oldName);

            try {
               boolean migrated = this.module.getStorage().renameKitCooldowns(oldName.toLowerCase(), newName.toLowerCase());
               if (!migrated) {
                  sender.sendMessage(this.module.getMessages().get("admin-kit-rename-failed", Map.of("%kit%", oldName)));
                  this.module.getRegistry().unlock(oldName);
                  return;
               }

               this.module.getRegistry().rename(oldName, newName);
               boolean refsOk = this.updateMainMenuKitReference(oldName, newName);
               sender.sendMessage(this.module.getMessages().get("admin-kit-renamed", Map.of("%old%", oldName, "%new%", newName)));
               if (!refsOk) {
                  sender.sendMessage(this.module.getMessages().get("admin-kit-rename-reference-warning", Map.of("%kit%", newName)));
               }

               this.module.getRegistry().unlock(oldName);
            } catch (Exception var8) {
               this.module.getPlugin().getLogger().warning("Kit rename recovery failed for " + oldName + ": " + var8.getMessage());
               sender.sendMessage(this.module.getMessages().get("admin-kit-rename-recovery-failed", Map.of("%kit%", oldName)));
            }
         }
      }
   }

   private boolean updateMainMenuKitReference(String oldName, String newName) {
      File file = new File(this.module.getPlugin().getDataFolder(), ConfigPaths.map("kits/menu/main.yml"));
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      List<ConfigurationSection> groups = new ArrayList<>();
      if (yaml.isConfigurationSection("kits")) {
         groups.add(yaml.getConfigurationSection("kits"));
      }

      if (yaml.isConfigurationSection("categories")) {
         for (String cat : yaml.getConfigurationSection("categories").getKeys(false)) {
            ConfigurationSection kits = yaml.getConfigurationSection("categories." + cat + ".kits");
            if (kits != null) {
               groups.add(kits);
            }
         }
      }

      boolean changed = false;

      for (ConfigurationSection group : groups) {
         for (String key : group.getKeys(false)) {
            ConfigurationSection section = group.getConfigurationSection(key);
            if (section != null && section.contains("kit")) {
               String kitValue = section.getString("kit");
               if (kitValue != null && kitValue.equalsIgnoreCase(oldName)) {
                  section.set("kit", newName);
                  changed = true;
               }
            }
         }
      }

      if (!changed) {
         return true;
      } else {
         try {
            yaml.save(file);
            return true;
         } catch (IOException var13) {
            this.module.getPlugin().getLogger().warning("Failed to update main.yml kit references: " + var13.getMessage());
            return false;
         }
      }
   }

   private void handleGive(CommandSender sender, String[] args) {
      if (args.length >= 3) {
         Kit kit = this.module.getRegistry().get(args[1]).orElse(null);
         if (kit == null) {
            sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[1])));
         } else {
            String targetArg = args[2];
            if (targetArg.equals("*")) {
               if (this.module.getDeliveryQueueService().isBulkRunning()) {
                  sender.sendMessage(this.module.getMessages().get("admin-kit-give-bulk-busy"));
               } else {
                  this.module.getDeliveryQueueService().startBulkGive(sender, kit, this.module.getConfig().isAdminGiveApplyCooldownByDefault());
               }
            } else {
               Player target = Bukkit.getPlayer(targetArg);
               if (target != null && target.isOnline()) {
                  KitClaimService.Result result = KitGive.give(
                     this.module.getClaimService(), target, kit, false, this.module.getConfig().isAdminGiveApplyCooldownByDefault()
                  );
                  if (result == KitClaimService.Result.SUCCESS) {
                     sender.sendMessage(this.module.getMessages().get("admin-kit-give", Map.of("%kit%", kit.getDisplayName(), "%player%", target.getName())));
                  } else {
                     sender.sendMessage(
                        this.module.getMessages().get("admin-kit-give-failed", Map.of("%kit%", kit.getDisplayName(), "%player%", target.getName()))
                     );
                  }
               } else {
                  sender.sendMessage(this.module.getMessages().get("offline-player", Map.of("%player%", targetArg)));
               }
            }
         }
      }
   }

   private void handleReset(CommandSender sender, String[] args) {
      if (args.length >= 3) {
         String kitArg = args[1];
         String playerArg = args[2];
         if (kitArg.equals("*") && playerArg.equals("*")) {
            this.module.getStorage().resetEverything();
            sender.sendMessage(this.module.getMessages().get("admin-kit-reset-everything"));
         } else if (kitArg.equals("*")) {
            UUID uuid = this.resolveUuid(playerArg);
            this.module.getStorage().resetAllKitsForPlayer(uuid);
            sender.sendMessage(this.module.getMessages().get("admin-kit-reset-all-kits", Map.of("%player%", playerArg)));
         } else {
            Kit kit = this.module.getRegistry().get(kitArg).orElse(null);
            if (kit == null) {
               sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", kitArg)));
            } else if (playerArg.equals("*")) {
               this.module.getStorage().resetAllPlayersForKit(kit.getName().toLowerCase());
               sender.sendMessage(this.module.getMessages().get("admin-kit-reset-all-players", Map.of("%kit%", kit.getDisplayName())));
            } else {
               UUID uuid = this.resolveUuid(playerArg);
               this.module.getStorage().resetCooldown(uuid, kit.getName().toLowerCase());
               sender.sendMessage(this.module.getMessages().get("admin-kit-reset", Map.of("%kit%", kit.getDisplayName(), "%player%", playerArg)));
            }
         }
      }
   }

   private UUID resolveUuid(String name) {
      OfflinePlayer player = Bukkit.getOfflinePlayer(name);
      return player.getUniqueId();
   }

   private void handleSetInv(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         if (args.length >= 2) {
            Kit kit = this.module.getRegistry().get(args[1]).orElse(null);
            if (kit == null) {
               sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[1])));
            } else if (this.module.getRegistry().isBusy(kit.getName())) {
               sender.sendMessage(this.module.getMessages().get("editor-already-editing", Map.of("%kit%", kit.getName())));
            } else {
               this.module.getRegistry().lock(kit.getName());
               player.openInventory(this.module.getEditorGui().build(kit));
               sender.sendMessage(this.module.getMessages().get("admin-kit-setinv", Map.of("%kit%", kit.getDisplayName())));
            }
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
      }
   }

   private void handleSetCooldown(CommandSender sender, String[] args) {
      if (args.length >= 3) {
         Kit kit = this.module.getRegistry().get(args[1]).orElse(null);
         if (kit == null) {
            sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[1])));
         } else {
            long ms = KitTimeUtil.parseDurationMs(args[2]);
            if (ms < 0L) {
               sender.sendMessage(this.module.getMessages().get("invalid-cooldown"));
            } else {
               kit.setCooldownSeconds(ms / 1000L);
               this.module.getRegistry().save(kit);
               sender.sendMessage(this.module.getMessages().get("admin-kit-setcooldown", Map.of("%kit%", kit.getDisplayName(), "%cooldown%", args[2])));
            }
         }
      }
   }

   private void handleEnable(CommandSender sender, String[] args, boolean enabled) {
      if (args.length >= 2) {
         Kit kit = this.module.getRegistry().get(args[1]).orElse(null);
         if (kit == null) {
            sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[1])));
         } else {
            kit.setEnabled(enabled);
            this.module.getRegistry().save(kit);
            sender.sendMessage(this.module.getMessages().get(enabled ? "admin-kit-enabled" : "admin-kit-disabled", Map.of("%kit%", kit.getDisplayName())));
         }
      }
   }

   private void handleCmd(CommandSender sender, String[] args) {
      if (args.length >= 3) {
         String action = args[1].toLowerCase();
         Kit kit = this.module.getRegistry().get(args[2]).orElse(null);
         if (kit == null) {
            sender.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", args[2])));
         } else {
            switch (action) {
               case "add":
                  if (args.length < 4) {
                     return;
                  }

                  String cmd = String.join(" ", Arrays.asList(args).subList(3, args.length));
                  kit.getCommands().add(cmd);
                  this.module.getRegistry().save(kit);
                  sender.sendMessage(this.module.getMessages().get("admin-cmd-added", Map.of("%kit%", kit.getDisplayName(), "%command%", cmd)));
                  break;
               case "remove":
                  if (args.length < 4) {
                     return;
                  }

                  Integer index = this.parseIndex(args[3]);
                  if (index == null || index < 1 || index > kit.getCommands().size()) {
                     sender.sendMessage(this.module.getMessages().get("invalid-index"));
                     return;
                  }

                  kit.getCommands().remove(index - 1);
                  this.module.getRegistry().save(kit);
                  sender.sendMessage(
                     this.module.getMessages().get("admin-cmd-removed", Map.of("%kit%", kit.getDisplayName(), "%index%", String.valueOf(index)))
                  );
                  break;
               case "set":
                  if (args.length < 5) {
                     return;
                  }

                  Integer setIndex = this.parseIndex(args[3]);
                  if (setIndex == null || setIndex < 1 || setIndex > kit.getCommands().size()) {
                     sender.sendMessage(this.module.getMessages().get("invalid-index"));
                     return;
                  }

                  String setCmd = String.join(" ", Arrays.asList(args).subList(4, args.length));
                  kit.getCommands().set(setIndex - 1, setCmd);
                  this.module.getRegistry().save(kit);
                  sender.sendMessage(
                     this.module.getMessages().get("admin-cmd-set", Map.of("%kit%", kit.getDisplayName(), "%index%", String.valueOf(setIndex), "%command%", setCmd))
                  );
                  break;
               case "clear":
                  kit.getCommands().clear();
                  this.module.getRegistry().save(kit);
                  sender.sendMessage(this.module.getMessages().get("admin-cmd-cleared", Map.of("%kit%", kit.getDisplayName())));
            }
         }
      }
   }

   private Integer parseIndex(String raw) {
      try {
         return Integer.parseInt(raw);
      } catch (NumberFormatException var3) {
         return null;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> options = new ArrayList<>();
      if (args.length == 1) {
         if (sender.hasPermission("darkcore.kits.admin")) {
            options.addAll(ADMIN_SUBCOMMANDS);
         }

         options.add("preview");
         options.addAll(this.module.getRegistry().getAll().keySet());
      } else if (args.length == 2
         && (args[0].equalsIgnoreCase("preview") || ADMIN_SUBCOMMANDS.contains(args[0].toLowerCase()) && sender.hasPermission("darkcore.kits.admin"))) {
         options.addAll(this.module.getRegistry().getAll().keySet());
      }

      String partial = args[args.length - 1].toLowerCase();
      List<String> matches = new ArrayList<>();

      for (String option : options) {
         if (option.toLowerCase().startsWith(partial)) {
            matches.add(option);
         }
      }

      return matches;
   }
}
