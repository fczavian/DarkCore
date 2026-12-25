package me.better.darkcore.essentials;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import me.better.darkcore.cosmetics.CosmeticStorage;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class NickFeature implements CommandExecutor, TabCompleter, Listener {
   private static final String PERM = "darkcore.essentials.nick";
   private static final String PERM_COLOR = "darkcore.essentials.nick.color";
   private static final String PERM_OTHERS = "darkcore.essentials.nick.others";
   private static final Pattern PLAIN = Pattern.compile("[A-Za-z0-9_]{3,16}");
   private final EssentialsModule module;
   private final CosmeticStorage storage;

   public NickFeature(EssentialsModule module, JavaPlugin plugin) {
      this.module = module;
      this.storage = new CosmeticStorage(plugin, "database/essentials/nicks.yml", "nicks");
   }

   public void shutdown() {
      this.storage.shutdown();
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onJoin(PlayerJoinEvent event) {
      this.apply(event.getPlayer());
   }

   public void applyAll() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.apply(p);
      }
   }

   private void apply(Player player) {
      String nick = this.storage.get(player.getUniqueId());
      String display = nick == null ? player.getName() : ColorUtil.color(nick + "&r");
      player.setDisplayName(display);
      if (this.module.getConfigFile().yaml().getBoolean("nick.tab-list", true)) {
         player.setPlayerListName(display);
      }
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("darkcore.essentials.nick")) {
         sender.sendMessage(this.msg("no-permission", "&fYou do not have permission to use this command!", Map.of()));
         return true;
      } else if (args.length == 0) {
         sender.sendMessage(this.msg("nick-usage", "&f/nick <name|off>", Map.of()));
         return true;
      } else {
         Player target;
         String value;
         if (args.length >= 2) {
            if (!sender.hasPermission("darkcore.essentials.nick.others")) {
               sender.sendMessage(this.msg("no-permission", "&fYou do not have permission to use this command!", Map.of()));
               return true;
            }

            target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
               sender.sendMessage(this.msg("player-not-found", "&fPlayer &#FF003E%player% &fwas not found!", Map.of("%player%", args[0])));
               return true;
            }

            value = args[1];
         } else {
            if (!(sender instanceof Player player)) {
               sender.sendMessage(this.msg("nick-usage", "&f/nick <name|off>", Map.of()));
               return true;
            }

            target = player;
            value = args[0];
         }

         if (value.equalsIgnoreCase("off") || value.equalsIgnoreCase("reset")) {
            this.storage.set(target.getUniqueId(), null);
            this.apply(target);
            sender.sendMessage(this.msg("nick-removed", "&fNickname removed for &#FF003E%player%&f.", Map.of("%player%", target.getName())));
            return true;
         } else if (value.contains("&") && !sender.hasPermission("darkcore.essentials.nick.color")) {
            sender.sendMessage(this.msg("nick-no-color", "&fYou can't use colors in your nickname.", Map.of()));
            return true;
         } else {
            String plain = ColorUtil.strip(value);
            if (!PLAIN.matcher(plain).matches()) {
               sender.sendMessage(this.msg("nick-invalid", "&fNicknames must be 3-16 letters, numbers or _.", Map.of()));
               return true;
            } else if (this.isSomeoneElse(plain, target)) {
               sender.sendMessage(this.msg("nick-taken", "&fThat's another player's name.", Map.of()));
               return true;
            } else {
               String prefix = this.module.getConfigFile().yaml().getString("nick.prefix", "");
               this.storage.set(target.getUniqueId(), prefix + value);
               this.apply(target);
               sender.sendMessage(
                  this.msg("nick-set", "&fNickname set to %nick%&f.", Map.of("%nick%", ColorUtil.color(prefix + value), "%player%", target.getName()))
               );
               return true;
            }
         }
      }
   }

   private boolean isSomeoneElse(String plain, Player target) {
      if (plain.equalsIgnoreCase(target.getName())) {
         return false;
      } else {
         Player online = Bukkit.getPlayerExact(plain);
         if (online != null) {
            return true;
         } else {
            OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(plain);
            return cached != null && cached.hasPlayedBefore();
         }
      }
   }

   private String msg(String key, String def, Map<String, String> values) {
      return this.module.getMessages().getOrDefault(key, def, values);
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> out = new ArrayList<>();
      if (args.length == 1) {
         if ("off".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            out.add("off");
         }

         if (sender.hasPermission("darkcore.essentials.nick.others")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
               if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
                  out.add(p.getName());
               }
            }
         }
      }

      return out;
   }
}
