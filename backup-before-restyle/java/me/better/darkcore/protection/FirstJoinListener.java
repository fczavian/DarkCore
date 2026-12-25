package me.better.darkcore.protection;

import me.better.darkcore.hooks.PlaceholderHook;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class FirstJoinListener implements Listener {
   private final ProtectionModule module;

   public FirstJoinListener(ProtectionModule module) {
      this.module = module;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      if (this.module.yaml().getBoolean("first-join.enabled", true)) {
         if (!event.getPlayer().hasPlayedBefore()) {
            int uniqueJoins = this.module.incrementAndGetUniqueJoins();

            for (String line : this.module.yaml().getStringList("first-join.messages")) {
               String formatted = line.replace("%player_name%", event.getPlayer().getName()).replace("%uniquejoins%", String.valueOf(uniqueJoins));
               formatted = PlaceholderHook.parse(event.getPlayer(), formatted);
               Bukkit.broadcastMessage(ColorUtil.color(formatted));
            }
         }
      }
   }
}
