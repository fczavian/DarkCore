package me.better.darkcore.protection;

import java.util.List;
import me.better.darkcore.hooks.WorldGuardHook;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerDropItemEvent;

public class CreativeProtectionListener implements Listener {
   private final ProtectionModule module;

   public CreativeProtectionListener(ProtectionModule module) {
      this.module = module;
   }

   @EventHandler
   public void onPlace(BlockPlaceEvent event) {
      Player player = event.getPlayer();
      if (player.getGameMode() == GameMode.CREATIVE) {
         if (this.isInProtectedRegion(player)) {
            event.setCancelled(true);
            player.sendMessage(this.module.message("creative-place-blocked"));
         }
      }
   }

   @EventHandler
   public void onDrop(PlayerDropItemEvent event) {
      Player player = event.getPlayer();
      if (player.getGameMode() == GameMode.CREATIVE) {
         if (this.isInProtectedRegion(player)) {
            event.setCancelled(true);
            player.sendMessage(this.module.message("creative-block"));
         }
      }
   }

   private boolean isInProtectedRegion(Player player) {
      List<String> regions = this.module.yaml().getStringList("creative-blacklist.region");
      return WorldGuardHook.isInAnyRegion(player.getLocation(), regions);
   }
}
