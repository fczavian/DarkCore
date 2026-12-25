package me.better.darkcore.homes.service;

import java.util.List;
import java.util.Optional;
import me.better.darkcore.homes.Home;
import me.better.darkcore.homes.HomeModule;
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
         Home home = Home.fromLocation(targetSlot, player.getLocation());
         this.module.getStorage().setHome(player.getUniqueId(), home);
         player.sendMessage(this.module.getMessages().get("home-set"));
         this.module.getConfig().getSound("ui-click").play(player);
      }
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
