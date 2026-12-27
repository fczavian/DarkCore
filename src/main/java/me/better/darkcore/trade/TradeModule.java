package me.better.darkcore.trade;

import java.util.*;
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
import org.bukkit.inventory.*;

public final class TradeModule implements HuntModule, Listener, CommandExecutor {
   private final DarkCore plugin;
   private final SignPromptService signs;
   private final Map<Player, Session> active = new ConcurrentHashMap<>();
   private final Map<Player, Player> invitations = new ConcurrentHashMap<>();
   private int limit;

   public TradeModule(DarkCore plugin) {
      this.plugin = plugin;
      signs = new SignPromptService(plugin);
   }

   public String getName() { return "trade"; }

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
      for (Session session : List.copyOf(active.values())) session.end(false);
      signs.shutdown();
   }

   public synchronized boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player p)) return true;
      Player other = args.length == 0 ? invitations.get(p) : Bukkit.getPlayerExact(args[0]);
      if (args.length == 0 && other == null && p.getTargetEntity(6) instanceof Player target) {
         return onCommand(p, command, label, new String[]{target.getName()});
      }
      if (other == null || other == p || !Bukkit.isOwnedByCurrentRegion(other) || !p.canSee(other)
            || !other.canSee(p) || !other.hasPermission("darkcore.trade")) {
         p.sendMessage("§e/trade <nearby player> §7• Repeat each other's command to accept.");
      } else if (active.containsKey(p) || active.containsKey(other)) {
         p.sendMessage("§cOne of you is already trading.");
      } else if (invitations.remove(p, other)) {
         invitations.remove(other);
         Session session = new Session(other, p);
         for (Offer side : session.sides) active.put(side.player, session);
         session.draw();
         for (Offer side : session.sides) {
            if (session.done) break;
            side.player.openInventory(session.gui);
            side.sound(Sound.BLOCK_CHEST_OPEN);
         }
         session.monitor();
      } else if (invitations.putIfAbsent(other, p) == null) {
         p.sendMessage("§aTrade request sent to " + other.getName());
         other.sendMessage("§6" + p.getName() + " §ewants to trade. Type §f/trade " + p.getName() + " §ewithin 30s.");
         other.playSound(other.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1, 1);
         FoliaTasks.globalLater(plugin, () -> invitations.remove(other, p), 600);
      } else {
         p.sendMessage("§cThat player already has a pending request.");
      }
      return true;
   }

   @EventHandler
   public void quit(PlayerQuitEvent event) {
      Player p = event.getPlayer();
      invitations.remove(p);
      invitations.values().removeIf(p::equals);
      Session s = active.get(p);
      if (s != null) s.end(false);
   }

   @EventHandler
   public void close(InventoryCloseEvent event) {
      Session s = active.get(event.getPlayer());
      if (s != null && event.getInventory().equals(s.gui) && !s.side(event.getPlayer()).editing) s.end(false);
   }

   @EventHandler
   public void drag(InventoryDragEvent event) {
      if (event.getInventory().getHolder() instanceof Session) event.setCancelled(true);
   }

   @EventHandler
   public void click(InventoryClickEvent event) {
      if (!(event.getInventory().getHolder() instanceof Session s)) return;
      event.setCancelled(true);
      if (active.get(event.getWhoClicked()) != s) return;
      if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.SHIFT_LEFT) {
         s.click(s.side(event.getWhoClicked()), event.getRawSlot(), event.getSlot());
      }
   }

   private static ItemStack icon(Material material, String title) {
      ItemStack stack = new ItemStack(material);
      var meta = stack.getItemMeta();
      meta.setDisplayName(title);
      stack.setItemMeta(meta);
      return stack;
   }

   private static final class Offer {
      final Player player;
      final int offset;
      final Map<Integer, ItemStack> items = new LinkedHashMap<>();
      int money, xp;
      boolean ready;
      volatile boolean editing;
      volatile int prompt;

      Offer(Player player, int offset) {
         this.player = player;
         this.offset = offset;
      }

      void sound(Sound sound) { player.playSound(player.getLocation(), sound, 0.7f, 1.2f); }

      boolean unchanged() {
         return items.entrySet().stream().allMatch(e -> e.getValue().equals(player.getInventory().getItem(e.getKey())));
      }

      // Simulate the swap before touching either inventory.
      ItemStack[] receive(Offer other) {
         ItemStack[] slots = player.getInventory().getStorageContents();
         for (int i : items.keySet()) slots[i] = null;
         for (ItemStack incoming : other.items.values()) {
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

   private final class Session implements InventoryHolder {
      public Inventory getInventory() { return gui; }

      final Offer[] sides;
      final Inventory gui;
      int seconds, revision;
      volatile boolean done;

      Session(Player a, Player b) {
         sides = new Offer[]{new Offer(a, 0), new Offer(b, 5)};
         gui = Bukkit.createInventory(this, 54, "§3" + a.getName() + " §8⇄ §6" + b.getName());
      }

      Offer side(Object player) { return sides[0].player.equals(player) ? sides[0] : sides[1]; }

      void draw() {
         var pane = icon(Material.GRAY_STAINED_GLASS_PANE, " ");
         for (int i = 0; i < 54; i++) gui.setItem(i, pane);
         for (int i = 4; i < 54; i += 9) gui.setItem(i, icon(Material.CYAN_STAINED_GLASS_PANE, " "));
         for (Offer o : sides) {
            int x = o.offset;
            gui.setItem(x + 1, icon(Material.NAME_TAG, "§e" + o.player.getName() + " §7• Click stacks to offer"));
            var it = o.items.values().iterator();
            for (int i = 0; i < limit; i++) gui.setItem(x + 9 + i / 4 * 9 + i % 4, it.hasNext() ? it.next() : null);
            gui.setItem(x + 45, icon(Material.GOLD_NUGGET, "§6Money §f$" + o.money));
            gui.setItem(x + 46, icon(Material.EXPERIENCE_BOTTLE, "§aXP §f" + o.xp));
            gui.setItem(x + 48, o.ready ? icon(Material.LIME_CONCRETE, "§aReady • Click to undo")
                                        : icon(Material.RED_CONCRETE, "§cClick to confirm"));
         }
         if (seconds > 0) {
            ItemStack clock = icon(Material.CLOCK, "§eTrading in " + seconds + "s");
            clock.setAmount(seconds);
            for (int i = 0; i < 6 - seconds; i++) gui.setItem(40 - i * 9, icon(Material.LIME_STAINED_GLASS_PANE, " "));
            gui.setItem(49, clock);
         }
      }

      void reset() {
         revision++;
         seconds = 0;
         for (Offer o : sides) o.ready = false;
      }

      synchronized void click(Offer o, int raw, int slot) {
         if (done || raw < 0 || o.editing || !valid()) return;
         int local = raw - o.offset;
         if (raw >= 54 && slot >= 0 && slot < 36) {
            ItemStack stack = o.player.getInventory().getItem(slot);
            if (o.items.remove(slot) == null) {
               if (stack == null || stack.isEmpty() || o.items.size() >= limit) return;
               o.items.put(slot, stack.clone());
            }
            reset();
         } else if (local >= 9 && local < 36 && local % 9 < 4) {
            int index = (local / 9 - 1) * 4 + local % 9;
            if (index >= o.items.size()) return;
            o.items.remove(List.copyOf(o.items.keySet()).get(index));
            reset();
         } else if (local == 45 || local == 46) {
            reset();
            o.editing = true;
            FoliaTasks.entity(plugin, o.player, () -> {
               if (!done) signs.open(o.player, List.of("", "^^^^^^^^", local == 45 ? "Money" : "XP points", "0 to clear"),
                     lines -> input(o, local == 45, lines));
            });
            int ticket = ++o.prompt;
            FoliaTasks.entityLater(plugin, o.player, () -> { if (o.prompt == ticket && o.editing) end(false); }, 1200);
         } else if (local == 48 && !sides[0].editing && !sides[1].editing) {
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
         int amount = lines == null || !lines[0].matches("[0-9]{1,9}") ? 0 : Integer.parseInt(lines[0]);
         if (money) o.money = amount;
         else o.xp = amount;
         draw();
         FoliaTasks.entity(plugin, o.player, () -> {
            if (!done) {
               o.editing = false;
               o.player.openInventory(gui);
            }
         });
      }

      boolean valid() {
         for (Offer o : sides) {
            Player p = o.player;
            if (!Bukkit.isOwnedByCurrentRegion(p) || !p.isOnline() || p.isDead()
                  || (!o.editing && !p.getOpenInventory().getTopInventory().equals(gui))) return false;
         }
         return true;
      }

      void monitor() {
         FoliaTasks.entityLater(plugin, sides[0].player, () -> {
            synchronized (this) {
               if (done) return;
               if (!valid()) {
                  end(false);
                  return;
               }
               for (Offer o : sides) {
                  if (!o.unchanged()) {
                     o.items.clear();
                     reset();
                     draw();
                  }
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
                  end(false);
               } else if (--seconds == 0) {
                  end(exchange(sides[0], sides[1]));
               } else {
                  draw();
                  for (Offer o : sides) o.sound(Sound.BLOCK_NOTE_BLOCK_HAT);
                  tick(ticket);
               }
            }
         }, 20);
      }

      boolean exchange(Offer a, Offer b) {
         if (!a.ready || !b.ready || !a.unchanged() || !b.unchanged()) return false;
         var left = a.receive(b);
         var right = b.receive(a);
         if (left == null || right == null) return false;
         int x = a.player.calculateTotalExperiencePoints();
         int y = b.player.calculateTotalExperiencePoints();
         if (x < a.xp || y < b.xp || (long)x - a.xp + b.xp > Integer.MAX_VALUE
               || (long)y - b.xp + a.xp > Integer.MAX_VALUE) return false;
         if ((a.money > 0 || b.money > 0) && !pay(a, b)) return false;
         a.player.getInventory().setStorageContents(left);
         b.player.getInventory().setStorageContents(right);
         if (a.xp != b.xp) {
            a.player.setExperienceLevelAndProgress(x - a.xp + b.xp);
            b.player.setExperienceLevelAndProgress(y - b.xp + a.xp);
         }
         return true;
      }

      boolean pay(Offer a, Offer b) {
         var economy = (EconomyModule)plugin.getModuleManager().get("economy").orElseThrow();
         var currency = economy.getCurrencies().get("money").orElse(null);
         if (currency == null) return false;
         var service = economy.getService();
         synchronized (service) {
            UUID from = a.player.getUniqueId(), to = b.player.getUniqueId();
            double x = service.getBalance(from, currency), y = service.getBalance(to, currency);
            int delta = a.money - b.money;
            if (x < a.money || y < b.money || currency.clamp(x - delta) != x - delta
                  || currency.clamp(y + delta) != y + delta) return false;
            if (delta == 0) return true;
            if (x - delta == x || y + delta == y) return false;
            return service.transfer(delta > 0 ? from : to, delta > 0 ? to : from,
                  currency, Math.abs(delta), "Trade");
         }
      }

      synchronized void end(boolean success) {
         if (done) return;
         done = true;
         gui.clear();
         for (Offer o : sides) {
            Player p = o.player;
            active.remove(p, this);
            Runnable finish = () -> {
               if (p.getOpenInventory().getTopInventory().equals(gui)) p.closeInventory();
               p.sendMessage(success ? "§a✔ Trade completed." : "§cTrade cancelled. §7Check items, space and balances.");
               o.sound(success ? Sound.ENTITY_PLAYER_LEVELUP : Sound.BLOCK_CHEST_CLOSE);
            };
            if (plugin.isEnabled()) FoliaTasks.entity(plugin, p, finish);
            else if (Bukkit.isOwnedByCurrentRegion(p)) finish.run();
         }
      }
   }
}
