package me.better.darkcore.util;

import static io.papermc.paper.datacomponent.DataComponentTypes.*;

import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;

public final class PublicItem {
   private PublicItem() {}

   // Share the visible tooltip without plugin tags, book pages or container inventories.
   private static final Set<?> DISPLAY = Set.of(CUSTOM_NAME, ITEM_NAME, ITEM_MODEL, CUSTOM_MODEL_DATA,
      LORE, ENCHANTMENTS, STORED_ENCHANTMENTS, ENCHANTMENT_GLINT_OVERRIDE, RARITY, TOOLTIP_DISPLAY,
      ATTRIBUTE_MODIFIERS, MAX_DAMAGE, DAMAGE, UNBREAKABLE, POTION_CONTENTS, DYED_COLOR, TRIM);

   public static ItemStack copy(ItemStack item) {
      if (item == null || item.isEmpty()) return null;
      ItemStack icon = new ItemStack(item.getType(), item.getAmount());
      icon.copyDataFrom(item, DISPLAY::contains);
      // Avoid sending oversized custom lore to every recipient.
      if (icon.serializeAsBytes().length > 8192) return new ItemStack(item.getType(), item.getAmount());
      return icon;
   }

   public static Component name(ItemStack icon) {
      return title(icon).hoverEvent(icon.asHoverEvent());
   }

   public static Component title(ItemStack icon) {
      var name = icon.getData(CUSTOM_NAME);
      if (name == null) name = icon.getData(ITEM_NAME);
      Component title = Component.translatable(icon.getType().translationKey());
      if (name instanceof net.kyori.adventure.text.TranslatableComponent translated) {
         title = Component.translatable(translated.key());
      } else if (name != null) {
         String text = PlainTextComponentSerializer.plainText().serialize(name).replaceAll("\\p{Cntrl}", " ").strip();
         if (!text.isBlank()) {
            var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.builder()
               .character('§').hexColors().build();
            String styled = legacy.serialize(name);
            if (styled.length() <= 512 && text.codePointCount(0, text.length()) <= 64
                  && styled.chars().noneMatch(Character::isISOControl)) title = legacy.deserialize(styled);
            else title = Component.text(text.codePoints().limit(64)
               .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString());
         }
      }
      return title.colorIfAbsent(NamedTextColor.AQUA);
   }
}
