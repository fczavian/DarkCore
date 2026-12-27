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

public class HomeCommand implements CommandExecutor, TabCompleter, org.bukkit.event.Listener {
   private final HomePlayerIndex players = new HomePlayerIndex();

   public void loadPlayers() {
      var saved = module.getStorage().knownPlayers();
      var names = new java.util.HashMap<>(saved);
      var cache = java.nio.file.Path.of("usercache.json");
      if (java.nio.file.Files.isRegularFile(cache)) {
         try (var reader = java.nio.file.Files.newBufferedReader(cache)) {
            HomePlayerIndex.importCache(reader, names);
         } catch (java.io.IOException | RuntimeException ex) {
            module.getPlugin().getLogger().warning("Cannot import usercache.json: " + ex.getMessage());
         }
      }
      for (OfflinePlayer p : Bukkit.getOfflinePlayers()) {
         String name = p.getName();
         if (name != null && !name.isBlank()) names.put(p.getUniqueId(), name);
      }
      for (Player p : Bukkit.getOnlinePlayers()) names.put(p.getUniqueId(), p.getName());
      names.forEach((id, name) -> players.remember(id, name == null ? id.toString() : name));
      module.getPlugin().getLogger().info("Home directory loaded " + names.size() + " player records");
      names.entrySet().removeIf(e -> e.getValue() == null || e.getValue().equals(saved.get(e.getKey())));
      module.getStorage().savePlayers(names);
   }

   @org.bukkit.event.EventHandler
   public void joined(org.bukkit.event.player.PlayerJoinEvent event) {
      Player p = event.getPlayer();
      players.remember(p.getUniqueId(), p.getName());
      module.getStorage().savePlayers(java.util.Map.of(p.getUniqueId(), p.getName()));
   }

   private final HomeModule module;

   public HomeCommand(HomeModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String var5 = command.getName().toLowerCase(java.util.Locale.ROOT);
      switch (var5) {
         case "adminhome":
            manage(sender, args);
            break;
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

   private static final String ADMIN = "darkcore.homes.admin";
   private static final List<String> ACTIONS = List.of("list", "tp", "set", "delete", "clear");

   private void usage(CommandSender sender) {
      sender.sendMessage("/adminhome <player|uuid> [list] | tp <slot> | set <slot> | delete <slot> | clear");
   }

   private OfflinePlayer resolve(String name) {
      Player online = Bukkit.getPlayerExact(name);
      if (online != null) return online;
      if (name.length() == 36) {
         try {
            return Bukkit.getOfflinePlayer(java.util.UUID.fromString(name));
         } catch (IllegalArgumentException ignored) {
            return null;
         }
      }
      var id = players.unique(name);
      if (id != null) return Bukkit.getOfflinePlayer(id);
      return Bukkit.getOfflinePlayerIfCached(name);
   }

   private void manage(CommandSender sender, String[] args) {
      if (!sender.hasPermission(ADMIN)) {
         sender.sendMessage("Home management requires " + ADMIN + ".");
         return;
      }
      if (args.length == 0 || args[0].equalsIgnoreCase("--offline")) {
         Integer page = args.length < 2 ? Integer.valueOf(1) : parseNumber(args[1]);
         if (page == null || page < 1) { sender.sendMessage("/homeadmin --offline <page>"); return; }
         var online = new java.util.HashSet<java.util.UUID>();
         for (Player p : Bukkit.getOnlinePlayers()) online.add(p.getUniqueId());
         var entries = players.offline(online, page);
         sender.sendMessage("Offline players • Page " + page + " • Click a player to view homes");
         if (entries.isEmpty()) sender.sendMessage("No offline players on this page.");
         for (var entry : entries.subList(0, Math.min(10, entries.size()))) {
            sender.sendMessage(Component.text(entry.getValue(), NamedTextColor.AQUA)
               .hoverEvent(HoverEvent.showText(Component.text(entry.getKey().toString())))
               .clickEvent(ClickEvent.runCommand("/homeadmin " + entry.getKey() + " list")));
         }
         if (page > 1) sender.sendMessage(Component.text("[Previous]").clickEvent(ClickEvent.runCommand("/homeadmin --offline " + (page - 1))));
         if (entries.size() > 10) sender.sendMessage(Component.text("[Next]").clickEvent(ClickEvent.runCommand("/homeadmin --offline " + (page + 1))));
         usage(sender);
         return;
      }
      OfflinePlayer target = resolve(args[0]);
      if (target == null) {
         sender.sendMessage("Player not found in the server cache. Use their UUID for offline homes.");
         return;
      }
      var id = target.getUniqueId();
      String name = target.getName() == null ? id.toString() : target.getName();
      String action = args.length == 1 ? "list" : args[1].toLowerCase(java.util.Locale.ROOT);
      var storage = module.getStorage();
      List<Home> homes = storage.getHomes(id);
      if (action.equals("list") && args.length <= 2) {
         sender.sendMessage(name + " has " + homes.size() + " saved homes.");
         for (Home home : homes) sendHomeLine(sender, id.toString(), home);
         return;
      }
      if (!ACTIONS.contains(action) || action.equals("list")) {
         usage(sender);
         return;
      }
      boolean clear = action.equals("clear");
      Integer slot = clear || args.length < 3 ? null : parseNumber(args[2]);
      if (!clear && (slot == null || slot < 1)) {
         sender.sendMessage("Specify a positive home slot.");
         return;
      }
      if (action.equals("tp")) {
         if (args.length == 3) teleportToPlayerHome(sender, homes, args[2]);
         else usage(sender);
         return;
      }
      boolean exists = !clear && homes.stream().anyMatch(h -> h.getSlot() == slot);
      if (action.equals("set")) {
         if (!(sender instanceof Player)) {
            sender.sendMessage("Run set in game at the new home location.");
            return;
         }
         if (!exists && !target.hasPlayedBefore() && !target.isOnline() && homes.isEmpty()) {
            sender.sendMessage("Unknown player. Cannot create a home for this UUID.");
            return;
         }
         if (slot > module.getConfig().getMaxPages() * 7) {
            sender.sendMessage("That slot exceeds the home menu capacity.");
            return;
         }
      } else if (clear ? homes.isEmpty() : !exists) {
         sender.sendMessage(module.getMessages().get("home-not-found"));
         return;
      }
      int expected = clear ? 2 : 3;
      if (args.length != expected + 1 || !args[expected].equalsIgnoreCase("confirm")) {
         String cmd = "/adminhome " + id + " " + action + (clear ? "" : " " + slot) + " confirm";
         String description = clear ? "delete all " + homes.size() + " homes" :
            (action.equals("set") ? "set home #" + slot + " at your current location" : "delete home #" + slot);
         sender.sendMessage(Component.text("Confirm for " + name + " to " + description + " with " + cmd, NamedTextColor.YELLOW)
            .clickEvent(ClickEvent.suggestCommand(cmd)));
         return;
      }
      try {
         String result;
         if (action.equals("set")) {
            Player admin = (Player)sender;
            var at = admin.getLocation();
            if (!me.better.darkcore.homes.service.HomeService.canSetHome(admin, at)) return;
            Home home = Home.fromLocation(slot, at);
            storage.setHome(id, home);
            result = "Set home #" + slot + " for " + name + " in " + home.getWorld();
         } else {
            int removed = storage.removeHomes(id, slot);
            result = "Deleted " + removed + " home(s) for " + name + (clear ? "" : " in slot " + slot);
         }
         module.getPlugin().getLogger().info("[Homes] " + sender.getName() + " " + result + " (" + id + ")");
         sender.sendMessage(result);
      } catch (RuntimeException failure) {
         module.getPlugin().getLogger().log(java.util.logging.Level.SEVERE, "Home change unconfirmed for " + id, failure);
         sender.sendMessage("Could not confirm the change. Check the home list and server log before retrying.");
      }
   }

   private void handleHome(CommandSender sender, String[] args) {
      if (args.length > 0 && args[0].equalsIgnoreCase("admin")) {
         manage(sender, java.util.Arrays.copyOfRange(args, 1, args.length));
      } else if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
         if (!sender.hasPermission("darkcore.homes.admin")) {
            this.sendNoPermission(sender);
         } else {
            this.module.reload();
            sender.sendMessage(this.module.getMessages().get("home-console-reloaded"));
         }
      } else if (args.length > 0 && args[0].equalsIgnoreCase("viewhome")) {
         if (args.length == 3) manage(sender, new String[]{args[1], "tp", args[2]});
         else if (args.length == 2) manage(sender, new String[]{args[1]});
         else sender.sendMessage("/home viewhome <player|uuid> [slot]");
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
      String coords = "#" + home.getSlot() + " - " + home.getWorld() + " " + (int)Math.floor(home.getX()) + ", " + (int)Math.floor(home.getY()) + ", " + (int)Math.floor(home.getZ());
      if (!(sender instanceof Player)) {
         sender.sendMessage(coords);
      } else {
         Component line = ((TextComponent)Component.text(coords, NamedTextColor.GRAY)
               .clickEvent(ClickEvent.runCommand("/adminhome " + targetName + " tp " + home.getSlot())))
            .hoverEvent(HoverEvent.showText(Component.text("Click to teleport", NamedTextColor.YELLOW)));
         sender.sendMessage(line.append(Component.text("  [Delete]", NamedTextColor.RED)
            .clickEvent(ClickEvent.runCommand("/adminhome " + targetName + " delete " + home.getSlot()))
            .hoverEvent(HoverEvent.showText(Component.text("Review deletion")))));
      }
   }

   private void teleportToPlayerHome(CommandSender sender, List<Home> homes, String rawNumber) {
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
      boolean nested = command.getName().equalsIgnoreCase("home") && args.length > 1 && args[0].equalsIgnoreCase("admin");
      if (command.getName().equalsIgnoreCase("adminhome") || nested) {
         return adminSuggestions(sender, nested ? java.util.Arrays.copyOfRange(args, 1, args.length) : args);
      }
      if (command.getName().equalsIgnoreCase("home") && args.length == 1) {
         if (sender.hasPermission("darkcore.homes.admin")) {
            if ("admin".startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) result.add("admin");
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
         return players.suggest(args[1]);
      } else if (command.getName().equalsIgnoreCase("home")
         && args.length == 3
         && args[0].equalsIgnoreCase("viewhome")
         && sender.hasPermission("darkcore.homes.admin")) {
         OfflinePlayer target = resolve(args[1]);
         if (target == null) return result;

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
         for (int i = 1, max = module.getConfig().getMaxHomes(player); i <= max; i++) {
            if (String.valueOf(i).startsWith(prefix)) {
               result.add(String.valueOf(i));
            }
         }
      }
   }

   private List<String> adminSuggestions(CommandSender sender, String[] args) {
      List<String> result = new ArrayList<>();
      if (!sender.hasPermission(ADMIN)) return List.of();
      if (args.length == 1) {
         return players.suggest(args[0]);
      } else if (args.length == 2) result.addAll(ACTIONS);
      else if (args.length == 3 && !args[1].equalsIgnoreCase("clear") && !args[1].equalsIgnoreCase("list")) {
         OfflinePlayer target = resolve(args[0]);
         if (target != null) {
            if (args[1].equalsIgnoreCase("set")) {
               for (int i = 1, max = module.getConfig().getMaxPages() * 7; i <= max; i++) result.add(String.valueOf(i));
            } else for (Home h : module.getStorage().getHomes(target.getUniqueId())) result.add(String.valueOf(h.getSlot()));
         }
      }
      if (args.length > 0) result.removeIf(value -> !value.regionMatches(true, 0, args[args.length-1], 0, args[args.length-1].length()));
      return result;
   }
}
