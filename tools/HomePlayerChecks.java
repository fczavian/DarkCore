package me.better.darkcore.homes.command;

import java.util.*;

class HomePlayerChecks {
   public static void main(String[] args) {
      var players = new HomePlayerIndex();
      var a = UUID.randomUUID();
      var b = UUID.randomUUID();
      players.remember(a, "Alice");
      players.remember(b, null);
      assert players.suggest("aL").equals(List.of("Alice"));
      assert players.unique("ALICE").equals(a);
      players.remember(b, "alice");
      assert players.unique("Alice") == null && players.suggest("").isEmpty();
      players.remember(b, "Bob");
      assert players.unique("Bob").equals(b) && players.unique("alice").equals(a);
      for (int i=0;i<150;i++) players.remember(UUID.randomUUID(), "User"+i);
      assert players.suggest("").size()==100;
      assert players.suggest("user149").equals(List.of("User149"));
      var imported = new HashMap<UUID,String>();
      imported.put(a, null);
      HomePlayerIndex.importCache(new java.io.StringReader(
         "[{}, {\"uuid\":\"" + a + "\",\"name\":\"Alice\"}]"), imported);
      assert "Alice".equals(imported.get(a));
      var first = players.offline(Set.of(b), 1);
      assert first.size() == 11 && first.getFirst().getKey().equals(a);
      assert first.stream().noneMatch(e -> e.getKey().equals(b));
      assert first.get(10).equals(players.offline(Set.of(b), 2).getFirst());
      assert players.offline(Set.of(b), 17).isEmpty();
      System.out.println("Home player index passed");
   }
}
