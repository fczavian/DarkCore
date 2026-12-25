package me.better.darkcore.essentials.command;

import java.util.Map;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class TrashCommand implements CommandExecutor, Listener {
   private final EssentialsModule module;

   public TrashCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player player) {
         TrashCommand.Holder holder = new TrashCommand.Holder();
         String title = this.module.getMessages().getRawOrDefault("trash-title", "&8ᴛʀᴀѕʜ");
         Inventory inventory = Bukkit.createInventory(holder, 54, title);
         holder.inventory = inventory;
         player.openInventory(inventory);
         return true;
      } else {
         sender.sendMessage(this.module.getMessages().getOrDefault("players-only", "&fOnly players can do this.", Map.of()));
         return true;
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent event) {
      if (event.getInventory().getHolder() instanceof TrashCommand.Holder) {
         int deleted = 0;

         for (ItemStack item : event.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
               deleted += item.getAmount();
            }
         }

         event.getInventory().clear();
         if (deleted > 0) {
            event.getPlayer()
               .sendMessage(
                  this.module.getMessages().getOrDefault("trash-deleted", "&fDeleted &#FF003E%amount% &fitem(s).", Map.of("%amount%", String.valueOf(deleted)))
               );
         }
      }
   }

   public static class Holder implements InventoryHolder {
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
