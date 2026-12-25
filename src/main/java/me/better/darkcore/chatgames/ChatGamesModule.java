package me.better.darkcore.chatgames;

import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.DarkGuards;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class ChatGamesModule implements HuntModule, Listener, TabExecutor {
   private final JavaPlugin plugin;
   private YamlConfiguration config;
   private volatile ChatGamesModule.Round current;
   private ScheduledTask nextTask;
   private ScheduledTask timeoutTask;
   private long nextAt;

   public ChatGamesModule(JavaPlugin var1) {
      this.plugin = var1;
   }

   @Override
   public String getName() {
      return "chatgames";
   }

   @Override
   public void enable() {
   }

   @Override
   public void reload() {
   }

   @Override
   public void disable() {
      HandlerList.unregisterAll(this);
      this.cancelTasks();
      this.current = null;
   }

   private void reloadConfig() {
      File var1 = new File(this.plugin.getDataFolder(), "chatgames/config.yml");
      this.config = YamlConfiguration.loadConfiguration(var1);
   }

   private void cancelTasks() {
      if (this.nextTask != null) {
         this.nextTask.cancel();
         this.nextTask = null;
      }

      if (this.timeoutTask != null) {
         this.timeoutTask.cancel();
         this.timeoutTask = null;
      }
   }

   private void scheduleNext() {
      if (this.nextTask != null) {
         this.nextTask.cancel();
      }

      if (!this.config.getBoolean("enabled", true)) {
         this.nextTask = null;
         this.nextAt = 0L;
      } else {
         long var1 = Math.max(20L, this.config.getLong("interval-seconds", 300L) * 20L);
         this.nextAt = System.currentTimeMillis() + var1 * 50L;
         this.nextTask = Bukkit.getGlobalRegionScheduler().runDelayed(this.plugin, var1x -> {
            this.nextTask = null;
            if (this.current != null || Bukkit.getOnlinePlayers().size() < this.config.getInt("min-players", 1)) {
               this.scheduleNext();
            } else if (!this.start(null)) {
               this.scheduleNext();
            }
         }, var1);
      }
   }

   private boolean start(String var1) {
      if (this.current != null) {
         return false;
      } else {
         List var2 = List.of("unreverse", "math", "trivia", "multiple-choice", "reaction");
         String var3 = var1 == null ? this.weightedType(var2) : var1.toLowerCase(Locale.ROOT);
         if (!var2.contains(var3)) {
            return false;
         } else {
            ChatGamesModule.Round var4 = this.create(var3);
            if (var4 == null) {
               return false;
            } else {
               if (this.nextTask != null) {
                  this.nextTask.cancel();
                  this.nextTask = null;
               }

               this.current = var4;
               ArrayList<String> var5 = new ArrayList<>(List.of("", "&#FF003E&lCHATGAMES &7| &f" + var4.title, "&f" + var4.instruction + " &#FF003E" + var4.question));

               for (String var7 : var4.options) {
                  var5.add("&7" + var7);
               }

               var5.add("&7Answer in &#FF003E" + var4.seconds + " seconds &7• &fWin 5 Iron Blocks");
               var5.add("");
               this.announce(var5.toArray(String[]::new));
               this.soundAll(Sound.BLOCK_NOTE_BLOCK_PLING);
               this.timeoutTask = Bukkit.getGlobalRegionScheduler().runDelayed(this.plugin, var2x -> {
                  if (this.current == var4 && var4.claimed.compareAndSet(false, true)) {
                     this.current = null;
                     this.timeoutTask = null;
                     this.announce("&#33FF9C&lCHAT GAMES &7▶ &fTime is up! Answer: &#FF003E" + var4.answer);
                     this.scheduleNext();
                  }
               }, var4.seconds * 20L);
               return true;
            }
         }
      }
   }

   private String weightedType(List<String> var1) {
      int var2 = var1.stream().mapToInt(var1x -> Math.max(0, this.config.getInt("games." + var1x + ".weight", 1))).sum();
      if (var2 == 0) {
         return (String)var1.get(ThreadLocalRandom.current().nextInt(var1.size()));
      } else {
         int var3 = ThreadLocalRandom.current().nextInt(var2);

         for (String var5 : var1) {
            var3 -= Math.max(0, this.config.getInt("games." + var5 + ".weight", 1));
            if (var3 < 0) {
               return var5;
            }
         }

         return (String)var1.getFirst();
      }
   }

   private ChatGamesModule.Round create(String var1) {
      ThreadLocalRandom var2 = ThreadLocalRandom.current();
      int var3 = Math.max(5, this.config.getInt("answer-time-seconds", 20));
      switch (var1) {
         case "unreverse":
            List var17 = this.config.getStringList("words");
            if (var17.isEmpty()) {
               return null;
            }

            String var21 = ((String)var17.get(var2.nextInt(var17.size()))).trim();
            return new ChatGamesModule.Round(
               "UNREVERSE", "Type the original word:", new StringBuilder(var21).reverse().toString(), var21, Set.of(normalize(var21)), List.of(), var3
            );
         case "math":
            int var16 = var2.nextInt(2, 21);
            int var20 = var2.nextInt(2, 21);
            String var24 = List.of("+", "-", "×").get(var2.nextInt(3));
            int var28 = var24.equals("+") ? var16 + var20 : (var24.equals("-") ? var16 - var20 : var16 * var20);
            return new ChatGamesModule.Round(
               "MATH", "Solve:", var16 + " " + var24 + " " + var20 + " = ?", String.valueOf(var28), Set.of(String.valueOf(var28)), List.of(), var3
            );
         case "trivia":
            List var15 = this.config.getMapList("trivia");
            if (var15.isEmpty()) {
               return null;
            } else {
               Map var19 = (Map)var15.get(var2.nextInt(var15.size()));
               if (var19.get("answers") instanceof List var27 && !var27.isEmpty()) {
                  HashSet var29 = new HashSet();

                  for (Object var31 : var27) {
                     var29.add(normalize(String.valueOf(var31)));
                  }

                  return new ChatGamesModule.Round(
                     "TRIVIA", "Answer:", String.valueOf(var19.get("question")), String.valueOf(var27.getFirst()), var29, List.of(), var3
                  );
               }

               return null;
            }
         case "multiple-choice":
            List var14 = this.config.getMapList("multiple-choice");
            if (var14.isEmpty()) {
               return null;
            } else {
               Map var18 = (Map)var14.get(var2.nextInt(var14.size()));
               if (var18.get("options") instanceof List var22 && !var22.isEmpty()) {
                  String var26 = String.valueOf(var18.get("correct")).toUpperCase(Locale.ROOT);
                  int var10 = var26.charAt(0) - 'A';
                  if (var10 >= 0 && var10 < var22.size()) {
                     String var11 = String.valueOf(var22.get(var10));
                     ArrayList var12 = new ArrayList();

                     for (int var13 = 0; var13 < var22.size(); var13++) {
                        var12.add((char)(65 + var13) + ") " + var22.get(var13));
                     }

                     return new ChatGamesModule.Round(
                        "QUIZ",
                        "Choose A, B, C, or D:",
                        String.valueOf(var18.get("question")),
                        var26 + ") " + var11,
                        Set.of(normalize(var26), normalize(var11)),
                        var12,
                        var3
                     );
                  }

                  return null;
               }

               return null;
            }
         case "reaction":
            String var6 = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
            int var7 = Math.max(3, Math.min(8, this.config.getInt("reaction.code-length", 4)));
            StringBuilder var8 = new StringBuilder();

            for (int var9 = 0; var9 < var7; var9++) {
               var8.append(var6.charAt(var2.nextInt(var6.length())));
            }

            return new ChatGamesModule.Round(
               "FAST TYPE", "Type this code:", var8.toString(), var8.toString(), Set.of(normalize(var8.toString())), List.of(), var3
            );
         default:
            return null;
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onChat(AsyncChatEvent var1) {
      ChatGamesModule.Round var2 = this.current;
      if (var2 != null && !var2.claimed.get()) {
         String var3 = PlainTextComponentSerializer.plainText().serialize(var1.message());
         if (var2.accepted.contains(normalize(var3)) && var2.claimed.compareAndSet(false, true)) {
            Player var4 = var1.getPlayer();
            long var5 = System.currentTimeMillis() - var2.startedAt;
            var4.getScheduler().run(this.plugin, var5x -> this.win(var4, var2, var5), () -> Bukkit.getGlobalRegionScheduler().run(this.plugin, var2x -> {
               if (this.current == var2) {
                  this.current = null;
                  this.scheduleNext();
               }
            }));
         }
      }
   }

   private void win(Player var1, ChatGamesModule.Round var2, long var3) {
      if (this.current == var2) {
         this.current = null;
         if (this.timeoutTask != null) {
            this.timeoutTask.cancel();
            this.timeoutTask = null;
         }

         Map<Integer, ItemStack> var5 = var1.getInventory().addItem(new ItemStack[]{new ItemStack(Material.IRON_BLOCK, 5)});

         for (ItemStack var7 : var5.values()) {
            DarkGuards.drop(var1.getWorld(), var1.getLocation(), var7);
         }

         String var8 = String.format(Locale.ROOT, "%.1f", var3 / 1000.0);
         this.announce(
            "",
            "&#FF003E&lCHATGAMES &7| &fWINNER",
            "&#FF003E" + var1.getName() + " &fanswered &#FF003E" + var2.answer + " &7(" + var8 + "s) &fand won &#FF003E5 Iron Blocks&f!",
            ""
         );
         var1.playSound(var1.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
         this.scheduleNext();
      }
   }

   private static String normalize(String var0) {
      return var0.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
   }

   private void announce(String... var1) {
      for (String var5 : var1) {
         String var6 = ColorUtil.color(var5);

         for (Player var8 : Bukkit.getOnlinePlayers()) {
            var8.getScheduler().run(this.plugin, var2 -> var8.sendMessage(var6), null);
         }

         Bukkit.getConsoleSender().sendMessage(var6);
      }
   }

   private void soundAll(Sound var1) {
      for (Player var3 : Bukkit.getOnlinePlayers()) {
         var3.getScheduler().run(this.plugin, var2 -> var3.playSound(var3.getLocation(), var1, 0.8F, 1.0F), null);
      }
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      String var5 = var4.length == 0 ? "" : var4[0].toLowerCase(Locale.ROOT);
      if ((var5.equals("start") || var5.equals("stop") || var5.equals("reload")) && !var1.hasPermission("darkcore.chatgames.admin")) {
         var1.sendMessage(ColorUtil.color("&#33FF9C&lCHAT GAMES &7▶ &fNo permission."));
         return true;
      } else {
         switch (var5) {
            case "start":
               var1.sendMessage(
                  ColorUtil.color(
                     this.start(var4.length > 1 ? var4[1] : null)
                        ? "&#33FF9C&lCHAT GAMES &7▶ &fRound started."
                        : "&#33FF9C&lCHAT GAMES &7▶ &fA round is running or the game type is unavailable."
                  )
               );
               break;
            case "stop":
               ChatGamesModule.Round var9 = this.current;
               if (var9 != null && var9.claimed.compareAndSet(false, true)) {
                  this.current = null;
                  if (this.timeoutTask != null) {
                     this.timeoutTask.cancel();
                     this.timeoutTask = null;
                  }

                  this.announce("&#33FF9C&lCHAT GAMES &7▶ &fRound stopped. Answer: &#FF003E" + var9.answer);
                  this.scheduleNext();
               } else {
                  var1.sendMessage(ColorUtil.color("&#33FF9C&lCHAT GAMES &7▶ &fNo round is running."));
               }
               break;
            case "reload":
               this.reload();
               var1.sendMessage(ColorUtil.color("&#33FF9C&lCHAT GAMES &7▶ &fConfig reloaded."));
               break;
            default:
               ChatGamesModule.Round var8 = this.current;
               var1.sendMessage(
                  ColorUtil.color(
                     var8 == null
                        ? "&#33FF9C&lCHAT GAMES &7▶ &fNext round in &7" + Math.max(0L, (this.nextAt - System.currentTimeMillis()) / 1000L) + "s"
                        : "&#33FF9C&lCHAT GAMES &7▶ &f"
                           + var8.question
                           + " &7("
                           + Math.max(0L, var8.seconds - (System.currentTimeMillis() - var8.startedAt) / 1000L)
                           + "s left)"
                  )
               );
         }

         return true;
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!var1.hasPermission("darkcore.chatgames.admin")) {
         return List.of();
      } else {
         List<String> var5 = var4.length == 1
            ? List.of("start", "stop", "reload")
            : (var4.length == 2 && var4[0].equalsIgnoreCase("start") ? List.of("unreverse", "math", "trivia", "multiple-choice", "reaction") : List.of());
         String var6 = var4.length == 0 ? "" : var4[var4.length - 1].toLowerCase(Locale.ROOT);
         return var5.stream().filter(var1x -> var1x.startsWith(var6)).toList();
      }
   }

   private static final class Round {
      final String title;
      final String instruction;
      final String question;
      final String answer;
      final Set<String> accepted;
      final List<String> options;
      final int seconds;
      final long startedAt = System.currentTimeMillis();
      final AtomicBoolean claimed = new AtomicBoolean();

      Round(String var1, String var2, String var3, String var4, Set<String> var5, List<String> var6, int var7) {
         this.title = var1;
         this.instruction = var2;
         this.question = var3;
         this.answer = var4;
         this.accepted = var5;
         this.options = var6;
         this.seconds = var7;
      }
   }
}
