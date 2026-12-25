package me.better.darkcore.combat.listener;

import me.better.darkcore.combat.CombatModule;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;

public class CombatEnderpearlListener implements Listener {
   private final CombatModule module;

   public CombatEnderpearlListener(CombatModule module) {
      this.module = module;
   }

   @EventHandler
   public void onLaunch(ProjectileLaunchEvent event) {
      if (event.getEntity() instanceof EnderPearl pearl) {
         if (pearl.getShooter() instanceof Player player) {
            if (this.module.getConfig().isEnderpearlCooldownEnabled()) {
               if (!this.module.getConfig().isEnderpearlCooldownInCombatOnly() || this.module.getTagService().isInCombat(player.getUniqueId())) {
                  if (this.module.getConfig().getEnderpearlCooldownWorlds().isEmpty()
                     || this.module.getConfig().getEnderpearlCooldownWorlds().contains(player.getWorld().getName().toLowerCase())) {
                     if (this.module.getEnderpearlCooldownService().isOnCooldown(player.getUniqueId())) {
                        event.setCancelled(true);
                        long remaining = this.module.getEnderpearlCooldownService().getRemainingSeconds(player.getUniqueId());
                        player.sendMessage(
                           ColorUtil.color(this.module.getConfig().getPrefix() + "&fYou must wait &c" + remaining + "s &fto use another Ender Pearl!")
                        );
                     } else {
                        this.module.getEnderpearlCooldownService().trigger(player.getUniqueId(), this.module.getConfig().getEnderpearlCooldownSeconds());
                     }
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onHit(ProjectileHitEvent event) {
      Projectile projectile = event.getEntity();
      if (projectile instanceof EnderPearl) {
         if (this.module.getConfig().isRefreshCombatOnLand()) {
            if (projectile.getShooter() instanceof Player player && this.module.getTagService().isInCombat(player.getUniqueId())) {
               this.module.getTagService().tag(player.getUniqueId(), this.module.getConfig().getCombatDurationSeconds());
            }
         }
      }
   }
}
