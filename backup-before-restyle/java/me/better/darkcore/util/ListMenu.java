package me.better.darkcore.util;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ListMenu {
   public static final int SIZE = 45;
   public static final int INFO_SLOT = 4;
   public static final int EMPTY_SLOT = 22;
   public static final int CLOSE_SLOT = 40;
   public static final int PREVIOUS_SLOT = 39;
   public static final int NEXT_SLOT = 41;
   public static final int CONTENT_START = 9;
   public static final int CONTENT_SIZE = 27;

   private ListMenu() {
   }

   public static int contentSlot(int index) {
      return index >= 0 && index < 27 ? 9 + index : -1;
   }

   public static boolean isContent(int slot) {
      return slot >= 9 && slot < 36;
   }

   public static ItemStack pane() {
      return ItemBuilder.of(Material.BLACK_STAINED_GLASS_PANE).name(" ").build();
   }

   public static void pageButtons(Inventory inv, int page, int lastPage) {
      if (page > 0) {
         inv.setItem(39, GuiButtons.previous());
      }

      if (page < lastPage) {
         inv.setItem(41, GuiButtons.next());
      }
   }

   public static int lastPage(int entries) {
      return Math.max(0, (entries - 1) / 27);
   }

   public static ItemStack clean(ItemStack item) {
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ENCHANTS});
         item.setItemMeta(meta);
      }

      try {
         item.setData(
            DataComponentTypes.TOOLTIP_DISPLAY,
            (TooltipDisplay)TooltipDisplay.tooltipDisplay()
               .addHiddenComponents(new DataComponentType[]{DataComponentTypes.CONTAINER, DataComponentTypes.ATTRIBUTE_MODIFIERS})
               .build()
         );
      } catch (Throwable var3) {
      }

      return item;
   }

   public static Inventory create(InventoryHolder var0, String var1) {
      Inventory var2 = Bukkit.createInventory(var0, 45, ColorUtil.color(var1));
      ItemStack var3 = pane();

      for (int var4 = 0; var4 < 9; var4++) {
         var2.setItem(var4, var3);
      }

      for (int var5 = 36; var5 < 45; var5++) {
         var2.setItem(var5, var3);
      }

      var2.setItem(40, close());
      var2.setItem(39, GuiButtons.previous());
      var2.setItem(41, GuiButtons.next());
      return var2;
   }

   public static ItemStack close() {
      return ItemBuilder.of(Material.BARRIER).name("&#FF003Eᴄʟᴏsᴇ").lore(List.of("&fClick to close the menu")).build();
   }

   public static ItemStack empty(String var0, List<String> var1) {
      return null;
   }
}
