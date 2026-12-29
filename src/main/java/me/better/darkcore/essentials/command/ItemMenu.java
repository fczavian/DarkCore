package me.better.darkcore.essentials.command;

import java.util.*;
import me.better.darkcore.DarkCore;
import me.better.darkcore.util.ActionMenu;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.sign.SignPromptService;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

public final class ItemMenu implements Listener {
   private static final String PERM = "darkcore.essentials.item";
   private static SignPromptService signs;
   private static VoucherStore vouchers;
   private final Set<UUID> redeeming = java.util.concurrent.ConcurrentHashMap.newKeySet();

   public static void register(DarkCore plugin) {
      vouchers = new VoucherStore(plugin.getDataFolder().toPath().resolve("vouchers"));
      Bukkit.getPluginManager().registerEvents(new SneakEffect(), plugin);
      signs = new SignPromptService(plugin);
      Bukkit.getPluginManager().registerEvents(signs, plugin);
      Bukkit.getPluginManager().registerEvents(new ItemMenu(), plugin);
   }

   public static void stop() { if (signs != null) signs.shutdown(); }

   private static NamespacedKey key(String side) {
      return new NamespacedKey(DarkCore.getInstance(), "use_" + side);
   }

   static void bind(Player p, ItemStack item, String[] args) {
      if (!p.hasPermission(PERM)) return;
      if (args.length < 2 || !args[0].matches("(?i)left|right")) {
         p.sendMessage("§e/item cmds <left|right> [admin|player] <command> §7• §fclear to remove");
         return;
      }
      String side = args[0].toLowerCase(Locale.ROOT);
      var token = key("voucher_" + side);
      if (args.length == 2 && args[1].equalsIgnoreCase("clear")) {
         item.editMeta(meta -> {
            meta.getPersistentDataContainer().remove(token);
            meta.getPersistentDataContainer().remove(key(side));
         });
         p.sendMessage("§aRemoved the " + side + "-click binding from this item.");
         return;
      }
      boolean admin = args[1].equalsIgnoreCase("admin") || args[1].equalsIgnoreCase("console");
      if (admin && !p.hasPermission("darkcore.essentials.item.admin")) {
         p.sendMessage("§cYou cannot issue console vouchers.");
         return;
      }
      if (item.getType().name().endsWith("_SPEAR")) {
         p.sendMessage("§eSpears use their normal controls.");
         return;
      }
      var data = item.getItemMeta().getPersistentDataContainer();
      if (data.has(key("voucher_left")) || data.has(key("voucher_right"))) {
         p.sendMessage("§eClear the existing voucher binding before issuing a new one.");
         return;
      }
      int first = admin || args[1].equalsIgnoreCase("player") ? 2 : 1;
      String command = String.join(" ", Arrays.copyOfRange(args, first, args.length)).trim().replaceFirst("^/", "");
      if (command.isBlank() || command.chars().anyMatch(Character::isISOControl) || lookup(command) == null) {
         p.sendMessage("§cEnter a registered command and its arguments.");
         return;
      }
      try {
         UUID id = vouchers.issue(new VoucherStore.Binding(item.getType().name(), side, admin, command));
         item.editMeta(meta -> {
            var tags = meta.getPersistentDataContainer();
            tags.remove(key("left"));
            tags.remove(key("right"));
            tags.set(token, PersistentDataType.STRING, id.toString());
         });
         DarkCore.getInstance().getLogger().info(p.getName() + " issued " + (admin ? "console" : "player") + " voucher " + id);
         p.sendMessage("§aVoucher bound §8• §f" + side + " click §8• §e" + (admin ? "Console" : "Player"));
      } catch (java.io.IOException ex) {
         DarkCore.getInstance().getLogger().severe("Voucher issue failed: " + ex);
         p.sendMessage("§cCould not save voucher. Item unchanged.");
      }
   }

   private static org.bukkit.command.Command lookup(String command) {
      return Bukkit.getCommandMap().getCommand(command.split(" ", 2)[0].toLowerCase(Locale.ROOT));
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void use(PlayerInteractEvent event) {
      if (event.getHand() != EquipmentSlot.HAND || !event.hasItem() || event.useItemInHand() == Event.Result.DENY) return;
      String side = switch (event.getAction()) {
         case RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK -> "right";
         case LEFT_CLICK_AIR, LEFT_CLICK_BLOCK -> "left";
         default -> null;
      };
      ItemStack item = event.getItem();
      if (side == null || !item.hasItemMeta() || item.getType().name().endsWith("_SPEAR")) return;
      var tags = item.getItemMeta().getPersistentDataContainer();
      var token = key("voucher_" + side);
      String value = tags.has(token, PersistentDataType.STRING) ? tags.get(token, PersistentDataType.STRING) : null;
      Player p = event.getPlayer();
      if (value == null) {
         if (tags.has(key(side))) {
            event.setCancelled(true);
            p.sendMessage("§eThis legacy item needs a new voucher ID. Contact staff.");
         }
         return;
      }
      event.setCancelled(true);
      if (p.getGameMode() == GameMode.SPECTATOR || p.isDead()) return;
      var inventory = p.getInventory();
      if (redeeming.contains(p.getUniqueId()) || !item.equals(inventory.getItemInMainHand())) return;
      var plugin = DarkCore.getInstance();
      UUID id;
      try { id = UUID.fromString(value); }
      catch (IllegalArgumentException badId) { p.sendMessage("§cInvalid voucher."); return; }
      try {
         var binding = vouchers.read(id, item.getType().name(), side);
         if (binding == null) { p.sendMessage("§cVoucher binding missing or invalid. Contact staff."); return; }
         String name = p.getName();
         if (!name.matches("[a-zA-Z0-9_.-]+")) { p.sendMessage("§cUnsupported player name."); return; }
         String command = binding.command().replace("%player%", name);
         var registered = lookup(command);
         if (registered == null || !registered.testPermissionSilent(binding.console() ? Bukkit.getConsoleSender() : p)) {
            p.sendMessage("§eCommand unavailable or permission denied. Voucher kept.");
            return;
         }
         UUID playerId = p.getUniqueId();
         if (!redeeming.add(playerId)) return;
         Runnable release = () -> redeeming.remove(playerId);
         if (p.getScheduler().run(plugin, task -> release.run(), release) == null) {
            release.run();
            return;
         }
         ItemStack remaining = item.clone();
         remaining.setAmount(item.getAmount()-1);
         inventory.setItemInMainHand(remaining.isEmpty() ? null : remaining);
         plugin.getLogger().info(name + " claimed voucher " + id);
         Runnable dispatch = () -> {
            try {
               if (binding.console()) {
                  if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command))
                     throw new IllegalStateException("Console dispatch rejected");
               } else p.chat("/" + command);
            } catch (RuntimeException error) {
               plugin.getLogger().severe("Check voucher " + id + " claimed by " + name + ": " + error);
               FoliaTasks.entity(plugin, p, () -> p.sendMessage("§cCommand failed. Contact staff with voucher ID §f" + id));
            }
         };
         if (binding.console()) Bukkit.getGlobalRegionScheduler().execute(plugin, dispatch);
         else dispatch.run();
      } catch (java.io.IOException ex) {
         plugin.getLogger().severe("Voucher storage error " + id + ": " + ex);
         p.sendMessage("§cVoucher storage unavailable. Try again later.");
      }
   }

   static void open(Player p, ItemCommand editor) {
      var menu = new ActionMenu("§8Item studio §3• §8Main hand", 36, PERM);
      ItemStack original = p.getInventory().getItemInMainHand().clone();
      if (original.getType().isAir()) return;
      menu.stack(4, original, ignored -> {});
      String[] labels = {"Rename • & colors", "Add lore", "Enchant • sharpness 5", "Effect • jump_boost 1", "Remove effect • name", "Left command", "Right command", "Repair", "List effects", "Clear left", "Clear right", "Clear effects"};
      Material[] icons = {Material.NAME_TAG, Material.WRITABLE_BOOK, Material.ENCHANTED_BOOK, Material.POTION,
         Material.MILK_BUCKET, Material.IRON_SWORD, Material.LEVER, Material.ANVIL, Material.BOOK, Material.RED_DYE, Material.RED_DYE, Material.BARRIER};
      String[] actions = {"rename", "lore add", "enchant", "customeffect add", "customeffect remove",
         "click left", "click right", "repair", "customeffect list", "click left clear", "click right clear", "customeffect clear"};
      for (int i = 0; i < labels.length; i++) {
         int id = i;
         menu.button(10 + i + (i >= 6 ? 3 : 0), icons[i], "§b" + labels[i], () -> {
            if (id >= 7) apply(p, editor, original, actions[id]);
            else signs.open(p, List.of("", "", "", ""), lines -> {
               String value = lines == null ? "" : String.join(" ", lines).trim();
               FoliaTasks.entity(DarkCore.getInstance(), p, () -> {
                  if (!value.isBlank()) apply(p, editor, original, actions[id] + " " + value);
                  else open(p, editor);
               });
            });
         });
      }
      menu.button(31, Material.OAK_DOOR, "§eDone", p::closeInventory);
      menu.open(p);
   }

   private static void apply(Player p, ItemCommand editor, ItemStack original, String action) {
      ItemStack held = p.getInventory().getItemInMainHand();
      if (!p.hasPermission(PERM) || !held.equals(original)) {
         p.sendMessage("§cThe held item changed. Reopen /item gui.");
         return;
      }
      editor.edit(p, held, action.split(" +"));
      open(p, editor);
   }
}
