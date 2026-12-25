package me.better.darkcore.leaderboard.storage;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public class StatCache {
   private final int maxSize;
   private final ReentrantLock lock = new ReentrantLock();
   private final LinkedHashMap<String, Double> values;
   private final Map<String, Double> dirty = new ConcurrentHashMap<>();
   private final Map<String, Double> inFlight = new ConcurrentHashMap<>();

   public StatCache(int maxSize) {
      this.maxSize = maxSize;
      this.values = new LinkedHashMap<String, Double>(256, 0.75F, true) {
         {
            Objects.requireNonNull(StatCache.this);
         }

         @Override
         protected boolean removeEldestEntry(Entry<String, Double> eldest) {
            if (this.size() <= StatCache.this.maxSize) {
               return false;
            } else {
               String key = eldest.getKey();
               return !StatCache.this.dirty.containsKey(key) && !StatCache.this.inFlight.containsKey(key);
            }
         }
      };
   }

   private static String key(UUID uuid, String stat) {
      return uuid + "|" + stat;
   }

   public Double get(UUID uuid, String stat) {
      String k = key(uuid, stat);
      this.lock.lock();

      try {
         Double value = this.values.get(k);
         if (value != null) {
            return value;
         }
      } finally {
         this.lock.unlock();
      }

      Double pending = this.dirty.get(k);
      return pending != null ? pending : this.inFlight.get(k);
   }

   public void put(UUID uuid, String stat, double value, boolean markDirty) {
      String k = key(uuid, stat);
      this.lock.lock();

      try {
         this.values.put(k, value);
         if (markDirty) {
            this.dirty.put(k, value);
         }
      } finally {
         this.lock.unlock();
      }
   }

   public Map<String, Double> drainDirty(int chunkSize) {
      Map<String, Double> chunk = new HashMap<>();
      this.lock.lock();

      try {
         for (Entry<String, Double> entry : this.dirty.entrySet()) {
            if (chunk.size() >= chunkSize) {
               break;
            }

            chunk.put(entry.getKey(), entry.getValue());
         }

         for (Entry<String, Double> entry : chunk.entrySet()) {
            this.dirty.remove(entry.getKey(), entry.getValue());
            this.inFlight.put(entry.getKey(), entry.getValue());
         }
      } finally {
         this.lock.unlock();
      }

      return chunk;
   }

   public Map<String, Double> drainAllDirty() {
      return this.drainDirty(Integer.MAX_VALUE);
   }

   public void flushSucceeded(Map<String, Double> chunk) {
      for (Entry<String, Double> entry : chunk.entrySet()) {
         this.inFlight.remove(entry.getKey(), entry.getValue());
      }
   }

   public void flushFailed(Map<String, Double> chunk) {
      this.lock.lock();

      try {
         for (Entry<String, Double> entry : chunk.entrySet()) {
            this.dirty.putIfAbsent(entry.getKey(), entry.getValue());
            this.inFlight.remove(entry.getKey(), entry.getValue());
         }
      } finally {
         this.lock.unlock();
      }
   }

   public boolean hasDirty() {
      return !this.dirty.isEmpty();
   }

   public int dirtySize() {
      return this.dirty.size();
   }
}
