package me.better.darkcore.killmessages;

import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import me.better.darkcore.util.PublicItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Trident;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class KillMessagesModule implements HuntModule, Listener {
   private final JavaPlugin plugin;
   private ModuleConfig config;

   public KillMessagesModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "killmessages";
   }

   @Override
   public void enable() {
      this.config = new ModuleConfig(this.plugin, "killmessages/config.yml");
      this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
   }

   @Override
   public void disable() {
      HandlerList.unregisterAll(this);
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onDeath(PlayerDeathEvent event) {
      if (this.config.yaml().getBoolean("enabled", true)) {
         ConfigurationSection messages = this.config.yaml().getConfigurationSection("death-messages");
         if (messages != null) {
            Player victim = event.getEntity();
            Player killer = victim.getKiller();
            EntityDamageEvent last = victim.getLastDamageCause();
            String attacker = "";
            String key;
            if (killer != null && killer != victim) {
               key = "KILLED";
               attacker = killer.getName();
            } else {
               key = last != null ? last.getCause().name() : "CUSTOM";
               Entity damager = this.damagerOf(last);
               if (damager != null) {
                  attacker = damager instanceof Player p ? p.getName() : damager.getName();
               }
            }

            String template = messages.getString(key);
            if (template == null) {
               template = messages.getString("CUSTOM");
            }

            if (template != null) {
               if (template.isEmpty()) {
                  event.deathMessage(null);
               } else {
                  String text = template.replace("%victim%", victim.getName()).replace("%attacker%", attacker);
                  Component message = LegacyComponentSerializer.legacySection().deserialize(ColorUtil.color(text));
                  if (key.equals("KILLED")) {
                     ItemStack weapon = weapon(event, killer);
                     if (weapon != null && !weapon.isEmpty()) {
                        message = message.append(Component.text(" using ", NamedTextColor.GRAY))
                           .append(PublicItem.name(PublicItem.copy(weapon)));
                     }
                  }
                  event.deathMessage(message);
               }
            }
         }
      }
   }

   private ItemStack weapon(PlayerDeathEvent event, Player killer) {
      Entity direct = event.getDamageSource().getDirectEntity();
      if (direct == null || event.getDamageSource().getCausingEntity() != killer
            || !org.bukkit.Bukkit.isOwnedByCurrentRegion(direct)) return null;
      if (direct instanceof Trident trident) return trident.getItemStack();
      if (direct instanceof AbstractArrow arrow) return arrow.getWeapon();
      if (direct == killer)
         return killer.getInventory().getItemInMainHand();
      return null;
   }

   private Entity damagerOf(EntityDamageEvent last) {
      if (last instanceof EntityDamageByEntityEvent byEntity) {
         Entity damager = byEntity.getDamager();
         return damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter ? shooter : damager;
      } else {
         return null;
      }
   }
}
