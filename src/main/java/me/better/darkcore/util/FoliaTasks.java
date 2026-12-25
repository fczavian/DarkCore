package me.better.darkcore.util;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

public final class FoliaTasks {
   private FoliaTasks() {
   }

   public static ScheduledTask globalTimer(Plugin plugin, Runnable work, long delay, long period) {
      return Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, task -> work.run(), Math.max(1L, delay), period);
   }

   public static ScheduledTask asyncTimer(Plugin plugin, Runnable work, long delay, long period) {
      return Bukkit.getAsyncScheduler().runAtFixedRate(plugin, task -> work.run(), delay * 50L, period * 50L, TimeUnit.MILLISECONDS);
   }

   public static void async(Plugin plugin, Runnable work) {
      Bukkit.getAsyncScheduler().runNow(plugin, task -> work.run());
   }

   public static void entity(Plugin plugin, Entity entity, Runnable work) {
      entity.getScheduler().run(plugin, task -> work.run(), null);
   }

   public static ScheduledTask globalLater(Plugin plugin, Runnable work, long delay) {
      return Bukkit.getGlobalRegionScheduler().runDelayed(plugin, task -> work.run(), Math.max(1L, delay));
   }

   public static ScheduledTask entityLater(Plugin plugin, Entity entity, Runnable work, long delay) {
      return entity.getScheduler().runDelayed(plugin, task -> work.run(), null, Math.max(1L, delay));
   }

   public static ScheduledTask entityTimer(Plugin plugin, Entity entity, Runnable work, long delay, long period) {
      return entity.getScheduler().runAtFixedRate(plugin, task -> work.run(), null, Math.max(1L, delay), period);
   }
}
