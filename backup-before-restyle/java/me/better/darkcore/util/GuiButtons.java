package me.better.darkcore.util;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class GuiButtons {
   public static final Material BACK_MATERIAL = Material.BARRIER;
   public static final String BACK_NAME = "&#FF003Eʙᴀᴄᴋ";
   public static final List<String> BACK_LORE = List.of("&fClick to go back");
   public static final Material PREVIOUS_MATERIAL = Material.RED_SHULKER_BOX;
   public static final String PREVIOUS_NAME = "&#FF0F0Fᴘʀᴇᴠɪᴏᴜs ᴘᴀɢᴇ";
   public static final List<String> PREVIOUS_LORE = List.of("&fClick to go previous page!");
   public static final Material NEXT_MATERIAL = Material.LIME_SHULKER_BOX;
   public static final String NEXT_NAME = "&#AAFB1Fɴᴇxᴛ ᴘᴀɢᴇ";
   public static final List<String> NEXT_LORE = List.of("&fClick to go next page!");

   private GuiButtons() {
   }

   public static ItemStack back() {
      return clean(ItemBuilder.of(BACK_MATERIAL).name("&#FF003Eʙᴀᴄᴋ").lore(BACK_LORE).build());
   }

   public static ItemStack previous() {
      return clean(ItemBuilder.of(PREVIOUS_MATERIAL).name("&#FF0F0Fᴘʀᴇᴠɪᴏᴜs ᴘᴀɢᴇ").lore(PREVIOUS_LORE).build());
   }

   public static ItemStack next() {
      return clean(ItemBuilder.of(NEXT_MATERIAL).name("&#AAFB1Fɴᴇxᴛ ᴘᴀɢᴇ").lore(NEXT_LORE).build());
   }

   private static ItemStack clean(ItemStack item) {
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
         item.setItemMeta(meta);
      }

      return item;
   }
}
