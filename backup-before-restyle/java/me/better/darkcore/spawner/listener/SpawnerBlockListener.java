package me.better.darkcore.spawner.listener;

import java.util.Map;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.util.DarkFixes;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class SpawnerBlockListener implements Listener {
   private final SpawnerModule module;

   public SpawnerBlockListener(SpawnerModule module) {
      this.module = module;
   }

   public static String keyOf(Location location) {
      return location.getWorld().getName() + ";" + location.getBlockX() + ";" + location.getBlockY() + ";" + location.getBlockZ();
   }

   public static Location locationOf(String key) {
      String[] parts = key.split(";");
      if (parts.length != 4) {
         return null;
      } else {
         World world = Bukkit.getWorld(parts[0]);
         if (world == null) {
            return null;
         } else {
            try {
               int x = Integer.parseInt(parts[1]);
               int y = Integer.parseInt(parts[2]);
               int z = Integer.parseInt(parts[3]);
               return new Location(world, x + 0.5, y + 1.1, z + 0.5);
            } catch (NumberFormatException var6) {
               return null;
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent event) {
      if (event.getBlock().getType() == Material.SPAWNER) {
         String mobId = this.module.getItemFactory().identify(event.getItemInHand());
         if (mobId != null) {
            Player player = event.getPlayer();
            MobDefinition mob = this.module.getMobRegistry().get(mobId).orElse(null);
            if (mob != null) {
               if (!player.hasPermission("darkcore.spawner.place")) {
                  event.setCancelled(true);
                  player.sendMessage(this.module.getConfig().getMessage("no-permission"));
               } else {
                  int max = this.module.getConfig().getMaxPerPlayer();
                  if (max >= 0 && !player.hasPermission("darkcore.spawner.bypass.limit") && this.module.getStorage().countByOwner(player.getUniqueId()) >= max) {
                     event.setCancelled(true);
                     player.sendMessage(this.module.getConfig().getMessage("max-spawners-reached", Map.of("%max%", String.valueOf(max))));
                  } else {
                     String key = keyOf(event.getBlock().getLocation());
                     SpawnerData data = new SpawnerData(key, mob.getId(), 1, player.getUniqueId());
                     this.module.getStorage().put(data);
                     this.module.getStorage().save();
                     player.sendMessage(this.module.getConfig().getMessage("spawner-placed", Map.of("%mob_name%", mob.getName())));
                     this.module.getConfig().getSound("spawner-placed").play(player);
                  }
               }
            }
         }
      }
   }

   private void onBreak$locked(BlockBreakEvent event) {
      if (event.getBlock().getType() == Material.SPAWNER) {
         String key = keyOf(event.getBlock().getLocation());
         SpawnerData data = this.module.getStorage().get(key);
         Player player = event.getPlayer();
         if (data == null) {
            if (!this.module.getConfig().isAllowBreakNaturalSpawner() && player.getGameMode() != GameMode.CREATIVE) {
               event.setCancelled(true);
            }
         } else {
            event.setCancelled(true);
            boolean owner = data.getOwner() != null && data.getOwner().equals(player.getUniqueId());
            if (!owner && !player.hasPermission("darkcore.spawner.bypass.owner")) {
               player.sendMessage(this.module.getConfig().getMessage("not-your-spawner"));
            } else {
               ItemStack tool = player.getInventory().getItemInMainHand();
               Enchantment silkTouchEnchant = Enchantment.getByKey(NamespacedKey.minecraft("silk_touch"));
               boolean silkTouch = silkTouchEnchant != null && tool.containsEnchantment(silkTouchEnchant);
               if (this.module.getConfig().isSilkTouchRequired() && player.getGameMode() != GameMode.CREATIVE && !silkTouch) {
                  player.sendMessage(this.module.getConfig().getMessage("silk-touch-required"));
               } else {
                  MobDefinition mob = this.module.getMobRegistry().get(data.getMobId()).orElse(null);
                  event.getBlock().setType(Material.AIR);
                  this.module.getStorage().remove(key);
                  DarkFixes.spawnerContents(player, data, event);
                  this.module.getStorage().save();
                  if (mob != null && player.getGameMode() != GameMode.CREATIVE) {
                     ItemStack drop = this.module.getItemFactory().build(mob, data.getAmount());
                     Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack[]{drop});

                     for (ItemStack overflow : leftover.values()) {
                        DarkGuards.drop(player.getWorld(), event.getBlock().getLocation(), overflow);
                     }
                  }

                  this.module.getConfig().getSound("spawner-broken").play(player);
               }
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onInteract(PlayerInteractEvent event) {
      if (event.getHand() == EquipmentSlot.HAND) {
         if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block block = event.getClickedBlock();
            if (block != null && block.getType() == Material.SPAWNER) {
               String key = keyOf(block.getLocation());
               SpawnerData data = this.module.getStorage().get(key);
               if (data != null) {
                  Player player = event.getPlayer();
                  ItemStack hand = player.getInventory().getItemInMainHand();
                  String heldMobId = this.module.getItemFactory().identify(hand);
                  if (heldMobId != null && heldMobId.equalsIgnoreCase(data.getMobId())) {
                     event.setCancelled(true);
                     this.stack(player, data, hand);
                  } else if (!player.hasPermission("darkcore.spawner.use")) {
                     event.setCancelled(true);
                     player.sendMessage(this.module.getConfig().getMessage("no-permission"));
                  } else {
                     event.setCancelled(true);
                     this.module.getConfig().getSound("spawner-open").play(player);
                     player.openInventory(this.module.getGui().build(player, key, 0));
                  }
               }
            }
         }
      }
   }

   private void stack$locked(Player player, SpawnerData data, ItemStack hand) {
      int max = this.module.getConfig().getMaxSpawnerStack();
      if (data.getAmount() >= max) {
         player.sendMessage(this.module.getConfig().getMessage("stack-full"));
      } else {
         int space = max - data.getAmount();
         int add = Math.min(space, hand.getAmount());
         data.setAmount(data.getAmount() + add);
         hand.setAmount(hand.getAmount() - add);
         this.module.getStorage().save();
         player.sendMessage(this.module.getConfig().getMessage("stack-added", Map.of("%amount%", String.valueOf(add))));
         this.module.getConfig().getSound("stack-added").play(player);
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onNaturalSpawn(CreatureSpawnEvent event) {
      if (event.getSpawnReason() == SpawnReason.SPAWNER) {
         if (!this.module.getConfig().isAllowNaturalSpawner()) {
            Block below = event.getLocation().getBlock();
            if (this.module.getStorage().get(keyOf(below.getLocation())) == null) {
               event.setCancelled(true);
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent var1) {
      synchronized (SpawnerData.class) {
         this.onBreak$locked(var1);
      }
   }

   private void stack(Player var1, SpawnerData var2, ItemStack var3) {
      synchronized (SpawnerData.class) {
         this.stack$locked(var1, var2, var3);
      }
   }
}
