package me.better.darkcore.essentials.listener;

import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;

public class GodListener implements Listener {
   private final EssentialsModule module;

   public GodListener(EssentialsModule module) {
      this.module = module;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onDamage(EntityDamageEvent event) {
      if (event.getEntity() instanceof Player player && this.module.isGod(player.getUniqueId())) {
         event.setCancelled(true);
      }
   }

   @EventHandler
   public void onHunger(FoodLevelChangeEvent event) {
      if (event.getEntity() instanceof Player player && this.module.isGod(player.getUniqueId())) {
         event.setCancelled(true);
      }
   }
}
