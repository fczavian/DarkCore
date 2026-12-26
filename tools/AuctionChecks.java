package me.better.darkcore.auction.storage;

import java.sql.*;
import java.util.UUID;
import me.better.darkcore.auction.AuctionListing;

class AuctionChecks {
   public static void main(String[] args) throws Exception {
      var buyer = UUID.randomUUID();
      var seller = UUID.randomUUID();
      var listing = new AuctionListing(1,seller,"A","item",100,1,20,false);
      try (var db = DriverManager.getConnection("jdbc:sqlite::memory:"); var stmt = db.createStatement()) {
         stmt.execute("CREATE TABLE auction_listings(id INTEGER PRIMARY KEY, is_sold INTEGER, expire_time INTEGER, seller_uuid TEXT, price REAL, item_nbt TEXT)");
         stmt.execute("INSERT INTO auction_listings VALUES(1,0,20,'" + seller + "',100,'item')");
         stmt.execute("CREATE TABLE auction_claims(id INTEGER PRIMARY KEY,owner_uuid TEXT,type TEXT,item_nbt TEXT,amount REAL,reason TEXT,created_at INTEGER)");
         stmt.execute("CREATE TRIGGER reject BEFORE INSERT ON auction_claims WHEN NEW.type='ITEM' BEGIN SELECT RAISE(ABORT,'forced failure'); END");
         db.setAutoCommit(false);
         var checkpoint = db.setSavepoint();
         try {
            AuctionStorage.purchase(db,listing,buyer,90,"sold",10);
            throw new AssertionError("Expected failed buyer insert");
         } catch (SQLException failure) {
            assert failure.getMessage().contains("forced failure");
            db.rollback(checkpoint);
         }
         stmt.execute("DROP TRIGGER reject");
         assert AuctionStorage.purchase(db,listing,buyer,90,"sold",20)==null;
         var receipt = AuctionStorage.purchase(db,listing,buyer,90,"sold",10);
         assert receipt.getOwnerUuid().equals(buyer);
         assert receipt.getId()==2;
         assert AuctionStorage.purchase(db,listing,UUID.randomUUID(),90,"sold",10)==null;
         db.commit();
         try (var rows=stmt.executeQuery("SELECT * FROM auction_claims ORDER BY id")) {
            assert rows.next() && rows.getString("owner_uuid").equals(seller.toString()) && rows.getDouble("amount")==90;
            assert rows.next() && rows.getString("owner_uuid").equals(buyer.toString()) && rows.getString("item_nbt").equals("item");
            assert !rows.next();
         }
      }
      System.out.println("8 SQLite auction checks passed");
   }
}
