package me.better.darkcore.combat.listener;

import java.util.HashMap;
import java.util.Map;
import me.better.darkcore.combat.CombatModule;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

public class CombatCommandBlockListener implements Listener {
   private final CombatModule module;

   public CombatCommandBlockListener(CombatModule module) {
      this.module = module;
   }

   public void onCommand(PlayerCommandPreprocessEvent event) {
      Player player = event.getPlayer();
      if (this.module.getTagService().isInCombat(player.getUniqueId())) {
         if (!this.module.getConfig().isCommandBlockOpBypassEnabled() || !player.isOp() && !player.hasPermission("darkcore.combat.bypass")) {
            String raw = event.getMessage().substring(1);
            int spaceIdx = raw.indexOf(32);
            String base = (spaceIdx == -1 ? raw : raw.substring(0, spaceIdx)).toLowerCase();
            int slash = base.indexOf(58);
            if (slash != -1) {
               base = base.substring(slash + 1);
            }

            boolean blocked;
            if (this.module.getConfig().isWhitelistMode()) {
               blocked = !this.module.getConfig().getAllowedCommands().contains(base);
            } else {
               blocked = this.module.getConfig().getBlockedCommands().contains(base);
            }

            if (blocked) {
               event.setCancelled(true);
               Map<String, String> placeholders = new HashMap<>();
               placeholders.put("%command%", base);
               player.sendMessage(this.module.getConfig().getMessage("command_blocked_in_combat", placeholders));
               Sound sound = this.module.getConfig().getSound("command_blocked_in_combat");
               if (sound != null) {
                  player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
               }
            }
         }
      }
   }
}
