package me.better.darkcore.essentials.command;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public class VoucherChecks {
   public static void main(String[] args) throws Exception {
      Path root = Files.createTempDirectory("voucher-check");
      try {
         VoucherStore store = new VoucherStore(root);
         var binding = new VoucherStore.Binding("PAPER", "right", true, "money give %player% 5000");
         UUID id = store.issue(binding);
         assert binding.equals(new VoucherStore(root).read(id, "PAPER", "right"));
         assert store.read(id, "STONE", "right") == null;
         assert store.read(id, "PAPER", "left") == null;
         assert store.read(UUID.randomUUID(), "PAPER", "right") == null;
         Files.createFile(root.resolve(id + ".spent"));
         assert binding.equals(store.read(id, "PAPER", "right")) : "Old spent marker blocked a copy";
         try (var pool = Executors.newFixedThreadPool(16)) {
            var gate = new CyclicBarrier(16);
            List<Future<Boolean>> attempts = new ArrayList<>();
            for (int i=0;i<16;i++) attempts.add(pool.submit(() -> {gate.await(); return binding.equals(store.read(id, "PAPER", "right"));}));
            int winners = 0;
            for (var attempt : attempts) if (attempt.get()) winners++;
            assert winners == 16 : winners;
         }
         var restarted = new VoucherStore(root);
         assert binding.equals(restarted.read(id, "PAPER", "right"));
         assert binding.equals(restarted.read(id, "PAPER", "right"));
         try {
            store.issue(new VoucherStore.Binding("PAPER", "right", true, "one\ntwo"));
            throw new AssertionError("Accepted multiline command");
         } catch (IllegalArgumentException expected) {}
         System.out.println("Voucher identity, binding, legacy markers, restart and concurrent copies passed");
      } finally {
         try (var files = Files.list(root)) {
            for (var file : files.toList()) Files.delete(file);
         }
         Files.delete(root);
      }
   }
}
