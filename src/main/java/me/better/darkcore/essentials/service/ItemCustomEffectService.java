package me.better.darkcore.essentials.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class ItemCustomEffectService {
   private final EssentialsModule module;
   private final NamespacedKey key;
   private ScheduledTask task;
   private final Map<String, Map<PotionEffectType, Integer>> parseCache = new ConcurrentHashMap<>();

   public ItemCustomEffectService(EssentialsModule module) {
      this.module = module;
      this.key = new NamespacedKey(module.getPlugin(), "item_custom_effects");
   }

   public NamespacedKey getKey() {
      return this.key;
   }

   public void start() {
      long interval = this.module.getConfig().getItemCustomEffectCheckIntervalTicks();
      this.task = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this.module.getPlugin(), scheduledTask -> this.tick(), interval, interval);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private void tick() {
      long durationTicks = this.module.getConfig().getItemCustomEffectCheckIntervalTicks() + this.module.getConfig().getItemCustomEffectDurationBufferTicks();

      for (Player player : Bukkit.getOnlinePlayers()) {
         player.getScheduler().run(this.module.getPlugin(), scheduledTask -> this.applyForPlayer(player, durationTicks), null);
      }
   }

   private void applyForPlayer(Player player, long durationTicks) {
      ItemStack mainHand = player.getInventory().getItemInMainHand();
      if (mainHand.getType() != Material.SHIELD) {
         this.applyHeldItem(player, mainHand, durationTicks);
      }

      ItemStack offHand = player.getInventory().getItemInOffHand();
      if (offHand.getType() == Material.SHIELD) {
         this.applyFrom(player, offHand, durationTicks);
      }

      for (ItemStack armorPiece : player.getInventory().getArmorContents()) {
         if (!this.isChristmasArmor(armorPiece)) {
            this.applyFrom(player, armorPiece, durationTicks);
         }
      }

      this.applyChristmasSetBonuses(player, durationTicks);
   }

   private void applyChristmasSetBonuses(Player player, long durationTicks) {
      PlayerInventory inventory = player.getInventory();
      if (this.isChristmasPiece(inventory.getHelmet(), Material.NETHERITE_HELMET, 200013)
         && this.isChristmasPiece(inventory.getLeggings(), Material.NETHERITE_LEGGINGS, 200016)) {
         player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, (int)durationTicks, 0, true, false, false));
      }

      if (this.isChristmasPiece(inventory.getChestplate(), Material.NETHERITE_CHESTPLATE, 200004)
         && this.isChristmasPiece(inventory.getBoots(), Material.NETHERITE_BOOTS, 200001)) {
         player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, (int)durationTicks, 0, true, false, false));
      }
   }

   private boolean isChristmasArmor(ItemStack item) {
      return this.isChristmasPiece(item, Material.NETHERITE_HELMET, 200013)
         || this.isChristmasPiece(item, Material.NETHERITE_CHESTPLATE, 200004)
         || this.isChristmasPiece(item, Material.NETHERITE_LEGGINGS, 200016)
         || this.isChristmasPiece(item, Material.NETHERITE_BOOTS, 200001);
   }

   private boolean isChristmasPiece(ItemStack item, Material material, int modelData) {
      return item != null
         && item.getType() == material
         && item.hasItemMeta()
         && item.getItemMeta().hasCustomModelData()
         && item.getItemMeta().getCustomModelData() == modelData;
   }

   private void applyHeldItem(Player player, ItemStack item, long durationTicks) {
      if (item != null) {
         String name = item.getType().name();
         if (!name.endsWith("_HELMET") && !name.endsWith("_CHESTPLATE") && !name.endsWith("_LEGGINGS") && !name.endsWith("_BOOTS")) {
            this.applyFrom(player, item, durationTicks);
         }
      }
   }

   private void applyFrom(Player player, ItemStack item, long durationTicks) {
      if (item != null && !item.getType().isAir() && item.hasItemMeta()) {
         for (Entry<PotionEffectType, Integer> entry : this.getEffectsCached(item.getItemMeta()).entrySet()) {
            player.addPotionEffect(new PotionEffect(entry.getKey(), (int)durationTicks, entry.getValue(), true, false, false));
         }
      }
   }

   public Map<PotionEffectType, Integer> getEffects(ItemMeta meta) {
      String raw = (String)meta.getPersistentDataContainer().get(this.key, PersistentDataType.STRING);
      return raw != null && !raw.isEmpty() ? new LinkedHashMap<>(this.parseEffects(raw)) : new LinkedHashMap<>();
   }

   private Map<PotionEffectType, Integer> getEffectsCached(ItemMeta meta) {
      String raw = (String)meta.getPersistentDataContainer().get(this.key, PersistentDataType.STRING);
      return raw != null && !raw.isEmpty() ? this.parseCache.computeIfAbsent(raw, this::parseEffects) : Map.of();
   }

   private Map<PotionEffectType, Integer> parseEffects(String raw) {
      Map<PotionEffectType, Integer> result = new LinkedHashMap<>();

      for (String entry : raw.split(";")) {
         String[] parts = entry.split(":");
         if (parts.length == 2) {
            PotionEffectType type = (PotionEffectType)Registry.EFFECT.get(NamespacedKey.minecraft(parts[0].toLowerCase()));
            if (type != null) {
               try {
                  result.put(type, Integer.parseInt(parts[1]));
               } catch (NumberFormatException var10) {
               }
            }
         }
      }

      return Collections.unmodifiableMap(result);
   }

   public void addEffect(ItemMeta meta, PotionEffectType type, int amplifier) {
      Map<PotionEffectType, Integer> effects = this.getEffects(meta);
      effects.put(type, amplifier);
      this.writeEffects(meta, effects);
   }

   public boolean removeEffect(ItemMeta meta, PotionEffectType type) {
      Map<PotionEffectType, Integer> effects = this.getEffects(meta);
      boolean removed = effects.remove(type) != null;
      this.writeEffects(meta, effects);
      return removed;
   }

   public void clearEffects(ItemMeta meta) {
      meta.getPersistentDataContainer().remove(this.key);
   }

   private void writeEffects(ItemMeta meta, Map<PotionEffectType, Integer> effects) {
      if (effects.isEmpty()) {
         meta.getPersistentDataContainer().remove(this.key);
      } else {
         List<String> encoded = new ArrayList<>();

         for (Entry<PotionEffectType, Integer> entry : effects.entrySet()) {
            encoded.add(entry.getKey().getKey().getKey() + ":" + entry.getValue());
         }

         meta.getPersistentDataContainer().set(this.key, PersistentDataType.STRING, String.join(";", encoded));
      }
   }
}
