package me.better.darkcore.spawner.listener;

import me.better.darkcore.hooks.GriefPreventionHook;
import me.better.darkcore.protection.LandAccess;

import java.util.Map;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.DarkFixes;
import me.better.darkcore.spawner.SpawnerAccess;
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

   private static String denialMessage(String reason) {
      return GriefPreventionHook.SPAWNER_PROTECTED.equals(reason)
         ? ColorUtil.color("&#FF3030&l⚠ &c" + reason)
         : "Spawner blocked: " + reason;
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
               return new Location(world, x + 0.5, y + 0.5, z + 0.5);
            } catch (NumberFormatException var6) {
               return null;
            }
         }
      }
   }

   @EventHandler(
      priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true
   )
   public void onPlace(BlockPlaceEvent event) {
      if (event.getBlock().getType() == Material.SPAWNER) {
         String mobId = this.module.getItemFactory().identify(event.getItemInHand());
         if (mobId != null) {
            Player player = event.getPlayer();
            MobDefinition mob = this.module.getMobRegistry().get(mobId).orElse(null);
            if (mob != null) {
               if (!event.canBuild() || !player.hasPermission("darkcore.spawner.place")
                  || !LandAccess.spawner(player, event.getBlock().getLocation(), LandAccess.Action.PLACE)
                  || this.module.getStorage().get(keyOf(event.getBlock().getLocation())) != null) {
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
                     if (!SpawnerAccess.bind(event.getBlock(), data)) {
                        event.setCancelled(true);
                        return;
                     }
                     SpawnerAccess.display(event.getBlock(), mob.getMobType());
                     var storage = module.getStorage();
                     data.setPending("place " + data.getInstanceId());
                     storage.put(data);
                     storage.save();
                     Bukkit.getRegionScheduler().run(module.getPlugin(), event.getBlock().getLocation(), task -> {
                        if (module.getStorage() != storage || storage.get(key) != data) return;
                        if (event.isCancelled() || !event.canBuild() || !SpawnerAccess.matches(event.getBlock(), data)) {
                           storage.remove(key);
                           storage.save();
                           return;
                        }
                        data.setPending(null);
                        storage.checkpoint().thenAccept(saved -> {
                           if (!saved) {
                              module.getPlugin().getLogger().severe("Check spawner placement at " + key);
                              storage.save();
                              return;
                           }
                           player.getScheduler().run(module.getPlugin(), tick -> {
                              if (storage.get(key) != data || module.getStorage() != storage) return;
                              player.sendMessage(module.getConfig().getMessage("spawner-placed", Map.of("%mob_name%", mob.getName())));
                              module.getConfig().getSound("spawner-placed").play(player);
                           }, null);
                        });
                     });
                  }
               }
            }
         }
      }
   }

   private void handleBreak(BlockBreakEvent event) {
      if (event.getBlock().getType() == Material.SPAWNER) {
         String key = keyOf(event.getBlock().getLocation());
         SpawnerData data = this.module.getStorage().get(key);
         Player player = event.getPlayer();
         if (data == null) {
            if (SpawnerAccess.marked(event.getBlock())) {
               event.setCancelled(true);
               player.sendMessage("Spawner record unavailable. Contact an administrator.");
               return;
            }
            if (!this.module.getConfig().isAllowBreakNaturalSpawner() && player.getGameMode() != GameMode.CREATIVE) {
               event.setCancelled(true);
            }
         } else {
            event.setCancelled(true);
            String denial = SpawnerAccess.denial(module, player, data, LandAccess.Action.BREAK, null);
            if (denial != null) {
               player.sendMessage(denialMessage(denial));
            } else {
               ItemStack tool = player.getInventory().getItemInMainHand();
               Enchantment silkTouchEnchant = Enchantment.getByKey(NamespacedKey.minecraft("silk_touch"));
               boolean silkTouch = silkTouchEnchant != null && tool.containsEnchantment(silkTouchEnchant);
               if (this.module.getConfig().isSilkTouchRequired() && player.getGameMode() != GameMode.CREATIVE && !silkTouch) {
                  player.sendMessage(this.module.getConfig().getMessage("silk-touch-required"));
               } else {
                  MobDefinition mob = this.module.getMobRegistry().get(data.getMobId()).orElse(null);
                  if (!data.getItems().isEmpty() || data.getExp() > 0) {
                     player.sendMessage("Collect all stored items and XP before breaking this spawner.");
                     return;
                  }
                  if (mob == null || java.util.Arrays.stream(player.getInventory().getStorageContents())
                        .filter(java.util.Objects::isNull).count() * 64L < data.getAmount()) {
                     player.sendMessage("Make room for the spawner stack first.");
                     return;
                  }
                  beginBreak(player, data, mob, event.getBlock().getLocation(), tool.clone());
               }
            }
         }
      }
   }

   private void beginBreak(Player player, SpawnerData data, MobDefinition mob, Location at, ItemStack tool) {
      var storage = module.getStorage();
      var claim = LandAccess.claimIdentity(at);
      if (claim == null || data.getAmount() <= 0) return;
      var mode = player.getGameMode();
      String ticket = "break " + java.util.UUID.randomUUID() + " " + player.getUniqueId();
      data.setPending(ticket);
      Runnable abort = () -> {
         if (ticket.equals(data.getPending())) {
            data.setPending(null);
            storage.save();
         }
      };
      storage.checkpoint().whenComplete((saved, failure) -> {
         if (failure != null || !Boolean.TRUE.equals(saved)) { abort.run(); return; }
         if (player.getScheduler().run(module.getPlugin(), task -> {
            if (module.getStorage() != storage || !ticket.equals(data.getPending())) return;
            if (mode != player.getGameMode() || !tool.equals(player.getInventory().getItemInMainHand())
               || !data.getItems().isEmpty() || data.getExp() > 0
               || !SpawnerAccess.allowed(module, player, data, LandAccess.Action.BREAK, ticket)
               || !claim.equals(LandAccess.claimIdentity(at))) {
               abort.run();
               return;
            }
            var drop = module.getItemFactory().build(mob, 1);
            int capacity = Math.min(player.getInventory().getMaxStackSize(), drop.getMaxStackSize());
            int remaining = mode == GameMode.CREATIVE ? 0 : data.getAmount();
            long free = java.util.Arrays.stream(player.getInventory().getStorageContents())
               .filter(java.util.Objects::isNull).count();
            if (capacity <= 0 || free * capacity < remaining) { abort.run(); return; }
            at.getBlock().setType(Material.AIR, false);
            while (remaining > 0) {
               int amount = Math.min(capacity, remaining);
               ItemStack stack = drop.clone();
               stack.setAmount(amount);
               player.getInventory().setItem(player.getInventory().firstEmpty(), stack);
               remaining -= amount;
            }
            storage.remove(data.getLocationKey());
            module.removeLabel(data);
            storage.save();
            module.getConfig().getSound("spawner-broken").play(player);
         }, abort) == null) abort.run();
      });
   }

   @EventHandler(
      priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true
   )
   public void onInteract(PlayerInteractEvent event) {
      Block target = event.getClickedBlock();
      if (target != null && target.getType() == Material.SPAWNER && event.getAction() == Action.RIGHT_CLICK_BLOCK
         && (event.getHand() != EquipmentSlot.HAND || module.getStorage().get(keyOf(target.getLocation())) == null)
         && (SpawnerAccess.marked(target) || module.getStorage().get(keyOf(target.getLocation())) != null)) {
         event.setCancelled(true);
         return;
      }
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
                  boolean stacking = heldMobId != null && heldMobId.equalsIgnoreCase(data.getMobId());
                  // A denied hand item must never stack. Empty-hand GUI access uses the block result.
                  boolean itemDenied = event.useItemInHand() == org.bukkit.event.Event.Result.DENY && !hand.getType().isAir();
                  String denial = itemDenied ? "held item use denied" : SpawnerAccess.denial(module, player, data,
                     stacking ? LandAccess.Action.PLACE : LandAccess.Action.STORAGE, null);
                  if (denial != null) {
                     event.setCancelled(true);
                     player.sendMessage(denialMessage(denial));
                     return;
                  }
                  if (heldMobId != null && heldMobId.equalsIgnoreCase(data.getMobId())) {
                     event.setCancelled(true);
                     this.stack(player, data, hand);
                  } else {
                     event.setCancelled(true);
                     if (player.openInventory(this.module.getGui().build(player, key, 0)) != null) {
                        this.module.getConfig().getSound("spawner-open").play(player);
                     }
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
         data.changed();
         data.setAmount(data.getAmount() + add);
         hand.setAmount(hand.getAmount() - add);
         this.module.getStorage().save();
         player.sendMessage(this.module.getConfig().getMessage("stack-added", Map.of("%amount%", String.valueOf(add))));
         this.module.getConfig().getSound("stack-added").play(player);
      }
   }

   @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
   public void preventPhysicalSpawn(org.bukkit.event.entity.SpawnerSpawnEvent event) {
      var source = event.getSpawner();
      if (source != null && SpawnerAccess.marked(source.getBlock())) event.setCancelled(true);
   }

   @EventHandler(
      priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true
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
      priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent var1) {
      this.handleBreak(var1);
   }

   private void stack(Player var1, SpawnerData var2, ItemStack var3) {
      synchronized (SpawnerData.class) {
         this.stack$locked(var1, var2, var3);
      }
   }
}
