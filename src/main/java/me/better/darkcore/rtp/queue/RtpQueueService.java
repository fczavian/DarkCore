package me.better.darkcore.rtp.queue;

import me.better.darkcore.protection.LandAccess;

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

public class RtpQueueService implements org.bukkit.event.Listener {
   private volatile boolean stopped;
   private final Map<UUID, ReturnTrip> returns = new ConcurrentHashMap<>();
   private record ReturnTrip(Location arrival, Location origin) {}

   @org.bukkit.event.EventHandler
   public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
      var player = event.getPlayer();
      player.getScheduler().runDelayed(rtpModule.getPlugin(), task -> restore(player), null, 10L);
   }

   private void restore(Player player) {
      var id = player.getUniqueId();
      var trip = returns.get(id);
      if (trip == null || stopped || !player.isOnline()) return;
      if (!player.getWorld().equals(trip.arrival().getWorld()) || player.getLocation().distanceSquared(trip.arrival()) >= 16) {
         returns.remove(id, trip);
         return;
      }
      me.better.darkcore.protection.SafeTravel.teleport(rtpModule.getPlugin(), player, trip.origin())
         .thenAccept(ok -> {
            if (ok) returns.remove(id, trip);
            else rtpModule.getPlugin().getLogger().warning("Check failed RTP return for " + id);
         });
   }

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
      Bukkit.getPluginManager().registerEvents(this, rtpModule.getPlugin());
      this.tickTask = FoliaTasks.globalTimer(this.rtpModule.getPlugin(), this::tick, 20L, 20L);
   }

   public void stop() {
      stopped = true;
      org.bukkit.event.HandlerList.unregisterAll(this);
      if (!returns.isEmpty()) rtpModule.getPlugin().getLogger().warning("RTP returns pending at shutdown: " + returns.keySet());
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
      if (!eligible(player)) return;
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
      while (!stopped) {
         UUID firstUuid, secondUuid;
         synchronized (queue) {
            if (queue.size() < 2) return;
            Iterator<UUID> iterator = this.queue.keySet().iterator();
            firstUuid = iterator.next();
            iterator.remove();
            secondUuid = iterator.next();
            iterator.remove();
         }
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
                     FoliaTasks.entity(this.rtpModule.getPlugin(), player, () -> {
                        if (eligible(player) && LandAccess.allows(player, location, LandAccess.Action.RANDOM)) me.better.darkcore.protection.SafeTravel.teleport(rtpModule.getPlugin(), player, location, LandAccess.Action.RANDOM);
                     });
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
         if (!player.isOnline() || stopped) continue;
         if (requeue && !returns.containsKey(player.getUniqueId())) {
            player.sendMessage(this.queueModule.getConfig().getMessage("match-failed-requeue"));
            this.queue.put(player.getUniqueId(), System.currentTimeMillis());
         } else {
            player.sendMessage(this.queueModule.getConfig().getMessage("match-failed"));
         }
      }
   }

   private boolean eligible(Player p) {
      return !stopped && !returns.containsKey(p.getUniqueId()) && p.hasPermission("darkcore.rtp.queue.use") && LandAccess.active(p);
   }

   private java.util.concurrent.CompletableFuture<Location> move(Player player, Location target) {
      var result = new java.util.concurrent.CompletableFuture<Location>();
      Runnable fail = () -> result.complete(null);
      if (player.getScheduler().run(rtpModule.getPlugin(), task -> {
         try {
            if (!eligible(player) || !isInMatch(player.getUniqueId())
               || !LandAccess.allows(player, target, LandAccess.Action.MATCH)) {
               fail.run();
               return;
            }
            Location origin = player.getLocation();
            me.better.darkcore.protection.SafeTravel.teleport(rtpModule.getPlugin(), player, target, LandAccess.Action.MATCH).whenComplete((ok, error) ->
               result.complete(error == null && Boolean.TRUE.equals(ok) ? origin : null));
         } catch (RuntimeException failure) {
            fail.run();
         }
      }, fail) == null) fail.run();
      return result;
   }

   private boolean safe(Location at) {
      return Bukkit.isOwnedByCurrentRegion(at) && at.isChunkLoaded() && at.getWorld().getWorldBorder().isInside(at)
         && at.getBlock().getType().isAir() && at.clone().add(0,1,0).getBlock().getType().isAir()
         && at.clone().subtract(0,1,0).getBlock().getType().isSolid()
         && !rtpModule.getConfig().getBlockedBlocks().contains(at.clone().subtract(0,1,0).getBlock().getType())
         && LandAccess.allows(null, at, LandAccess.Action.RANDOM);
   }

   private void teleportMatch(Player first, Player second, Location center) {
      var a = center.clone().add(2,0,0);
      var b = center.clone().subtract(2,0,0);
      Bukkit.getRegionScheduler().execute(rtpModule.getPlugin(), center, () -> {
         if (!safe(a) || !safe(b)) {
            failMatch(first, second);
            return;
         }
         move(first, a).thenAccept(origin -> {
            if (origin == null) {
               failMatch(first, second);
               return;
            }
            move(second, b).thenAccept(other -> {
               if (other == null) {
                  returns.put(first.getUniqueId(), new ReturnTrip(a, origin));
                  FoliaTasks.entity(rtpModule.getPlugin(), first, () -> restore(first));
                  failMatch(first, second);
               } else startCountdown(first, second);
            });
         });
      });
   }

   private void startCountdown(Player first, Player second) {
      if (first.isOnline() && second.isOnline()) {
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
