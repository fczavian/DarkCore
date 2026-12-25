package me.better.darkcore.leaderboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.leaderboard.storage.LeaderboardStorage;
import me.better.darkcore.leaderboard.storage.StatCache;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

public class LeaderboardService {
   public static final String STAT_KILLS = "kills";
   public static final String STAT_DEATHS = "deaths";
   public static final String STAT_BLOCKMINED = "blockmined";
   public static final String STAT_PLAYTIME = "playtime";
   private final LeaderboardStorage storage;
   private final StatCache cache;
   private final Map<String, List<LeaderboardTopEntry>> topLists = new ConcurrentHashMap<>();

   public LeaderboardService(LeaderboardStorage storage, StatCache cache) {
      this.storage = storage;
      this.cache = cache;
   }

   public void prewarm(UUID uuid) {
      for (String stat : new String[]{"kills", "deaths", "blockmined", "playtime"}) {
         if (this.cache.get(uuid, stat) == null) {
            Double stored = this.storage.getValue(uuid, stat);
            this.cache.put(uuid, stat, stored != null ? stored : 0.0, false);
         }
      }
   }

   public double getValue(UUID uuid, String stat) {
      Double cached = this.cache.get(uuid, stat);
      if (cached != null) {
         return cached;
      } else {
         Double stored = this.storage.getValue(uuid, stat);
         double value = stored != null ? stored : 0.0;
         this.cache.put(uuid, stat, value, false);
         return value;
      }
   }

   public void setValue(UUID uuid, String stat, double value) {
      this.cache.put(uuid, stat, Math.max(0.0, value), true);
   }

   public double increment(UUID uuid, String stat, double amount) {
      double updated = Math.max(0.0, this.getValue(uuid, stat) + amount);
      this.cache.put(uuid, stat, updated, true);
      return updated;
   }

   public StatCache getCache() {
      return this.cache;
   }

   public LeaderboardStorage getStorage() {
      return this.storage;
   }

   public List<LeaderboardTopEntry> getTop(String stat) {
      return this.topLists.getOrDefault(stat, List.of());
   }

   public void refreshTop(String stat, int size) {
      List<Entry<UUID, Double>> top = this.storage.getTop(stat, size);
      List<LeaderboardTopEntry> entries = new ArrayList<>();
      int rank = 1;

      for (Entry<UUID, Double> entry : top) {
         OfflinePlayer player = Bukkit.getOfflinePlayer(entry.getKey());
         String name = player.getName() != null ? player.getName() : entry.getKey().toString().substring(0, 8);
         entries.add(new LeaderboardTopEntry(rank++, entry.getKey(), name, entry.getValue()));
      }

      this.topLists.put(stat, entries);
   }
}
