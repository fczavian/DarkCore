package me.better.darkcore.chats;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ChatCooldown {
   private final Map<UUID, Long> lastMessage = new HashMap<>();
   private final Map<UUID, double[]> buckets = new HashMap<>();
   private boolean cooldownEnabled;
   private long cooldownMillis;
   private boolean floodEnabled;
   private int maxMessages;
   private long windowMs;

   public void configure(boolean cooldownEnabled, long cooldownSeconds, boolean floodEnabled, int maxMessages, long windowMs) {
      this.cooldownEnabled = cooldownEnabled;
      this.cooldownMillis = cooldownSeconds * 1000L;
      this.floodEnabled = floodEnabled;
      this.maxMessages = maxMessages;
      this.windowMs = windowMs;
   }

   public long checkCooldown(UUID player) {
      if (!this.cooldownEnabled) {
         return 0L;
      } else {
         long now = System.currentTimeMillis();
         Long last = this.lastMessage.get(player);
         return last != null && now - last < this.cooldownMillis ? (this.cooldownMillis - (now - last) + 999L) / 1000L : 0L;
      }
   }

   public void recordMessage(UUID player) {
      this.lastMessage.put(player, System.currentTimeMillis());
   }

   public boolean isFlooding(UUID player) {
      if (!this.floodEnabled) {
         return false;
      } else {
         long now = System.currentTimeMillis();
         double[] bucket = this.buckets.computeIfAbsent(player, k -> new double[]{this.maxMessages, now});
         double elapsed = now - bucket[1];
         double refillRate = (double)this.maxMessages / this.windowMs;
         bucket[0] = Math.min((double)this.maxMessages, bucket[0] + elapsed * refillRate);
         bucket[1] = now;
         if (bucket[0] < 1.0) {
            return true;
         } else {
            bucket[0]--;
            return false;
         }
      }
   }

   public void clear(UUID player) {
      this.lastMessage.remove(player);
      this.buckets.remove(player);
   }
}
