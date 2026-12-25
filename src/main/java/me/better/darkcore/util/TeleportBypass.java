package me.better.darkcore.util;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class TeleportBypass {
   public static final String ADMIN_TELEPORT_KEY = "darkcore_admin_teleport";
   private static final ConcurrentMap<UUID, Location> destinations = new ConcurrentHashMap<>();

   private TeleportBypass() {
   }

   public static boolean isStaff(Player player) {
      return player != null && (player.isOp() || player.hasPermission("darkcore.teleport.bypass"));
   }

   /** Skips the teleport warmup only with an explicit permission (default false, so ops wait too). */
   public static boolean skipsWarmup(Player player) {
      return player != null && player.hasPermission("darkcore.teleport.bypass");
   }

   public static boolean isAdminTeleport(Player player, Location destination) {
      return destination != null && destination.equals(destinations.get(player.getUniqueId()));
   }

   public static void adminTeleport(JavaPlugin plugin, Player player, Player destination) {
      FoliaTasks.entity(plugin, destination, () -> adminTeleport(plugin, player, destination.getLocation()));
   }

   public static void adminTeleport(JavaPlugin plugin, Player player, Location destination) {
      Location target = destination.clone();
      FoliaTasks.entity(
         plugin,
         player,
         () -> {
            UUID id = player.getUniqueId();
            destinations.put(id, target);

            try {
               player.teleportAsync(target)
                  .whenComplete((ok, error) -> destinations.computeIfPresent(id, (key, current) -> (Location)(current == target ? null : current)));
            } catch (RuntimeException var4) {
               destinations.computeIfPresent(id, (key, current) -> (Location)(current == target ? null : current));
               throw var4;
            }
         }
      );
   }
}
