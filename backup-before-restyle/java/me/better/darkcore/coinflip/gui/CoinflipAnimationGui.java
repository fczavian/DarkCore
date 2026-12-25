package me.better.darkcore.coinflip.gui;

import java.io.File;
import java.util.List;
import me.better.darkcore.coinflip.CoinflipEntry;
import me.better.darkcore.coinflip.CoinflipModule;
import me.better.darkcore.coinflip.util.SlotUtil;
import me.better.darkcore.coinflip.util.SoundSpec;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

public class CoinflipAnimationGui {
   private final CoinflipModule module;
   private final File file;
   private YamlConfiguration cachedAnimationYaml;

   public CoinflipAnimationGui(CoinflipModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), ConfigPaths.map("coinflip/coinflip-animation.yml"));
   }

   public void play(CoinflipEntry entry, Player joiner, boolean creatorWon, Runnable onComplete) {
      if (this.cachedAnimationYaml == null) {
         this.cachedAnimationYaml = YamlConfiguration.loadConfiguration(this.file);
      }

      YamlConfiguration yaml = this.cachedAnimationYaml;
      JavaPlugin plugin = this.module.getPlugin();
      String title = ColorUtil.color(yaml.getString("gui.title", "Coinflip"));
      int size = Math.max(9, (yaml.getInt("gui.size", 45) + 8) / 9 * 9);
      List<Integer> spinSlots = SlotUtil.parse(yaml.get("gui.animation.slots"));
      int interval = Math.max(1, yaml.getInt("gui.animation.interval", 5));
      int durationTicks = Math.max(interval, yaml.getInt("gui.animation.duration", 6) * 20);
      SoundSpec tickSound = SoundSpec.of(yaml.getConfigurationSection("gui.animation.tick-sound"));
      SoundSpec winnerSound = SoundSpec.of(yaml.getConfigurationSection("gui.animation.winner-sound"));
      int winnerSlot = yaml.getInt("gui.animation.winner-slot", size / 2);
      boolean usePlayerHeads = this.module.getConfig().isUsePlayerHeads();
      OfflinePlayer creator = Bukkit.getOfflinePlayer(entry.getCreator());
      OfflinePlayer opponent = Bukkit.getOfflinePlayer(entry.getOpponent());
      OfflinePlayer winner = creatorWon ? creator : opponent;
      Player creatorOnline = Bukkit.getPlayer(entry.getCreator());
      ItemStack creatorMarker = this.spinItem(usePlayerHeads, creator, Material.GOLD_NUGGET);
      ItemStack opponentMarker = this.spinItem(usePlayerHeads, opponent, Material.IRON_NUGGET);
      ItemStack winnerMarker = this.spinItem(usePlayerHeads, winner, Material.SUNFLOWER);

      for (Player viewer : new Player[]{joiner, creatorOnline}) {
         if (viewer != null) {
            viewer.getScheduler().run(plugin, ignored -> {
               CoinflipAnimationGui.Holder holder = new CoinflipAnimationGui.Holder();
               Inventory inv = Bukkit.createInventory(holder, size, title);
               holder.inventory = inv;
               this.fillBackground(inv, yaml, size, spinSlots);
               viewer.openInventory(inv);
               int[] frame = new int[]{0};
               viewer.getScheduler().runAtFixedRate(plugin, task -> {
                  if (frame[0] * interval < durationTicks && !spinSlots.isEmpty()) {
                     int slot = spinSlots.get(frame[0] % spinSlots.size());
                     inv.setItem(slot, frame[0] % 2 == 0 ? creatorMarker : opponentMarker);
                     tickSound.play(viewer);
                     frame[0]++;
                  } else {
                     for (int slot : spinSlots) {
                        inv.setItem(slot, null);
                     }

                     if (winnerSlot >= 0 && winnerSlot < size) {
                        inv.setItem(winnerSlot, winnerMarker);
                     }

                     winnerSound.play(viewer);
                     viewer.getScheduler().runDelayed(plugin, close -> {
                        if (viewer.getOpenInventory().getTopInventory() == inv) {
                           viewer.closeInventory();
                        }
                     }, null, 40L);
                     task.cancel();
                  }
               }, null, 1L, interval);
            }, null);
         }
      }

      long animationTicks = spinSlots.isEmpty() ? 0L : (durationTicks + interval - 1L) / interval * interval;
      Bukkit.getGlobalRegionScheduler().runDelayed(plugin, tick -> onComplete.run(), animationTicks + 42L);
   }

   private void fillBackground(Inventory inventory, YamlConfiguration yaml, int size, List<Integer> spinSlots) {
      String materialName = yaml.getString("gui.filler.material", "BLACK_STAINED_GLASS_PANE");

      Material material;
      try {
         material = Material.valueOf(materialName.toUpperCase());
      } catch (IllegalArgumentException var9) {
         material = Material.BLACK_STAINED_GLASS_PANE;
      }

      ItemStack filler = ItemBuilder.of(material).name(yaml.getString("gui.filler.display-name", "&f")).build();

      for (int slot = 0; slot < size; slot++) {
         if (!spinSlots.contains(slot)) {
            inventory.setItem(slot, filler);
         }
      }
   }

   private ItemStack spinItem(boolean usePlayerHeads, OfflinePlayer owner, Material fallback) {
      if (usePlayerHeads && owner != null) {
         ItemStack head = new ItemStack(Material.PLAYER_HEAD);
         if (head.getItemMeta() instanceof SkullMeta skullMeta) {
            skullMeta.setOwningPlayer(owner);
            head.setItemMeta(skullMeta);
         }

         return head;
      } else {
         return new ItemStack(fallback);
      }
   }

   public static class Holder implements InventoryHolder {
      private Inventory inventory;

      public Inventory getInventory() {
         return this.inventory;
      }
   }
}
