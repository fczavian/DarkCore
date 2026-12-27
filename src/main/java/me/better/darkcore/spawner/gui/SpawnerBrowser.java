package me.better.darkcore.spawner.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import me.better.darkcore.protection.SafeTravel;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.spawner.SpawnerAccess;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.spawner.listener.SpawnerBlockListener;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class SpawnerBrowser implements InventoryHolder {
   private static final int SIZE = 45;
   private static final String ADMIN = "darkcore.spawner.admin";
   private final Inventory menu;
   private final UUID viewer;
   private final UUID filter;
   private final int page;
   private final int pages;
   private final List<SpawnerData> entries;

   public static void open(SpawnerModule module, Player player, int requested, UUID filter) {
      if (!player.hasPermission(ADMIN)) {
         player.sendMessage(module.getConfig().getMessage("no-permission"));
         return;
      }
      player.openInventory(new SpawnerBrowser(module, player, requested, filter).menu);
   }

   private SpawnerBrowser(SpawnerModule module, Player player, int requested, UUID filter) {
      this.filter = filter;
      viewer = player.getUniqueId();
      var all = new ArrayList<>(module.getStorage().getAll().values());
      if (filter != null) all.removeIf(data -> !filter.equals(data.getOwner()));
      pages = Math.max(1, (all.size() + SIZE - 1) / SIZE);
      page = Math.clamp(requested, 0, pages - 1);
      entries = List.copyOf(all.subList(page * SIZE, Math.min(all.size(), (page + 1) * SIZE)));
      String title = filter == null ? "Spawners" : Bukkit.getOfflinePlayer(filter).getName() + "'s spawners";
      menu = Bukkit.createInventory(this, 54, ColorUtil.color("&8" + title + "  &3" + (page + 1) + " &7/ &3" + pages));
      for (int i = 0; i < entries.size(); i++) {
         var data = entries.get(i);
         var mob = module.getMobRegistry().get(data.getMobId()).orElse(null);
         String name = mob == null ? data.getMobId() : mob.getName();
         String[] at = data.getLocationKey().split(";");
         String coords = at.length == 4 ? at[1] + "  " + at[2] + "  " + at[3] : "?";
         String owner = data.getOwner() == null ? null : Bukkit.getOfflinePlayer(data.getOwner()).getName();
         if (owner == null) owner = data.getOwner() == null ? "Unknown" : data.getOwner().toString();
         menu.setItem(i, ItemBuilder.of(Material.SPAWNER).name(name + "  &6&l" + data.getAmount() + "x")
            .lore(List.of("", "&7Placed by  &f" + owner, "&7World  &b" + at[0], "&7XYZ  &f" + coords,
               "", "&eClick to teleport")).build());
      }
      if (entries.isEmpty()) menu.setItem(22, ItemBuilder.of(Material.BARRIER).name("&7No placed spawners").build());
      for (int i = SIZE; i < 54; i++) menu.setItem(i, ItemBuilder.of(Material.BLACK_STAINED_GLASS_PANE).name(" ").build());
      if (page > 0) menu.setItem(45, ItemBuilder.of(Material.ARROW).name("&e← Previous page").build());
      if (page + 1 < pages) menu.setItem(53, ItemBuilder.of(Material.ARROW).name("&eNext page →").build());
      long total = all.stream().mapToLong(SpawnerData::getAmount).sum();
      menu.setItem(49, ItemBuilder.of(Material.COMPASS).name("&b&lSpawner overview")
         .lore(List.of("&7Locations  &f" + all.size(), "&7Total spawners  &6" + total, "", "&eClick to refresh")).build());
   }

   public Inventory getInventory() {
      return menu;
   }

   public void click(SpawnerModule module, InventoryClickEvent event) {
      boolean cancelled = event.isCancelled();
      event.setCancelled(true);
      if (cancelled || event.getClick() != ClickType.LEFT || event.getRawSlot() < 0 || event.getRawSlot() >= menu.getSize()
         || !(event.getWhoClicked() instanceof Player player) || !viewer.equals(player.getUniqueId())) return;
      int slot = event.getRawSlot();
      FoliaTasks.entity(module.getPlugin(), player, () -> {
         if (player.getOpenInventory().getTopInventory().getHolder() != this) return;
         if (!player.hasPermission(ADMIN)) {
            player.closeInventory();
            return;
         }
         if (slot == 49) open(module, player, page, filter);
         else if (slot == 45 && page > 0) open(module, player, page - 1, filter);
         else if (slot == 53 && page + 1 < pages) open(module, player, page + 1, filter);
         else if (slot >= 0 && slot < entries.size()) {
            player.closeInventory();
            teleport(module, player, entries.get(slot));
         }
      });
   }

   private static void teleport(SpawnerModule module, Player player, SpawnerData data) {
      var plugin = module.getPlugin();
      var at = SpawnerBlockListener.locationOf(data.getLocationKey());
      Runnable failed = () -> player.sendMessage(ColorUtil.color("&c⚠ This spawner is no longer available."));
      if (at == null) {
         failed.run();
         return;
      }
      at.getWorld().getChunkAtAsync(at, false).whenComplete((chunk, error) -> {
         if (!plugin.isEnabled()) return;
         if (error != null || chunk == null) {
            FoliaTasks.entity(plugin, player, failed);
            return;
         }
         Bukkit.getRegionScheduler().execute(plugin, at, () -> {
            boolean valid = at.isChunkLoaded() && module.getStorage().get(data.getLocationKey()) == data
               && SpawnerAccess.matches(at.getBlock(), data);
            Location landing = valid ? findLanding(at) : null;
            FoliaTasks.entity(plugin, player, () -> {
               if (!valid || !player.hasPermission(ADMIN) || module.getStorage().get(data.getLocationKey()) != data) {
                  failed.run();
                  return;
               }
               if (landing == null) {
                  player.sendMessage(ColorUtil.color("&c⚠ No room to stand near this spawner."));
                  return;
               }
               if (!LandAccess.allows(player, landing, LandAccess.Action.ENTER)) {
                  player.sendMessage(ColorUtil.color("&c⚠ Entry to this location is restricted."));
                  return;
               }
               player.teleportAsync(landing).whenComplete((ok, teleportError) -> {
                  if (!Boolean.TRUE.equals(ok) && plugin.isEnabled()) FoliaTasks.entity(plugin, player,
                     () -> player.sendMessage(ColorUtil.color("&c⚠ Teleport cancelled.")));
               });
            });
         });
      });
   }

   private static Location findLanding(Location center) {
      var world = center.getWorld();
      for (int radius = 0; radius <= 3; radius++) {
         for (int dy : new int[]{1, 0, 2, -1, 3, -2}) {
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
               if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
               Location feet = center.clone().add(x, dy - 0.5, z);
               if (feet.getY() <= world.getMinHeight() || feet.getY() + 2 > world.getMaxHeight()
                  || !Bukkit.isOwnedByCurrentRegion(feet) || !feet.isChunkLoaded() || !world.getWorldBorder().isInside(feet)) continue;
               var floor = feet.clone().subtract(0, 1, 0).getBlock();
               if (floor.getType() != Material.SPAWNER && (!floor.getType().isSolid()
                  || Math.abs(floor.getBoundingBox().getMaxY() - feet.getY()) > 0.001)) continue;
               var lower = feet.getBlock();
               var upper = feet.clone().add(0, 1, 0).getBlock();
               if (lower.isPassable() && upper.isPassable() && !SafeTravel.dangerous(floor.getType().name())
                  && !SafeTravel.dangerous(lower.getType().name()) && !SafeTravel.dangerous(upper.getType().name())) {
                  if (radius > 0) feet.setDirection(center.toVector().subtract(feet.toVector()));
                  return feet;
               }
            }
         }
      }
      return null;
   }
}
