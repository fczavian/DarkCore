package me.better.darkcore.essentials.storage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.async.OptimizedStorage;
import org.bukkit.plugin.java.JavaPlugin;

public class PunishmentStorage extends OptimizedStorage {
   public static final String BAN = "BAN";
   public static final String MUTE = "MUTE";
   public static final String WARN = "WARN";
   public static final String KICK = "KICK";

   public PunishmentStorage(JavaPlugin plugin) {
      super(plugin, initializeDatabase(plugin), "PunishmentStorage");
      plugin.getLogger().info("✓ Punishment database: " + this.databaseFile.getAbsolutePath());
   }

   private static File initializeDatabase(JavaPlugin plugin) {
      File databaseFolder = DatabaseFolder.root(plugin);
      File essentialsFolder = DatabaseFolder.of(plugin, "essentials");
      File target = new File(essentialsFolder, "punishments.db");
      File legacy = new File(databaseFolder, "essentials.db");
      if (legacy.isFile() && !target.exists()) {
         try {
            Files.move(legacy.toPath(), target.toPath());

            for (String suffix : new String[]{"-wal", "-shm"}) {
               File side = new File(databaseFolder, "essentials.db" + suffix);
               if (side.isFile()) {
                  Files.move(side.toPath(), new File(essentialsFolder, "punishments.db" + suffix).toPath(), StandardCopyOption.REPLACE_EXISTING);
               }
            }

            plugin.getLogger().info("Migrated punishment data: database/essentials.db -> database/essentials/punishments.db");
         } catch (IOException var10) {
            plugin.getLogger().log(Level.SEVERE, "Could not move legacy punishment database; still using " + legacy.getPath(), (Throwable)var10);
            return legacy;
         }
      }

      return target;
   }

   @Override
   protected void createTables() throws SQLException {
      try (Statement statement = this.readConnection.createStatement()) {
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS punishments (\n    id         INTEGER PRIMARY KEY AUTOINCREMENT,\n    uuid       VARCHAR(36) NOT NULL,\n    name       VARCHAR(16) NOT NULL,\n    type       VARCHAR(8)  NOT NULL,\n    reason     TEXT        NOT NULL,\n    staff      VARCHAR(16) NOT NULL,\n    created_at BIGINT      NOT NULL,\n    expires_at BIGINT      NOT NULL DEFAULT -1,\n    active     INTEGER     NOT NULL DEFAULT 1\n)\n"
         );
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS ip_bans (\n    ip         VARCHAR(45) PRIMARY KEY,\n    reason     TEXT        NOT NULL,\n    staff      VARCHAR(16) NOT NULL,\n    created_at BIGINT      NOT NULL\n)\n"
         );
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS player_ips (\n    uuid      VARCHAR(36) NOT NULL,\n    name      VARCHAR(16) NOT NULL,\n    ip        VARCHAR(45) NOT NULL,\n    last_seen BIGINT      NOT NULL,\n    PRIMARY KEY (uuid, ip)\n)\n"
         );
         statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_punishments_player ON punishments (uuid, type, active)");
         statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_punishments_active ON punishments (type, active)");
         statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_player_ips_ip ON player_ips (ip)");
      }
   }

   public void addPunishment(UUID uuid, String name, String type, String reason, String staff, long expiresAt) {
      this.syncWrite("addPunishment:" + uuid + ":" + type, insertPunishment(uuid, name, type, reason, staff, expiresAt));
   }

   public CompletableFuture<Void> recordBan(UUID uuid, String name, String reason, String staff, long expiresAt) {
      var insert = insertPunishment(uuid, name, BAN, reason, staff, expiresAt);
      return this.transaction("recordBan:" + uuid, connection -> {
         // Minecraft replaces a profile's previous ban. Keep its history without reactivating it on expiry.
         try (var statement = connection.prepareStatement("UPDATE punishments SET active=0 WHERE uuid=? AND type='BAN' AND active=1")) {
            statement.setString(1, uuid.toString());
            statement.executeUpdate();
         }
         insert.execute(connection);
      });
   }

   private static WriteOperation insertPunishment(UUID uuid, String name, String type, String reason, String staff, long expiresAt) {
      long now = System.currentTimeMillis();
      return writeConn -> {
         String sql = "INSERT INTO punishments (uuid, name, type, reason, staff, created_at, expires_at, active) VALUES (?, ?, ?, ?, ?, ?, ?, 1)";

         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, name);
            statement.setString(3, type);
            statement.setString(4, reason);
            statement.setString(5, staff);
            statement.setLong(6, now);
            statement.setLong(7, expiresAt);
            statement.executeUpdate();
         }
      };
   }

   public void addKick(UUID uuid, String name, String reason, String staff) {
      this.syncWrite("addKick:" + uuid, writeConn -> {
         String sql = "INSERT INTO punishments (uuid, name, type, reason, staff, created_at, expires_at, active) VALUES (?, ?, ?, ?, ?, ?, -1, 0)";

         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, name);
            statement.setString(3, "KICK");
            statement.setString(4, reason);
            statement.setString(5, staff);
            statement.setLong(6, System.currentTimeMillis());
            statement.executeUpdate();
         }
      });
   }

   public synchronized PunishmentStorage.PunishmentRecord getActive(UUID uuid, String type) {
      PunishmentStorage.PunishmentRecord record = this.queryActive(uuid, type);
      if (record != null && !record.isPermanent() && record.expiresAt() <= System.currentTimeMillis()) {
         this.expireIfNeeded(uuid, type);
         record = this.queryActive(uuid, type);
      }

      return record;
   }

   private PunishmentStorage.PunishmentRecord queryActive(UUID uuid, String type) {
      String sql = "SELECT * FROM punishments WHERE uuid = ? AND type = ? AND active = 1 ORDER BY created_at DESC LIMIT 1";

      try {
         PunishmentStorage.PunishmentRecord var6;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, type);

            try (ResultSet rs = statement.executeQuery()) {
               if (!rs.next()) {
                  return null;
               }

               var6 = this.read(rs);
            }
         }

         return var6;
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load active " + type + " for " + uuid, (Throwable)var12);
         return null;
      }
   }

   private void expireIfNeeded(UUID uuid, String type) {
      this.syncWrite("expire:" + uuid + ":" + type, writeConn -> {
         String sql = "UPDATE punishments SET active = 0 WHERE uuid = ? AND type = ? AND active = 1 AND expires_at != -1 AND expires_at <= ?";

         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, type);
            statement.setLong(3, System.currentTimeMillis());
            statement.executeUpdate();
         }
      });
   }

   public boolean revoke(UUID uuid, String type) {
      if (this.getActive(uuid, type) == null) {
         return false;
      } else {
         this.syncWrite(
            "revoke:" + uuid + ":" + type,
            writeConn -> {
               String sql = "UPDATE punishments SET active = 0 WHERE id = (SELECT id FROM punishments WHERE uuid = ? AND type = ? AND active = 1 ORDER BY created_at DESC LIMIT 1)";

               try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
                  statement.setString(1, uuid.toString());
                  statement.setString(2, type);
                  statement.executeUpdate();
               }
            }
         );
         return true;
      }
   }

   /** Newest active punishment of this type for a player name (case ignored); finds bans saved under another UUID. */
   public synchronized PunishmentStorage.PunishmentRecord findActiveByName(String name, String type) {
      String sql = "SELECT * FROM punishments WHERE name = ? COLLATE NOCASE AND type = ? AND active = 1 AND (expires_at = -1 OR expires_at > ?) ORDER BY created_at DESC LIMIT 1";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, name);
         statement.setString(2, type);
         statement.setLong(3, System.currentTimeMillis());

         try (ResultSet rs = statement.executeQuery()) {
            return rs.next() ? this.read(rs) : null;
         }
      } catch (SQLException ex) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to look up active " + type + " for " + name, (Throwable)ex);
         return null;
      }
   }

   /** Ends every active punishment of this type for the player, by UUID or by name. */
   public void revokeAll(UUID uuid, String name, String type) {
      this.syncWrite("revokeAll:" + name + ":" + type, writeConn -> {
         String sql = "UPDATE punishments SET active = 0 WHERE type = ? AND active = 1 AND (uuid = ? OR name = ? COLLATE NOCASE)";

         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, type);
            statement.setString(2, uuid == null ? "" : uuid.toString());
            statement.setString(3, name == null ? "" : name);
            statement.executeUpdate();
         }
      });
   }

   public synchronized List<PunishmentStorage.PunishmentRecord> listActive(String type) {
      List<PunishmentStorage.PunishmentRecord> results = new ArrayList<>();
      String sql = "SELECT * FROM punishments WHERE type = ? AND active = 1 AND (expires_at = -1 OR expires_at > ?) ORDER BY created_at DESC";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, type);
         statement.setLong(2, System.currentTimeMillis());

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               results.add(this.read(rs));
            }
         }
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to list active " + type + " punishments", (Throwable)var12);
      }

      return results;
   }

   public synchronized List<PunishmentStorage.PunishmentRecord> listAll(UUID uuid, String type) {
      List<PunishmentStorage.PunishmentRecord> results = new ArrayList<>();
      String sql = "SELECT * FROM punishments WHERE uuid = ? AND type = ? ORDER BY created_at DESC";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, uuid.toString());
         statement.setString(2, type);

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               results.add(this.read(rs));
            }
         }
      } catch (SQLException var13) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to list " + type + " for " + uuid, (Throwable)var13);
      }

      return results;
   }

   public synchronized int countActive(UUID uuid, String type) {
      String sql = "SELECT COUNT(*) AS c FROM punishments WHERE uuid = ? AND type = ? AND active = 1";

      try {
         int var6;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, type);

            try (ResultSet rs = statement.executeQuery()) {
               if (!rs.next()) {
                  return 0;
               }

               var6 = rs.getInt("c");
            }
         }

         return var6;
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to count " + type + " for " + uuid, (Throwable)var12);
         return 0;
      }
   }

   private PunishmentStorage.PunishmentRecord read(ResultSet rs) throws SQLException {
      return new PunishmentStorage.PunishmentRecord(
         rs.getInt("id"),
         UUID.fromString(rs.getString("uuid")),
         rs.getString("name"),
         rs.getString("type"),
         rs.getString("reason"),
         rs.getString("staff"),
         rs.getLong("created_at"),
         rs.getLong("expires_at")
      );
   }

   public void addIpBan(String ip, String reason, String staff) {
      this.syncWrite(
         "addIpBan:" + ip,
         writeConn -> {
            String sql = "INSERT INTO ip_bans (ip, reason, staff, created_at) VALUES (?, ?, ?, ?) ON CONFLICT(ip) DO UPDATE SET reason = excluded.reason, staff = excluded.staff, created_at = excluded.created_at";

            try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
               statement.setString(1, ip);
               statement.setString(2, reason);
               statement.setString(3, staff);
               statement.setLong(4, System.currentTimeMillis());
               statement.executeUpdate();
            }
         }
      );
   }

   public boolean removeIpBan(String ip) {
      if (this.getIpBanReason(ip) == null) {
         return false;
      } else {
         this.syncWrite("removeIpBan:" + ip, writeConn -> {
            String sql = "DELETE FROM ip_bans WHERE ip = ?";

            try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
               statement.setString(1, ip);
               statement.executeUpdate();
            }
         });
         return true;
      }
   }

   public synchronized String getIpBanReason(String ip) {
      String sql = "SELECT reason FROM ip_bans WHERE ip = ?";

      try {
         String var5;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setString(1, ip);

            try (ResultSet rs = statement.executeQuery()) {
               if (!rs.next()) {
                  return null;
               }

               var5 = rs.getString("reason");
            }
         }

         return var5;
      } catch (SQLException var11) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to check IP ban for " + ip, (Throwable)var11);
         return null;
      }
   }

   public void recordIp(UUID uuid, String name, String ip) {
      this.asyncWrite(
         "recordIp:" + uuid,
         writeConn -> {
            String sql = "INSERT INTO player_ips (uuid, name, ip, last_seen) VALUES (?, ?, ?, ?) ON CONFLICT(uuid, ip) DO UPDATE SET last_seen = excluded.last_seen, name = excluded.name";

            try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
               statement.setString(1, uuid.toString());
               statement.setString(2, name);
               statement.setString(3, ip);
               statement.setLong(4, System.currentTimeMillis());
               statement.executeUpdate();
            }
         }
      );
   }

   public synchronized String getLatestIp(UUID uuid) {
      String sql = "SELECT ip FROM player_ips WHERE uuid = ? ORDER BY last_seen DESC LIMIT 1";

      try {
         String var5;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());

            try (ResultSet rs = statement.executeQuery()) {
               if (!rs.next()) {
                  return null;
               }

               var5 = rs.getString("ip");
            }
         }

         return var5;
      } catch (SQLException var11) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load latest IP for " + uuid, (Throwable)var11);
         return null;
      }
   }

   public synchronized List<PunishmentStorage.AltEntry> getAlts(UUID uuid) {
      List<PunishmentStorage.AltEntry> alts = new ArrayList<>();
      String sql = "SELECT DISTINCT p2.uuid AS uuid, p2.name AS name\nFROM player_ips p1\nJOIN player_ips p2 ON p1.ip = p2.ip AND p2.uuid != p1.uuid\nWHERE p1.uuid = ?\n";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, uuid.toString());

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               alts.add(new PunishmentStorage.AltEntry(UUID.fromString(rs.getString("uuid")), rs.getString("name")));
            }
         }
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load alts for " + uuid, (Throwable)var12);
      }

      return alts;
   }

   public record AltEntry(UUID uuid, String name) {
   }

   public record PunishmentRecord(int id, UUID uuid, String name, String type, String reason, String staff, long createdAt, long expiresAt) {
      public boolean isPermanent() {
         return this.expiresAt < 0L;
      }
   }
}
