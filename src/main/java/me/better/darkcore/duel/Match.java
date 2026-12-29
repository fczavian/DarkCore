package me.better.darkcore.duel;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

final class Match {
   enum Phase { STARTING, FIGHT, LOOT, RESETTING }
   final Arena arena;
   final Player[] players;
   final ArenaSnapshot snapshot;
   boolean captured;
   volatile boolean teleporting;
   final Set<Entity> drops = ConcurrentHashMap.newKeySet();
   volatile Phase phase = Phase.STARTING;
   volatile Player winner;
   UUID draw;
   int seconds = 30;
   int arrived;
   final Map<UUID, org.bukkit.Location> origins = new ConcurrentHashMap<>();
   final Set<UUID> landed = ConcurrentHashMap.newKeySet();

   Match(Arena arena, Player a, Player b) {
      this.arena = arena;
      snapshot = new ArenaSnapshot(arena);
      players = new Player[]{a,b};
   }

   Player other(UUID id) { return players[0].getUniqueId().equals(id) ? players[1] : players[0]; }
}
