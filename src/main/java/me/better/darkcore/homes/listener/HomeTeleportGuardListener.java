package me.better.darkcore.homes.listener;

import me.better.darkcore.homes.HomeModule;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class HomeTeleportGuardListener implements Listener {
   private final HomeModule module;

   public HomeTeleportGuardListener(HomeModule module) {
      this.module = module;
   }

   @EventHandler
   public void onMove(PlayerMoveEvent event) {
      Player player = event.getPlayer();
      if (this.module.getTeleportService().hasPending(player)) {
         if (event.getFrom().getBlockX() != event.getTo().getBlockX()
            || event.getFrom().getBlockY() != event.getTo().getBlockY()
            || event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
            this.module.getTeleportService().cancelDelay(player, true);
         }
      }
   }

   @EventHandler
   public void onDamage(EntityDamageEvent event) {
      if (event.getEntity() instanceof Player player) {
         if (this.module.getTeleportService().hasPending(player)) {
            this.module.getTeleportService().cancelDelay(player, true);
         }
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.module.getTeleportService().cancelDelay(event.getPlayer(), false);
   }
}
