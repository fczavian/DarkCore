package me.better.darkcore.homes.storage;

import java.sql.DriverManager;
import java.util.UUID;
import me.better.darkcore.homes.Home;

class HomeChecks {
   public static void main(String[] args) throws Exception {
      UUID a = UUID.randomUUID(), b = UUID.randomUUID();
      try (var db = DriverManager.getConnection("jdbc:sqlite::memory:"); var sql = db.createStatement()) {
         sql.execute("CREATE TABLE homes(uuid TEXT, slot INTEGER, world TEXT, x REAL, y REAL, z REAL, yaw REAL, pitch REAL, PRIMARY KEY(uuid,slot))");
         var first = new Home(1, "world", 0, 64, 1, 0, 0);
         HomeStorage.upsert(db, a, first);
         HomeStorage.upsert(db, b, first);
         HomeStorage.upsert(db, a, new Home(2, "other", -15, 67, 5, 90, 30));
         HomeStorage.upsert(db, a, new Home(1, "new", -0.5, 60, -120, 90, 15));
         try (var rows = sql.executeQuery("SELECT * FROM homes WHERE world='new'")) {
            assert rows.next() && rows.getString("uuid").equals(a.toString());
            assert rows.getDouble("x") == -0.5 && rows.getFloat("pitch") == 15;
         }
         assert HomeStorage.remove(db, a, 1) == 1;
         assert HomeStorage.remove(db, a, 1) == 0;
         assert HomeStorage.remove(db, a, null) == 1;
         try (var rows = sql.executeQuery("SELECT * FROM homes")) {
            assert rows.next() && rows.getString("uuid").equals(b.toString());
            assert rows.getString("world").equals("world") && !rows.next();
         }
      }
      System.out.println("Home slot replacement, deletion and owner isolation passed");
   }
}
