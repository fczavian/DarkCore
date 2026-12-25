package me.better.darkcore.rtp.queue;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.rtp.RtpModule;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class RtpQueueService {
   private final RtpModule rtpModule;
   private final RtpQueueModule queueModule;
   private final Map<UUID, Long> queue = Collections.synchronizedMap(new LinkedHashMap<>());
   private final Set<UUID> inMatch = ConcurrentHashMap.newKeySet();
   private ScheduledTask tickTask;

   public RtpQueueService(RtpModule rtpModule, RtpQueueModule queueModule) {
      this.rtpModule = rtpModule;
      this.queueModule = queueModule;
   }

   public void start() {
      this.tickTask = FoliaTasks.globalTimer(this.rtpModule.getPlugin(), this::tick, 20L, 20L);
   }

   public void stop() {
      if (this.tickTask != null) {
         this.tickTask.cancel();
         this.tickTask = null;
      }

      this.queue.clear();
      this.inMatch.clear();
   }

   public boolean isQueued(UUID uuid) {
      return this.queue.containsKey(uuid);
   }

   public boolean isInMatch(UUID uuid) {
      return this.inMatch.contains(uuid);
   }

   public void join(Player player) {
      UUID uuid = player.getUniqueId();
      if (this.inMatch.contains(uuid)) {
         player.sendMessage(this.queueModule.getConfig().getMessage("already-in-match"));
      } else if (this.queue.containsKey(uuid)) {
         player.sendMessage(this.queueModule.getConfig().getMessage("already-queued"));
      } else if (this.rtpModule.getCombatService().isInCombat(uuid)) {
         player.sendMessage(this.queueModule.getConfig().getMessage("in-combat"));
      } else {
         this.queue.put(uuid, System.currentTimeMillis());

         for (String line : this.queueModule.getConfig().getBroadcastJoin(player.getName())) {
            Bukkit.broadcastMessage(line);
         }

         this.tryMatch();
      }
   }

   public void leave(Player player) {
      UUID uuid = player.getUniqueId();
      if (this.queue.remove(uuid) != null) {
         player.sendMessage(this.queueModule.getConfig().getMessage("left-queue"));
      } else {
         player.sendMessage(this.queueModule.getConfig().getMessage("not-in-queue"));
      }
   }

   private void tick() {
      long expireMs = this.queueModule.getConfig().getQueueExpireSeconds() * 1000L;
      long now = System.currentTimeMillis();
      this.queue.entrySet().removeIf(entry -> {
         if (now - entry.getValue() > expireMs) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
               player.sendMessage(this.queueModule.getConfig().getMessage("queue-expired"));
            }

            return true;
         } else {
            return false;
         }
      });
      this.tryMatch();
   }

   private void tryMatch() {
      while (this.queue.size() >= 2) {
         Iterator<UUID> iterator = this.queue.keySet().iterator();
         UUID firstUuid = iterator.next();
         iterator.remove();
         UUID secondUuid = iterator.next();
         iterator.remove();
         Player first = Bukkit.getPlayer(firstUuid);
         Player second = Bukkit.getPlayer(secondUuid);
         if (first != null && second != null) {
            this.startMatch(first, second);
         } else {
            if (first != null) {
               this.queue.put(firstUuid, System.currentTimeMillis());
            }

            if (second != null) {
               this.queue.put(secondUuid, System.currentTimeMillis());
            }
         }
      }
   }

   void removeFromQueue(UUID uuid) {
      this.queue.remove(uuid);
   }

   void startSolo(Player player) {
      this.inMatch.add(player.getUniqueId());
      player.sendMessage(this.queueModule.getConfig().getMessage("match-locating"));
      World world = Bukkit.getWorld(this.queueModule.getConfig().getMatchWorld());
      if (world == null) {
         this.inMatch.remove(player.getUniqueId());
         player.sendMessage(this.queueModule.getConfig().getMessage("match-failed"));
      } else {
         Location center = world.getSpawnLocation();
         this.rtpModule
            .getSearchService()
            .findSafeLocationAsync(
               world,
               center.getBlockX(),
               center.getBlockZ(),
               this.queueModule.getConfig().getRadiusMin(),
               this.queueModule.getConfig().getRadiusMax(),
               80,
               location -> {
                  this.inMatch.remove(player.getUniqueId());
                  if (location != null && player.isOnline()) {
                     FoliaTasks.entity(this.rtpModule.getPlugin(), player, () -> player.teleportAsync(location));
                  } else {
                     if (player.isOnline()) {
                        player.sendMessage(this.queueModule.getConfig().getMessage("match-failed"));
                     }
                  }
               }
            );
      }
   }

   void startMatch(Player first, Player second) {
      this.inMatch.add(first.getUniqueId());
      this.inMatch.add(second.getUniqueId());
      first.sendMessage(this.queueModule.getConfig().getMessage("match-locating"));
      second.sendMessage(this.queueModule.getConfig().getMessage("match-locating"));
      World world = Bukkit.getWorld(this.queueModule.getConfig().getMatchWorld());
      if (world == null) {
         this.failMatch(first, second);
      } else {
         Location center = world.getSpawnLocation();
         this.rtpModule
            .getSearchService()
            .findSafeLocationAsync(
               world,
               center.getBlockX(),
               center.getBlockZ(),
               this.queueModule.getConfig().getRadiusMin(),
               this.queueModule.getConfig().getRadiusMax(),
               80,
               location -> {
                  if (location == null) {
                     this.failMatch(first, second);
                  } else {
                     this.teleportMatch(first, second, location);
                  }
               }
            );
      }
   }

   private void failMatch(Player first, Player second) {
      boolean requeue = "requeue".equalsIgnoreCase(this.queueModule.getConfig().getOnMatchFailure());

      for (Player player : new Player[]{first, second}) {
         this.inMatch.remove(player.getUniqueId());
         if (requeue) {
            player.sendMessage(this.queueModule.getConfig().getMessage("match-failed-requeue"));
            this.queue.put(player.getUniqueId(), System.currentTimeMillis());
         } else {
            player.sendMessage(this.queueModule.getConfig().getMessage("match-failed"));
         }
      }
   }

   private void teleportMatch(Player first, Player second, Location center) {
      if (first.isOnline() && second.isOnline()) {
         Location firstLocation = center.clone().add(1.5, 0.0, 0.0);
         Location secondLocation = center.clone().add(-1.5, 0.0, 0.0);
         FoliaTasks.entity(this.rtpModule.getPlugin(), first, () -> first.teleportAsync(firstLocation));
         FoliaTasks.entity(this.rtpModule.getPlugin(), second, () -> second.teleportAsync(secondLocation));
         long levitationTicks = this.queueModule.getConfig().getLevitationTicks();
         int amplifier = this.queueModule.getConfig().getLevitationAmplifier();
         if (levitationTicks > 0L) {
            PotionEffect levitation = new PotionEffect(PotionEffectType.LEVITATION, (int)levitationTicks, amplifier, false, true);
            FoliaTasks.entity(this.rtpModule.getPlugin(), first, () -> first.addPotionEffect(levitation));
            FoliaTasks.entity(this.rtpModule.getPlugin(), second, () -> second.addPotionEffect(levitation));
         }

         int countdown = this.queueModule.getConfig().getMatchCountdownSeconds();
         int[] remaining = new int[]{countdown};
         ScheduledTask task = FoliaTasks.globalTimer(this.rtpModule.getPlugin(), () -> {
            if (!first.isOnline() || !second.isOnline()) {
               this.inMatch.remove(first.getUniqueId());
               this.inMatch.remove(second.getUniqueId());
            } else if (remaining[0] <= 0) {
               this.inMatch.remove(first.getUniqueId());
               this.inMatch.remove(second.getUniqueId());
            } else {
               String message = this.queueModule.getConfig().getMessage("match-countdown", Map.of("%time%", String.valueOf(remaining[0])));
               first.sendMessage(message);
               second.sendMessage(message);
               remaining[0]--;
            }
         }, 0L, 20L);
         FoliaTasks.globalLater(this.rtpModule.getPlugin(), task::cancel, (countdown + 1) * 20L);
      } else {
         this.inMatch.remove(first.getUniqueId());
         this.inMatch.remove(second.getUniqueId());
      }
   }
}
