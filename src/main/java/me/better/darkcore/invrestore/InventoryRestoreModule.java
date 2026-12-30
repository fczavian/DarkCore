package me.better.darkcore.invrestore;

import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.*;
import org.bukkit.event.player.*;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.meta.BlockStateMeta;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.*;
import me.better.darkcore.DarkCore;
import me.better.darkcore.duel.DuelModule;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.trade.TradeModule;
import me.better.darkcore.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

public final class InventoryRestoreModule implements HuntModule, Listener, TabExecutor {
   private static final List<String> TYPES = List.of("death", "quit", "world", "save", "undo", "clear", "all", "last");
   private static final String TAG = "§8[§bInventory§8] §f";
   private final DarkCore plugin;
   private final BackupStore store;
   private ScheduledExecutorService io;
   private volatile long retentionMillis;

   private long cutoff() { return System.currentTimeMillis() - retentionMillis; }
   private final Map<UUID, UUID> requests = new ConcurrentHashMap<>();
   private record Owner(UUID id, String name) {}

   public InventoryRestoreModule(DarkCore plugin) { this.plugin = plugin; store = new BackupStore(plugin.getDataFolder().toPath().resolve("invrestore")); }
   public String getName() { return "invrestore"; }

   public void enable() {
      retentionMillis = TimeUnit.DAYS.toMillis(Math.max(1, plugin.getConfig().getInt("invrestore.retention-days", 7)));
      io = Executors.newSingleThreadScheduledExecutor();
      io.scheduleWithFixedDelay(() -> {
         try { store.prune(cutoff()); }
         catch (IOException ex) { plugin.getLogger().warning("Backup cleanup failed: " + ex); }
      }, 0, 1, TimeUnit.HOURS);
      for (Player p : Bukkit.getOnlinePlayers()) FoliaTasks.entity(plugin, p, () -> migrate(p));
      for (String name : List.of("invsave", "invview", "invrestore")) plugin.getCommand(name).setExecutor(this);
      Bukkit.getPluginManager().registerEvents(this, plugin);
   }

   public void disable() {
      HandlerList.unregisterAll(this);
      requests.clear();
      io.shutdown();
      try {
         if (!io.awaitTermination(5, TimeUnit.SECONDS)) plugin.getLogger().warning("Inventory backups still flushing.");
      } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
   }

   private NamespacedKey key(String type) { return new NamespacedKey(plugin, "inventory_" + type); }

   static boolean empty(ItemStack[] contents) {
      return Arrays.stream(contents).allMatch(item -> item == null || item.isEmpty());
   }

   record Experience(int level, float progress, int total) {
      Experience {
         if (level < 0 || total < 0 || !Float.isFinite(progress) || progress < 0 || progress > 1)
            throw new IllegalArgumentException("Invalid experience");
      }

      static Experience of(Player p) {
         return new Experience(p.getLevel(), p.getExp(), p.getTotalExperience());
      }

      void apply(Player p) {
         p.setLevel(level);
         p.setExp(progress);
         p.setTotalExperience(total);
      }

      String description() {
         return "§7XP §fLevel " + level + " §8• §b" + Math.round(progress * 100) + "%";
      }
   }

   // Keep the timestamp first for world-death matching. Legacy files have only item bytes after it.
   private static final int XP_HEADER = 0x44435850;

   static byte[] encode(long time, Experience xp, byte[] items) {
      return ByteBuffer.allocate(24 + items.length).putLong(time).putInt(XP_HEADER)
         .putInt(xp.level()).putFloat(xp.progress()).putInt(xp.total()).put(items).array();
   }

   static Experience readExperience(ByteBuffer input) {
      input.getLong();
      if (input.getInt(input.position()) != XP_HEADER) return null;
      input.getInt();
      return new Experience(input.getInt(), input.getFloat(), input.getInt());
   }

   private byte[] capture(Player p) { return capture(p, false); }

   private byte[] capture(Player p, boolean undoXp) {
      PlayerInventory inv = p.getInventory();
      ItemStack[] contents = Arrays.copyOf(inv.getStorageContents(), 41);
      System.arraycopy(inv.getArmorContents(), 0, contents, 36, 4);
      contents[40] = inv.getItemInOffHand();
      Experience xp = Experience.of(p);
      if (empty(contents) && !(undoXp && (xp.level() > 0 || xp.progress() > 0 || xp.total() > 0))) return null;
      byte[] items = ItemStack.serializeItemsAsBytes(contents);
      return encode(System.currentTimeMillis(), xp, items);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void death(PlayerDeathEvent e) {
      Player p = e.getEntity();
      byte[] bytes = capture(p);
      if (bytes == null) {
         p.getPersistentDataContainer().remove(key("pending_death"));
         return;
      }
      p.getPersistentDataContainer().set(key("pending_death"), PersistentDataType.LONG, ByteBuffer.wrap(bytes).getLong());
      write(p, "death", bytes, false, null);
   }

   private void tell(Player p, String message) {
      FoliaTasks.entity(plugin, p, () -> p.sendMessage(TAG + message));
   }

   private boolean busy(Player p) {
      var trade = DarkGuards.module("trade", TradeModule.class);
      var duels = DarkGuards.module("duels", DuelModule.class);
      return p.isDead() || !p.getItemOnCursor().isEmpty() || trade != null && trade.trading(p)
         || duels != null && duels.playing(p);
   }

   @EventHandler public void join(PlayerJoinEvent event) { migrate(event.getPlayer()); }
   @EventHandler(priority = EventPriority.MONITOR) public void quit(PlayerQuitEvent event) {
      requests.remove(event.getPlayer().getUniqueId());
      save(event.getPlayer(), "quit", null);
   }
   @EventHandler(priority = EventPriority.MONITOR) public void world(PlayerChangedWorldEvent event) {
      Player p = event.getPlayer();
      var data = p.getPersistentDataContainer();
      Long time = data.get(key("pending_death"), PersistentDataType.LONG);
      if (time == null) {
         save(p, "world", null);
         return;
      }
      data.remove(key("pending_death"));
      UUID id = p.getUniqueId();
      io.execute(() -> {
         try { store.markWorldDeath(id, time); }
         catch (IOException ex) { plugin.getLogger().warning("Cannot tag cross-world death for " + id + ": " + ex); }
      });
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void respawn(PlayerRespawnEvent event) {
      clearAfterRespawn(event.getPlayer());
   }

   private void clearAfterRespawn(Player p) {
      var key = key("pending_death");
      Long time = p.getPersistentDataContainer().get(key, PersistentDataType.LONG);
      if (time == null) return;
      FoliaTasks.entity(plugin, p, () -> {
         var data = p.getPersistentDataContainer();
         if (!p.isDead() && time.equals(data.get(key, PersistentDataType.LONG))) data.remove(key);
      });
   }

   private void migrate(Player p) {
      if (!p.isDead()) clearAfterRespawn(p);
      for (String type : List.of("death", "save", "undo")) {
         byte[] bytes = p.getPersistentDataContainer().get(key(type), PersistentDataType.BYTE_ARRAY);
         if (bytes == null || bytes.length <= 8) continue;
         if (ByteBuffer.wrap(bytes).getLong() <= cutoff()) {
            p.getPersistentDataContainer().remove(key(type));
            continue;
         }
         try {
            if (!empty(ItemStack.deserializeItemsFromBytes(Arrays.copyOfRange(bytes, 8, bytes.length))))
               write(p, type, bytes, true, null);
         } catch (RuntimeException ex) { plugin.getLogger().warning("Invalid legacy backup for " + p.getUniqueId()); }
      }
   }

   private void save(Player p, String type, Player staff) {
      byte[] bytes = capture(p);
      if (bytes == null) {
         if (staff != null) tell(staff, "§eInventory is empty. No backup created.");
         return;
      }
      write(p, type, bytes, false, staff);
   }

   private void write(Player p, String type, byte[] bytes, boolean legacy, Player staff) {
      UUID id = p.getUniqueId();
      String name = p.getName();
      io.execute(() -> {
         try {
            store.write(id, type, ByteBuffer.wrap(bytes).getLong(), bytes, legacy);
            if (legacy) FoliaTasks.entity(plugin, p, () -> {
               var data = p.getPersistentDataContainer();
               if (Arrays.equals(bytes, data.get(key(type), PersistentDataType.BYTE_ARRAY))) data.remove(key(type));
            });
            if (staff != null) {
               plugin.getLogger().info(staff.getName() + " saved inventory of " + id);
               tell(staff, "§aSaved inventory for §f" + name);
            }
         } catch (IOException ex) {
            plugin.getLogger().severe("Inventory backup failed for " + id + ": " + ex);
            if (staff != null) tell(staff, "§cCould not save inventory.");
         }
      });
   }

   @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
      if (!(sender instanceof Player staff) || !cmd.testPermission(staff)) return true;
      boolean save = cmd.getName().equals("invsave");
      String type = args.length == 0 || save ? "" : args[0].toLowerCase(Locale.ROOT);
      if (cmd.getName().equals("invrestore")) {
         if (args.length == 0) { dashboard(staff); return true; }
         if (type.equals("reload")) { reloadSettings(staff); return true; }
         if (type.equals("view")) {
            if (args.length == 1) { players(staff); return true; }
            args = Arrays.copyOfRange(args, 1, args.length);
            type = "";
         }
      }
      int index = TYPES.contains(type) ? 1 : 0;
      if (args.length > index+1) return false;
      String name = args.length == index ? staff.getName() : args[index];
      OfflinePlayer account = Bukkit.getPlayerExact(name);
      if (account == null && !save) account = Bukkit.getOfflinePlayerIfCached(name);
      if (account == null || account.getName() == null || account instanceof Player live && !staff.canSee(live)) {
         staff.sendMessage(TAG + "§cPlayer unavailable. Check the name.");
         return true;
      }
      Owner owner = new Owner(account.getUniqueId(), account.getName());
      if (save) {
         Player p = (Player) account;
         FoliaTasks.entity(plugin, p, () -> {
            if (busy(p)) tell(staff, "§eWait until the player is available.");
            else save(p, "save", staff);
         });
      } else if (index == 1) history(staff, owner, cmd.getPermission(), type, 0);
      else categories(staff, owner, cmd.getPermission());
      return true;
   }

   private static final String RESTORE = "darkcore.invrestore.restore";
   private static final String RELOAD = "darkcore.invrestore.reload";

   private void dashboard(Player p) {
      var menu = new ActionMenu("§8Inventory restore", 27, RESTORE);
      button(menu, 11, Material.CHEST, "§b§lView", List.of("§7Choose a player and browse their backups."), () -> players(p));
      if (p.hasPermission(RELOAD))
         button(menu, 15, Material.COMPARATOR, "§e§lReload", List.of("§7Reload backup retention settings."), () -> reloadSettings(p));
      menu.button(22, Material.BARRIER, "§cClose", p::closeInventory);
      menu.open(p);
   }

   private void reloadSettings(Player p) {
      if (!p.hasPermission(RELOAD)) { p.sendMessage(TAG + "§cYou cannot reload these settings."); return; }
      io.execute(() -> {
         try {
            var yaml = new org.bukkit.configuration.file.YamlConfiguration();
            yaml.load(new java.io.File(plugin.getDataFolder(), "config.yml"));
            int days = yaml.getInt("invrestore.retention-days", 7);
            if (days < 1) throw new IllegalArgumentException("Retention must be positive");
            retentionMillis = TimeUnit.DAYS.toMillis(days);
            tell(p, "§aSettings reloaded. §fBackup retention: " + days + " days.");
         } catch (Exception ex) {
            tell(p, "§cCould not reload config.yml. Previous settings retained.");
         }
      });
   }

   private void players(Player staff) {
      load(staff, () -> {
         List<Owner> owners = new ArrayList<>();
         for (UUID id : store.owners(cutoff())) {
            String name = Bukkit.getOfflinePlayer(id).getName();
            owners.add(new Owner(id, name == null ? id.toString() : name));
         }
         owners.sort(Comparator.comparing(Owner::name, String.CASE_INSENSITIVE_ORDER));
         return () -> {
            owners.removeIf(owner -> {
               Player online = Bukkit.getPlayer(owner.id());
               return online != null && !staff.canSee(online);
            });
            playerPage(staff, owners, 0);
         };
      });
   }

   private void playerPage(Player staff, List<Owner> owners, int page) {
      int pages = Math.max(1, (owners.size()+44)/45);
      var menu = new ActionMenu("§8Select player • " + (page+1) + "/" + pages, 54, RESTORE);
      for (int i=0; i<45 && page*45+i<owners.size(); i++) {
         Owner owner = owners.get(page*45+i);
         button(menu, i, Material.PLAYER_HEAD, "§b" + owner.name(), List.of("§7View backup categories"),
            () -> categories(staff, owner, RESTORE));
      }
      if (owners.isEmpty()) menu.button(22, Material.PAPER, "§7No current backups", null);
      if (page>0) menu.button(45, Material.ARROW, "§ePrevious", () -> playerPage(staff, owners, page-1));
      menu.button(49, Material.COMPASS, "§bMain menu", () -> dashboard(staff));
      if (page+1<pages) menu.button(53, Material.ARROW, "§eNext", () -> playerPage(staff, owners, page+1));
      menu.open(staff);
   }

   private static final java.time.format.DateTimeFormatter DATE =
      java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy • HH:mm:ss 'UTC'", Locale.ENGLISH)
         .withZone(java.time.ZoneOffset.UTC);

   private static String label(String type) {
      return switch (type) {
         case "death" -> "Death";
         case "worlddeath" -> "Death • World change";
         case "world" -> "World change";
         case "quit" -> "Disconnect";
         case "save" -> "Manual save";
         case "clear" -> "Clears";
         case "undo" -> "Before restore";
         case "all" -> "All backups";
         case "last" -> "Latest backup";
         default -> "Inventory";
      };
   }

   private static Material icon(String type) {
      return switch (type) {
         case "death", "worlddeath" -> Material.SKELETON_SKULL;
         case "quit" -> Material.OAK_DOOR;
         case "world" -> Material.ENDER_PEARL;
         case "clear" -> Material.LAVA_BUCKET;
         case "undo" -> Material.RECOVERY_COMPASS;
         case "all" -> Material.BOOKSHELF;
         case "last" -> Material.CLOCK;
         default -> Material.CHEST;
      };
   }

   private static void button(ActionMenu menu, int slot, Material icon, String title, List<String> lore, Runnable click) {
      menu.button(slot, icon, title, click);
      menu.getInventory().getItem(slot).editMeta(meta -> meta.setLore(lore));
   }

   private void categories(Player staff, Owner owner, String permission) {
      requests.remove(staff.getUniqueId());
      var menu = new ActionMenu("§8Backups • " + owner.name(), 27, permission);
      String[] descriptions = {"Inventory at the time of death.", "Items held when leaving the server.",
         "World transfers and cross-world deaths.", "Backups created with /invsave.",
         "Inventories saved before replacement.", "Inventory before a clear.", "Every backup, newest first.", "The most recent backup."};
      for (int i=0; i<TYPES.size(); i++) {
         String type = TYPES.get(i);
         button(menu, 9+i+(i>=4 ? 1 : 0), icon(type), "§b§l" + label(type), List.of("§7" + descriptions[i], "§eClick to browse"),
            () -> history(staff, owner, permission, type, 0));
      }
      if (permission.equals(RESTORE)) menu.button(18, Material.ARROW, "§ePlayers", () -> players(staff));
      menu.button(22, Material.BARRIER, "§cClose", staff::closeInventory);
      menu.open(staff);
   }

   private void history(Player staff, Owner owner, String permission, String type, int page) {
      load(staff, () -> {
         List<BackupStore.Entry> entries = store.list(owner.id(), type).stream().filter(e -> e.time() > cutoff()).toList();
         return () -> show(staff, owner, permission, type, entries, page);
      });
   }

   private void load(Player staff, Callable<Runnable> read) {
      UUID token = UUID.randomUUID(), id = staff.getUniqueId();
      requests.put(id, token);
      var current = staff.getOpenInventory().getTopInventory().getHolder();
      io.execute(() -> {
         try {
            Runnable display = read.call();
            FoliaTasks.entity(plugin, staff, () -> {
               if (requests.remove(id, token) && staff.getOpenInventory().getTopInventory().getHolder() == current)
                  display.run();
            });
         } catch (Exception ex) {
            requests.remove(id, token);
            plugin.getLogger().warning("Cannot read inventory history: " + ex);
            tell(staff, "§cBackup unavailable. Reopen history.");
         }
      });
   }

   private void show(Player staff, Owner owner, String permission, String type, List<BackupStore.Entry> entries, int page) {
      int pages = Math.max(1, (entries.size()+44)/45);
      var menu = new ActionMenu("§8" + owner.name() + " • " + label(type) + " §7" + (page+1) + "/" + pages, 54, permission);
      Runnable back = () -> show(staff, owner, permission, type, entries, page);
      for (int i=0; i<45 && page*45+i<entries.size(); i++) {
         var entry = entries.get(page*45+i);
         button(menu, i, icon(entry.type()), "§b§l" + label(entry.type()),
            List.of("§7Saved §f" + DATE.format(Instant.ofEpochMilli(entry.time())), "§eClick to preview"),
            () -> load(staff, () -> {
               byte[] bytes = Files.readAllBytes(entry.path());
               return () -> preview(staff, owner, permission, entry, bytes, back);
            }));
      }
      if (entries.isEmpty()) menu.button(22, Material.PAPER, "§7No backups yet", null);
      if (page>0) menu.button(45, Material.ARROW, "§ePrevious", () -> show(staff, owner, permission, type, entries, page-1));
      menu.button(49, Material.COMPASS, "§bCategories", () -> categories(staff, owner, permission));
      if (page+1<pages) menu.button(53, Material.ARROW, "§eNext", () -> show(staff, owner, permission, type, entries, page+1));
      menu.open(staff);
   }

   // Old getContents() snapshots can include extra server equipment slots.
   static ItemStack[] normalize(ItemStack[] saved) {
      if (saved.length < 36) throw new IllegalArgumentException("Truncated inventory: " + saved.length);
      ItemStack[] slots = Arrays.copyOf(saved, 41);
      int free = 0;
      for (int i=41; i<saved.length; i++) {
         if (saved[i] == null || saved[i].isEmpty()) continue;
         while (free<36 && slots[free] != null && !slots[free].isEmpty()) free++;
         if (free == 36) throw new IllegalArgumentException("No room for extra equipment in " + saved.length + " slots");
         slots[free++] = saved[i];
      }
      return slots;
   }

   private void preview(Player staff, Owner owner, String permission, BackupStore.Entry entry, byte[] bytes, Runnable back) {
      ItemStack[] items;
      Experience xp;
      try {
         ByteBuffer input = ByteBuffer.wrap(bytes);
         xp = readExperience(input);
         items = normalize(ItemStack.deserializeItemsFromBytes(Arrays.copyOfRange(bytes, input.position(), bytes.length)));
      } catch (RuntimeException ex) {
         staff.sendMessage(TAG + "§cUnreadable inventory. Nothing changed.");
         plugin.getLogger().warning("Invalid inventory " + entry.path() + ": " + ex);
         return;
      }
      var menu = new ActionMenu("§8" + owner.name() + " • " + label(entry.type()), 54, permission);
      String[] equipment = {"Helmet", "Chest", "Legs", "Boots", "Offhand"};
      int[] source = {39, 38, 37, 36, 40};
      for (int i=0; i<source.length; i++) {
         int slot = i == 4 ? 7 : i+1;
         var item = items[source[i]];
         if (item == null || item.isEmpty()) menu.button(slot, Material.LIGHT_GRAY_STAINED_GLASS_PANE,
            "§7" + equipment[i] + " §8• Empty", null);
         else menu.stack(slot, item, null);
      }
      for (int i=0; i<36; i++)
         if (items[i] != null && !items[i].isEmpty()) menu.stack(i<9 ? 36+i : i, items[i], null);
      menu.button(45, Material.ARROW, "§eBack to history", back);
      button(menu, 49, Material.CLOCK, "§b" + label(entry.type()),
         List.of("§7Player §f" + owner.name(), "§7Saved §f" + DATE.format(Instant.ofEpochMilli(entry.time())),
            xp == null ? "§7XP not recorded" : xp.description(), "§7Top row §fArmor and offhand", "§7Bottom row §fHotbar"), null);
      Runnable cancel = () -> preview(staff, owner, permission, entry, bytes, back);
      if (staff.hasPermission("darkcore.invrestore.restore"))
         button(menu, 51, Material.LIME_CONCRETE, "§a§lRestore inventory",
            List.of("§7Replace all items worn and carried by §f" + owner.name() + "§7.", "§eClick to review"),
            () -> confirm(staff, owner, entry, items, xp, false, cancel));
      if (staff.hasPermission("darkcore.invrestore.export"))
         button(menu, 53, Material.PURPLE_SHULKER_BOX, "§d§lExport shulkers",
            List.of("§7Receive a copy in your inventory.", "§7Existing shulkers are delivered separately.", "§eClick to review"),
            () -> confirm(staff, owner, entry, items, xp, true, cancel));
      menu.open(staff);
   }

   private void confirm(Player staff, Owner owner, BackupStore.Entry entry, ItemStack[] items, Experience xp, boolean export, Runnable cancel) {
      String node = "darkcore.invrestore." + (export ? "export" : "restore");
      var menu = new ActionMenu("§8Confirm • " + owner.name(), 27, node);
      menu.button(11, Material.RED_CONCRETE, "§cCancel", cancel);
      button(menu, 13, Material.PAPER, "§b" + label(entry.type()) + " §8• §f" + owner.name(),
         List.of("§7Saved §f" + DATE.format(Instant.ofEpochMilli(entry.time())),
            export ? "§7The original inventory stays unchanged." : "§7Current items are backed up before replacement.",
            export || xp == null ? "§7XP stays unchanged." : "§7Replace XP with §f" + xp.description(),
            "§eExisting drops remain in the world."), null);
      menu.button(15, Material.LIME_CONCRETE, export ? "§aGive me a copy" : "§aReplace inventory of " + owner.name(), () -> {
         staff.closeInventory();
         if (entry.time() <= cutoff()) { tell(staff, "§eThis backup has expired."); return; }
         if (busy(staff)) { tell(staff, "§eFinish your trade or duel first."); return; }
         if (export) { export(staff, owner, entry, items); return; }
         Player target = Bukkit.getPlayer(owner.id());
         if (target == null || !staff.canSee(target) || target.getScheduler().run(plugin,
               task -> restore(staff, target, entry, items, xp), () -> tell(staff, "§cPlayer disconnected.")) == null)
            tell(staff, "§cThe player must be online to restore.");
      });
      menu.open(staff);
   }

   private boolean available(Player p) {
      InventoryType type = p.getOpenInventory().getType();
      return !busy(p) && (type == InventoryType.CRAFTING || type == InventoryType.CREATIVE);
   }

   // Bukkit stores hotbar and storage first, then boots through helmet, then offhand.
   static void replaceSlots(PlayerInventory inventory, ItemStack[] items) {
      if (items.length != 41) throw new IllegalArgumentException("Invalid player inventory size");
      inventory.clear();
      inventory.setStorageContents(Arrays.copyOfRange(items, 0, 36));
      inventory.setArmorContents(Arrays.copyOfRange(items, 36, 40));
      inventory.setItemInOffHand(items[40]);
   }

   public void clearWithBackup(CommandSender sender, Player target, Runnable clear) {
      java.util.function.Consumer<String> error = message -> {
         if (sender instanceof Player staff) tell(staff, message);
         else sender.sendMessage(TAG + message);
      };
      Runnable offline = () -> error.accept("§cPlayer offline. Nothing cleared.");
      if (target.getScheduler().run(plugin, task -> {
         if (!available(target)) {
            error.accept("§ePlayer busy. Close menus and finish trades or duels.");
            return;
         }
         UUID id = target.getUniqueId();
         ItemStack[] before = Arrays.stream(target.getInventory().getContents())
            .map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
         if (before.length > 41 && !empty(Arrays.copyOfRange(before, 41, before.length))) {
            error.accept("§eRemove extra equipment before clearing.");
            return;
         }
         byte[] bytes = capture(target);
         if (bytes == null) { error.accept("§eInventory already empty."); return; }
         Experience xp = Experience.of(target);
         io.execute(() -> {
            try {
               store.write(id, "clear", ByteBuffer.wrap(bytes).getLong(), bytes, false);
            } catch (IOException ex) {
               plugin.getLogger().severe("Cannot back up " + id + ": " + ex);
               error.accept("§cBackup failed. Nothing cleared.");
               return;
            }
            if (target.getScheduler().run(plugin, next -> {
               if (!available(target) || !xp.equals(Experience.of(target))
                     || !Arrays.equals(before, target.getInventory().getContents())) {
                  error.accept("§eInventory or XP changed, or player busy. Nothing cleared.");
                  return;
               }
               clear.run();
            }, offline) == null) offline.run();
         });
      }, offline) == null) offline.run();
   }

   private void restore(Player staff, Player target, BackupStore.Entry entry, ItemStack[] items, Experience xp) {
      if (!available(target)) { tell(staff, "§ePlayer busy. Close menus and finish trades or duels."); return; }
      UUID id = target.getUniqueId();
      ItemStack[] before = Arrays.stream(target.getInventory().getContents())
         .map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
      if (before.length > 41 && !empty(Arrays.copyOfRange(before, 41, before.length))) {
         tell(staff, "§eRemove extra equipment before restoring. Inventory unchanged.");
         return;
      }
      Experience priorXp = Experience.of(target);
      byte[] previous = capture(target, xp != null);
      io.execute(() -> {
         try {
            if (previous != null) store.write(id, "undo", ByteBuffer.wrap(previous).getLong(), previous, false);
         } catch (IOException ex) {
            plugin.getLogger().severe("Cannot back up " + id + ": " + ex);
            tell(staff, "§cBackup failed. Inventory unchanged.");
            return;
         }
         FoliaTasks.entity(plugin, staff, () -> {
            if (!staff.hasPermission("darkcore.invrestore.restore") || !staff.canSee(target)) return;
            if (target.getScheduler().run(plugin, task -> {
               if (!staff.isOnline() || !available(target) || (xp != null && !priorXp.equals(Experience.of(target)))
                     || !Arrays.equals(before, target.getInventory().getContents())) {
                  tell(staff, "§eInventory changed or unavailable. Try again.");
                  return;
               }
               var inventory = target.getInventory();

               try {
                  replaceSlots(inventory, items);
                  if (xp != null) xp.apply(target);
               } catch (RuntimeException ex) {
                  inventory.setContents(before);
                  if (xp != null) priorXp.apply(target);
                  plugin.getLogger().severe("Restore failed for " + id + ": " + ex);
                  tell(staff, "§cRestore failed. Previous items reapplied.");
                  return;
               }
               plugin.getLogger().info(staff.getName() + " restored " + entry.path());
               target.playSound(target.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);
               target.sendMessage(TAG + "§aInventory restored by §f" + staff.getName());
               if (staff != target) tell(staff, "§aRestored inventory for §f" + target.getName());
            }, () -> tell(staff, "§cPlayer disconnected.")) == null) tell(staff, "§cPlayer offline.");
         });
      });
   }

   static boolean fit(ItemStack[] storage, List<ItemStack> delivery) {
      int free = 0;
      for (ItemStack slot : storage) if (slot == null || slot.isEmpty()) free++;
      if (free < delivery.size()) return false;
      int next = 0;
      for (int i=0; i<storage.length && next<delivery.size(); i++)
         if (storage[i] == null || storage[i].isEmpty()) storage[i] = delivery.get(next++);
      return true;
   }

   private void export(Player staff, Owner owner, BackupStore.Entry entry, ItemStack[] items) {
      List<ItemStack> delivery = new ArrayList<>(), pack = new ArrayList<>();
      for (ItemStack item : items) {
         if (item == null || item.isEmpty()) continue;
         if (item.getType().name().endsWith("SHULKER_BOX")) delivery.add(item.clone());
         else pack.add(item);
      }
      for (int start=0; start<pack.size(); start+=27) {
         ItemStack box = new ItemStack(Material.PURPLE_SHULKER_BOX);
         BlockStateMeta meta = (BlockStateMeta) box.getItemMeta();
         ShulkerBox state = (ShulkerBox) meta.getBlockState();
         for (int i=start; i<Math.min(start+27, pack.size()); i++)
            state.getInventory().setItem(i-start, pack.get(i).clone());
         meta.setBlockState(state);
         meta.setDisplayName("§d" + owner.name() + " §7• " + label(entry.type()) + " #" + (start/27+1));
         box.setItemMeta(meta);
         delivery.add(box);
      }
      var inventory = staff.getInventory();
      ItemStack[] storage = inventory.getStorageContents();
      if (delivery.isEmpty()) { tell(staff, "§eThis inventory is empty."); return; }
      if (!fit(storage, delivery)) {
         tell(staff, "§eNeed " + delivery.size() + " free slots including existing shulkers. Nothing delivered.");
         return;
      }
      inventory.setStorageContents(storage);
      plugin.getLogger().info(staff.getName() + " exported " + entry.path());
      tell(staff, "§aDelivered " + delivery.size() + " shulker boxes. Backup retained.");
   }

   @Override public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
      if (!(sender instanceof Player p) || !cmd.testPermissionSilent(p)) return List.of();
      boolean save = cmd.getName().equals("invsave");
      if (args.length < 1 || args.length > (save ? 1 : 2)) return List.of();
      if (cmd.getName().equals("invrestore")) {
         if (args.length == 1) return List.of("view", "reload").stream()
            .filter(n -> n.startsWith(args[0].toLowerCase(Locale.ROOT)) && (!n.equals("reload") || p.hasPermission(RELOAD))).toList();
         if (!args[0].equalsIgnoreCase("view")) return List.of();
      }
      List<String> options = new ArrayList<>();
      if (!save && args.length == 1) options.addAll(TYPES);
      Bukkit.getOnlinePlayers().stream().filter(p::canSee).map(Player::getName).forEach(options::add);
      String prefix = args[args.length-1];
      return options.stream().filter(n -> n.regionMatches(true, 0, prefix, 0, prefix.length())).toList();
   }
}
