package me.better.darkcore.combat.listener;

import me.better.darkcore.combat.CombatModule;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.util.TeleportBypass;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

public class CombatTeleportListener implements Listener {
   private final CombatModule module;

   public CombatTeleportListener(CombatModule module) {
      this.module = module;
   }

   @EventHandler
   public void onTeleport(PlayerTeleportEvent event) {
      Player player = event.getPlayer();
      if (this.module.getTagService().isInCombat(player.getUniqueId())) {
         if (event.getCause() != TeleportCause.PLUGIN || !TeleportBypass.isAdminTeleport(player, event.getTo())) {
            if (!this.module.getConfig().isCommandBlockOpBypassEnabled() || !player.isOp() && !player.hasPermission("darkcore.combat.bypass")) {
               TeleportCause cause = event.getCause();
               if (!this.module.getConfig().getAllowedTeleportCauses().contains(cause)) {
                  event.setCancelled(true);
               } else {
                  if (this.module.getConfig().isSafezoneEnabled()
                     && WorldGuardHook.isPresent()
                     && this.module.getConfig().getSafezoneWorlds().contains(player.getWorld().getName().toLowerCase())
                     && event.getTo() != null
                     && WorldGuardHook.isPvpDenied(event.getTo())) {
                     event.setCancelled(true);
                     player.sendMessage(this.module.getConfig().getMessage("combat_no_pearl_safezone"));
                     Sound sound = this.module.getConfig().getSound("combat_no_pearl_safezone");
                     if (sound != null) {
                        player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
                     }
                  }
               }
            }
         }
      }
   }
}
