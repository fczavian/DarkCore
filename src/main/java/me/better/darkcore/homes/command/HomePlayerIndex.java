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

   synchronized List<Map.Entry<UUID,String>> offline(Set<UUID> online, int page) {
      return names.entrySet().stream()
         .flatMap(e -> e.getValue().stream().sorted().map(id -> Map.entry(id, e.getKey())))
         .filter(e -> !online.contains(e.getKey())).skip((page - 1L) * 10).limit(11).toList();
   }

   static void importCache(java.io.Reader input, Map<UUID,String> names) {
      for (var item : com.google.gson.JsonParser.parseReader(input).getAsJsonArray()) {
         try {
            var row = item.getAsJsonObject();
            var id = UUID.fromString(row.get("uuid").getAsString());
            String name = row.get("name").getAsString();
            if (!name.isBlank()) names.putIfAbsent(id, name);
         } catch (RuntimeException ignored) { /* Skip malformed cache entries. */ }
      }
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
