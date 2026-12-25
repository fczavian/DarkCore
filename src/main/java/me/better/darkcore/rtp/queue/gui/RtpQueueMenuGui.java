package me.better.darkcore.rtp.queue.gui;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import me.better.darkcore.rtp.queue.RtpQueueModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class RtpQueueMenuGui {
   private final RtpQueueModule module;
   private final File file;

   public RtpQueueMenuGui(RtpQueueModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("rtp/rtp-queue-menu.yml"));
   }

   public Inventory build(Player viewer) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      int size = Math.max(9, (yaml.getInt("gui.size", 27) + 8) / 9 * 9);
      String title = ColorUtil.color(yaml.getString("gui.title", "World Selection"));
      RtpQueueMenuGui.Holder holder = new RtpQueueMenuGui.Holder();
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      if (yaml.isConfigurationSection("gui.filler")) {
         Material material = this.matchMaterial(yaml.getString("gui.filler.material", "BLACK_STAINED_GLASS_PANE"));
         ItemStack filler = ItemBuilder.of(material).name(yaml.getString("gui.filler.name", "&f")).build();

         for (int slot : yaml.getIntegerList("gui.filler.slots")) {
            if (slot >= 0 && slot < size) {
               inventory.setItem(slot, filler);
            }
         }
      }

      if (!yaml.isConfigurationSection("gui.buttons")) {
         return inventory;
      } else {
         for (String key : yaml.getConfigurationSection("gui.buttons").getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection("gui.buttons." + key);
            if (section != null) {
               int slotx = section.getInt("slot", -1);
               if (slotx >= 0 && slotx < size) {
                  Material material = this.matchMaterial(section.getString("material", "STONE"));
                  ItemStack item = ItemBuilder.of(material).name(section.getString("name", "&f")).lore(section.getStringList("lore")).build();
                  inventory.setItem(slotx, item);
                  String action = section.getString("action");
                  if (action != null) {
                     holder.slotToAction.put(slotx, action);
                  }
               }
            }
         }

         return inventory;
      }
   }

   private Material matchMaterial(String name) {
      Material material = Material.matchMaterial(name);
      return material != null ? material : Material.STONE;
   }

   public static class Holder implements InventoryHolder {
      public final Map<Integer, String> slotToAction = new HashMap<>();
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
