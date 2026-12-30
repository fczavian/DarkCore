package me.better.darkcore.crates;

import me.better.darkcore.util.ActionMenu;
import me.better.darkcore.util.ItemSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class CrateEditor {
   private static final String ADMIN = "darkcore.crate.admin";
   private final CrateModule module;

   CrateEditor(CrateModule module) { this.module = module; }

   void command(Player p, String[] args) {
      if (args.length == 1 && args[0].equalsIgnoreCase("manage")) { select(p, 0); return; }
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

   private void select(Player p, int page) {
      var crates = module.getRegistry().getAll().keySet().stream().sorted().toList();
      var menu = new ActionMenu("§8Manage crates • " + (page+1), 54, ADMIN);
      for (int i=0; i<45 && page*45+i<crates.size(); i++) {
         String name = crates.get(page*45+i);
         menu.button(i, Material.ENDER_CHEST, "§6§l" + name, () -> refresh(p, name, 0));
      }
      if (crates.isEmpty()) menu.button(22, Material.PAPER, "§eCreate a crate with /crate create <name>", null);
      if (page>0) menu.button(45, Material.ARROW, "§ePrevious", () -> select(p, page-1));
      if ((page+1)*45<crates.size()) menu.button(53, Material.ARROW, "§eNext", () -> select(p, page+1));
      menu.button(49, Material.BARRIER, "§cClose", p::closeInventory);
      menu.open(p);
   }

   private boolean current(Player p, CrateDefinition crate) {
      if (!p.hasPermission(ADMIN)) return false;
      if (module.getRegistry().get(crate.getName()).orElse(null) == crate) return true;
      p.sendMessage("§eRewards changed. Review the updated list.");
      refresh(p, crate.getName(), 0);
      return false;
   }

   private void details(Player p, CrateDefinition crate, int index, ItemStack original, String chance) {
      if (!current(p, crate)) return;
      int page = index / 45;
      var menu = new ActionMenu("§8Reward #" + index + " • " + crate.getName(), 36, ADMIN);
      String rarity = crate.getRarityName(crate.getRewards().get(index));
      menu.stack(4, original, null);
      menu.button(10, Material.CHEST, "§aTake a copy", () -> {
         if (!current(p, crate)) return;
         int slot = p.getInventory().firstEmpty();
         if (slot < 0) { p.sendMessage("§eFree one inventory slot first."); return; }
         p.getInventory().setItem(slot, original.clone());
         p.sendMessage("§aReward copied to your inventory.");
      });
      menu.button(12, Material.AMETHYST_SHARD, "§dRarity §8• §f" + (rarity.isBlank() ? "Unrated" : rarity), () -> {
         var picker = new ActionMenu("§8Choose rarity", 27, ADMIN);
         String[] choices = {"common", "uncommon", "rare", "epic", "legendary", "mythic"};
         Material[] icons = {Material.COAL, Material.IRON_INGOT, Material.DIAMOND, Material.AMETHYST_SHARD, Material.GOLD_INGOT, Material.NETHER_STAR};
         for (int i=0; i<choices.length; i++) {
            String value = choices[i];
            picker.button(10+i, icons[i], "§b" + value, () -> update(p, crate, index, value, null));
         }
         picker.button(16, Material.OAK_SIGN, "§eCustom rarity ID", () -> prompt(p, crate, index, true));
         picker.button(22, Material.ARROW, "§eBack", () -> details(p, crate, index, original, chance));
         picker.open(p);
      });
      if (!module.getConfig().isSelection(crate.getName()))
         menu.button(14, Material.GOLD_NUGGET, "§6Edit chance §8• §f" + chance, () -> prompt(p, crate, index, false));
      else menu.button(14, Material.PAPER, "§7Players choose this reward", null);
      menu.button(16, Material.HOPPER, "§bMove §8• §fSelect a destination", () -> open(p, crate, page, index));
      menu.button(27, Material.ARROW, "§eBack", () -> refresh(p, crate.getName(), page));
      menu.button(35, Material.RED_CONCRETE, "§cRemove reward…", () -> {
         var confirm = new ActionMenu("§8Remove reward #" + index + "?", 27, ADMIN);
         confirm.stack(13, original, null);
         confirm.button(11, Material.ARROW, "§eCancel", () -> details(p, crate, index, original, chance));
         confirm.button(15, Material.RED_CONCRETE, "§cConfirm removal", () -> {
            change(p, crate, index, -1, null);
            refresh(p, crate.getName(), page);
         });
         confirm.open(p);
      });
      menu.open(p);
   }

   private void prompt(Player p, CrateDefinition crate, int index, boolean rarity) {
      module.rewardSigns.open(p, java.util.List.of("", "^^^^^^^^", rarity ? "Rarity ID" : "Chance %", rarity ? "e.g. exotic" : "e.g. 12.5"), lines ->
         me.better.darkcore.util.FoliaTasks.entity(module.getPlugin(), p, () -> {
            if (lines == null || lines[0].isBlank()) { refresh(p, crate.getName(), index/45); return; }
            String input = lines[0].trim().toLowerCase(java.util.Locale.ROOT);
            if (rarity && input.matches("[a-z0-9_-]{1,32}")) update(p, crate, index, input, null);
            else if (!rarity && input.matches("[0-9]{1,3}([.][0-9]{1,6})?%?"))
               update(p, crate, index, null, Double.parseDouble(input.replace("%", "")));
            else {
               p.sendMessage("§cInvalid value. Enter a rarity ID or a percentage such as 12.5.");
               refresh(p, crate.getName(), index/45);
            }
         }));
   }

   private void update(Player p, CrateDefinition crate, int index, String rarity, Double percent) {
      if (!current(p, crate)) return;
      try {
         module.getRegistry().settings(crate, index, rarity, percent);
         p.sendMessage("§aReward settings saved.");
      } catch (IllegalArgumentException invalid) {
         p.sendMessage("§eUse 0 to under 100% with other rewards. A sole weighted reward must remain at 100%.");
      } catch (Exception failure) {
         module.getPlugin().getLogger().warning("Reward update failed: " + failure);
         p.sendMessage("§cCould not save the reward. Reopen the editor.");
      }
      refresh(p, crate.getName(), index/45);
   }

   private void open(Player p, CrateDefinition crate, int page, int selected) {
      String name = crate.getName();
      var menu = new ActionMenu("§8Rewards §6" + name + " §8• " + (page + 1), 54, "darkcore.crate.admin");
      var list = crate.getRewards();
      double total = list.stream().mapToDouble(crate::getChance).sum();
      for (int i = 0; i < 45 && page * 45 + i < list.size(); i++) {
         int index = page * 45 + i;
         String encoded = list.get(index);
         ItemStack item;
         try { item = ItemSerializer.deserialize(encoded); }
         catch (RuntimeException invalid) {
            menu.button(i, Material.BARRIER, "§cUnreadable reward #" + index, null);
            continue;
         }
         if (item == null || item.isEmpty()) { menu.button(i, Material.BARRIER, "§cInvalid reward #" + index, null); continue; }
         String chance = module.getConfig().isSelection(name) ? "Player choice" :
            String.format(java.util.Locale.ROOT, "%.2f%%", total > 0 ? 100 * crate.getChance(encoded)/total : 0);
         String rarity = crate.getRarityName(encoded);
         var display = item.clone();
         display.editMeta(meta -> {
            var lore = meta.hasLore() ? new java.util.ArrayList<>(meta.getLore()) : new java.util.ArrayList<String>();
            lore.add("§8#" + index + " §7• §6" + chance + " §7• §f" + (rarity.isBlank() ? "Unrated" : rarity));
            lore.add(selected < 0 ? "§bClick to manage" : "§eClick to move here");
            meta.setLore(lore);
         });
         menu.stack(i, display, click -> {
            if (selected < 0) { details(p, crate, index, item, chance); return; }
            if (selected != index) change(p, crate, selected, index, null);
            refresh(p, name, page);
         });
      }
      menu.onAdd(item -> {
         change(p, crate, -1, selected < 0 ? list.size() : selected, item);
         refresh(p, name, page);
      });
      if (page > 0) menu.button(45, Material.ARROW, "§ePrevious", () -> open(p, crate, page - 1, selected));
      menu.button(47, Material.CHEST, "§bPreview", () -> module.getRegistry().get(name).ifPresent(c -> module.getPreviewGui().open(p, c)));
      menu.button(49, Material.HOPPER, selected < 0 ? "§aClick inventory to copy §7• Click reward to edit" :
         "§e#" + selected + " §7• Click destination or insert from inventory", null);
      menu.button(51, Material.COMPASS, selected < 0 ? "§bAll crates" : "§eCancel move", () -> {
         if (selected < 0) select(p, 0);
         else refresh(p, name, page);
      });
      if ((page+1)*45 < list.size()) menu.button(53, Material.ARROW, "§eNext", () -> open(p, crate, page + 1, selected));
      menu.open(p);
   }
}
