package me.better.darkcore.crates;

import me.better.darkcore.util.ActionMenu;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class CrateEditor {
   private final CrateModule module;

   CrateEditor(CrateModule module) { this.module = module; }

   void command(Player p, String[] args) {
      int base = args[0].equalsIgnoreCase("add") && args.length > 1 && args[1].equalsIgnoreCase("item") ? 2 : 1;
      var crate = base < args.length ? module.getRegistry().get(args[base]).orElse(null) : null;
      if (crate == null) {
         p.sendMessage("§e/crate manage <crate> §7• §f/crate additem <crate> <hand|material|@id> [position]");
         return;
      }
      try {
         switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "manage" -> open(p, crate, 0, -1);
            case "removeitem" -> change(p, crate, position(args[2]), -1, null);
            case "moveitem" -> change(p, crate, position(args[2]), position(args[3]), null);
            default -> {
               String name = args.length > base + 1 ? args[base + 1] : "hand";
               Material type = Material.matchMaterial(name);
               ItemStack stack = name.equalsIgnoreCase("hand") ? p.getInventory().getItemInMainHand().clone()
                  : type != null && type.isItem() ? new ItemStack(type) : null;
               int to = args.length > base + 2 ? position(args[base + 2]) : crate.getRewards().size();
               if (name.startsWith("@") || type == null && !name.equalsIgnoreCase("hand")) {
                  if (crate.getRewards().size() >= module.getConfig().getMaxRewardsPerCrate()) throw new IllegalArgumentException();
                  try {
                     module.getRegistry().activate(crate, name.replaceFirst("^@", ""), to);
                     p.sendMessage("§aSaved configured reward §f" + name);
                  } catch (Exception ex) {
                     p.sendMessage("§cCould not add this item. §7Check the ID, position and whether it is already active.");
                  }
               } else change(p, crate, -1, to, stack);
            }
         }
      } catch (IllegalArgumentException | IndexOutOfBoundsException invalid) {
         p.sendMessage("§cUse reward positions starting at 0. §7/crate manage " + crate.getName());
      }
   }

   private int position(String text) {
      int index = Integer.parseInt(text);
      if (index < 0) throw new IllegalArgumentException();
      return index;
   }

   private void change(Player p, CrateDefinition crate, int from, int to, ItemStack stack) {
      if (from < 0 && crate.getRewards().size() >= module.getConfig().getMaxRewardsPerCrate()) {
         p.sendMessage("§cThis crate is full.");
         return;
      }
      try {
         module.getRegistry().change(crate, from, to, stack);
         p.sendMessage("§6✦ §f" + crate.getName() + " §7• §aRewards saved");
      } catch (Exception ex) {
         p.sendMessage("§cNo changes saved. §7Check the item, position and current crate.");
         module.getPlugin().getLogger().warning("Crate edit failed: " + ex);
      }
   }

   private void refresh(Player p, String name, int page) {
      module.getRegistry().get(name).ifPresentOrElse(c -> open(p, c, Math.min(page, Math.max(0, c.getRewards().size()-1)/45), -1), p::closeInventory);
   }

   private void open(Player p, CrateDefinition crate, int page, int selected) {
      String name = crate.getName();
      var menu = new ActionMenu("§8Rewards §6" + name + " §8• " + (page + 1), 54, "darkcore.crate.admin");
      var list = crate.getRewards();
      for (int i = 0; i < 45 && page * 45 + i < list.size(); i++) {
         int index = page * 45 + i;
         ItemStack item = ItemSerializer.deserialize(list.get(index));
         menu.stack(i, item == null ? new ItemStack(Material.BARRIER) : item, click -> {
            if (selected >= 0 && selected != index) {
               change(p, crate, selected, index, null);
               refresh(p, name, page);
            } else open(p, crate, page, selected == index ? -1 : index);
         });
      }
      menu.onAdd(item -> {
         change(p, crate, -1, selected < 0 ? list.size() : selected, item);
         refresh(p, name, page);
      });
      if (page > 0) menu.button(45, Material.ARROW, "§ePrevious", () -> open(p, crate, page - 1, selected));
      menu.button(47, Material.CHEST, "§bPreview", () -> module.getRegistry().get(name).ifPresent(c -> module.getPreviewGui().open(p, c)));
      menu.button(49, Material.HOPPER, selected < 0 ? "§aClick inventory to copy §7• Select reward to move" :
         "§e#" + selected + " §7• Click destination or insert from inventory", null);
      if (selected >= 0) menu.button(51, Material.BARRIER, "§cRemove reward #" + selected, () -> {
         change(p, crate, selected, -1, null);
         refresh(p, name, page);
      });
      if ((page+1)*45 < list.size()) menu.button(53, Material.ARROW, "§eNext", () -> open(p, crate, page + 1, selected));
      menu.open(p);
   }
}
