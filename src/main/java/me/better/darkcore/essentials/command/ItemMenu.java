package me.better.darkcore.essentials.command;

import java.util.*;
import me.better.darkcore.DarkCore;
import me.better.darkcore.util.ActionMenu;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.sign.SignPromptService;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

public final class ItemMenu implements Listener {
   private static final String PERM = "darkcore.essentials.item";
   private static SignPromptService signs;

   public static void register(DarkCore plugin) {
      signs = new SignPromptService(plugin);
      Bukkit.getPluginManager().registerEvents(signs, plugin);
      Bukkit.getPluginManager().registerEvents(new ItemMenu(), plugin);
   }

   public static void stop() { if (signs != null) signs.shutdown(); }

   private static NamespacedKey key(String side) {
      return new NamespacedKey(DarkCore.getInstance(), "use_" + side);
   }

   static void bind(Player p, ItemStack item, String[] args) {
      if (!p.hasPermission(PERM)) return;
      if (args.length < 2 || !args[0].matches("(?i)left|right")) {
         p.sendMessage("§e/item click <left|right> <command or clear>");
         return;
      }
      String cmd = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim().replaceFirst("^/", "");
      if (cmd.isBlank() || cmd.contains("\n") || cmd.contains("\r")) return;
      var key = key(args[0].toLowerCase(Locale.ROOT));
      item.editMeta(meta -> {
         var data = meta.getPersistentDataContainer();
         if (cmd.equalsIgnoreCase("clear")) data.remove(key);
         else data.set(key, PersistentDataType.STRING, cmd);
      });
      p.sendMessage("§bItem §8• §f" + args[0] + " click §7→ §e" + cmd);
   }

   @EventHandler
   public void use(PlayerInteractEvent event) {
      if (event.getHand() != EquipmentSlot.HAND || !event.hasItem()) return;
      String side = switch (event.getAction()) {
         case RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK -> "right";
         case LEFT_CLICK_AIR, LEFT_CLICK_BLOCK -> "left";
         default -> null;
      };
      if (side == null || !event.getItem().hasItemMeta() || event.getItem().getType().name().endsWith("_SPEAR")) return;
      String cmd = event.getItem().getItemMeta().getPersistentDataContainer().get(key(side), PersistentDataType.STRING);
      if (cmd == null) return;
      event.setCancelled(true);
      Player p = event.getPlayer();
      p.chat("/" + cmd.replace("%player%", p.getName()));
   }

   static void open(Player p, ItemCommand editor) {
      var menu = new ActionMenu("§8Item studio §3• §8Main hand", 36, PERM);
      ItemStack original = p.getInventory().getItemInMainHand().clone();
      if (original.getType().isAir()) return;
      menu.stack(4, original, ignored -> {});
      String[] labels = {"Rename • & colors", "Add lore", "Enchant • sharpness 5", "Effect • jump_boost 1", "Remove effect • name", "Left command", "Right command", "Repair", "List effects", "Clear left", "Clear right", "Clear effects"};
      Material[] icons = {Material.NAME_TAG, Material.WRITABLE_BOOK, Material.ENCHANTED_BOOK, Material.POTION,
         Material.MILK_BUCKET, Material.IRON_SWORD, Material.LEVER, Material.ANVIL, Material.BOOK, Material.RED_DYE, Material.RED_DYE, Material.BARRIER};
      String[] actions = {"rename", "lore add", "enchant", "customeffect add", "customeffect remove",
         "click left", "click right", "repair", "customeffect list", "click left clear", "click right clear", "customeffect clear"};
      for (int i = 0; i < labels.length; i++) {
         int id = i;
         menu.button(10 + i + (i >= 6 ? 3 : 0), icons[i], "§b" + labels[i], () -> {
            if (id >= 7) apply(p, editor, original, actions[id]);
            else signs.open(p, List.of("", "", "", ""), lines -> {
               String value = lines == null ? "" : String.join(" ", lines).trim();
               FoliaTasks.entity(DarkCore.getInstance(), p, () -> {
                  if (!value.isBlank()) apply(p, editor, original, actions[id] + " " + value);
                  else open(p, editor);
               });
            });
         });
      }
      menu.button(31, Material.OAK_DOOR, "§eDone", p::closeInventory);
      menu.open(p);
   }

   private static void apply(Player p, ItemCommand editor, ItemStack original, String action) {
      ItemStack held = p.getInventory().getItemInMainHand();
      if (!p.hasPermission(PERM) || !held.equals(original)) {
         p.sendMessage("§cThe held item changed. Reopen /item gui.");
         return;
      }
      editor.edit(p, held, action.split(" +"));
      open(p, editor);
   }
}
