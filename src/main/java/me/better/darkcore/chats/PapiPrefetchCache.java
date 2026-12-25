package me.better.darkcore.chats;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.better.darkcore.hooks.PlaceholderHook;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class PapiPrefetchCache {
   private static final Pattern TOKEN_PATTERN = Pattern.compile("%[a-zA-Z0-9_]+%");
   private final JavaPlugin plugin;
   private final Set<String> tokens = ConcurrentHashMap.newKeySet();
   private final Map<UUID, Map<String, String>> cache = new ConcurrentHashMap<>();
   private final Deque<UUID> refreshQueue = new ConcurrentLinkedDeque<>();
   private ScheduledTask task;

   public PapiPrefetchCache(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public void start(List<String> templates, boolean enabled, long refreshIntervalTicks, int maxPlayersPerRun) {
      this.stop();
      this.tokens.clear();
      this.cache.clear();

      for (String template : templates) {
         Matcher matcher = TOKEN_PATTERN.matcher(template);

         while (matcher.find()) {
            this.tokens.add(matcher.group());
         }
      }

      if (enabled && !this.tokens.isEmpty() && PlaceholderHook.isPresent()) {
         this.task = FoliaTasks.globalTimer(this.plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
               if (!this.refreshQueue.contains(player.getUniqueId())) {
                  this.refreshQueue.add(player.getUniqueId());
               }
            }

            int refreshed = 0;

            while (refreshed < maxPlayersPerRun && !this.refreshQueue.isEmpty()) {
               UUID uuid = this.refreshQueue.poll();
               Player playerx = Bukkit.getPlayer(uuid);
               if (playerx != null) {
                  FoliaTasks.entity(this.plugin, playerx, () -> this.refresh(playerx));
                  refreshed++;
               }
            }
         }, 20L, Math.max(1L, refreshIntervalTicks));
      }
   }

   private void refresh(Player player) {
      Map<String, String> values = new HashMap<>();

      for (String token : this.tokens) {
         values.put(token, PlaceholderHook.parse(player, token));
      }

      this.cache.put(player.getUniqueId(), values);
   }

   public String apply(Player player, String template) {
      Map<String, String> values = this.cache.get(player.getUniqueId());
      String result = template;
      if (values != null) {
         for (Entry<String, String> entry : values.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
         }
      }

      return result;
   }

   public void clear(UUID player) {
      this.cache.remove(player);
      this.refreshQueue.remove(player);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }
}
