package me.better.darkcore.clearlag;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;

public class ClearLagTask implements Runnable {
   private final ClearLagModule module;
   private int secondsRemaining;
   private volatile boolean active = true;
   private boolean clearing;

   public void stop() {
      this.active = false;
   }

   public ClearLagTask(ClearLagModule module) {
      this.module = module;
      this.secondsRemaining = module.getClearIntervalSeconds();
   }

   @Override
   public void run() {
      this.secondsRemaining--;
      if (this.secondsRemaining <= 0) {
         this.performClear();
         this.secondsRemaining = this.module.getClearIntervalSeconds();
      } else {
         List<Integer> warnings = this.module.getWarningSeconds();
         if (warnings.contains(this.secondsRemaining)) {
            this.broadcastWarning(this.secondsRemaining);
         }

         if (this.module.isActionbarCountdownEnabled()) {
            String message = this.module.formatCountdown(this.module.getActionbarMessage(), this.secondsRemaining);
            Component countdown = LegacyComponentSerializer.legacySection().deserialize(message);

            for (Player player : Bukkit.getOnlinePlayers()) {
               player.sendActionBar(countdown);
            }
         }
      }
   }

   private void broadcastWarning(int seconds) {
      String message = this.module.formatCountdown(this.module.getWarningMessage(), seconds);
      Bukkit.broadcastMessage(message);
      Sound sound = this.module.getWarningSound();
      if (sound != null) {
         for (Player player : Bukkit.getOnlinePlayers()) {
            player.getScheduler().run(this.module.getPlugin(), tick -> player.playSound(player.getLocation(), sound, 1.0F, 1.0F), null);
         }
      }
   }

   public void performClear() {
      if (!this.clearing && this.active) {
         this.clearing = true;
         Set<String> blacklist = this.module.getBlacklistedWorlds();
         Queue<Chunk> chunks = new ArrayDeque<>();

         for (World world : Bukkit.getWorlds()) {
            if (!blacklist.contains(world.getName())) {
               Collections.addAll(chunks, world.getLoadedChunks());
            }
         }

         if (chunks.isEmpty()) {
            this.finishClear(0);
         } else {
            this.scheduleBatch(chunks, new AtomicInteger(chunks.size()), new AtomicInteger());
         }
      }
   }

   private void scheduleBatch(Queue<Chunk> chunks, AtomicInteger pending, AtomicInteger removed) {
      if (this.active) {
         for (int i = 0; i < 32 && !chunks.isEmpty(); i++) {
            Chunk chunk = chunks.remove();
            Bukkit.getRegionScheduler().execute(this.module.getPlugin(), chunk.getWorld(), chunk.getX(), chunk.getZ(), () -> {
               try {
                  if (!this.active || !chunk.isLoaded() || !chunk.isEntitiesLoaded()) {
                     return;
                  }

                  for (Entity entity : chunk.getEntities()) {
                     if (Bukkit.isOwnedByCurrentRegion(entity) && this.shouldRemove(entity)) {
                        entity.remove();
                        removed.incrementAndGet();
                     }
                  }
               } finally {
                  if (pending.decrementAndGet() == 0 && this.active) {
                     Bukkit.getGlobalRegionScheduler().execute(this.module.getPlugin(), () -> this.finishClear(removed.get()));
                  }
               }
            });
         }

         if (!chunks.isEmpty()) {
            Bukkit.getGlobalRegionScheduler().runDelayed(this.module.getPlugin(), tick -> this.scheduleBatch(chunks, pending, removed), 1L);
         }
      }
   }

   private void finishClear(int removed) {
      this.clearing = false;
      if (this.active) {
         String message = this.module.getClearedMessage().replace("{amount}", String.valueOf(removed));
         Bukkit.broadcastMessage(message);
         Sound sound = this.module.getClearSound();
         if (sound != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
               player.getScheduler().run(this.module.getPlugin(), tick -> player.playSound(player.getLocation(), sound, 1.0F, 1.0F), null);
            }
         }
      }
   }

   private boolean shouldRemove(Entity entity) {
      if (!entity.getPassengers().isEmpty() || entity.customName() != null || !entity.getPersistentDataContainer().isEmpty()
         || entity instanceof org.bukkit.inventory.InventoryHolder || entity instanceof Trident
         || entity instanceof Item item && (item.getOwner() != null || item.getThrower() != null
            || item.getItemStack().hasItemMeta() || item.getItemStack().getType().name().endsWith("SHULKER_BOX")
            || !item.willAge())) return false;
      if (entity instanceof Item) {
         return this.module.isRemoveEnabled("dropped-items");
      } else if (entity instanceof AbstractArrow && !(entity instanceof Trident)) {
         return this.module.isRemoveEnabled("arrows");
      } else if (entity instanceof Trident) {
         return this.module.isRemoveEnabled("tridents");
      } else if (entity instanceof ExperienceOrb) {
         return this.module.isRemoveEnabled("xp-orbs");
      } else if (entity instanceof Boat) {
         return this.module.isRemoveEnabled("boats");
      } else {
         return entity instanceof Minecart ? this.module.isRemoveEnabled("minecarts") : false;
      }
   }

   public int getSecondsRemaining() {
      return this.secondsRemaining;
   }

   public void resetCountdown() {
      this.secondsRemaining = this.module.getClearIntervalSeconds();
   }
}
