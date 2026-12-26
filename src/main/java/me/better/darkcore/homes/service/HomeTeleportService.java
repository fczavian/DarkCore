package me.better.darkcore.homes.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.homes.HomeModule;
import me.better.darkcore.util.TeleportBypass;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public class HomeTeleportService {
   private final HomeModule module;
   private final Map<UUID, ScheduledTask> activeDelays = new ConcurrentHashMap<>();
   private final Map<UUID, Location> origins = new ConcurrentHashMap<>();

   public HomeTeleportService(HomeModule module) {
      this.module = module;
   }

   public boolean hasPending(Player player) {
      return this.activeDelays.containsKey(player.getUniqueId());
   }

   public void teleportWithDelay(Player player, Location destination) {
      int delaySeconds = this.module.getConfig().getTeleportCountdown();
      this.cancelDelay(player, false);
      if (delaySeconds > 0 && !TeleportBypass.skipsWarmup(player)) {
         this.origins.put(player.getUniqueId(), player.getLocation().clone());
         int[] remaining = new int[]{delaySeconds};
         this.sendCountdown(player, remaining[0]);
         this.module.getConfig().getSound("timer").play(player);
         UUID id = player.getUniqueId();
         ScheduledTask task = player.getScheduler().runAtFixedRate(this.module.getPlugin(), tick -> {
            if (!player.isOnline()) {
               this.cancelDelay(player, false);
            } else {
               Location origin = this.origins.get(player.getUniqueId());
               if (origin != null && this.moved(origin, player.getLocation())) {
                  this.cancelDelay(player, true);
               } else {
                  remaining[0]--;
                  if (remaining[0] <= 0) {
                     this.cancelDelay(player, false);
                     this.doTeleport(player, destination);
                  } else {
                     this.sendCountdown(player, remaining[0]);
                     this.module.getConfig().getSound("timer").play(player);
                  }
               }
            }
         }, () -> {
            this.activeDelays.remove(id);
            this.origins.remove(id);
         }, 20L, 20L);
         if (task != null) {
            this.activeDelays.put(id, task);
         } else {
            this.origins.remove(id);
         }
      } else {
         this.doTeleport(player, destination);
      }
   }

   public void cancelDelay(Player player, boolean notify) {
      ScheduledTask task = this.activeDelays.remove(player.getUniqueId());
      this.origins.remove(player.getUniqueId());
      if (task != null) {
         task.cancel();
         if (notify) {
            player.sendMessage(this.module.getMessages().get("home-teleport-cancelled"));
         }
      }
   }

   private void doTeleport(Player player, Location destination) {
      me.better.darkcore.protection.SafeTravel.teleport(module.getPlugin(), player, destination).thenAccept(success -> {
         if (!Boolean.TRUE.equals(success)) {
            player.getScheduler().run(module.getPlugin(), task -> player.sendMessage("Home unavailable or unsafe."), null);
            return;
         }
         if (success) {
            player.getScheduler().run(this.module.getPlugin(), task -> {
               player.sendMessage(this.module.getMessages().get("home-teleported"));
               this.module.getConfig().getSound("teleported").play(player);
            }, null);
         }
      });
   }

   private boolean moved(Location a, Location b) {
      return !a.getWorld().equals(b.getWorld()) ? true : a.distanceSquared(b) > 1.0;
   }

   private void sendCountdown(Player player, int seconds) {
      String message = this.module.getMessages().get("home-teleporting", Map.of("{time}", String.valueOf(seconds)));
      if ("CHAT".equalsIgnoreCase(this.module.getConfig().getTeleportMessageType())) {
         player.sendMessage(message);
      } else {
         player.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(message));
      }
   }
}
