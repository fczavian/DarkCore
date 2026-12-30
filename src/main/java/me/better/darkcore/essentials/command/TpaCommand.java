package me.better.darkcore.essentials.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.TpaSound;
import me.better.darkcore.essentials.gui.TpaMenuGui;
import me.better.darkcore.essentials.service.TeleportService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class TpaCommand implements CommandExecutor, TabCompleter {
   private final EssentialsModule module;

   public TpaCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         String name = command.getName().toLowerCase();
         switch (name) {
            case "tpa":
               this.sendRequest(player, args, false);
               break;
            case "tpahere":
               this.sendRequest(player, args, true);
               break;
            case "tpaccept":
               this.accept(player, args);
               break;
            case "tpdeny":
               this.deny(player, args);
               break;
            case "tptoggle":
               this.toggle(player);
               break;
            default:
               return false;
         }

         return true;
      } else {
         sender.sendMessage(this.module.getMessages().get("player-only"));
         return true;
      }
   }

   private void sendRequest(Player sender, String[] args, boolean here) {
      if (args.length < 1) {
         TpaSound.ERROR.play(sender);
         sender.sendMessage(this.module.getMessages().get("invalid-usage", Map.of("%usage%", "/" + (here ? "tpahere" : "tpa") + " <player>")));
      } else {
         Player target = this.module.visiblePlayer(sender, args[0]);
         if (target != null && target.isOnline() && this.module.canView(target, sender)) {
            if (target.getUniqueId().equals(sender.getUniqueId())) {
               TpaSound.ERROR.play(sender);
               sender.sendMessage(this.module.getMessages().get("tpa-self"));
            } else {
               sender.openInventory(this.module.getTpaMenuGui().build(here ? TpaMenuGui.Kind.TPAHERE : TpaMenuGui.Kind.TPA, sender, target, here));
            }
         } else {
            TpaSound.ERROR.play(sender);
            sender.sendMessage(this.module.getMessages().get("player-not-found", Map.of("%player%", args[0])));
         }
      }
   }

   private void accept(Player receiver, String[] args) {
      TeleportService.TpaRequest request = this.module.getTeleportService().getRequest(receiver.getUniqueId());
      if (request == null || args.length > 0 && !request.token().equals(args[0])) {
         TpaSound.ERROR.play(receiver);
         receiver.sendMessage(this.module.getMessages().get("tpa-no-pending"));
      } else {
         Player requester = Bukkit.getPlayer(request.senderUuid());
         if (requester != null && requester.isOnline() && module.canView(receiver, requester) && module.canView(requester, receiver)) {
            var menu = module.getTpaMenuGui().build(TpaMenuGui.Kind.TPACCEPT, receiver, requester, request.here());
            ((TpaMenuGui.Holder)menu.getHolder()).request = request;
            receiver.openInventory(menu);
         } else {
            TpaSound.ERROR.play(receiver);
            receiver.sendMessage(this.module.getMessages().get("tpa-no-pending"));
            this.module.getTeleportService().consumeRequest(receiver.getUniqueId(), request);
         }
      }
   }

   private void deny(Player receiver, String[] args) {
      TeleportService.TpaRequest request = this.module.getTeleportService().getRequest(receiver.getUniqueId());
      if (request == null || args.length > 0 && !request.token().equals(args[0]) || !module.getTeleportService().consumeRequest(receiver.getUniqueId(), request)) {
         TpaSound.ERROR.play(receiver);
         receiver.sendMessage(this.module.getMessages().get("tpa-no-pending"));
      } else {
         TpaSound.DECLINE.play(receiver);
         receiver.sendMessage(this.module.getMessages().get("tpa-denied"));
         Player requester = Bukkit.getPlayer(request.senderUuid());
         if (requester != null) {
            TpaSound.DECLINE.play(requester);
            requester.sendMessage(this.module.getMessages().get("tpa-denied-sender", Map.of("%player%", receiver.getName())));
         }
      }
   }

   private void toggle(Player player) {
      boolean now = !this.module.getDataStorage().isAcceptingTeleports(player.getUniqueId());
      this.module.getDataStorage().setAcceptingTeleports(player.getUniqueId(), now);
      if (!now) module.getTeleportService().clearRequest(player.getUniqueId());
      (now ? TpaSound.ACCEPT : TpaSound.DECLINE).play(player);
      player.sendMessage(this.module.getMessages().get(now ? "tptoggle-enabled" : "tptoggle-disabled"));
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1 || !command.getName().equalsIgnoreCase("tpa") && !command.getName().equalsIgnoreCase("tpahere")) {
         return new ArrayList<>();
      } else {
         String partial = args[0].toLowerCase();
         return Bukkit.getOnlinePlayers().stream().filter(p -> module.canView(sender, p))
            .map(Player::getName).filter(n -> n.toLowerCase().startsWith(partial)).collect(Collectors.toList());
      }
   }
}
