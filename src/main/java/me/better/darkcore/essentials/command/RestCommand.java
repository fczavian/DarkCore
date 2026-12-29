package me.better.darkcore.essentials.command;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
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
import org.bukkit.entity.Mannequin;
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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class RestCommand implements TabExecutor, Listener {
   private record Rest(Player player, ArmorStand seat, Mannequin sleeper) {}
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
      if (!me.better.darkcore.util.DarkGuards.allowedByDefault(player, "darkcore.essentials." + command.getName())) {
         player.sendMessage("§cYou do not have permission to use this command.");
         return true;
      }
      if (stand(player)) return true;
      Location at = player.getLocation();
      if (!LandAccess.active(player) || player.isInsideVehicle() || player.isSleeping() || player.hasFixedPose()
         || player.isFlying() || !player.isOnGround() || !supported(at)) {
         player.sendMessage(ColorUtil.color("&cStand on safe ground before resting."));
         return true;
      }

      ArmorStand seat = null;
      Mannequin sleeper = null;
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
         if (module.isVanished(player.getUniqueId()) || player.isInvisible() || player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            player.sendMessage(ColorUtil.color("&cBecome visible before lying down."));
            return true;
         }
         // A local player can override a forced pose. A separate skin model renders consistently in third person.
         sleeper = at.getWorld().spawn(at, Mannequin.class, model -> {
            model.setPersistent(false);
            model.setImmovable(true);
            model.setGravity(false);
            model.setCollidable(false);
            model.setInvulnerable(true);
            model.setSilent(true);
            model.setDescription(null);
            model.setProfile(ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
            model.setSkinParts(player.getClientOption(com.destroystokyo.paper.ClientOption.SKIN_PARTS));
            model.setPose(Pose.SLEEPING, true);
         });
         if (!sleeper.isValid() || !maskPlayer(player)) {
            sleeper.remove();
            player.sendMessage(ColorUtil.color("&cYou cannot lie down here."));
            return true;
         }
         player.setPose(Pose.SLEEPING, true);
      }
      Rest rest = new Rest(player, seat, sleeper);
      resting.put(player.getUniqueId(), rest);
      player.sendMessage(ColorUtil.color("&7Sneak or repeat the command to stand up."));
      player.getScheduler().runAtFixedRate(module.getPlugin(), task -> {
         if (resting.get(player.getUniqueId()) != rest) {
            task.cancel();
         } else if (!supported(at) || rest.seat() != null && player.getVehicle() != rest.seat()
            || rest.sleeper() != null && (!rest.sleeper().isValid() || !refreshMask(player))) {
            task.cancel();
            stand(player);
         }
      }, null, 10L, 10L);
      return true;
   }

   // A short effect expires on its own if the plugin stops unexpectedly.
   private static boolean maskPlayer(Player player) {
      return player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 40, 0, false, false, false));
   }

   private static boolean ownMask(PotionEffect effect) {
      return effect != null && !effect.isInfinite() && effect.getDuration() <= 40 && effect.getAmplifier() == 0
         && !effect.hasParticles() && !effect.hasIcon() && !effect.isAmbient();
   }

   private static boolean refreshMask(Player player) {
      PotionEffect effect = player.getPotionEffect(PotionEffectType.INVISIBILITY);
      return ownMask(effect) && (effect.getDuration() > 20 || maskPlayer(player));
   }

   private static boolean supported(Location at) {
      if (at.getY() <= at.getWorld().getMinHeight() || !Bukkit.isOwnedByCurrentRegion(at) || !at.isChunkLoaded()) return false;
      var floor = at.clone().subtract(0, 0.05, 0).getBlock();
      return floor.getType().isSolid() && !SafeTravel.dangerous(floor.getType().name());
   }

   public boolean stand(Player player) {
      Rest rest = resting.remove(player.getUniqueId());
      if (rest == null) return false;
      if (rest.seat() != null) {
         rest.seat().remove();
      } else {
         rest.sleeper().remove();
         if (ownMask(player.getPotionEffect(PotionEffectType.INVISIBILITY))) player.removePotionEffect(PotionEffectType.INVISIBILITY);
         if (player.hasFixedPose()) player.setPose(Pose.STANDING, false);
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
      if (rest != null && rest.sleeper() != null && event.hasChangedPosition()
         && (event.getTo().getWorld() != rest.sleeper().getWorld()
            || event.getTo().distanceSquared(rest.sleeper().getLocation()) > 0.01)) stand(event.getPlayer());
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
