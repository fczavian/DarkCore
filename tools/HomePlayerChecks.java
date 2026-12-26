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
      System.out.println("Home player index passed");
   }
}
