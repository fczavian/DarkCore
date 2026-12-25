package me.better.darkcore.kits.gui;

import java.io.File;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class KitPreviewGui {
   private final KitModule module;
   private final File file;

   public KitPreviewGui(KitModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("kits/menu/preview.yml"));
   }

   public Inventory build(Player viewer, Kit kit) {
      return this.build(viewer, kit, null);
   }

   public Inventory build(Player viewer, Kit kit, String returnCategory) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      int size = Math.max(9, (yaml.getInt("size", 45) + 8) / 9 * 9);
      String title = ColorUtil.color(yaml.getString("title", "Preview %kit%").replace("%kit%", kit.getDisplayName()));
      KitPreviewGui.Holder holder = new KitPreviewGui.Holder();
      holder.returnCategory = returnCategory;
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      ItemStack[] contents = kit.getContents();

      for (int i = 0; i < contents.length && i < size; i++) {
         inventory.setItem(i, contents[i]);
      }

      ItemStack[] armor = kit.getArmor();
      int armorBase = 36;

      for (int i = 0; i < armor.length && armorBase + i < size; i++) {
         inventory.setItem(armorBase + i, armor[i]);
      }

      if (kit.getOffhand() != null && armorBase + 4 < size) {
         inventory.setItem(armorBase + 4, kit.getOffhand());
      }

      if (yaml.getBoolean("back.enabled", true)) {
         int backSlot = yaml.getInt("back.slot", size - 1);
         if (backSlot >= 0 && backSlot < size) {
            Material material = Material.matchMaterial(yaml.getString("back.material", "BARRIER"));
            ItemStack back = ItemBuilder.of(material != null ? material : Material.BARRIER)
               .name(yaml.getString("back.name", "&cBack"))
               .lore(yaml.getStringList("back.lore"))
               .build();
            inventory.setItem(backSlot, back);
            holder.backSlot = backSlot;
         }
      }

      return inventory;
   }

   public static class Holder implements InventoryHolder {
      public int backSlot = -1;
      public String returnCategory;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
