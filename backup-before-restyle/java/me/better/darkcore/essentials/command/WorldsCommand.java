package me.better.darkcore.essentials.command;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.SchematicPaster;
import me.better.darkcore.essentials.WorldLoader;
import me.better.darkcore.essentials.WorldLoader.Kind;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.LegacyWorldLocations;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * /worlds list
 * /worlds tp <world> [player]
 * /worlds create <name> <normal|flat|void|nether|end|amplified> [seed]
 * /worlds load <name> [type]       load a world folder that exists on disk
 * /worlds unload <name>            unload (stays on disk, not loaded on restart)
 * /worlds delete <name> confirm    unload and delete the folder
 * /worlds paste <world> <schematic> [x y z] [center]   paste a WorldEdit schematic (min corner at x y z,
 *                                  or centred on x/z with 'center'); default 0 0 0 center
 */
public final class WorldsCommand implements CommandExecutor, TabCompleter {
   private static final String ADMIN = "darkcore.worlds.admin";
   private static final String ACCENT = "&#FF003E";
   private final EssentialsModule module;

   public WorldsCommand(EssentialsModule module) {
      this.module = module;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
      switch (sub) {
         case "list" -> this.list(sender);
         case "tp" -> this.teleport(sender, args);
         case "create" -> this.create(sender, args);
         case "load" -> this.load(sender, args);
         case "unload" -> this.unload(sender, args);
         case "delete" -> this.delete(sender, args);
         case "paste" -> this.paste(sender, args);
         default -> this.usage(sender, "/worlds [list | tp | create | load | unload | delete | paste]");
      }
      return true;
   }

   private void list(CommandSender sender) {
      sender.sendMessage(this.module.getMessages().get("world-list-header"));
      for (World world : Bukkit.getWorlds()) {
         Kind kind = WorldLoader.kindOf(this.module.getPlugin(), world);
         String entry = LegacyWorldLocations.display(world) + " &8(" + kind.id() + ", " + world.getPlayers().size() + " online)";
         sender.sendMessage(this.module.getMessages().get("world-list-entry", Map.of("%world%", ColorUtil.color(entry))));
      }
   }

   private void teleport(CommandSender sender, String[] args) {
      if (args.length < 2) {
         this.usage(sender, "/worlds tp <world> [player]");
      } else {
         this.module.getPlugin().getCommand("world").execute(sender, "world", Arrays.copyOfRange(args, 1, args.length));
      }
   }

   private void create(CommandSender sender, String[] args) {
      if (!this.isAdmin(sender)) {
         return;
      }
      Kind kind = args.length >= 3 ? Kind.parse(args[2]) : null;
      if (args.length < 3 || args.length > 4 || kind == null) {
         this.usage(sender, "/worlds create <name> <" + String.join("|", Kind.ids()) + "> [seed]");
         return;
      }
      String name = args[1].toLowerCase(Locale.ROOT);
      String problem = WorldLoader.nameProblem(name);
      if (problem != null) {
         this.send(sender, "&c" + problem);
         return;
      }
      Long seed = null;
      if (args.length == 4) {
         try {
            seed = Long.parseLong(args[3]);
         } catch (NumberFormatException e) {
            seed = (long)args[3].hashCode();
         }
      }
      final Long worldSeed = seed;
      this.send(sender, "&fCreating " + kind.id() + " world " + ACCENT + name + "&f, the server may pause for a moment...");
      Bukkit.getGlobalRegionScheduler().execute(this.module.getPlugin(), () -> {
         World world = WorldLoader.create(this.module.getPlugin(), name, kind, worldSeed);
         if (world != null) {
            this.send(sender, "&fWorld " + ACCENT + name + " &fis ready. Use " + ACCENT + "/worlds tp " + name);
         } else {
            this.send(sender, "&cCould not create " + name + ". Check the console.");
         }
      });
   }

   private void load(CommandSender sender, String[] args) {
      if (!this.isAdmin(sender)) {
         return;
      }
      if (args.length < 2) {
         this.usage(sender, "/worlds load <name> [" + String.join("|", Kind.ids()) + "]");
         return;
      }
      String name = args[1];
      Kind kind = args.length >= 3 ? Kind.parse(args[2]) : Kind.NORMAL;
      if (kind == null) {
         this.usage(sender, "/worlds load <name> [" + String.join("|", Kind.ids()) + "]");
         return;
      }
      if (Bukkit.getWorld(name) != null) {
         this.send(sender, "&c" + name + " is already loaded.");
         return;
      }
      Bukkit.getGlobalRegionScheduler().execute(this.module.getPlugin(), () -> {
         World world = WorldLoader.load(this.module.getPlugin(), name, kind, true);
         this.send(sender, world != null ? "&fLoaded " + ACCENT + name + "&f." : "&cNo world folder called " + name + " could be loaded.");
      });
   }

   private void unload(CommandSender sender, String[] args) {
      if (!this.isAdmin(sender)) {
         return;
      }
      World world = args.length >= 2 ? Bukkit.getWorld(args[1]) : null;
      if (world == null) {
         this.usage(sender, "/worlds unload <loaded world>");
         return;
      }
      if (WorldLoader.isMainWorld(world)) {
         this.send(sender, "&cThe main worlds can't be unloaded.");
         return;
      }
      if (!world.getPlayers().isEmpty()) {
         this.send(sender, "&cMove the " + world.getPlayers().size() + " player(s) out of " + world.getName() + " first.");
         return;
      }
      Bukkit.getGlobalRegionScheduler().execute(this.module.getPlugin(), () -> {
         boolean ok = WorldLoader.unload(this.module.getPlugin(), world, true);
         this.send(sender, ok ? "&fUnloaded " + ACCENT + world.getName() + "&f. Its folder is kept." : "&cCould not unload " + world.getName() + ".");
      });
   }

   private void delete(CommandSender sender, String[] args) {
      if (!this.isAdmin(sender)) {
         return;
      }
      World world = args.length >= 2 ? Bukkit.getWorld(args[1]) : null;
      if (world == null) {
         this.usage(sender, "/worlds delete <loaded world> confirm");
         return;
      }
      if (WorldLoader.isMainWorld(world)) {
         this.send(sender, "&cThe main worlds can't be deleted.");
         return;
      }
      if (args.length < 3 || !args[2].equalsIgnoreCase("confirm")) {
         this.send(sender, "&cThis permanently deletes " + world.getName() + ". Type " + ACCENT + "/worlds delete " + world.getName() + " confirm &cto continue.");
         return;
      }
      if (!world.getPlayers().isEmpty()) {
         this.send(sender, "&cMove the " + world.getPlayers().size() + " player(s) out of " + world.getName() + " first.");
         return;
      }
      String name = world.getName();
      Bukkit.getGlobalRegionScheduler().execute(this.module.getPlugin(), () -> {
         boolean ok = WorldLoader.delete(this.module.getPlugin(), world);
         this.send(sender, ok ? "&fDeleted world " + ACCENT + name + "&f." : "&cCould not unload " + name + ", nothing was deleted.");
      });
   }

   private void paste(CommandSender sender, String[] args) {
      if (!this.isAdmin(sender)) {
         return;
      }
      if (!SchematicPaster.available()) {
         this.send(sender, "&cFastAsyncWorldEdit/WorldEdit is not installed.");
         return;
      }
      String usage = "/worlds paste <world> <schematic> [x y z] [center]";
      World world = args.length >= 3 ? Bukkit.getWorld(args[1]) : null;
      if (world == null) {
         this.usage(sender, usage);
         return;
      }
      java.io.File file = SchematicPaster.find(args[2]);
      if (file == null) {
         this.send(sender, "&cNo schematic called " + args[2] + " in " + SchematicPaster.folder().getPath() + ".");
         return;
      }
      int x = 0;
      int y = 0;
      int z = 0;
      boolean center = true;
      if (args.length >= 6) {
         try {
            x = Integer.parseInt(args[3]);
            y = Integer.parseInt(args[4]);
            z = Integer.parseInt(args[5]);
         } catch (NumberFormatException e) {
            this.usage(sender, usage);
            return;
         }
         center = args.length >= 7 && args[6].equalsIgnoreCase("center");
      } else if (args.length != 3) {
         this.usage(sender, usage);
         return;
      }
      final boolean centred = center;
      final int px = x;
      final int py = y;
      final int pz = z;
      this.send(sender, "&fPasting " + ACCENT + file.getName() + " &finto " + ACCENT + world.getName() + "&f... big builds can take a while.");
      SchematicPaster.pasteAsync(this.module.getPlugin(), file, world, px, py, pz, centred, result -> {
         if (result.ok()) {
            this.send(sender, "&f" + result.message() + " &7(" + result.width() + "x" + result.height() + "x" + result.length() + ")");
            if (centred) {
               // Put the world spawn on top of the build's centre so nobody spawns inside it or in the void.
               int top = result.centreTopY();
               if (top != Integer.MIN_VALUE) {
                  world.setSpawnLocation(new org.bukkit.Location(world, px + 0.5, top + 1, pz + 0.5));
                  this.send(sender, "&fWorld spawn of " + ACCENT + world.getName() + " &fset to " + px + " " + (top + 1) + " " + pz + "&f. Use &#FF003E/setspawn &fto fine-tune.");
               }
            }
         } else {
            this.send(sender, "&c" + result.message());
         }
      });
   }

   private boolean isAdmin(CommandSender sender) {
      if (sender.hasPermission(ADMIN)) {
         return true;
      }
      this.send(sender, "&cYou don't have permission to manage worlds.");
      return false;
   }

   private void usage(CommandSender sender, String usage) {
      sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", usage)));
   }

   private void send(CommandSender sender, String message) {
      sender.sendMessage(ColorUtil.color(message));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      boolean admin = sender.hasPermission(ADMIN);
      String sub = args[0].toLowerCase(Locale.ROOT);
      Stream<String> options = Stream.empty();
      if (args.length == 1) {
         options = admin ? Stream.of("list", "tp", "create", "load", "unload", "delete") : Stream.of("list", "tp");
      } else if (args.length == 2 && (sub.equals("tp") || admin && (sub.equals("unload") || sub.equals("delete") || sub.equals("paste")))) {
         options = Bukkit.getWorlds().stream().map(World::getName);
      } else if (args.length == 3 && sub.equals("tp")) {
         options = Bukkit.getOnlinePlayers().stream().map(Player::getName);
      } else if (args.length == 3 && admin && (sub.equals("create") || sub.equals("load"))) {
         options = Kind.ids().stream();
      } else if (args.length == 3 && admin && sub.equals("delete")) {
         options = Stream.of("confirm");
      } else if (args.length == 3 && admin && sub.equals("paste") && SchematicPaster.available()) {
         options = SchematicPaster.names().stream();
      } else if (args.length == 7 && admin && sub.equals("paste")) {
         options = Stream.of("center");
      }
      String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
      return options.filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
   }
}
