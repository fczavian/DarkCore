package me.better.darkcore.leaderboard.storage;

import java.io.File;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import me.better.darkcore.util.async.OptimizedStorage;
import org.bukkit.plugin.java.JavaPlugin;

public class LeaderboardStorage extends OptimizedStorage {
   public LeaderboardStorage(JavaPlugin plugin, File dataFolder) {
      super(plugin, new File(new File(dataFolder, "leaderboard"), "leaderboard.db"), "LeaderboardStorage");
   }

   @Override
   public void connect() {
      super.connect();
   }

   @Override
   public void disconnect() {
      super.disconnect();
   }

   @Override
   protected void createTables() throws SQLException {
      try (Statement statement = this.readConnection.createStatement()) {
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS leaderboard_stats (\n    uuid  VARCHAR(36) NOT NULL,\n    stat  VARCHAR(32) NOT NULL,\n    value DOUBLE      NOT NULL DEFAULT 0,\n    PRIMARY KEY (uuid, stat)\n)\n"
         );
      }
   }

   public synchronized Double getValue(UUID uuid, String stat) {
      String sql = "SELECT value FROM leaderboard_stats WHERE uuid = ? AND stat = ?";

      try {
         Double var6;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, stat);

            try (ResultSet rs = statement.executeQuery()) {
               if (!rs.next()) {
                  return null;
               }

               var6 = rs.getDouble("value");
            }
         }

         return var6;
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load stat value for " + uuid + "/" + stat, (Throwable)var12);
         return null;
      }
   }

   public void saveValues(Map<String, Double> entries) {
      if (!entries.isEmpty()) {
         this.syncWrite("saveValues", writeConn -> {
            String sql = "INSERT INTO leaderboard_stats (uuid, stat, value) VALUES (?, ?, ?) ON CONFLICT(uuid, stat) DO UPDATE SET value = excluded.value";

            try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
               for (Entry<String, Double> entry : entries.entrySet()) {
                  String[] parts = entry.getKey().split("\\|", 2);
                  if (parts.length == 2) {
                     statement.setString(1, parts[0]);
                     statement.setString(2, parts[1]);
                     statement.setDouble(3, entry.getValue());
                     statement.addBatch();
                  }
               }

               statement.executeBatch();
            }
         });
      }
   }

   public synchronized List<Entry<UUID, Double>> getTop(String stat, int limit) {
      List<Entry<UUID, Double>> result = new ArrayList<>();
      String sql = "SELECT uuid, value FROM leaderboard_stats WHERE stat = ? ORDER BY value DESC LIMIT ?";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, stat);
         statement.setInt(2, limit);

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               result.add(Map.entry(UUID.fromString(rs.getString("uuid")), rs.getDouble("value")));
            }
         }
      } catch (SQLException var13) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load leaderboard for " + stat, (Throwable)var13);
      }

      return result;
   }
}
