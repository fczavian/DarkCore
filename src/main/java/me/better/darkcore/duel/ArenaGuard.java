package me.better.darkcore.duel;

import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.util.Vector;

final class ArenaGuard implements Listener {
   private final DuelModule module;

   ArenaGuard(DuelModule module) { this.module = module; }

   private boolean observer(Player p) {
      return p.getGameMode() == org.bukkit.GameMode.SPECTATOR && p.hasPermission("darkcore.spectate");
   }

   private Match active(Location point) {
      Arena a = module.at(point);
      return a == null ? null : module.occupied.get(a);
   }

   private boolean canEdit(Player p, Location point) {
      Arena a = module.at(point);
      Match playing = module.playing.get(p.getUniqueId());
      if (a == null) return playing == null;
      if (a.generated && !a.editable(point)) return false;
      Match match = module.occupied.get(a);
      if (match == null) return playing == null && p.hasPermission("darkcore.duel.admin");
      return match == playing && match.phase == Match.Phase.FIGHT && a.editable(point);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void place(BlockPlaceEvent e) {
      if (DuelModule.bypass(e.getPlayer())) return;
      Location point = e.getBlock().getLocation();
      if (!canEdit(e.getPlayer(), point)) { e.setCancelled(true); return; }
      Match m = active(point);
      if (m == null) return;
      Material type = e.getBlock().getType();
      if (e instanceof BlockMultiPlaceEvent || e.getBlock().getState() instanceof TileState
            || type.hasGravity() || type == Material.TNT || type == Material.FIRE || type == Material.SOUL_FIRE) {
         e.setCancelled(true);
         return;
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void destroy(BlockBreakEvent e) {
      if (DuelModule.bypass(e.getPlayer())) return;
      Block b = e.getBlock();
      Location point = b.getLocation();
      if (!canEdit(e.getPlayer(), point)) { e.setCancelled(true); return; }
      Match m = active(point);
      if (m == null) return;
      if (b.getState() instanceof TileState || b.getState() instanceof InventoryHolder
            || b.getBlockData() instanceof org.bukkit.block.data.Bisected || b.getType().hasGravity()) {
         e.setCancelled(true);
         return;
      }
      e.setDropItems(false);
      e.setExpToDrop(0);
   }

   @EventHandler(ignoreCancelled = true)
   public void interact(PlayerInteractEvent e) {
      if (DuelModule.bypass(e.getPlayer())) return;
      Block block = e.getClickedBlock();
      if (block == null || active(block.getLocation()) == null) return;
      if (block.getType().isInteractable() || e.getAction() == Action.PHYSICAL)
         e.setUseInteractedBlock(Event.Result.DENY);
      if (e.getItem() != null && (e.getItem().getType().name().endsWith("_BUCKET")
            || e.getItem().getType() == Material.FLINT_AND_STEEL || e.getItem().getType() == Material.FIRE_CHARGE))
         e.setCancelled(true);
   }

   @EventHandler public void empty(PlayerBucketEmptyEvent e) {
      if (DuelModule.bypass(e.getPlayer())) return;
      if (active(e.getBlock().getLocation()) != null || module.playing.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
   }
   @EventHandler public void fill(PlayerBucketFillEvent e) {
      if (DuelModule.bypass(e.getPlayer())) return;
      if (active(e.getBlock().getLocation()) != null || module.playing.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
   }
   @EventHandler public void explode(EntityExplodeEvent e) { e.blockList().removeIf(b -> module.at(b.getLocation()) != null); }
   @EventHandler public void explode(BlockExplodeEvent e) { e.blockList().removeIf(b -> module.at(b.getLocation()) != null); }
   @EventHandler public void flow(BlockFromToEvent e) {
      if (active(e.getBlock().getLocation()) != null || active(e.getToBlock().getLocation()) != null) e.setCancelled(true);
   }
   @EventHandler public void physics(BlockPhysicsEvent e) {
      if (active(e.getBlock().getLocation()) != null) e.setCancelled(true);
   }
   @EventHandler public void piston(BlockPistonExtendEvent e) {
      if (module.at(e.getBlock().getLocation()) != null || e.getBlocks().stream().anyMatch(b -> module.at(b.getLocation()) != null || module.at(b.getRelative(e.getDirection()).getLocation()) != null)) e.setCancelled(true);
   }
   @EventHandler public void retract(BlockPistonRetractEvent e) {
      if (module.at(e.getBlock().getLocation()) != null || e.getBlocks().stream().anyMatch(b -> module.at(b.getLocation()) != null)) e.setCancelled(true);
   }

   @EventHandler(ignoreCancelled = true)
   public void damage(EntityDamageEvent e) {
      if (!(e.getEntity() instanceof Player victim)) return;
      Match match = module.playing.get(victim.getUniqueId());
      Entity source = e.getDamageSource().getCausingEntity();
      if (DuelModule.bypass(victim) || source instanceof Player admin && DuelModule.bypass(admin)) return;
      Match attacker = source instanceof Player p ? module.playing.get(p.getUniqueId()) : null;
      if (match != null && match.phase == Match.Phase.STARTING && !match.teleporting) match = null;
      if (attacker != null && attacker.phase == Match.Phase.STARTING && !attacker.teleporting) attacker = null;
      if ((match != null && match.phase != Match.Phase.FIGHT)
            || source instanceof Player && match != attacker) e.setCancelled(true);
   }

   @EventHandler(ignoreCancelled = true)
   public void move(PlayerMoveEvent e) {
      if (DuelModule.bypass(e.getPlayer())) return;
      if (e instanceof PlayerTeleportEvent || !e.hasChangedPosition()) return;
      Player p = e.getPlayer();
      Match match = module.playing.get(p.getUniqueId());
      if (match != null) {
         if (match.phase == Match.Phase.STARTING && !match.teleporting) {
            module.moved(match, p);
            return;
         }
         if (!match.arena.inFlightBounds(e.getTo(), 0)) e.setCancelled(true);
      } else if (active(e.getTo()) != null && active(e.getFrom()) == null && !observer(p)) e.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void teleport(PlayerTeleportEvent e) {
      if (DuelModule.bypass(e.getPlayer())) return;
      Match match = module.playing.get(e.getPlayer().getUniqueId());
      if (match == null) {
         if (active(e.getTo()) != null && !observer(e.getPlayer())) e.setCancelled(true);
      } else if (!match.arena.inFlightBounds(e.getTo(), 0)) e.setCancelled(true);
   }

   @EventHandler(ignoreCancelled = true)
   public void launch(ProjectileLaunchEvent e) {
      if (!(e.getEntity().getShooter() instanceof Player p) || DuelModule.bypass(p)) return;
      Match match = module.playing.get(p.getUniqueId());
      if (match == null) return;
      if (match.phase != Match.Phase.FIGHT) { e.setCancelled(true); return; }
      var projectile = e.getEntity();
      match.drops.add(projectile);
      if (!(projectile instanceof EnderPearl pearl)) return;
      pearl.getScheduler().runAtFixedRate(module.plugin, task -> {
         Location loc = pearl.getLocation();
         if (!pearl.isValid() || match.phase != Match.Phase.FIGHT || !match.arena.inFlightBounds(loc, 0)) {
            task.cancel();
            pearl.remove();
         } else if (!match.arena.inFlightBounds(loc.clone().add(pearl.getVelocity()), 2)) {
            pearl.setVelocity(new Vector(0, -0.38, 0));
            loc.getWorld().spawnParticle(Particle.SPLASH, loc, 4, .06, .05, .06, 0);
         }
      }, null, 1L, 1L);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void drop(ItemSpawnEvent e) {
      Match match = active(e.getLocation());
      if (match != null) {
         if (match.phase == Match.Phase.RESETTING) {
            e.setCancelled(true);
            return;
         }
         e.getEntity().setWillAge(false);
         match.drops.add(e.getEntity());
      }
   }

   @EventHandler public void dispense(BlockDispenseEvent e) {
      if (active(e.getBlock().getLocation()) != null) e.setCancelled(true);
   }

   @EventHandler public void hopper(org.bukkit.event.inventory.InventoryPickupItemEvent e) {
      if (active(e.getItem().getLocation()) != null) e.setCancelled(true);
   }

   @EventHandler public void moveItems(org.bukkit.event.inventory.InventoryMoveItemEvent e) {
      Location from = e.getSource().getLocation(), to = e.getDestination().getLocation();
      if (from != null && active(from) != null || to != null && active(to) != null) e.setCancelled(true);
   }

   @EventHandler public void merge(ItemMergeEvent e) {
      if (active(e.getEntity().getLocation()) != null || active(e.getTarget().getLocation()) != null) e.setCancelled(true);
   }

   @EventHandler public void pickup(EntityPickupItemEvent e) {
      Match match = active(e.getItem().getLocation());
      if (match != null && module.playing.get(e.getEntity().getUniqueId()) != match) e.setCancelled(true);
   }

   // Wait for every owning region and entity before allowing reuse.
   void reset(Match match) {
      if (!module.plugin.isEnabled()) {
         if (match.captured) match.snapshot.restoreOnShutdown();
         return;
      }
      var pending = new AtomicInteger(match.drops.size() + 1);
      Runnable complete = () -> {
         if (pending.decrementAndGet() == 0) module.occupied.remove(match.arena, match);
      };
      for (Entity entity : match.drops) {
         Runnable remove = () -> {
            if (entity.isValid()) entity.remove();
            complete.run();
         };
         if (Bukkit.isOwnedByCurrentRegion(entity)) remove.run();
         else if (module.plugin.isEnabled() && !entity.getScheduler().execute(module.plugin, remove, complete, 1)) complete.run();
      }
      if (!match.captured) complete.run();
      else match.snapshot.restore(module).whenComplete((unused, error) -> {
         if (error == null) complete.run();
         else module.plugin.getLogger().severe("Arena locked after failed reset " + match.arena.name + ": " + error);
      });
   }
}
