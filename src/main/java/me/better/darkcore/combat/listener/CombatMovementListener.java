package me.better.darkcore.combat.listener;

import me.better.darkcore.combat.CombatModule;
import me.better.darkcore.hooks.WorldGuardHook;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public class CombatMovementListener implements Listener {
   private final CombatModule module;

   public CombatMovementListener(CombatModule module) {
      this.module = module;
   }

   public void onMove(PlayerMoveEvent event) {
      if (this.module.getConfig().isSafezoneEnabled() && WorldGuardHook.isPresent()) {
         Location to = event.getTo();
         Location from = event.getFrom();
         if (to != null && (to.getBlockX() != from.getBlockX() || to.getBlockY() != from.getBlockY() || to.getBlockZ() != from.getBlockZ())) {
            Player player = event.getPlayer();
            if (this.module.getTagService().isInCombat(player.getUniqueId())) {
               String worldNameLower = player.getWorld().getName().toLowerCase();
               if (this.module.getConfig().getSafezoneWorlds().contains(worldNameLower)) {
                  boolean fromDenied = WorldGuardHook.isPvpDenied(from);
                  boolean toDenied = WorldGuardHook.isPvpDenied(to);
                  if (toDenied && !fromDenied) {
                     event.setCancelled(true);
                     Vector pushBack = from.toVector().subtract(to.toVector()).normalize().multiply(this.module.getConfig().getPushBackForce()).setY(0.2);
                     player.setVelocity(pushBack);
                     player.sendMessage(this.module.getConfig().getMessage("combat_no_safezone_entry"));
                     Sound sound = this.module.getConfig().getSound("combat_no_safezone_entry");
                     if (sound != null) {
                        player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
                     }

                     if (this.module.getConfig().isBlindnessOnTouch()) {
                        int durationTicks = (int)(this.module.getConfig().getBlindnessDurationSeconds() * 20L);
                        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, durationTicks, 0, false, true));
                     }
                  }
               }
            }
         }
      }
   }
}
