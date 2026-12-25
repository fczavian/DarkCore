package me.better.darkcore.afkzone.listener;

import me.better.darkcore.afkzone.AfkZoneModule;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class AfkZoneQuitListener implements Listener {
   private final AfkZoneModule module;

   public AfkZoneQuitListener(AfkZoneModule module) {
      this.module = module;
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.module.getTrackerService().handleQuit(event.getPlayer().getUniqueId());
   }
}
