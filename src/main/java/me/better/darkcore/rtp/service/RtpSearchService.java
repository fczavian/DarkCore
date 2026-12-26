package me.better.darkcore.rtp.service;

import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.protection.SafeTravel;
import java.util.List;
import me.better.darkcore.protection.SafeTravel.Outcome;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
   private final Map<UUID, Player> searching = new ConcurrentHashMap<>();
   private final RtpLoadQueue<org.bukkit.Chunk> loads;
   private final ScheduledTask pump;
   private final Map<UUID, ScheduledTask> activeDelays = new ConcurrentHashMap<>();
   private final Map<UUID, Location> delayOrigins = new ConcurrentHashMap<>();

   public RtpSearchService(RtpModule module) {
      this.module = module;
      loads = new RtpLoadQueue<>(module.getConfig().getMaxConcurrentSearches());
      pump = FoliaTasks.globalTimer(module.getPlugin(), loads::tick, 1, 1);
   }

   public void close() {
      pump.cancel();
      loads.close();
      activeDelays.values().forEach(ScheduledTask::cancel);
      activeDelays.clear();
      delayOrigins.clear();
      searching.clear();
   }

   public boolean isSearching(UUID uuid) {
      return this.searching.containsKey(uuid);
   }

   public boolean hasPendingDelay(Player player) {
      return this.activeDelays.containsKey(player.getUniqueId());
   }

   public void requestRtp(Player player, World world) {
      UUID uuid = player.getUniqueId();
      if (!LandAccess.providersReady()) {
         message(player, "protection-unavailable", "RTP protection is unavailable. Ask staff to run /darkcore claims.");
      } else if (!LandAccess.active(player)) {
         message(player, "unavailable", "You cannot use RTP in your current state.");
      } else if (this.searching.containsKey(uuid)) {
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
         } else if (searching.putIfAbsent(uuid, player) == null) {
            int position = loads.ahead();
            if (position > 0) {
               player.sendMessage(module.getConfig().messageOrDefault("queued",
                  "&eRTP queued (#%position%). Your search will start automatically.")
                  .replace("%position%", Integer.toString(position)));
            } else player.sendMessage(this.module.getConfig().getMessage("teleporting"));
            Location center = world.getSpawnLocation();
            this.attempt(player, world, center.getBlockX(), center.getBlockZ(), 1, false, new java.util.HashSet<>(), new java.util.LinkedHashMap<>());
         }
      }
   }

   private void message(Player player, String key, String fallback) {
      player.sendMessage(module.getConfig().messageOrDefault(key, fallback));
   }

   private void attempt(Player player, World world, int centerX, int centerZ, int number, boolean warmed, Set<Long> visited, Map<String,Integer> rejected) {
      UUID id = player.getUniqueId();
      if (!player.isOnline() || module.getSearchService() != this) {
         finishSearch(player);
         return;
      }
      if (!LandAccess.providersReady()) {
         finishSearch(player);
         message(player, "protection-unavailable", "RTP protection is unavailable. Ask staff to run /darkcore claims.");
         return;
      }
      if (number > module.getConfig().getMaxAttempts()) {
         finishSearch(player);
         report(player, world, rejected);
         if (!module.getConfig().isAllowChunkGeneration() && rejected.getOrDefault("chunk unavailable", 0) == number - 1) {
            message(player, "missing-chunks", "No generated chunks found in the RTP search. Ask staff to pregenerate the area or enable chunk generation.");
            return;
         }
         player.sendMessage(module.getConfig().getMessage("failed", Map.of("%attempts%", Integer.toString(number - 1))));
         return;
      }
      var border = world.getWorldBorder();
      var center = border.getCenter();
      var bounds = new SearchBounds(centerX, centerZ, module.getConfig().getRadiusMin(),
         module.getConfig().getRadiusMax(), center.getX(), center.getZ(), border.getSize()/2);
      var column = bounds.sample(java.util.concurrent.ThreadLocalRandom.current(), visited);
      if (column == null) {
         finishSearch(player);
         message(player, "radius-error", "No RTP position found within the world border and configured radius.");
         module.getPlugin().getLogger().warning("RTP bounds in " + world.getName() + " " + bounds);
         return;
      }
      int x = column.x(), z = column.z();
      Runnable retry = () -> attempt(player, world, centerX, centerZ, number + 1, warmed, visited, rejected);
      try {
         loads.submit(player, () -> world.getChunkAtAsync(x >> 4, z >> 4, module.getConfig().isAllowChunkGeneration()))
            .whenComplete((chunk, error) -> {
               if (searching.get(id) != player) return;
               if (error instanceof java.util.concurrent.TimeoutException) { searchError(player, error); return; }
               if (error != null || chunk == null) {
                  reject(rejected, error == null ? "chunk unavailable" : "chunk load error");
                  if (error != null && rejected.get("chunk load error") == 1)
                     module.getPlugin().getLogger().log(java.util.logging.Level.WARNING, "RTP chunk load", error);
                  resume(player, retry);
                  return;
               }
               try {
                  Bukkit.getRegionScheduler().execute(module.getPlugin(), world, x >> 4, z >> 4, () -> {
                     try {
                        var candidates = new java.util.ArrayList<Location>();
                        var blocks = module.getConfig().getBlockedBlocks();
                        var biomes = module.getConfig().getBlockedBiomes();
                        for (int i = 0; i < 9; i++) {
                           int bx = (x & ~15) + ((x + 5 * (i % 3)) & 15);
                           int bz = (z & ~15) + ((z + 5 * (i / 3)) & 15);
                           if (!bounds.contains(bx, bz)) continue;
                           Location at = terrain(world, bx, bz, rejected, blocks, biomes);
                           if (at != null) candidates.add(at);
                        }
                        resume(player, () -> {
                           for (var safe : candidates) {
                              String denial = LandAccess.denial(player, safe, LandAccess.Action.RANDOM);
                              if (denial != null) {
                                 reject(rejected, denial);
                                 continue;
                              }
                              Runnable travel = () -> {
                                 try {
                                    recheck(player, candidates, rejected,
                                       () -> attempt(player, world, centerX, centerZ, number + 1, true, visited, rejected));
                                 } catch (RuntimeException ex) { searchError(player, ex); }
                              };
                              if (warmed) travel.run();
                              else beginTeleportDelay(player, travel);
                              return;
                           }
                           retry.run();
                        });
                     } catch (RuntimeException ex) { searchError(player, ex); }
                  });
               } catch (RuntimeException ex) { searchError(player, ex); }
            });
      } catch (RuntimeException ex) { searchError(player, ex); }
   }

   private void resume(Player player, Runnable action) {
      Runnable retire = () -> finishSearch(player);
      if (player.getScheduler().run(module.getPlugin(), task -> {
         if (module.getSearchService() == this && player.isOnline() && searching.get(player.getUniqueId()) == player) {
            try { action.run(); }
            catch (RuntimeException ex) {
               retire.run();
               module.getPlugin().getLogger().log(java.util.logging.Level.WARNING, "RTP callback failed", ex);
            }
         }
         else retire.run();
      }, retire) == null) retire.run();
   }

   private void searchError(Player player, Throwable error) {
      module.getPlugin().getLogger().log(java.util.logging.Level.WARNING, "RTP search failed", error);
      resume(player, () -> {
         finishSearch(player);
         message(player, "travel-error", "RTP could not load the destination. Please try again.");
      });
   }

   private void report(Player player, World world, Map<String,Integer> rejected) {
      String summary = "RTP checks " + rejected + ", generation=" + module.getConfig().isAllowChunkGeneration();
      module.getPlugin().getLogger().warning(world.getName() + " " + summary);
      player.sendMessage(summary);
      if (!module.getConfig().isAllowChunkGeneration() && rejected.containsKey("chunk unavailable"))
         module.getPlugin().getLogger().warning("RTP: pregenerate the search area or enable settings.allow-chunk-generation in rtp/config.yml");
   }

   private static Location reject(Map<String,Integer> counts, String reason) {
      if (counts != null) counts.merge(reason, 1, Integer::sum);
      return null;
   }

   private Location findSafeLocation(World world, int x, int z) {
      Location at = terrain(world, x, z, null, module.getConfig().getBlockedBlocks(), module.getConfig().getBlockedBiomes());
      return at != null && LandAccess.allows(null, at, LandAccess.Action.RANDOM) ? at : null;
   }

   private Location terrain(World world, int x, int z, Map<String,Integer> counts, Set<Material> blocks, Set<Biome> biomes) {
      int y = world.getHighestBlockYAt(x, z, org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
      if (y < world.getMinHeight() || y + 2 >= world.getMaxHeight()) return reject(counts, "height");
      Location at = new Location(world, x + .5, y + 1, z + .5);
      if (!world.getWorldBorder().isInside(at)) return reject(counts, "border");
      Block ground = world.getBlockAt(x, y, z);
      if (!ground.getType().isSolid() || ground.isLiquid() || blocks.contains(ground.getType())
         || SafeTravel.dangerous(ground.getType().name()) || ground.getBoundingBox().getMaxY() > y + 1.001)
         return reject(counts, "floor");
      if (!clear(world.getBlockAt(x,y+1,z), blocks) || !clear(world.getBlockAt(x,y+2,z), blocks)) return reject(counts, "headroom");
      if (biomes.contains(world.getBiome(x,y+1,z))) return reject(counts, "biome");
      return at;
   }

   private boolean clear(Block block, Set<Material> blocks) {
      if (blocks.contains(block.getType())) return false;
      return block.getType().isAir() || switch (block.getType()) {
         case SHORT_GRASS, TALL_GRASS, FERN, LARGE_FERN -> block.isPassable() && !block.isLiquid();
         default -> false;
      };
   }

   public void finishSearch(Player player) {
      searching.computeIfPresent(player.getUniqueId(), (id, current) -> current == player ? null : current);
      loads.cancel(player);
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

   private void beginTeleportDelay(Player player, Runnable travel) {
      int delaySeconds = this.module.getConfig().getDelaySeconds();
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
                     clearDelay(player);
                     travel.run();
                  } else {
                     player.sendMessage(this.module.getConfig().getMessage("delay-started", Map.of("%time%", String.valueOf(remaining[0]))));
                  }
               }
            }
         }, 20L, 20L);
         if (task == null) {
            delayOrigins.remove(player.getUniqueId());
            finishSearch(player);
         } else activeDelays.put(player.getUniqueId(), task);
      } else {
         travel.run();
      }
   }

   public void cancelDelay(Player player, boolean notify) {
      if (clearDelay(player)) {
         finishSearch(player);
         if (notify) player.sendMessage(module.getConfig().getMessage("moved"));
      }
   }

   private boolean clearDelay(Player player) {
      ScheduledTask timer = activeDelays.remove(player.getUniqueId());
      delayOrigins.remove(player.getUniqueId());
      if (timer == null) return false;
      timer.cancel();
      return true;
   }

   static boolean startsCooldown(Outcome outcome) {
      return outcome == Outcome.SUCCESS;
   }

   // All candidates are centred on blocks in one chunk. Validate the entire batch
   // on its owner after warmup, then recheck permissions on the player's scheduler.
   private void recheck(Player player, List<Location> batch, Map<String,Integer> rejected, Runnable retry) {
      Location first = batch.getFirst();
      World world = first.getWorld();
      boolean generate = module.getConfig().isAllowChunkGeneration();
      loads.submit(player, () -> world.getChunkAtAsync(first, generate)).whenComplete((chunk, error) -> {
         if (error != null) { searchError(player, error); return; }
         if (chunk == null) {
            reject(rejected, "final chunk unavailable");
            resume(player, retry);
            return;
         }
         Runnable validate = () -> {
            try {
               if (!chunk.isLoaded()) {
                  reject(rejected, "final chunk unloaded");
                  resume(player, retry);
                  return;
               }
               var valid = new java.util.ArrayList<Location>();
               var blocks = module.getConfig().getBlockedBlocks();
               var biomes = module.getConfig().getBlockedBiomes();
               for (Location prior : batch) {
                  int x = prior.getBlockX(), z = prior.getBlockZ();
                  if ((x >> 4) != chunk.getX() || (z >> 4) != chunk.getZ()) continue;
                  Location at = terrain(world, x, z, rejected, blocks, biomes);
                  if (at == null) continue;
                  if (at.getY() != prior.getY()) { reject(rejected, "floor changed"); continue; }
                  var border = world.getWorldBorder();
                  if (!border.isInside(at.clone().add(-.3,0,-.3)) || !border.isInside(at.clone().add(.3,0,.3))) {
                     reject(rejected, "final border");
                     continue;
                  }
                  valid.add(at);
               }
               resume(player, () -> {
                  if (!LandAccess.active(player) || module.getCombatService().isInCombat(player.getUniqueId())) {
                     finishSearch(player);
                     message(player, "unavailable", "You cannot use RTP in your current state.");
                     return;
                  }
                  var safe = firstAllowed(valid, at -> {
                     String reason = LandAccess.denial(player, at, LandAccess.Action.RANDOM);
                     if (reason != null) reject(rejected, "final " + reason);
                     return reason == null;
                  });
                  if (safe == null) retry.run();
                  else {
                     try { doTeleport(player, safe); }
                     catch (RuntimeException ex) { searchError(player, ex); }
                  }
               });
            } catch (RuntimeException ex) { searchError(player, ex); }
         };
         try {
            if (Bukkit.isOwnedByCurrentRegion(first)) validate.run();
            else Bukkit.getRegionScheduler().execute(module.getPlugin(), first, validate);
         } catch (RuntimeException ex) { searchError(player, ex); }
      });
   }

   static <T> T firstAllowed(List<T> candidates, java.util.function.Predicate<T> allowed) {
      for (T candidate : candidates) if (allowed.test(candidate)) return candidate;
      return null;
   }

   private void doTeleport(Player player, Location destination) {
      player.teleportAsync(destination).whenComplete((ok, error) -> {
         if (error != null) { searchError(player, error); return; }
         Outcome outcome = Boolean.TRUE.equals(ok) ? Outcome.SUCCESS : Outcome.CANCELLED;
         resume(player, () -> {
            finishSearch(player);
            if (startsCooldown(outcome)) {
               player.sendMessage(module.getConfig().getMessage("success"));
               long cooldownMs = module.getConfig().getCooldownSeconds() * 1000L;
               module.getStorage().setNextAvailable(player.getUniqueId(), System.currentTimeMillis() + cooldownMs);
            } else if (outcome == Outcome.CANCELLED) {
               message(player, "travel-cancelled", "The server cancelled your teleport. No cooldown was applied.");
            } else {
               message(player, "travel-error", "RTP could not complete the teleport. Please try again.");
            }
         });
      });
   }

   private boolean moved(Location a, Location b) {
      return !a.getWorld().equals(b.getWorld()) ? true : a.distanceSquared(b) > 1.0;
   }
}
