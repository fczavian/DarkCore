package me.better.darkcore.spawner.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.spawner.model.DropEntry;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.spawner.model.SpawnerData;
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
import org.bukkit.inventory.meta.ItemMeta;

public class SpawnerGui {
   private final SpawnerModule module;
   private final File file;

   public SpawnerGui(SpawnerModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("spawners/gui.yml"));
   }

   public Inventory build(Player viewer, String locationKey, int page) {
      SpawnerData data = this.module.getStorage().get(locationKey);
      if (data == null) {
         return null;
      } else {
         MobDefinition mob = this.module.getMobRegistry().get(data.getMobId()).orElse(null);
         YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
         int size = Math.max(9, (yaml.getInt("size", 54) + 8) / 9 * 9);
         int start = Math.max(0, Math.min(size - 1, yaml.getInt("items-area.start", 9)));
         int end = Math.max(start, Math.min(size - 1, yaml.getInt("items-area.end", 44)));
         int pageSize = end - start + 1;
         List<Integer> order = this.buildViewOrder(data);
         int maxPage = Math.max(1, (int)Math.ceil((double)order.size() / pageSize));
         int clampedPage = Math.max(0, Math.min(page, maxPage - 1));
         Map<String, String> titlePlaceholders = new HashMap<>();
         titlePlaceholders.put("%mob_name%", mob != null ? mob.getName() : data.getMobId());
         titlePlaceholders.put("%spawner_amount%", String.valueOf(data.getAmount()));
         String title = ColorUtil.color(this.applyPlaceholders(yaml.getString("title", "Spawner"), titlePlaceholders));
         SpawnerGui.Holder holder = new SpawnerGui.Holder();
         holder.viewer = viewer.getUniqueId();
         holder.record = data;
         holder.revision = data.revision();
         holder.locationKey = locationKey;
         holder.page = clampedPage;
         holder.maxPage = maxPage;
         Inventory inventory = Bukkit.createInventory(holder, size, title);
         holder.inventory = inventory;
         if (yaml.getBoolean("filler.enabled", true)) {
            this.fillSlots(
               inventory,
               size,
               yaml.getIntegerList("filler.slots"),
               yaml.getString("filler.material", "BLACK_STAINED_GLASS_PANE"),
               yaml.getString("filler.name", " "),
               List.of()
            );
         }

         List<String> itemLore = yaml.getStringList("items-area.lore");
         int itemStart = clampedPage * pageSize;

         for (int i = 0; i < pageSize && itemStart + i < order.size(); i++) {
            int storageIndex = order.get(itemStart + i);
            ItemStack original = data.getItems().get(storageIndex);
            ItemStack display = original.clone();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
               List<String> lore = new ArrayList<>();
               if (meta.hasLore() && meta.getLore() != null) {
                  lore.addAll(meta.getLore());
               }

               for (String line : itemLore) {
                  lore.add(ColorUtil.color(line));
               }

               meta.setLore(lore);
               display.setItemMeta(meta);
            }

            int slot = start + i;
            inventory.setItem(slot, display);
            holder.slotToStorageIndex.put(slot, storageIndex);
         }

         holder.previousSlot = this.placeButton(inventory, yaml, size, "previous_page", Map.of());
         holder.nextSlot = this.placeButton(inventory, yaml, size, "next_page", Map.of());
         holder.refreshSlot = this.placeButton(inventory, yaml, size, "refresh", Map.of());
         holder.dropItemsSlot = this.placeButton(inventory, yaml, size, "drop_items", Map.of());
         Map<String, String> sellPlaceholders = new HashMap<>();
         sellPlaceholders.put("%slots_used%", String.valueOf(data.getItems().size()));
         sellPlaceholders.put("%slots_max%", String.valueOf(mob != null ? mob.slotsFor(data.getAmount()) : data.getItems().size()));
         sellPlaceholders.put("%sell_price%", this.format(this.totalSellValue(data, mob)));
         holder.sellAllSlot = this.placeButton(inventory, yaml, size, "sell_all", sellPlaceholders);
         Map<String, String> expPlaceholders = Map.of("%exp_amount%", String.valueOf(data.getExp()));
         holder.collectExpSlot = this.placeButton(inventory, yaml, size, "collect_exp", expPlaceholders);
         return inventory;
      }
   }

   private List<Integer> buildViewOrder(SpawnerData data) {
      List<Integer> order = new ArrayList<>();

      for (int i = 0; i < data.getItems().size(); i++) {
         order.add(i);
      }

      return order;
   }

   private double totalSellValue(SpawnerData data, MobDefinition mob) {
      if (mob == null) {
         return 0.0;
      } else {
         double total = 0.0;

         for (ItemStack stack : data.getItems()) {
            DropEntry drop = mob.findDrop(stack.getType());
            if (drop != null && drop.isSellable()) {
               total += drop.getSellPrice() * stack.getAmount();
            }
         }

         return total;
      }
   }

   private int placeButton(Inventory inventory, YamlConfiguration yaml, int size, String key, Map<String, String> placeholders) {
      String path = "buttons." + key;
      if (!yaml.isConfigurationSection(path)) {
         return -1;
      } else {
         int slot = yaml.getInt(path + ".slot", -1);
         if (slot >= 0 && slot < size) {
            String materialName = yaml.getString(path + ".material", "STONE");

            Material material;
            try {
               material = Material.valueOf(materialName.toUpperCase());
            } catch (IllegalArgumentException var14) {
               material = Material.STONE;
            }

            String name = this.applyPlaceholders(yaml.getString(path + ".name", ""), placeholders);
            List<String> lore = new ArrayList<>();

            for (String line : yaml.getStringList(path + ".lore")) {
               lore.add(this.applyPlaceholders(line, placeholders));
            }

            ItemStack item = ItemBuilder.of(material).name(name).lore(lore).build();
            inventory.setItem(slot, item);
            return slot;
         } else {
            return -1;
         }
      }
   }

   private void fillSlots(Inventory inventory, int size, List<Integer> slots, String materialName, String name, List<String> lore) {
      Material material;
      try {
         material = Material.valueOf(materialName.toUpperCase());
      } catch (IllegalArgumentException var11) {
         material = Material.BLACK_STAINED_GLASS_PANE;
      }

      ItemStack filler = ItemBuilder.of(material).name(name).lore(lore).build();

      for (int slot : slots) {
         if (slot >= 0 && slot < size) {
            inventory.setItem(slot, filler);
         }
      }
   }

   private String applyPlaceholders(String input, Map<String, String> placeholders) {
      if (input == null) {
         return "";
      } else {
         String result = input;

         for (Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
         }

         return result;
      }
   }

   private String format(double value) {
      return value == Math.floor(value) ? String.valueOf((long)value) : String.format("%.2f", value);
   }

   public static class Holder implements InventoryHolder {
      public java.util.UUID viewer;
      public SpawnerData record;
      public long revision;
      public String locationKey;
      public int page;
      public int maxPage;
      public boolean replacing;
      public final Map<Integer, Integer> slotToStorageIndex = new HashMap<>();
      public int sellAllSlot = -1;
      public int refreshSlot = -1;
      public int collectExpSlot = -1;
      public int previousSlot = -1;
      public int nextSlot = -1;
      public int dropItemsSlot = -1;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
