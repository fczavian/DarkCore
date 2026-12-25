package me.better.darkcore.kits.gui;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.kits.util.KitTimeUtil;
import me.better.darkcore.kits.util.SlotUtil;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

public class KitMainMenuGui {
   private final KitModule module;
   private final File file;

   public KitMainMenuGui(KitModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("kits/menu/main.yml"));
   }

   private YamlConfiguration load() {
      return YamlConfiguration.loadConfiguration(this.file);
   }

   public Inventory build(Player viewer) {
      YamlConfiguration yaml = this.load();
      String direct = yaml.getString("open-category", "");
      if (!direct.isEmpty() && yaml.isConfigurationSection("categories." + direct)) {
         // /kits goes straight to this category (no category hub)
         Inventory directMenu = this.buildCategory(viewer, direct);
         if (directMenu != null) {
            return directMenu;
         }
      }

      if (!yaml.isConfigurationSection("categories")) {
         return this.buildLegacy(yaml);
      } else {
         int size = size(yaml.getInt("size", 27));
         KitMainMenuGui.Holder holder = new KitMainMenuGui.Holder();
         Inventory inv = Bukkit.createInventory(holder, size, ColorUtil.color(yaml.getString("title", "Kits")));
         holder.inventory = inv;
         fill(inv, yaml.getConfigurationSection("filler"));
         ConfigurationSection categories = yaml.getConfigurationSection("categories");

         for (String key : categories.getKeys(false)) {
            ConfigurationSection cat = categories.getConfigurationSection(key);
            if (cat != null) {
               int slot = cat.getInt("slot", -1);
               if (slot >= 0 && slot < size) {
                  ItemStack button = ItemBuilder.of(material(cat.getString("mat"), Material.CHEST))
                     .name(cat.getString("name", "&f" + key))
                     .lore(cat.getStringList("lore"))
                     .build();
                  hideTooltipExtras(button);
                  inv.setItem(slot, button);
                  holder.slotToCategory.put(slot, key);
               }
            }
         }

         return inv;
      }
   }

   public boolean opensDirectly(String categoryKey) {
      return categoryKey.equals(this.load().getString("open-category", ""));
   }

   public Inventory buildCategory(Player viewer, String categoryKey) {
      YamlConfiguration yaml = this.load();
      ConfigurationSection cat = yaml.getConfigurationSection("categories." + categoryKey);
      if (cat == null) {
         return null;
      } else {
         int size = size(cat.getInt("size", 27));
         KitMainMenuGui.Holder holder = new KitMainMenuGui.Holder();
         holder.category = categoryKey;
         Inventory inv = Bukkit.createInventory(holder, size, ColorUtil.color(cat.getString("title", categoryKey)));
         holder.inventory = inv;
         fill(inv, yaml.getConfigurationSection("filler"));
         ConfigurationSection kits = cat.getConfigurationSection("kits");
         if (kits != null) {
            for (String key : kits.getKeys(false)) {
               ConfigurationSection entry = kits.getConfigurationSection(key);
               if (entry != null) {
                  int slot = entry.getInt("slot", -1);
                  String kitName = entry.getString("kit", key);
                  if (slot >= 0 && slot < size) {
                     Kit kit = this.module.getRegistry().get(kitName).orElse(null);
                     inv.setItem(slot, this.kitItem(yaml, entry, kit, viewer));
                     holder.slotToKit.put(slot, kitName);
                  }
               }
            }
         }

         ConfigurationSection back = yaml.getConfigurationSection("back");
         int backSlot = back != null ? back.getInt("slot", size - 5) : size - 5;
         if (backSlot >= 0 && backSlot < size) {
            ItemStack item = ItemBuilder.of(material(back != null ? back.getString("mat") : null, Material.BARRIER))
               .name(back != null ? back.getString("name", "&cBack") : "&cBack")
               .lore(back != null ? back.getStringList("lore") : List.of())
               .build();
            inv.setItem(backSlot, item);
            holder.backSlot = backSlot;
         }

         return inv;
      }
   }

   private ItemStack kitItem(YamlConfiguration yaml, ConfigurationSection entry, Kit kit, Player viewer) {
      String color = entry.getString("color", "#FFFFFF");
      String accent = "&" + (color.startsWith("#") ? color : "#" + color);
      String cooldownText;
      String status;
      if (kit == null) {
         cooldownText = "-";
         status = yaml.getString("status.missing", "&cThis kit isn't set up yet.");
      } else {
         cooldownText = this.formatCooldown(yaml, kit.getCooldownSeconds());
         boolean hasPerm = kit.getPermission() == null || kit.getPermission().isBlank() || viewer.hasPermission(kit.getPermission());
         long next = this.module.getStorage().getNextClaim(viewer.getUniqueId(), kit.getName().toLowerCase());
         if (!hasPerm) {
            status = yaml.getString("status.no-permission", "&#FF4D4D✘ Insufficient Permissions");
         } else if (!KitModule.bypassesCooldown(viewer) && next > System.currentTimeMillis()) {
            status = yaml.getString("status.cooldown", "&#FF9B00⌚ &fAvailable in: &#FF9B00%time%")
               .replace("%time%", KitTimeUtil.formatRemaining(this.module.getConfig(), next));
         } else {
            status = yaml.getString("status.available", "&e➥ &e&l&nCLICK&e To Claim");
         }
      }

      List<String> lore = new ArrayList<>();

      for (String line : yaml.getStringList("kit-lore")) {
         if (line.contains("%info%")) {
            for (String info : entry.getStringList("info")) {
               lore.add(line.replace("%info%", info).replace("%color%", accent));
            }
         } else {
            lore.add(line.replace("%color%", accent).replace("%cooldown%", cooldownText).replace("%status%", status));
         }
      }

      Material mat = material(entry.getString("mat"), Material.LEATHER_CHESTPLATE);
      ItemStack item = ItemBuilder.of(mat)
         .name(entry.getString("name", "&f" + (kit != null ? kit.getDisplayName() : "?")).replace("%color%", accent))
         .lore(lore)
         .build();
      if (item.getItemMeta() instanceof LeatherArmorMeta leather) {
         try {
            leather.setColor(Color.fromRGB(Integer.parseInt(color.replace("#", ""), 16)));
            item.setItemMeta(leather);
         } catch (NumberFormatException var14) {
         }
      }

      hideTooltipExtras(item);
      return item;
   }

   private String formatCooldown(YamlConfiguration yaml, long seconds) {
      if (seconds <= 0L) {
         return yaml.getString("cooldown-none", "None");
      } else {
         long days = seconds / 86400L;
         long hours = seconds % 86400L / 3600L;
         long minutes = seconds % 3600L / 60L;
         if (hours == 0L && minutes == 0L) {
            return days + (days == 1L ? " Day" : " Days");
         } else if (days == 0L && minutes == 0L) {
            return hours + (hours == 1L ? " Hour" : " Hours");
         } else if (days == 0L && hours == 0L) {
            return minutes + (minutes == 1L ? " Minute" : " Minutes");
         } else {
            StringBuilder sb = new StringBuilder();
            if (days > 0L) {
               sb.append(days).append("d ");
            }

            if (hours > 0L) {
               sb.append(hours).append("h ");
            }

            if (minutes > 0L) {
               sb.append(minutes).append("m");
            }

            return sb.toString().trim();
         }
      }
   }

   private static void hideTooltipExtras(ItemStack item) {
      try {
         item.setData(
            DataComponentTypes.TOOLTIP_DISPLAY,
            (TooltipDisplay)TooltipDisplay.tooltipDisplay()
               .addHiddenComponents(new DataComponentType[]{DataComponentTypes.ATTRIBUTE_MODIFIERS, DataComponentTypes.DYED_COLOR, DataComponentTypes.TRIM})
               .build()
         );
      } catch (Throwable var2) {
      }
   }

   private static void fill(Inventory inv, ConfigurationSection filler) {
      if (filler != null && filler.getBoolean("enabled", true)) {
         ItemStack pane = ItemBuilder.of(material(filler.getString("mat"), Material.GRAY_STAINED_GLASS_PANE)).name(filler.getString("name", " ")).build();

         try {
            pane.setData(DataComponentTypes.TOOLTIP_DISPLAY, (TooltipDisplay)TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
         } catch (Throwable var4) {
         }

         for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
         }
      }
   }

   private static int size(int raw) {
      return Math.max(9, Math.min(54, (raw + 8) / 9 * 9));
   }

   private static Material material(String name, Material fallback) {
      if (name == null) {
         return fallback;
      } else {
         Material m = Material.matchMaterial(name);
         return m != null ? m : fallback;
      }
   }

   private Inventory buildLegacy(YamlConfiguration yaml) {
      int size = size(yaml.getInt("size", 36));
      KitMainMenuGui.Holder holder = new KitMainMenuGui.Holder();
      Inventory inventory = Bukkit.createInventory(holder, size, ColorUtil.color(yaml.getString("title", "Kits")));
      holder.inventory = inventory;
      if (!yaml.isConfigurationSection("kits")) {
         return inventory;
      } else {
         for (String key : yaml.getConfigurationSection("kits").getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection("kits." + key);
            if (section != null) {
               Material material = material(section.getString("mat", "STONE"), Material.STONE);
               String name = section.getString("name", "&f");
               List<String> lore = section.getStringList("lore");
               if (section.contains("slots")) {
                  ItemStack filler = ItemBuilder.of(material).name(name).lore(lore).build();

                  for (int slot : SlotUtil.parse(section.get("slots"))) {
                     if (slot >= 0 && slot < size) {
                        inventory.setItem(slot, filler);
                     }
                  }
               } else {
                  int slotx = section.getInt("slot", -1);
                  String kitKey = section.getString("kit");
                  if (slotx >= 0 && slotx < size && kitKey != null) {
                     inventory.setItem(slotx, ItemBuilder.of(material).name(name).lore(lore).build());
                     holder.slotToKit.put(slotx, kitKey);
                  }
               }
            }
         }

         return inventory;
      }
   }

   public static class Holder implements InventoryHolder {
      public final Map<Integer, String> slotToKit = new HashMap<>();
      public final Map<Integer, String> slotToCategory = new HashMap<>();
      public String category;
      public int backSlot = -1;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
