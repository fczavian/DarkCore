package me.better.darkcore.rtp.service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CombatService {
   private static final long COMBAT_DURATION_MS = 15000L;
   private final Map<UUID, Long> lastCombatAt = Collections.synchronizedMap(new HashMap<>());

   public void tag(UUID uuid) {
      this.lastCombatAt.put(uuid, System.currentTimeMillis() + 15000L);
   }

   public boolean isInCombat(UUID uuid) {
      Long until = this.lastCombatAt.get(uuid);
      if (until == null) {
         return false;
      } else if (until < System.currentTimeMillis()) {
         this.lastCombatAt.remove(uuid);
         return false;
      } else {
         return true;
      }
   }

   public void clear(UUID uuid) {
      this.lastCombatAt.remove(uuid);
   }
}
