package me.better.darkcore.shop.service;

import java.util.Map;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.model.ShopItem;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class ShopPurchaseService {
   private final ShopModule module;

   public ShopPurchaseService(ShopModule module) {
      this.module = module;
   }

   public void buy(Player player, ShopItem item, int stacks) {
      if (item.isBuyable()) {
         long requested = (long) item.getQuantity() * Math.max(1, stacks);
         ItemStack template = item.toGivableItem(1);
         int max = Math.min(template.getMaxStackSize(), player.getInventory().getMaxStackSize());
         long capacity = 0;
         for (var slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.getType().isAir()) capacity += max;
            else if (slot.isSimilar(template)) capacity += Math.max(0, max - slot.getAmount());
         }
         if (requested <= 0 || requested > capacity || template.getType().isAir()) {
            player.sendMessage("Make room for the entire purchase first.");
            return;
         }
         int amount = (int) requested;
         double price = item.getBuyPrice() * Math.max(1, stacks);
         if (!EconomyHook.has(player, price)) {
            player.sendMessage(this.module.getMessages().get("shop.not-enough-money", Map.of("%price%", this.format(price))));
         } else if (!EconomyHook.withdraw(player, price)) {
            player.sendMessage(this.module.getMessages().get("shop.not-enough-money", Map.of("%price%", this.format(price))));
         } else {
            ItemStack toGive = template.clone();
            toGive.setAmount(amount);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack[]{toGive});
            boolean dropped = false;

            for (ItemStack overflow : leftover.values()) {
               DarkGuards.drop(player.getWorld(), player.getLocation(), overflow);
               dropped = true;
            }

            player.sendMessage(
               this.module
                  .getMessages()
                  .get(
                     "shop.purchase-success",
                     Map.of(
                        "%amount%",
                        String.valueOf(amount),
                        "%item%",
                        item.getName() != null && !item.getName().isBlank() ? item.getName() : item.getMaterial().name(),
                        "%price%",
                        this.format(price)
                     )
                  )
            );
            if (dropped) {
               player.sendMessage(this.module.getMessages().get("shop.inventory-full"));
            }

            this.module.getConfig().playSound(player, "BUY_ITEM");
         }
      }
   }

   private String format(double value) {
      return value == Math.floor(value) ? String.valueOf((long)value) : String.valueOf(value);
   }
}
