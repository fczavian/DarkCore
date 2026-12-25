package me.better.darkcore.kits.listener;

import java.util.UUID;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class KitPlayerListener implements Listener {
   private final KitModule module;

   public KitPlayerListener(KitModule module) {
      this.module = module;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      if (this.module.getConfig().isFirstJoinEnabled()) {
         Player player = event.getPlayer();
         UUID uuid = player.getUniqueId();
         Bukkit.getAsyncScheduler()
            .runNow(
               this.module.getPlugin(),
               asyncTask -> {
                  boolean alreadyDelivered = this.module.getStorage().hasFirstJoinDelivered(uuid);
                  if (!alreadyDelivered) {
                     player.getScheduler()
                        .run(
                           this.module.getPlugin(),
                           task -> {
                              if (player.isOnline()) {
                                 String kitKey = this.module.getConfig().getFirstJoinKit();
                                 Kit kit = this.module.getRegistry().get(kitKey).orElse(null);
                                 if (kit != null) {
                                    if (!this.module.getConfig().isFirstJoinRequirePermission()
                                       || kit.getPermission() == null
                                       || kit.getPermission().isBlank()
                                       || player.hasPermission(kit.getPermission())) {
                                       player.getScheduler()
                                          .runDelayed(
                                             this.module.getPlugin(),
                                             delayed -> {
                                                if (player.isOnline()) {
                                                   this.module.getClaimService().claim(player, kit, false, this.module.getConfig().isFirstJoinApplyCooldown());
                                                   Bukkit.getAsyncScheduler()
                                                      .runNow(this.module.getPlugin(), asyncWrite -> this.module.getStorage().markFirstJoinDelivered(uuid));
                                                }
                                             },
                                             null,
                                             Math.max(1L, this.module.getConfig().getFirstJoinDelayTicks())
                                          );
                                    }
                                 }
                              }
                           },
                           null
                        );
                  }
               }
            );
      }
   }
}
