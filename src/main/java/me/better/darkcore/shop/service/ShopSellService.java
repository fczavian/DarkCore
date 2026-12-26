package me.better.darkcore.shop.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.shop.model.ShopItem;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;

public class ShopSellService {
   private final ShopModule module;

   public ShopSellService(ShopModule module) {
      this.module = module;
   }

   public void processClose(Player player, Inventory sellInventory) {
      ItemStack[] contents = sellInventory.getContents();

      for (int i = 0; i < contents.length; i++) {
         contents[i] = contents[i] == null ? null : contents[i].clone();
      }

      sellInventory.clear();
      if (!EconomyHook.isPresent()) {
         List<ItemStack> raw = new ArrayList<>();

         for (ItemStack stack : contents) {
            if (stack != null && !stack.getType().isAir()) {
               raw.add(stack);
            }
         }

         this.returnItems(player, raw);
         if (!raw.isEmpty()) {
            player.sendMessage(this.module.getMessages().getRaw("shop.sell-failed", Map.of()));
            this.module.getConfig().playSellSound(player, "failed");
         }
      } else {
         List<ItemStack> toReturn = new ArrayList<>();
         List<ShopSellService.SellCandidate> candidates = new ArrayList<>();
         boolean unpackShulkers = this.module.getConfig().isShulkerUnpackEnabled();

         for (ItemStack stackx : contents) {
            if (stackx != null && !stackx.getType().isAir()) {
               if (this.isShulkerBox(stackx.getType()) && (stackx.getAmount() != 1
                  || DarkGuards.sellType(stackx).isAir() || (!unpackShulkers && stackx.hasItemMeta()))) {
                  toReturn.add(stackx);
               } else if (unpackShulkers && this.isShulkerBox(stackx.getType())) {
                  candidates.addAll(this.unpackShulker(stackx, toReturn));
               } else {
                  candidates.add(new ShopSellService.SellCandidate(stackx, stackx.getAmount()));
               }
            }
         }

         if (candidates.isEmpty()) {
            this.returnItems(player, toReturn);
            player.sendMessage(this.module.getMessages().getRaw("shop.nothing-to-sell", Map.of()));
            this.module.getConfig().playSellSound(player, "failed");
         } else {
            int limit = this.module.getConfig().getMaxSellPerTransaction();
            int soldCount = 0;
            double earnings = 0.0;
            Map<String, Integer> soldSummary = new LinkedHashMap<>();
            boolean limitExceeded = false;

            for (ShopSellService.SellCandidate candidate : candidates) {
               int amount = candidate.amount;
               if (amount > 0) {
                  double unitPrice = this.resolvePrice(DarkGuards.sellType(candidate.stack));
                  if (!Double.isFinite(unitPrice) || unitPrice <= 0.0 || DarkGuards.sellType(candidate.stack).isAir()) {
                     toReturn.add(this.withAmount(candidate.stack, amount));
                  } else {
                     if (limit > 0 && soldCount + amount > limit) {
                        int sellableAmount = Math.max(0, limit - soldCount);
                        int excess = amount - sellableAmount;
                        limitExceeded = true;
                        if (excess > 0) {
                           toReturn.add(this.withAmount(candidate.stack, excess));
                        }

                        amount = sellableAmount;
                     }

                     if (amount > 0) {
                        soldCount += amount;
                        earnings += unitPrice * amount;
                        String label = this.candidateLabel(candidate.stack);
                        soldSummary.merge(label, amount, Integer::sum);
                     }
                  }
               }
            }

            if (soldCount > 0 && !EconomyHook.deposit(player, earnings)) {
               // Restore original boxes and contents together, before returning any partial stacks.
               this.returnItems(player, java.util.Arrays.stream(contents).filter(java.util.Objects::nonNull).toList());
               player.sendMessage(this.module.getMessages().getRaw("shop.sell-failed", Map.of()));
               return;
            }
            this.returnItems(player, toReturn);
            if (soldCount == 0) {
               player.sendMessage(this.module.getMessages().getRaw("shop.nothing-to-sell", Map.of()));
               this.module.getConfig().playSellSound(player, "failed");
            } else {
               logSale(player, "Sell menu", soldCount, soldSummary, earnings);
               StringBuilder list = new StringBuilder();

               for (Entry<String, Integer> entry : soldSummary.entrySet()) {
                  if (list.length() > 0) {
                     list.append("&f, ");
                  }

                  list.append("&a").append(entry.getValue()).append("x &f").append(entry.getKey());
               }

               player.sendMessage(this.module.getMessages().getRaw("shop.items-sold", Map.of("%list%", list.toString(), "%earning%", this.format(earnings))));
               if (limitExceeded) {
                  player.sendMessage(this.module.getMessages().getRaw("shop.sell-limit-exceeded", Map.of("%limit%", String.valueOf(limit))));
               }

               this.module.getConfig().playSellSound(player, "success");
            }
         }
      }
   }

   static void logSale(Player player, String source, int soldCount, Map<String, Integer> soldSummary, double earnings) {
      StringBuilder what = new StringBuilder();
      int shown = 0;

      for (Entry<String, Integer> entry : soldSummary.entrySet()) {
         if (shown == 6) {
            what.append(", +").append(soldSummary.size() - 6).append(" more");
            break;
         }

         if (shown > 0) {
            what.append(", ");
         }

         what.append(entry.getValue()).append("x ").append(ChatColor.stripColor(ColorUtil.color(entry.getKey())));
         shown++;
      }

   }

   static int saleAmount(int held, int limit, double price) {
      int count = limit > 0 ? Math.min(held, limit) : held;
      return count > 0 && price > 0 && Double.isFinite(price * count) ? count : 0;
   }

   public void sellAll(Player player) {
      sellStacks(player, false);
   }

   public void sellHand(Player player) {
      sellStacks(player, true);
   }

   static int[] saleSlots(boolean handOnly, int heldSlot, int storageSize) {
      return handOnly ? new int[]{heldSlot} : java.util.stream.IntStream.range(0, storageSize).toArray();
   }

   private void sellStacks(Player player, boolean handOnly) {
      if (!EconomyHook.isPresent()) {
         player.sendMessage(module.getMessages().getRaw("shop.sell-failed", Map.of()));
         module.getConfig().playSellSound(player, "failed");
         return;
      }

      PlayerInventory inventory = player.getInventory();
      int limit = module.getConfig().getMaxSellPerTransaction();
      int count = 0;
      double earnings = 0;
      boolean limitExceeded = false;
      Map<Integer, ItemStack> originals = new LinkedHashMap<>();
      Map<Integer, ItemStack> replacements = new LinkedHashMap<>();
      Map<String, Integer> summary = new LinkedHashMap<>();
      int size = handOnly ? 0 : inventory.getStorageContents().length;
      for (int slot : saleSlots(handOnly, inventory.getHeldItemSlot(), size)) {
         ItemStack stack = inventory.getItem(slot);
         if (stack == null || stack.getType().isAir() || stack.hasItemMeta()) continue;
         double price = module.getRegistry().findSellableByMaterial(stack.getType()).map(ShopItem::getSellPrice).orElse(0.0);
         int amount = saleAmount(stack.getAmount(), limit, price);
         if (amount == 0) continue;
         if (limit > 0) amount = Math.min(amount, limit - count);
         if (amount < stack.getAmount()) limitExceeded = true;
         if (amount == 0) break;
         originals.put(slot, stack.clone());
         replacements.put(slot, amount == stack.getAmount() ? null : withAmount(stack, stack.getAmount() - amount));
         summary.merge(candidateLabel(stack), amount, Integer::sum);
         count += amount;
         earnings += amount * price;
      }
      if (count == 0 || !Double.isFinite(earnings)) {
         player.sendMessage(module.getMessages().getRaw(count == 0 ? "shop.nothing-to-sell" : "shop.sell-failed", Map.of()));
         module.getConfig().playSellSound(player, "failed");
         return;
      }
      replacements.forEach(inventory::setItem);
      if (!EconomyHook.deposit(player, earnings)) {
         originals.forEach(inventory::setItem);
         player.sendMessage(module.getMessages().getRaw("shop.sell-failed", Map.of()));
         module.getConfig().playSellSound(player, "failed");
         return;
      }
      logSale(player, handOnly ? "/sellhand" : "/sellall", count, summary, earnings);
      var list = new java.util.StringJoiner("&f, ");
      summary.forEach((label, quantity) -> list.add("&a" + quantity + "x &f" + label));
      player.sendMessage(module.getMessages().getRaw("shop.items-sold",
         Map.of("%list%", list.toString(), "%earning%", format(earnings))));
      if (limitExceeded) {
         player.sendMessage(module.getMessages().getRaw("shop.sell-limit-exceeded", Map.of("%limit%", String.valueOf(limit))));
      }
      module.getConfig().playSellSound(player, "success");
   }

   private double resolvePrice(Material material) {
      Optional<ShopItem> match = this.module.getRegistry().findSellableByMaterial(material);
      if (match.isPresent()) {
         return match.get().getSellPrice();
      } else {
         if (this.isShulkerBox(material)) {
            double shellPrice = this.module.getConfig().getShulkerShellPrice();
            if (shellPrice >= 0.0) {
               return shellPrice;
            }
         }

         return -1.0;
      }
   }

   private List<ShopSellService.SellCandidate> unpackShulker(ItemStack stack, List<ItemStack> toReturn) {
      List<ShopSellService.SellCandidate> result = new ArrayList<>();
      if (stack.getItemMeta() instanceof BlockStateMeta blockStateMeta && blockStateMeta.getBlockState() instanceof ShulkerBox shulkerBox) {
         for (ItemStack content : shulkerBox.getInventory().getContents()) {
            if (content != null && !content.getType().isAir()) {
               result.add(new ShopSellService.SellCandidate(content.clone(), content.getAmount()));
            }
         }

         ItemStack shell = stack.clone();
         if (shell.getItemMeta() instanceof BlockStateMeta shellBlockMeta && shellBlockMeta.getBlockState() instanceof ShulkerBox emptyBox) {
            emptyBox.getInventory().clear();
            shellBlockMeta.setBlockState(emptyBox);
            shell.setItemMeta(shellBlockMeta);
         }

         if (this.module.getConfig().isSellShulkerShell()) {
            result.add(new ShopSellService.SellCandidate(shell, shell.getAmount()));
         } else {
            toReturn.add(shell);
         }

         return result;
      } else {
         result.add(new ShopSellService.SellCandidate(stack, stack.getAmount()));
         return result;
      }
   }

   private boolean isShulkerBox(Material material) {
      return material != null && material.name().endsWith("SHULKER_BOX");
   }

   private String candidateLabel(ItemStack stack) {
      Optional<ShopItem> match = this.module.getRegistry().findSellableByMaterial(stack.getType());
      if (match.isPresent() && match.get().getName() != null && !match.get().getName().isBlank()) {
         return match.get().getName();
      } else {
         ItemMeta meta = stack.getItemMeta();
         return meta != null && meta.hasDisplayName() ? meta.getDisplayName() : stack.getType().name();
      }
   }

   private ItemStack withAmount(ItemStack stack, int amount) {
      ItemStack clone = stack.clone();
      clone.setAmount(Math.max(1, amount));
      return clone;
   }

   private void returnItems(Player player, List<ItemStack> items) {
      for (ItemStack item : items) {
         Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack[]{item});

         for (ItemStack overflow : leftover.values()) {
            DarkGuards.drop(player.getWorld(), player.getLocation(), overflow);
         }
      }
   }

   private String format(double value) {
      return value == Math.floor(value) ? String.valueOf((long)value) : String.valueOf(value);
   }

   private static final class SellCandidate {
      final ItemStack stack;
      final int amount;

      SellCandidate(ItemStack stack, int amount) {
         this.stack = stack;
         this.amount = amount;
      }
   }
}
