package me.better.darkcore.cosmetics.tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class TagGuiListener implements Listener {
   private final TagModule module;

   public TagGuiListener(TagModule module) {
      this.module = module;
   }

   public Inventory build(Player viewer) {
      return this.build(viewer, 0);
   }

   public Inventory build(Player viewer, int page) {
      YamlConfiguration gui = this.module.gui();
      int size = gui.getInt("size", 54);
      List<Integer> slots = gui.getIntegerList("tag_slots");
      ConfigurationSection tags = this.module.config().getConfigurationSection("tags");
      List<String> keys = (List<String>)(tags == null ? List.of() : new ArrayList<>(tags.getKeys(false)));
      int perPage = Math.max(1, slots.size());
      int pages = Math.max(1, (keys.size() + perPage - 1) / perPage);
      page = Math.max(0, Math.min(page, pages - 1));
      TagGuiListener.TagHolder holder = new TagGuiListener.TagHolder();
      holder.page = page;
      holder.pages = pages;
      String title = gui.getString("title", "Tags");
      if (pages > 1) {
         title = title
            + gui.getString("page-suffix", " &8(%page%/%pages%)").replace("%page%", String.valueOf(page + 1)).replace("%pages%", String.valueOf(pages));
      }

      Inventory inventory = Bukkit.createInventory(holder, size, ColorUtil.color(title));
      holder.inventory = inventory;
      this.fillBorder(inventory, gui);
      String equippedKey = this.module.getEquippedKey(viewer.getUniqueId()).orElse(null);
      int start = page * perPage;

      for (int i = 0; i < perPage && start + i < keys.size(); i++) {
         String key = keys.get(start + i);
         ConfigurationSection def = tags.getConfigurationSection(key);
         if (def != null) {
            Material material = Material.matchMaterial(def.getString("material", "NAME_TAG"));
            if (material == null) {
               material = Material.NAME_TAG;
            }

            boolean hasPermission = viewer.hasPermission(def.getString("permission", ""));
            boolean isEquipped = key.equals(equippedKey);
            List<String> lore = new ArrayList<>();
            lore.add(gui.getString("lore.header", "&8ᴛᴀɢ"));
            lore.add("");
            lore.add(gui.getString("lore.preview", "&fPreview: %tag%").replace("%tag%", "&8[" + def.getString("displayname", key) + "&8]"));
            lore.add("");
            if (!hasPermission) {
               int price = def.getInt("price", 0);
               if (price > 0) {
                  lore.add(gui.getString("lore.buy", "&fBuy it in &e/creditshop &ffor &e%price% Credits").replace("%price%", String.format("%,d", price)));
                  lore.add("");
               }

               lore.add(gui.getString("lore.no-permission", "&c✖ Locked"));
            } else if (isEquipped) {
               lore.add(gui.getString("lore.equipped", "&a✔ Equipped &7(click to remove)"));
            } else {
               lore.add(gui.getString("lore.select", "&e▶ &e&lCLICK &eto equip"));
            }

            ItemBuilder builder = ItemBuilder.of(material).name(def.getString("menu-name", def.getString("displayname", key))).lore(lore);
            if (isEquipped) {
               builder.glow(true);
            }

            int slot = slots.get(i);
            inventory.setItem(slot, builder.build());
            holder.slotTags.put(slot, key);
         }
      }

      this.placeButton(inventory, gui, "back");
      if (page > 0) {
         this.placeButton(inventory, gui, "previous");
      }

      if (page < pages - 1) {
         this.placeButton(inventory, gui, "next");
      }

      return inventory;
   }

   private void fillBorder(Inventory inventory, YamlConfiguration gui) {
      Material material = Material.matchMaterial(gui.getString("filler.material", "BLACK_STAINED_GLASS_PANE"));
      if (material != null) {
         ItemStack filler = ItemBuilder.of(material).name(gui.getString("filler.name", " ")).build();

         for (int slot : gui.getIntegerList("filler.slots")) {
            if (slot >= 0 && slot < inventory.getSize()) {
               inventory.setItem(slot, filler);
            }
         }
      }
   }

   private void placeButton(Inventory inventory, YamlConfiguration gui, String id) {
      ConfigurationSection button = gui.getConfigurationSection("items." + id);
      if (button != null) {
         int slot = button.getInt("slot", -1);
         if (slot >= 0 && slot < inventory.getSize()) {
            Material material = Material.matchMaterial(button.getString("material", "BARRIER"));
            if (material == null) {
               material = Material.BARRIER;
            }

            ItemStack item = ItemBuilder.of(material).name(button.getString("name", id)).lore(button.getStringList("lore")).build();
            inventory.setItem(slot, item);
         }
      }
   }

   private int buttonSlot(String id) {
      ConfigurationSection button = this.module.gui().getConfigurationSection("items." + id);
      return button == null ? -1 : button.getInt("slot", -1);
   }

   @EventHandler
   public void onDrag(InventoryDragEvent event) {
      if (event.getInventory().getHolder() instanceof TagGuiListener.TagHolder) {
         event.setCancelled(true);
      }
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof TagGuiListener.TagHolder holder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            if (event.getClickedInventory() != null && event.getClickedInventory() == event.getInventory()) {
               int slot = event.getSlot();
               if (slot == this.buttonSlot("back")) {
                  String command = this.module.gui().getString("items.back.command", "");
                  player.closeInventory();
                  if (command != null && !command.isBlank()) {
                     player.performCommand(command);
                  }
               } else if (slot == this.buttonSlot("previous") && holder.page > 0) {
                  player.openInventory(this.build(player, holder.page - 1));
               } else if (slot == this.buttonSlot("next") && holder.page < holder.pages - 1) {
                  player.openInventory(this.build(player, holder.page + 1));
               } else {
                  String key = holder.slotTags.get(slot);
                  if (key != null) {
                     ConfigurationSection def = this.module.getTagDefinition(key);
                     if (def != null) {
                        if (!player.hasPermission(def.getString("permission", ""))) {
                           player.sendMessage(this.module.message("no-permission"));
                        } else {
                           if (key.equals(this.module.getEquippedKey(player.getUniqueId()).orElse(null))) {
                              this.module.clear(player.getUniqueId());
                              player.sendMessage(this.module.message("tag-cleared"));
                           } else {
                              this.module.equip(player.getUniqueId(), key);
                              player.sendMessage(this.module.message("tag-selected").replace("%tag%", ColorUtil.color(def.getString("displayname", key))));
                           }

                           this.playSound(player, "select");
                           player.openInventory(this.build(player, holder.page));
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void playSound(Player player, String key) {
      String name = this.module.gui().getString("sounds." + key, "");
      if (!name.isBlank()) {
         try {
            player.playSound(player.getLocation(), Sound.valueOf(name.toUpperCase()), 1.0F, 1.0F);
         } catch (IllegalArgumentException var5) {
         }
      }
   }

   public static class TagHolder implements InventoryHolder {
      final Map<Integer, String> slotTags = Collections.synchronizedMap(new HashMap<>());
      int page;
      int pages;
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
