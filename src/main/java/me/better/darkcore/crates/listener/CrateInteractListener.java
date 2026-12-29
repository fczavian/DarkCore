package me.better.darkcore.crates.listener;

import me.better.darkcore.protection.LandAccess;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import me.better.darkcore.crates.CrateDefinition;
import me.better.darkcore.crates.CrateModule;
import me.better.darkcore.crates.gui.CratePreviewGui;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class CrateInteractListener implements Listener {
   private final CrateModule module;

   public CrateInteractListener(CrateModule var1) {
      this.module = var1;
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onInteract(PlayerInteractEvent var1) {
      Block var2 = var1.getClickedBlock();
      if (var2 != null) {
         if (var1.getAction() == Action.LEFT_CLICK_BLOCK || var1.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Optional var3 = this.module.getRegistry().getByLocation(CrateModule.locationKey(var2));
            if (!var3.isEmpty()) {
               boolean permitted = var1.getHand() == org.bukkit.inventory.EquipmentSlot.HAND
                  && var1.useItemInHand() != org.bukkit.event.Event.Result.DENY
                  && LandAccess.allows(var1.getPlayer(), var2.getLocation(), LandAccess.Action.INTERACT);
               var1.setCancelled(true);
               if (!permitted) return;
               CrateDefinition var4 = (CrateDefinition)var3.get();
               Player var5 = var1.getPlayer();
               if (var1.getAction() == Action.LEFT_CLICK_BLOCK) {
                  this.handlePreview(var5, var4);
               } else {
                  this.handleOpen(var5, var4, var2.getLocation());
               }
            }
         }
      }
   }

   private void handlePreview(Player var1, CrateDefinition var2) {
      if (this.module.tryPreviewCooldown(var1)) {
         this.playSound(var1, "preview-open");
         this.module.getPreviewGui().open(var1, var2);
      }
   }

   private void handleOpen(Player var1, CrateDefinition var2, org.bukkit.Location source) {
      if (this.module.tryOpenCooldown(var1)) {
         String var3 = var2.getKeyName();
         HashMap var4 = new HashMap();
         var4.put("%crate_name%", var2.getName());
         if (var3 != null && !var3.isBlank()) {
            var4.put("%costs%", "1x " + this.module.getKeyRegistry().getDisplayName(var3));
            if (this.module.getKeyCount(var1, var3) <= 0) {
               this.sendLines(var1, "open-no-key", var4);
               this.playSound(var1, "no-key");
            } else if (var2.getRewards().isEmpty()) {
               var1.sendMessage(this.module.getMessages().get("open-no-rewards"));
               this.playSound(var1, "open-fail");
            } else if (this.module.getConfig().isSelection(var2.getName())) {
               RewardPicker.open(this.module, var1, var2, source);
            } else if (var1.getInventory().firstEmpty() == -1) {
               this.sendLines(var1, "open-inventory-full", var4);
               this.playSound(var1, "open-fail");
            } else if (!this.module.consumeKey(var1, var3)) {
               this.sendLines(var1, "open-no-key", var4);
               this.playSound(var1, "no-key");
            } else {
               ItemStack var5 = this.module.rollAndGive(var1, var2);
               if (var5 == null) {
                  this.module.refundKey(var1, var3);
                  var1.sendMessage(this.module.getMessages().get("open-no-rewards"));
                  this.playSound(var1, "open-fail");
               } else {
                  String var6 = var5.getItemMeta() != null && var5.getItemMeta().hasDisplayName() ? var5.getItemMeta().getDisplayName() : var5.getType().name();
                  var4.put("%rewards%", var6);
                  this.sendLines(var1, "open-success", var4);
                  this.playSound(var1, "open-success");
               }
            }
         } else {
            var1.sendMessage(this.module.getMessages().get("open-no-rewards"));
            this.playSound(var1, "open-fail");
         }
      }
   }

   private void sendLines(Player var1, String var2, Map<String, String> var3) {
      for (String var5 : this.module.getMessages().getLines(var2, var3)) {
         var1.sendMessage(var5);
      }
   }

   private void playSound(Player var1, String var2) {
      Sound var3 = this.module.getConfig().getSound(var2);
      if (var3 != null) {
         var1.playSound(var1.getLocation(), var3, 1.0F, 1.0F);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onChoose(InventoryClickEvent var1) {
      if (var1.getView().getTopInventory().getHolder() instanceof RewardPicker var2) {
         var1.setCancelled(true);
         var2.click(this.module, var1);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onDrag(InventoryDragEvent var1) {
      InventoryHolder var2 = var1.getView().getTopInventory().getHolder();
      if (var2 instanceof RewardPicker || var2 instanceof CratePreviewGui.Holder) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onPreviewClick(InventoryClickEvent var1) {

      if (!(var1.getInventory().getHolder() instanceof CratePreviewGui.Holder holder)) return;
      var1.setCancelled(true);
      if (!(var1.getWhoClicked() instanceof Player player) || var1.getClickedInventory() != var1.getInventory()
            || !(var1.isLeftClick() || var1.isRightClick())) return;
      int slot = var1.getRawSlot(), size = var1.getInventory().getSize();
      int change = slot == size-9 && holder.page > 0 ? -1 :
         slot == size-1 && holder.page+1 < holder.pages ? 1 : 0;
      if (change == 0 && (var1.getCurrentItem() == null || var1.getCurrentItem().getType() != Material.BARRIER)) return;
      me.better.darkcore.util.FoliaTasks.entity(module.getPlugin(), player, () -> {
         if (player.getOpenInventory().getTopInventory().getHolder() != holder) return;
         if (change == 0) player.closeInventory();
         else module.getRegistry().get(holder.crateName).ifPresentOrElse(
            crate -> module.getPreviewGui().open(player, crate, holder.page + change), player::closeInventory);
      });
   }
}
