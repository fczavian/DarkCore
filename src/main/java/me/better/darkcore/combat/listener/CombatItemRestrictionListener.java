package me.better.darkcore.combat.listener;

import java.util.HashMap;
import java.util.Map;
import me.better.darkcore.combat.CombatModule;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;

public class CombatItemRestrictionListener implements Listener {
   private final CombatModule module;

   public CombatItemRestrictionListener(CombatModule module) {
      this.module = module;
   }

   @EventHandler
   public void onConsume(PlayerItemConsumeEvent event) {
      Player player = event.getPlayer();
      if (this.module.getTagService().isInCombat(player.getUniqueId())) {
         Material material = event.getItem().getType();
         if (this.module.getItemRestrictionService().isBlocked(material)) {
            event.setCancelled(true);
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%item%", "Chorus Fruit");
            player.sendMessage(this.module.getConfig().getMessage("item_use_blocked_in_combat", placeholders));
            Sound sound = this.module.getConfig().getSound("item_use_blocked_in_combat");
            if (sound != null) {
               player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
            }
         }
      }
   }
}
