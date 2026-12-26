package me.better.darkcore.essentials.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.util.TeleportBypass;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * /jail and /setjail. Jailed players are kept at the jail location until their time runs out or
 * they are /unjail'ed: they can't leave the jail area, teleport, build, or use any command. Stored in database/essentials/jail.yml so it survives restarts.
 */
public class JailService implements Listener {
   /** How far (blocks) a jailed player may walk from the jail point before being pulled back. */
   private static final double RADIUS = 12.0;
   /** Commands a jailed player may still use: none. */
   private static final Set<String> ALLOWED_COMMANDS = Set.of();

   public record Jailed(String name, long until, String reason, String by) {
      public boolean permanent() {
         return this.until <= 0L;
      }
   }

   private final EssentialsModule module;
   private final File file;
   private final Map<UUID, Jailed> jailed = new ConcurrentHashMap<>();
   private volatile Location jail;
   private volatile double[] pending;
   private volatile String pendingWorld;
   private ScheduledTask task;

   public JailService(EssentialsModule module) {
      this.module = module;
      this.file = new File(module.getPlugin().getDataFolder(), "database/essentials/jail.yml");
   }

   // ------------------------------------------------------------------ storage
   public synchronized void load() {
      this.jailed.clear();
      this.jail = null;
      this.pending = null;
      if (!this.file.exists()) {
         return;
      }
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
      ConfigurationSection loc = yaml.getConfigurationSection("location");
      if (loc != null) {
         this.pending = new double[]{loc.getDouble("x"), loc.getDouble("y"), loc.getDouble("z"), loc.getDouble("yaw"), loc.getDouble("pitch")};
         this.pendingWorld = loc.getString("world", "spawn");
      }
      ConfigurationSection list = yaml.getConfigurationSection("jailed");
      if (list != null) {
         for (String key : list.getKeys(false)) {
            try {
               UUID id = UUID.fromString(key);
               this.jailed.put(id, new Jailed(list.getString(key + ".name", "?"), list.getLong(key + ".until", 0L),
                  list.getString(key + ".reason", ""), list.getString(key + ".by", "Console")));
            } catch (IllegalArgumentException ignored) {
            }
         }
      }
   }

   private synchronized void save() {
      YamlConfiguration yaml = new YamlConfiguration();
      Location loc = this.loc();
      if (loc == null && this.pending != null) {
         double[] p = this.pending;
         yaml.set("location.world", this.pendingWorld);
         yaml.set("location.x", p[0]);
         yaml.set("location.y", p[1]);
         yaml.set("location.z", p[2]);
         yaml.set("location.yaw", p[3]);
         yaml.set("location.pitch", p[4]);
      } else if (loc != null && loc.getWorld() != null) {
         yaml.set("location.world", loc.getWorld().getName());
         yaml.set("location.x", loc.getX());
         yaml.set("location.y", loc.getY());
         yaml.set("location.z", loc.getZ());
         yaml.set("location.yaw", (double) loc.getYaw());
         yaml.set("location.pitch", (double) loc.getPitch());
      }
      for (Map.Entry<UUID, Jailed> e : this.jailed.entrySet()) {
         String k = "jailed." + e.getKey();
         yaml.set(k + ".name", e.getValue().name());
         yaml.set(k + ".until", e.getValue().until());
         yaml.set(k + ".reason", e.getValue().reason());
         yaml.set(k + ".by", e.getValue().by());
      }
      try {
         this.file.getParentFile().mkdirs();
         yaml.save(this.file);
      } catch (IOException ex) {
         this.module.getPlugin().getLogger().warning("[Jail] Could not save jail.yml: " + ex.getMessage());
      }
   }

   // ------------------------------------------------------------------ lifecycle
   public void start() {
      this.load();
      this.module.getPlugin().getServer().getPluginManager().registerEvents(this, this.module.getPlugin());
      this.task = Bukkit.getAsyncScheduler().runAtFixedRate(this.module.getPlugin(), t -> this.tick(), 1L, 1L, TimeUnit.SECONDS);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
      }
      org.bukkit.event.HandlerList.unregisterAll(this);
      this.save();
   }

   private void tick() {
      long now = System.currentTimeMillis();
      for (Map.Entry<UUID, Jailed> e : this.jailed.entrySet()) {
         if (!e.getValue().permanent() && e.getValue().until() <= now) {
            this.release(e.getKey(), true);
         }
      }
   }

   // ------------------------------------------------------------------ api
   /** The jail point; worlds load after DarkCore starts, so the saved one is resolved on first use. */
   private Location loc() {
      if (this.jail == null && this.pending != null) {
         World world = Bukkit.getWorld(this.pendingWorld);
         if (world != null) {
            double[] p = this.pending;
            this.jail = new Location(world, p[0], p[1], p[2], (float) p[3], (float) p[4]);
            this.pending = null;
         }
      }
      return this.jail;
   }

   public Location getJail() {
      Location l = this.loc();
      return l == null ? null : l.clone();
   }

   public void setJail(Location location) {
      this.jail = location.clone();
      this.pending = null;
      this.save();
   }

   /** Removes the jail location. Returns false when none was set. */
   public boolean deleteJail() {
      boolean had = this.loc() != null || this.pending != null;
      this.jail = null;
      this.pending = null;
      this.save();
      return had;
   }

   public boolean isJailed(UUID id) {
      return this.jailed.containsKey(id);
   }

   public Jailed get(UUID id) {
      return this.jailed.get(id);
   }

   public void jail(UUID id, String name, long durationMs, String reason, String by) {
      long until = durationMs > 0L ? System.currentTimeMillis() + durationMs : 0L;
      this.jailed.put(id, new Jailed(name, until, reason, by));
      this.save();
      Player player = Bukkit.getPlayer(id);
      if (player != null) {
         this.sendToJail(player);
      }
   }

   /** Frees a player; when online they are sent to spawn. */
   public boolean release(UUID id, boolean expired) {
      Jailed removed = this.jailed.remove(id);
      if (removed == null) {
         return false;
      }
      this.save();
      Player player = Bukkit.getPlayer(id);
      if (player != null) {
         player.getScheduler().run(this.module.getPlugin(), t -> {
            Location spawn = this.module.getLocationStorage().getSpawn();
            if (spawn != null) {
               TeleportBypass.adminTeleport(this.module.getPlugin(), player, spawn);
            }
            player.sendMessage(this.module.getMessages().getOrDefault(expired ? "jail-expired" : "jail-released-target",
               expired ? "&fYour jail time is over. You are free!" : "&fYou have been released from jail.", Map.of()));
         }, null);
      }
      return true;
   }

   public Set<String> jailedNames() {
      Set<String> names = new HashSet<>();
      for (Jailed j : this.jailed.values()) {
         names.add(j.name());
      }
      return names;
   }

   public UUID findByName(String name) {
      for (Map.Entry<UUID, Jailed> e : this.jailed.entrySet()) {
         if (e.getValue().name().equalsIgnoreCase(name)) {
            return e.getKey();
         }
      }
      return null;
   }

   private void sendToJail(Player player) {
      Location loc = this.loc();
      if (loc != null) {
         player.getScheduler().run(this.module.getPlugin(), t -> {
            if (!isJailed(player.getUniqueId())) return;
            player.closeInventory();
            TeleportBypass.adminTeleport(this.module.getPlugin(), player, loc);
         }, null);
      }
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void inventory(org.bukkit.event.inventory.InventoryOpenEvent event) {
      if (isJailed(event.getPlayer().getUniqueId())) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void click(org.bukkit.event.inventory.InventoryClickEvent event) {
      if (isJailed(event.getWhoClicked().getUniqueId())) event.setCancelled(true);
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void drag(org.bukkit.event.inventory.InventoryDragEvent event) {
      if (isJailed(event.getWhoClicked().getUniqueId())) event.setCancelled(true);
   }

   private boolean insideJail(Location at) {
      Location loc = this.loc();
      return loc == null || at == null || at.getWorld() != null && at.getWorld().equals(loc.getWorld()) && at.distanceSquared(loc) <= RADIUS * RADIUS;
   }

   // ------------------------------------------------------------------ listeners
   @EventHandler(priority = EventPriority.HIGHEST)
   public void onJoin(PlayerJoinEvent event) {
      if (this.isJailed(event.getPlayer().getUniqueId())) {
         this.sendToJail(event.getPlayer());
         this.remind(event.getPlayer());
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onRespawn(PlayerRespawnEvent event) {
      Location loc = this.loc();
      if (loc != null && this.isJailed(event.getPlayer().getUniqueId())) {
         event.setRespawnLocation(loc);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onTeleport(PlayerTeleportEvent event) {
      if (this.isJailed(event.getPlayer().getUniqueId()) && !this.insideJail(event.getTo())) {
         event.setCancelled(true);
         event.getPlayer().sendMessage(this.module.getMessages().getOrDefault("jail-no-escape", "&fYou can't leave the jail!", Map.of()));
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onMove(PlayerMoveEvent event) {
      if (!event.hasChangedBlock() || !this.isJailed(event.getPlayer().getUniqueId())) {
         return;
      }
      if (!this.insideJail(event.getTo())) {
         this.sendToJail(event.getPlayer());
      }
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onCommand(PlayerCommandPreprocessEvent event) {
      if (!this.isJailed(event.getPlayer().getUniqueId())) {
         return;
      }
      String label = event.getMessage().substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
      int colon = label.indexOf(':');
      if (colon >= 0) {
         label = label.substring(colon + 1);
      }
      if (!ALLOWED_COMMANDS.contains(label)) {
         event.setCancelled(true);
         event.getPlayer().sendMessage(this.module.getMessages().getOrDefault("jail-no-commands", "&fYou can't use commands while in jail!", Map.of()));
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onBreak(BlockBreakEvent event) {
      if (this.isJailed(event.getPlayer().getUniqueId())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onPlace(BlockPlaceEvent event) {
      if (this.isJailed(event.getPlayer().getUniqueId())) {
         event.setCancelled(true);
      }
   }

   public void remind(Player player) {
      Jailed j = this.jailed.get(player.getUniqueId());
      if (j == null) {
         return;
      }
      String time = j.permanent() ? "permanently" : "for " + me.better.darkcore.essentials.util.TimeUtil.formatRemaining(j.until());
      player.sendMessage(this.module.getMessages().getOrDefault("jail-target", "&fYou have been jailed &#0BE1FB%time%&f. Reason: &#0BE1FB%reason%",
         Map.of("%time%", time, "%reason%", j.reason().isBlank() ? "None" : j.reason())));
   }
}
