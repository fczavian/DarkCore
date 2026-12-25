package me.better.darkcore.crates.listener;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import me.better.darkcore.crates.CrateItemFactory;
import me.better.darkcore.util.ColorUtil;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Effects for crate items tagged with "ability" in a crate file:
 * void_walkers (boots: double jump, Speed II after it, no fall damage),
 * shadow_legs (leggings: short invisibility when you sneak),
 * no_knockback (weapon: hits deal no knockback).
 */
public final class CrateItemAbilities implements Listener {
   private static final long SHADOW_COOLDOWN_MS = 20_000L;
   private final NamespacedKey key;
   // Players whose flight we switched on for the double jump; nobody else's flight is touched.
   private final Set<UUID> jumpers = new HashSet<>();
   private final Map<UUID, Long> shadowCooldown = new HashMap<>();

   public CrateItemAbilities(JavaPlugin plugin) {
      this.key = CrateItemFactory.abilityKey(plugin);
   }

   private boolean has(ItemStack item, String ability) {
      if (item == null || !item.hasItemMeta()) {
         return false;
      }
      String value = item.getItemMeta().getPersistentDataContainer().get(this.key, PersistentDataType.STRING);
      return ability.equals(value);
   }

   private static boolean survival(Player p) {
      return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
   }

   // ---- Void Walkers ----

   @EventHandler(ignoreCancelled = true)
   public void onMove(PlayerMoveEvent e) {
      Player p = e.getPlayer();
      boolean wearing = this.has(p.getInventory().getBoots(), "void_walkers");
      UUID id = p.getUniqueId();
      if (wearing && survival(p)) {
         if (p.isOnGround() && !p.getAllowFlight()) {
            p.setAllowFlight(true);
            this.jumpers.add(id);
         }
      } else if (this.jumpers.remove(id) && survival(p)) {
         p.setAllowFlight(false);
         p.setFlying(false);
      }
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onDoubleJump(PlayerToggleFlightEvent e) {
      Player p = e.getPlayer();
      if (!this.jumpers.contains(p.getUniqueId()) || !survival(p) || !e.isFlying()) {
         return;
      }

      e.setCancelled(true);
      p.setFlying(false);
      p.setAllowFlight(false);
      if (!this.has(p.getInventory().getBoots(), "void_walkers")) {
         this.jumpers.remove(p.getUniqueId());
         return;
      }

      Vector v = p.getLocation().getDirection().setY(0);
      if (v.lengthSquared() > 0) {
         v.normalize().multiply(0.6);
      }
      p.setVelocity(v.setY(0.9));
      p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1, false, true, true));
      p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 12, 0.3, 0.1, 0.3, 0.02);
      p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.8F, 1.2F);
   }

   @EventHandler(ignoreCancelled = true)
   public void onFall(EntityDamageEvent e) {
      if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p
         && this.has(p.getInventory().getBoots(), "void_walkers")) {
         e.setCancelled(true);
      }
   }

   // ---- Shadow Legs ----

   @EventHandler(ignoreCancelled = true)
   public void onSneak(PlayerToggleSneakEvent e) {
      Player p = e.getPlayer();
      if (!e.isSneaking() || !this.has(p.getInventory().getLeggings(), "shadow_legs")) {
         return;
      }

      long now = System.currentTimeMillis();
      Long last = this.shadowCooldown.get(p.getUniqueId());
      if (last != null && now - last < SHADOW_COOLDOWN_MS) {
         long left = (SHADOW_COOLDOWN_MS - (now - last) + 999) / 1000;
         this.bar(p, "&#8B04FBShadow Legs &frecharging: &#8B04FB" + left + "s");
         return;
      }

      this.shadowCooldown.put(p.getUniqueId(), now);
      p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 100, 0, false, false, true));
      p.getWorld().spawnParticle(Particle.LARGE_SMOKE, p.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.01);
      p.playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.8F, 1.0F);
      this.bar(p, "&#8B04FBYou faded into the shadows &f(5s)");
   }

   // ---- Dark Sword ----

   @EventHandler(ignoreCancelled = true)
   public void onKnockback(EntityPushedByEntityAttackEvent e) {
      if (e.getPushedBy() instanceof Player p && this.has(p.getInventory().getItemInMainHand(), "no_knockback")) {
         e.setCancelled(true);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      if (this.jumpers.remove(id) && survival(e.getPlayer())) {
         e.getPlayer().setAllowFlight(false);
      }
      this.shadowCooldown.remove(id);
   }

   private void bar(Player p, String text) {
      p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacy(ColorUtil.color(text)));
   }

   /** Takes back the double-jump flight we handed out, e.g. on /darkcore reload. */
   public void shutdown() {
      for (UUID id : this.jumpers) {
         Player p = Bukkit.getPlayer(id);
         if (p != null && survival(p)) {
            p.setAllowFlight(false);
            p.setFlying(false);
         }
      }
      this.jumpers.clear();
   }
}
