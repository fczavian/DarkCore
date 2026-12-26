package me.better.darkcore.gems;

import me.better.darkcore.protection.LandAccess;

import java.util.Map;
import me.better.darkcore.combat.CombatModule;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Vector;

final class PuffGemListener implements Listener {
   private final GemsModule module;

   PuffGemListener(GemsModule module) {
      this.module = module;
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onUse(PlayerInteractEvent event) {
      if (event.getHand() != EquipmentSlot.HAND) {
         return;
      }
      Action action = event.getAction();
      if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
         return;
      }
      Player player = event.getPlayer();
      if (!this.module.isPuffGem(player.getInventory().getItemInMainHand())) {
         return;
      }
      if (event.useItemInHand() == org.bukkit.event.Event.Result.DENY
         || !LandAccess.allows(player, player.getLocation(), LandAccess.Action.INTERACT) || action == Action.RIGHT_CLICK_BLOCK && (event.isCancelled()
         || !LandAccess.allows(player, event.getClickedBlock().getLocation(), LandAccess.Action.INTERACT))) {
         event.setCancelled(true);
         return;
      }
      // Never let the gem act as a normal item (dyeing signs/sheep etc.).
      event.setCancelled(true);

      if (!player.hasPermission("darkcore.gems.use")) {
         player.sendMessage(this.module.message("no-permission"));
         return;
      }
      if (this.module.blockedInCombat()) {
         CombatModule combat = DarkGuards.module("combat", CombatModule.class);
         if (combat != null && combat.getTagService().isInCombat(player.getUniqueId())) {
            player.sendMessage(this.module.message("in-combat"));
            return;
         }
      }
      long left = this.module.remainingCooldown(player.getUniqueId());
      if (left > 0L) {
         player.sendMessage(this.module.message("cooldown", Map.of("<time>", GemsModule.formatSeconds(left))));
         return;
      }

      this.dash(player);
      this.module.startCooldown(player);
      player.sendMessage(this.module.message("used"));
   }

   private void dash(Player player) {
      // Push along the horizontal look direction plus a strong upward burst, like a mace wind burst.
      Vector look = player.getLocation().getDirection().setY(0.0);
      Vector forward = look.lengthSquared() > 1.0E-4 ? look.normalize().multiply(this.module.forwardPower()) : new Vector();
      Vector velocity = forward.setY(this.module.upwardPower());
      player.setFallDistance(0.0F);
      player.setVelocity(velocity);
      this.module.protectFromFall(player);
      this.module.playDashEffects(player);
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onFall(EntityDamageEvent event) {
      if (event.getCause() == DamageCause.FALL && event.getEntity() instanceof Player player && this.module.consumeFallProtection(player.getUniqueId())) {
         event.setCancelled(true);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.module.forget(event.getPlayer().getUniqueId());
   }
}
