package me.better.darkcore.killstreak;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.Map.Entry;
import me.better.darkcore.DarkCore;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.ItemBuilder;
import me.better.darkcore.util.ModuleConfig;
import me.better.darkcore.util.NumberFormatUtil;
import me.better.darkcore.util.DarkGuards;
import me.better.darkcore.util.async.YamlSaver;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class KillStreakModule implements HuntModule, Listener {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private final Map<UUID, Integer> streaks = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Map<UUID, Long>> lastKillOf = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Integer> best = Collections.synchronizedMap(new HashMap<>());
   private File bestFile;
   private YamlConfiguration bestData;
   private YamlSaver bestSaver;

   public KillStreakModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "killstreak";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "killstreak/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "killstreak/messages.yml");

      try (InputStream in = this.plugin.getResource(ConfigPaths.map("killstreak/messages.yml"))) {
         if (in != null) {
            this.messagesFile.yaml().setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
         }
      } catch (IOException var6) {
      }

      this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
      PluginCommand command = this.plugin.getCommand("killstreak");
      if (command == null) {
         this.plugin.getLogger().warning("Kill streak command 'killstreak' is missing from plugin.yml!");
      } else {
         command.setExecutor(
            (sender, cmd, label, args) -> {
               if (args.length > 0 && args[0].equalsIgnoreCase("top")) {
                  this.showTop(sender);
                  return true;
               } else {
                  Player target = args.length > 0 ? Bukkit.getPlayerExact(args[0]) : (sender instanceof Player p ? p : null);
                  if (target == null) {
                     sender.sendMessage(this.message(args.length > 0 ? "not-online" : "players-only", Map.of("%player%", args.length > 0 ? args[0] : "")));
                     return true;
                  } else {
                     sender.sendMessage(
                        this.message(
                           "check",
                           Map.of(
                              "%player%",
                              target.getName(),
                              "%streak%",
                              String.valueOf(this.getStreak(target.getUniqueId())),
                              "%best%",
                              String.valueOf(this.getBest(target.getUniqueId()))
                           )
                        )
                     );
                     return true;
                  }
               }
            }
         );
         command.setTabCompleter((sender, cmd, alias, args) -> {
            List<String> out = new ArrayList<>();
            if (args.length == 1) {
               if ("top".startsWith(args[0].toLowerCase())) {
                  out.add("top");
               }

               for (Player p : Bukkit.getOnlinePlayers()) {
                  if (p.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
                     out.add(p.getName());
                  }
               }
            }

            return out;
         });
         this.loadBest();
      }
   }

   @Override
   public void disable() {
      HandlerList.unregisterAll(this);
      if (this.bestSaver != null) {
         this.bestSaver.shutdown();
      }
   }

   private void loadBest() {
      this.bestFile = new File(DatabaseFolder.of(this.plugin, "killstreak"), "best.yml");
      this.bestData = YamlConfiguration.loadConfiguration(this.bestFile);
      this.best.clear();

      for (String key : this.bestData.getKeys(false)) {
         try {
            this.best.put(UUID.fromString(key), this.bestData.getInt(key));
         } catch (IllegalArgumentException var4) {
         }
      }

      this.bestSaver = new YamlSaver(this.plugin, "KillStreakBest", this.bestFile, () -> this.bestData);
   }

   private void recordBest(UUID player, int streak) {
      if (streak > this.best.getOrDefault(player, 0)) {
         this.best.put(player, streak);
         this.bestData.set(player.toString(), streak);
         this.bestSaver.requestSave();
      }
   }

   public int getBest(UUID player) {
      return this.best.getOrDefault(player, 0);
   }

   public List<Entry<UUID, Integer>> getTopBest() {
      List<Entry<UUID, Integer>> sorted = new ArrayList<>(this.best.entrySet());
      sorted.sort((x, y) -> Integer.compare(y.getValue(), x.getValue()));
      return sorted;
   }

   public List<Entry<UUID, Integer>> getTopCurrent() {
      List<Entry<UUID, Integer>> sorted = new ArrayList<>(this.streaks.entrySet());
      sorted.removeIf(e -> e.getValue() <= 0);
      sorted.sort((x, y) -> Integer.compare(y.getValue(), x.getValue()));
      return sorted;
   }

   private void showTop(CommandSender viewer) {
      int size = Math.max(1, this.configFile.yaml().getInt("top-size", 10));
      viewer.sendMessage(this.message("top-best-header"));
      List<Entry<UUID, Integer>> bestList = this.getTopBest();
      if (bestList.isEmpty()) {
         viewer.sendMessage(this.message("top-empty"));
      }

      for (int i = 0; i < Math.min(size, bestList.size()); i++) {
         viewer.sendMessage(this.topLine(i + 1, bestList.get(i)));
      }

      List<Entry<UUID, Integer>> current = this.getTopCurrent();
      if (!current.isEmpty()) {
         viewer.sendMessage(this.message("top-current-header"));

         for (int i = 0; i < Math.min(5, current.size()); i++) {
            viewer.sendMessage(this.topLine(i + 1, current.get(i)));
         }
      }

      if (viewer instanceof Player player) {
         viewer.sendMessage(
            this.message(
               "top-you",
               Map.of("%streak%", String.valueOf(this.getStreak(player.getUniqueId())), "%best%", String.valueOf(this.getBest(player.getUniqueId())))
            )
         );
      }
   }

   private String topLine(int rank, Entry<UUID, Integer> entry) {
      String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
      return this.message(
         "top-line", Map.of("%rank%", String.valueOf(rank), "%player%", name != null ? name : "?", "%streak%", String.valueOf(entry.getValue()))
      );
   }

   @Override
   public void reload() {
      this.disable();
      this.enable();
   }

   public int getStreak(UUID player) {
      return this.streaks.getOrDefault(player, 0);
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDeath(PlayerDeathEvent event) {
      Player victim = event.getEntity();
      Player killer = victim.getKiller();
      int ended = this.streaks.getOrDefault(victim.getUniqueId(), 0);
      this.streaks.remove(victim.getUniqueId());
      if (ended >= this.configFile.yaml().getInt("announce-ended-at", 5)) {
         Map<String, String> values = Map.of(
            "%victim%",
            victim.getName(),
            "%killer%",
            killer != null && killer != victim ? killer.getName() : this.message("nobody"),
            "%streak%",
            String.valueOf(ended)
         );
         Bukkit.broadcastMessage(this.message(killer != null && killer != victim ? "ended-by" : "ended", values));
      }

      if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId()) && this.counts(killer, victim)) {
         int streak = this.streaks.merge(killer.getUniqueId(), 1, Integer::sum);
         this.recordBest(killer.getUniqueId(), streak);
         this.reward(killer, streak);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.lastKillOf.remove(event.getPlayer().getUniqueId());
      if (this.configFile.yaml().getBoolean("reset-on-quit", true)) {
         this.streaks.remove(event.getPlayer().getUniqueId());
      }
   }

   private boolean counts(Player killer, Player victim) {
      if (this.configFile.yaml().getStringList("disabled-worlds").contains(victim.getWorld().getName())) {
         return false;
      } else if (this.configFile.yaml().getBoolean("ignore-same-ip", true) && this.sameIp(killer, victim)) {
         return false;
      } else {
         long cooldown = this.configFile.yaml().getLong("same-victim-cooldown-minutes", 10L) * 60000L;
         long now = System.currentTimeMillis();
         Map<UUID, Long> mine = this.lastKillOf.computeIfAbsent(killer.getUniqueId(), id -> new HashMap<>());
         Long last = mine.get(victim.getUniqueId());
         mine.put(victim.getUniqueId(), now);
         return last == null || now - last >= cooldown;
      }
   }

   private boolean sameIp(Player a, Player b) {
      InetSocketAddress first = a.getAddress();
      InetSocketAddress second = b.getAddress();
      return first != null && second != null && first.getAddress() != null && first.getAddress().equals(second.getAddress());
   }

   private void reward(Player killer, int streak) {
      ConfigurationSection milestone = this.configFile.yaml().getConfigurationSection("milestones." + streak);
      if (milestone != null) {
         double money = milestone.getDouble("money", 0.0);
         double bounty = 0.0;
         if (money > 0.0) {
            EconomyHook.deposit(killer, money);
         }

         for (String raw : milestone.getStringList("commands")) {
            DarkGuards.dispatch(Bukkit.getConsoleSender(), raw.replace("%player%", killer.getName()));
         }

         double bountyTotal = 0.0;
         Map<String, String> values = Map.of(
            "%player%",
            killer.getName(),
            "%streak%",
            String.valueOf(streak),
            "%money%",
            NumberFormatUtil.abbreviate(money),
            "%bounty%",
            NumberFormatUtil.abbreviate(bounty),
            "%bounty_total%",
            NumberFormatUtil.abbreviate(bountyTotal)
         );
         if (milestone.getBoolean("broadcast", true)) {
            Bukkit.broadcastMessage(this.message(bounty > 0.0 ? "milestone-bounty" : "milestone", values));
         }

         if (money > 0.0) {
            killer.sendMessage(this.message("reward", values));
         }

         String sound = this.configFile.yaml().getString("milestone-sound", "UI_TOAST_CHALLENGE_COMPLETE");

         try {
            killer.playSound(killer.getLocation(), Sound.valueOf(sound.toUpperCase()), 1.0F, 1.0F);
         } catch (IllegalArgumentException var13) {
         }
      }
   }

   public String message(String key) {
      return this.message(key, Map.of());
   }

   public String message(String key, Map<String, String> placeholders) {
      String raw = this.messagesFile.yaml().getString(key);
      if (raw == null) {
         raw = key;
      }

      String withPrefix = raw.replace("{prefix}", this.messagesFile.yaml().getString("prefix", ""));
      return ColorUtil.color(ItemBuilder.placeholders(withPrefix, placeholders));
   }
}
