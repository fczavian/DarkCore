package me.better.darkcore.essentials.listener;

import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.TpaSound;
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
   public void open(org.bukkit.event.inventory.InventoryOpenEvent event) {
      if (event.getInventory().getHolder() instanceof TpaMenuGui.Holder && event.getPlayer() instanceof Player p)
         TpaSound.OPEN.play(p);
   }

   @EventHandler(ignoreCancelled = true)
   public void drag(org.bukkit.event.inventory.InventoryDragEvent event) {
      if (event.getInventory().getHolder() instanceof TpaMenuGui.Holder) event.setCancelled(true);
   }

   @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
   public void damage(org.bukkit.event.entity.EntityDamageEvent event) {
      if (event.getEntity() instanceof Player p && event.getFinalDamage() > 0
            && p.getOpenInventory().getTopInventory().getHolder() instanceof TpaMenuGui.Holder) {
         p.closeInventory();
         TpaSound.CANCEL.play(p);
      }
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
                  TpaSound.ERROR.play(viewer);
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
      if (!send) TpaSound.CANCEL.play(sender);
      if (send) {
         if (target != null && target.isOnline()) {
            TeleportService service = this.module.getTeleportService();
            if (!module.getDataStorage().isAcceptingTeleports(target.getUniqueId())) {
               TpaSound.ERROR.play(sender);
               sender.sendMessage(module.getMessages().getOrDefault("tpa-disabled", "&cThat player has disabled teleport requests.", Map.of()));
            } else if (service.hasSentRequestTo(sender.getUniqueId(), target.getUniqueId())) {
               TpaSound.ERROR.play(sender);
               sender.sendMessage(this.module.getMessages().get("tpa-already-sent", Map.of("%player%", target.getName())));
            } else {
               var request = service.addRequest(target, sender, here);
               TpaSound.SENT.play(sender);
               TpaSound.RECEIVED.play(target);
               target.sendMessage(this.module.getMessages().get(here ? "tpa-here-received" : "tpa-received", Map.of("%player%", sender.getName())));
               target.sendMessage(Component.text("[Accept]", NamedTextColor.GREEN)
                  .hoverEvent(Component.text("Review the teleport request"))
                  .clickEvent(ClickEvent.runCommand("/tpaccept " + request.token()))
                  .append(Component.text("   [Decline]", NamedTextColor.RED)
                     .hoverEvent(Component.text("Decline this request"))
                     .clickEvent(ClickEvent.runCommand("/tpdeny " + request.token()))));
               sender.sendMessage(this.module.getMessages().get(here ? "tpa-here-sent" : "tpa-sent", Map.of("%player%", target.getName())));

            }
         } else {
            TpaSound.ERROR.play(sender);
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", "?")));
         }
      }
   }

   private void handleAcceptDeny(Player receiver, Player sender, boolean accept, TeleportService.TpaRequest request) {
      TeleportService service = this.module.getTeleportService();
      if (request != null && sender != null && request.senderUuid().equals(sender.getUniqueId())
         && service.consumeRequest(receiver.getUniqueId(), request)) {
         TpaSound response = accept ? TpaSound.ACCEPT : TpaSound.DECLINE;
         response.play(receiver);
         response.play(sender);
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
         TpaSound.ERROR.play(receiver);
         receiver.sendMessage(this.module.getMessages().get("tpa-no-pending"));
      }
   }
}
