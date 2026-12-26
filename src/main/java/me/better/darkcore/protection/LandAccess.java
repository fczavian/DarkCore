package me.better.darkcore.protection;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.hooks.GriefPreventionHook;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Always resolve the target and the live providers. No cached grants or inherited bypasses. */
public final class LandAccess {
   public enum Action { STORAGE, PLACE, BREAK, INTERACT, ENTER, RANDOM, MATCH, GROW, PRODUCE }
   private static volatile boolean requireClaims, requireRegions, sawClaims, sawRegions;
   private static final AtomicLong nextWarning = new AtomicLong();

   private LandAccess() {}

   static void configure(ProtectionModule module) {
      requireClaims = module.yaml().getBoolean("access.require-griefprevention", true);
      requireRegions = module.yaml().getBoolean("access.require-worldguard", false);
      providersReady();
   }

   public static boolean providersReady() {
      Plugin gp = Bukkit.getPluginManager().getPlugin("GriefPrevention");
      Plugin wg = Bukkit.getPluginManager().getPlugin("WorldGuard");
      if (gp != null) sawClaims = true;
      if (wg != null) sawRegions = true;
      if ((requireClaims || sawClaims) && (gp == null || !gp.isEnabled())) return unavailable("GriefPrevention", null);
      if ((requireRegions || sawRegions) && (wg == null || !wg.isEnabled())) return unavailable("WorldGuard", null);
      return true;
   }

   static boolean unavailable(String provider, Throwable failure) {
      long now = System.currentTimeMillis(), next = nextWarning.get();
      if (now >= next && nextWarning.compareAndSet(next, now + 30000L)) {
         Bukkit.getLogger().log(Level.WARNING, "[DarkCore] Denied protected action: " + provider + " unavailable", failure);
      }
      return false;
   }

   public static boolean active(Player player) {
      EssentialsModule essentials = DarkGuards.module("essentials", EssentialsModule.class);
      return player.isOnline() && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR
         && essentials != null && !essentials.isJailed(player.getUniqueId());
   }

   public static boolean near(Player player, Location target) {
      return target != null && player.getWorld().equals(target.getWorld())
         && player.getLocation().distanceSquared(target) <= 64
         && Bukkit.isOwnedByCurrentRegion(target) && target.isChunkLoaded();
   }

   public static boolean spawnerPolicy(boolean claimed, UUID claimOwner, UUID actor, boolean buildTrusted) {
      return actor != null && (!claimed || (claimOwner != null && (actor.equals(claimOwner) || buildTrusted)));
   }

   public static boolean spawner(Player player, Location target, Action action) {
      return spawnerDenial(player, target, action) == null;
   }

   public static String spawnerDenial(Player player, Location target, Action action) {
      if (!near(player, target)) return "spawner out of reach or region unavailable";
      if (!active(player)) return "player state or jail restriction";
      if (!providersReady() || !sawClaims) return "claim protection unavailable";
      try {
         String trust = GriefPreventionHook.spawnerDenial(player, target);
         if (trust != null) return trust;
         // GP Build includes Container. Check independent region restrictions separately.
         if (sawRegions && !WorldGuardHook.allows(player, target, Action.STORAGE))
            return "WorldGuard chest access or interaction denied";
         if (action != Action.STORAGE) {
            String reason = denial(player, target, action);
            if (reason != null) return reason + " denied " + action;
         }
         return null;
      } catch (RuntimeException | LinkageError failure) {
         unavailable("spawner claim lookup", failure);
         return "protection lookup failed (" + failure.getClass().getSimpleName() + ")";
      }
   }

   public static boolean allows(Player player, Location target, Action action) {
      return denial(player, target, action) == null;
   }

   /** Null means all enabled providers allowed this action. */
   public static String denial(Player player, Location target, Action action) {
      if (target == null || target.getWorld() == null || !providersReady()) return "protection unavailable";
      if (player == null) {
         if (action != Action.GROW && action != Action.PRODUCE && action != Action.RANDOM) return "missing player";
      } else if (!active(player)) return "player state";
      try {
         if (sawClaims && !GriefPreventionHook.allows(player, target, action)) return "GriefPrevention";
         return sawRegions && !WorldGuardHook.allows(player, target, action) ? "WorldGuard" : null;
      } catch (RuntimeException | LinkageError ex) {
         unavailable("land permission query", ex);
         return "provider error";
      }
   }

   /** Never use a failed lookup as a valid wilderness snapshot. */
   public static String claimIdentity(Location at) {
      if (at == null || at.getWorld() == null || !providersReady()) return null;
      try {
         return sawClaims ? GriefPreventionHook.identity(at) : "no-provider";
      } catch (RuntimeException | LinkageError failure) {
         unavailable("claim identity", failure);
         return null;
      }
   }

   public static boolean clearForPaste(org.bukkit.World world, PasteArea area) {
      try {
         return providersReady() && Bukkit.getWorld(world.getUID()) == world
            && area.y() >= world.getMinHeight() && area.maxY() < world.getMaxHeight()
            && (!sawClaims || GriefPreventionHook.clearForPaste(world, area))
            && (!sawRegions || WorldGuardHook.clearForPaste(world, area));
      } catch (RuntimeException | LinkageError failure) {
         return unavailable("paste bounds", failure);
      }
   }

   public static boolean transfer(Location source, Location destination) {
      if (source == null || destination == null || !source.getWorld().equals(destination.getWorld()) || !providersReady()) return false;
      try {
         return (!sawClaims || GriefPreventionHook.sameClaim(source, destination))
            && (!sawRegions || WorldGuardHook.sameRegions(source, destination));
      } catch (RuntimeException | LinkageError ex) {
         return unavailable("automation boundary", ex);
      }
   }
}
