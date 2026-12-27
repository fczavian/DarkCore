package me.better.darkcore.spawner.listener;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.protection.LandAccess.Action;
import me.better.darkcore.spawner.SpawnerAccess;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.spawner.gui.SpawnerGui;
import me.better.darkcore.spawner.gui.SpawnerBrowser;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.spawner.storage.SpawnerStorage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.Damageable;

public class SpawnerGuiListener implements Listener {
   private final SpawnerModule module;
   private final SpawnerStorage storage;

   public SpawnerGuiListener(SpawnerModule module) {
      this.module = module;
      this.storage = module.getStorage();
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onOpen(InventoryOpenEvent event) {
      if (event.getInventory().getHolder() instanceof SpawnerGui.Holder h
         && (!(event.getPlayer() instanceof Player p) || !valid(p, h))) event.setCancelled(true);
   }

   @EventHandler
   public void onClose(InventoryCloseEvent event) {
      if (event.getInventory().getHolder() instanceof SpawnerGui.Holder h && !h.replacing
         && event.getPlayer() instanceof Player player && player.getUniqueId().equals(h.viewer)) {
         module.getConfig().getSound("spawner-close").play(player);
      }
   }

   private boolean valid(Player player, SpawnerGui.Holder h) {
      return module.getStorage() == storage && player.getUniqueId().equals(h.viewer)
         && storage.get(h.locationKey) == h.record && SpawnerAccess.allowed(module, player, h.record, Action.STORAGE);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onClick(InventoryClickEvent event) {
      if (event.getView().getTopInventory().getHolder() instanceof SpawnerBrowser browser) {
         browser.click(module, event);
         return;
      }
      if (!(event.getView().getTopInventory().getHolder() instanceof SpawnerGui.Holder h)) return;
      boolean cancelled = event.isCancelled();
      event.setCancelled(true);
      if (cancelled || !(event.getWhoClicked() instanceof Player player)
         || event.getClickedInventory() != event.getView().getTopInventory()
         || (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT)) return;
      int slot = event.getRawSlot();
      // Leave the click transaction before replacing the inventory or starting a transfer.
      player.getScheduler().run(module.getPlugin(), task -> handle(player, h, slot), null);
   }

   private void handle(Player p, SpawnerGui.Holder h, int slot) {
      if (p.getOpenInventory().getTopInventory().getHolder() != h) return;
      SpawnerData data = h.record;
      if (data != null && data.getPending() != null) return;
      if (!valid(p, h)) {
         p.closeInventory();
         return;
      }
      if (slot == h.previousSlot || slot == h.nextSlot || slot == h.refreshSlot || h.revision != data.revision()) {
         int offset = slot == h.previousSlot ? -1 : slot == h.nextSlot ? 1 : 0;
         module.getConfig().getSound(offset < 0 ? "previous-page" : offset > 0 ? "next-page" : "refresh").play(p);
         reopen(p, h, h.page + offset);
         return;
      }
      String kind;
      if (slot == h.sellAllSlot) kind = "sale";
      else if (slot == h.collectExpSlot) kind = "xp";
      else if (slot == h.dropItemsSlot) kind = "collect";
      else if (h.slotToStorageIndex.containsKey(slot)) kind = "take";
      else return;
      var location = SpawnerBlockListener.locationOf(data.getLocationKey());
      String claim = me.better.darkcore.protection.LandAccess.claimIdentity(location);
      if (claim == null) return;
      String ticket = UUID.randomUUID() + " " + kind + " " + p.getUniqueId() + " slot=" + slot;
      data.setPending(ticket);
      Runnable abort = () -> {
         if (ticket.equals(data.getPending())) {
            data.setPending(null);
            storage.save();
         }
      };
      storage.checkpoint().whenComplete((saved, error) -> {
         if (error != null || !Boolean.TRUE.equals(saved)) {
            abort.run();
            return;
         }
         if (p.getScheduler().run(module.getPlugin(), task -> {
            if (!ticket.equals(data.getPending()) || module.getStorage() != storage) return;
            if (p.getOpenInventory().getTopInventory().getHolder() != h || data.revision() != h.revision
               || !SpawnerAccess.allowed(module, p, data, Action.STORAGE, ticket)
               || !claim.equals(me.better.darkcore.protection.LandAccess.claimIdentity(location))) {
               abort.run();
               if (p.getOpenInventory().getTopInventory().getHolder() == h) p.closeInventory();
               return;
            }
            try {
               data.setPending(ticket);
               if (slot == h.sellAllSlot) sell(p, data);
               else if (slot == h.collectExpSlot) collectExp(p, data);
               else if (slot == h.dropItemsSlot) collect(p, data, null);
               else collect(p, data, h.slotToStorageIndex.get(slot));
               data.changed();
               data.setPending(null);
            } catch (RuntimeException | LinkageError failure) {
               module.getPlugin().getLogger().log(Level.SEVERE, "Uncertain spawner transfer, locked " + ticket, failure);
               p.closeInventory();
               return;
            }
            storage.save();
            reopen(p, h, h.page);
         }, abort) == null) abort.run();
      });
   }

   private void reopen(Player p, SpawnerGui.Holder h, int page) {
      if (!valid(p, h)) {
         p.closeInventory();
         return;
      }
      // Rebuilding this menu fires a close event for its old inventory.
      h.replacing = true;
      try {
         p.openInventory(module.getGui().build(p, h.locationKey, page));
      } finally {
         h.replacing = false;
      }
   }

   private void collect(Player player, SpawnerData data, Integer index) {
      // Never leave another player's private items on the ground. Retain all overflow.
      int transferred = 0;
      var items = data.getItems();
      for (int i = items.size() - 1; i >= 0; i--) {
         if (index != null && i != index) continue;
         ItemStack stack = items.get(i);
         int left = player.getInventory().addItem(stack.clone()).values().stream().mapToInt(ItemStack::getAmount).sum();
         transferred += stack.getAmount() - left;
         synchronized (SpawnerData.class) {
            if (left == 0) items.remove(i);
            else stack.setAmount(left);
         }
      }
      if (transferred == 0) {
         player.sendMessage(module.getConfig().getMessage(items.isEmpty() ? "nothing-to-drop" : "inventory-full"));
         module.getConfig().getSound("error").play(player);
      } else {
         module.getConfig().getSound(index == null ? "drop-items" : "collect-items").play(player);
      }
   }

   private void sell(Player player, SpawnerData data) {
      var mob = module.getMobRegistry().get(data.getMobId()).orElseThrow();
      List<ItemStack> sold = new java.util.ArrayList<>();
      double total = 0;
      for (ItemStack stack : data.getItems()) {
         var drop = mob.findDrop(stack.getType());
         if (drop != null && drop.isSellable() && drop.getSellPrice() > 0) {
            total += drop.getSellPrice() * stack.getAmount();
            sold.add(stack);
         }
      }
      if (!Double.isFinite(total) || total <= 0 || !EconomyHook.deposit(player, total)) {
         player.sendMessage(module.getConfig().getMessage("sell-failed"));
         module.getConfig().getSound("error").play(player);
         return;
      }
      synchronized (SpawnerData.class) {
         data.getItems().removeAll(sold);
      }
      player.sendMessage(module.getConfig().getMessage("sold-items", Map.of("%price%", String.format(java.util.Locale.ROOT, "%.2f", total))));
      module.getConfig().getSound("sell-items").play(player);
   }

   private void collectExp(Player player, SpawnerData data) {
      int amount = data.getExp();
      if (amount <= 0) {
         module.getConfig().getSound("error").play(player);
         return;
      }
      int remaining = amount;
      var inventory = player.getInventory();
      for (var slot : List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD,
                              EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
         if (remaining == 0) break;
         ItemStack item = inventory.getItem(slot);
         if (item == null || !(item.getItemMeta() instanceof Damageable meta) || !meta.hasDamage()) continue;
         int repaired = (int)Math.min(meta.getDamage(), remaining * 2L);
         meta.setDamage(meta.getDamage() - repaired);
         item.setItemMeta(meta);
         inventory.setItem(slot, item);
         remaining -= repaired / 2 + repaired % 2;
      }
      if (remaining > 0) player.giveExp(remaining, false);
      data.setExp(0);
      player.sendMessage(module.getConfig().getMessage("collected-exp", Map.of("%exp%", String.valueOf(amount))));
      module.getConfig().getSound("collect-exp").play(player);
   }
}
