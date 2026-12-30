package me.better.darkcore.duel;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.DarkCore;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.*;
import me.better.darkcore.util.sign.SignPromptService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;

public final class DuelModule implements HuntModule, Listener, CommandExecutor {
   static final String TAG = "§8[§6§lDUEL§8] §7";
   private static final String ADMIN = "darkcore.duel.admin";
   static boolean bypass(Player p) { return p.isOp() || p.hasPermission(ADMIN); }

   final DarkCore plugin;
   private final File file;
   private final SignPromptService prompts;
   final Map<String,Arena> arenas = new ConcurrentHashMap<>();
   final Map<UUID,Match> playing = new ConcurrentHashMap<>();
   final Map<Arena,Match> occupied = new ConcurrentHashMap<>();
   private final Map<UUID,Location[]> corners = new HashMap<>();
   private final Map<UUID,UUID> invites = new HashMap<>();
   private final LinkedHashSet<UUID> queue = new LinkedHashSet<>();
   private final Set<UUID> returning = ConcurrentHashMap.newKeySet();
   private final ArenaGuard guard;
   private ScheduledTask timer;
   private int limit;
   private boolean running;
   private volatile Arena pending;
   private long combatMillis;
   private final Map<UUID,Long> combatUntil = new HashMap<>();

   synchronized void reserve(Arena a) {
      if (!running || pending != null || arenas.size() >= limit || arenas.containsKey(a.name))
         throw new IllegalStateException("Name taken, arena limit reached or setup in progress.");
      if (a.contains(spawn(),0) || arenas.values().stream().anyMatch(a::overlaps))
         throw new IllegalArgumentException("This would overlap spawn or another arena.");
      pending = a;
   }

   boolean reserved(Arena a) { return pending == a; }

   synchronized void release(Arena a) { if (pending == a) pending = null; }

   synchronized void install(Arena a) throws Exception {
      if (!reserved(a)) throw new IllegalStateException("Map setup cancelled.");
      a.enabled = true;

      save(a, false);
      arenas.put(a.name, a);
      new ArenaSnapshot(a).upgrade(this);
   }

   private boolean tagged(UUID id) {
      return combatUntil.getOrDefault(id, 0L) > System.currentTimeMillis();
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public synchronized void combat(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
      if (!(e.getEntity() instanceof Player victim) || !(e.getDamageSource().getCausingEntity() instanceof Player attacker)
            || attacker.equals(victim)) return;
      long expiry = System.currentTimeMillis() + combatMillis;
      for (Player player : List.of(victim, attacker)) {
         UUID id = player.getUniqueId();
         Match match = playing.get(id);
         if (match != null && match.phase != Match.Phase.STARTING) continue;
         combatUntil.put(id, expiry);
         boolean waiting = queue.contains(id) || invites.containsKey(id) || invites.containsValue(id);
         clear(id);
         if (waiting) player.sendMessage(TAG + "§cCombat started. §7Queue and invitations cleared.");
         if (match != null) finish(match, "§eCombat interrupted matchmaking.");
      }
   }

   public DuelModule(DarkCore plugin) {
      this.plugin = plugin;
      file = new File(plugin.getDataFolder(), "duels/arenas.yml");
      prompts = new SignPromptService(plugin);
      guard = new ArenaGuard(this);
   }

   public String getName() { return "duels"; }

   private boolean worldGuard() {
      return plugin.getConfig().getBoolean("duels.worldguard-manual-arenas", false)
         && Bukkit.getPluginManager().isPluginEnabled("WorldGuard");
   }

   public synchronized void enable() {
      var combat = new me.better.darkcore.combat.CombatConfig(new ModuleConfig(plugin, "combat/config.yml"));
      long seconds = combat.getCombatDurationSeconds();
      combatMillis = (seconds > 0 ? seconds : 15) * 1000L;
      plugin.getCommand("map").setExecutor(new ArenaMaps(this));
      limit = Math.max(1, plugin.getConfig().getInt("duels.max-arenas", 10));
      for (String name : List.of("duel", "queue", "queueleave", "leave")) plugin.getCommand(name).setExecutor(this);
      for (Listener listener : List.of(this, guard, prompts)) Bukkit.getPluginManager().registerEvents(listener, plugin);
      var data = YamlConfiguration.loadConfiguration(file);
      for (String id : data.getKeys(false)) {
         try {
            var cfg = data.getConfigurationSection(id);
            var arena = new Arena(id, cfg.getLocation("low"), cfg.getLocation("high"));
            arena.spawns[0] = cfg.getLocation("spawn1");
            arena.spawns[1] = cfg.getLocation("spawn2");
            arena.enabled = cfg.getBoolean("enabled");
            arena.generated = cfg.getBoolean("generated", ArenaMaps.NAMES.contains(id)
               && arena.high.getBlockX() - arena.low.getBlockX() == ArenaMaps.SIZE - 1
               && arena.high.getBlockZ() - arena.low.getBlockZ() == ArenaMaps.SIZE - 1);
            if (!arena.generated && worldGuard()) ArenaRegions.sync(arena, false, false);
            arenas.put(id, arena);

         } catch (Exception | LinkageError ex) {
            plugin.getLogger().warning("Arena " + id + " unavailable: " + ex);
         }
      }
      for (Arena arena : arenas.values()) {
         if (!arena.generated) continue;
         Location low = arena.low;
         var area = me.better.darkcore.protection.PasteArea.of(low.getBlockX(), low.getBlockY(), low.getBlockZ(),
            ArenaMaps.SIZE, arena.topY()-low.getBlockY()+1, ArenaMaps.SIZE);
         if (arenas.values().stream().anyMatch(other -> other != arena && arena.overlaps(other))
               || !me.better.darkcore.protection.LandAccess.clearForPaste(low.getWorld(), area)) {
            plugin.getLogger().warning("Skipped boundary upgrade for overlapping or protected arena " + arena.name);
            continue;
         }
         new ArenaSnapshot(arena).upgrade(this);
      }
      running = true;
      timer = FoliaTasks.globalTimer(plugin, this::tick, 20, 20);
   }

   public synchronized void disable() {
      running = false;
      pending = null;
      if (timer != null) timer.cancel();
      for (Match match : List.copyOf(occupied.values())) finish(match, "§eArena shutting down.");
      for (Listener listener : List.of(this, guard, prompts)) HandlerList.unregisterAll(listener);
      prompts.shutdown();
      for (UUID id : List.copyOf(queue)) dequeue(id);
      invites.clear();
      corners.clear();
      arenas.clear();
   }

   private void save(Arena arena, boolean delete) throws Exception {
      var data = new YamlConfiguration();
      if (file.exists()) data.load(file);
      data.set(arena.name, null);
      if (!delete) arena.save(data.createSection(arena.name));
      data.save(file);
   }

   public boolean playing(Player p) { return playing.containsKey(p.getUniqueId()); }

   public boolean isArena(Location point) { return at(point) != null; }

   Arena at(Location point) {
      for (Arena a : arenas.values()) if (a.contains(point, 0)) return a;
      return null;
   }

   Location spawn() {
      var essentials = DarkGuards.module("essentials", EssentialsModule.class);
      Location point = essentials == null ? null : essentials.getLocationStorage().getSpawn();
      return point != null ? point.clone() : Bukkit.getWorlds().getFirst().getSpawnLocation();
   }

   public synchronized boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
      if (!(sender instanceof Player p)) {
         sender.sendMessage("Use the in-game duel menu.");
         return true;
      }
      UUID id = p.getUniqueId();
      Match match = playing.get(id);
      if (cmd.getName().equals("queueleave")) {
         leaveQueue(p);
         return true;
      }
      if (cmd.getName().equals("leave")) {
         if (match != null) leave(match, id);
         else if (dequeue(id)) p.sendMessage(TAG + "You left the queue.");
         else p.sendMessage(TAG + "You are not in a match.");
         return true;
      }
      if (match != null) return true;
      if (!DarkGuards.allowedByDefault(p, "darkcore.duel")) {
         p.sendMessage(TAG + "§cDuel access denied.");
         return true;
      }
      if (tagged(id)) {
         long seconds = (combatUntil.get(id) - System.currentTimeMillis() + 999) / 1000;
         p.sendMessage(TAG + "§cIn combat §8• §7Wait §f" + seconds + "s §7before queuing or dueling.");
         return true;
      }
      if (returning.contains(id)) {
         sendHome(p);
         return true;
      }
      if (args.length > 0 && args[0].equalsIgnoreCase("admin") && cmd.getName().equals("duel")) {
         if (p.hasPermission(ADMIN)) admin(p, Arrays.copyOfRange(args, 1, args.length));
         else p.sendMessage(TAG + "§cArena management requires staff permission.");
         return true;
      }
      if (cmd.getName().equals("queue")) {
         if (dequeue(id)) p.sendMessage(TAG + "You left the queue.");
         else {
            clear(id);
            queue.add(id);
            showQueue(p);
            pair();
            if (queue.contains(id)) announceQueue(p);
         }
         return true;
      }
      if (args.length == 0 && !invites.containsKey(id)) {
         players(p, 0);
         return true;
      }
      boolean accept = args.length > 0 && args[0].equalsIgnoreCase("accept");
      UUID invited = invites.get(id);
      Player target = accept || args.length == 0 ? (invited == null ? null : Bukkit.getPlayer(invited)) : Bukkit.getPlayerExact(args[0]);
      if (target == null || target == p || !p.canSee(target) || !target.canSee(p) || !DarkGuards.allowedByDefault(target, "darkcore.duel")
            || playing.containsKey(target.getUniqueId()) || returning.contains(target.getUniqueId())
            || accept && args.length > 1 && !target.getName().equalsIgnoreCase(args[1])) {
         p.sendMessage(TAG + "§f/duel <player> §8• §f/duel accept §8• §f/queue");
         return true;
      }
      UUID other = target.getUniqueId();
      if (tagged(other)) {
         p.sendMessage(TAG + "§eThat player is in combat.");
         return true;
      }
      if (other.equals(invited)) {
         Arena free = free();
         if (free == null) p.sendMessage(TAG + "§eNo free arena. §7Try again or use §f/queue§7.");
         else start(free, target, p);
      } else if (invites.putIfAbsent(other, id) == null) {
         target.sendMessage(Component.text("⚔ " + p.getName() + " challenged you. ", NamedTextColor.GOLD)
            .append(Component.text("[Accept]", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/duel accept " + p.getName()))));
         p.sendMessage(TAG + "Challenge sent to §f" + target.getName() + "");
         sound(target, Sound.BLOCK_NOTE_BLOCK_PLING);
         FoliaTasks.globalLater(plugin, () -> { synchronized (this) { invites.remove(other, id); } }, 600);
      } else p.sendMessage(TAG + "§eThat player already has a challenge.");
      return true;
   }

   private void players(Player p, int page) {
      var menu = new ActionMenu("§8Duels §6• §8Choose an opponent", 54, "darkcore.duel");
      var choices = Bukkit.getOnlinePlayers().stream()
         .filter(t -> t != p && p.canSee(t) && t.canSee(p) && !playing.containsKey(t.getUniqueId()) && DarkGuards.allowedByDefault(t, "darkcore.duel"))
         .map(Player::getName).sorted().toList();
      for (int i = 0; i < 45 && page * 45 + i < choices.size(); i++) {
         String name = choices.get(page * 45 + i);
         menu.button(i, Material.IRON_SWORD, "§6⚔ §f" + name, () -> {
            p.closeInventory();
            p.performCommand("darkcore:duel " + name);
         });
      }
      if (page > 0) menu.button(45, Material.ARROW, "§fPrevious", () -> players(p, page-1));
      menu.button(49, Material.GOLDEN_SWORD, "§eJoin or leave queue", () -> {
         p.closeInventory();
         p.performCommand("darkcore:queue");
      });
      if (p.hasPermission(ADMIN)) menu.button(51, Material.COMPARATOR, "§bManage arenas", () -> admin(p));
      if ((page+1)*45 < choices.size()) menu.button(53, Material.ARROW, "§fNext", () -> players(p, page+1));
      menu.open(p);
   }

   private void sound(Player player, Sound sound) {
      FoliaTasks.entity(plugin, player, () -> player.playSound(player.getLocation(), sound, 0.85f, 1));
   }

   private final Map<UUID, Long> queueNotices = new ConcurrentHashMap<>();

   private void announceQueue(Player p) {
      long now = System.currentTimeMillis();
      if (now - queueNotices.getOrDefault(p.getUniqueId(), 0L) < 30000) return;
      queueNotices.put(p.getUniqueId(), now);
      var message = Component.text("⚔ ", NamedTextColor.GOLD).append(Component.text(p.getName(), NamedTextColor.AQUA))
         .append(Component.text(" is waiting for a duel. ", NamedTextColor.GRAY))
         .append(Component.text("[Join /queue]", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/queue")));
      for (Player viewer : Bukkit.getOnlinePlayers()) {
         if (viewer != p && viewer.canSee(p) && !queue.contains(viewer.getUniqueId())
               && !playing.containsKey(viewer.getUniqueId())) viewer.sendMessage(message);
      }
   }

   private void showQueue(Player p) {
      p.sendActionBar(Component.text("⚔ DUEL ", NamedTextColor.GOLD)
         .append(Component.text("• Searching for an opponent…", NamedTextColor.AQUA)));
   }

   private void leaveQueue(Player p) {
      p.sendMessage(TAG + (dequeue(p.getUniqueId()) ? "You left the queue." : "You are not queued."));
   }

   private boolean dequeue(UUID id) {
      if (!queue.remove(id)) return false;
      Player player = Bukkit.getPlayer(id);
      if (player != null) player.sendActionBar(Component.empty());
      return true;
   }

   private void refreshQueue() {
      for (UUID id : queue) {
         Player p = Bukkit.getPlayer(id);
         if (p != null) showQueue(p);
      }
   }

   private void clear(UUID id) {
      invites.remove(id);
      invites.values().removeIf(id::equals);
      dequeue(id);
   }

   private Arena free() {
      return arenas.values().stream().filter(a -> a.ready() && !occupied.containsKey(a)).findFirst().orElse(null);
   }

   private void pair() {
      queue.removeIf(id -> tagged(id) || Bukkit.getPlayer(id) == null || playing.containsKey(id) || returning.contains(id));
      while (queue.size() >= 2) {
         Arena arena = free();
         if (arena == null) break;
         var it = queue.iterator();
         Player first = Bukkit.getPlayer(it.next()), second = Bukkit.getPlayer(it.next());
         if (first == null || second == null) break;
         start(arena, first, second);
      }
   }

   private void start(Arena arena, Player first, Player second) {
      var match = new Match(arena, first, second);
      for (Player p : match.players) {
         UUID id = p.getUniqueId();
         clear(id);
         p.sendActionBar(Component.text("⚔ Opponent • " + match.other(id).getName(), NamedTextColor.GOLD));
      }
      occupied.put(arena, match);
      for (Player player : match.players) {
         playing.put(player.getUniqueId(), match);
      }
      for (Player player : match.players) {
         FoliaTasks.entity(plugin, player, () -> checkPlayer(match, player));
      }
   }

   private synchronized void checkPlayer(Match match, Player player) {
      if (match.phase != Match.Phase.STARTING) return;
      if (!eligible(match, player)) return;
      player.closeInventory();
      match.origins.put(player.getUniqueId(), player.getLocation());
      if (match.origins.size() == 2)
         match.snapshot.capture(this, match).whenComplete((unused, error) -> begin(match, error));
   }

   private synchronized void begin(Match match, Throwable failure) {
      if (match.phase != Match.Phase.STARTING) return;
      if (failure != null) {
         plugin.getLogger().log(java.util.logging.Level.WARNING, "Arena preparation failed: " + match.arena.name, failure);
         finish(match, "§cCould not prepare " + match.arena.name + ".");
         return;
      }
      match.captured = true;
      countdown(match, 5);
   }

   synchronized void moved(Match match, Player player) {
      if (match.phase == Match.Phase.STARTING && !match.teleporting)
         finish(match, "§cDuel cancelled §8• §e" + player.getName() + " §7moved.");
   }

   private boolean eligible(Match match, Player player) {
      String reason = !player.isOnline() ? "disconnected" : player.isDead() ? "died"
         : player.getGameMode() != GameMode.SURVIVAL ? "must be in Survival"
         : player.isInsideVehicle() || player.isFlying() || !player.isOnGround() ? "must stand on foot on solid ground" : null;
      if (reason == null) return true;
      finish(match, "§cDuel cancelled §8• §e" + player.getName() + " §7" + reason + ".");
      return false;
   }

   private synchronized void countdown(Match match, int remaining) {
      if (match.phase != Match.Phase.STARTING) return;
      if (remaining > 0) {
         for (Player p : match.players) {
            p.sendActionBar(Component.text("⚔ Duel in " + remaining + "s • Stand still", NamedTextColor.GOLD));
            sound(p, Sound.BLOCK_NOTE_BLOCK_HAT);
         }
         FoliaTasks.globalLater(plugin, () -> countdown(match, remaining - 1), 20L);
         return;
      }
      match.teleporting = true;
      match.seconds = 30;
      for (int i = 0; i < 2; i++) {
         Player player = match.players[i];
         Location target = match.arena.spawns[i].clone();
         FoliaTasks.entity(plugin, player, () -> {
            if (match.phase != Match.Phase.STARTING || !eligible(match, player)) return;
            try {
               player.teleportAsync(target, PlayerTeleportEvent.TeleportCause.PLUGIN).whenComplete((ok, error) ->
                  FoliaTasks.entity(plugin, player, () -> arrived(match, player, target, Boolean.TRUE.equals(ok), error)));
            } catch (RuntimeException error) {
               arrived(match, player, target, false, error);
            }
         });
      }
   }

   private void rollback(Match match, Player p) {
      UUID id = p.getUniqueId();
      if (!match.landed.remove(id) || !plugin.isEnabled()) return;
      FoliaTasks.entity(plugin, p, () -> {
         if (!playing.containsKey(id) && !p.isDead()) p.teleportAsync(match.origins.get(id));
      });
   }

   private synchronized void arrived(Match match, Player player, Location target, boolean ok, Throwable error) {
      if (ok) match.landed.add(player.getUniqueId());
      if (match.phase != Match.Phase.STARTING) {
         rollback(match, player);
         return;
      }
      Location actual = player.getLocation();
      if (!ok || actual.getWorld() != target.getWorld() || actual.distanceSquared(target) > 2.25) {
         plugin.getLogger().warning("Duel teleport for " + player.getName() + " to " + target + " failed at " + actual + ": " + error);
         finish(match, "§eCould not reach the arena spawn for " + player.getName() + ".");
         return;
      }
      if (++match.arrived == 2) {
         match.phase = Match.Phase.FIGHT;
         for (Player p : match.players) {
            p.sendActionBar(Component.text("⚔ FIGHT!", NamedTextColor.GOLD));
            p.sendMessage(TAG + "§6§lFIGHT §8• §f" + match.arena.name + " §7against §e" + match.other(p.getUniqueId()).getName());
            sound(p, Sound.BLOCK_NOTE_BLOCK_BELL);
         }
      }
   }

   private synchronized void tick() {
      if (!running) return;
      combatUntil.values().removeIf(deadline -> deadline <= System.currentTimeMillis());
      for (Match m : List.copyOf(occupied.values())) {
         if (m.phase == Match.Phase.FIGHT || m.phase == Match.Phase.LOOT) {
            for (Player p : m.players) {
               if (playing.get(p.getUniqueId()) == m && p.isOnline()) FoliaTasks.entity(plugin, p, () -> {
                  if (playing.get(p.getUniqueId()) == m && !bypass(p) && !m.arena.inFlightBounds(p.getLocation(), 0)) {
                     lost(p);
                     sendHome(p);
                  }
               });
            }
         }
         if (m.phase == Match.Phase.FIGHT && (!m.players[0].isOnline() || !m.players[1].isOnline()))
            lost(m.players[0].isOnline() ? m.players[1] : m.players[0]);
         else if (m.phase == Match.Phase.LOOT && !m.winner.isOnline()) finish(m, "§eArena empty.");
         else if (m.phase == Match.Phase.STARTING && --m.seconds <= 0) finish(m, "§eTeleport timed out.");
         else if (m.phase == Match.Phase.LOOT) {
            if (--m.seconds <= 0) finish(m, "§aLoot time ended.");
            else if (m.seconds % 30 == 0 || m.seconds <= 5)
               m.winner.sendMessage(TAG + "§6" + m.seconds + "s §7to loot §8• §f/leave");
         }
      }
      pair();
      refreshQueue();
   }

   private void leave(Match m, UUID id) {
      if (m.phase == Match.Phase.LOOT || m.phase == Match.Phase.STARTING) finish(m, "§eArena closed.", true);
      else if (m.draw != null && !m.draw.equals(id)) finish(m, "§b§lDRAW §8• §7Both players agreed.", true);
      else {
         m.draw = id;
         Player other = m.other(id);
         other.sendMessage(TAG + "§e" + m.other(other.getUniqueId()).getName() + " §7requests a draw. Type §f/leave §7to agree.");
         m.other(other.getUniqueId()).sendMessage(TAG + "Draw requested. §7Waiting for your opponent.");
      }
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void commands(PlayerCommandPreprocessEvent e) {
      if (bypass(e.getPlayer())) return;
      String command = e.getMessage().trim();
      if (playing.containsKey(e.getPlayer().getUniqueId()) && !command.equalsIgnoreCase("/leave")
            && !command.equalsIgnoreCase("/darkcore:leave")) {
         e.setCancelled(true);
         e.getPlayer().sendMessage(TAG + "Only §f/leave §7is available in the arena.");
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void loot(PlayerDeathEvent event) {
      Player p = event.getEntity();
      Match m = playing.get(p.getUniqueId());
      if (m == null || m.phase != Match.Phase.FIGHT || !event.getKeepInventory()) return;
      event.setKeepInventory(false);
      if (event.getDrops().isEmpty()) {
         for (var item : p.getInventory().getContents()) {
            if (item != null && !item.isEmpty() && !event.getItemsToKeep().contains(item)) event.getDrops().add(item.clone());
         }
      }
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void death(PlayerDeathEvent e) {
      if (!e.isCancelled()) lost(e.getEntity());
   }

   @EventHandler
   public synchronized void quit(PlayerQuitEvent e) {
      queueNotices.remove(e.getPlayer().getUniqueId());
      Player p = e.getPlayer();
      clear(p.getUniqueId());
      Match m = playing.get(p.getUniqueId());
      if (m != null && m.phase == Match.Phase.FIGHT && !p.isDead() && m.arena.inFlightBounds(p.getLocation(), 0)) {
         var inventory = p.getInventory();
         for (int i = 0; i < inventory.getSize(); i++) {
            var item = inventory.getItem(i);
            if (item == null || item.isEmpty()) continue;
            var drop = p.getWorld().dropItemNaturally(p.getLocation(), item.clone());
            if (drop.isValid()) inventory.setItem(i, null);
         }
      }
      lost(p);
   }

   private synchronized void lost(Player loser) {
      UUID id = loser.getUniqueId();
      Match m = playing.get(id);
      if (m == null) return;
      if (m.phase == Match.Phase.STARTING) {
         finish(m, "§cDuel cancelled §8• §e" + loser.getName() + " §7left or died.");
         return;
      }
      returning.add(id);
      if (m.phase != Match.Phase.FIGHT) {
         finish(m, "§eMatch ended.");
         return;
      }
      playing.remove(id);
      m.winner = m.other(id);
      m.seconds = 300;
      m.phase = Match.Phase.LOOT;
      m.winner.sendMessage(TAG + "§6§lVICTORY §8• §f300s §7to loot");
      sound(m.winner, Sound.UI_TOAST_CHALLENGE_COMPLETE);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void respawn(PlayerRespawnEvent event) {
      if (returning.remove(event.getPlayer().getUniqueId())) event.setRespawnLocation(spawn());
   }

   @EventHandler
   public void join(PlayerJoinEvent event) {
      Player p = event.getPlayer();
      if (returning.contains(p.getUniqueId()) || at(p.getLocation()) != null && !bypass(p)) sendHome(p);
   }

   void sendHome(Player p) {
      returning.add(p.getUniqueId());
      if (!plugin.isEnabled()) return;
      FoliaTasks.entity(plugin, p, () -> {
         if (returning.contains(p.getUniqueId()) && !p.isDead() && !playing.containsKey(p.getUniqueId()))
            p.teleportAsync(spawn()).thenAccept(ok -> {
               if (ok) returning.remove(p.getUniqueId());
               else p.sendMessage(TAG + "§eSpawn teleport blocked. Use §f/duel §eto retry.");
            });
      });
   }

   private synchronized void finish(Match match, String message) {
      finish(match, message, false);
   }

   private synchronized void finish(Match match, String message, boolean requestedExit) {
      if (match.phase == Match.Phase.RESETTING) return;
      boolean starting = match.phase == Match.Phase.STARTING;
      match.phase = Match.Phase.RESETTING;
      for (Player player : match.players) {
         if (!playing.remove(player.getUniqueId(), match)) continue;
         if (starting) player.sendActionBar(Component.empty());
         player.sendMessage(TAG + message);
         if (starting) rollback(match, player);
         else if (requestedExit || !bypass(player)) sendHome(player);
      }
      if (starting) occupied.remove(match.arena, match);
      else guard.reset(match);
   }
   synchronized void admin(Player p, String... args) {
      if (!p.hasPermission(ADMIN) || !running || playing.containsKey(p.getUniqueId())) return;
      if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
         dashboard(p);
         return;
      }
      String action = args[0].toLowerCase(Locale.ROOT);
      String name = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
      try {
         if (action.equals("pos1") || action.equals("pos2")) {
            var pos = corners.computeIfAbsent(p.getUniqueId(), ignored -> new Location[2]);
            pos[action.endsWith("1") ? 0 : 1] = p.getLocation();
            p.sendMessage(TAG + "§aSaved §f" + action + " §7at " + coords(p.getLocation()));
            return;
         }
         if (!name.matches("[a-z0-9_-]{1,24}")) throw new IllegalArgumentException("Use /duel admin for setup and arena names.");
         Arena a = arenas.get(name);
         if (action.equals("create")) {
            if (pending != null) throw new IllegalStateException("Wait for map setup to finish.");
            if (a != null || arenas.size() >= limit) throw new IllegalArgumentException("Name taken or arena limit reached.");
            Location[] pos = corners.getOrDefault(p.getUniqueId(), new Location[2]);
            Arena created = new Arena(name, pos[0], pos[1]);
            if (created.contains(spawn(), 0) || arenas.values().stream().anyMatch(created::overlaps))
               throw new IllegalArgumentException("The arena overlaps spawn or another arena.");
            if (worldGuard()) ArenaRegions.sync(created, true, false);
            save(created, false);
            arenas.put(name, created);
            corners.remove(p.getUniqueId());
            p.sendMessage(TAG + "§aCreated §f" + name + " §8• §7Set both spawns and enable the arena.");
            manage(p, created);
            return;
         }
         if (a == null) throw new IllegalArgumentException("Arena not found.");
         if (action.equals("preview")) {
            preview(p, a);
            return;
         }
         if (action.equals("manage")) { manage(p, a); return; }
         if (action.equals("stop")) {
            Match match = occupied.get(a);
            if (match != null) finish(match, "§eMatch stopped by staff.");
            return;
         }
         if (occupied.containsKey(a)) throw new IllegalArgumentException("This arena is busy.");
         switch (action) {
            case "spawn1", "spawn2" -> {
               Location point = p.getLocation();
               int index = action.endsWith("1") ? 0 : 1;
               Location other = a.spawns[1-index];
               if (!a.editable(point) || !a.contains(point.clone().add(0,1,0), 2)
                     || !point.getBlock().isPassable() || !point.clone().add(0,1,0).getBlock().isPassable()
                     || !point.clone().subtract(0,1,0).getBlock().getType().isSolid()
                     || other != null && other.distanceSquared(point) < 4)
                  throw new IllegalArgumentException("Stand on solid ground inside the arena, away from the shell and other spawn.");
               a.spawns[index] = point;
            }
            case "enable" -> {
               if (a.spawns[0] == null || a.spawns[1] == null || a.contains(spawn(),0))
                  throw new IllegalArgumentException("Set both arena spawns and keep server spawn outside.");
               if (!a.generated && worldGuard()) ArenaRegions.sync(a, false, false);
               a.enabled = true;
            }
            case "disable" -> a.enabled = false;
            case "delete" -> {
               if (args.length < 3 || !args[2].equalsIgnoreCase("confirm")) {
                  var confirm = new ActionMenu("§4Delete " + name + "?", 27, ADMIN);
                  confirm.button(11, Material.RED_CONCRETE, "§cDelete arena registration", () -> admin(p, "delete", name, "confirm"));
                  confirm.button(15, Material.LIME_CONCRETE, "§aKeep arena", () -> dashboard(p));
                  confirm.open(p);
                  return;
               }
               if (!a.generated && worldGuard()) ArenaRegions.sync(a, false, true);
               save(a, true);
               arenas.remove(name);
               dashboard(p);
               return;
            }
            default -> throw new IllegalArgumentException("Use /duel admin for arena actions.");
         }
         save(a, false);
         p.sendMessage(TAG + "§aSaved §f" + name + " §8• §e" + action);
         manage(p, a);
      } catch (Exception | LinkageError ex) {
         p.sendMessage(TAG + "§c" + ex.getMessage());
         if (!(ex instanceof IllegalArgumentException)) plugin.getLogger().warning("Arena setup: " + ex);
      }
   }

   private String coords(Location l) {
      return l == null ? "unset" : l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ();
   }

   private void dashboard(Player p) {
      var gui = new ActionMenu("§8Duel arenas §6" + arenas.size() + "/" + limit, 54, ADMIN);
      int slot = 0;
      for (Arena a : arenas.values()) {
         if (slot == 45) break;
         Match m = occupied.get(a);
         gui.button(slot++, m != null ? Material.CLOCK : a.ready() ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE,
            "§6" + a.name + " §8• §f" + (m != null ? m.phase : a.ready() ? "Available" : "Disabled"),
            () -> admin(p, "manage", a.name));
      }
      gui.button(46, Material.WOODEN_AXE, "§e1 • Mark first corner here", () -> { admin(p, "pos1"); p.closeInventory(); });
      gui.button(48, Material.GOLDEN_AXE, "§e2 • Mark opposite corner here", () -> { admin(p, "pos2"); p.closeInventory(); });
      gui.button(50, Material.ANVIL, "§a3 • Name and create arena", () ->
         prompts.open(p, List.of("", "^^^^^^^^", "Arena name", ""), lines -> {
            if (lines != null) FoliaTasks.entity(plugin, p, () -> admin(p, "create", lines[0]));
         }));
      gui.button(52, Material.COMPASS, "§bRefresh", () -> dashboard(p));
      gui.open(p);
   }

   private void manage(Player p, Arena a) {
      var gui = new ActionMenu("§8Arena §6" + a.name, 36, ADMIN);
      gui.button(10, Material.BLUE_BED, "§bSet first spawn §7• " + coords(a.spawns[0]), () -> admin(p, "spawn1", a.name));
      gui.button(12, Material.RED_BED, "§cSet second spawn §7• " + coords(a.spawns[1]), () -> admin(p, "spawn2", a.name));
      gui.button(14, Material.SPYGLASS, "§ePreview boundaries", () -> admin(p, "preview", a.name));
      gui.button(16, Material.LEVER, a.enabled ? "§cDisable" : "§aEnable", () -> admin(p, a.enabled ? "disable" : "enable", a.name));
      gui.button(19, Material.BLUE_CONCRETE, "§bSpawn 1 §7• §f" + coords(a.spawns[0]), () -> preview(p, a));
      gui.button(21, Material.RED_CONCRETE, "§cSpawn 2 §7• §f" + coords(a.spawns[1]), () -> preview(p, a));
      gui.button(23, Material.MAP, "§eWorld §7• §f" + a.low.getWorld().getName(), () -> preview(p, a));
      gui.button(27, Material.ARROW, "§fBack", () -> dashboard(p));
      gui.button(31, Material.REDSTONE_BLOCK, "§cStop current match", () -> admin(p, "stop", a.name));
      gui.button(35, Material.BARRIER, "§cDelete arena…", () -> admin(p, "delete", a.name));
      gui.open(p);
   }

   private void preview(Player p, Arena a) {
      p.closeInventory();
      p.sendMessage(TAG + "§6" + a.name + " §8• §f" + a.low.getWorld().getName() + " §7" + coords(a.low) + " → " + coords(a.high));
      p.sendMessage(TAG + "§bBlue §f" + coords(a.spawns[0]) + " §8• §cRed §f" + coords(a.spawns[1]));
      if (p.getWorld() != a.low.getWorld()) return;
      for (int i = 0; i <= 32; i++) {
         for (int j = 0; j < 4; j++) {
            double u = (j & 1), v = (j >> 1), t = i/32.0;
            for (double[] k : new double[][]{{t,u,v},{u,t,v},{u,v,t}}) {
               Location l = a.low.clone().add(k[0]*(a.high.getX()-a.low.getX()+1),
                  k[1]*(a.high.getY()-a.low.getY()+1), k[2]*(a.high.getZ()-a.low.getZ()+1));
               p.spawnParticle(Particle.END_ROD, l, 1, 0, 0, 0, 0);
            }
         }
      }
      for (Location l : a.spawns) if (l != null) p.spawnParticle(Particle.HAPPY_VILLAGER, l, 30, .3, .7, .3, 0);
   }
}
