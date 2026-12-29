package me.better.darkcore.essentials.command;

import com.google.common.collect.Multimap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.service.ItemCustomEffectService;
import me.better.darkcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class ItemCommand implements CommandExecutor, TabCompleter {
   private final EssentialsModule module;
   private static final List<String> SUBCOMMANDS = Arrays.asList(
      "rename",
      "lore",
      "type",
      "amount",
      "damage",
      "repair",
      "unbreakable",
      "glow",
      "enchant",
      "unenchant",
      "unenchantall",
      "cmd",
      "skull",
      "flags",
      "hidetooltip",
      "hideall",
      "maxstacksize",
      "maxdurability",
      "armortrim",
      "potioneffect",
      "gui", "click", "cmds", "customeffect",
      "attribute"
   );
   private static final List<String> BOOLEANS = Arrays.asList("true", "false");
   private static final List<String> SLOT_NAMES = Arrays.asList("any", "mainhand", "offhand", "hand", "head", "chest", "legs", "feet", "armor");
   private static final List<String> OPERATION_NAMES = Arrays.asList("add", "percent", "multiply");

   public ItemCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(this.module.getMessages().get("player-only"));
         return true;
      } else if (args.length < 1) {
         for (String line : this.module.getMessages().getLines("item-help", Map.of())) {
            player.sendMessage(line);
         }

         return true;
      } else {
         ItemStack item = player.getInventory().getItemInMainHand();
         if (item != null && !item.getType().isAir()) {
            edit(player, item, args);
            return true;
         } else {
            player.sendMessage(this.module.getMessages().get("item-no-item"));
            return true;
         }
      }
   }

   /** Apply the same editor to a detached crate reward or the held stack. */
   public void edit(Player player, ItemStack item, String[] args) {
      ItemMeta meta = item.getItemMeta();
      String sub = args[0].toLowerCase();
      String[] rest = Arrays.copyOfRange(args, 1, args.length);
      switch (sub) {
         case "gui":
            if (item.equals(player.getInventory().getItemInMainHand())) ItemMenu.open(player, this);
            break;
         case "cmds":
         case "click":
            ItemMenu.bind(player, item, rest);
            break;
         case "rename":
            this.rename(player, item, meta, rest);
            break;
         case "lore":
            this.lore(player, item, meta, rest);
            break;
         case "type":
            this.type(player, item, rest);
            break;
         case "amount":
            this.amount(player, item, rest);
            break;
         case "damage":
            this.damage(player, item, meta, rest);
            break;
         case "repair":
            this.repair(player, item, meta);
            break;
         case "unbreakable":
            this.unbreakable(player, item, meta, rest);
            break;
         case "glow":
            this.glow(player, item, meta);
            break;
         case "enchant":
            this.enchant(player, item, rest);
            break;
         case "unenchant":
            this.unenchant(player, item, rest);
            break;
         case "unenchantall":
            this.unenchantall(player, item);
            break;
         case "cmd":
            this.cmd(player, item, meta, rest);
            break;
         case "skull":
            this.skull(player, item, rest);
            break;
         case "flags":
            this.flags(player, item, meta, rest);
            break;
         case "hidetooltip":
            this.hidetooltip(player, item, meta, rest);
            break;
         case "hideall":
            this.hideall(player, item, meta, rest);
            break;
         case "maxstacksize":
            this.maxstacksize(player, item, meta, rest);
            break;
         case "maxdurability":
            this.maxdurability(player, item, meta, rest);
            break;
         case "armortrim":
            this.armortrim(player, item, meta, rest);
            break;
         case "potioneffect":
            this.potioneffect(player, item, meta, rest);
            break;
         case "customeffect":
            this.customeffect(player, item, meta, rest);
            break;
         case "attribute":
         case "attributes":
         case "attr":
            this.attribute(player, item, meta, rest);
            break;
         default:
            for (String line : this.module.getMessages().getLines("item-help", Map.of())) {
               player.sendMessage(line);
            }
      }

   }

   private void rename(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-rename-usage"));
      } else if (args[0].equalsIgnoreCase("reset")) {
         meta.setDisplayName(null);
         item.setItemMeta(meta);
         player.sendMessage(this.module.getMessages().get("item-rename-reset"));
      } else {
         String name = ColorUtil.color(String.join(" ", args));
         meta.setDisplayName(name);
         item.setItemMeta(meta);
         player.sendMessage(this.module.getMessages().get("item-rename-set", Map.of("%name%", name)));
      }
   }

   private void lore(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-lore-usage"));
      } else {
         List<String> current = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
         String var6 = args[0].toLowerCase();
         switch (var6) {
            case "add":
               if (args.length < 2) {
                  player.sendMessage(this.module.getMessages().get("item-lore-usage"));
                  return;
               }

               current.add(ColorUtil.color(this.joinFrom(args, 1)));
               meta.setLore(current);
               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-lore-added"));
               break;
            case "set":
               if (args.length < 3) {
                  player.sendMessage(this.module.getMessages().get("item-lore-usage"));
                  return;
               }

               int lineNum = this.parseIntOrDefault(args[1], -1);
               if (lineNum < 1 || lineNum > current.size() + 1) {
                  player.sendMessage(this.module.getMessages().get("item-lore-invalid-line"));
                  return;
               }

               String text = ColorUtil.color(this.joinFrom(args, 2));
               if (lineNum == current.size() + 1) {
                  current.add(text);
               } else {
                  current.set(lineNum - 1, text);
               }

               meta.setLore(current);
               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-lore-set", Map.of("%line%", String.valueOf(lineNum))));
               break;
            case "remove":
               if (args.length < 2) {
                  player.sendMessage(this.module.getMessages().get("item-lore-usage"));
                  return;
               }

               int lineNumx = this.parseIntOrDefault(args[1], -1);
               if (lineNumx < 1 || lineNumx > current.size()) {
                  player.sendMessage(this.module.getMessages().get("item-lore-invalid-line"));
                  return;
               }

               current.remove(lineNumx - 1);
               meta.setLore(current);
               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-lore-removed", Map.of("%line%", String.valueOf(lineNumx))));
               break;
            case "reset":
            case "clear":
               meta.setLore(null);
               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-lore-cleared"));
               break;
            case "list":
               if (current.isEmpty()) {
                  player.sendMessage(this.module.getMessages().get("item-lore-list-empty"));
                  return;
               }

               player.sendMessage(this.module.getMessages().get("item-lore-list-header"));

               for (int i = 0; i < current.size(); i++) {
                  player.sendMessage(this.module.getMessages().get("item-lore-list-entry", Map.of("%line%", String.valueOf(i + 1), "%text%", current.get(i))));
               }
               break;
            default:
               player.sendMessage(this.module.getMessages().get("item-lore-usage"));
         }
      }
   }

   private void type(Player player, ItemStack item, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-type-usage"));
      } else {
         Material material = Material.matchMaterial(args[0]);
         if (material == null) {
            player.sendMessage(this.module.getMessages().get("item-type-invalid", Map.of("%material%", args[0])));
         } else if (material.isAir()) {
            player.sendMessage(this.module.getMessages().get("item-type-air"));
         } else {
            item.setType(material);
            player.sendMessage(this.module.getMessages().get("item-type-set", Map.of("%material%", material.name())));
         }
      }
   }

   private void amount(Player player, ItemStack item, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-amount-usage"));
      } else {
         int amount = this.parseIntOrDefault(args[0], -1);
         if (amount >= 1 && amount <= item.getType().getMaxStackSize()) {
            item.setAmount(amount);
            player.sendMessage(this.module.getMessages().get("item-amount-set", Map.of("%amount%", String.valueOf(amount))));
         } else {
            player.sendMessage(this.module.getMessages().get("item-amount-invalid"));
         }
      }
   }

   private void damage(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-damage-usage"));
      } else if (meta instanceof Damageable damageable && item.getType().getMaxDurability() > 0) {
         int value = this.parseIntOrDefault(args[0], -1);
         if (value >= 0 && value <= item.getType().getMaxDurability()) {
            damageable.setDamage(value);
            item.setItemMeta(damageable);
            player.sendMessage(this.module.getMessages().get("item-damage-set", Map.of("%value%", String.valueOf(value))));
         } else {
            player.sendMessage(this.module.getMessages().get("item-damage-invalid"));
         }
      } else {
         player.sendMessage(this.module.getMessages().get("item-damage-not-damageable"));
      }
   }

   private void repair(Player player, ItemStack item, ItemMeta meta) {
      if (meta instanceof Damageable damageable && item.getType().getMaxDurability() > 0) {
         damageable.setDamage(0);
         item.setItemMeta(damageable);
         player.sendMessage(this.module.getMessages().get("item-repair-success"));
      } else {
         player.sendMessage(this.module.getMessages().get("repair-not-repairable"));
      }
   }

   private void unbreakable(Player player, ItemStack item, ItemMeta meta, String[] args) {
      Boolean explicit = args.length >= 1 ? this.parseBooleanOrNull(args[0]) : null;
      boolean now = explicit != null ? explicit : !meta.isUnbreakable();
      meta.setUnbreakable(now);
      item.setItemMeta(meta);
      player.sendMessage(this.module.getMessages().get(now ? "item-unbreakable-enabled" : "item-unbreakable-disabled"));
   }

   private void glow(Player player, ItemStack item, ItemMeta meta) {
      Enchantment glowEnchant = this.matchEnchant("luck_of_the_sea");
      if (glowEnchant != null) {
         boolean has = meta.hasEnchant(glowEnchant) && meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS);
         if (has) {
            meta.removeEnchant(glowEnchant);
            meta.removeItemFlags(new ItemFlag[]{ItemFlag.HIDE_ENCHANTS});
            item.setItemMeta(meta);
            player.sendMessage(this.module.getMessages().get("item-glow-disabled"));
         } else {
            meta.addEnchant(glowEnchant, 1, true);
            meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ENCHANTS});
            item.setItemMeta(meta);
            player.sendMessage(this.module.getMessages().get("item-glow-enabled"));
         }
      }
   }

   private void enchant(Player player, ItemStack item, String[] args) {
      if (args.length < 2) {
         player.sendMessage(this.module.getMessages().get("item-enchant-usage"));
      } else {
         Enchantment enchantment = this.matchEnchant(args[0]);
         if (enchantment == null) {
            player.sendMessage(this.module.getMessages().get("item-enchant-invalid", Map.of("%value%", args[0])));
         } else {
            int level = this.parseIntOrDefault(args[1], -1);
            int maxLevel = this.module.getConfig().getItemMaxEnchantLevel();
            if (level >= 1 && level <= maxLevel) {
               item.addUnsafeEnchantment(enchantment, level);
               player.sendMessage(
                  this.module.getMessages().get("item-enchant-added", Map.of("%enchant%", enchantment.getKey().getKey(), "%level%", String.valueOf(level)))
               );
            } else {
               player.sendMessage(this.module.getMessages().get("item-enchant-level-invalid", Map.of("%max%", String.valueOf(maxLevel))));
            }
         }
      }
   }

   private void unenchant(Player player, ItemStack item, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-unenchant-usage"));
      } else {
         Enchantment enchantment = this.matchEnchant(args[0]);
         if (enchantment != null && item.getEnchantments().containsKey(enchantment)) {
            item.removeEnchantment(enchantment);
            player.sendMessage(this.module.getMessages().get("item-enchant-removed", Map.of("%enchant%", enchantment.getKey().getKey())));
         } else {
            player.sendMessage(this.module.getMessages().get("item-enchant-none"));
         }
      }
   }

   private void unenchantall(Player player, ItemStack item) {
      for (Enchantment enchantment : new ArrayList<>(item.getEnchantments().keySet())) {
         item.removeEnchantment(enchantment);
      }

      player.sendMessage(this.module.getMessages().get("item-unenchantall-success"));
   }

   private void cmd(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-cmd-usage"));
      } else if (args[0].equalsIgnoreCase("reset")) {
         meta.setCustomModelData(null);
         item.setItemMeta(meta);
         player.sendMessage(this.module.getMessages().get("item-cmd-reset"));
      } else {
         int value = this.parseIntOrDefault(args[0], Integer.MIN_VALUE);
         if (value == Integer.MIN_VALUE) {
            player.sendMessage(this.module.getMessages().get("item-cmd-invalid"));
         } else {
            meta.setCustomModelData(value);
            item.setItemMeta(meta);
            player.sendMessage(this.module.getMessages().get("item-cmd-set", Map.of("%value%", String.valueOf(value))));
         }
      }
   }

   private void skull(Player player, ItemStack item, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-skull-usage"));
      } else {
         OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
         if (!target.hasPlayedBefore() && !target.isOnline()) {
            player.sendMessage(this.module.getMessages().get("item-skull-not-found", Map.of("%player%", args[0])));
         } else {
            item.setType(Material.PLAYER_HEAD);
            if (item.getItemMeta() instanceof SkullMeta skullMeta) {
               skullMeta.setOwningPlayer(target);
               item.setItemMeta(skullMeta);
            }

            player.sendMessage(this.module.getMessages().get("item-skull-set", Map.of("%player%", target.getName() != null ? target.getName() : args[0])));
         }
      }
   }

   private void flags(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 2) {
         player.sendMessage(this.module.getMessages().get("item-flags-usage"));
      } else {
         ItemFlag flag;
         try {
            flag = ItemFlag.valueOf(args[1].toUpperCase());
         } catch (IllegalArgumentException var7) {
            player.sendMessage(this.module.getMessages().get("item-flags-invalid", Map.of("%flag%", args[1])));
            return;
         }

         if (args[0].equalsIgnoreCase("add")) {
            meta.addItemFlags(new ItemFlag[]{flag});
            item.setItemMeta(meta);
            player.sendMessage(this.module.getMessages().get("item-flags-added", Map.of("%flag%", flag.name())));
         } else if (args[0].equalsIgnoreCase("remove")) {
            meta.removeItemFlags(new ItemFlag[]{flag});
            item.setItemMeta(meta);
            player.sendMessage(this.module.getMessages().get("item-flags-removed", Map.of("%flag%", flag.name())));
         } else {
            player.sendMessage(this.module.getMessages().get("item-flags-usage"));
         }
      }
   }

   private void hidetooltip(Player player, ItemStack item, ItemMeta meta, String[] args) {
      Boolean explicit = args.length >= 1 ? this.parseBooleanOrNull(args[0]) : null;
      boolean now = explicit != null ? explicit : !meta.isHideTooltip();
      meta.setHideTooltip(now);
      item.setItemMeta(meta);
      player.sendMessage(this.module.getMessages().get(now ? "item-hidetooltip-enabled" : "item-hidetooltip-disabled"));
   }

   private void hideall(Player player, ItemStack item, ItemMeta meta, String[] args) {
      Boolean explicit = args.length >= 1 ? this.parseBooleanOrNull(args[0]) : null;
      boolean now = explicit != null ? explicit : !meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS);
      if (now) {
         meta.addItemFlags(ItemFlag.values());
      } else {
         meta.removeItemFlags(ItemFlag.values());
      }

      item.setItemMeta(meta);
      player.sendMessage(this.module.getMessages().get(now ? "item-hideall-enabled" : "item-hideall-disabled"));
   }

   private void maxstacksize(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-maxstacksize-usage"));
      } else if (args[0].equalsIgnoreCase("reset")) {
         meta.setMaxStackSize(null);
         item.setItemMeta(meta);
         player.sendMessage(this.module.getMessages().get("item-maxstacksize-reset"));
      } else {
         int value = this.parseIntOrDefault(args[0], -1);
         if (value >= 1 && value <= 99) {
            meta.setMaxStackSize(value);
            item.setItemMeta(meta);
            player.sendMessage(this.module.getMessages().get("item-maxstacksize-set", Map.of("%amount%", String.valueOf(value))));
         } else {
            player.sendMessage(this.module.getMessages().get("item-maxstacksize-invalid"));
         }
      }
   }

   private void maxdurability(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-maxdurability-usage"));
      } else if (meta instanceof Damageable damageable) {
         if (args[0].equalsIgnoreCase("reset")) {
            damageable.setMaxDamage(null);
            item.setItemMeta(damageable);
            player.sendMessage(this.module.getMessages().get("item-maxdurability-reset"));
         } else {
            int value = this.parseIntOrDefault(args[0], -1);
            if (value < 1) {
               player.sendMessage(this.module.getMessages().get("item-maxdurability-invalid"));
            } else {
               damageable.setMaxDamage(value);
               item.setItemMeta(damageable);
               player.sendMessage(this.module.getMessages().get("item-maxdurability-set", Map.of("%amount%", String.valueOf(value))));
            }
         }
      } else {
         player.sendMessage(this.module.getMessages().get("item-maxdurability-not-damageable"));
      }
   }

   private void armortrim(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (meta instanceof ArmorMeta armorMeta) {
         if (args.length < 1) {
            player.sendMessage(this.module.getMessages().get("item-armortrim-usage"));
         } else if (args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("clear")) {
            armorMeta.setTrim(null);
            item.setItemMeta(armorMeta);
            player.sendMessage(this.module.getMessages().get("item-armortrim-reset"));
         } else if (args.length < 2) {
            player.sendMessage(this.module.getMessages().get("item-armortrim-usage"));
         } else {
            TrimPattern pattern = (TrimPattern)Registry.TRIM_PATTERN.get(NamespacedKey.minecraft(args[0].toLowerCase()));
            if (pattern == null) {
               player.sendMessage(this.module.getMessages().get("item-armortrim-invalid-pattern", Map.of("%value%", args[0])));
            } else {
               TrimMaterial material = (TrimMaterial)Registry.TRIM_MATERIAL.get(NamespacedKey.minecraft(args[1].toLowerCase()));
               if (material == null) {
                  player.sendMessage(this.module.getMessages().get("item-armortrim-invalid-material", Map.of("%value%", args[1])));
               } else {
                  armorMeta.setTrim(new ArmorTrim(material, pattern));
                  item.setItemMeta(armorMeta);
                  player.sendMessage(
                     this.module.getMessages().get("item-armortrim-set", Map.of("%pattern%", args[0].toLowerCase(), "%material%", args[1].toLowerCase()))
                  );
               }
            }
         }
      } else {
         player.sendMessage(this.module.getMessages().get("item-armortrim-not-armor"));
      }
   }

   private void potioneffect(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-potioneffect-usage"));
      } else if (!(meta instanceof PotionMeta) && !(meta instanceof SuspiciousStewMeta)) {
         player.sendMessage(this.module.getMessages().get("item-potioneffect-not-potion"));
      } else {
         String var5 = args[0].toLowerCase();
         switch (var5) {
            case "clear":
               if (meta instanceof PotionMeta potionMeta) {
                  potionMeta.clearCustomEffects();
               } else {
                  ((SuspiciousStewMeta)meta).clearCustomEffects();
               }

               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-potioneffect-cleared"));
               break;
            case "remove":
               if (args.length < 2) {
                  player.sendMessage(this.module.getMessages().get("item-potioneffect-usage"));
                  return;
               }

               PotionEffectType typex = this.matchEffect(args[1]);
               if (typex == null) {
                  player.sendMessage(this.module.getMessages().get("item-potioneffect-invalid-effect", Map.of("%value%", args[1])));
                  return;
               }

               if (meta instanceof PotionMeta potionMeta) {
                  potionMeta.removeCustomEffect(typex);
               } else {
                  ((SuspiciousStewMeta)meta).removeCustomEffect(typex);
               }

               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-potioneffect-removed", Map.of("%effect%", args[1].toLowerCase())));
               break;
            case "add":
               if (args.length < 3) {
                  player.sendMessage(this.module.getMessages().get("item-potioneffect-usage"));
                  return;
               }

               PotionEffectType type = this.matchEffect(args[1]);
               int durationSeconds = this.parseIntOrDefault(args[2], -1);
               int amplifier = args.length >= 4 ? Math.max(0, this.parseIntOrDefault(args[3], 0)) : 0;
               if (type == null) {
                  player.sendMessage(this.module.getMessages().get("item-potioneffect-invalid-effect", Map.of("%value%", args[1])));
                  return;
               }

               if (durationSeconds < 1) {
                  player.sendMessage(this.module.getMessages().get("item-potioneffect-usage"));
                  return;
               }

               PotionEffect effect = new PotionEffect(type, durationSeconds * 20, amplifier);
               if (meta instanceof PotionMeta potionMeta) {
                  potionMeta.addCustomEffect(effect, true);
               } else {
                  ((SuspiciousStewMeta)meta).addCustomEffect(effect, true);
               }

               item.setItemMeta(meta);
               player.sendMessage(
                  this.module
                     .getMessages()
                     .get(
                        "item-potioneffect-added",
                        Map.of("%effect%", args[1].toLowerCase(), "%amplifier%", String.valueOf(amplifier), "%duration%", String.valueOf(durationSeconds))
                     )
               );
               break;
            default:
               player.sendMessage(this.module.getMessages().get("item-potioneffect-usage"));
         }
      }
   }

   private void customeffect(Player player, ItemStack item, ItemMeta meta, String[] args) {
      if (args.length < 1) {
         player.sendMessage(this.module.getMessages().get("item-customeffect-usage"));
      } else {
         ItemCustomEffectService service = this.module.getItemCustomEffectService();
         String var6 = args[0].toLowerCase();
         switch (var6) {
            case "sneak":
               SneakEffect.edit(player, item, meta, args);
               break;
            case "list":
               boolean hasSneak = SneakEffect.describe(player, meta);
               Map<PotionEffectType, Integer> effects = service.getEffects(meta);
               if (effects.isEmpty()) {
                  if (!hasSneak) player.sendMessage(this.module.getMessages().get("item-customeffect-none"));
                  return;
               }

               player.sendMessage(this.module.getMessages().get("item-customeffect-list-header"));
               effects.forEach(
                  (typex, amplifierx) -> player.sendMessage(
                     this.module
                        .getMessages()
                        .get("item-customeffect-list-entry", Map.of("%effect%", typex.getKey().getKey(), "%amplifier%", String.valueOf(amplifierx)))
                  )
               );
               break;
            case "clear":
               SneakEffect.clear(meta);
               service.clearEffects(meta);
               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-customeffect-cleared"));
               break;
            case "remove":
               if (args.length < 2) {
                  player.sendMessage(this.module.getMessages().get("item-customeffect-usage"));
                  return;
               }

               PotionEffectType type = this.matchEffect(args[1]);
               if (type == null) {
                  player.sendMessage(this.module.getMessages().get("item-customeffect-invalid-effect", Map.of("%value%", args[1])));
                  return;
               }

               service.removeEffect(meta, type);
               item.setItemMeta(meta);
               player.sendMessage(this.module.getMessages().get("item-customeffect-removed", Map.of("%effect%", args[1].toLowerCase())));
               break;
            case "add":
               if (args.length < 2) {
                  player.sendMessage(this.module.getMessages().get("item-customeffect-usage"));
                  return;
               }

               PotionEffectType addType = this.matchEffect(args[1]);
               if (addType == null) {
                  player.sendMessage(this.module.getMessages().get("item-customeffect-invalid-effect", Map.of("%value%", args[1])));
                  return;
               }

               int amplifier = args.length >= 3 ? Math.max(0, this.parseIntOrDefault(args[2], 0)) : 0;
               service.addEffect(meta, addType, amplifier);
               item.setItemMeta(meta);
               player.sendMessage(
                  this.module.getMessages().get("item-customeffect-added", Map.of("%effect%", args[1].toLowerCase(), "%amplifier%", String.valueOf(amplifier)))
               );
               break;
            default:
               player.sendMessage(this.module.getMessages().get("item-customeffect-usage"));
         }
      }
   }

   private Enchantment matchEnchant(String input) {
      try {
         NamespacedKey key = NamespacedKey.minecraft(input.toLowerCase());
         return (Enchantment)Registry.ENCHANTMENT.get(key);
      } catch (Exception var3) {
         return null;
      }
   }

   private PotionEffectType matchEffect(String input) {
      try {
         return (PotionEffectType)Registry.EFFECT.get(NamespacedKey.minecraft(input.toLowerCase()));
      } catch (Exception var3) {
         return null;
      }
   }

   private Boolean parseBooleanOrNull(String input) {
      if (input.equalsIgnoreCase("true")) {
         return true;
      } else {
         return input.equalsIgnoreCase("false") ? false : null;
      }
   }

   private String joinFrom(String[] args, int from) {
      return String.join(" ", Arrays.copyOfRange(args, from, args.length));
   }

   private int parseIntOrDefault(String input, int fallback) {
      try {
         return Integer.parseInt(input);
      } catch (NumberFormatException var4) {
         return fallback;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 0) {
         return new ArrayList<>();
      } else if (args.length == 1) {
         String partial = args[0].toLowerCase();
         return SUBCOMMANDS.stream().filter(s -> s.startsWith(partial)).collect(Collectors.toList());
      } else {
         String sub = args[0].toLowerCase();
         String partial = args[args.length - 1].toLowerCase();

         return switch (sub) {
            case "type" -> args.length == 2 ? this.materialNames(partial) : List.of();
            case "enchant", "unenchant" -> args.length == 2 ? this.enchantNames(partial) : List.of();
            case "flags" -> {
               switch (args.length) {
                  case 2:
                     yield this.filterPrefix(List.of("add", "remove"), partial);
                  case 3:
                     yield this.filterPrefix(this.itemFlagNames(), partial);
                  default:
                     yield List.of();
               }
            }
            case "hidetooltip", "hideall", "unbreakable" -> args.length == 2 ? this.filterPrefix(BOOLEANS, partial) : List.of();
            case "maxstacksize", "maxdurability" -> args.length == 2 ? this.filterPrefix(List.of("reset"), partial) : List.of();
            case "cmd" -> args.length == 2 ? this.filterPrefix(List.of("reset"), partial) : List.of();
            case "rename" -> args.length == 2 ? this.filterPrefix(List.of("reset"), partial) : List.of();
            case "armortrim" -> {
               switch (args.length) {
                  case 2:
                     yield this.trimPatternNames(partial);
                  case 3:
                     yield this.trimMaterialNames(partial);
                  default:
                     yield List.of();
               }
            }
            case "skull" -> args.length == 2 ? this.onlinePlayerNames(partial) : List.of();
            case "potioneffect" -> {
               switch (args.length) {
                  case 2:
                     yield this.filterPrefix(List.of("add", "remove", "clear"), partial);
                  case 3:
                     if (args[1].equalsIgnoreCase("sneak")) yield this.filterPrefix(List.of("invisibility", "clear"), partial);
                     yield !args[1].equalsIgnoreCase("add") && !args[1].equalsIgnoreCase("remove") ? List.of() : this.effectNames(partial);
                  default:
                     yield List.of();
               }
            }
            case "attribute", "attributes", "attr" -> {
               switch (args.length) {
                  case 2:
                     yield this.filterPrefix(List.of("set", "add", "remove", "reset", "list"), partial);
                  case 3:
                     yield List.of("set", "add", "remove").contains(args[1].toLowerCase()) ? this.attributeNames(partial) : List.of();
                  case 4:
                     yield List.of("set", "add").contains(args[1].toLowerCase()) ? this.filterPrefix(List.of("1", "2", "5", "10"), partial) : List.of();
                  case 5:
                     yield List.of("set", "add").contains(args[1].toLowerCase()) ? this.filterPrefix(SLOT_NAMES, partial) : List.of();
                  case 6:
                     yield List.of("set", "add").contains(args[1].toLowerCase()) ? this.filterPrefix(OPERATION_NAMES, partial) : List.of();
                  default:
                     yield List.of();
               }
            }
            case "click", "cmds" -> args.length == 2 ? this.filterPrefix(List.of("left", "right"), partial)
               : args.length == 3 ? this.filterPrefix(sender.hasPermission("darkcore.essentials.item.admin")
                  ? List.of("admin", "player", "clear") : List.of("player", "clear"), partial) : List.of();
            case "customeffect" -> {
               switch (args.length) {
                  case 2:
                     yield this.filterPrefix(List.of("add", "remove", "clear", "list", "sneak"), partial);
                  case 3:
                     if (args[1].equalsIgnoreCase("sneak")) yield this.filterPrefix(List.of("invisibility", "clear"), partial);
                     yield !args[1].equalsIgnoreCase("add") && !args[1].equalsIgnoreCase("remove") ? List.of() : this.effectNames(partial);
                  default:
                     yield List.of();
               }
            }
            default -> List.of();
         };
      }
   }

   private void attribute(Player player, ItemStack item, ItemMeta meta, String[] args) {
      String usage = "&fUsage: &#FF003E/item attribute <set|add> <attribute> <amount> [slot] [add|percent|multiply] &7| &#FF003Eremove <attribute> &7| &#FF003Ereset &7| &#FF003Elist";
      if (meta != null && args.length >= 1) {
         String action = args[0].toLowerCase();
         if (action.equals("reset") || action.equals("clear")) {
            meta.setAttributeModifiers(null);
            item.setItemMeta(meta);
            player.sendMessage(this.module.getMessages().getOrDefault("item-attribute-reset", "&fItem attributes reset to default!", Map.of()));
         } else if (action.equals("list")) {
            Multimap<Attribute, AttributeModifier> current = meta.getAttributeModifiers();
            if (current != null && !current.isEmpty()) {
               player.sendMessage(this.module.getMessages().getOrDefault("item-attribute-list-header", "&fItem attributes:", Map.of()));

               for (Entry<Attribute, AttributeModifier> entry : current.entries()) {
                  AttributeModifier modifier = entry.getValue();
                  player.sendMessage(
                     this.module
                        .getMessages()
                        .getRawOrDefault("item-attribute-list-entry", " &#FF003E%attribute%&8: &f%amount% &7(%operation%, %slot%)")
                        .replace("%attribute%", this.attributeName(entry.getKey()))
                        .replace("%amount%", this.trimNumber(modifier.getAmount()))
                        .replace("%operation%", this.operationName(modifier.getOperation()))
                        .replace("%slot%", String.valueOf(modifier.getSlotGroup()))
                  );
               }
            } else {
               player.sendMessage(
                  this.module
                     .getMessages()
                     .getOrDefault("item-attribute-list-empty", "&fThis item has no custom attributes (it uses its normal default stats).", Map.of())
               );
            }
         } else if (args.length < 2) {
            player.sendMessage(this.module.getMessages().getOrDefault("item-attribute-usage", usage, Map.of()));
         } else {
            Attribute attribute = this.findAttribute(args[1]);
            if (attribute == null) {
               player.sendMessage(
                  this.module
                     .getMessages()
                     .getOrDefault(
                        "item-attribute-invalid",
                        "&fUnknown attribute: &#FF003E%value%&f! Try armor, armor_toughness, attack_damage, max_health...",
                        Map.of("%value%", args[1])
                     )
               );
            } else {
               String shownName = this.attributeName(attribute);
               if (action.equals("remove")) {
                  this.keepDefaultAttributes(item, meta);
                  meta.removeAttributeModifier(attribute);
                  item.setItemMeta(meta);
                  player.sendMessage(
                     this.module
                        .getMessages()
                        .getOrDefault("item-attribute-removed", "&fAttribute &#FF003E%attribute% &fremoved from this item!", Map.of("%attribute%", shownName))
                  );
               } else if (!action.equals("set") && !action.equals("add")) {
                  player.sendMessage(this.module.getMessages().getOrDefault("item-attribute-usage", usage, Map.of()));
               } else if (args.length < 3) {
                  player.sendMessage(this.module.getMessages().getOrDefault("item-attribute-usage", usage, Map.of()));
               } else {
                  double amount;
                  try {
                     amount = Double.parseDouble(args[2]);
                  } catch (NumberFormatException var16) {
                     player.sendMessage(this.module.getMessages().get("invalid-number", Map.of("%value%", args[2])));
                     return;
                  }

                  EquipmentSlotGroup slot;
                  if (args.length >= 4) {
                     slot = EquipmentSlotGroup.getByName(args[3].toLowerCase());
                     if (slot == null) {
                        player.sendMessage(
                           this.module
                              .getMessages()
                              .getOrDefault(
                                 "item-attribute-invalid-slot",
                                 "&fUnknown slot: &#FF003E%value%&f! Use any, mainhand, offhand, hand, head, chest, legs, feet or armor.",
                                 Map.of("%value%", args[3])
                              )
                        );
                        return;
                     }
                  } else {
                     slot = item.getType().getEquipmentSlot().getGroup();
                  }

                  Operation operation = Operation.ADD_NUMBER;
                  if (args.length >= 5) {
                     String key = args[4].toLowerCase();
                     switch (key) {
                        case "add":
                        case "add_number":
                        case "number":
                           operation = Operation.ADD_NUMBER;
                           break;
                        case "percent":
                        case "add_scalar":
                        case "scalar":
                           operation = Operation.ADD_SCALAR;
                           break;
                        case "multiply":
                        case "multiply_scalar_1":
                           operation = Operation.MULTIPLY_SCALAR_1;
                           break;
                        default:
                           player.sendMessage(
                              this.module
                                 .getMessages()
                                 .getOrDefault(
                                    "item-attribute-invalid-operation",
                                    "&fUnknown operation: &#FF003E%value%&f! Use add, percent or multiply.",
                                    Map.of("%value%", args[4])
                                 )
                           );
                           return;
                     }
                  }

                  this.keepDefaultAttributes(item, meta);
                  if (action.equals("set")) {
                     meta.removeAttributeModifier(attribute);
                  }

                  NamespacedKey key = new NamespacedKey("darkcore", "item_" + UUID.randomUUID().toString().substring(0, 12));

                  try {
                     meta.addAttributeModifier(attribute, new AttributeModifier(key, amount, operation, slot));
                  } catch (IllegalArgumentException var15) {
                     player.sendMessage(
                        this.module.getMessages().getOrDefault("item-attribute-failed", "&fCould not apply that attribute to this item.", Map.of())
                     );
                     return;
                  }

                  item.setItemMeta(meta);
                  player.sendMessage(
                     this.module
                        .getMessages()
                        .getOrDefault(
                           action.equals("set") ? "item-attribute-set" : "item-attribute-added",
                           action.equals("set")
                              ? "&fAttribute &#FF003E%attribute% &fset to &#FF003E%amount% &7(%slot%)"
                              : "&fAdded &#FF003E%amount% %attribute% &7(%slot%)",
                           Map.of("%attribute%", shownName, "%amount%", this.trimNumber(amount), "%slot%", String.valueOf(slot))
                        )
                  );
               }
            }
         }
      } else {
         player.sendMessage(this.module.getMessages().getOrDefault("item-attribute-usage", usage, Map.of()));
      }
   }

   private void keepDefaultAttributes(ItemStack item, ItemMeta meta) {
      if (!meta.hasAttributeModifiers()) {
         Set<NamespacedKey> seen = new HashSet<>();

         for (EquipmentSlot slot : EquipmentSlot.values()) {
            Multimap<Attribute, AttributeModifier> defaults;
            try {
               defaults = item.getType().getDefaultAttributeModifiers(slot);
            } catch (RuntimeException var13) {
               continue;
            }

            if (defaults != null) {
               for (Entry<Attribute, AttributeModifier> entry : defaults.entries()) {
                  if (seen.add(entry.getValue().getKey())) {
                     try {
                        meta.addAttributeModifier(entry.getKey(), entry.getValue());
                     } catch (IllegalArgumentException var12) {
                     }
                  }
               }
            }
         }
      }
   }

   private Attribute findAttribute(String input) {
      String name = input.toLowerCase().replace("minecraft:", "");

      for (String candidate : new String[]{name, "generic." + name, "player." + name}) {
         try {
            Attribute found = (Attribute)Registry.ATTRIBUTE.get(NamespacedKey.minecraft(candidate));
            if (found != null) {
               return found;
            }
         } catch (RuntimeException var8) {
         }
      }

      return null;
   }

   private String attributeName(Object attribute) {
      if (attribute instanceof Keyed keyed) {
         String key = keyed.getKey().getKey();
         int dot = key.indexOf(46);
         return dot >= 0 ? key.substring(dot + 1) : key;
      } else {
         return String.valueOf(attribute).toLowerCase();
      }
   }

   private List<String> attributeNames(String partial) {
      List<String> names = new ArrayList<>();

      for (Object attribute : Registry.ATTRIBUTE) {
         String name = this.attributeName(attribute);
         if (name.startsWith(partial)) {
            names.add(name);
         }
      }

      return names;
   }

   private String operationName(Operation operation) {
      return switch (operation) {
         case ADD_NUMBER -> "add";
         case ADD_SCALAR -> "percent";
         case MULTIPLY_SCALAR_1 -> "multiply";
         default -> throw new MatchException(null, null);
      };
   }

   private String trimNumber(double value) {
      return value == Math.floor(value) ? String.valueOf((long)value) : String.valueOf(value);
   }

   private List<String> filterPrefix(List<String> options, String partial) {
      return options.stream().filter(s -> s.toLowerCase().startsWith(partial)).collect(Collectors.toList());
   }

   private List<String> materialNames(String partial) {
      return Arrays.stream(Material.values())
         .filter(m -> m.isItem() && !m.isLegacy())
         .map(m -> m.name().toLowerCase())
         .filter(name -> name.startsWith(partial))
         .limit(50L)
         .collect(Collectors.toList());
   }

   private List<String> enchantNames(String partial) {
      List<String> names = new ArrayList<>();

      for (Enchantment enchantment : Registry.ENCHANTMENT) {
         String name = enchantment.getKey().getKey();
         if (name.startsWith(partial)) {
            names.add(name);
         }
      }

      return names.stream().limit(50L).collect(Collectors.toList());
   }

   private List<String> effectNames(String partial) {
      List<String> names = new ArrayList<>();

      for (PotionEffectType type : Registry.EFFECT) {
         String name = type.getKey().getKey();
         if (name.startsWith(partial)) {
            names.add(name);
         }
      }

      return names.stream().limit(50L).collect(Collectors.toList());
   }

   private List<String> trimPatternNames(String partial) {
      List<String> names = new ArrayList<>();

      for (TrimPattern pattern : Registry.TRIM_PATTERN) {
         NamespacedKey key = Registry.TRIM_PATTERN.getKey(pattern);
         if (key != null) {
            String name = key.getKey();
            if (name.startsWith(partial)) {
               names.add(name);
            }
         }
      }

      return names;
   }

   private List<String> trimMaterialNames(String partial) {
      List<String> names = new ArrayList<>();

      for (TrimMaterial material : Registry.TRIM_MATERIAL) {
         NamespacedKey key = Registry.TRIM_MATERIAL.getKey(material);
         if (key != null) {
            String name = key.getKey();
            if (name.startsWith(partial)) {
               names.add(name);
            }
         }
      }

      return names;
   }

   private List<String> itemFlagNames() {
      return Arrays.stream(ItemFlag.values()).map(Enum::name).collect(Collectors.toList());
   }

   private List<String> onlinePlayerNames(String partial) {
      return Bukkit.getOnlinePlayers()
         .stream()
         .<String>map(Player::getName)
         .filter(name -> name.toLowerCase().startsWith(partial))
         .collect(Collectors.toList());
   }
}
