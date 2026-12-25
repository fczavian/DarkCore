package me.better.darkcore.combat.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.UUID;
import me.better.darkcore.combat.CombatConfig;
import me.better.darkcore.util.FoliaTasks;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class CombatCountdownService {
   private final JavaPlugin plugin;
   private final CombatConfig config;
   private final CombatTagService tagService;
   private ScheduledTask task;

   public CombatCountdownService(JavaPlugin plugin, CombatConfig config, CombatTagService tagService) {
      this.plugin = plugin;
      this.config = config;
      this.tagService = tagService;
   }

   public void start() {
      this.stop();
      this.task = FoliaTasks.globalTimer(this.plugin, this::tick, 20L, 20L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private void tick() {
      for (UUID uuid : this.tagService.getAll().keySet()) {
         Player player = Bukkit.getPlayer(uuid);
         if (player != null && player.isOnline()) {
            FoliaTasks.entity(this.plugin, player, () -> this.updatePlayer(uuid, player));
         }
      }
   }

   private void updatePlayer(UUID uuid, Player player) {
      if (!this.tagService.isInCombat(uuid)) {
         this.tagService.untag(uuid);
         if (this.config.isMessageEnabled("combat_expired")) {
            player.sendMessage(this.config.getMessage("combat_expired"));
            Sound sound = this.config.getSound("combat_expired");
            if (sound != null) {
               player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
            }
         }
      } else {
         long remaining = this.tagService.getRemainingSeconds(uuid);
         player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(this.config.getCombatCountdownActionBar(String.valueOf(remaining))));
      }
   }
}
