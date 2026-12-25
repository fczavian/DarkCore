package me.better.darkcore.protection;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event.Result;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

public class WeaponRegionListener implements Listener {
   private final ProtectionModule module;
   private final Map<UUID, Long> windChargeCooldown = Collections.synchronizedMap(new HashMap<>());
   private static final long SPEAR_BLOCK_WINDOW_MS = 600L;
   private static final long SPEAR_MESSAGE_COOLDOWN_MS = 1500L;
   private final Map<UUID, Long> spearBlockedUntil = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Long> spearLastMessage = Collections.synchronizedMap(new HashMap<>());

   public WeaponRegionListener(ProtectionModule module) {
      this.module = module;
   }

   @EventHandler
   public void onMaceHit(EntityDamageByEntityEvent event) {
      if (event.getDamager() instanceof Player player) {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand.getType() == Material.MACE) {
            List<String> regions = this.module.yaml().getStringList("mace-blacklist.region");
            if (WorldGuardHook.isInAnyRegion(player.getLocation(), regions)) {
               event.setCancelled(true);
               player.sendMessage(this.module.message("mace-disabled"));
            }
         }
      }
   }

   @EventHandler
   public void onElytraToggle(EntityToggleGlideEvent event) {
      if (event.isGliding() && event.getEntity() instanceof Player player) {
         List var4 = this.module.yaml().getStringList("elytra-blacklist.region");
         if (WorldGuardHook.isInAnyRegion(player.getLocation(), var4)) {
            event.setCancelled(true);
            player.sendMessage(this.module.message("elytra-disabled"));
         }
      }
   }

   @EventHandler
   public void onWindChargeLaunch(ProjectileLaunchEvent event) {
      if (event.getEntity() instanceof WindCharge windCharge) {
         if (windCharge.getShooter() instanceof Player player) {
            List var16 = this.module.yaml().getStringList("wind-charge-blacklist.region");
            if (WorldGuardHook.isInAnyRegion(player.getLocation(), var16)) {
               event.setCancelled(true);
               player.sendMessage(this.module.message("wind-charge-disabled"));
            } else {
               int cooldownSeconds = this.module.yaml().getInt("wind-charge.cooldown-seconds", 1);
               long now = System.currentTimeMillis();
               Long last = this.windChargeCooldown.get(player.getUniqueId());
               if (last != null) {
                  long elapsed = now - last;
                  long cooldownMs = cooldownSeconds * 1000L;
                  if (elapsed < cooldownMs) {
                     event.setCancelled(true);
                     long remaining = (cooldownMs - elapsed + 999L) / 1000L;
                     player.sendMessage(this.module.message("wind-charge-cooldown").replace("%time%", String.valueOf(remaining)));
                     return;
                  }
               }

               this.windChargeCooldown.put(player.getUniqueId(), now);
               if (cooldownSeconds <= 0) {
                  FoliaTasks.entity(this.module.getPlugin(), player, () -> player.setCooldown(Material.WIND_CHARGE, 0));
               }
            }
         }
      }
   }

   private boolean isSpear(ItemStack item) {
      if (item == null) {
         return false;
      } else {
         for (String name : this.module.yaml().getStringList("spear.materials")) {
            Material material = Material.matchMaterial(name);
            if (material != null && item.getType() == material) {
               return true;
            }
         }

         return false;
      }
   }

   private boolean isSpearBlockedHere(Player player) {
      List<String> regions = this.module.yaml().getStringList("spear-blacklist.region");
      return !regions.isEmpty() && WorldGuardHook.isInAnyRegion(player.getLocation(), regions);
   }

   private boolean inSpearWindow(Player player) {
      Long until = this.spearBlockedUntil.get(player.getUniqueId());
      return until != null && System.currentTimeMillis() <= until;
   }

   private void sendSpearMessage(Player player) {
      long now = System.currentTimeMillis();
      Long last = this.spearLastMessage.get(player.getUniqueId());
      if (last == null || now - last >= 1500L) {
         this.spearLastMessage.put(player.getUniqueId(), now);
         player.sendMessage(this.module.message("spear-disabled"));
      }
   }

   private void blockSpearLunge(Player player) {
      this.spearBlockedUntil.put(player.getUniqueId(), System.currentTimeMillis() + 600L);
      this.stopHorizontalMomentum(player);

      for (long delay = 1L; delay <= 3L; delay++) {
         FoliaTasks.entityLater(this.module.getPlugin(), player, () -> {
            if (player.isOnline() && this.inSpearWindow(player)) {
               this.stopHorizontalMomentum(player);
            }
         }, delay);
      }
   }

   private void stopHorizontalMomentum(Player player) {
      Vector v = player.getVelocity();
      player.setVelocity(new Vector(0.0, Math.min(v.getY(), 0.0), 0.0));
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onSpearUse(PlayerInteractEvent event) {
      if (this.isSpear(event.getItem())) {
         Player player = event.getPlayer();
         if (this.isSpearBlockedHere(player)) {
            event.setCancelled(true);
            event.setUseItemInHand(Result.DENY);
            event.setUseInteractedBlock(Result.DENY);
            this.blockSpearLunge(player);
            this.sendSpearMessage(player);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onSpearSwing(PlayerAnimationEvent event) {
      Player player = event.getPlayer();
      if (this.isSpear(player.getInventory().getItemInMainHand()) && this.isSpearBlockedHere(player)) {
         this.blockSpearLunge(player);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onSpearVelocity(PlayerVelocityEvent event) {
      Player player = event.getPlayer();
      if (this.inSpearWindow(player) && this.isSpear(player.getInventory().getItemInMainHand()) && this.isSpearBlockedHere(player)) {
         event.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST,
      ignoreCancelled = true
   )
   public void onSpearHit(EntityDamageByEntityEvent event) {
      if (event.getDamager() instanceof Player player) {
         if (this.isSpear(player.getInventory().getItemInMainHand()) && this.isSpearBlockedHere(player)) {
            event.setCancelled(true);
            this.blockSpearLunge(player);
            this.sendSpearMessage(player);
         }
      }
   }

   @EventHandler
   public void onSpearQuit(PlayerQuitEvent event) {
      this.spearBlockedUntil.remove(event.getPlayer().getUniqueId());
      this.spearLastMessage.remove(event.getPlayer().getUniqueId());
   }
}
