package me.better.darkcore.spawner;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public class SpawnerItemFactory {
   private final SpawnerModule module;
   private final NamespacedKey mobIdKey;

   public SpawnerItemFactory(SpawnerModule module) {
      this.module = module;
      this.mobIdKey = new NamespacedKey(module.getPlugin(), "spawner_mob_id");
   }

   public NamespacedKey getMobIdKey() {
      return this.mobIdKey;
   }

   public ItemStack build(MobDefinition mob, int amount) {
      ItemStack item = new ItemStack(mob.getMaterial(), Math.max(1, amount));
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(ColorUtil.color(mob.getName()));
         Map<String, String> placeholders = Map.of(
            "%level%",
            mob.getName(),
            "%interval%",
            String.valueOf(mob.getIntervalSeconds()),
            "%exp_amount%",
            String.valueOf(mob.getExpAmount(module.getConfig().xpMultiplier())),
            "%max_exp%",
            String.valueOf(mob.getMaxExp()),
            "%max_slots%",
            String.valueOf(mob.getMaxSlots())
         );
         List<String> lore = new ArrayList<>();

         for (String line : this.module.getConfig().getSpawnerItemLore()) {
            String result = line;

            for (Entry<String, String> entry : placeholders.entrySet()) {
               result = result.replace(entry.getKey(), entry.getValue());
            }

            lore.add(ColorUtil.color(result));
         }

         meta.setLore(lore);
         meta.getPersistentDataContainer().set(this.mobIdKey, PersistentDataType.STRING, mob.getId());
         item.setItemMeta(meta);
      }

      return item;
   }

   public String identify(ItemStack item) {
      if (item != null && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         return meta == null ? null : (String)meta.getPersistentDataContainer().get(this.mobIdKey, PersistentDataType.STRING);
      } else {
         return null;
      }
   }
}
