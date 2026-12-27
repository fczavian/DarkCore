package me.better.darkcore.essentials.command;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.protection.SafeTravel;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

public final class RestCommand implements TabExecutor, Listener {
   private record Rest(Player player, ArmorStand seat) {}
   private final Map<UUID, Rest> resting = new ConcurrentHashMap<>();
   private final EssentialsModule module;

   public RestCommand(EssentialsModule module) {
      this.module = module;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(module.getMessages().get("player-only"));
         return true;
      }
      if (args.length != 0) return false;
      if (stand(player)) return true;
      Location at = player.getLocation();
      if (!LandAccess.active(player) || player.isInsideVehicle() || player.isSleeping() || player.hasFixedPose()
         || player.isFlying() || !player.isOnGround() || !supported(at)) {
         player.sendMessage(ColorUtil.color("&cStand on safe ground before resting."));
         return true;
      }

      ArmorStand seat = null;
      if (command.getName().equalsIgnoreCase("sit")) {
         seat = at.getWorld().spawn(at.clone().subtract(0, 0.2, 0), ArmorStand.class, stand -> {
            stand.setVisible(false);
            stand.setMarker(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setPersistent(false);
            stand.setSilent(true);
         });
         if (!seat.addPassenger(player)) {
            seat.remove();
            player.sendMessage(ColorUtil.color("&cYou cannot sit here."));
            return true;
         }
      } else {
         player.setPose(Pose.SLEEPING, true);
      }
      Rest rest = new Rest(player, seat);
      resting.put(player.getUniqueId(), rest);
      player.sendMessage(ColorUtil.color("&7Sneak or repeat the command to stand up."));
      player.getScheduler().runAtFixedRate(module.getPlugin(), task -> {
         if (resting.get(player.getUniqueId()) != rest) {
            task.cancel();
         } else if (!supported(at) || rest.seat() != null && player.getVehicle() != rest.seat()) {
            task.cancel();
            stand(player);
         }
      }, null, 10L, 10L);
      return true;
   }

   private static boolean supported(Location at) {
      if (at.getY() <= at.getWorld().getMinHeight() || !Bukkit.isOwnedByCurrentRegion(at) || !at.isChunkLoaded()) return false;
      var floor = at.clone().subtract(0, 0.05, 0).getBlock();
      return floor.getType().isSolid() && !SafeTravel.dangerous(floor.getType().name());
   }

   private boolean stand(Player player) {
      Rest rest = resting.remove(player.getUniqueId());
      if (rest == null) return false;
      if (rest.seat() != null) {
         rest.seat().remove();
      } else if (player.getPose() == Pose.SLEEPING && player.hasFixedPose()) {
         player.setPose(Pose.STANDING, false);
      }
      return true;
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onDismount(EntityDismountEvent event) {
      if (!(event.getEntity() instanceof Player player)) return;
      Rest rest = resting.get(player.getUniqueId());
      if (rest != null && rest.seat() == event.getDismounted() && resting.remove(player.getUniqueId(), rest)) {
         FoliaTasks.entity(module.getPlugin(), rest.seat(), rest.seat()::remove);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onMove(PlayerMoveEvent event) {
      Rest rest = resting.get(event.getPlayer().getUniqueId());
      if (rest != null && rest.seat() == null && event.hasChangedPosition()) stand(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onSneak(PlayerToggleSneakEvent event) {
      if (event.isSneaking()) stand(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onTeleport(PlayerTeleportEvent event) { stand(event.getPlayer()); }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onDamage(EntityDamageEvent event) {
      if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0) stand(player);
   }

   @EventHandler
   public void onDeath(PlayerDeathEvent event) { stand(event.getEntity()); }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) { stand(event.getPlayer()); }

   public void shutdown() {
      for (Rest rest : resting.values()) {
         Player player = rest.player();
         if (Bukkit.isOwnedByCurrentRegion(player)) stand(player);
         else if (module.getPlugin().isEnabled()) FoliaTasks.entity(module.getPlugin(), player, () -> stand(player));
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return List.of();
   }
}
