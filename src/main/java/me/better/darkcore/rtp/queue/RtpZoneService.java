package me.better.darkcore.rtp.queue;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import me.better.darkcore.hooks.WorldGuardHook;
import me.better.darkcore.rtp.RtpModule;
import me.better.darkcore.util.FoliaTasks;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class RtpZoneService {
   private final RtpModule rtpModule;
   private final RtpQueueModule queueModule;
   private ScheduledTask task;
   private int secondsLeft;
   private int playersInZone;

   public RtpZoneService(RtpModule rtpModule, RtpQueueModule queueModule) {
      this.rtpModule = rtpModule;
      this.queueModule = queueModule;
   }

   public void start() {
      this.secondsLeft = this.queueModule.getConfig().getZoneIntervalSeconds();
      this.task = FoliaTasks.globalTimer(this.rtpModule.getPlugin(), this::tick, 20L, 20L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   public int getSecondsLeft() {
      return this.secondsLeft;
   }

   public int getPlayersInZone() {
      return this.playersInZone;
   }

   private List<Player> playersInZone() {
      List<Player> inside = new ArrayList<>();
      if (!WorldGuardHook.isPresent()) {
         return inside;
      } else {
         List<String> regions = this.queueModule.getConfig().getZoneRegions();

         for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.isDead()
               && !this.queueModule.getQueueService().isInMatch(player.getUniqueId())
               && WorldGuardHook.isInAnyRegion(player.getLocation(), regions)) {
               inside.add(player);
            }
         }

         return inside;
      }
   }

   private void tick() {
      RtpQueueConfig cfg = this.queueModule.getConfig();
      if (!cfg.isZoneEnabled()) {
         this.playersInZone = 0;
      } else {
         this.secondsLeft--;
         List<Player> inside = this.playersInZone();
         this.playersInZone = inside.size();
         if (this.secondsLeft <= 0) {
            this.runRound(inside);
            this.secondsLeft = cfg.getZoneIntervalSeconds();
         } else {
            Map<String, String> time = Map.of("%time%", String.valueOf(this.secondsLeft));
            String title = cfg.getRaw("zone-title", "&#FF003E&lRTPZONE", time);
            String subtitle = cfg.getRaw("zone-subtitle", "&fTeleporting in &#FF003E%time% &fseconds!", time);
            String actionbar = cfg.getRaw("zone-actionbar", "&#49FF82&lRTPZONE &7▶ &fTeleporting in &#FF003E%time% &fseconds!", time);

            for (Player player : inside) {
               player.sendTitle(title, subtitle, 0, 25, 5);
               player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(actionbar));
            }
         }
      }
   }

   private void runRound(List<Player> inside) {
      RtpQueueConfig cfg = this.queueModule.getConfig();
      RtpQueueService queue = this.queueModule.getQueueService();
      List<Player> ready = new ArrayList<>();

      for (Player player : inside) {
         if (this.rtpModule.getCombatService().isInCombat(player.getUniqueId())) {
            player.sendMessage(cfg.getMessage("zone-in-combat"));
         } else {
            ready.add(player);
         }
      }

      Collections.shuffle(ready);

      for (int i = 0; i + 1 < ready.size(); i += 2) {
         Player first = ready.get(i);
         Player second = ready.get(i + 1);
         queue.removeFromQueue(first.getUniqueId());
         queue.removeFromQueue(second.getUniqueId());
         first.sendMessage(cfg.getMessage("zone-paired", Map.of("%opponent%", second.getName())));
         second.sendMessage(cfg.getMessage("zone-paired", Map.of("%opponent%", first.getName())));
         queue.startMatch(first, second);
      }

      if (ready.size() % 2 == 1) {
         Player leftOver = ready.get(ready.size() - 1);
         if ("solo".equalsIgnoreCase(cfg.getZoneOddPlayer())) {
            queue.removeFromQueue(leftOver.getUniqueId());
            leftOver.sendMessage(cfg.getMessage("zone-solo"));
            queue.startSolo(leftOver);
         } else {
            leftOver.sendMessage(cfg.getMessage("zone-no-opponent"));
         }
      }
   }
}
