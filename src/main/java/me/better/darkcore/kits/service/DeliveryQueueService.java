package me.better.darkcore.kits.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class DeliveryQueueService {
   private final KitModule module;
   private volatile DeliveryQueueService.BulkJob activeJob;
   private ScheduledTask task;

   public DeliveryQueueService(KitModule module) {
      this.module = module;
   }

   public boolean isBulkRunning() {
      return this.activeJob != null;
   }

   public synchronized boolean startBulkGive(CommandSender initiator, Kit kit, boolean applyCooldown) {
      if (this.activeJob != null) {
         return false;
      } else {
         List<Player> onlinePlayers = new ArrayList<>(Bukkit.getOnlinePlayers());
         if (onlinePlayers.size() > this.module.getConfig().getDeliveryMaxPending()) {
            return false;
         } else {
            DeliveryQueueService.BulkJob job = new DeliveryQueueService.BulkJob(initiator, kit, applyCooldown);

            for (Player player : onlinePlayers) {
               job.pending.add(player.getUniqueId());
            }

            this.activeJob = job;
            int total = job.pending.size();
            initiator.sendMessage(
               this.module.getMessages().get("admin-kit-give-bulk-start", Map.of("%kit%", kit.getDisplayName(), "%total%", String.valueOf(total)))
            );
            this.task = FoliaTasks.globalTimer(this.module.getPlugin(), this::tick, 1L, 1L);
            return true;
         }
      }
   }

   private void tick() {
      DeliveryQueueService.BulkJob job = this.activeJob;
      if (job != null) {
         int perTick = this.module.getConfig().getAdminGivePlayersPerTick();
         long budgetMillis = this.module.getConfig().getDeliveryTimeBudgetMillis();
         long start = System.currentTimeMillis();
         int processed = 0;

         while (!job.pending.isEmpty() && processed < perTick && System.currentTimeMillis() - start < budgetMillis) {
            UUID uuid = job.pending.poll();
            processed++;
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(uuid);
            Player player = offlinePlayer.getPlayer();
            if (player != null && player.isOnline()) {
               job.scheduled.incrementAndGet();
               ScheduledTask delivery = player.getScheduler().run(this.module.getPlugin(), task -> {
                  try {
                     if (this.activeJob == job) {
                        KitClaimService.Result result = this.module.getClaimService().claim(player, job.kit, false, job.applyCooldown);
                        synchronized (job) {
                           switch (result) {
                              case SUCCESS:
                                 job.delivered++;
                                 return;
                              case INVENTORY_FULL:
                                 job.full++;
                                 return;
                              default:
                                 job.failed++;
                                 return;
                           }
                        }
                     }
                  } catch (Exception var15) {
                     synchronized (job) {
                        job.failed++;
                        return;
                     }
                  } finally {
                     job.scheduled.decrementAndGet();
                  }
               }, () -> {
                  synchronized (job) {
                     job.offline++;
                  }

                  job.scheduled.decrementAndGet();
               });
               if (delivery == null) {
                  synchronized (job) {
                     job.offline++;
                  }

                  job.scheduled.decrementAndGet();
               }
            } else {
               synchronized (job) {
                  job.offline++;
               }
            }
         }

         if (job.pending.isEmpty() && job.scheduled.get() == 0) {
            this.finish(job);
         }
      }
   }

   private void finish(DeliveryQueueService.BulkJob job) {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      this.activeJob = null;
      job.initiator
         .sendMessage(
            this.module
               .getMessages()
               .get(
                  "admin-kit-give-bulk-summary",
                  Map.of(
                     "%kit%",
                     job.kit.getDisplayName(),
                     "%delivered%",
                     String.valueOf(job.delivered),
                     "%full%",
                     String.valueOf(job.full),
                     "%offline%",
                     String.valueOf(job.offline),
                     "%failed%",
                     String.valueOf(job.failed)
                  )
               )
         );
   }

   public void shutdown() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      this.activeJob = null;
   }

   private static class BulkJob {
      final CommandSender initiator;
      final Kit kit;
      final boolean applyCooldown;
      final Deque<UUID> pending = new ArrayDeque<>();
      final AtomicInteger scheduled = new AtomicInteger();
      int delivered = 0;
      int full = 0;
      int offline = 0;
      int failed = 0;

      BulkJob(CommandSender initiator, Kit kit, boolean applyCooldown) {
         this.initiator = initiator;
         this.kit = kit;
         this.applyCooldown = applyCooldown;
      }
   }
}
