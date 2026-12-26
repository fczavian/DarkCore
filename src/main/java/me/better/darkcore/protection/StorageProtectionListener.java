package me.better.darkcore.protection;

import java.util.List;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Painting;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.DoubleChestInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import static me.better.darkcore.protection.LandAccess.Action.STORAGE;

/** Supplement native protection for item exchange. Never override a provider's cancellation. */
final class StorageProtectionListener implements Listener {
   private final boolean physical;
   private final boolean automation;
   private static final Set<String> EXCHANGE = Set.of("LECTERN", "CHISELED_BOOKSHELF", "DECORATED_POT",
      "JUKEBOX", "CAMPFIRE", "SOUL_CAMPFIRE", "COMPOSTER", "BEEHIVE", "BEE_NEST", "RESPAWN_ANCHOR",
      "CAULDRON", "WATER_CAULDRON", "LAVA_CAULDRON", "POWDER_SNOW_CAULDRON", "SHELF", "VAULT", "SUSPICIOUS_SAND", "SUSPICIOUS_GRAVEL");

   StorageProtectionListener(ProtectionModule module) {
      physical = module.yaml().getBoolean("access.protect-physical-storage", true);
      automation = module.yaml().getBoolean("access.guard-automation", true);
   }

   private static List<Location> targets(Inventory inventory) {
      if (inventory instanceof DoubleChestInventory both) {
         return List.of(both.getLeftSide().getLocation(), both.getRightSide().getLocation());
      }
      InventoryHolder holder = inventory.getHolder(false);
      if (holder instanceof BlockState || holder instanceof DoubleChest
         || holder instanceof Entity && !(holder instanceof Player)) {
         Location location = inventory.getLocation();
         if (location != null) return List.of(location);
      }
      return List.of();
   }

   private boolean denied(Player player, Inventory inventory) {
      return physical && targets(inventory).stream().anyMatch(at -> !LandAccess.allows(player, at, STORAGE));
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void open(InventoryOpenEvent event) {
      if (event.getPlayer() instanceof Player p && denied(p, event.getInventory())) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void click(InventoryClickEvent event) {
      if (event.getWhoClicked() instanceof Player p && denied(p, event.getView().getTopInventory())) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void drag(InventoryDragEvent event) {
      if (event.getWhoClicked() instanceof Player p && denied(p, event.getView().getTopInventory())) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void interact(PlayerInteractEvent event) {
      if (!physical || event.getClickedBlock() == null || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
      var block = event.getClickedBlock();
      String material = block.getType().name();
      if ((EXCHANGE.contains(material) || material.endsWith("_SHELF") || block.getState(false) instanceof Container)
         && !LandAccess.allows(event.getPlayer(), block.getLocation(), STORAGE)) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void entity(PlayerInteractEntityEvent event) {
      checkEntity(event);
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void interactAt(PlayerInteractAtEntityEvent event) {
      checkEntity(event);
   }

   private void checkEntity(PlayerInteractEntityEvent event) {
      Entity entity = event.getRightClicked();
      if (physical && (entity instanceof ItemFrame || entity instanceof ArmorStand
         || entity instanceof InventoryHolder && !(entity instanceof Player))
         && !LandAccess.allows(event.getPlayer(), entity.getLocation(), STORAGE)) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void armor(PlayerArmorStandManipulateEvent event) {
      if (physical && !LandAccess.allows(event.getPlayer(), event.getRightClicked().getLocation(), STORAGE)) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void move(InventoryMoveItemEvent event) {
      if (!automation) return;
      var destinations = targets(event.getDestination());
      var sources = targets(event.getSource());
      // An automation bridge with only one physical endpoint cannot establish a common boundary.
      if (sources.isEmpty() != destinations.isEmpty()) {
         event.setCancelled(true);
         return;
      }
      for (Location from : sources) {
         for (Location to : destinations) {
            if (!LandAccess.transfer(from, to)) {
               event.setCancelled(true);
               return;
            }
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void pickup(InventoryPickupItemEvent event) {
      if (!automation) return;
      for (Location to : targets(event.getInventory())) {
         if (event.getItem().getOwner() != null || !LandAccess.transfer(event.getItem().getLocation(), to)) {
            event.setCancelled(true);
            return;
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void takeBook(PlayerTakeLecternBookEvent event) {
      if (physical && !LandAccess.allows(event.getPlayer(), event.getLectern().getLocation(), STORAGE)) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void joinChest(BlockPlaceEvent event) {
      Block block = event.getBlockPlaced();
      if (!physical || !(block.getBlockData() instanceof Chest chest) || chest.getType() == Chest.Type.SINGLE) return;
      Block other = block.getRelative(partner(chest.getFacing(), chest.getType()));
      if (!LandAccess.allows(event.getPlayer(), other.getLocation(), STORAGE)
         || !LandAccess.transfer(block.getLocation(), other.getLocation())) event.setCancelled(true);
   }

   static BlockFace partner(BlockFace facing, Chest.Type type) {
      if (type == Chest.Type.SINGLE) throw new IllegalArgumentException("Single chest has no partner");
      BlockFace clockwise = switch (facing) {
         case NORTH -> BlockFace.EAST;
         case EAST -> BlockFace.SOUTH;
         case SOUTH -> BlockFace.WEST;
         case WEST -> BlockFace.NORTH;
         default -> throw new IllegalArgumentException("Invalid chest direction");
      };
      return type == Chest.Type.LEFT ? clockwise : clockwise.getOppositeFace();
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void vehicleDamage(org.bukkit.event.vehicle.VehicleDamageEvent event) {
      if (event.getVehicle() instanceof InventoryHolder && deniedDamage(event.getAttacker(), event.getVehicle())) {
         event.setCancelled(true);
      }
   }

   private boolean deniedDamage(Entity source, Entity target) {
      if (!physical) return false;
      if (source instanceof Projectile arrow && arrow.getShooter() instanceof Player shooter) source = shooter;
      return source instanceof Player actor && !LandAccess.allows(actor, target.getLocation(), STORAGE);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void damage(EntityDamageByEntityEvent event) {
      Entity target = event.getEntity();
      if ((target instanceof ItemFrame || target instanceof ArmorStand || target instanceof Painting
         || target instanceof org.bukkit.entity.Vehicle && target instanceof InventoryHolder)
         && deniedDamage(event.getDamager(), target)) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void remove(HangingBreakByEntityEvent event) {
      if (deniedDamage(event.getRemover(), event.getEntity())) event.setCancelled(true);
   }

   private boolean protectBlast(Block block) {
      if (!physical) return false;
      if (block.getType() == org.bukkit.Material.SPAWNER) {
         var module = me.better.darkcore.util.DarkGuards.module("spawner", me.better.darkcore.spawner.SpawnerModule.class);
         return module != null && module.getStorage().get(
            me.better.darkcore.spawner.listener.SpawnerBlockListener.keyOf(block.getLocation())) != null;
      }
      if (!EXCHANGE.contains(block.getType().name()) && !(block.getState(false) instanceof Container)) return false;
      String claim = LandAccess.claimIdentity(block.getLocation());
      return claim == null || claim.startsWith("claim/");
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void blast(org.bukkit.event.entity.EntityExplodeEvent event) {
      event.blockList().removeIf(this::protectBlast);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void blast(BlockExplodeEvent event) {
      event.blockList().removeIf(this::protectBlast);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void burn(BlockBurnEvent event) {
      if (protectBlast(event.getBlock())) event.setCancelled(true);
   }

   private void piston(BlockPistonEvent event, List<Block> moved) {
      if (!automation) return;
      var base = event.getBlock().getLocation();
      for (Block block : moved) {
         if (!LandAccess.transfer(base, block.getLocation())
            || !LandAccess.transfer(base, block.getRelative(event.getDirection()).getLocation())) {
            event.setCancelled(true);
            return;
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void extend(BlockPistonExtendEvent event) {
      if (automation && !LandAccess.transfer(event.getBlock().getLocation(),
         event.getBlock().getRelative(event.getDirection()).getLocation())) event.setCancelled(true);
      else piston(event, event.getBlocks());
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void retract(BlockPistonRetractEvent event) {
      piston(event, event.getBlocks());
   }
}
