package me.better.darkcore.spawner.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import me.better.darkcore.spawner.MobRegistry;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.spawner.SpawnerAccess;
import me.better.darkcore.spawner.SpawnerConfig;
import me.better.darkcore.spawner.listener.SpawnerBlockListener;
import me.better.darkcore.spawner.model.DropEntry;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.spawner.storage.SpawnerStorage;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.ColorUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Hopper;
import org.bukkit.inventory.Inventory;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class SpawnerProductionTask extends BukkitRunnable implements Listener {
   private record Label(TextDisplay entity, long revision, int lift, Component fallback) {}
   private final Map<String, Label> labels = new ConcurrentHashMap<>();
   private final Map<UUID, Location> centers = new ConcurrentHashMap<>();
   private final Map<UUID, TextDisplay> focused = new ConcurrentHashMap<>();
   private ScheduledTask focusTask;
   private final Map<SpawnerData, String> transfers = new java.util.HashMap<>();
   private java.util.concurrent.CompletableFuture<Boolean> batch;
   private final JavaPlugin plugin;
   private final SpawnerConfig config;
   private final MobRegistry mobRegistry;
   private final SpawnerStorage storage;
   private boolean dirty;
   private volatile ScheduledTask task;
   private ScheduledTask hopperTask;
   private int hopperCursor;

   public SpawnerProductionTask(JavaPlugin plugin, SpawnerConfig config, MobRegistry mobRegistry, SpawnerStorage storage) {
      this.plugin = plugin;
      this.config = config;
      this.mobRegistry = mobRegistry;
      this.storage = storage;
   }

   public void start() {
      Bukkit.getPluginManager().registerEvents(this, plugin);
      this.task = FoliaTasks.globalTimer(this.plugin, this, 20L, 20L);
      if (!config.hologram().isBlank()) {
         focusTask = FoliaTasks.globalTimer(plugin, () -> {
            if (labels.isEmpty() && focused.isEmpty()) return;
            for (Player player : Bukkit.getOnlinePlayers()) {
               FoliaTasks.entity(plugin, player, () -> updateFocus(player));
            }
         }, 5L, 5L);
      }
      int interval = config.hopperInterval();
      if (interval > 0 && interval != 20) {
         hopperTask = FoliaTasks.globalTimer(plugin, () -> scan(true), interval + 1L, interval);
      }
   }

   public void stop() {
      if (focusTask != null) focusTask.cancel();
      focused.clear();
      if (hopperTask != null) hopperTask.cancel();
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      HandlerList.unregisterAll(this);
      synchronized (transfers) {
         transfers.forEach((data, ticket) -> {
            if (ticket.equals(data.getPending())) data.setPending(null);
         });
         transfers.clear();
      }
      for (Label label : labels.values()) {
         TextDisplay display = label.entity();
         if (Bukkit.isOwnedByCurrentRegion(display)) display.remove();
         else if (plugin.isEnabled()) FoliaTasks.entity(plugin, display, display::remove);
      }
      labels.clear();
      centers.clear();

      if (this.dirty) {
         this.storage.save();
         this.dirty = false;
      }
   }

   private int cursor;

   @Override
   public void run() {
      scan(false);
   }

   private void scan(boolean hopperOnly) {
      var records = List.copyOf(storage.getAll().values());
      int budget = Math.min(records.size(), Math.max(1, config.getSpawnersPerTick()));
      for (int i = 0; i < budget; i++) {
         SpawnerData data = records.get(Math.floorMod(hopperOnly ? hopperCursor++ : cursor++, records.size()));
         var at = SpawnerBlockListener.locationOf(data.getLocationKey());
         if (at == null || !at.isChunkLoaded() || data.getInstanceId() == null) continue;
         Bukkit.getRegionScheduler().execute(plugin, at, () -> {
            if (task == null || !at.isChunkLoaded() || data.getPending() != null
               || storage.get(data.getLocationKey()) != data) return;
            if (!SpawnerAccess.matches(at.getBlock(), data)) {
               removeLabel(data);
               return;
            }
            MobDefinition mob = mobRegistry.get(data.getMobId()).orElse(null);
            if (mob == null) return;
            if (!LandAccess.allows(null, at, LandAccess.Action.PRODUCE)) return;
            if (hopperOnly) {
               if (!data.getItems().isEmpty()) feedHopper(at, data, mob);
               return;
            }
            SpawnerAccess.display(at.getBlock(), mob.getMobType());
            long now = System.currentTimeMillis();
            int range = config.getActivationRange();
            if (now - data.getLastProductionMillis() >= mob.getIntervalSeconds()*1000L
               && (range <= 0 || !at.getNearbyPlayers(range).isEmpty())) {
               synchronized (SpawnerData.class) {
                  data.setLastProductionMillis(now);
                  produce(data, mob);
                  data.changed();
               }
               storage.save();
            }
            updateLabel(at, data, mob);
            if (config.hopperInterval() == 20 && !data.getItems().isEmpty()) feedHopper(at, data, mob);
         });
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      focused.remove(event.getPlayer().getUniqueId());
   }

   // Each viewer sees just one label. Aim at the block, even if the label is offset far above it.
   private void updateFocus(Player player) {
      if (task == null) return;
      Location eye = player.getEyeLocation();
      Vector direction = eye.getDirection();
      TextDisplay best = null;
      Location selected = null;
      Component fallback = null;
      double bestScore = Double.POSITIVE_INFINITY;
      for (TextDisplay display : eye.getWorld().getNearbyEntitiesByType(TextDisplay.class, eye, 24)) {
         if (!Bukkit.isOwnedByCurrentRegion(display)) continue;
         Location center = centers.get(display.getUniqueId());
         if (center == null) continue;
         Label label = labels.get(SpawnerBlockListener.keyOf(center));
         if (label == null || label.entity() != display) continue;
         double score = focusScore(direction, center.toVector().subtract(eye.toVector()));
         if (score < bestScore) {
            best = display;
            selected = center;
            fallback = label.fallback();
            bestScore = score;
         }
      }
      if (fallback != null) {
         if (bestScore <= 24) {
            var hit = player.getTargetBlockExact(24);
            if (hit != null && hit.equals(selected.getBlock())) player.sendActionBar(fallback);
         }
         best = null;
      }
      UUID id = player.getUniqueId();
      TextDisplay previous = focused.get(id);
      if (previous == best) return;
      if (previous != null) {
         focused.remove(id);
         if (previous.isValid()) player.hideEntity(plugin, previous);
      }
      if (best != null) {
         player.showEntity(plugin, best);
         focused.put(id, best);
      }
   }

   static double focusScore(Vector direction, Vector offset) {
      double distance = offset.length();
      double forward = direction.dot(offset);
      if (distance > 24 || forward <= 0 || forward < distance * 0.5) return Double.POSITIVE_INFINITY;
      // Prefer the first block hit along the sight line, then the smallest angle.
      var box = org.bukkit.util.BoundingBox.of(offset, 0.5, 0.5, 0.5);
      var hit = box.rayTrace(new Vector(), direction, 24);
      if (hit != null) return hit.getHitPosition().length();
      return 25 + (1 - forward / distance) * 100 + distance * 0.01;
   }

   @EventHandler
   public void onRemove(EntityRemoveFromWorldEvent event) {
      if (event.getEntity() instanceof TextDisplay display) {
         Location center = centers.remove(display.getUniqueId());
         if (center == null) return;
         String key = SpawnerBlockListener.keyOf(center);
         Label label = labels.get(key);
         if (label != null && label.entity() == display) labels.remove(key, label);
      }
   }

   public void removeLabel(SpawnerData data) {
      Label label = labels.remove(data.getLocationKey());
      if (label != null) {
         centers.remove(label.entity().getUniqueId());
         label.entity().remove();
      }
   }

   // Inspect only loaded blocks in the owning region. A neighboring cage can clip the side of the text.
   private int labelLift(Location at) {
      int lines = (int) config.hologram().lines().count();
      return labelLift(config.hologramOffset(), lines, dy -> {
         Location row = at.clone().add(0, dy, 0);
         if (row.getBlockY() >= row.getWorld().getMaxHeight()) return Material.BEDROCK;
         Material middle = row.getBlock().getType();
         if (!middle.isAir()) return middle;
         for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            Location side = row.clone().add(x, 0, z);
            if (Bukkit.isOwnedByCurrentRegion(side) && side.isChunkLoaded()
               && side.getBlock().getType() == Material.SPAWNER) return Material.SPAWNER;
         }
         return Material.AIR;
      });
   }

   static int labelLift(double offset, int lines, java.util.function.IntFunction<Material> row) {
      int required = Math.max(1, (int) Math.ceil(offset - 0.5 + lines * 0.25));
      int lift = 0;
      for (int y = 1; y <= lift + required; y++) {
         if (y > 24) return -1;
         Material type = row.apply(y);
         if (type == Material.SPAWNER) lift = y;
         else if (type != Material.AIR) return -1;
      }
      return lift;
   }

   private void updateLabel(Location at, SpawnerData data, MobDefinition mob) {
      if (config.hologram().isBlank()) return;
      int lift = labelLift(at);
      Label label = labels.get(data.getLocationKey());
      if (label != null && label.lift() != lift) {
         removeLabel(data);
         label = null;
      }
      TextDisplay display = label == null ? null : label.entity();
      if (display == null || !display.isValid()) {
         double offset = lift < 0 ? 0 : config.hologramOffset() + lift;
         display = at.getWorld().spawn(at.clone().add(0, offset, 0), TextDisplay.class, entity -> {
            entity.setVisibleByDefault(false);
            entity.setPersistent(false);
            entity.setInvulnerable(true);
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setShadowed(false);
            entity.setDefaultBackground(false);
            entity.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            entity.setViewRange(0.5f);
            entity.setLineWidth(270);
         });
         centers.put(display.getUniqueId(), at.clone());
      } else if (label.revision() == data.revision()) return;
      String raw = labelText(data, mob, config.hologram());
      if (lift < 0) raw = String.join(" &8• ", raw.lines().filter(line -> !line.isBlank()).toList());
      var text = LegacyComponentSerializer.legacySection().deserialize(ColorUtil.color(raw));
      if (!text.equals(display.text())) display.text(text);
      labels.put(data.getLocationKey(), new Label(display, data.revision(), lift, lift < 0 ? text : null));
   }

   static String labelText(SpawnerData data, MobDefinition mob, String template) {
      int amount = data.getAmount();
      int limit = mob.xpCapacity(amount);
      int stackSize = mob.getDrops().stream().mapToInt(drop -> drop.getMaterial().getMaxStackSize()).max().orElse(64);
      long capacity = (long) Math.max(0, mob.slotsFor(amount) - data.getItems().size()) * stackSize;
      long count = 0;
      for (ItemStack item : data.getItems()) {
         count += item.getAmount();
         capacity += item.getMaxStackSize();
      }
      return template.replace("%mob_name%", ColorUtil.strip(mob.getName())).replace("%amount%", Integer.toString(amount))
         .replace("%xp%", Integer.toString(data.getExp())).replace("%max_xp%", limit == 0 ? "∞" : Integer.toString(limit))
         .replace("%items%", Long.toString(count)).replace("%max_items%", Long.toString(capacity));
   }

   private Inventory hopperBelow(Location at) {
      if (at.getBlockY() <= at.getWorld().getMinHeight()) return null;
      var below = at.getBlock().getRelative(org.bukkit.block.BlockFace.DOWN);
      if (!(below.getBlockData() instanceof org.bukkit.block.data.type.Hopper state) || !state.isEnabled()
         || !LandAccess.transfer(at, below.getLocation()) || !(below.getState(false) instanceof Hopper hopper)) return null;
      return hopper.getInventory();
   }

   private void feedHopper(Location at, SpawnerData data, MobDefinition mob) {
      Inventory destination = hopperBelow(at);
      if (destination == null) return;
      if (destination.firstEmpty() < 0) {
         var partial = java.util.Arrays.stream(destination.getStorageContents())
            .filter(item -> item != null && item.getAmount() < item.getMaxStackSize()).toList();
         if (partial.isEmpty()) return;
         if (data.getItems().stream().noneMatch(stack -> partial.stream().anyMatch(stack::isSimilar))) return;
      }
      String ticket = "hopper " + java.util.UUID.randomUUID();
      java.util.concurrent.CompletableFuture<Boolean> saved;
      synchronized (transfers) {
         if (task == null || data.getPending() != null) return;
         data.setPending(ticket);
         transfers.put(data, ticket);
         // One durable snapshot for all hopper reservations made during this tick.
         if (batch == null) {
            batch = new java.util.concurrent.CompletableFuture<>();
            FoliaTasks.globalLater(plugin, this::saveReservations, 1);
         }
         saved = batch;
      }
      saved.whenComplete((ok, error) -> {
         if (task == null) return;
         Bukkit.getRegionScheduler().execute(plugin, at, () -> {
            Inventory live = error == null && Boolean.TRUE.equals(ok) && at.isChunkLoaded()
               && SpawnerAccess.matches(at.getBlock(), data) ? hopperBelow(at) : null;
            synchronized (transfers) {
               if (!transfers.remove(data, ticket) || !ticket.equals(data.getPending()) || storage.get(data.getLocationKey()) != data) return;
               if (live != null) {
                  synchronized (SpawnerData.class) {
                     transfer(data, config.hopperAmount(), live);
                  }
               }
               data.setPending(null);
            }
            storage.save();
            if (live != null && task != null) updateLabel(at, data, mob);
         });
      });
   }

   private void saveReservations() {
      java.util.concurrent.CompletableFuture<Boolean> current;
      synchronized (transfers) {
         if (task == null) return;
         current = batch;
         batch = null;
      }
      storage.checkpoint().whenComplete((ok, error) -> current.complete(error == null && Boolean.TRUE.equals(ok)));
   }

   static void transfer(SpawnerData data, int limit, Inventory live) {
      int moved = 0;
      var rejected = new java.util.ArrayList<ItemStack>();
      var items = data.getItems().iterator();
      while (moved < limit && items.hasNext()) {
         ItemStack source = items.next();
         if (rejected.stream().anyMatch(source::isSimilar)) continue;
         int count = Math.min(source.getAmount(), limit - moved);
         ItemStack offered = source.clone();
         offered.setAmount(count);
         int accepted = count - live.addItem(offered).values().stream().mapToInt(ItemStack::getAmount).sum();
         if (accepted < count) rejected.add(source);
         if (accepted == 0) continue;
         if (accepted == source.getAmount()) items.remove();
         else source.setAmount(source.getAmount() - accepted);
         moved += accepted;
      }
      if (moved > 0) data.changed();
   }

   private void produce(SpawnerData data, MobDefinition mob) {
      List<ItemStack> items = data.getItems();
      int units = Math.max(1, data.getAmount());

      for (DropEntry drop : mob.getDrops()) {
         long remaining = 0;
         for (int unit = 0; unit < units; unit++) {
            if (ThreadLocalRandom.current().nextDouble(100.0) < drop.getChance()) remaining += drop.getAmount();
         }
         if (remaining > 0) addToStorage(items, drop, mob.slotsFor(units), remaining);
      }
      data.setExp(mob.nextXp(data.getExp(), units, config.xpMultiplier()));
   }

   private void addToStorage(List<ItemStack> items, DropEntry drop, int maxSlots, long remaining) {

      for (ItemStack stack : items) {
         if (stack.getType() == drop.getMaterial()) {
            int space = stack.getMaxStackSize() - stack.getAmount();
            if (space > 0) {
               int add = (int) Math.min(space, remaining);
               stack.setAmount(stack.getAmount() + add);
               remaining -= add;
               if (remaining <= 0) {
                  return;
               }
            }
         }
      }

      while (remaining > 0 && items.size() < maxSlots) {
         ItemStack fresh = new ItemStack(drop.getMaterial());
         int add = (int) Math.min(fresh.getMaxStackSize(), remaining);
         fresh.setAmount(add);
         items.add(fresh);
         remaining -= add;
      }
   }

}
