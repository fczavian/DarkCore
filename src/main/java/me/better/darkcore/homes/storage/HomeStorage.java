package me.better.darkcore.homes.storage;

import java.io.File;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import me.better.darkcore.homes.Home;
import me.better.darkcore.util.async.OptimizedStorage;
import org.bukkit.plugin.java.JavaPlugin;

public class HomeStorage extends OptimizedStorage {
   public HomeStorage(JavaPlugin plugin, File dataFolder) {
      super(plugin, new File(new File(dataFolder, "homes"), "homes.db"), "HomeStorage");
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
            "CREATE TABLE IF NOT EXISTS homes (\n    uuid  VARCHAR(36) NOT NULL,\n    slot  INTEGER     NOT NULL,\n    world VARCHAR(64) NOT NULL,\n    x     DOUBLE      NOT NULL,\n    y     DOUBLE      NOT NULL,\n    z     DOUBLE      NOT NULL,\n    yaw   FLOAT       NOT NULL,\n    pitch FLOAT       NOT NULL,\n    PRIMARY KEY (uuid, slot)\n)\n"
         );
      }
   }

   public synchronized List<Home> getHomes(UUID uuid) {
      List<Home> homes = new ArrayList<>();
      String sql = "SELECT slot, world, x, y, z, yaw, pitch FROM homes WHERE uuid = ? ORDER BY slot";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, uuid.toString());

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               homes.add(
                  new Home(
                     rs.getInt("slot"),
                     rs.getString("world"),
                     rs.getDouble("x"),
                     rs.getDouble("y"),
                     rs.getDouble("z"),
                     rs.getFloat("yaw"),
                     rs.getFloat("pitch")
                  )
               );
            }
         }
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load homes for " + uuid, (Throwable)var12);
      }

      return homes;
   }

   public void setHome(UUID uuid, Home home) {
      this.syncWrite(
         "setHome:" + uuid + ":" + home.getSlot(),
         writeConn -> {
            String sql = "INSERT INTO homes (uuid, slot, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(uuid, slot) DO UPDATE SET world = excluded.world, x = excluded.x, y = excluded.y, z = excluded.z, yaw = excluded.yaw, pitch = excluded.pitch";

            try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
               statement.setString(1, uuid.toString());
               statement.setInt(2, home.getSlot());
               statement.setString(3, home.getWorld());
               statement.setDouble(4, home.getX());
               statement.setDouble(5, home.getY());
               statement.setDouble(6, home.getZ());
               statement.setFloat(7, home.getYaw());
               statement.setFloat(8, home.getPitch());
               statement.executeUpdate();
            }
         }
      );
   }

   public void deleteHome(UUID uuid, int slot) {
      this.syncWrite("deleteHome:" + uuid + ":" + slot, writeConn -> {
         String sql = "DELETE FROM homes WHERE uuid = ? AND slot = ?";

         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setInt(2, slot);
            statement.executeUpdate();
         }
      });
   }
}
