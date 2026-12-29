package me.better.darkcore.essentials.command;

import me.better.darkcore.DarkCore;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

final class SneakEffect implements Listener {
   private static final NamespacedKey EFFECT = new NamespacedKey(DarkCore.getInstance(), "sneak_invisibility");
   private static final NamespacedKey READY = new NamespacedKey(DarkCore.getInstance(), "sneak_invisibility_ready");

   static void clear(ItemMeta meta) { meta.getPersistentDataContainer().remove(EFFECT); }

   static void edit(Player p, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length == 2 && args[1].equalsIgnoreCase("clear")) {
         clear(meta);
         item.setItemMeta(meta);
         p.sendMessage("§aSneak effect removed.");
         return;
      }
      if (args.length == 4 && args[1].equalsIgnoreCase("invisibility")) {
         try {
            int[] settings = {Integer.parseInt(args[2]), Integer.parseInt(args[3])};
            if (valid(settings)) {
               meta.getPersistentDataContainer().set(EFFECT, PersistentDataType.INTEGER_ARRAY, settings);
               item.setItemMeta(meta);
               describe(p, meta);
               return;
            }
         } catch (NumberFormatException ignored) {}
      }
      p.sendMessage("§e/item customeffect sneak invisibility <seconds> <cooldown seconds>");
      p.sendMessage("§7Use 1–3600 seconds for each value.");
   }

   private static boolean valid(int[] settings) {
      return settings != null && settings.length == 2 && settings[0] >= 1 && settings[0] <= 3600
         && settings[1] >= 1 && settings[1] <= 3600;
   }

   private static int[] settings(ItemMeta meta) {
      var data = meta.getPersistentDataContainer();
      if (!data.has(EFFECT, PersistentDataType.INTEGER_ARRAY)) return null;
      int[] settings = data.get(EFFECT, PersistentDataType.INTEGER_ARRAY);
      return valid(settings) ? settings : null;
   }

   static boolean describe(Player p, ItemMeta meta) {
      int[] values = settings(meta);
      if (values == null) return false;
      p.sendMessage("§bSneak §8• §fInvisibility " + values[0] + "s §8• §7Cooldown " + values[1] + "s");
      return true;
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void sneak(PlayerToggleSneakEvent event) {
      Player p = event.getPlayer();
      if (!event.isSneaking() || p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return;
      var data = p.getPersistentDataContainer();
      long now = System.currentTimeMillis();
      if (now < data.getOrDefault(READY, PersistentDataType.LONG, 0L)) return;
      var inventory = p.getInventory();
      ItemStack[] equipped = {inventory.getItemInMainHand(), inventory.getItemInOffHand(),
         inventory.getHelmet(), inventory.getChestplate(), inventory.getLeggings(), inventory.getBoots()};
      for (ItemStack item : equipped) {
         if (item == null || !item.hasItemMeta()) continue;
         int[] values = settings(item.getItemMeta());
         if (values == null) continue;
         if (p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, values[0]*20, 0, false, false, true)))
            data.set(READY, PersistentDataType.LONG, now + values[1]*1000L);
         return;
      }
   }
}
