package me.better.darkcore.rtp.storage;

import java.io.File;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.util.async.OptimizedStorage;
import org.bukkit.plugin.java.JavaPlugin;

public class RtpStorage extends OptimizedStorage {
   private final boolean persistent;
   private final Map<UUID, Long> nextAvailable = new HashMap<>();

   public RtpStorage(JavaPlugin plugin, File dataFolder, boolean persistent) {
      super(plugin, new File(new File(dataFolder, "rtp"), "rtp.db"), "RtpStorage");
      this.persistent = persistent;
   }

   @Override
   public void connect() {
      if (this.persistent) {
         super.connect();
      }
   }

   @Override
   public void disconnect() {
      if (this.persistent) {
         super.disconnect();
      }
   }

   @Override
   protected void createTables() throws SQLException {
      try (Statement statement = this.readConnection.createStatement()) {
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS rtp_cooldowns (\n    uuid           VARCHAR(36) PRIMARY KEY,\n    next_available BIGINT      NOT NULL\n)\n"
         );
      }
   }

   private void loadAll() throws SQLException {
      try (
         Statement statement = this.readConnection.createStatement();
         ResultSet rs = statement.executeQuery("SELECT uuid, next_available FROM rtp_cooldowns");
      ) {
         while (rs.next()) {
            this.nextAvailable.put(UUID.fromString(rs.getString("uuid")), rs.getLong("next_available"));
         }
      }
   }

   public synchronized long getNextAvailable(UUID uuid) {
      return this.nextAvailable.getOrDefault(uuid, -1L);
   }

   public void setNextAvailable(UUID uuid, long timestampMillis) {
      this.nextAvailable.put(uuid, timestampMillis);
      if (this.persistent) {
         this.syncWrite(
            "setNextAvailable:" + uuid,
            writeConn -> {
               String sql = "INSERT INTO rtp_cooldowns (uuid, next_available) VALUES (?, ?) ON CONFLICT(uuid) DO UPDATE SET next_available = excluded.next_available";

               try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
                  statement.setString(1, uuid.toString());
                  statement.setLong(2, timestampMillis);
                  statement.executeUpdate();
               }
            }
         );
      }
   }
}
