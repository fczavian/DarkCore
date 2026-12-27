package me.better.darkcore.essentials.listener;

import java.util.Map;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.gui.TpaMenuGui;
import me.better.darkcore.essentials.service.TeleportService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public class TpaGuiListener implements Listener {
   private final EssentialsModule module;

   public TpaGuiListener(EssentialsModule module) {
      this.module = module;
   }

   @EventHandler(ignoreCancelled = true)
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof TpaMenuGui.Holder holder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player viewer && viewer.getUniqueId().equals(holder.viewerUuid)) {
            int slot = event.getRawSlot();
            if (slot < 0 || slot >= event.getInventory().getSize() || slot != holder.positiveSlot && slot != holder.negativeSlot) return;
            boolean positive = slot == holder.positiveSlot;
            me.better.darkcore.util.FoliaTasks.entity(module.getPlugin(), viewer, () -> {
               if (viewer.getOpenInventory().getTopInventory().getHolder() != holder) return;
               viewer.closeInventory();
               Player other = Bukkit.getPlayer(holder.otherUuid);
               if (other != null && (!module.canView(viewer, other) || !module.canView(other, viewer))) {
                  viewer.sendMessage(module.getMessages().get("tpa-no-pending"));
                  return;
               }
               switch (holder.kind) {
                  case TPA:
                  case TPAHERE:
                     this.handleSendCancel(viewer, other, holder.kind == TpaMenuGui.Kind.TPAHERE, positive);
                     break;
                  case TPACCEPT:
                     this.handleAcceptDeny(viewer, other, positive, holder.request);
               }
            });
         }
      }
   }

   private void handleSendCancel(Player sender, Player target, boolean here, boolean send) {
      if (send) {
         if (target != null && target.isOnline()) {
            TeleportService service = this.module.getTeleportService();
            if (!module.getDataStorage().isAcceptingTeleports(target.getUniqueId())) {
               sender.sendMessage(module.getMessages().getOrDefault("tpa-disabled", "&cThat player has disabled teleport requests.", Map.of()));
            } else if (service.hasSentRequestTo(sender.getUniqueId(), target.getUniqueId())) {
               sender.sendMessage(this.module.getMessages().get("tpa-already-sent", Map.of("%player%", target.getName())));
            } else {
               service.addRequest(target, sender, here);
               sender.sendMessage(this.module.getMessages().get(here ? "tpa-here-sent" : "tpa-sent", Map.of("%player%", target.getName())));
               target.sendMessage(this.module.getMessages().get(here ? "tpa-here-received" : "tpa-received", Map.of("%player%", sender.getName())));
            }
         } else {
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", "?")));
         }
      }
   }

   private void handleAcceptDeny(Player receiver, Player sender, boolean accept, TeleportService.TpaRequest request) {
      TeleportService service = this.module.getTeleportService();
      if (request != null && sender != null && request.senderUuid().equals(sender.getUniqueId())
         && service.consumeRequest(receiver.getUniqueId(), request)) {
         if (!accept) {
            receiver.sendMessage(this.module.getMessages().get("tpa-denied"));
            sender.sendMessage(this.module.getMessages().get("tpa-denied-sender", Map.of("%player%", receiver.getName())));
         } else {
            receiver.sendMessage(this.module.getMessages().get("tpa-accepted"));
            sender.sendMessage(this.module.getMessages().get("tpa-accepted-sender", Map.of("%player%", receiver.getName())));
            if (request.here()) {
               service.teleportWithDelay(receiver, sender);
            } else {
               service.teleportWithDelay(sender, receiver);
            }
         }
      } else {
         receiver.sendMessage(this.module.getMessages().get("tpa-no-pending"));
      }
   }
}
