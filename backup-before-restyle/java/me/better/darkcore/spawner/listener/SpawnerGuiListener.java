package me.better.darkcore.spawner.listener;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.spawner.gui.SpawnerGui;
import me.better.darkcore.spawner.model.DropEntry;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

public class SpawnerGuiListener implements Listener {
   private final SpawnerModule module;

   public SpawnerGuiListener(SpawnerModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof SpawnerGui.Holder holder) {
         event.setCancelled(true);
         if (event.getClickedInventory() != null && event.getWhoClicked() instanceof Player player) {
            int var7 = event.getRawSlot();
            SpawnerData data = this.module.getStorage().get(holder.locationKey);
            if (data == null) {
               player.closeInventory();
            } else {
               if (var7 == holder.previousSlot) {
                  this.module.getConfig().getSound("previous-page").play(player);
                  this.reopen(player, holder, holder.page - 1);
               } else if (var7 == holder.nextSlot) {
                  this.module.getConfig().getSound("next-page").play(player);
                  this.reopen(player, holder, holder.page + 1);
               } else if (var7 == holder.refreshSlot) {
                  this.module.getConfig().getSound("refresh").play(player);
                  this.reopen(player, holder, holder.page);
               } else if (var7 == holder.sellAllSlot) {
                  this.sellAll(player, data);
               } else if (var7 == holder.collectExpSlot) {
                  this.collectExp(player, data);
               } else if (var7 == holder.dropItemsSlot) {
                  this.dropAll(player, data);
               } else if (holder.slotToStorageIndex.containsKey(var7)) {
                  this.takeOne(player, data, holder, var7);
               }
            }
         }
      }
   }

   private void reopen(Player player, SpawnerGui.Holder holder, int page) {
      player.openInventory(this.module.getGui().build(player, holder.locationKey, page));
   }

   private void takeOne$locked(Player player, SpawnerData data, SpawnerGui.Holder holder, int slot) {
      int index = holder.slotToStorageIndex.get(slot);
      if (index >= 0 && index < data.getItems().size()) {
         ItemStack stack = data.getItems().get(index);
         Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack[]{stack.clone()});
         if (!leftover.isEmpty()) {
            int added = stack.getAmount() - leftover.values().iterator().next().getAmount();
            if (added <= 0) {
               player.sendMessage(this.module.getConfig().getMessage("inventory-full"));
               return;
            }

            stack.setAmount(stack.getAmount() - added);
         } else {
            data.getItems().remove(index);
         }

         this.module.getStorage().save();
         this.module.getConfig().getSound("collect-items").play(player);
         this.reopen(player, holder, holder.page);
      }
   }

   private void sellAll$locked(Player player, SpawnerData data) {
      MobDefinition mob = this.module.getMobRegistry().get(data.getMobId()).orElse(null);
      if (mob != null && EconomyHook.isPresent()) {
         double total = 0.0;
         List<ItemStack> remaining = new ArrayList<>();

         for (ItemStack stack : data.getItems()) {
            DropEntry drop = mob.findDrop(stack.getType());
            if (drop != null && drop.isSellable()) {
               total += drop.getSellPrice() * stack.getAmount();
            } else {
               remaining.add(stack);
            }
         }

         if (total <= 0.0) {
            player.sendMessage(this.module.getConfig().getMessage("sell-failed"));
            this.module.getConfig().getSound("sell-items").play(player);
         } else if (!EconomyHook.deposit(player, total)) {
            player.sendMessage(this.module.getConfig().getMessage("sell-failed"));
            this.module.getConfig().getSound("sell-items").play(player);
         } else {
            data.getItems().clear();
            data.getItems().addAll(remaining);
            this.module.getStorage().save();
            player.sendMessage(this.module.getConfig().getMessage("sold-items", Map.of("%price%", this.format(total))));
            this.module.getConfig().getSound("sell-items").play(player);
            player.openInventory(this.module.getGui().build(player, data.getLocationKey(), 0));
         }
      } else {
         player.sendMessage(this.module.getConfig().getMessage("sell-failed"));
         this.module.getConfig().getSound("sell-items").play(player);
      }
   }

   private void collectExp$locked(Player player, SpawnerData data) {
      if (data.getExp() > 0) {
         player.giveExp(data.getExp());
         player.sendMessage(this.module.getConfig().getMessage("collected-exp", Map.of("%exp%", String.valueOf(data.getExp()))));
         data.setExp(0);
         this.module.getStorage().save();
         this.module.getConfig().getSound("collect-exp").play(player);
         player.openInventory(this.module.getGui().build(player, data.getLocationKey(), 0));
      }
   }

   private void dropAll$locked(Player player, SpawnerData data) {
      if (data.getItems().isEmpty()) {
         player.sendMessage(this.module.getConfig().getMessage("nothing-to-drop"));
      } else {
         Location dropLocation = SpawnerBlockListener.locationOf(data.getLocationKey());
         if (dropLocation == null) {
            dropLocation = player.getLocation();
         }

         int dropped = data.getItems().size();

         for (ItemStack stack : data.getItems()) {
            DarkGuards.drop(dropLocation.getWorld(), dropLocation, stack);
         }

         data.getItems().clear();
         this.module.getStorage().save();
         player.sendMessage(this.module.getConfig().getMessage("dropped-items", Map.of("%amount%", String.valueOf(dropped))));
         this.module.getConfig().getSound("drop-items").play(player);
         player.openInventory(this.module.getGui().build(player, data.getLocationKey(), 0));
      }
   }

   private String format(double value) {
      return value == Math.floor(value) ? String.valueOf((long)value) : String.format("%.2f", value);
   }

   private void takeOne(Player var1, SpawnerData var2, SpawnerGui.Holder var3, int var4) {
      synchronized (SpawnerData.class) {
         this.takeOne$locked(var1, var2, var3, var4);
      }
   }

   private void sellAll(Player var1, SpawnerData var2) {
      synchronized (SpawnerData.class) {
         this.sellAll$locked(var1, var2);
      }
   }

   private void collectExp(Player var1, SpawnerData var2) {
      synchronized (SpawnerData.class) {
         this.collectExp$locked(var1, var2);
      }
   }

   private void dropAll(Player var1, SpawnerData var2) {
      synchronized (SpawnerData.class) {
         this.dropAll$locked(var1, var2);
      }
   }
}
