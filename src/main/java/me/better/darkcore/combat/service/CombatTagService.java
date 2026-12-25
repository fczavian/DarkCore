package me.better.darkcore.combat.service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CombatTagService {
   private final Map<UUID, Long> expiryMillis = new ConcurrentHashMap<>();

   public void tag(UUID uuid, long durationSeconds) {
      this.expiryMillis.put(uuid, System.currentTimeMillis() + durationSeconds * 1000L);
   }

   public void untag(UUID uuid) {
      this.expiryMillis.remove(uuid);
   }

   public boolean isInCombat(UUID uuid) {
      Long expiry = this.expiryMillis.get(uuid);
      return expiry != null && expiry > System.currentTimeMillis();
   }

   public long getRemainingSeconds(UUID uuid) {
      Long expiry = this.expiryMillis.get(uuid);
      if (expiry == null) {
         return 0L;
      } else {
         long remaining = expiry - System.currentTimeMillis();
         return remaining <= 0L ? 0L : remaining / 1000L + 1L;
      }
   }

   public Map<UUID, Long> getAll() {
      return this.expiryMillis;
   }
}
