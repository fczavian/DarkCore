package me.better.darkcore.trade;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.DarkCore;
import me.better.darkcore.economy.EconomyModule;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.sign.SignPromptService;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.inventory.*;

public final class TradeModule implements HuntModule, Listener, CommandExecutor {
   private final DarkCore plugin;
   private final SignPromptService signs;
   private final Map<Player, Session> active = new ConcurrentHashMap<>();
   private final Map<Player, Player> invitations = new ConcurrentHashMap<>();
   private int limit;
   private final NamespacedKey heldItems, heldXp;

   public TradeModule(DarkCore plugin) {
      this.plugin = plugin;
      heldXp = new NamespacedKey(plugin, "trade_held_xp");
      heldItems = new NamespacedKey(plugin, "trade_held_items");
      signs = new SignPromptService(plugin);
   }

   public String getName() { return "trade"; }

   public boolean trading(Player p) { return active.containsKey(p); }

   public void enable() {
      limit = Math.clamp(plugin.getConfig().getInt("trade.max-items", 12), 1, 12);
      plugin.getCommand("trade").setExecutor(this);
      Bukkit.getPluginManager().registerEvents(this, plugin);
      Bukkit.getPluginManager().registerEvents(signs, plugin);
   }

   public void disable() {
      HandlerList.unregisterAll(this);
      HandlerList.unregisterAll(signs);
      invitations.clear();
      for (Session session : List.copyOf(active.values())) session.end("§eTrading is restarting.");
      signs.shutdown();
   }

   private static final String PREFIX = "§8[§b§lTrade§8] §7";

   public synchronized boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length > 0 && args[0].equalsIgnoreCase("admin")) {
         if (!sender.hasPermission("darkcore.trade.admin")) {
            sender.sendMessage(PREFIX + "§cYou need trade administrator permission.");
         } else if (args.length == 2 && args[1].equalsIgnoreCase("list")) {
            var sessions = new HashSet<>(active.values());
            sender.sendMessage(PREFIX + "Active trades §f" + sessions.size());
            for (Session s : sessions) sender.sendMessage(s.names());
         } else if (args.length == 3 && (args[1].equalsIgnoreCase("inspect") || args[1].equalsIgnoreCase("cancel"))) {
            Player target = Bukkit.getPlayerExact(args[2]);
            Session session = target == null ? null : active.get(target);
            if (session == null) sender.sendMessage(PREFIX + "§eNo active trade for that player.");
            else if (args[1].equalsIgnoreCase("inspect")) session.inspect(sender);
            else {
               session.end("§eA staff member closed this trade.");
               sender.sendMessage(PREFIX + "Closed " + session.names());
            }
         } else sender.sendMessage(PREFIX + "§f/trade admin list §8• §f/trade admin <inspect|cancel> <player>");
         return true;
      }
      if (!(sender instanceof Player p)) return true;
      if (!active.containsKey(p) && p.getPersistentDataContainer().has(heldItems)) {
         if (!refund(p)) return true;
         p.sendMessage(PREFIX + "§aYour remaining trade items were returned.");
         if (args.length == 0) return true;
      }
      if (args.length == 2 && args[0].equalsIgnoreCase("accept")) {
         Player invitedBy = invitations.get(p);
         if (invitedBy == null || !invitedBy.getName().equalsIgnoreCase(args[1])) {
            p.sendMessage(PREFIX + "§eThat invitation has expired.");
            return true;
         }
         request(p, invitedBy);
      } else if (args.length > 0) request(p, Bukkit.getPlayerExact(args[0]));
      else if (invitations.containsKey(p)) request(p, invitations.get(p));
      else request(p, p.getTargetEntity(6) instanceof Player target ? target : null);
      return true;
   }

   @EventHandler(ignoreCancelled = true)
   public synchronized void interact(PlayerInteractEntityEvent event) {
      Player p = event.getPlayer();
      if (p.isSneaking() && p.hasPermission("darkcore.trade")
            && event.getRightClicked() instanceof Player other) {
         event.setCancelled(true);
         if (event.getHand() == EquipmentSlot.OFF_HAND && (invitations.get(other) == p || active.containsKey(p))) return;
         request(p, other);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onCombat(EntityDamageByEntityEvent event) {
      if (!(event.getEntity() instanceof Player victim)) return;
      cancelForCombat(victim);
      if (event.getDamageSource().getCausingEntity() instanceof Player attacker && attacker != victim) {
         cancelForCombat(attacker);
      }
   }

   private void cancelForCombat(Player player) {
      Session session = active.get(player);
      if (session != null) session.end("§cTrade cancelled §8• §e" + player.getName() + " §7entered combat.");
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      Player player = event.getPlayer();
      FoliaTasks.entity(plugin, player, () -> {
         if (!active.containsKey(player)) refund(player);
      });
   }

   // Keep pending returns alongside the player's inventory across logout and server saves.
   private void saveHeld(Offer o) {
      var data = o.player.getPersistentDataContainer();
      if (o.items.isEmpty()) data.remove(heldItems);
      else data.set(heldItems, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(o.items.values()));
   }

   private boolean refund(Player player) {
      var data = player.getPersistentDataContainer();
      int xp = data.getOrDefault(heldXp, PersistentDataType.INTEGER, 0);
      if (xp > 0) {
         player.setExperienceLevelAndProgress(Math.addExact(player.calculateTotalExperiencePoints(), xp));
      }
      data.remove(heldXp);
      byte[] bytes = data.get(heldItems, PersistentDataType.BYTE_ARRAY);
      if (bytes == null) return true;
      var items = ItemStack.deserializeItemsFromBytes(bytes);
      var slots = Offer.pack(player, Arrays.asList(items));
      if (slots == null || player.isDead()) {
         player.sendMessage(PREFIX + "§eYour items are saved. §7Free inventory space and use §f/trade §7to collect them.");
         return false;
      }
      player.getInventory().setStorageContents(slots);
      data.remove(heldItems);
      return true;
   }

   private void clearRequests(Player player) {
      invitations.remove(player);
      invitations.values().removeIf(player::equals);
   }

   private void onPlayer(Player p, Runnable work) {
      if (Bukkit.isOwnedByCurrentRegion(p)) work.run();
      else if (plugin.isEnabled()) FoliaTasks.entity(plugin, p, work);
   }

   private void request(Player p, Player other) {
      if (other == null || !other.isOnline() || !p.canSee(other)) {
         p.sendMessage(PREFIX + "§ePlayer unavailable. §7Use §f/trade <online player>§7.");
      } else if (p.equals(other)) {
         p.sendMessage(PREFIX + "§eChoose someone other than yourself.");
      } else if (active.containsKey(p) || active.containsKey(other)) {
         p.sendMessage(PREFIX + "§eOne of you is already trading.");
      } else if (!refund(p)) {
         p.sendMessage(PREFIX + "§eCollect pending items before starting another trade.");
      } else if (other.equals(invitations.get(p))) {
         clearRequests(p);
         clearRequests(other);
         Session session = new Session(other, p);
         for (Offer side : session.sides) active.put(side.player, session);
         for (Offer side : session.sides) onPlayer(side.player, () -> session.open(side));
      } else if (invitations.putIfAbsent(other, p) == null) {
         onPlayer(other, () -> {
            if (invitations.get(other) != p) return;
            if (!other.canSee(p) || !other.hasPermission("darkcore.trade")) {
               invitations.remove(other, p);
               p.sendMessage(PREFIX + "§eThat player is unavailable for trading.");
               return;
            }
            onPlayer(p, () -> {
               p.playSound(p.getLocation(), Sound.ENTITY_ENDER_EYE_LAUNCH, 0.7f, 1.3f);
               p.sendMessage(PREFIX + "Invitation sent to §b" + other.getName() + "§7. Expires in §f30s§7.");
            });
            other.sendMessage(Component.text("Trade ◆ ", NamedTextColor.AQUA)
                  .append(Component.text(p.getName(), NamedTextColor.GOLD))
                  .append(Component.text(" invited you to trade. ", NamedTextColor.GRAY))
                  .append(Component.text("[Accept]", NamedTextColor.GREEN)
                        .hoverEvent(HoverEvent.showText(Component.text("Trade with " + p.getName() + " • 30s", NamedTextColor.YELLOW)))
                        .clickEvent(ClickEvent.runCommand("/trade accept " + p.getName()))));
            other.playSound(other.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1, 1);
            FoliaTasks.globalLater(plugin, () -> invitations.remove(other, p), 600);
         });
      } else p.sendMessage(PREFIX + "§eThat player already has a pending invitation.");
   }

   @EventHandler
   public void quit(PlayerQuitEvent event) {
      Player p = event.getPlayer();
      invitations.remove(p);
      invitations.values().removeIf(p::equals);
      Session s = active.get(p);
      if (s != null) {
         s.end("§eYour trading partner disconnected.");
         s.settle(s.side(p));
      }
   }

   @EventHandler
   public void close(InventoryCloseEvent event) {
      Session s = active.get(event.getPlayer());
      if (s != null && event.getInventory().getHolder() == s.side(event.getPlayer()) && !s.side(event.getPlayer()).editing) s.end("§eThe trade window was closed.");
   }

   @EventHandler
   public void drag(InventoryDragEvent event) {
      if (event.getInventory().getHolder() instanceof Offer) event.setCancelled(true);
   }

   @EventHandler
   public void click(InventoryClickEvent event) {
      if (!(event.getInventory().getHolder() instanceof Offer owner)) return;
      event.setCancelled(true);
      Session s = active.get(event.getWhoClicked());
      if (s == null || owner != s.side(event.getWhoClicked())) return;
      if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.SHIFT_LEFT) {
         s.click(s.side(event.getWhoClicked()), event.getRawSlot(), event.getSlot());
      }
   }

   static int parseAmount(String input, boolean money) {
      String text = input.trim().toLowerCase(Locale.ROOT);
      if (text.matches("[0-9]{1,9}")) return Integer.parseInt(text);
      if (!money || !text.matches("[0-9]{1,9}(\\.[0-9]{1,6})?[km]")) return -1;
      int power = text.endsWith("k") ? 3 : 6;
      try {
         int amount = new java.math.BigDecimal(text.substring(0, text.length() - 1)).movePointRight(power).intValueExact();
         return amount <= 999999999 ? amount : -1;
      } catch (ArithmeticException invalid) {
         return -1;
      }
   }

   private static ItemStack icon(Material material, String title) {
      ItemStack stack = new ItemStack(material);
      var meta = stack.getItemMeta();
      meta.setDisplayName(title);
      stack.setItemMeta(meta);
      return stack;
   }

   private static final class Offer implements InventoryHolder {
      final Inventory gui;
      public Inventory getInventory() { return gui; }
      final Player player;

      final Map<Integer, ItemStack> items = new LinkedHashMap<>();
      int money, xp;
      boolean ready, opened, prepared;
      int displayedRevision;
      byte[] outgoing;
      volatile boolean editing;
      volatile int prompt;

      Offer(Player player, Player opponent) {
         this.player = player;
         gui = Bukkit.createInventory(this, 54, "§3You §8  ⇄  §6" + opponent.getName());
      }

      void sound(Sound sound) { player.playSound(player.getLocation(), sound, 0.7f, 1.2f); }

      static ItemStack[] pack(Player player, Collection<ItemStack> incomingItems) {
         ItemStack[] slots = player.getInventory().getStorageContents();
         for (ItemStack incoming : incomingItems) {
            int count = incoming.getAmount();
            for (int i = 0; i < slots.length && count > 0; i++) {
               ItemStack stack = slots[i];
               if (stack == null || !stack.isSimilar(incoming)) continue;
               int add = Math.min(count, Math.max(0, stack.getMaxStackSize() - stack.getAmount()));
               slots[i] = stack.asQuantity(stack.getAmount() + add);
               count -= add;
            }
            if (count == 0) continue;
            int free = 0;
            while (free < slots.length && slots[free] != null && !slots[free].isEmpty()) free++;
            if (free == slots.length) return null;
            slots[free] = incoming.asQuantity(count);
         }
         return slots;
      }
   }

   private final class Session {

      final Offer[] sides;
      int seconds, revision;
      String issue;
      volatile boolean done;
      boolean remote, committing, success;

      synchronized void open(Offer o) {
         if (done) return;
         Player p = o.player;
         if (!p.isOnline() || !p.hasPermission("darkcore.trade") || !refund(p)) {
            end("§eOne player is unavailable or has items waiting for collection.");
            return;
         }
         draw(o);
         if (p.openInventory(o.gui) == null) {
            end("§eCould not open the trade window.");
            return;
         }
         o.opened = true;
         o.sound(Sound.BLOCK_AMETHYST_BLOCK_CHIME);
         if (sides[0].opened && sides[1].opened) monitor();
      }

      Session(Player a, Player b) {
         sides = new Offer[]{new Offer(a, b), new Offer(b, a)};
      }

      Offer side(Object player) { return sides[0].player.equals(player) ? sides[0] : sides[1]; }

      String names() { return "§b" + sides[0].player.getName() + " §8⇄ §6" + sides[1].player.getName(); }

      synchronized void inspect(CommandSender sender) {
         sender.sendMessage(PREFIX + names());
         for (Offer o : sides) sender.sendMessage("§f" + o.player.getName() + " §6$" + o.money + " §a" + o.xp
               + " XP §7" + (o.ready ? "Ready" : "Editing") + " " + o.items.values().stream()
               .map(i -> i.getAmount() + "× " + i.getType()).toList());
      }

      String fundsIssue() {
         for (Offer o : sides) {
            if (o.xp > 0 && Bukkit.isOwnedByCurrentRegion(o.player) && o.player.calculateTotalExperiencePoints() < o.xp)
               return o.player.getName() + " needs more XP";
            if (o.money > 0) {
               var economy = (EconomyModule)plugin.getModuleManager().get("economy").orElseThrow();
               var currency = economy.getCurrencies().get("money").orElse(null);
               if (currency == null) return "Money trading unavailable";
               if (economy.getService().getBalance(o.player.getUniqueId(), currency) < o.money)
                  return o.player.getName() + " needs more money";
            }
         }
         return null;
      }

      void draw() {
         if (issue == null && seconds == 0) issue = fundsIssue();
         for (Offer viewer : sides) onPlayer(viewer.player, () -> {
            synchronized (this) {
               if (!done && viewer.opened) draw(viewer);
            }
         });
      }

      void draw(Offer viewer) {
         viewer.displayedRevision = revision;
         Inventory gui = viewer.gui;
         var pane = icon(Material.GRAY_STAINED_GLASS_PANE, " ");
         for (int i = 0; i < 54; i++) gui.setItem(i, pane);
         for (int i = 4; i < 54; i += 9) gui.setItem(i, icon(Material.CYAN_STAINED_GLASS_PANE, " "));
         for (Offer o : sides) {
            int x = o == viewer ? 0 : 5;
            gui.setItem(x + 1, icon(Material.NAME_TAG, (x == 0 ? "§bYour offer §7• Click inventory stacks" : "§6" + o.player.getName() + "'s offer") + " §f" + o.items.size() + "/" + limit));
            var it = o.items.values().iterator();
            for (int i = 0; i < limit; i++) gui.setItem(x + 9 + i / 4 * 9 + i % 4, it.hasNext() ? it.next() : null);
            gui.setItem(x + 45, icon(Material.GOLD_NUGGET, "§6Money §f$" + o.money));
            gui.setItem(x + 46, icon(Material.EXPERIENCE_BOTTLE, "§aXP §f" + o.xp));
            gui.setItem(x + 48, o.ready ? icon(Material.LIME_CONCRETE, x == 0 ? "§aReady • Click to undo" : "§aReady")
                                        : icon(Material.RED_CONCRETE, x == 0 ? "§cClick to confirm" : "§eReviewing offer"));
         }
         gui.setItem(49, icon(Material.BARRIER, "§cCancel trade"));
         if (issue != null) {
            gui.setItem(40, icon(Material.RED_STAINED_GLASS_PANE, "§c⚠ " + issue));
            gui.setItem(48, icon(Material.RED_CONCRETE, "§c" + issue + " §7• Retry"));
         }
         if (seconds > 0) {
            ItemStack clock = icon(Material.CLOCK, "§eTrading in " + seconds + "s");
            clock.setAmount(seconds);
            for (int i = 0; i < 6 - seconds; i++) gui.setItem(40 - i * 9, icon(Material.LIME_STAINED_GLASS_PANE, " "));
            gui.setItem(4, clock);
         }
      }

      void reset() {
         issue = null;
         revision++;
         seconds = 0;
         for (Offer o : sides) o.ready = false;
      }

      synchronized void click(Offer o, int raw, int slot) {
         if (done || committing || o.displayedRevision != revision || raw < 0 || o.editing || !valid()) return;
         if (raw == 49) {
            end("§e" + o.player.getName() + " §7cancelled the trade.");
            return;
         }

         if (raw >= 54 && slot >= 0 && slot < 36) {
            ItemStack stack = o.player.getInventory().getItem(slot);
            if (stack == null || stack.isEmpty() || o.items.containsKey(slot)) return;
            if (o.items.size() >= limit) {
               o.player.sendMessage(PREFIX + "§eOffer full §8• §7Remove a stack before adding another.");
               return;
            }
            reset();
            o.items.put(slot, stack.clone());
            try {
               saveHeld(o);
            } catch (RuntimeException failure) {
               o.items.remove(slot);
               plugin.getLogger().log(java.util.logging.Level.WARNING, "Could not save trade stack", failure);
               issue = "This item could not be added safely";
               draw();
               return;
            }
            o.player.getInventory().setItem(slot, null);
         } else if (raw >= 9 && raw < 36 && raw % 9 < 4) {
            int index = (raw / 9 - 1) * 4 + raw % 9;
            if (index >= o.items.size()) return;
            int original = List.copyOf(o.items.keySet()).get(index);
            var inventory = o.player.getInventory();
            var item = o.items.get(original);
            reset();
            var current = inventory.getItem(original);
            if (current == null || current.isEmpty()) inventory.setItem(original, item.clone());
            else {
               var slots = Offer.pack(o.player, List.of(item));
               if (slots == null) {
                  issue = "Free inventory space to take this stack back";
                  draw();
                  return;
               }
               inventory.setStorageContents(slots);
            }
            o.items.remove(original);
            saveHeld(o);
         } else if (raw == 45 || raw == 46) {
            reset();
            o.editing = true;
            FoliaTasks.entity(plugin, o.player, () -> {
               if (!done) signs.open(o.player, List.of("", "^^^^^^^^", raw == 45 ? "Money (24k)" : "XP points", "0 to clear"),
                     lines -> input(o, raw == 45, lines));
            });
            int ticket = ++o.prompt;
            FoliaTasks.entityLater(plugin, o.player, () -> { if (o.prompt == ticket && o.editing) end("§eAmount entry timed out."); }, 1200);
         } else if (raw == 48 && !sides[0].editing && !sides[1].editing) {
            String warning = fundsIssue();
            issue = null;
            if (warning != null) {
               reset();
               issue = warning;
               draw();
               o.sound(Sound.BLOCK_NOTE_BLOCK_BASS);
               return;
            }
            if (o.ready) reset();
            else o.ready = true;
            if (sides[0].ready && sides[1].ready) {
               seconds = 5;
               tick(revision);
            }
         } else return;
         draw();
         o.sound(Sound.UI_BUTTON_CLICK);
      }

      synchronized void input(Offer o, boolean money, String[] lines) {
         if (done) return;
         reset();
         int amount = lines == null ? -1 : parseAmount(lines[0], money);
         if (amount < 0) issue = money ? "Use a whole amount, e.g. 24000 or 24k" : "Enter whole XP points";
         else {
            if (money) o.money = amount;
            else o.xp = amount;
         }
         draw();
         FoliaTasks.entity(plugin, o.player, () -> {
            if (!done) {
               o.editing = false;
               o.player.openInventory(o.gui);
            }
         });
      }

      boolean valid() {
         for (Offer o : sides) {
            Player p = o.player;
            if (!o.opened || active.get(p) != this || !p.isOnline()) return false;
            if (Bukkit.isOwnedByCurrentRegion(p) && (!p.isConnected() || p.isDead()
                  || (!o.editing && p.getOpenInventory().getTopInventory().getHolder() != o))) return false;
         }
         return true;
      }

      void monitor() {
         FoliaTasks.entityLater(plugin, sides[0].player, () -> {
            synchronized (this) {
               if (done) return;
               if (!valid()) {
                  end("§eA player left the trade.");
                  return;
               }
               monitor();
            }
         }, 5);
      }

      void tick(int ticket) {
         FoliaTasks.entityLater(plugin, sides[0].player, () -> {
            synchronized (this) {
               if (done || ticket != revision) return;
               if (!valid()) {
                  end("§eA player left the trade.");
               } else if (--seconds == 0) {
                  if (!Bukkit.isOwnedByCurrentRegion(sides[1].player)) {
                     remote = committing = true;
                     for (Offer o : sides) onPlayer(o.player, () -> prepare(o));
                     return;
                  }
                  String failure = exchange(sides[0], sides[1]);
                  if (failure == null) end(null);
                  else {
                     reset();
                     issue = failure;
                     draw();
                  }
               } else {
                  draw();
                  for (Offer o : sides) onPlayer(o.player, () -> { if (!done) o.sound(Sound.BLOCK_NOTE_BLOCK_HAT); });
                  tick(ticket);
               }
            }
         }, 20);
      }

      // Each region reserves only its own player's XP. Items are already held by the offer.
      synchronized void prepare(Offer o) {
         if (done || o.prepared) return;
         if (!valid() || !o.ready) {
            end("§eA player left the trade.");
            return;
         }
         Offer other = sides[0] == o ? sides[1] : sides[0];
         Player p = o.player;
         int xp = p.calculateTotalExperiencePoints();
         if (xp < o.xp || (long)xp - o.xp + other.xp > Integer.MAX_VALUE || Offer.pack(p, other.items.values()) == null) {
            end("§e" + p.getName() + " §7needs enough XP and space for this exchange.");
            return;
         }
         var data = p.getPersistentDataContainer();
         o.outgoing = data.get(heldItems, PersistentDataType.BYTE_ARRAY);
         if (!o.items.isEmpty() && o.outgoing == null) {
            end("§eCould not verify the held items.");
            return;
         }
         if (o.xp > 0) {
            data.set(heldXp, PersistentDataType.INTEGER, o.xp);
            p.setExperienceLevelAndProgress(xp - o.xp);
         }
         o.prepared = true;
         if (other.prepared) end(pay(sides[0], sides[1], () -> {}, () -> {}));
      }

      String exchange(Offer a, Offer b) {
         if (!a.ready || !b.ready) return "An offered stack changed.";
         var left = Offer.pack(a.player, b.items.values());
         var right = Offer.pack(b.player, a.items.values());
         if (left == null || right == null) return (left == null ? a : b).player.getName() + " needs more inventory space.";
         int x = a.player.calculateTotalExperiencePoints();
         int y = b.player.calculateTotalExperiencePoints();
         if (x < a.xp || y < b.xp) return (x < a.xp ? a : b).player.getName() + " needs more XP.";
         if ((long)x - a.xp + b.xp > Integer.MAX_VALUE || (long)y - b.xp + a.xp > Integer.MAX_VALUE)
            return "This would exceed the XP limit.";

         boolean swap = !a.items.isEmpty() || !b.items.isEmpty();
         var beforeA = a.player.getInventory().getStorageContents();
         var beforeB = b.player.getInventory().getStorageContents();
         return pay(a, b, () -> {
            if (swap) {
               a.player.getInventory().setStorageContents(left);
               b.player.getInventory().setStorageContents(right);
            }
            if (a.xp != b.xp) {
               a.player.setExperienceLevelAndProgress(x - a.xp + b.xp);
               b.player.setExperienceLevelAndProgress(y - b.xp + a.xp);
            }
         }, () -> {
            if (swap) {
               a.player.getInventory().setStorageContents(beforeA);
               b.player.getInventory().setStorageContents(beforeB);
            }
            if (a.xp != b.xp) {
               a.player.setExperienceLevelAndProgress(x);
               b.player.setExperienceLevelAndProgress(y);
            }
         });
      }

      String pay(Offer a, Offer b, Runnable apply, Runnable restore) {
         var economy = (EconomyModule)plugin.getModuleManager().get("economy").orElseThrow();
         var service = economy.getService();
         synchronized (service) {
            UUID from = a.player.getUniqueId(), to = b.player.getUniqueId();
            var currency = economy.getCurrencies().get("money").orElse(null);
            int delta = a.money - b.money;
            double first = 0, second = 0;
            if (a.money > 0 || b.money > 0) {
               if (currency == null) return "Money trading is unavailable.";
               first = service.getBalance(from, currency);
               second = service.getBalance(to, currency);
               if (first < a.money || second < b.money)
                  return (first < a.money ? a : b).player.getName() + " has insufficient funds.";
               if (!Double.isFinite(first) || !Double.isFinite(second)
                     || currency.clamp(first - delta) != first - delta || currency.clamp(second + delta) != second + delta
                     || Math.abs(first - (first - delta) - delta) > 0.000001
                     || Math.abs(second + delta - second - delta) > 0.000001) return "This payment exceeds a balance limit.";
            }
            boolean paying = false;
            try {
               apply.run();
               if (delta != 0) {
                  paying = true;
                  if (!service.transfer(delta > 0 ? from : to, delta > 0 ? to : from,
                        currency, Math.abs(delta), "Trade")) throw new IllegalStateException("Payment declined");
               }
               return null;
            } catch (RuntimeException failure) {
               plugin.getLogger().log(java.util.logging.Level.SEVERE, "Reverting trade " + from + " / " + to, failure);
               if (paying) {
                  service.getCache().put(from, currency.getId(), first, true);
                  service.getCache().put(to, currency.getId(), second, true);
               }
               restore.run();
               return "Transfer interrupted. The original offers were restored.";
            }
         }
      }

      synchronized void end(String reason) {
         if (done) return;
         done = true;
         revision++;
         success = reason == null;
         for (Offer o : sides) {
            Player p = o.player;
            onPlayer(p, () -> settle(o));
            Runnable finish = () -> {
               if (o.editing) signs.cancel(p.getUniqueId());
               if (p.getOpenInventory().getTopInventory().getHolder() == o) p.closeInventory();
               p.sendMessage(PREFIX + (success ? "§a✔ Exchange complete §8• " + names() : reason));
               if (success) p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
               else o.sound(Sound.BLOCK_CHEST_CLOSE);
            };
            if (plugin.isEnabled()) FoliaTasks.entity(plugin, p, finish);
            else if (Bukkit.isOwnedByCurrentRegion(p)) finish.run();
         }
      }

      synchronized void settle(Offer o) {
         Player p = o.player;
         if (!done || !active.remove(p, this)) return;
         var data = p.getPersistentDataContainer();
         if (success) {
            data.remove(heldItems);
            if (!remote) return;
            Offer other = sides[0] == o ? sides[1] : sides[0];
            if (other.outgoing != null) data.set(heldItems, PersistentDataType.BYTE_ARRAY, other.outgoing);
            data.set(heldXp, PersistentDataType.INTEGER, other.xp);
         }
         refund(p);
      }
   }
}
