package me.better.darkcore.essentials.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.better.darkcore.DarkCore;
import me.better.darkcore.economy.Currency;
import me.better.darkcore.economy.EconomyModule;
import me.better.darkcore.economy.LeaderboardEntry;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import me.better.darkcore.util.NumberFormatUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

public class BaltopGui {
   public static final String CURRENCY_ID = "money";
   private static final String MENU_PATH = "essentials/menus/baltop.yml";
   private final EssentialsModule module;

   public BaltopGui(EssentialsModule module) {
      this.module = module;
   }

   public Inventory build(Player viewer, int page) {
      File file = new File(this.module.getPlugin().getDataFolder(), ConfigPaths.map("essentials/menus/baltop.yml"));
      if (!file.exists()) {
         this.module.getPlugin().saveResource(ConfigPaths.map("essentials/menus/baltop.yml"), false);
      }

      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      int size = Math.max(9, (yaml.getInt("size", 54) + 8) / 9 * 9);
      List<Integer> itemSlots = yaml.getIntegerList("itemSlots");
      int perPage = Math.max(1, itemSlots.size());
      List<LeaderboardEntry> entries = this.economyModule().map(economy -> economy.getService().getLeaderboard("money")).orElse(List.of());
      Optional<Currency> currency = this.economyModule().flatMap(economy -> economy.getCurrencies().get("money"));
      int totalPages = Math.max(1, (entries.size() + perPage - 1) / perPage);
      int clampedPage = Math.max(1, Math.min(page, totalPages));
      Map<String, String> pagePlaceholders = new HashMap<>();
      pagePlaceholders.put("%page%", String.valueOf(clampedPage));
      pagePlaceholders.put("%pages%", String.valueOf(totalPages));
      double viewerBalance = this.economyModule()
         .flatMap(economy -> economy.getCurrencies().get("money").map(c -> economy.getService().getBalance(viewer.getUniqueId(), c)))
         .orElse(0.0);
      String viewerRank = entries.stream().filter(e -> e.getUuid().equals(viewer.getUniqueId())).findFirst().map(e -> String.valueOf(e.getRank())).orElse("-");
      pagePlaceholders.put("%viewer%", viewer.getName());
      pagePlaceholders.put("%viewerRank%", viewerRank);
      pagePlaceholders.put("%viewerBalance%", NumberFormatUtil.abbreviate(viewerBalance));
      String title = ColorUtil.color(ItemBuilder.placeholders(yaml.getString("title", "Top Balance"), pagePlaceholders));
      BaltopGui.Holder holder = new BaltopGui.Holder(clampedPage, totalPages);
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      this.fillBackground(inventory, yaml, size);
      int startIndex = (clampedPage - 1) * perPage;
      String nameFormat = yaml.getString("entryName", "&e#%rank% &f%player%");
      List<String> entryLore = yaml.getStringList("entryLore");

      for (int i = 0; i < itemSlots.size(); i++) {
         int entryIndex = startIndex + i;
         if (entryIndex >= entries.size()) {
            break;
         }

         inventory.setItem(itemSlots.get(i), this.buildEntryItem(entries.get(entryIndex), currency, nameFormat, entryLore));
      }

      this.placeButton(inventory, yaml, "previousButton", pagePlaceholders, null);
      this.placeButton(inventory, yaml, "pageButton", pagePlaceholders, viewer);
      this.placeButton(inventory, yaml, "nextButton", pagePlaceholders, null);
      return inventory;
   }

   private void fillBackground(Inventory inventory, YamlConfiguration yaml, int size) {
      String materialName = yaml.getString("fillItem.material", "GRAY_STAINED_GLASS_PANE");
      Material material = Material.matchMaterial(materialName);
      ItemStack filler = ItemBuilder.of(material != null ? material : Material.GRAY_STAINED_GLASS_PANE).name(yaml.getString("fillItem.name", " ")).build();

      for (int i = 0; i < size; i++) {
         inventory.setItem(i, filler);
      }
   }

   private ItemStack buildEntryItem(LeaderboardEntry entry, Optional<Currency> currency, String nameFormat, List<String> entryLore) {
      ItemStack item = new ItemStack(Material.PLAYER_HEAD);
      SkullMeta meta = (SkullMeta)item.getItemMeta();
      if (meta == null) {
         return item;
      } else {
         OfflinePlayer owner = Bukkit.getOfflinePlayer(entry.getUuid());
         meta.setOwningPlayer(owner);
         Map<String, String> placeholders = new HashMap<>();
         placeholders.put("%rank%", String.valueOf(entry.getRank()));
         placeholders.put("%player%", entry.getName());
         placeholders.put("%balance%", NumberFormatUtil.abbreviate(entry.getBalance()));
         meta.setDisplayName(ColorUtil.color(ItemBuilder.placeholders(nameFormat, placeholders)));
         List<String> lore = new ArrayList<>();

         for (String line : entryLore) {
            lore.add(ColorUtil.color(ItemBuilder.placeholders(line, placeholders)));
         }

         meta.setLore(lore);
         item.setItemMeta(meta);
         return item;
      }
   }

   private void placeButton(Inventory inventory, YamlConfiguration yaml, String key, Map<String, String> placeholders, Player owner) {
      if (yaml.isConfigurationSection(key)) {
         ConfigurationSection section = yaml.getConfigurationSection(key);
         int slot = section.getInt("slot", -1);
         if (slot >= 0 && slot < inventory.getSize()) {
            Material material = Material.matchMaterial(section.getString("material", "STONE"));
            if (material == null) {
               material = Material.STONE;
            }

            String name = ItemBuilder.placeholders(section.getString("name", ""), placeholders);
            List<String> lore = new ArrayList<>();

            for (String line : section.getStringList("lore")) {
               lore.add(ItemBuilder.placeholders(line, placeholders));
            }

            ItemStack item;
            if (material == Material.PLAYER_HEAD && owner != null) {
               item = new ItemStack(Material.PLAYER_HEAD);
               SkullMeta meta = (SkullMeta)item.getItemMeta();
               if (meta != null) {
                  meta.setOwningPlayer(owner);
                  meta.setDisplayName(ColorUtil.color(name));
                  List<String> coloredLore = new ArrayList<>();

                  for (String line : lore) {
                     coloredLore.add(ColorUtil.color(line));
                  }

                  meta.setLore(coloredLore);
                  item.setItemMeta(meta);
               }
            } else {
               item = ItemBuilder.of(material).name(name).lore(lore).build();
            }

            inventory.setItem(slot, item);
         }
      }
   }

   private Optional<EconomyModule> economyModule() {
      return this.module.getPlugin() instanceof DarkCore core
         ? core.getModuleManager().get("economy").filter(EconomyModule.class::isInstance).map(EconomyModule.class::cast)
         : Optional.empty();
   }

   public static class Holder implements InventoryHolder {
      public final int page;
      public final int totalPages;
      private Inventory inventory;

      public Holder(int page, int totalPages) {
         this.page = page;
         this.totalPages = totalPages;
      }

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
