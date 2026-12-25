package me.better.darkcore.combat.service;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag.State;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.combat.CombatConfig;
import me.better.darkcore.hooks.WorldGuardHook;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class SafezoneBarrierService implements Listener {
   private static final int[][] NEIGHBOURS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   private final JavaPlugin plugin;
   private final CombatConfig config;
   private final CombatTagService tags;
   private final Map<UUID, SafezoneBarrierService.View> views = new ConcurrentHashMap<>();
   private volatile boolean running;

   public SafezoneBarrierService(JavaPlugin var1, CombatConfig var2, CombatTagService var3) {
      this.plugin = var1;
      this.config = var2;
      this.tags = var3;
   }

   public void start() {
      this.stop();
      this.running = true;
      this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);

      for (Player var2 : Bukkit.getOnlinePlayers()) {
         if (this.tags.isInCombat(var2.getUniqueId())) {
            this.watch(var2);
         }
      }
   }

   public void stop() {
      this.running = false;
      HandlerList.unregisterAll(this);

      for (SafezoneBarrierService.View var2 : new ArrayList<>(this.views.values())) {
         if (var2.task != null) {
            var2.task.cancel();
         }

         if (this.plugin.isEnabled()) {
            var2.player.getScheduler().run(this.plugin, var2x -> this.clear(var2), null);
         }
      }

      this.views.clear();
   }

   public void handleQuit(UUID var1) {
      SafezoneBarrierService.View var2 = this.views.remove(var1);
      if (var2 != null && var2.task != null) {
         var2.task.cancel();
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent var1) {
      this.handleQuit(var1.getPlayer().getUniqueId());
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDeath(PlayerDeathEvent var1) {
      SafezoneBarrierService.View var2 = this.views.remove(var1.getEntity().getUniqueId());
      if (var2 != null) {
         if (var2.task != null) {
            var2.task.cancel();
         }

         this.clear(var2);
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageByEntityEvent var1) {
      if (var1.getEntity() instanceof Player var2 && this.tags.isInCombat(var2.getUniqueId())) {
         this.watch(var2);
      }

      Object var4 = var1.getDamager();
      if (var4 instanceof Projectile var5) {
         var4 = var5.getShooter();
      }

      if (var4 instanceof Player var6 && this.tags.isInCombat(var6.getUniqueId())) {
         this.watch(var6);
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onMove(PlayerMoveEvent var1) {
      Player var2 = var1.getPlayer();
      if (this.tags.isInCombat(var2.getUniqueId())) {
         this.watch(var2);
         if (var1.isCancelled()) {
            this.showNow(var2);
         }
      }
   }

   public void watch(Player var1) {
      if (this.running && this.config.isSafezoneEnabled()) {
         UUID var2 = var1.getUniqueId();
         if (!this.views.containsKey(var2)) {
            SafezoneBarrierService.View var3 = new SafezoneBarrierService.View(var1);
            if (this.views.putIfAbsent(var2, var3) == null) {
               var3.task = var1.getScheduler().runAtFixedRate(this.plugin, var4 -> {
                  if (this.running && var1.isOnline() && !var1.isDead() && this.tags.isInCombat(var2)) {
                     this.update(var3, false);
                  } else {
                     var4.cancel();
                     this.views.remove(var2, var3);
                     this.clear(var3);
                  }
               }, () -> this.views.remove(var2, var3), 1L, 5L);
               if (var3.task == null) {
                  this.views.remove(var2, var3);
               }
            }
         }
      }
   }

   public void showNow(Player var1) {
      this.watch(var1);
      SafezoneBarrierService.View var2 = this.views.get(var1.getUniqueId());
      if (var2 != null) {
         this.update(var2, true);
      }
   }

   private void update(SafezoneBarrierService.View var1, boolean var2) {
      Player var3 = var1.player;
      World var4 = var3.getWorld();
      Location var5 = var3.getLocation();
      if (this.config.isSafezoneEnabled() && this.config.getSafezoneWorlds().contains(var4.getName().toLowerCase(Locale.ROOT)) && WorldGuardHook.isPresent()) {
         if (var1.world != null && !var1.world.equals(var4)) {
            var1.cells = Set.of();
            var1.last = null;
         }

         var1.world = var4;
         SafezoneBarrierService.Cell var6 = new SafezoneBarrierService.Cell(var5.getBlockX(), var5.getBlockY(), var5.getBlockZ());
         long var7 = System.nanoTime();
         if (!var2 && var6.equals(var1.last)) {
            if (var7 >= var1.resend) {
               this.paint(var3, var4, var1.cells);
               var1.resend = var7 + 1000000000L;
            }
         } else {
            var1.last = var6;
            Set var9 = !WorldGuardHook.isPvpDenied(var5) && this.nearSafeRegion(var4, var6, this.config.getBarrierDetectionRadius())
               ? plan(
                  var6.x(),
                  var6.y(),
                  var6.z(),
                  this.config.getBarrierDetectionRadius(),
                  this.config.getBarrierHeight(),
                  this.config.getMaxBarrierBlocksPerPlayer(),
                  (var1x, var2x, var3x) -> var2x >= var4.getMinHeight()
                     && var2x < var4.getMaxHeight()
                     && WorldGuardHook.isPvpDenied(new Location(var4, var1x, var2x, var3x))
               )
               : Set.of();
            HashSet var10 = new HashSet<>(var1.cells);
            var10.removeAll(var9);
            HashSet var11 = new HashSet(var9);
            var11.removeAll(var1.cells);
            var1.cells = var9;
            this.restore(var1, var4, var10);
            this.paint(var3, var4, (Set<SafezoneBarrierService.Cell>)(var2 ? var9 : var11));
            var1.resend = var7 + 1000000000L;
         }
      } else {
         this.clear(var1);
      }
   }

   private boolean nearSafeRegion(World var1, SafezoneBarrierService.Cell var2, int var3) {
      RegionManager var4 = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(var1));
      if (var4 == null) {
         return false;
      } else {
         int var5 = Math.max(1, Math.min(8, var3));

         for (ProtectedRegion var7 : var4.getRegions().values()) {
            ProtectedRegion var8 = var7;
            State var9 = (State)var7.getFlag(Flags.PVP);

            for (int var10 = 0; var9 == null && var8.getParent() != null && var10 < 64; var10++) {
               var8 = var8.getParent();
               var9 = (State)var8.getFlag(Flags.PVP);
            }

            if (var9 == State.DENY) {
               BlockVector3 var12 = var7.getMinimumPoint();
               BlockVector3 var11 = var7.getMaximumPoint();
               if (var2.y() >= var12.y()
                  && var2.y() <= var11.y()
                  && (long)var2.x() + var5 >= var12.x()
                  && (long)var2.x() - var5 <= var11.x()
                  && (long)var2.z() + var5 >= var12.z()
                  && (long)var2.z() - var5 <= var11.z()) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public static Set<SafezoneBarrierService.Cell> plan(int var0, int var1, int var2, int var3, int var4, int var5, SafezoneBarrierService.SafeCell var6) {
      int var7 = Math.max(1, Math.min(8, var3));
      int var8 = Math.max(1, Math.min(6, var4));
      int var9 = Math.max(1, Math.min(256, var5));
      HashMap<SafezoneBarrierService.Cell, Boolean> var10 = new HashMap<>();
      SafezoneBarrierService.SafeCell var11 = (var2x, var3x, var4x) -> var10.computeIfAbsent(
         new SafezoneBarrierService.Cell(var2x, var3x, var4x), var4xx -> var6.test(var2x, var3x, var4x)
      );
      ArrayList<SafezoneBarrierService.Cell> var12 = new ArrayList<>();

      for (int var13 = var0 - var7; var13 <= var0 + var7; var13++) {
         for (int var14 = var2 - var7; var14 <= var2 + var7; var14++) {
            if (var11.test(var13, var1, var14)) {
               for (int[] var18 : NEIGHBOURS) {
                  if (!var11.test(var13 + var18[0], var1, var14 + var18[1])) {
                     var12.add(new SafezoneBarrierService.Cell(var13, var1, var14));
                     break;
                  }
               }
            }
         }
      }

      var12.sort(
         Comparator.<SafezoneBarrierService.Cell>comparingLong(
               var2x -> (long)(var2x.x() - var0) * (var2x.x() - var0) + (long)(var2x.z() - var2) * (var2x.z() - var2)
            )
            .thenComparingInt(SafezoneBarrierService.Cell::x)
            .thenComparingInt(SafezoneBarrierService.Cell::z)
      );
      LinkedHashSet<SafezoneBarrierService.Cell> var19 = new LinkedHashSet<>();

      for (SafezoneBarrierService.Cell var21 : var12) {
         for (int var22 = 0; var22 < var8; var22++) {
            if (var11.test(var21.x(), var1 + var22, var21.z())) {
               var19.add(new SafezoneBarrierService.Cell(var21.x(), var1 + var22, var21.z()));
               if (var19.size() >= var9) {
                  return Set.copyOf(var19);
               }
            }
         }
      }

      return Set.copyOf(var19);
   }

   private void paint(Player var1, World var2, Set<SafezoneBarrierService.Cell> var3) {
      if (!var3.isEmpty() && var1.getWorld().equals(var2)) {
         BlockData var4 = this.config.getBarrierMaterial().createBlockData();

         for (SafezoneBarrierService.Cell var6 : var3) {
            var1.sendBlockChange(new Location(var2, var6.x(), var6.y(), var6.z()), var4);
         }
      }
   }

   private void clear(SafezoneBarrierService.View var1) {
      World var2 = var1.world;
      Set<SafezoneBarrierService.Cell> var3 = var1.cells;
      var1.cells = Set.of();
      var1.last = null;
      if (var2 != null && !var3.isEmpty() && var1.player.getWorld().equals(var2)) {
         this.restore(var1, var2, var3);
      }
   }

   private void restore(SafezoneBarrierService.View var1, World var2, Set<SafezoneBarrierService.Cell> var3) {
      HashMap<Long, List<SafezoneBarrierService.Cell>> var4 = new HashMap<>();

      for (SafezoneBarrierService.Cell var6 : var3) {
         int var7 = var6.x() >> 4;
         int var8 = var6.z() >> 4;
         long var9 = (long)var7 << 32 ^ var8 & 4294967295L;
         var4.computeIfAbsent(var9, var0 -> new ArrayList<>()).add(var6);
      }

      for (Entry<Long, List<SafezoneBarrierService.Cell>> var12 : var4.entrySet()) {
         int var13 = (int)((Long)var12.getKey() >> 32);
         int var14 = (int)((Long)var12.getKey()).longValue();
         if (var2.isChunkLoaded(var13, var14) && this.plugin.isEnabled()) {
            Bukkit.getRegionScheduler().execute(this.plugin, var2, var13, var14, () -> {
               if (var2.isChunkLoaded(var13, var14)) {
                  HashMap<SafezoneBarrierService.Cell, BlockData> var6x = new HashMap<>();

                  for (SafezoneBarrierService.Cell var8x : var12.getValue()) {
                     var6x.put(var8x, var2.getBlockAt(var8x.x(), var8x.y(), var8x.z()).getBlockData());
                  }

                  if (this.plugin.isEnabled()) {
                     var1.player.getScheduler().run(this.plugin, var4xx -> {
                        if (var1.player.isOnline() && var1.player.getWorld().equals(var2)) {
                           SafezoneBarrierService.View var5x = this.views.get(var1.player.getUniqueId());

                           for (Entry<SafezoneBarrierService.Cell, BlockData> var7x : var6x.entrySet()) {
                              if (var5x == null || var5x.world != var2 || !var5x.cells.contains(var7x.getKey())) {
                                 SafezoneBarrierService.Cell var8xx = (SafezoneBarrierService.Cell)var7x.getKey();
                                 var1.player.sendBlockChange(new Location(var2, var8xx.x(), var8xx.y(), var8xx.z()), (BlockData)var7x.getValue());
                              }
                           }
                        }
                     }, null);
                  }
               }
            });
         }
      }
   }

   public static Location safeGround(Location var0) {
      World var1 = var0.getWorld();
      if (var1 != null && Bukkit.isOwnedByCurrentRegion(var0) && var1.isChunkLoaded(var0.getBlockX() >> 4, var0.getBlockZ() >> 4)) {
         for (int var2 = -2; var2 <= 2; var2++) {
            Location var3 = var0.clone().add(0.0, var2, 0.0);
            if (var3.getBlockY() > var1.getMinHeight()
               && var3.getBlockY() + 1 < var1.getMaxHeight()
               && var3.getBlock().isPassable()
               && var3.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()
               && var3.clone().add(0.0, -1.0, 0.0).getBlock().getType().isSolid()) {
               return var3;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public record Cell(int x, int y, int z) {
   }

   @FunctionalInterface
   public interface SafeCell {
      boolean test(int var1, int var2, int var3);
   }

   private static final class View {
      final Player player;
      volatile ScheduledTask task;
      volatile World world;
      volatile Set<SafezoneBarrierService.Cell> cells = Set.of();
      SafezoneBarrierService.Cell last;
      long resend;

      View(Player var1) {
         this.player = var1;
      }
   }
}
