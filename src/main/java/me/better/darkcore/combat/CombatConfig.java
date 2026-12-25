package me.better.darkcore.combat;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

public class CombatConfig {
   private final ModuleConfig config;
   private Set<String> safezoneWorldsCache;
   private Set<String> enderpearlCooldownWorldsCache;
   private Set<Material> disabledItemsCache;
   private Set<String> allowedCommandsCache;
   private Set<String> blockedCommandsCache;
   private Set<TeleportCause> allowedTeleportCausesCache;

   public CombatConfig(ModuleConfig config) {
      this.config = config;
   }

   public boolean isDebug() {
      return this.config.yaml().getBoolean("debug", false);
   }

   public EventPriority getCommandBlockingPriority() {
      return this.matchPriority(this.config.yaml().getString("event_priorities.command_blocking", "LOW"), EventPriority.LOW);
   }

   public EventPriority getCombatDamagePriority() {
      return this.matchPriority(this.config.yaml().getString("event_priorities.combat_damage", "HIGH"), EventPriority.HIGH);
   }

   public EventPriority getPlayerMovementPriority() {
      return this.matchPriority(this.config.yaml().getString("event_priorities.player_movement", "HIGH"), EventPriority.HIGH);
   }

   private EventPriority matchPriority(String name, EventPriority fallback) {
      if (name == null) {
         return fallback;
      } else {
         try {
            return EventPriority.valueOf(name.toUpperCase());
         } catch (IllegalArgumentException var4) {
            return fallback;
         }
      }
   }

   public long getCombatDurationSeconds() {
      return parseDuration(this.config.yaml().getString("combat.duration", "15s"));
   }

   public boolean isWhitelistMode() {
      return "whitelist".equalsIgnoreCase(this.config.yaml().getString("combat.command_block_mode", "whitelist"));
   }

   public Set<String> getBlockedCommands() {
      if (this.blockedCommandsCache != null) {
         return this.blockedCommandsCache;
      } else {
         Set<String> result = this.lowercaseSet(this.config.yaml().getStringList("combat.blocked_commands"));
         this.blockedCommandsCache = result;
         return result;
      }
   }

   public Set<String> getAllowedCommands() {
      if (this.allowedCommandsCache != null) {
         return this.allowedCommandsCache;
      } else {
         Set<String> result = this.lowercaseSet(this.config.yaml().getStringList("combat.allowed_commands"));
         this.allowedCommandsCache = result;
         return result;
      }
   }

   public boolean isExemptAdminKick() {
      return this.config.yaml().getBoolean("combat.exempt_admin_kick", false);
   }

   public boolean isCommandBlockOpBypassEnabled() {
      return this.config.yaml().getBoolean("combat.command_block_op_bypass", true);
   }

   public boolean isLogoutPenaltyEnabled() {
      return this.config.yaml().getBoolean("combat.logout_penalty.enabled", true);
   }

   public boolean isLogoutKill() {
      return this.config.yaml().getBoolean("combat.logout_penalty.kill", true);
   }

   public boolean isLogoutDropInventory() {
      return this.config.yaml().getBoolean("combat.logout_penalty.drop_inventory", true);
   }

   public boolean isLogoutDropArmor() {
      return this.config.yaml().getBoolean("combat.logout_penalty.drop_armor", true);
   }

   public boolean isLogoutDropOffhand() {
      return this.config.yaml().getBoolean("combat.logout_penalty.drop_offhand", true);
   }

   public boolean isLogoutBroadcast() {
      return this.config.yaml().getBoolean("combat.logout_penalty.broadcast", true);
   }

   public Set<TeleportCause> getAllowedTeleportCauses() {
      if (this.allowedTeleportCausesCache != null) {
         return this.allowedTeleportCausesCache;
      } else {
         Set<TeleportCause> causes = new HashSet<>();

         for (String name : this.config.yaml().getStringList("combat.allowed_teleport_causes")) {
            try {
               causes.add(TeleportCause.valueOf(name.toUpperCase()));
            } catch (IllegalArgumentException var5) {
            }
         }

         this.allowedTeleportCausesCache = causes;
         return causes;
      }
   }

   public boolean isItemRestrictionsEnabled() {
      return this.config.yaml().getBoolean("combat.item_restrictions.enabled", true);
   }

   public Set<Material> getDisabledItems() {
      if (this.disabledItemsCache != null) {
         return this.disabledItemsCache;
      } else {
         Set<Material> materials = new HashSet<>();

         for (String name : this.config.yaml().getStringList("combat.item_restrictions.disabled_items")) {
            Material material = Material.matchMaterial(name);
            if (material != null) {
               materials.add(material);
            }
         }

         this.disabledItemsCache = materials;
         return materials;
      }
   }

   public boolean isRefreshCombatOnLand() {
      return this.config.yaml().getBoolean("enderpearl.refresh_combat_on_land", false);
   }

   public boolean isEnderpearlCooldownEnabled() {
      return this.config.yaml().getBoolean("enderpearl_cooldown.enabled", true);
   }

   public long getEnderpearlCooldownSeconds() {
      return parseDuration(this.config.yaml().getString("enderpearl_cooldown.duration", "10s"));
   }

   public boolean isEnderpearlCooldownInCombatOnly() {
      return this.config.yaml().getBoolean("enderpearl_cooldown.in_combat_only", true);
   }

   public Set<String> getEnderpearlCooldownWorlds() {
      if (this.enderpearlCooldownWorldsCache != null) {
         return this.enderpearlCooldownWorldsCache;
      } else {
         ConfigurationSection section = this.config.yaml().getConfigurationSection("enderpearl_cooldown.worlds");
         Set<String> worlds = new HashSet<>();
         if (section != null) {
            for (Entry<String, Object> entry : section.getValues(false).entrySet()) {
               if (Boolean.TRUE.equals(entry.getValue())) {
                  worlds.add(entry.getKey().toLowerCase());
               }
            }
         }

         this.enderpearlCooldownWorldsCache = worlds;
         return worlds;
      }
   }

   public boolean isSafezoneEnabled() {
      return this.config.yaml().getBoolean("safezone_protection.enabled", true);
   }

   public Material getBarrierMaterial() {
      Material material = Material.matchMaterial(this.config.yaml().getString("safezone_protection.barrier_material", "BEDROCK"));
      return material != null ? material : Material.BEDROCK;
   }

   public int getBarrierDetectionRadius() {
      return Math.max(1, this.config.yaml().getInt("safezone_protection.barrier_detection_radius", 5));
   }

   public int getBarrierHeight() {
      return Math.max(1, this.config.yaml().getInt("safezone_protection.barrier_height", 3));
   }

   public int getMaxBarrierBlocksPerPlayer() {
      return Math.max(1, this.config.yaml().getInt("safezone_protection.max_barrier_blocks_per_player", 96));
   }

   public double getPushBackForce() {
      return this.config.yaml().getDouble("safezone_protection.push_back_force", 0.6);
   }

   public long getBorderCacheRebuildIntervalMs() {
      return Math.max(1000L, this.config.yaml().getLong("safezone_protection.border_cache_rebuild_interval_ms", 30000L));
   }

   public boolean isBlindnessOnTouch() {
      return this.config.yaml().getBoolean("safezone_protection.blindness_on_touch", true);
   }

   public long getBlindnessDurationSeconds() {
      return parseDuration(this.config.yaml().getString("safezone_protection.blindness_duration", "5s"));
   }

   public int getExitSearchRadius() {
      return Math.max(1, this.config.yaml().getInt("safezone_protection.exit_search_radius", 32));
   }

   public int getKnockbackRayBlocks() {
      return Math.max(1, this.config.yaml().getInt("safezone_protection.knockback_ray_blocks", 12));
   }

   public double getKnockbackBorderMargin() {
      return this.config.yaml().getDouble("safezone_protection.knockback_border_margin", 1.0);
   }

   public Set<String> getSafezoneWorlds() {
      if (this.safezoneWorldsCache != null) {
         return this.safezoneWorldsCache;
      } else {
         ConfigurationSection section = this.config.yaml().getConfigurationSection("safezone_protection.worlds");
         Set<String> worlds = new HashSet<>();
         if (section != null) {
            for (Entry<String, Object> entry : section.getValues(false).entrySet()) {
               if (Boolean.TRUE.equals(entry.getValue())) {
                  worlds.add(entry.getKey().toLowerCase());
               }
            }
         }

         this.safezoneWorldsCache = worlds;
         return worlds;
      }
   }

   public String getPrefix() {
      return this.config.yaml().getString("messages.prefix", "");
   }

   public String getCombatCountdownActionBar(String timeText) {
      String raw = this.config.yaml().getString("messages.combat_countdown.action_bar", "");
      return ColorUtil.color(raw.replace("%time%", timeText));
   }

   public String getMessage(String key) {
      return this.getMessage(key, Map.of());
   }

   public String getMessage(String key, Map<String, String> placeholders) {
      String raw = this.config.yaml().getString("messages." + key + ".message", key);
      String result = this.getPrefix() + raw;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public boolean isMessageEnabled(String key) {
      return this.config.yaml().getBoolean("messages." + key + ".enabled", true);
   }

   public Sound getSound(String key) {
      String raw = this.config.yaml().getString("messages." + key + ".sound", "");
      if (raw != null && !raw.isEmpty()) {
         try {
            return Sound.valueOf(raw.toUpperCase().replace('.', '_'));
         } catch (IllegalArgumentException var4) {
            return null;
         }
      } else {
         return null;
      }
   }

   public String getHelpMessage() {
      return ColorUtil.color(this.config.yaml().getString("messages.help_message.message", ""));
   }

   private Set<String> lowercaseSet(List<String> input) {
      Set<String> result = new HashSet<>();

      for (String value : input) {
         result.add(value.toLowerCase());
      }

      return result;
   }

   public static long parseDuration(String input) {
      if (input != null && !input.isEmpty()) {
         String trimmed = input.trim();
         char unit = Character.toLowerCase(trimmed.charAt(trimmed.length() - 1));
         String numberPart = trimmed.substring(0, trimmed.length() - 1);

         long value;
         try {
            value = Long.parseLong(numberPart.trim());
         } catch (NumberFormatException var7) {
            return 0L;
         }
         return switch (unit) {
            case 'd' -> value * 86400L;
            case 'h' -> value * 3600L;
            case 'm' -> value * 60L;
            case 's' -> value;
            default -> value;
         };
      } else {
         return 0L;
      }
   }

   public void reload() {
      this.config.reload();
      this.safezoneWorldsCache = null;
      this.enderpearlCooldownWorldsCache = null;
      this.disabledItemsCache = null;
      this.allowedCommandsCache = null;
      this.blockedCommandsCache = null;
      this.allowedTeleportCausesCache = null;
   }
}
