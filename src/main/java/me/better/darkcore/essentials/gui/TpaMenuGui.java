package me.better.darkcore.essentials.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.essentials.EssentialsModule;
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
import org.bukkit.inventory.meta.SkullMeta;

public class TpaMenuGui {
   private final EssentialsModule module;
   public static final int TARGET_SLOT = 13;
   public static final int POSITIVE_SLOT = 15;
   public static final int NEGATIVE_SLOT = 11;

   public TpaMenuGui(EssentialsModule module) {
      this.module = module;
   }

   public Inventory build(TpaMenuGui.Kind kind, Player viewer, Player other, boolean here) {
      File file = new File(this.module.getPlugin().getDataFolder(), ConfigPaths.map(kind.path));
      if (!file.exists()) {
         this.module.getPlugin().saveResource(ConfigPaths.map(kind.path), false);
      }

      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      int size = yaml.getInt("size", 27);
      String title = ColorUtil.color(yaml.getString("menu_title", "Teleport"));
      TpaMenuGui.Holder holder = new TpaMenuGui.Holder(kind, viewer.getUniqueId(), other.getUniqueId());
      holder.positiveSlot = yaml.getInt("items." + kind.positiveKey + ".slot", POSITIVE_SLOT);
      holder.negativeSlot = yaml.getInt("items." + kind.negativeKey + ".slot", NEGATIVE_SLOT);
      Inventory inventory = Bukkit.createInventory(holder, size, title);
      holder.inventory = inventory;
      Map<String, String> placeholders = new HashMap<>();
      placeholders.put("%player_name%", other.getName());
      placeholders.put("%type%", here ? "TPAHere" : "TPA");
      placeholders.put("%player_world%", other.getWorld().getName());
      placeholders.put("%player_ping%", String.valueOf(other.getPing()));
      if (!yaml.isConfigurationSection("items")) {
         return inventory;
      } else {
         List<String> keys = new ArrayList<>(yaml.getConfigurationSection("items").getKeys(false));
         keys.sort((a, b) -> Boolean.compare(!a.equalsIgnoreCase("filler"), !b.equalsIgnoreCase("filler")));

         for (String key : keys) {
            String base = "items." + key;
            String materialName = yaml.getString(base + ".material", "STONE");
            String displayName = yaml.getString(base + ".display_name", "");
            List<String> lore = yaml.getStringList(base + ".lore");
            List<String> replacedLore = new ArrayList<>();

            for (String line : lore) {
               replacedLore.add(ItemBuilder.placeholders(line, placeholders));
            }

            String replacedName = ItemBuilder.placeholders(displayName, placeholders);
            ItemStack item;
            if (!"PLAYER_HEAD".equalsIgnoreCase(materialName)) {
               Material material = Material.matchMaterial(materialName);
               if (key.equals(kind.positiveKey) && (material == Material.LIME_STAINED_GLASS_PANE || material == Material.GREEN_STAINED_GLASS_PANE))
                  material = Material.GREEN_SHULKER_BOX;
               if (key.equals(kind.negativeKey) && material == Material.RED_STAINED_GLASS_PANE)
                  material = Material.RED_SHULKER_BOX;
               item = ItemBuilder.of(material != null ? material : Material.STONE).name(replacedName).lore(replacedLore).build();
            } else {
               item = new ItemStack(Material.PLAYER_HEAD);
               SkullMeta meta = (SkullMeta)item.getItemMeta();
               if (meta != null) {
                  meta.setOwningPlayer(other);
                  meta.setDisplayName(ColorUtil.color(replacedName));
                  List<String> colored = new ArrayList<>();

                  for (String line : replacedLore) {
                     colored.add(ColorUtil.color(line));
                  }

                  meta.setLore(colored);
                  item.setItemMeta(meta);
               }
            }

            if (yaml.contains(base + ".slot")) {
               inventory.setItem(yaml.getInt(base + ".slot"), item);
            }

            for (Object rawSlots : yaml.getList(base + ".slots", List.of())) {
               for (int slot : this.parseSlots(rawSlots.toString(), size)) {
                  inventory.setItem(slot, item);
               }
            }
         }

         return inventory;
      }
   }

   private int[] parseSlots(String raw, int invSize) {
      raw = raw.trim();
      if (!raw.contains("-")) {
         return new int[]{Integer.parseInt(raw)};
      } else {
         String[] parts = raw.split("-");
         int from = Integer.parseInt(parts[0].trim());
         int to = Integer.parseInt(parts[1].trim());
         int[] result = new int[to - from + 1];

         for (int i = 0; i < result.length; i++) {
            result[i] = from + i;
         }

         return result;
      }
   }

   public static class Holder implements InventoryHolder {
      public int positiveSlot;
      public int negativeSlot;
      public me.better.darkcore.essentials.service.TeleportService.TpaRequest request;
      public final TpaMenuGui.Kind kind;
      public final UUID viewerUuid;
      public final UUID otherUuid;
      private Inventory inventory;

      public Holder(TpaMenuGui.Kind kind, UUID viewerUuid, UUID otherUuid) {
         this.kind = kind;
         this.viewerUuid = viewerUuid;
         this.otherUuid = otherUuid;
      }

      public Inventory getInventory() {
         return this.inventory;
      }
   }

   public static enum Kind {
      TPA("essentials/menus/tpa.yml", "send", "cancel"),
      TPAHERE("essentials/menus/tpahere.yml", "send", "cancel"),
      TPACCEPT("essentials/menus/tpaccept.yml", "accept", "deny");

      final String path;
      final String positiveKey;
      final String negativeKey;

      private Kind(String path, String positiveKey, String negativeKey) {
         this.path = path;
         this.positiveKey = positiveKey;
         this.negativeKey = negativeKey;
      }
   }
}
