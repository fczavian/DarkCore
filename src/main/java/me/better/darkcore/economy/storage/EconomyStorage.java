package me.better.darkcore.economy.storage;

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

public class EconomyStorage extends OptimizedStorage {
   public EconomyStorage(JavaPlugin plugin, File dataFolder) {
      super(plugin, new File(new File(dataFolder, "economy"), "economy.db"), "EconomyStorage");
   }

   @Override
   public void connect() {
      super.connect();
   }

   @Override
   protected void createTables() throws SQLException {
      try (Statement statement = this.readConnection.createStatement()) {
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS economy_balances (\n    uuid     VARCHAR(36) NOT NULL,\n    currency VARCHAR(32) NOT NULL,\n    balance  DOUBLE      NOT NULL DEFAULT 0,\n    PRIMARY KEY (uuid, currency)\n)\n"
         );
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS economy_log (\n    id            INTEGER PRIMARY KEY AUTOINCREMENT,\n    uuid          VARCHAR(36) NOT NULL,\n    currency      VARCHAR(32) NOT NULL,\n    type          VARCHAR(24) NOT NULL,\n    amount        DOUBLE      NOT NULL,\n    balance_after DOUBLE      NOT NULL,\n    actor         VARCHAR(36),\n    created_at    BIGINT      NOT NULL\n)\n"
         );
      }
   }

   public synchronized Double getBalance(UUID uuid, String currency) {
      String sql = "SELECT balance FROM economy_balances WHERE uuid = ? AND currency = ?";

      try {
         Double var6;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, currency);

            try (ResultSet rs = statement.executeQuery()) {
               if (!rs.next()) {
                  return null;
               }

               var6 = rs.getDouble("balance");
            }
         }

         return var6;
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load balance for " + uuid + "/" + currency, (Throwable)var12);
         return null;
      }
   }

   public void saveBalance(UUID uuid, String currency, double balance) {
      this.syncWrite(
         "saveBalance:" + uuid + ":" + currency,
         writeConn -> {
            String sql = "INSERT INTO economy_balances (uuid, currency, balance) VALUES (?, ?, ?) ON CONFLICT(uuid, currency) DO UPDATE SET balance = excluded.balance";

            try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
               statement.setString(1, uuid.toString());
               statement.setString(2, currency);
               statement.setDouble(3, balance);
               statement.executeUpdate();
            }
         }
      );
   }

   public void saveBalances(Map<String, Double> entries) {
      if (!entries.isEmpty()) {
         this.syncWrite(
            "saveBalances:" + entries.size() + "entries",
            writeConn -> {
               String sql = "INSERT INTO economy_balances (uuid, currency, balance) VALUES (?, ?, ?) ON CONFLICT(uuid, currency) DO UPDATE SET balance = excluded.balance";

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
            }
         );
      }
   }

   public synchronized List<Entry<UUID, Double>> getTop(String currency, int limit) {
      List<Entry<UUID, Double>> result = new ArrayList<>();
      String sql = "SELECT uuid, balance FROM economy_balances WHERE currency = ? ORDER BY balance DESC LIMIT ?";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, currency);
         statement.setInt(2, limit);

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               result.add(Map.entry(UUID.fromString(rs.getString("uuid")), rs.getDouble("balance")));
            }
         }
      } catch (SQLException var13) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load leaderboard for " + currency, (Throwable)var13);
      }

      return result;
   }

   public synchronized List<Entry<UUID, Double>> getTopAbove(String currency, double minimumBalance, int limit) {
      List<Entry<UUID, Double>> result = new ArrayList<>();
      String sql = "SELECT uuid, balance FROM economy_balances WHERE currency = ? AND balance >= ? ORDER BY balance DESC LIMIT ?";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, currency);
         statement.setDouble(2, minimumBalance);
         statement.setInt(3, limit);

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               result.add(Map.entry(UUID.fromString(rs.getString("uuid")), rs.getDouble("balance")));
            }
         }
      } catch (SQLException var15) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load leaderboard for " + currency, (Throwable)var15);
      }

      return result;
   }

   public void insertLog(UUID uuid, String currency, String type, double amount, double balanceAfter, String actor, long timestamp) {
      this.asyncWrite("insertLog:" + uuid, writeConn -> {
         String sql = "INSERT INTO economy_log (uuid, currency, type, amount, balance_after, actor, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)";

         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, currency);
            statement.setString(3, type);
            statement.setDouble(4, amount);
            statement.setDouble(5, balanceAfter);
            statement.setString(6, actor);
            statement.setLong(7, timestamp);
            statement.executeUpdate();
         }
      });
   }

   @Override
   public void disconnect() {
      super.disconnect();
   }

   @Override
   public long getPendingWrites() {
      return super.getPendingWrites();
   }
}
