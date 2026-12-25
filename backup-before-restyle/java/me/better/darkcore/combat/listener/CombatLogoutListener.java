package me.better.darkcore.combat.listener;

import java.util.HashMap;
import java.util.Map;
import me.better.darkcore.combat.CombatModule;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class CombatLogoutListener implements Listener {
   private final CombatModule module;

   public CombatLogoutListener(CombatModule module) {
      this.module = module;
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDeath(PlayerDeathEvent event) {
      this.module.getTagService().untag(event.getEntity().getUniqueId());
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onRespawn(PlayerRespawnEvent event) {
      this.module.getTagService().untag(event.getPlayer().getUniqueId());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      DarkGuards.onLeave(this.module, event);
      Player player = event.getPlayer();
      this.handleDisconnect(player);
      this.module.getTagService().untag(player.getUniqueId());
      this.module.getSafezoneBarrierService().handleQuit(player.getUniqueId());
      this.module.getEnderpearlCooldownService().remove(player.getUniqueId());
   }

   @EventHandler
   public void onKick(PlayerKickEvent event) {
      if (!DarkGuards.onKick(this.module, event)) {
         Player player = event.getPlayer();
         if (this.module.getTagService().isInCombat(player.getUniqueId())) {
            if (this.module.getConfig().isExemptAdminKick()) {
               this.module.getTagService().untag(player.getUniqueId());
            } else {
               this.handleDisconnect(player);
            }
         }
      }
   }

   private void handleDisconnect(Player player) {
      if (this.module.getTagService().isInCombat(player.getUniqueId())) {
         this.module.getTagService().untag(player.getUniqueId());
         if (this.module.getConfig().isLogoutPenaltyEnabled()) {
            if (this.module.getConfig().isLogoutBroadcast()) {
               Map<String, String> placeholders = new HashMap<>();
               placeholders.put("%player%", player.getName());
               Bukkit.broadcastMessage(this.module.getConfig().getMessage("combat_logout_broadcast", placeholders));
            }

            player.closeInventory();
            PlayerInventory inventory = player.getInventory();
            if (this.module.getConfig().isLogoutDropInventory()) {
               for (int slot = 0; slot < 36; slot++) {
                  ItemStack item = inventory.getItem(slot);
                  if (item != null && item.getType() != Material.AIR) {
                     DarkGuards.drop(player.getWorld(), player.getLocation(), item);
                     inventory.setItem(slot, null);
                  }
               }
            }

            if (this.module.getConfig().isLogoutDropArmor()) {
               for (ItemStack piece : inventory.getArmorContents()) {
                  if (piece != null && piece.getType() != Material.AIR) {
                     DarkGuards.drop(player.getWorld(), player.getLocation(), piece);
                  }
               }

               inventory.setArmorContents(new ItemStack[4]);
            }

            if (this.module.getConfig().isLogoutDropOffhand()) {
               ItemStack offhand = inventory.getItemInOffHand();
               if (offhand != null && offhand.getType() != Material.AIR) {
                  DarkGuards.drop(player.getWorld(), player.getLocation(), offhand);
                  inventory.setItemInOffHand(null);
               }
            }

            if (this.module.getConfig().isLogoutKill()) {
               player.setHealth(0.0);
            }
         }
      }
   }
}
