package me.better.darkcore.rtp.listener;

import me.better.darkcore.rtp.RtpModule;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class RtpTeleportGuardListener implements Listener {
   private final RtpModule module;

   public RtpTeleportGuardListener(RtpModule module) {
      this.module = module;
   }

   @EventHandler
   public void onMove(PlayerMoveEvent event) {
      Player player = event.getPlayer();
      if (this.module.getSearchService().hasPendingDelay(player)) {
         if (event.getFrom().getBlockX() != event.getTo().getBlockX()
            || event.getFrom().getBlockY() != event.getTo().getBlockY()
            || event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
            this.module.getSearchService().cancelDelay(player, true);
         }
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onDamage(EntityDamageEvent event) {
      if (event.getEntity() instanceof Player player) {
         if (this.module.getSearchService().hasPendingDelay(player)) {
            this.module.getSearchService().cancelDelay(player, true);
         }
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.module.getSearchService().cancelDelay(event.getPlayer(), false);
      this.module.getSearchService().finishSearch(event.getPlayer());
   }
}
