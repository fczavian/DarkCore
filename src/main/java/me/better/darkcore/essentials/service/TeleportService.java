package me.better.darkcore.essentials.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.TpaSound;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.protection.SafeTravel;
import me.better.darkcore.util.FoliaTasks;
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
      FoliaTasks.entity(module.getPlugin(), player, () -> startDelay(player, () -> teleportToPlayer(player, target), true));
   }

   private void teleportToPlayer(Player player, Player target) {
      var plugin = module.getPlugin();
      Runnable unavailable = () -> FoliaTasks.entity(plugin, player, () -> {
         TpaSound.ERROR.play(player);
         player.sendMessage(module.getMessages()
         .getOrDefault("tpa-unavailable", "&cThat player is no longer available.", Map.of()));
      });
      if (target.getScheduler().run(plugin, tick -> {
         if (!target.isOnline() || target.isDead() || !module.canView(target, player)) {
            unavailable.run();
            return;
         }
         Location destination = SafeTravel.playerLanding(target.getLocation());
         FoliaTasks.entity(plugin, player, () -> {
            if (!target.isOnline() || !module.canView(player, target)) {
               unavailable.run();
               return;
            }
            if (destination == null) {
               TpaSound.ERROR.play(player);
               player.sendMessage(module.getMessages().getOrDefault("tpa-no-ground",
                  "&cAsk the other player to stand on safe ground with room above them.", Map.of()));
               return;
            }
            if (!LandAccess.allows(player, destination, LandAccess.Action.ENTER)) {
               TpaSound.ERROR.play(player);
               player.sendMessage(module.getMessages().getOrDefault("tpa-restricted", "&cYou cannot teleport to this location.", Map.of()));
               return;
            }
            player.teleportAsync(destination).whenComplete((ok, failure) -> FoliaTasks.entity(plugin, player, () -> {
               (failure == null && Boolean.TRUE.equals(ok) ? TpaSound.ARRIVE : TpaSound.ERROR).play(player);
               if (failure != null) {
                  plugin.getLogger().log(java.util.logging.Level.WARNING, "TPA failed for " + player.getUniqueId(), failure);
                  player.sendMessage(module.getMessages().get("teleport-failed"));
               } else if (!Boolean.TRUE.equals(ok)) {
                  player.sendMessage(module.getMessages().getOrDefault("tpa-cancelled", "&cThe server cancelled this teleport.", Map.of()));
               } else player.sendMessage(module.getMessages().get("teleport-success"));
            }));
         });
      }, unavailable) == null) unavailable.run();
   }

   public void teleportWithDelay(Player player, Location destination) {
      this.teleportWithDelay(player, destination, "teleport-success", "teleport-failed", Map.of());
   }

   public void teleportWithDelay(
      Player player, Location destination, String successMessageKey, String failedMessageKey, Map<String, String> successPlaceholders
   ) {
      startDelay(player, () -> doTeleport(player, destination, successMessageKey, failedMessageKey, successPlaceholders), false);
   }

   private void startDelay(Player player, Runnable complete, boolean tpa) {
      int delay = player.hasPermission("darkcore.essentials.teleport.bypass") || TeleportBypass.skipsWarmup(player)
         ? 0 : module.getConfig().getTeleportDelay();
      startDelay(player, delay, complete, tpa);
   }

   public void startDelay(Player player, int delaySeconds, Runnable complete) {
      startDelay(player, delaySeconds, complete, false);
   }

   private void startDelay(Player player, int delaySeconds, Runnable complete, boolean tpa) {
      this.cancelDelay(player);
      if (delaySeconds > 0) {
         Location origin = player.getLocation().clone();
         int[] remaining = new int[]{delaySeconds};
         player.sendMessage(this.module.getMessages().get("teleport-delay", Map.of("%time%", String.valueOf(delaySeconds))));
         UUID id = player.getUniqueId();
         ScheduledTask task = player.getScheduler().runAtFixedRate(this.module.getPlugin(), tick -> {
            if (!player.isOnline()) {
               this.cancelDelay(player);
            } else if (this.moved(origin, player.getLocation())) {
               this.cancelDelay(player);
               if (tpa) TpaSound.CANCEL.play(player);
               player.sendMessage(this.module.getMessages().get("teleport-cancelled"));
            } else {
               remaining[0]--;
               if (remaining[0] <= 0) {
                  this.cancelDelay(player);
                  complete.run();
               } else {
                  if (tpa && remaining[0] <= 3) TpaSound.TICK.play(player);
                  this.sendActionBar(player, this.module.getMessages().get("actionbar-teleport", Map.of("%time%", String.valueOf(remaining[0]))));
               }
            }
         }, () -> this.activeDelays.remove(id), 20L, 20L);
         if (task != null) {
            this.activeDelays.put(id, task);
         }
      } else {
         complete.run();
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
      var travel = "back-success".equals(successMessageKey)
         ? SafeTravel.back(module.getPlugin(), player, destination)
         : SafeTravel.teleport(module.getPlugin(), player, destination);
      travel.whenComplete((success, error) -> player.getScheduler().run(this.module.getPlugin(), task -> {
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

   public TpaRequest addRequest(Player receiver, Player sender, boolean here) {
      var request = new TpaRequest(sender.getUniqueId(), sender.getName(), here,
         System.currentTimeMillis() + module.getConfig().getTpaTimeoutSeconds() * 1000L);
      pendingRequests.put(receiver.getUniqueId(), request);
      return request;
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

   public void clearRequestsFor(UUID player) {
      clearRequest(player);
      pendingRequests.values().removeIf(request -> request.senderUuid().equals(player));
   }

   public boolean consumeRequest(UUID receiver, TpaRequest expected) {
      return expected != null && getRequest(receiver) == expected && pendingRequests.remove(receiver, expected);
   }

   public boolean hasSentRequestTo(UUID senderUuid, UUID receiverUuid) {
      TeleportService.TpaRequest request = this.getRequest(receiverUuid);
      return request != null && request.senderUuid().equals(senderUuid);
   }

   public record TpaRequest(UUID senderUuid, String senderName, boolean here, long expiresAt) {
      public String token() { return senderUuid + "-" + expiresAt + "-" + here; }
   }
}
