package me.better.darkcore.essentials.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.util.TeleportBypass;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public class TeleportService {
   private final EssentialsModule module;
   private final Map<UUID, Location> backLocations = new ConcurrentHashMap<>();
   private final Map<UUID, TeleportService.TpaRequest> pendingRequests = new ConcurrentHashMap<>();
   private final Map<UUID, ScheduledTask> activeDelays = new ConcurrentHashMap<>();

   public TeleportService(EssentialsModule module) {
      this.module = module;
   }

   public void setBack(Player player, Location location) {
      this.backLocations.put(player.getUniqueId(), location.clone());
   }

   public Location getBack(Player player) {
      return this.backLocations.get(player.getUniqueId());
   }

   public void teleportWithDelay(Player player, Player target) {
      target.getScheduler().run(this.module.getPlugin(), tick -> {
         Location destination = target.getLocation();
         player.getScheduler().run(this.module.getPlugin(), next -> this.teleportWithDelay(player, destination), null);
      }, null);
   }

   public void teleportWithDelay(Player player, Location destination) {
      this.teleportWithDelay(player, destination, "teleport-success", "teleport-failed", Map.of());
   }

   public void teleportWithDelay(
      Player player, Location destination, String successMessageKey, String failedMessageKey, Map<String, String> successPlaceholders
   ) {
      int delaySeconds = this.module.getConfig().getTeleportDelay();
      this.cancelDelay(player);
      if (delaySeconds > 0 && !player.hasPermission("darkcore.essentials.teleport.bypass") && !TeleportBypass.skipsWarmup(player)) {
         Location origin = player.getLocation().clone();
         int[] remaining = new int[]{delaySeconds};
         player.sendMessage(this.module.getMessages().get("teleport-delay", Map.of("%time%", String.valueOf(delaySeconds))));
         UUID id = player.getUniqueId();
         ScheduledTask task = player.getScheduler().runAtFixedRate(this.module.getPlugin(), tick -> {
            if (!player.isOnline()) {
               this.cancelDelay(player);
            } else if (this.moved(origin, player.getLocation())) {
               this.cancelDelay(player);
               player.sendMessage(this.module.getMessages().get("teleport-cancelled"));
            } else {
               remaining[0]--;
               if (remaining[0] <= 0) {
                  this.cancelDelay(player);
                  this.doTeleport(player, destination, successMessageKey, failedMessageKey, successPlaceholders);
               } else {
                  this.sendActionBar(player, this.module.getMessages().get("actionbar-teleport", Map.of("%time%", String.valueOf(remaining[0]))));
               }
            }
         }, () -> this.activeDelays.remove(id), 20L, 20L);
         if (task != null) {
            this.activeDelays.put(id, task);
         }
      } else {
         this.doTeleport(player, destination, successMessageKey, failedMessageKey, successPlaceholders);
      }
   }

   public boolean hasActiveDelay(Player player) {
      return this.activeDelays.containsKey(player.getUniqueId());
   }

   public void cancelDelay(Player player) {
      ScheduledTask task = this.activeDelays.remove(player.getUniqueId());
      if (task != null) {
         task.cancel();
      }
   }

   private void doTeleport(Player player, Location destination, String successMessageKey, String failedMessageKey, Map<String, String> successPlaceholders) {
      me.better.darkcore.protection.SafeTravel.teleport(module.getPlugin(), player, destination).whenComplete((success, error) -> player.getScheduler().run(this.module.getPlugin(), task -> {
         String key = error == null && Boolean.TRUE.equals(success) ? successMessageKey : failedMessageKey;
         player.sendMessage(this.module.getMessages().get(key, successPlaceholders));
      }, null));
   }

   private boolean moved(Location a, Location b) {
      return !a.getWorld().equals(b.getWorld()) ? true : a.distanceSquared(b) > 1.0;
   }

   private void sendActionBar(Player player, String text) {
      player.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(text));
   }

   public void addRequest(Player receiver, Player sender, boolean here) {
      this.pendingRequests
         .put(
            receiver.getUniqueId(),
            new TeleportService.TpaRequest(
               sender.getUniqueId(), sender.getName(), here, System.currentTimeMillis() + this.module.getConfig().getTpaTimeoutSeconds() * 1000L
            )
         );
   }

   public TeleportService.TpaRequest getRequest(UUID receiverUuid) {
      TeleportService.TpaRequest request = this.pendingRequests.get(receiverUuid);
      if (request != null && request.expiresAt() < System.currentTimeMillis()) {
         this.pendingRequests.remove(receiverUuid, request);
         return null;
      } else {
         return request;
      }
   }

   public void clearRequest(UUID receiverUuid) {
      this.pendingRequests.remove(receiverUuid);
   }

   public boolean hasSentRequestTo(UUID senderUuid, UUID receiverUuid) {
      TeleportService.TpaRequest request = this.getRequest(receiverUuid);
      return request != null && request.senderUuid().equals(senderUuid);
   }

   public record TpaRequest(UUID senderUuid, String senderName, boolean here, long expiresAt) {
   }
}
