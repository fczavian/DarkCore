package me.better.darkcore.gems;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.better.darkcore.module.HuntModule;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Gems module. DarkCore ships a single gem: the Puff Gem, which launches the holder
 * upwards (with a small push the way they are looking) like a mace wind burst / spear lunge,
 * and cancels the fall damage of that jump.
 */
public class GemsModule implements HuntModule {
   private final JavaPlugin plugin;
   private final NamespacedKey gemKey;
   private final Map<UUID, Long> cooldownUntil = new ConcurrentHashMap<>();
   private final Map<UUID, Long> fallProtectedUntil = new ConcurrentHashMap<>();

   private ModuleConfig configFile;
   private PuffGemListener listener;
   private ScheduledTask actionBarTask;

   public GemsModule(JavaPlugin plugin) {
      this.plugin = plugin;
      this.gemKey = new NamespacedKey(plugin, "gem");
   }

   @Override
   public String getName() {
      return "gems";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "gems/config.yml");
      this.listener = new PuffGemListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.listener, this.plugin);

      PluginCommand command = this.plugin.getCommand("gems");
      if (command != null) {
         GemsCommand executor = new GemsCommand(this);
         command.setExecutor(executor);
         command.setTabCompleter(executor);
      } else {
         this.plugin.getLogger().warning("Gems command is missing from plugin.yml!");
      }

      this.actionBarTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this.plugin, task -> this.tickActionBars(), 20L, 10L);
   }

   @Override
   public void disable() {
      if (this.listener != null) {
         HandlerList.unregisterAll(this.listener);
         this.listener = null;
      }
      if (this.actionBarTask != null) {
         this.actionBarTask.cancel();
         this.actionBarTask = null;
      }
   }

   // ---------------------------------------------------------------- config

   YamlConfiguration yaml() {
      return this.configFile.yaml();
   }

   public String message(String key, Map<String, String> placeholders) {
      String raw = this.yaml().getString("messages." + key, "");
      for (Entry<String, String> entry : placeholders.entrySet()) {
         raw = raw.replace(entry.getKey(), entry.getValue());
      }
      return ColorUtil.color(raw.replace("<prefix>", this.yaml().getString("prefix", "")));
   }

   public String message(String key) {
      return this.message(key, Map.of());
   }

   double upwardPower() {
      return this.yaml().getDouble("puff.dash.upward-power", 1.35);
   }

   double forwardPower() {
      return this.yaml().getDouble("puff.dash.forward-power", 0.45);
   }

   long cooldownMillis() {
      return Math.max(0L, this.yaml().getLong("puff.cooldown-seconds", 30L)) * 1000L;
   }

   boolean blockedInCombat() {
      return this.yaml().getBoolean("puff.disable-in-combat", false);
   }

   boolean cancelsFallDamage() {
      return this.yaml().getBoolean("puff.dash.cancel-fall-damage", true);
   }

   // ---------------------------------------------------------------- item

   public ItemStack createPuffGem(int amount) {
      Material material = Material.matchMaterial(this.yaml().getString("puff.material", "WHITE_DYE"));
      ItemStack item = new ItemStack(material == null ? Material.WHITE_DYE : material, Math.max(1, amount));
      ItemMeta meta = item.getItemMeta();
      meta.setDisplayName(ColorUtil.color(this.yaml().getString("puff.name", "&fPuff Gem")));
      List<String> lore = new ArrayList<>();
      for (String line : this.yaml().getStringList("puff.lore")) {
         lore.add(ColorUtil.color(line.replace("<cooldown>", String.valueOf(this.cooldownMillis() / 1000L))));
      }
      meta.setLore(lore);
      if (this.yaml().getBoolean("puff.glow", true)) {
         meta.setEnchantmentGlintOverride(true);
      }
      meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
      meta.getPersistentDataContainer().set(this.gemKey, PersistentDataType.STRING, "puff");
      item.setItemMeta(meta);
      return item;
   }

   public boolean isPuffGem(ItemStack item) {
      if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
         return false;
      }
      return "puff".equals(item.getItemMeta().getPersistentDataContainer().get(this.gemKey, PersistentDataType.STRING));
   }

   // ---------------------------------------------------------------- ability

   long remainingCooldown(UUID uuid) {
      Long until = this.cooldownUntil.get(uuid);
      return until == null ? 0L : Math.max(0L, until - System.currentTimeMillis());
   }

   void startCooldown(Player player) {
      if (!player.hasPermission("darkcore.gems.bypasscooldown")) {
         this.cooldownUntil.put(player.getUniqueId(), System.currentTimeMillis() + this.cooldownMillis());
      }
   }

   void playDashEffects(Player player) {
      player.getWorld().spawnParticle(Particle.GUST_EMITTER_SMALL, player.getLocation(), 1);
      player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0.0, 0.2, 0.0), 25, 0.35, 0.1, 0.35, 0.05);
      player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.0F, 1.1F);
   }

   void protectFromFall(Player player) {
      if (this.cancelsFallDamage()) {
         // Covers the whole jump; used up by the first fall damage, otherwise it simply expires.
         this.fallProtectedUntil.put(player.getUniqueId(), System.currentTimeMillis() + 8000L);
      }
   }

   boolean consumeFallProtection(UUID uuid) {
      Long until = this.fallProtectedUntil.remove(uuid);
      return until != null && until > System.currentTimeMillis();
   }

   void forget(UUID uuid) {
      this.fallProtectedUntil.remove(uuid);
      if (this.remainingCooldown(uuid) == 0L) {
         this.cooldownUntil.remove(uuid);
      }
   }

   private void tickActionBars() {
      for (Player player : Bukkit.getOnlinePlayers()) {
         player.getScheduler().run(this.plugin, task -> {
            if (!this.isPuffGem(player.getInventory().getItemInMainHand())) {
               return;
            }
            long left = this.remainingCooldown(player.getUniqueId());
            String text = left > 0L
               ? this.message("actionbar-cooldown", Map.of("<time>", formatSeconds(left)))
               : this.message("actionbar-ready");
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(text));
         }, null);
      }
   }

   static String formatSeconds(long millis) {
      long seconds = (millis + 999L) / 1000L;
      return seconds >= 60L ? seconds / 60L + "m " + seconds % 60L + "s" : seconds + "s";
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }
}
