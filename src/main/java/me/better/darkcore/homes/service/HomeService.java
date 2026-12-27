package me.better.darkcore.homes.service;

import java.util.List;
import java.util.Optional;
import me.better.darkcore.homes.Home;
import me.better.darkcore.homes.HomeModule;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.protection.SafeTravel;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public class HomeService {
   private final HomeModule module;

   public HomeService(HomeModule module) {
      this.module = module;
   }

   private Optional<Home> find(Player player, int slot) {
      return this.module.getStorage().getHomes(player.getUniqueId()).stream().filter(home -> home.getSlot() == slot).findFirst();
   }

   public void setHome(Player player, int slot) {
      List<Home> homes = this.module.getStorage().getHomes(player.getUniqueId());
      int maxHomes = this.module.getConfig().getMaxHomes(player);
      int targetSlot = slot;
      if (slot <= 0) {
         targetSlot = 1;

         while (this.isTaken(homes, targetSlot) && targetSlot <= maxHomes) {
            targetSlot++;
         }
      }

      if (targetSlot > maxHomes) {
         player.sendMessage(this.module.getMessages().get("home-max-homes"));
         this.module.getConfig().getSound("error").play(player);
      } else {
         Location at = player.getLocation();
         if (!canSetHome(player, at)) return;
         Home home = Home.fromLocation(targetSlot, at);
         this.module.getStorage().setHome(player.getUniqueId(), home);
         player.sendMessage(this.module.getMessages().get("home-set"));
         this.module.getConfig().getSound("ui-click").play(player);
      }
   }

   public static boolean canSetHome(Player player, Location at) {
      if (!LandAccess.allows(player, at, LandAccess.Action.ENTER) || !at.getWorld().getWorldBorder().isInside(at)) {
         player.sendMessage("§c⚠ You cannot set a home here.");
         return false;
      }
      if (!player.isOnGround() || at.getY() <= at.getWorld().getMinHeight() || at.getY() + 1.8 >= at.getWorld().getMaxHeight()) {
         player.sendMessage("§c⚠ Stand on safe ground to set a home.");
         return false;
      }
      for (double dy : new double[]{-0.05, 0, 0.9, 1.79}) {
         var block = at.clone().add(0, dy, 0).getBlock();
         if (SafeTravel.dangerous(block.getType().name()) || dy > 0 && !block.isPassable()
            && block.getBoundingBox().getMaxY() > at.getY() + 0.01) {
            player.sendMessage("§c⚠ Choose a safe spot with more headroom.");
            return false;
         }
      }
      return true;
   }

   private boolean isTaken(List<Home> homes, int slot) {
      for (Home home : homes) {
         if (home.getSlot() == slot) {
            return true;
         }
      }

      return false;
   }

   public void deleteHome(Player player, int slot) {
      Optional<Home> home = this.find(player, slot);
      if (home.isEmpty()) {
         player.sendMessage(this.module.getMessages().get("home-not-found"));
         this.module.getConfig().getSound("error").play(player);
      } else {
         this.module.getStorage().deleteHome(player.getUniqueId(), slot);
         player.sendMessage(this.module.getMessages().get("home-deleted"));
         this.module.getConfig().getSound("ui-click").play(player);
      }
   }

   public void teleportToHome(Player player, int slot) {
      Optional<Home> homeOpt = this.find(player, slot);
      if (homeOpt.isEmpty()) {
         player.sendMessage(this.module.getMessages().get("home-not-found"));
         this.module.getConfig().getSound("error").play(player);
      } else {
         Home home = homeOpt.get();
         Location location = home.toLocation();
         if (location == null) {
            player.sendMessage(this.module.getMessages().get("home-not-found"));
            this.module.getConfig().getSound("error").play(player);
         } else {
            this.module.getTeleportService().teleportWithDelay(player, location);
         }
      }
   }
}
