package me.better.darkcore.crates.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.crates.CrateDefinition;
import me.better.darkcore.crates.CrateModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemBuilder;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class CratePreviewGui {
   private final CrateModule module;

   public CratePreviewGui(CrateModule module) {
      this.module = module;
   }

   public void open(Player player, CrateDefinition crate) {
      File file = this.module.getRegistry().getPreviewFile(crate.getName());
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      String title = ColorUtil.color(yaml.getString("Settings.Title", crate.getName()));
      int size = yaml.getInt("Settings.size", 36);
      size = Math.max(9, (size + 8) / 9 * 9);
      CratePreviewGui.Holder holder = new CratePreviewGui.Holder(crate.getName());
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      ConfigurationSection content = yaml.getConfigurationSection("Content");
      if (content != null) {
         for (String key : content.getKeys(false)) {
            ConfigurationSection entry = content.getConfigurationSection(key);
            if (entry != null) {
               ItemStack item = this.buildContentItem(entry.getConfigurationSection("Item"));
               if (item != null) {
                  for (int slot : this.parseSlots(entry.get("Slots"))) {
                     if (slot >= 0 && slot < size) {
                        inventory.setItem(slot, item);
                     }
                  }
               }
            }
         }
      }

      List<Integer> rewardSlots = this.parseSlots(yaml.get("Reward.Slots"));
      boolean showItemLore = yaml.getBoolean("Reward.Show_Item_Lore", false);
      List<String> defaultLore = yaml.getStringList("Reward.Lore.Default");
      ConfigurationSection customSection = yaml.getConfigurationSection("Reward.Custom");
      List<String> rewards = crate.getRewards();
      int rewardIndex = 0;

      for (int slotx : rewardSlots) {
         if (slotx >= 0 && slotx < size) {
            String custom = customSection != null ? customSection.getString(String.valueOf(slotx), null) : null;
            ItemStack display;
            if (custom != null) {
               display = ItemSerializer.deserialize(custom).clone();
            } else {
               if (rewardIndex >= rewards.size()) {
                  continue;
               }

               String encoded = rewards.get(rewardIndex);
               display = ItemSerializer.deserialize(encoded).clone();
               rewardIndex++;
               if (crate.isWeighted()) {
                  String chance = String.format(java.util.Locale.ROOT, "%.2f", crate.getChance(encoded) * 100.0 / Math.max(1.0E-9, rewards.stream().mapToDouble(crate::getChance).sum())).replaceAll("\\.?0+$", "") + "%";
                  List<String> lore = new ArrayList<>();
                  for (String line : defaultLore) {
                     lore.add(line.replace("%rarity%", crate.getRarityName(encoded)).replace("%chance%", chance));
                  }
                  this.applyPreviewLore(display, showItemLore, lore);
                  inventory.setItem(slotx, display);
                  continue;
               }
            }

            this.applyPreviewLore(display, showItemLore, defaultLore);
            inventory.setItem(slotx, display);
         }
      }

      player.openInventory(inventory);
   }

   private void applyPreviewLore(ItemStack item, boolean showItemLore, List<String> defaultLore) {
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         List<String> lore = new ArrayList<>();
         if (showItemLore && meta.hasLore() && meta.getLore() != null) {
            lore.addAll(meta.getLore());
         }

         for (String line : defaultLore) {
            lore.add(ColorUtil.color(line));
         }

         meta.setLore(lore);
         item.setItemMeta(meta);
      }
   }

   private ItemStack buildContentItem(ConfigurationSection itemSection) {
      if (itemSection == null) {
         return null;
      } else {
         String materialName = itemSection.getString("Material", "STONE");

         Material material;
         try {
            material = Material.valueOf(materialName.toUpperCase());
         } catch (IllegalArgumentException var5) {
            material = Material.STONE;
         }

         return ItemBuilder.of(material).name(itemSection.getString("Name", "")).lore(itemSection.getStringList("Lore")).build();
      }
   }

   private List<Integer> parseSlots(Object raw) {
      List<Integer> slots = new ArrayList<>();
      if (raw == null) {
         return slots;
      } else {
         String text = String.valueOf(raw);

         for (String part : text.split(",")) {
            part = part.trim();
            if (!part.isEmpty()) {
               try {
                  slots.add(Integer.parseInt(part));
               } catch (NumberFormatException var9) {
               }
            }
         }

         return slots;
      }
   }

   public static class Holder implements InventoryHolder {
      public final String crateName;
      private Inventory inventory;

      public Holder(String crateName) {
         this.crateName = crateName;
      }

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
