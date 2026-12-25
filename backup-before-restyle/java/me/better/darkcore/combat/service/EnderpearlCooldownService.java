package me.better.darkcore.combat.service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class EnderpearlCooldownService {
   private final Map<UUID, Long> nextUseMillis = new ConcurrentHashMap<>();

   public long getRemainingSeconds(UUID uuid) {
      Long next = this.nextUseMillis.get(uuid);
      if (next == null) {
         return 0L;
      } else {
         long remaining = next - System.currentTimeMillis();
         return remaining <= 0L ? 0L : remaining / 1000L + 1L;
      }
   }

   public boolean isOnCooldown(UUID uuid) {
      return this.getRemainingSeconds(uuid) > 0L;
   }

   public void trigger(UUID uuid, long cooldownSeconds) {
      this.nextUseMillis.put(uuid, System.currentTimeMillis() + cooldownSeconds * 1000L);
   }

   public void remove(UUID uuid) {
      this.nextUseMillis.remove(uuid);
   }
}
