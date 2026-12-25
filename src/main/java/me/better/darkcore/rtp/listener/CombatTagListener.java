package me.better.darkcore.rtp.listener;

import me.better.darkcore.rtp.service.CombatService;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public class CombatTagListener implements Listener {
   private final CombatService combatService;

   public CombatTagListener(CombatService combatService) {
      this.combatService = combatService;
   }

   @EventHandler
   public void onDamage(EntityDamageByEntityEvent event) {
      if (event.getEntity() instanceof Player victim) {
         Player var8 = null;
         if (event.getDamager() instanceof Player direct) {
            var8 = direct;
         } else if (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            var8 = shooter;
         }

         if (var8 != null) {
            this.combatService.tag(victim.getUniqueId());
            this.combatService.tag(var8.getUniqueId());
         }
      }
   }
}
