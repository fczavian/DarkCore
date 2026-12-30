package me.better.darkcore.util;

import java.util.*;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class ActionMenu implements InventoryHolder {
   private final Inventory inventory;
   private final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();
   private final String permission;
   private Consumer<ItemStack> add;
   private boolean busy;

   public ActionMenu(String title, int size, String permission) {
      this.permission = permission;
      inventory = Bukkit.createInventory(this, size, title);
      fillFooter(size);
   }

   public ActionMenu(net.kyori.adventure.text.Component title, int size, String permission) {
      this.permission = permission;
      inventory = Bukkit.createInventory(this, size, title);
      fillFooter(size);
   }

   private void fillFooter(int size) {
      for (int i = size - 9; i < size; i++) button(i, Material.GRAY_STAINED_GLASS_PANE, " ", null);
   }

   public Inventory getInventory() { return inventory; }

   public void button(int slot, Material type, String name, Runnable click) {
      ItemStack item = new ItemStack(type);
      var meta = item.getItemMeta();
      meta.setDisplayName(name);
      item.setItemMeta(meta);
      inventory.setItem(slot, item);
      if (click != null) actions.put(slot, ignored -> click.run());
   }

   public void stack(int slot, ItemStack item, Consumer<ClickType> click) {
      inventory.setItem(slot, item.clone());
      actions.put(slot, click);
   }

   public void onAdd(Consumer<ItemStack> handler) { add = handler; }

   private boolean allowed(Player p) {
      return permission.equals("darkcore.duel") ? DarkGuards.allowedByDefault(p, permission) : p.hasPermission(permission);
   }

   public void open(Player p) {
      if (allowed(p)) p.openInventory(inventory);
   }

   public static void register(JavaPlugin plugin) {
      Bukkit.getPluginManager().registerEvents(new Listener() {
         @EventHandler
         public void drag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof ActionMenu) e.setCancelled(true);
         }

         @EventHandler
         public void click(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof ActionMenu menu)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || menu.busy || !menu.allowed(p)) return;
            ClickType type = e.getClick();
            if (type != ClickType.LEFT && type != ClickType.RIGHT) return;
            Consumer<ClickType> action = menu.actions.get(e.getRawSlot());
            if (menu.add != null && e.getClickedInventory() == p.getInventory() && e.getCurrentItem() != null) {
               ItemStack copy = e.getCurrentItem().clone();
               action = ignored -> menu.add.accept(copy);
            }
            if (action == null) return;
            var handler = action;
            menu.busy = true;
            FoliaTasks.entity(plugin, p, () -> {
               menu.busy = false;
               if (p.getOpenInventory().getTopInventory().getHolder() != menu || !menu.allowed(p)) return;
               p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
               handler.accept(type);
            });
         }
      }, plugin);
   }
}
