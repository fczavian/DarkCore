package me.better.darkcore.invrestore;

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
import org.bukkit.persistence.PersistentDataType;

public final class InventoryRestoreModule implements HuntModule, Listener, TabExecutor {
   private static final List<String> TYPES = List.of("death", "save", "undo");
   private static final String TAG = "§8[§bInventory§8] §f";
   private final DarkCore plugin;

   public InventoryRestoreModule(DarkCore plugin) { this.plugin = plugin; }
   public String getName() { return "invrestore"; }

   public void enable() {
      for (String name : List.of("invsave", "invview", "invrestore")) plugin.getCommand(name).setExecutor(this);
      Bukkit.getPluginManager().registerEvents(this, plugin);
   }

   public void disable() { HandlerList.unregisterAll(this); }

   private NamespacedKey key(String type) { return new NamespacedKey(plugin, "inventory_" + type); }

   private byte[] capture(Player p) {
      byte[] items = ItemStack.serializeItemsAsBytes(p.getInventory().getContents());
      return ByteBuffer.allocate(8 + items.length).putLong(System.currentTimeMillis()).put(items).array();
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void death(PlayerDeathEvent e) {
      Player p = e.getEntity();
      if (e.getKeepInventory() || p.getInventory().isEmpty()) return;
      p.getPersistentDataContainer().set(key("death"), PersistentDataType.BYTE_ARRAY, capture(p));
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

   @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
      if (!(sender instanceof Player staff) || !cmd.testPermission(staff)) return true;
      boolean save = cmd.getName().equals("invsave");
      int index = save ? 0 : 1;
      if (args.length < index || args.length > index+1) return false;
      String type = save ? "save" : args[0].toLowerCase(Locale.ROOT);
      if (!TYPES.contains(type)) return false;
      Player target = args.length == index ? staff : Bukkit.getPlayerExact(args[index]);
      if (target == null || !staff.canSee(target)) {
         staff.sendMessage(TAG + "§cChoose an online player.");
         return true;
      }
      target.getScheduler().run(plugin, task -> {
         var data = target.getPersistentDataContainer();
         if (save) {
            if (busy(target)) { tell(staff, "§eWait until the player is available."); return; }
            data.set(key(type), PersistentDataType.BYTE_ARRAY, capture(target));
            tell(staff, "§aSaved §f" + target.getName() + "§a’s inventory.");
            plugin.getLogger().info(staff.getName() + " saved inventory of " + target.getUniqueId());
            return;
         }
         byte[] bytes = data.get(key(type), PersistentDataType.BYTE_ARRAY);
         if (bytes == null) { tell(staff, "§eNo " + type + " snapshot for " + target.getName() + "."); return; }
         try {
            ItemStack[] items = ItemStack.deserializeItemsFromBytes(Arrays.copyOfRange(bytes, 8, bytes.length));
            if (items.length != target.getInventory().getSize()) throw new IllegalArgumentException("Slot count mismatch");
            FoliaTasks.entity(plugin, staff, () -> preview(staff, target, cmd, type, bytes, items));
         } catch (RuntimeException ex) {
            plugin.getLogger().warning("Cannot load inventory of " + target.getUniqueId() + ": " + ex);
            tell(staff, "§cSnapshot unreadable. Inventory unchanged.");
         }
      }, () -> tell(staff, "§cPlayer disconnected."));
      return true;
   }

   private void preview(Player staff, Player target, Command cmd, String type, byte[] bytes, ItemStack[] items) {
      var menu = new ActionMenu("§8" + target.getName() + " • " + type, 54, cmd.getPermission());
      for (int i=0; i<items.length; i++)
         if (items[i] != null && !items[i].isEmpty()) menu.stack(i, items[i], null);
      menu.button(45, Material.BARRIER, "§cClose", staff::closeInventory);
      menu.button(49, Material.CLOCK, "§e" + Instant.ofEpochMilli(ByteBuffer.wrap(bytes).getLong()), null);
      if (cmd.getName().equals("invrestore")) {
         menu.button(53, Material.LIME_CONCRETE, "§aConfirm §8• §fReplace " + target.getName() + "’s inventory", () -> {
            staff.closeInventory();
            if (!cmd.testPermission(staff) || !staff.canSee(target)) return;
            if (target.getScheduler().run(plugin, task -> restore(staff, target, type, bytes, items),
                  () -> tell(staff, "§cPlayer disconnected.")) == null) tell(staff, "§cPlayer disconnected.");
         });
      }
      menu.open(staff);
   }

   private void restore(Player staff, Player target, String type, byte[] expected, ItemStack[] items) {
      var data = target.getPersistentDataContainer();
      if (!staff.isOnline() || busy(target) || target.getOpenInventory().getType() != InventoryType.CRAFTING
            && target.getOpenInventory().getType() != InventoryType.CREATIVE) {
         tell(staff, "§ePlayer unavailable. Close open menus and finish any trade or duel first.");
         return;
      }
      if (!Arrays.equals(expected, data.get(key(type), PersistentDataType.BYTE_ARRAY))) {
         tell(staff, "§eSnapshot changed or already used. Open a new preview.");
         return;
      }
      var inventory = target.getInventory();
      var previous = inventory.getContents();
      byte[] backup = capture(target);
      try {
         inventory.setContents(items);
         data.set(key("undo"), PersistentDataType.BYTE_ARRAY, backup);
         if (!type.equals("undo")) data.remove(key(type));
      } catch (RuntimeException error) {
         inventory.setContents(previous);
         plugin.getLogger().severe("Inventory restore failed for " + target.getUniqueId() + ": " + error);
         tell(staff, "§cRestore failed. Previous inventory reapplied.");
         return;
      }
      plugin.getLogger().info(staff.getName() + " restored " + type + " inventory of " + target.getUniqueId());
      target.playSound(target.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);
      target.sendMessage(TAG + "§aYour inventory was restored by §f" + staff.getName() + "§a.");
      if (staff != target) tell(staff, "§aRestored inventory for §f" + target.getName() + "§a.");
   }

   @Override public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
      if (!(sender instanceof Player p) || !cmd.testPermissionSilent(p)) return List.of();
      int index = cmd.getName().equals("invsave") ? 0 : 1;
      if (index == 1 && args.length == 1) return TYPES.stream().filter(t -> t.startsWith(args[0])).toList();
      if (args.length != index+1) return List.of();
      return Bukkit.getOnlinePlayers().stream().filter(p::canSee).map(Player::getName)
         .filter(n -> n.regionMatches(true, 0, args[index], 0, args[index].length())).toList();
   }
}
