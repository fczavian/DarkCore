package me.better.darkcore.combat.service;

import java.util.HashMap;
import java.util.Map;
import me.better.darkcore.combat.CombatConfig;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class ItemRestrictionService {
   private final CombatConfig config;

   public ItemRestrictionService(CombatConfig config) {
      this.config = config;
   }

   public boolean isBlocked(Material material) {
      return this.config.isItemRestrictionsEnabled() && this.config.getDisabledItems().contains(material);
   }

   public void handleCombatStart(Player player) {
      if (this.config.isItemRestrictionsEnabled() && this.config.getDisabledItems().contains(Material.ELYTRA)) {
         PlayerInventory inventory = player.getInventory();
         ItemStack chestplate = inventory.getChestplate();
         if (chestplate != null && chestplate.getType() == Material.ELYTRA) {
            inventory.setChestplate(null);
            Map<Integer, ItemStack> leftover = inventory.addItem(new ItemStack[]{chestplate});
            leftover.values().forEach(item -> DarkGuards.drop(player.getWorld(), player.getLocation(), item));
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%item%", "Elytra");
            player.sendMessage(this.config.getMessage("elytra_removed_combat_start", placeholders));
            Sound sound = this.config.getSound("elytra_removed_combat_start");
            if (sound != null) {
               player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
            }
         }
      }
   }
}
