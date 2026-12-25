package me.better.darkcore.economy.util;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RateLimiter {
   private final Map<UUID, long[]> buckets = new ConcurrentHashMap<>();

   public boolean tryAcquire(UUID uuid, int maxPerSecond) {
      long now = System.currentTimeMillis();
      long[] bucket = this.buckets.computeIfAbsent(uuid, k -> new long[]{now, 0L});
      synchronized (bucket) {
         if (now - bucket[0] >= 1000L) {
            bucket[0] = now;
            bucket[1] = 0L;
         }

         if (bucket[1] >= maxPerSecond) {
            return false;
         } else {
            bucket[1]++;
            return true;
         }
      }
   }
}
