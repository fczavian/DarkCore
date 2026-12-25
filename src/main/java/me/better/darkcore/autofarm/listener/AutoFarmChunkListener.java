package me.better.darkcore.autofarm.listener;

import me.better.darkcore.autofarm.AutoFarmModule;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;

public class AutoFarmChunkListener implements Listener {
   private final AutoFarmModule module;

   public AutoFarmChunkListener(AutoFarmModule module) {
      this.module = module;
   }

   @EventHandler
   public void onChunkLoad(ChunkLoadEvent event) {
      if (this.module.getConfig().isEnabled()) {
         this.module.getCropTracker().onChunkLoad(event.getChunk());
      }
   }
}
