package me.better.darkcore.rtp.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import me.better.darkcore.rtp.RtpModule;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.TeleportBypass;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

public class RtpSearchService {
   private final RtpModule module;
   private final Set<UUID> searching = ConcurrentHashMap.newKeySet();
   private final AtomicInteger activeSearches = new AtomicInteger();
   private final Map<UUID, ScheduledTask> activeDelays = new ConcurrentHashMap<>();
   private final Map<UUID, Location> delayOrigins = new ConcurrentHashMap<>();

   public RtpSearchService(RtpModule module) {
      this.module = module;
   }

   public boolean isSearching(UUID uuid) {
      return this.searching.contains(uuid);
   }

   public boolean hasPendingDelay(Player player) {
      return this.activeDelays.containsKey(player.getUniqueId());
   }

   public void requestRtp(Player player, World world) {
      UUID uuid = player.getUniqueId();
      if (this.searching.contains(uuid)) {
         player.sendMessage(this.module.getConfig().getMessage("already-in-progress"));
      } else if (!this.module.getConfig().getAllowedWorlds().contains(world.getName())) {
         player.sendMessage(this.module.getConfig().getMessage("world-disabled"));
      } else {
         if (!player.hasPermission("darkcore.rtp.bypasscooldown") && !TeleportBypass.isStaff(player)) {
            long nextAvailable = this.module.getStorage().getNextAvailable(uuid);
            if (nextAvailable > System.currentTimeMillis()) {
               long remaining = (nextAvailable - System.currentTimeMillis()) / 1000L + 1L;
               player.sendMessage(this.module.getConfig().getMessage("cooldown", Map.of("%time%", String.valueOf(remaining))));
               return;
            }
         }

         if (this.module.getCombatService().isInCombat(uuid)) {
            player.sendMessage(this.module.getConfig().getMessage("combat"));
         } else if (this.activeSearches.get() >= this.module.getConfig().getMaxConcurrentSearches()) {
            player.sendMessage(this.module.getConfig().getMessage("too-many-searches"));
         } else {
            this.searching.add(uuid);
            this.activeSearches.incrementAndGet();
            player.sendMessage(this.module.getConfig().getMessage("teleporting"));
            Location center = world.getSpawnLocation();
            this.attempt(player, world, center.getBlockX(), center.getBlockZ(), 1);
         }
      }
   }

   private void attempt(Player player, World world, int centerX, int centerZ, int attemptNumber) {
      UUID uuid = player.getUniqueId();
      if (!player.isOnline()) {
         this.finishSearch(uuid);
      } else if (attemptNumber > this.module.getConfig().getMaxAttempts()) {
         this.finishSearch(uuid);
         player.sendMessage(this.module.getConfig().getMessage("failed", Map.of("%attempts%", String.valueOf(this.module.getConfig().getMaxAttempts()))));
      } else {
         int min = this.module.getConfig().getRadiusMin();
         int max = Math.max(min, this.module.getConfig().getRadiusMax());
         double angle = Math.random() * Math.PI * 2.0;
         double distance = min + Math.random() * (max - min);
         int x = centerX + (int)(Math.cos(angle) * distance);
         int z = centerZ + (int)(Math.sin(angle) * distance);
         boolean allowGeneration = this.module.getConfig().isAllowChunkGeneration();
         if (!allowGeneration && !world.isChunkGenerated(x >> 4, z >> 4)) {
            this.attempt(player, world, centerX, centerZ, attemptNumber + 1);
         } else {
            world.getChunkAtAsync(x >> 4, z >> 4, allowGeneration)
               .thenAccept(chunk -> Bukkit.getRegionScheduler().execute(this.module.getPlugin(), world, x >> 4, z >> 4, () -> {
                  Location safe = chunk == null ? null : this.findSafeLocation(world, x, z);
                  if (safe != null) {
                     this.finishSearch(uuid);
                     FoliaTasks.entity(this.module.getPlugin(), player, () -> this.beginTeleportDelay(player, safe));
                  } else {
                     this.attempt(player, world, centerX, centerZ, attemptNumber + 1);
                  }
               }))
               .exceptionally(throwable -> {
                  FoliaTasks.entity(this.module.getPlugin(), player, () -> this.attempt(player, world, centerX, centerZ, attemptNumber + 1));
                  return null;
               });
         }
      }
   }

   private Location findSafeLocation(World world, int x, int z) {
      int groundY = world.getHighestBlockYAt(x, z);
      if (groundY > world.getMinHeight() && groundY < world.getMaxHeight() - 3) {
         Block ground = world.getBlockAt(x, groundY, z);
         Block feet = world.getBlockAt(x, groundY + 1, z);
         Block head = world.getBlockAt(x, groundY + 2, z);
         Material groundType = ground.getType();
         if (!groundType.isSolid() || ground.isLiquid() || this.module.getConfig().getBlockedBlocks().contains(groundType)) {
            return null;
         } else if (this.isSafeAir(feet) && this.isSafeAir(head)) {
            Biome biome = world.getBiome(x, groundY + 1, z);
            return this.module.getConfig().getBlockedBiomes().contains(biome) ? null : new Location(world, x + 0.5, groundY + 1, z + 0.5);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private boolean isSafeAir(Block block) {
      return block.getType().isAir() && !block.isLiquid();
   }

   private void finishSearch(UUID uuid) {
      this.searching.remove(uuid);
      this.activeSearches.decrementAndGet();
   }

   public void findSafeLocationAsync(World world, int centerX, int centerZ, int radiusMin, int radiusMax, int maxAttempts, Consumer<Location> callback) {
      this.findSafeLocationAsync(world, centerX, centerZ, radiusMin, radiusMax, maxAttempts, 1, callback);
   }

   private void findSafeLocationAsync(
      World world, int centerX, int centerZ, int radiusMin, int radiusMax, int maxAttempts, int attemptNumber, Consumer<Location> callback
   ) {
      if (attemptNumber > maxAttempts) {
         callback.accept(null);
      } else {
         int max = Math.max(radiusMin, radiusMax);
         double angle = Math.random() * Math.PI * 2.0;
         double distance = radiusMin + Math.random() * (max - radiusMin);
         int x = centerX + (int)(Math.cos(angle) * distance);
         int z = centerZ + (int)(Math.sin(angle) * distance);
         boolean allowGeneration = this.module.getConfig().isAllowChunkGeneration();
         if (!allowGeneration && !world.isChunkGenerated(x >> 4, z >> 4)) {
            this.findSafeLocationAsync(world, centerX, centerZ, radiusMin, radiusMax, maxAttempts, attemptNumber + 1, callback);
         } else {
            world.getChunkAtAsync(x >> 4, z >> 4, allowGeneration)
               .thenAccept(chunk -> Bukkit.getRegionScheduler().execute(this.module.getPlugin(), world, x >> 4, z >> 4, () -> {
                  Location safe = chunk == null ? null : this.findSafeLocation(world, x, z);
                  if (safe != null) {
                     callback.accept(safe);
                  } else {
                     this.findSafeLocationAsync(world, centerX, centerZ, radiusMin, radiusMax, maxAttempts, attemptNumber + 1, callback);
                  }
               }))
               .exceptionally(
                  throwable -> {
                     Bukkit.getGlobalRegionScheduler()
                        .execute(
                           this.module.getPlugin(),
                           () -> this.findSafeLocationAsync(world, centerX, centerZ, radiusMin, radiusMax, maxAttempts, attemptNumber + 1, callback)
                        );
                     return null;
                  }
               );
         }
      }
   }

   private void beginTeleportDelay(Player player, Location destination) {
      int delaySeconds = this.module.getConfig().getDelaySeconds();
      this.cancelDelay(player, false);
      if (delaySeconds > 0 && !TeleportBypass.skipsWarmup(player)) {
         this.delayOrigins.put(player.getUniqueId(), player.getLocation().clone());
         int[] remaining = new int[]{delaySeconds};
         player.sendMessage(this.module.getConfig().getMessage("delay-started", Map.of("%time%", String.valueOf(delaySeconds))));
         ScheduledTask task = FoliaTasks.entityTimer(this.module.getPlugin(), player, () -> {
            if (!player.isOnline()) {
               this.cancelDelay(player, false);
            } else {
               Location origin = this.delayOrigins.get(player.getUniqueId());
               if (origin != null && this.moved(origin, player.getLocation())) {
                  this.cancelDelay(player, true);
               } else {
                  remaining[0]--;
                  if (remaining[0] <= 0) {
                     this.cancelDelay(player, false);
                     this.doTeleport(player, destination);
                  } else {
                     player.sendMessage(this.module.getConfig().getMessage("delay-started", Map.of("%time%", String.valueOf(remaining[0]))));
                  }
               }
            }
         }, 20L, 20L);
         this.activeDelays.put(player.getUniqueId(), task);
      } else {
         this.doTeleport(player, destination);
      }
   }

   public void cancelDelay(Player player, boolean notify) {
      ScheduledTask task = this.activeDelays.remove(player.getUniqueId());
      this.delayOrigins.remove(player.getUniqueId());
      if (task != null) {
         task.cancel();
         if (notify) {
            player.sendMessage(this.module.getConfig().getMessage("moved"));
         }
      }
   }

   private void doTeleport(Player player, Location destination) {
      player.teleportAsync(destination).thenAccept(success -> {
         if (success) {
            player.sendMessage(this.module.getConfig().getMessage("success"));
            long cooldownMs = this.module.getConfig().getCooldownSeconds() * 1000L;
            this.module.getStorage().setNextAvailable(player.getUniqueId(), System.currentTimeMillis() + cooldownMs);
         }
      });
   }

   private boolean moved(Location a, Location b) {
      return !a.getWorld().equals(b.getWorld()) ? true : a.distanceSquared(b) > 1.0;
   }
}
