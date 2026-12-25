package me.better.darkcore.kits.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import me.better.darkcore.util.async.OptimizedStorage;
import org.bukkit.plugin.java.JavaPlugin;

public class KitStorage extends OptimizedStorage {
   private final Map<String, Long> recentCooldowns = new ConcurrentHashMap<>();

   public KitStorage(JavaPlugin plugin, File dataFolder) {
      super(plugin, new File(new File(dataFolder, "kits"), "kits.db"), "KitStorage");
   }

   @Override
   protected void createTables() throws SQLException {
      this.createTablesImpl(this.readConnection);
   }

   private void createTablesImpl(Connection connection) throws SQLException {
      try (Statement statement = connection.createStatement()) {
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS kit_cooldowns (\n    uuid       VARCHAR(36) NOT NULL,\n    kit        VARCHAR(64) NOT NULL,\n    last_claim BIGINT      NOT NULL,\n    next_claim BIGINT      NOT NULL,\n    PRIMARY KEY (uuid, kit)\n)\n"
         );
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS first_join_deliveries (\n    uuid      VARCHAR(36) PRIMARY KEY,\n    delivered BOOLEAN     NOT NULL\n)\n"
         );
      }
   }

   public synchronized long getNextClaim(UUID uuid, String kitKey) {
      Long recent = this.recentCooldowns.get(uuid + ":" + kitKey);
      if (recent != null && recent > System.currentTimeMillis()) {
         return recent;
      } else {
         String sql = "SELECT next_claim FROM kit_cooldowns WHERE uuid = ? AND kit = ?";

         try {
            long var7;
            try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
               statement.setString(1, uuid.toString());
               statement.setString(2, kitKey);

               try (ResultSet rs = statement.executeQuery()) {
                  if (!rs.next()) {
                     return -1L;
                  }

                  var7 = rs.getLong("next_claim");
               }
            }

            return var7;
         } catch (SQLException var13) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to read cooldown for " + uuid + "/" + kitKey, (Throwable)var13);
            return -1L;
         }
      }
   }

   public void setCooldown(UUID uuid, String kitKey, long lastClaimMs, long nextClaimMs) {
      this.recentCooldowns.put(uuid + ":" + kitKey, nextClaimMs);
      String sql = "INSERT INTO kit_cooldowns (uuid, kit, last_claim, next_claim) VALUES (?, ?, ?, ?) ON CONFLICT(uuid, kit) DO UPDATE SET last_claim = excluded.last_claim, next_claim = excluded.next_claim";
      this.syncWrite("setCooldown:" + uuid + ":" + kitKey, writeConn -> {
         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, kitKey);
            statement.setLong(3, lastClaimMs);
            statement.setLong(4, nextClaimMs);
            statement.executeUpdate();
         } catch (SQLException var14) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to set cooldown for " + uuid + "/" + kitKey, (Throwable)var14);
         }
      });
   }

   public void resetCooldown(UUID uuid, String kitKey) {
      this.recentCooldowns.remove(uuid + ":" + kitKey);
      this.syncExecute("resetCooldown:" + uuid + ":" + kitKey, "DELETE FROM kit_cooldowns WHERE uuid = ? AND kit = ?", uuid.toString(), kitKey);
   }

   public void resetAllPlayersForKit(String kitKey) {
      this.recentCooldowns.keySet().removeIf(k -> k.endsWith(":" + kitKey));
      this.syncExecute("resetAllPlayersForKit:" + kitKey, "DELETE FROM kit_cooldowns WHERE kit = ?", kitKey);
   }

   public void resetAllKitsForPlayer(UUID uuid) {
      this.recentCooldowns.keySet().removeIf(k -> k.startsWith(uuid + ":"));
      this.syncExecute("resetAllKitsForPlayer:" + uuid, "DELETE FROM kit_cooldowns WHERE uuid = ?", uuid.toString());
   }

   public void resetEverything() {
      this.recentCooldowns.clear();
      this.syncWrite("resetEverything", writeConn -> {
         try (Statement statement = writeConn.createStatement()) {
            statement.executeUpdate("DELETE FROM kit_cooldowns");
         } catch (SQLException var7) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to reset all kit cooldowns", (Throwable)var7);
         }
      });
   }

   public boolean renameKitCooldowns(String oldKitKey, String newKitKey) {
      this.recentCooldowns.keySet().removeIf(k -> k.endsWith(":" + oldKitKey));
      String sql = "UPDATE kit_cooldowns SET kit = ? WHERE kit = ?";
      boolean[] result = new boolean[]{false};
      this.syncWrite("renameKitCooldowns:" + oldKitKey + "->" + newKitKey, writeConn -> {
         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, newKitKey);
            statement.setString(2, oldKitKey);
            statement.executeUpdate();
            result[0] = true;
         } catch (SQLException var11) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to migrate cooldowns from " + oldKitKey + " to " + newKitKey, (Throwable)var11);
         }
      });
      return result[0];
   }

   /** @deprecated */
   private void execute(String label, String sql, String... params) {
      this.asyncWrite(label, writeConn -> {
         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
               statement.setString(i + 1, params[i]);
            }

            statement.executeUpdate();
         } catch (SQLException var9) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to execute kit storage statement: " + sql, (Throwable)var9);
         }
      });
   }

   private void syncExecute(String label, String sql, String... params) {
      this.syncWrite(label, writeConn -> {
         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
               statement.setString(i + 1, params[i]);
            }

            statement.executeUpdate();
         } catch (SQLException var9) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to execute kit storage statement: " + sql, (Throwable)var9);
         }
      });
   }

   public synchronized boolean hasFirstJoinDelivered(UUID uuid) {
      String sql = "SELECT delivered FROM first_join_deliveries WHERE uuid = ?";

      try {
         boolean var5;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());

            try (ResultSet rs = statement.executeQuery()) {
               var5 = rs.next() && rs.getBoolean("delivered");
            }
         }

         return var5;
      } catch (SQLException var11) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to check first-join delivery for " + uuid, (Throwable)var11);
         return false;
      }
   }

   public void markFirstJoinDelivered(UUID uuid) {
      String sql = "INSERT INTO first_join_deliveries (uuid, delivered) VALUES (?, 1) ON CONFLICT(uuid) DO UPDATE SET delivered = 1";
      this.syncWrite("markFirstJoinDelivered:" + uuid, writeConn -> {
         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.executeUpdate();
         } catch (SQLException var9) {
            this.plugin.getLogger().log(Level.SEVERE, "Failed to mark first-join delivery for " + uuid, (Throwable)var9);
         }
      });
   }
}
