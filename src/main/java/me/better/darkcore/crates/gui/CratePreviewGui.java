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
      open(player, crate, 0);
   }

   public void open(Player player, CrateDefinition crate, int requested) {
      File file = this.module.getRegistry().getPreviewFile(crate.getName());
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      String title = ColorUtil.color(yaml.getString("Settings.Title", crate.getName()));
      int size = yaml.getInt("Settings.size", 36);
      size = Math.clamp((size + 8) / 9 * 9, 9, 54);
      CratePreviewGui.Holder holder = new CratePreviewGui.Holder(crate.getName());
      final int layout = size;
      List<Integer> slots = new ArrayList<>(parseSlots(yaml.get("Reward.Slots")).stream()
         .filter(i -> i >= 0 && i < layout).distinct().toList());
      if (slots.isEmpty()) for (int i=0; i<size; i++) slots.add(i);
      ConfigurationSection custom = yaml.getConfigurationSection("Reward.Custom");
      int capacity = (int) slots.stream().filter(i -> custom == null || !custom.isString(i.toString())).count();
      int count = crate.getRewards().size();
      boolean paged = count > capacity;
      if (paged) {
         if (size < 54) size += 9;
         else {
            slots.removeIf(i -> i == 45 || i == 49 || i == 53);
            if (slots.isEmpty()) for (int i=0; i<45; i++) slots.add(i);
            capacity = (int) slots.stream().filter(i -> custom == null || !custom.isString(i.toString())).count();
         }
      }
      int perPage = Math.max(1, slots.size());
      int pages = pageCount(count, capacity, perPage);
      holder.page = Math.clamp(requested, 0, pages-1);
      holder.pages = pages;
      if (paged) title += " §8• " + (holder.page+1) + "/" + pages;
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
                     if (slot >= 0 && slot < layout) {
                        inventory.setItem(slot, item);
                     }
                  }
               }
            }
         }
      }

      List<Integer> rewardSlots = slots;
      boolean showItemLore = yaml.getBoolean("Reward.Show_Item_Lore", false);
      List<String> defaultLore = yaml.getStringList("Reward.Lore.Default");
      ConfigurationSection customSection = holder.page == 0 ? custom : null;
      List<String> rewards = crate.getRewards();
      int rewardIndex = holder.page == 0 ? 0 : capacity + (holder.page-1)*perPage;

      double total = crate.isWeighted() ? Math.max(1.0E-9, rewards.stream().mapToDouble(crate::getChance).sum()) : 1;
      for (int slotx : rewardSlots) {
         if (slotx >= 0 && slotx < size) {
            String encodedCustom = customSection != null ? customSection.getString(String.valueOf(slotx), null) : null;
            ItemStack display;
            if (encodedCustom != null) {
               display = ItemSerializer.deserialize(encodedCustom).clone();
            } else {
               if (rewardIndex >= rewards.size()) {
                  continue;
               }

               String encoded = rewards.get(rewardIndex);
               display = ItemSerializer.deserialize(encoded).clone();
               rewardIndex++;
               if (crate.isWeighted()) {
                  String chance = String.format(java.util.Locale.ROOT, "%.2f", crate.getChance(encoded) * 100.0 / total).replaceAll("\\.?0+$", "") + "%";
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

      if (paged) {
         if (holder.page > 0) inventory.setItem(size-9, ItemBuilder.of(Material.ARROW).name("§ePrevious page").build());
         inventory.setItem(size-5, ItemBuilder.of(Material.BARRIER).name("§cClose").build());
         if (holder.page+1 < pages) inventory.setItem(size-1, ItemBuilder.of(Material.ARROW).name("§eNext page").build());
      }
      player.openInventory(inventory);
   }

   static int pageCount(int count, int first, int perPage) {
      return 1 + (Math.max(0, count-first) + perPage-1)/perPage;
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
      public int page, pages;
      private Inventory inventory;

      public Holder(String crateName) {
         this.crateName = crateName;
      }

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
