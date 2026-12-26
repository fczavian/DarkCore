package me.better.darkcore.auction.storage;

import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import me.better.darkcore.auction.AuctionListing;

/** Only uses a temporary SQLite database. Child JVMs halt without closing their connections. */
public class AuctionRecoveryChecks {
   static final UUID seller = new UUID(1, 2);
   static final AuctionListing listing = new AuctionListing(1, seller, "seller", "item", 100, 1, 20, false);

   static void require(boolean condition) {
      if (!condition) throw new AssertionError();
   }

   static boolean buy(String url, String stop) throws Exception {
      try (var db = DriverManager.getConnection(url); var sql = db.createStatement()) {
         sql.execute("PRAGMA busy_timeout=15000");
         db.setAutoCommit(false);
         var claim = AuctionStorage.purchase(db, listing, UUID.randomUUID(), 90, "sold", 10);
         if (stop.equals("before") && claim != null) Runtime.getRuntime().halt(21);
         db.commit();
         if (stop.equals("after") && claim != null) Runtime.getRuntime().halt(22);
         return claim != null;
      }
   }

   static void verify(String url, int sold) throws SQLException {
      try (var db = DriverManager.getConnection(url); var sql = db.createStatement()) {
         try (var rows = sql.executeQuery("PRAGMA integrity_check")) {
            require(rows.next() && rows.getString(1).equals("ok"));
         }
         try (var rows = sql.executeQuery("SELECT is_sold,(SELECT COUNT(*) FROM auction_claims),"
               + "(SELECT COUNT(*) FROM auction_claims WHERE type='ITEM' AND item_nbt='item'),"
               + "(SELECT COUNT(*) FROM auction_claims WHERE type='MONEY' AND amount=90) FROM auction_listings")) {
            require(rows.next() && rows.getInt(1)==sold && rows.getInt(2)==2*sold
               && rows.getInt(3)==sold && rows.getInt(4)==sold);
         }
      }
   }

   public static void main(String[] args) throws Exception {
      if (args.length==2) {
         buy(args[0], args[1]);
         throw new AssertionError("Expected child to halt");
      }
      Path folder = Files.createTempDirectory("darkcore-auction-");
      String url = "jdbc:sqlite:" + folder.resolve("test.db");
      try {
         try (var db = DriverManager.getConnection(url); var sql = db.createStatement()) {
            sql.execute("PRAGMA journal_mode=WAL");
            sql.execute("CREATE TABLE auction_listings(id INTEGER PRIMARY KEY,is_sold INTEGER,expire_time INTEGER,seller_uuid TEXT,price REAL,item_nbt TEXT)");
            sql.execute("INSERT INTO auction_listings VALUES(1,0,20,'" + seller + "',100,'item')");
            sql.execute("CREATE TABLE auction_claims(id INTEGER PRIMARY KEY,owner_uuid TEXT,type TEXT,item_nbt TEXT,amount REAL,reason TEXT,created_at INTEGER)");
         }
         for (String stop : List.of("before","after")) {
            var child = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
               "-cp", System.getProperty("java.class.path"), AuctionRecoveryChecks.class.getName(), url, stop).inheritIO().start();
            require(child.waitFor()==(stop.equals("before") ? 21 : 22));
            verify(url, stop.equals("before") ? 0 : 1);
         }
         require(!buy(url,"retry"));
         verify(url,1);
         System.out.println("Pre-commit crash, post-commit crash and replay checks passed");
         try (var pool = Executors.newFixedThreadPool(16); var db = DriverManager.getConnection(url); var sql = db.createStatement()) {
            for (int round=0; round<20; round++) {
               sql.executeUpdate("DELETE FROM auction_claims");
               sql.executeUpdate("UPDATE auction_listings SET is_sold=0");
               var start = new CyclicBarrier(16);
               List<Future<Boolean>> jobs = new ArrayList<>();
               for (int i=0; i<16; i++) jobs.add(pool.submit(() -> { start.await(); return buy(url,"race"); }));
               int successes=0;
               for (var job : jobs) if (job.get()) successes++;
               require(successes==1);
               verify(url,1);
            }
         }
         System.out.println("20 races with 16 buyers passed");
      } finally {
         try (var files = Files.list(folder)) {
            for (var file : files.toList()) Files.delete(file);
         }
         Files.delete(folder);
      }
   }
}
