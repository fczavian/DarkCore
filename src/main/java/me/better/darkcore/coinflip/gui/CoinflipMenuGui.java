package me.better.darkcore.coinflip.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.coinflip.CoinflipEntry;
import me.better.darkcore.coinflip.CoinflipModule;
import me.better.darkcore.coinflip.util.SlotUtil;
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
import org.bukkit.inventory.meta.SkullMeta;

public class CoinflipMenuGui {
   private final CoinflipModule module;
   private final File file;

   public CoinflipMenuGui(CoinflipModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("coinflip/coinflip-menu.yml"));
   }

   public Inventory build(Player viewer, int page) {
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      int size = Math.max(9, (yaml.getInt("gui.size", 54) + 8) / 9 * 9);
      List<Integer> itemSlots = SlotUtil.parse(yaml.get("gui.coinflip-item.slots"));
      int pageSize = Math.max(1, itemSlots.size());
      List<CoinflipEntry> entries = this.module.getService().getWaitingEntries();
      int maxPage = Math.max(1, (int)Math.ceil((double)entries.size() / pageSize));
      int clampedPage = Math.max(0, Math.min(page, maxPage - 1));
      String title = ColorUtil.color(
         yaml.getString("gui.title", "Coinflip Menu").replace("<page>", String.valueOf(clampedPage + 1)).replace("<page_max>", String.valueOf(maxPage))
      );
      CoinflipMenuGui.Holder holder = new CoinflipMenuGui.Holder();
      holder.page = clampedPage;
      holder.maxPage = maxPage;
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      this.fillSlots(
         inventory,
         size,
         SlotUtil.parse(yaml.get("gui.filler.slots")),
         yaml.getString("gui.filler.material", "BLACK_STAINED_GLASS_PANE"),
         yaml.getString("gui.filler.display-name", "&f"),
         yaml.getStringList("gui.filler.lore")
      );
      int start = clampedPage * pageSize;

      for (int i = 0; i < pageSize && start + i < entries.size(); i++) {
         CoinflipEntry entry = entries.get(start + i);
         int slot = itemSlots.get(i);
         inventory.setItem(slot, this.buildCoinflipItem(yaml, entry));
         holder.slotEntryIds.put(slot, entry.getId());
      }

      if (yaml.isConfigurationSection("gui.stats-item")) {
         int statsSlot = yaml.getInt("gui.stats-item.slot", -1);
         if (statsSlot >= 0 && statsSlot < size) {
            inventory.setItem(statsSlot, this.buildStatsItem(yaml, viewer));
            holder.statsSlot = statsSlot;
         }
      }

      holder.nextSlot = this.placeNav(inventory, yaml, size, "next-page");
      holder.previousSlot = this.placeNav(inventory, yaml, size, "previous-page");
      holder.refreshSlot = this.placeNav(inventory, yaml, size, "refresh");
      return inventory;
   }

   private int placeNav(Inventory inventory, YamlConfiguration yaml, int size, String key) {
      String path = "gui.navigation." + key;
      if (!yaml.isConfigurationSection(path)) {
         return -1;
      } else {
         List<Integer> slots = SlotUtil.parse(yaml.get(path + ".slots"));
         if (slots.isEmpty()) {
            return -1;
         } else {
            int slot = slots.get(0);
            if (slot >= 0 && slot < size) {
               String materialName = yaml.getString(path + ".material", "STONE");

               Material material;
               try {
                  material = Material.valueOf(materialName.toUpperCase());
               } catch (IllegalArgumentException var11) {
                  material = Material.STONE;
               }

               ItemStack item = ItemBuilder.of(material).name(yaml.getString(path + ".display-name", "")).lore(yaml.getStringList(path + ".lore")).build();
               inventory.setItem(slot, item);
               return slot;
            } else {
               return -1;
            }
         }
      }
   }

   private ItemStack buildCoinflipItem(YamlConfiguration yaml, CoinflipEntry entry) {
      Map<String, String> placeholders = new HashMap<>();
      placeholders.put("<creator>", entry.getCreatorName());
      placeholders.put("<amount>", this.format(entry.getAmount()));
      placeholders.put("<creator_wins>", String.valueOf(this.module.getStats().getWins(entry.getCreator())));
      placeholders.put("<creator_losses>", String.valueOf(this.module.getStats().getLosses(entry.getCreator())));
      placeholders.put("<creator_total_profit>", this.format(this.module.getStats().getTotalProfit(entry.getCreator())));
      placeholders.put("<creator_total_loss>", this.format(this.module.getStats().getTotalLoss(entry.getCreator())));
      String name = this.applyPlaceholders(yaml.getString("gui.coinflip-item.display-name", "&f"), placeholders);
      List<String> lore = new ArrayList<>();

      for (String line : yaml.getStringList("gui.coinflip-item.lore")) {
         lore.add(this.applyPlaceholders(line, placeholders));
      }

      Material material = Material.PLAYER_HEAD;
      ItemStack item;
      if (this.module.getConfig().isUsePlayerHeads()) {
         item = new ItemStack(material);
         if (item.getItemMeta() instanceof SkullMeta skullMeta) {
            skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(entry.getCreator()));
            item.setItemMeta(skullMeta);
         }

         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(ColorUtil.color(name));
            List<String> colored = new ArrayList<>();

            for (String line : lore) {
               colored.add(ColorUtil.color(line));
            }

            meta.setLore(colored);
            item.setItemMeta(meta);
         }
      } else {
         item = ItemBuilder.of(Material.PAPER).name(name).lore(lore).build();
      }

      return item;
   }

   private ItemStack buildStatsItem(YamlConfiguration yaml, Player viewer) {
      Map<String, String> placeholders = new HashMap<>();
      placeholders.put("<wins>", String.valueOf(this.module.getStats().getWins(viewer.getUniqueId())));
      placeholders.put("<losses>", String.valueOf(this.module.getStats().getLosses(viewer.getUniqueId())));
      placeholders.put("<total_profit>", this.format(this.module.getStats().getTotalProfit(viewer.getUniqueId())));
      placeholders.put("<total_loss>", this.format(this.module.getStats().getTotalLoss(viewer.getUniqueId())));
      String materialName = yaml.getString("gui.stats-item.material", "GLOBE_BANNER_PATTERN");

      Material material;
      try {
         material = Material.valueOf(materialName.toUpperCase());
      } catch (IllegalArgumentException var10) {
         material = Material.GLOBE_BANNER_PATTERN;
      }

      String name = this.applyPlaceholders(yaml.getString("gui.stats-item.display-name", "&fStats"), placeholders);
      List<String> lore = new ArrayList<>();

      for (String line : yaml.getStringList("gui.stats-item.lore")) {
         lore.add(this.applyPlaceholders(line, placeholders));
      }

      return ItemBuilder.of(material).name(name).lore(lore).build();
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

   private String format(double amount) {
      return amount == Math.floor(amount) ? String.valueOf((long)amount) : String.format("%.2f", amount);
   }

   public static class Holder implements InventoryHolder {
      public int page;
      public int maxPage;
      public final Map<Integer, Integer> slotEntryIds = new HashMap<>();
      public int statsSlot = -1;
      public int nextSlot = -1;
      public int previousSlot = -1;
      public int refreshSlot = -1;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
