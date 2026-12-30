package me.better.darkcore.chats;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.*;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.regex.Pattern;
import me.better.darkcore.util.ActionMenu;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.PublicItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ChatPreviews implements TabExecutor {
   private static final Pattern TOKEN = Pattern.compile("(?i)\\[(item|ec|inv|inventory|inv/inventory|ping)\\]");
   private static final Pattern MARKER = Pattern.compile("[\\uE100-\\uE103]");
   private static final String PERMISSION = "darkcore.chats.preview";
   private record Preview(UUID owner, Component title, ItemStack[] items, ItemStack container, long expires) {}
   private final Map<String, Preview> links = Collections.synchronizedMap(new LinkedHashMap<>());
   private final ScheduledTask cleanup;
   private volatile boolean active = true;

   ChatPreviews(ChatsModule module) {
      cleanup = FoliaTasks.globalTimer(module.getPlugin(), () ->
         links.values().removeIf(link -> link.expires() <= System.currentTimeMillis()), 200, 200);
   }

   void stop() {
      cleanup.cancel();
      synchronized (links) { active = false; links.clear(); }
   }

   public void revoke(UUID owner) {
      links.values().removeIf(link -> link.owner().equals(owner));
   }

   public static boolean contains(String raw) { return TOKEN.matcher(raw).find(); }

   // A one-character marker survives per-character gradient chat colors.
   static String mark(String raw) {
      var matcher = TOKEN.matcher(MARKER.matcher(raw).replaceAll(""));
      StringBuilder out = new StringBuilder();
      for (int n=0; n<5 && matcher.find(); n++) {
         String marker = switch (matcher.group(1).toLowerCase(Locale.ROOT)) {
            case "item" -> "\uE100";
            case "ec" -> "\uE101";
            case "ping" -> "\uE103";
            default -> "\uE102";
         };
         matcher.appendReplacement(out, marker);
      }
      return matcher.appendTail(out).toString();
   }

   public Component render(Player sender, String message, java.util.function.Function<String,Component> format) {
      if (!active) return Component.empty();
      String marked = mark(message);
      var parts = new HashMap<String,Component>();
      MARKER.matcher(marked).results().map(match -> match.group()).distinct()
         .forEach(key -> parts.put(key, share(sender, key.charAt(0))));
      return expand(format.apply(marked), parts);
   }

   static Component expand(Component message, Map<String,Component> parts) {
      return message.replaceText(config -> config.match(MARKER)
         .replacement((match, original) -> parts.getOrDefault(match.group(), original.build())));
   }

   static Component ping(int ms) {
      var color = ms < 100 ? NamedTextColor.GREEN : ms < 200 ? NamedTextColor.YELLOW : NamedTextColor.RED;
      return Component.text("[", NamedTextColor.GRAY).append(Component.text(ms + " ms", color))
         .append(Component.text("]"));
   }

   static int pageSize(int slots, int page) {
      int remaining = slots - page*45;
      return Math.clamp((remaining+8)/9, 1, 5)*9 + 9;
   }

   private static ItemStack[] contents(ItemStack source) {
      var bundle = source.getData(DataComponentTypes.BUNDLE_CONTENTS);
      var box = source.getData(DataComponentTypes.CONTAINER);
      boolean shulker = source.getType().name().endsWith("SHULKER_BOX");
      if (bundle == null && !shulker && !source.getType().name().endsWith("BUNDLE")) return null;
      List<ItemStack> stacks = bundle != null ? bundle.contents() : box != null ? box.contents() : List.of();
      var result = new ItemStack[Math.max(shulker ? 27 : 9, stacks.size())];
      for (int i=0; i<stacks.size(); i++) result[i] = PublicItem.copy(stacks.get(i));
      return result;
   }

   private Component share(Player p, char kind) {
      if (kind == '\uE103') return ping(p.getPing());
      var inv = p.getInventory();
      Component title;
      Component label;
      ItemStack[] items;
      ItemStack container = null;
      if (kind == '\uE100') {
         ItemStack source = inv.getItemInMainHand();
         ItemStack held = PublicItem.copy(source);
         if (held == null) return Component.text("[Empty hand]", NamedTextColor.GRAY);
         items = contents(source);
         if (items == null) {
            items = new ItemStack[9];
            items[4] = held;
         } else container = held;
         title = PublicItem.title(source);
         label = Component.text("[" + (held.getAmount() > 1 ? held.getAmount() + "× " : ""))
            .append(title).append(Component.text("]")).hoverEvent(held.asHoverEvent());
      } else {
         if (kind == '\uE101') {
            title = Component.text("Ender Chest");
            var chest = p.getEnderChest().getContents();
            items = new ItemStack[27];
            for (int i=0; i<Math.min(27, chest.length); i++) items[i] = PublicItem.copy(chest[i]);
         } else {
            title = Component.text("Inventory");
            items = new ItemStack[45];
            items[1] = PublicItem.copy(inv.getHelmet());
            items[2] = PublicItem.copy(inv.getChestplate());
            items[3] = PublicItem.copy(inv.getLeggings());
            items[4] = PublicItem.copy(inv.getBoots());
            items[7] = PublicItem.copy(inv.getItemInOffHand());
            ItemStack[] storage = inv.getStorageContents();
            for (int i=0; i<36; i++) items[i<9 ? i+36 : i] = PublicItem.copy(storage[i]);
         }
         long filled = Arrays.stream(items).filter(Objects::nonNull).count();
         label = Component.text("[").append(title).append(Component.text("]"))
            .hoverEvent(Component.text(p.getName() + " • ", NamedTextColor.AQUA).append(title)
               .append(Component.text("\n" + filled + " occupied slots • Click to view", NamedTextColor.GRAY)));
      }
      String id = UUID.randomUUID().toString();
      synchronized (links) {
         if (!active) return Component.empty();
         if (links.size() >= 256) links.remove(links.keySet().iterator().next());
         links.put(id, new Preview(p.getUniqueId(), Component.text(p.getName() + " • ", NamedTextColor.DARK_GRAY).append(title), items, container, System.currentTimeMillis()+120000));
      }
      return label.color(NamedTextColor.AQUA).clickEvent(ClickEvent.runCommand("/darkcore:chatpreview " + id));
   }

   @Override public boolean onCommand(CommandSender sender, Command cmd, String alias, String[] args) {
      if (!(sender instanceof Player player) || !player.hasPermission(PERMISSION)) return true;
      open(player, args.length == 1 ? args[0] : "", 0);
      return true;
   }

   private void open(Player player, String id, int page) {
      Preview link = links.get(id);
      Player owner = link == null ? null : Bukkit.getPlayer(link.owner());
      if (owner == null || !player.canSee(owner) || link.expires() <= System.currentTimeMillis()) {
         player.sendMessage("§7This preview is no longer available.");
         return;
      }
      int slots = link.items().length;
      int size = pageSize(slots, page);
      String suffix = slots > 45 ? " • " + (page+1) + "/" + ((slots+44)/45) : "";
      var menu = new ActionMenu(link.title().append(Component.text(suffix)), size, PERMISSION);
      int filled = 0;
      for (int i=0; i<45 && page*45+i<slots; i++) {
         var stack = link.items()[page*45+i];
         if (stack == null) continue;
         menu.stack(i, stack, null);
         filled++;
      }
      if (link.container() != null) {
         menu.stack(size-6, link.container(), null);
         if (filled == 0) menu.button(size-4, Material.PAPER, "§7Empty container", null);
      }
      if (page > 0) menu.button(size-9, Material.ARROW, "§ePrevious", () -> open(player, id, page-1));
      if ((page+1)*45 < slots) menu.button(size-1, Material.ARROW, "§eNext", () -> open(player, id, page+1));
      menu.button(size-5, Material.BARRIER, "§cClose", player::closeInventory);
      menu.open(player);
   }

   @Override public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
      return List.of();
   }
}
