package me.better.darkcore.essentials.listener;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import java.util.HashMap;
import java.util.Map;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.storage.PunishmentStorage;
import me.better.darkcore.essentials.util.TimeUtil;
import me.better.darkcore.util.FoliaTasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.TabCompleteEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class EssentialsPlayerListener implements Listener {
   private final EssentialsModule module;

   public EssentialsPlayerListener(EssentialsModule module) {
      this.module = module;
   }

   @EventHandler
   public void onPreLogin(AsyncPlayerPreLoginEvent event) {
      String ip = event.getAddress().getHostAddress();
      String ipBanReason = this.module.getModerationService().getIpBanReason(ip);
      if (ipBanReason != null) {
         event.disallow(Result.KICK_BANNED, this.module.getMessages().get("ban-reason", Map.of("%reason%", ipBanReason)));
      } else {
         PunishmentStorage.PunishmentRecord ban = this.module.getModerationService().getActiveBan(event.getUniqueId());
         if (ban == null) {
            ban = this.module.getPunishmentStorage().findActiveByName(event.getName(), "BAN");
         }
         if (ban != null) {
            String message = ban.isPermanent()
               ? this.module.getMessages().get("ban-reason", Map.of("%reason%", ban.reason()))
               : this.module.getMessages().get("tempban-reason", Map.of("%time%", TimeUtil.formatRemaining(ban.expiresAt()), "%reason%", ban.reason()));
            event.disallow(Result.KICK_BANNED, message);
         }
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      Player player = event.getPlayer();
      if (this.module.getConfig().isDisableJoinMessage()
         || this.module.isVanished(player.getUniqueId()) && this.module.getConfig().isVanishHideJoinMessage()) {
         event.joinMessage(null);
      } else {
         event.joinMessage(this.buildStatusMessage(player, "join-format"));
      }

      this.module.getModerationService().recordJoinIp(player);
      this.module.hideVanishedFrom(player);
      this.module.reapplyVanish(player);
      if (!this.module.isVanished(player.getUniqueId())) {
         PotionEffect invis = player.getPotionEffect(PotionEffectType.INVISIBILITY);
         if (invis != null && invis.isInfinite() && !invis.hasParticles()) {
            player.removePotionEffect(PotionEffectType.INVISIBILITY);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onSpawnLocation(AsyncPlayerSpawnLocationEvent event) {
      if (this.module.getConfig().isSpawnOnJoin() || event.isNewPlayer() && this.module.getConfig().isSpawnOnNewJoin()) {
         Location spawn = this.module.getLocationStorage().getSpawnForLogin();
         if (spawn != null) {
            event.setSpawnLocation(spawn);
         }
      }
   }

   @EventHandler
   public void onRespawnVanish(PlayerRespawnEvent event) {
      Player player = event.getPlayer();
      if (this.module.isVanished(player.getUniqueId())) {
         FoliaTasks.entity(this.module.getPlugin(), player, () -> {
            if (player.isOnline()) {
               this.module.reapplyVanish(player);
            }
         });
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onComplete(TabCompleteEvent event) {
      if (!(event.getSender() instanceof Player player) || module.getVanishedPlayers().isEmpty()) return;
      var suggestions = new java.util.ArrayList<>(event.getCompletions());
      if (suggestions.removeIf(name -> {
         Player target = org.bukkit.Bukkit.getPlayerExact(name);
         return target != null && !module.canView(player, target);
      })) event.setCompletions(suggestions);
   }

   @EventHandler
   public void onGameModeChange(PlayerGameModeChangeEvent event) {
      Player player = event.getPlayer();
      if (this.module.isVanished(player.getUniqueId())) {
         FoliaTasks.entity(this.module.getPlugin(), player, () -> {
            if (player.isOnline() && this.module.isVanished(player.getUniqueId())) {
               player.setAllowFlight(true);
            }
         });
      }
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onDeathBack(PlayerDeathEvent event) {
      Player player = event.getEntity();
      this.module.getTeleportService().setBack(player, player.getLocation());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      Player player = event.getPlayer();
      if (this.module.getConfig().isDisableQuitMessage()
         || this.module.isVanished(player.getUniqueId()) && this.module.getConfig().isVanishHideQuitMessage()) {
         event.quitMessage(null);
      } else {
         event.quitMessage(this.buildStatusMessage(player, "quit-format"));
      }

      this.module.getDataStorage().setLastLocation(player.getUniqueId(), player.getName(), player.getLocation());
      this.module.getTeleportService().cancelDelay(player);
      this.module.getTeleportService().clearRequestsFor(player.getUniqueId());
   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent event) {
      if (this.module.getConfig().isSpawnOnDeath()) {
         Location spawn = this.module.getLocationStorage().getSpawn();
         if (spawn != null) {
            event.setRespawnLocation(spawn);
         }
      }
   }

   private Component buildStatusMessage(Player player, String formatKey) {
      int health = (int)Math.round(player.getHealth());
      int maxHealth = (int)Math.round(player.getMaxHealth());
      double percent = maxHealth <= 0 ? 0.0 : (double)health / maxHealth;
      String healthColor = percent >= 0.66 ? "&a" : (percent >= 0.33 ? "&e" : "&c");
      Map<String, String> placeholders = new HashMap<>();
      placeholders.put("%player%", player.getName());
      placeholders.put("%health%", String.valueOf(health));
      placeholders.put("%max_health%", String.valueOf(maxHealth));
      placeholders.put("%health_color%", healthColor);
      String formatted = this.module.getMessages().getFormatted(formatKey, placeholders);
      return LegacyComponentSerializer.legacySection().deserialize(formatted);
   }
}
