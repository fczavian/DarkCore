package me.better.darkcore.essentials.listener;

import java.io.File;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.gui.BaltopGui;
import me.better.darkcore.util.ConfigPaths;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class BaltopGuiListener implements Listener {
   private final EssentialsModule module;

   public BaltopGuiListener(EssentialsModule module) {
      this.module = module;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof BaltopGui.Holder holder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player viewer) {
            File file = new File(this.module.getPlugin().getDataFolder(), ConfigPaths.map("essentials/menus/baltop.yml"));
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            int slot = event.getRawSlot();
            int previousSlot = yaml.getInt("previousButton.slot", -1);
            int nextSlot = yaml.getInt("nextButton.slot", -1);
            if (slot == previousSlot && holder.page > 1) {
               viewer.openInventory(this.module.getBaltopGui().build(viewer, holder.page - 1));
            } else if (slot == nextSlot && holder.page < holder.totalPages) {
               viewer.openInventory(this.module.getBaltopGui().build(viewer, holder.page + 1));
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent event) {
      if (event.getInventory().getHolder() instanceof BaltopGui.Holder) {
         event.setCancelled(true);
      }
   }
}
