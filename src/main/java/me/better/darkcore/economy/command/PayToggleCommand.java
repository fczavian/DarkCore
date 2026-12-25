package me.better.darkcore.economy.command;

import java.util.List;
import me.better.darkcore.economy.EconomyModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class PayToggleCommand extends Command {
   private final EconomyModule module;

   public PayToggleCommand(EconomyModule module) {
      super("paytoggle", "Toggle whether other players can pay you.", "/paytoggle", List.of("togglepay"));
      this.module = module;
      this.setPermission("darkcore.economy.pay");
   }

   public boolean execute(CommandSender sender, String commandLabel, String[] args) {
      if (sender instanceof Player player) {
         if (!this.testPermissionSilent(sender)) {
            sender.sendMessage(this.module.getMessages().get("No_Permission_Use"));
            return true;
         } else {
            boolean accepting = !this.module.getPayToggleStorage().isAccepting(player.getUniqueId());
            this.module.getPayToggleStorage().setAccepting(player.getUniqueId(), accepting);
            sender.sendMessage(this.module.getMessages().get(accepting ? "PayToggle_Enabled" : "PayToggle_Disabled"));
            return true;
         }
      } else {
         sender.sendMessage(this.module.getMessages().get("Only_Players"));
         return true;
      }
   }

   public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
      return List.of();
   }
}
