package me.better.darkcore.cosmetics.chatcolor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.GradientUtil;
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
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class ChatColorGuiListener implements Listener {
   private final ChatColorModule module;

   public ChatColorGuiListener(ChatColorModule module) {
      this.module = module;
   }

   public Inventory build(Player viewer) {
      YamlConfiguration gui = this.module.gui();
      int size = gui.getInt("size", 36);
      ChatColorGuiListener.ColorHolder holder = new ChatColorGuiListener.ColorHolder();
      Inventory inventory = Bukkit.createInventory(holder, size, ColorUtil.color(gui.getString("title", "Chat Colors")));
      holder.inventory = inventory;
      Material fillerMaterial = Material.matchMaterial(gui.getString("filler.material", "BLACK_STAINED_GLASS_PANE"));
      if (fillerMaterial != null) {
         ItemStack filler = ItemBuilder.of(fillerMaterial).name(gui.getString("filler.name", " ")).build();

         for (int slot : gui.getIntegerList("filler.slots")) {
            inventory.setItem(slot, filler);
         }
      }

      List<Integer> slots = gui.getIntegerList("color_slots");
      ConfigurationSection colors = this.module.config().getConfigurationSection("chatcolors");
      String equippedKey = this.module.getEquippedKey(viewer.getUniqueId()).orElse(null);
      if (colors != null) {
         int i = 0;

         for (String key : colors.getKeys(false)) {
            if (i >= slots.size()) {
               break;
            }

            ConfigurationSection def = colors.getConfigurationSection(key);
            if (def != null) {
               Material material = Material.matchMaterial(def.getString("material", "INK_SAC"));
               if (material == null) {
                  material = Material.INK_SAC;
               }

               boolean hasPermission = viewer.hasPermission(def.getString("permission", ""));
               boolean isEquipped = key.equals(equippedKey);
               List<String> lore = new ArrayList<>();
               String state = !hasPermission ? "locked" : (isEquipped ? "equipped" : "unlocked");
               if (gui.isList("lore." + state + "-lines")) {
                  // styled lore: %preview% = sample text in this colour, %accent% = this colour's code
                  String previewText = gui.getString("lore.preview-text", "Hello!");
                  String preview = def.isConfigurationSection("gradient")
                     ? GradientUtil.apply(previewText, def.getString("gradient.start"), def.getString("gradient.end"))
                     : def.getString("color", "&f") + previewText;
                  String accent = def.getString("accent", def.getString("color", "&f"));
                  for (String line : gui.getStringList("lore." + state + "-lines")) {
                     lore.add(line.replace("%preview%", preview).replace("%accent%", accent));
                  }
               } else {
                  lore.add("");
                  if (!hasPermission) {
                     lore.add(gui.getString("lore.no-permission", "&cNo permission"));
                  } else if (isEquipped) {
                     lore.add(gui.getString("lore.equipped", "&aEquipped!"));
                  } else {
                     lore.add(gui.getString("lore.select", "&fClick to select"));
                  }
               }

               ItemStack item = ItemBuilder.of(material).name(def.getString("displayname", key)).lore(lore).build();
               inventory.setItem(slots.get(i), item);
               holder.slotColors.put(slots.get(i), key);
               i++;
            }
         }
      }

      ConfigurationSection back = gui.getConfigurationSection("items.back");
      if (back != null) {
         Material materialx = Material.matchMaterial(back.getString("material", "BARRIER"));
         ItemStack item = ItemBuilder.of(materialx != null ? materialx : Material.BARRIER)
            .name(back.getString("name", "Back"))
            .lore(back.getStringList("lore"))
            .build();
         inventory.setItem(back.getInt("slot"), item);
      }

      return inventory;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getInventory().getHolder() instanceof ChatColorGuiListener.ColorHolder holder) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            if (event.getClickedInventory() != null && event.getClickedInventory() == event.getInventory()) {
               int slot = event.getSlot();
               ConfigurationSection back = this.module.gui().getConfigurationSection("items.back");
               if (back != null && back.getInt("slot") == slot) {
                  if ("unequip".equalsIgnoreCase(back.getString("action", "close"))) {
                     // unequip button: clear the chat colour and refresh the menu
                     if (this.module.getEquippedKey(player.getUniqueId()).isPresent()) {
                        this.module.clear(player.getUniqueId());
                        player.sendMessage(this.module.message("color-cleared"));
                     } else {
                        player.sendMessage(this.module.message("no-color-equipped"));
                     }
                     this.playSound(player, "select");
                     player.openInventory(this.build(player));
                  } else {
                     player.closeInventory();
                  }
               } else {
                  String key = holder.slotColors.get(slot);
                  if (key != null) {
                     ConfigurationSection def = this.module.getColorDefinition(key);
                     if (def != null) {
                        if (!player.hasPermission(def.getString("permission", ""))) {
                           String buy = this.module.gui().getString("locked-click-command", "");
                           if (!buy.isEmpty()) {
                              player.closeInventory();
                              player.performCommand(buy);
                           } else {
                              player.sendMessage(this.module.message("no-permission"));
                              this.playSound(player, "select");
                           }
                        } else {
                           long remaining = this.module.checkCooldown(player.getUniqueId());
                           if (remaining > 0L) {
                              player.sendMessage(this.module.message("change-cooldown").replace("%time%", String.valueOf(remaining)));
                           } else {
                              if (key.equals(this.module.getEquippedKey(player.getUniqueId()).orElse(null))) {
                                 this.module.clear(player.getUniqueId());
                                 player.sendMessage(this.module.message("color-cleared"));
                              } else {
                                 this.module.equip(player.getUniqueId(), key);
                                 this.module.recordChange(player.getUniqueId());
                                 player.sendMessage(
                                    this.module.message("color-selected").replace("%color%", ColorUtil.color(def.getString("displayname", key)))
                                 );
                              }

                              this.playSound(player, "select");
                              player.openInventory(this.build(player));
                           }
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

   public static class ColorHolder implements InventoryHolder {
      final Map<Integer, String> slotColors = Collections.synchronizedMap(new HashMap<>());
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
