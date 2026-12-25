package me.better.darkcore.essentials.listener;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

public class CommandSpamListener implements Listener {
   private final EssentialsModule module;
   private final Map<UUID, Deque<Long>> history = Collections.synchronizedMap(new HashMap<>());

   public CommandSpamListener(EssentialsModule module) {
      this.module = module;
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onCommand(PlayerCommandPreprocessEvent event) {
      Player player = event.getPlayer();
      if (!player.hasPermission("darkcore.essentials.bypass.commandspam")) {
         long now = System.currentTimeMillis();
         long windowMs = this.module.getConfig().getAntiSpamWindowMs();
         int max = this.module.getConfig().getAntiSpamMaxCommands();
         Deque<Long> timestamps = this.history.computeIfAbsent(player.getUniqueId(), k -> new ArrayDeque<>());

         while (!timestamps.isEmpty() && now - timestamps.peekFirst() > windowMs) {
            timestamps.pollFirst();
         }

         if (timestamps.size() >= max) {
            event.setCancelled(true);
            player.sendMessage(this.module.getMessages().get("command-spam-blocked"));
         } else {
            timestamps.addLast(now);
         }
      }
   }
}
