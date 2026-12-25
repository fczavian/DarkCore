package me.better.darkcore.combat.listener;

import me.better.darkcore.combat.CombatModule;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public class CombatDamageListener implements Listener {
   private final CombatModule module;

   public CombatDamageListener(CombatModule module) {
      this.module = module;
   }

   public void onDamage(EntityDamageByEntityEvent event) {
      if (!event.isCancelled()) {
         if (event.getEntity() instanceof Player victim) {
            Player var8 = null;
            if (event.getDamager() instanceof Player direct) {
               var8 = direct;
            } else if (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
               var8 = shooter;
            }

            if (var8 != null && !var8.equals(victim)) {
               long duration = this.module.getConfig().getCombatDurationSeconds();
               boolean victimWasTagged = this.module.getTagService().isInCombat(victim.getUniqueId());
               boolean attackerWasTagged = this.module.getTagService().isInCombat(var8.getUniqueId());
               this.module.getTagService().tag(victim.getUniqueId(), duration);
               this.module.getTagService().tag(var8.getUniqueId(), duration);
               if (!victimWasTagged) {
                  this.module.getItemRestrictionService().handleCombatStart(victim);
               }

               if (!attackerWasTagged) {
                  this.module.getItemRestrictionService().handleCombatStart(var8);
               }
            }
         }
      }
   }
}
