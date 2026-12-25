package me.better.darkcore.combat.listener;

import me.better.darkcore.combat.CombatModule;
import me.better.darkcore.hooks.WorldGuardHook;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

public class CombatKnockbackListener implements Listener {
   private final CombatModule module;

   public CombatKnockbackListener(CombatModule module) {
      this.module = module;
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageByEntityEvent event) {
      if (this.module.getConfig().isSafezoneEnabled() && WorldGuardHook.isPresent()) {
         if (event.getEntity() instanceof Player player) {
            if (this.module.getTagService().isInCombat(player.getUniqueId()) || this.isPvpDamager(event)) {
               if (this.module.getConfig().getSafezoneWorlds().contains(player.getWorld().getName().toLowerCase())) {
                  player.getScheduler().run(this.module.getPlugin(), task -> this.clampIfNeeded(player), null);
               }
            }
         }
      }
   }

   private boolean isPvpDamager(EntityDamageByEntityEvent event) {
      return event.getDamager() instanceof Player || event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player;
   }

   private void clampIfNeeded(Player player) {
      if (player.isOnline()) {
         Vector velocity = player.getVelocity();
         Vector horizontal = velocity.clone().setY(0);
         if (horizontal.lengthSquared() != 0.0) {
            Location origin = player.getLocation();
            if (!WorldGuardHook.isPvpDenied(origin)) {
               int rayBlocks = this.module.getConfig().getKnockbackRayBlocks();
               Vector direction = horizontal.clone().normalize();
               double transitionDistance = -1.0;

               for (int step = 1; step <= rayBlocks; step++) {
                  Location point = origin.clone().add(direction.clone().multiply(step));
                  if (WorldGuardHook.isPvpDenied(point)) {
                     transitionDistance = step;
                     break;
                  }
               }

               if (!(transitionDistance < 0.0)) {
                  double safeDistance = Math.max(0.0, transitionDistance - this.module.getConfig().getKnockbackBorderMargin());
                  double horizontalLength = horizontal.length();
                  if (!(safeDistance >= horizontalLength)) {
                     double scale = horizontalLength <= 0.0 ? 0.0 : safeDistance / horizontalLength;
                     Vector clamped = horizontal.clone().multiply(scale).setY(velocity.getY());
                     player.setVelocity(clamped);
                  }
               }
            }
         }
      }
   }
}
