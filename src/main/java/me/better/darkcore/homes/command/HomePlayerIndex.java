package me.better.darkcore.homes.command;

import java.util.*;

/** Keep disk-backed player enumeration out of command completion. */
final class HomePlayerIndex {
   private final NavigableMap<String, Set<UUID>> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
   private final Map<UUID, String> byId = new HashMap<>();

   synchronized void remember(UUID id, String name) {
      if (name == null || name.isBlank()) return;
      String old = byId.put(id, name);
      if (old != null) {
         var owners = names.get(old);
         owners.remove(id);
         if (owners.isEmpty()) names.remove(old);
      }
      names.computeIfAbsent(name, ignored -> new HashSet<>()).add(id);
   }

   synchronized UUID unique(String name) {
      var ids = names.get(name);
      return ids != null && ids.size() == 1 ? ids.iterator().next() : null;
   }

   synchronized List<String> suggest(String prefix) {
      var result = new ArrayList<String>();
      for (var entry : names.tailMap(prefix, true).entrySet()) {
         String name = entry.getKey();
         if (!name.regionMatches(true, 0, prefix, 0, prefix.length())) break;
         if (entry.getValue().size() == 1) result.add(name);
         if (result.size() == 100) break;
      }
      return result;
   }
}
