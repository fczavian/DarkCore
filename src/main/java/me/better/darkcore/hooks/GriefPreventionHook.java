package me.better.darkcore.hooks;

import me.better.darkcore.protection.LandAccess.Action;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Linked only on servers with GriefPrevention enabled. Preserve depth and subdivisions. */
public final class GriefPreventionHook {
   public static final String SPAWNER_PROTECTED = "This spawner is protected.";

   private GriefPreventionHook() {}

   private static Claim claim(Location at) {
      GriefPrevention gp = GriefPrevention.instance;
      return gp.claimsEnabledForWorld(at.getWorld()) ? gp.dataStore.getClaimAt(at, false, null) : null;
   }

   private static boolean buildTrust(Claim current, Player player) {
      try {
         return current.checkPermission(player, ClaimPermission.Build, null) == null;
      } catch (NoSuchMethodError | NoClassDefFoundError legacy) {
         // Older GP versions expose only the material-based check.
         return current.allowBuild(player, Material.SPAWNER) == null;
      }
   }

   public static String spawnerDenial(Player player, Location target) {
      Claim current = claim(target);
      var owner = current == null ? null : current.getOwnerID();
      var actor = player.getUniqueId();
      // Ask GP about this subdivision on every use, including after a pending transfer.
      boolean buildTrusted = owner != null && !owner.equals(actor)
         && buildTrust(current, player);
      if (me.better.darkcore.protection.LandAccess.spawnerPolicy(current != null, owner, actor, buildTrusted)) return null;
      return SPAWNER_PROTECTED;
   }

   public static boolean clearForPaste(org.bukkit.World world, me.better.darkcore.protection.PasteArea area) {
      for (Claim claim : GriefPrevention.instance.dataStore.getClaims()) {
         Location min = claim.getLesserBoundaryCorner();
         if (!world.equals(min.getWorld())) continue;
         Location max = claim.getGreaterBoundaryCorner();
         if (area.intersects(min.getBlockX(), min.getBlockZ(), max.getBlockX(), max.getBlockZ())) return false;
      }
      return true;
   }

   public static String identity(Location at) {
      Claim current = claim(at);
      return current == null ? "wild" : "claim/" + current.getID() + "/" + current.getOwnerID();
   }

   public static String describe(Location at) {
      if (!GriefPrevention.instance.claimsEnabledForWorld(at.getWorld())) return "GP claims disabled in this world";
      Claim found = claim(at);
      return found == null ? "GP wilderness" : "GP claim " + found.getID() + ", owner UUID: " + found.getOwnerID();
   }

   public static boolean sameClaim(Location from, Location to) {
      return claim(from) == claim(to);
   }

   public static boolean allows(Player player, Location at, Action action) {
      GriefPrevention gp = GriefPrevention.instance;
      if (action == Action.PLACE) return gp.allowBuild(player, at, at.getBlock().getType()) == null;
      if (action == Action.BREAK) return gp.allowBreak(player, at.getBlock(), at) == null;
      Claim claim = claim(at);
      if (claim == null) return true;
      return switch (action) {
         case STORAGE -> claim.allowContainers(player) == null;
         case INTERACT -> claim.allowAccess(player) == null;
         // GP does not prohibit walking into a claim. Never match or auto-grow on private land.
         case ENTER, PRODUCE -> true;
         default -> false;
      };
   }
}
