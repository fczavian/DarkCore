package me.better.darkcore.auction.storage;

import java.io.File;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import me.better.darkcore.auction.AuctionClaim;
import me.better.darkcore.auction.AuctionListing;
import me.better.darkcore.util.async.OptimizedStorage;
import org.bukkit.plugin.java.JavaPlugin;

public class AuctionStorage extends OptimizedStorage {
   public AuctionStorage(JavaPlugin plugin, File dataFolder) {
      super(plugin, new File(dataFolder, "data.db"), "AuctionStorage");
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
            "CREATE TABLE IF NOT EXISTS auction_listings (\n    id INTEGER PRIMARY KEY AUTOINCREMENT,\n    seller_uuid VARCHAR(36) NOT NULL,\n    seller_name VARCHAR(16) NOT NULL,\n    item_nbt    TEXT    NOT NULL,\n    price       DOUBLE  NOT NULL,\n    listed_time BIGINT  NOT NULL,\n    expire_time BIGINT  NOT NULL,\n    is_sold     INTEGER NOT NULL DEFAULT 0\n)\n"
         );
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS auction_claims (\n    id INTEGER PRIMARY KEY AUTOINCREMENT,\n    owner_uuid VARCHAR(36) NOT NULL,\n    type       VARCHAR(32) NOT NULL,\n    item_nbt   TEXT,\n    amount     DOUBLE  NOT NULL DEFAULT 0,\n    reason     VARCHAR(64) NOT NULL,\n    created_at BIGINT  NOT NULL,\n    payout_state VARCHAR(16) NOT NULL DEFAULT 'PENDING',\n    payout_token VARCHAR(36),\n    payout_updated_at BIGINT NOT NULL DEFAULT 0\n)\n"
         );
      }
   }

   public void insertListing(UUID sellerUuid, String sellerName, String itemData, double price, long listedTime, long expireTime) {
      this.confirmedWrite(
         "insertListing:" + sellerUuid,
         writeConn -> {
            String sql = "INSERT INTO auction_listings (seller_uuid, seller_name, item_nbt, price, listed_time, expire_time, is_sold) VALUES (?, ?, ?, ?, ?, ?, 0)";

            try (PreparedStatement statement = writeConn.prepareStatement(sql, 1)) {
               statement.setString(1, sellerUuid.toString());
               statement.setString(2, sellerName);
               statement.setString(3, itemData);
               statement.setDouble(4, price);
               statement.setLong(5, listedTime);
               statement.setLong(6, expireTime);
               statement.executeUpdate();
            }
         }
      );
   }

   public synchronized List<AuctionListing> getActiveListings() {
      List<AuctionListing> listings = new ArrayList<>();
      String sql = "SELECT * FROM auction_listings WHERE is_sold = 0 ORDER BY listed_time DESC";

      try (
         Statement statement = this.readConnection.createStatement();
         ResultSet rs = statement.executeQuery(sql);
      ) {
         while (rs.next()) {
            listings.add(this.readListing(rs));
         }
      } catch (SQLException var11) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load active auction listings", (Throwable)var11);
      }

      return listings;
   }

   public synchronized List<AuctionListing> getActiveListingsBySeller(UUID sellerUuid) {
      List<AuctionListing> listings = new ArrayList<>();
      String sql = "SELECT * FROM auction_listings WHERE is_sold = 0 AND seller_uuid = ? ORDER BY listed_time DESC";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, sellerUuid.toString());

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               listings.add(this.readListing(rs));
            }
         }
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load seller auction listings", (Throwable)var12);
      }

      return listings;
   }

   public synchronized AuctionListing getListing(int id) {
      String sql = "SELECT * FROM auction_listings WHERE id = ?";

      try {
         AuctionListing var5;
         try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
            statement.setInt(1, id);

            try (ResultSet rs = statement.executeQuery()) {
               if (!rs.next()) {
                  return null;
               }

               var5 = this.readListing(rs);
            }
         }

         return var5;
      } catch (SQLException var11) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load auction listing " + id, (Throwable)var11);
         return null;
      }
   }

   public AuctionClaim purchase(AuctionListing listing, UUID buyer, double payout, String reason) {
      AuctionClaim[] result = {null};
      confirmedWrite("purchase:" + listing.getId() + ":" + buyer, db -> {
         result[0] = purchase(db, listing, buyer, payout, reason, System.currentTimeMillis());
      });
      return result[0];
   }

   static AuctionClaim purchase(java.sql.Connection db, AuctionListing listing, UUID buyer, double payout,
                                String reason, long now) throws SQLException {
      try (var sale = db.prepareStatement("UPDATE auction_listings SET is_sold=1 WHERE id=? AND is_sold=0 "
            + "AND expire_time>? AND seller_uuid=? AND price=? AND item_nbt=?")) {
         sale.setInt(1, listing.getId());
         sale.setLong(2, now);
         sale.setString(3, listing.getSellerUuid().toString());
         sale.setDouble(4, listing.getPrice());
         sale.setString(5, listing.getItemData());
         if (sale.executeUpdate() != 1) return null;
      }
      try (var insert = db.prepareStatement("INSERT INTO auction_claims(owner_uuid,type,item_nbt,amount,reason,created_at) "
            + "VALUES(?,?,?,?,?,?)")) {
         insert.setString(1, listing.getSellerUuid().toString());
         insert.setString(2, "MONEY");
         insert.setString(3, null);
         insert.setDouble(4, payout);
         insert.setString(5, reason);
         insert.setLong(6, now);
         insert.executeUpdate();
         insert.setString(1, buyer.toString());
         insert.setString(2, "ITEM");
         insert.setString(3, listing.getItemData());
         insert.setDouble(4, 0);
         insert.executeUpdate();
      }
      try (var query = db.createStatement(); var row = query.executeQuery("SELECT last_insert_rowid()")) {
         if (!row.next()) throw new SQLException("Missing buyer claim");
         return new AuctionClaim(row.getInt(1), buyer, AuctionClaim.Type.ITEM, listing.getItemData(),
            0, reason, now, AuctionClaim.PayoutState.PENDING);
      }
   }

   public boolean deleteListingIfUnsold(int id) {
      String sql = "DELETE FROM auction_listings WHERE id = ? AND is_sold = 0";
      boolean[] changed = new boolean[]{false};
      this.syncWrite("deleteListingIfUnsold:" + id, writeConn -> {
         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setInt(1, id);
            changed[0] = statement.executeUpdate() > 0;
         }
      });
      return changed[0];
   }

   public void deleteListing(int id) {
      String sql = "DELETE FROM auction_listings WHERE id = ?";
      this.syncWrite("deleteListing:" + id, writeConn -> {
         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setInt(1, id);
            statement.executeUpdate();
         }
      });
   }

   public synchronized List<AuctionListing> getExpiredListings(long now) {
      List<AuctionListing> listings = new ArrayList<>();
      String sql = "SELECT * FROM auction_listings WHERE is_sold = 0 AND expire_time <= ?";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setLong(1, now);

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               listings.add(this.readListing(rs));
            }
         }
      } catch (SQLException var13) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load expired auction listings", (Throwable)var13);
      }

      return listings;
   }

   private AuctionListing readListing(ResultSet rs) throws SQLException {
      return new AuctionListing(
         rs.getInt("id"),
         UUID.fromString(rs.getString("seller_uuid")),
         rs.getString("seller_name"),
         rs.getString("item_nbt"),
         rs.getDouble("price"),
         rs.getLong("listed_time"),
         rs.getLong("expire_time"),
         rs.getInt("is_sold") == 1
      );
   }

   public void insertItemClaim(UUID ownerUuid, String itemData, String reason, long createdAt) {
      this.insertClaim(ownerUuid, AuctionClaim.Type.ITEM, itemData, 0.0, reason, createdAt);
   }

   public void insertMoneyClaim(UUID ownerUuid, double amount, String reason, long createdAt) {
      this.insertClaim(ownerUuid, AuctionClaim.Type.MONEY, null, amount, reason, createdAt);
   }

   private void insertClaim(UUID ownerUuid, AuctionClaim.Type type, String itemData, double amount, String reason, long createdAt) {
      this.syncWrite("insertClaim:" + ownerUuid, writeConn -> {
         String sql = "INSERT INTO auction_claims (owner_uuid, type, item_nbt, amount, reason, created_at, payout_state) VALUES (?, ?, ?, ?, ?, ?, 'PENDING')";

         try (PreparedStatement statement = writeConn.prepareStatement(sql)) {
            statement.setString(1, ownerUuid.toString());
            statement.setString(2, type.name());
            statement.setString(3, itemData);
            statement.setDouble(4, amount);
            statement.setString(5, reason);
            statement.setLong(6, createdAt);
            statement.executeUpdate();
         }
      });
   }

   public synchronized List<AuctionClaim> getPendingClaims(UUID ownerUuid) {
      List<AuctionClaim> claims = new ArrayList<>();
      String sql = "SELECT * FROM auction_claims WHERE owner_uuid = ? AND payout_state = 'PENDING' ORDER BY created_at DESC";

      try (PreparedStatement statement = this.readConnection.prepareStatement(sql)) {
         statement.setString(1, ownerUuid.toString());

         try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
               claims.add(this.readClaim(rs));
            }
         }
      } catch (SQLException var12) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to load pending auction claims", (Throwable)var12);
      }

      return claims;
   }

   public boolean transition(AuctionClaim claim, UUID token, boolean reserve, boolean delivered) {
      String sql = "UPDATE auction_claims SET payout_state=?, payout_token=?, payout_updated_at=? "
         + "WHERE id=? AND owner_uuid=? AND payout_state=?"+ (reserve ? "" : " AND payout_token=?");
      boolean[] changed = {false};
      this.confirmedWrite("claim:" + claim.getId(), connection -> {
         try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, reserve ? "PAYING" : delivered ? "CLAIMED" : "PENDING");
            statement.setString(2, reserve ? token.toString() : null);
            statement.setLong(3, System.currentTimeMillis());
            statement.setInt(4, claim.getId());
            statement.setString(5, claim.getOwnerUuid().toString());
            statement.setString(6, reserve ? "PENDING" : "PAYING");
            if (!reserve) statement.setString(7, token.toString());
            changed[0] = statement.executeUpdate() == 1;
         }
      });
      return changed[0];
   }

   private AuctionClaim readClaim(ResultSet rs) throws SQLException {
      return new AuctionClaim(
         rs.getInt("id"),
         UUID.fromString(rs.getString("owner_uuid")),
         AuctionClaim.Type.valueOf(rs.getString("type")),
         rs.getString("item_nbt"),
         rs.getDouble("amount"),
         rs.getString("reason"),
         rs.getLong("created_at"),
         AuctionClaim.PayoutState.valueOf(rs.getString("payout_state"))
      );
   }
}
