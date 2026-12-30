package me.better.darkcore.invrestore;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

final class BackupStore {
   record Entry(Path path, long time, String type) {}
   private final Path root;

   BackupStore(Path root) { this.root = root; }

   void write(UUID owner, String type, long time, byte[] bytes, boolean legacy) throws IOException {
      Path dir = Files.createDirectories(root.resolve(owner.toString()));
      Path file = dir.resolve(time + "-" + type + "-" + (legacy ? "legacy" : UUID.randomUUID()) + ".inv");
      if (legacy && Files.exists(file)) return;
      Path temp = Files.createTempFile(dir, "capture", ".tmp");
      try {
         Files.write(temp, bytes);
         Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
      } finally {
         Files.deleteIfExists(temp);
      }
   }

   List<UUID> owners(long cutoff) throws IOException {
      List<UUID> result = new ArrayList<>();
      if (!Files.isDirectory(root)) return result;
      try (var dirs = Files.newDirectoryStream(root)) {
         for (Path dir : dirs) {
            if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) continue;
            UUID id;
            try { id = UUID.fromString(dir.getFileName().toString()); }
            catch (IllegalArgumentException ignored) { continue; }
            if (list(id, "last").stream().anyMatch(entry -> entry.time() > cutoff)) result.add(id);
         }
      }
      return result;
   }

   void prune(long cutoff) throws IOException {
      if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return;
      try (var owners = Files.newDirectoryStream(root)) {
         for (Path dir : owners) {
            if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) continue;
            UUID owner;
            try { owner = UUID.fromString(dir.getFileName().toString()); }
            catch (IllegalArgumentException ignored) { continue; }
            if (!dir.getFileName().toString().equals(owner.toString())) continue;
            for (Entry entry : list(owner, "all")) {
               if (entry.time() <= cutoff && Files.isRegularFile(entry.path(), LinkOption.NOFOLLOW_LINKS))
                  Files.deleteIfExists(entry.path());
            }
         }
      }
   }

   void markWorldDeath(UUID owner, long time) throws IOException {
      Path dir = root.resolve(owner.toString());
      try (var files = Files.newDirectoryStream(dir, time + "-death-*.inv")) {
         for (Path path : files) {
            Files.move(path, path.resolveSibling(path.getFileName().toString().replace("-death-", "-worlddeath-")),
               StandardCopyOption.ATOMIC_MOVE);
         }
      }
   }

   List<Entry> list(UUID owner, String category) throws IOException {
      Path dir = root.resolve(owner.toString());
      if (!Files.isDirectory(dir)) return List.of();
      try (Stream<Path> paths = Files.list(dir)) {
         return paths.filter(p -> p.getFileName().toString().matches("[0-9]{1,15}-(death|worlddeath|world|save|quit|undo|clear)-(legacy|[a-f0-9-]{36})[.]inv"))
            .map(p -> {
               String[] parts = p.getFileName().toString().split("-", 3);
               return new Entry(p, Long.parseLong(parts[0]), parts[1]);
            })
            .filter(e -> category.equals("all") || category.equals("last") || category.equals(e.type())
               || e.type().equals("worlddeath") && (category.equals("death") || category.equals("world")))
            .sorted(Comparator.comparingLong(Entry::time).reversed().thenComparing(Entry::path))
            .limit(category.equals("last") ? 1 : Long.MAX_VALUE).toList();
      }
   }
}
