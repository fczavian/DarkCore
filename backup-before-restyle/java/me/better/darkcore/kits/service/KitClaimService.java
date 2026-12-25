package me.better.darkcore.kits.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.kits.util.KitTimeUtil;
import me.better.darkcore.util.KitGive;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class KitClaimService {
   private final KitModule module;
   private final Set<String> claiming = ConcurrentHashMap.newKeySet();

   public KitClaimService(KitModule module) {
      this.module = module;
   }

   public KitClaimService.Result claim(Player player, Kit kit, boolean checkCooldown, boolean applyCooldown) {
      if (kit == null) {
         player.sendMessage(this.module.getMessages().get("kit-not-found", Map.of("%kit%", "?")));
         return KitClaimService.Result.KIT_NOT_FOUND;
      } else if (!kit.isEnabled()) {
         player.sendMessage(this.module.getMessages().get("kit-disabled", Map.of("%kit%", kit.getDisplayName())));
         return KitClaimService.Result.KIT_DISABLED;
      } else if (kit.getPermission() != null && !kit.getPermission().isBlank() && !KitGive.allowed(player, kit.getPermission())) {
         player.sendMessage(this.module.getMessages().get("no-permission"));
         return KitClaimService.Result.NO_PERMISSION;
      } else {
         if (KitModule.bypassesCooldown(player)) {
            checkCooldown = false;
            applyCooldown = false;
         }

         if (checkCooldown) {
            long nextClaim = this.module.getStorage().getNextClaim(player.getUniqueId(), kit.getName().toLowerCase());
            if (nextClaim > System.currentTimeMillis()) {
               String remaining = KitTimeUtil.formatRemaining(this.module.getConfig(), nextClaim);
               player.sendMessage(this.module.getMessages().get("kit-cooldown", Map.of("%cooldown%", remaining)));
               this.playFailSound(player);
               return KitClaimService.Result.ON_COOLDOWN;
            }
         }

         String lockKey = player.getUniqueId() + ":" + kit.getName().toLowerCase();
         if (this.module.getConfig().isPreventDoubleClaim() && !this.claiming.add(lockKey)) {
            player.sendMessage(this.module.getMessages().get("kit-busy", Map.of("%kit%", kit.getDisplayName())));
            return KitClaimService.Result.BUSY;
         } else {
            KitClaimService.Result commandExecution;
            try {
               if (this.module.getRegistry().isBusy(kit.getName())) {
                  player.sendMessage(this.module.getMessages().get("kit-busy", Map.of("%kit%", kit.getDisplayName())));
                  return KitClaimService.Result.BUSY;
               }

               String overflow = KitGive.overflow(kit) != null ? KitGive.overflow(kit) : this.module.getConfig().getGlobalOverflowAction();
               boolean drop = "DROP".equalsIgnoreCase(overflow);
               if (drop || this.hasSpaceFor(player, kit)) {
                  DarkGuards.kitCooldown(this.module, player, kit, applyCooldown);
                  String commandExecutionx = this.module.getConfig().getCommandExecution();
                  if ("BEFORE_ITEMS".equalsIgnoreCase(commandExecutionx)) {
                     this.runCommands(player, kit);
                  }

                  boolean dropped = this.deliverItems(player, kit, drop);
                  if (!"BEFORE_ITEMS".equalsIgnoreCase(commandExecutionx)) {
                     this.runCommands(player, kit);
                  }

                  if (applyCooldown && kit.getCooldownSeconds() > 0L) {
                     long now = System.currentTimeMillis();
                     this.module.getStorage().setCooldown(player.getUniqueId(), kit.getName().toLowerCase(), now, now + kit.getCooldownSeconds() * 1000L);
                  }

                  player.sendMessage(this.module.getMessages().get("kit-claimed", Map.of("%kit%", kit.getDisplayName())));
                  if (dropped) {
                     player.sendMessage(this.module.getMessages().get("inventory-full-dropped"));
                  }

                  this.playSuccessSound(player);
                  return KitClaimService.Result.SUCCESS;
               }

               player.sendMessage(this.module.getMessages().get("inventory-full"));
               this.playFailSound(player);
               commandExecution = KitClaimService.Result.INVENTORY_FULL;
            } catch (Exception var15) {
               this.module.getPlugin().getLogger().warning("Failed to deliver kit " + kit.getName() + " to " + player.getName() + ": " + var15.getMessage());
               player.sendMessage(this.module.getMessages().get("kit-error"));
               return KitClaimService.Result.ERROR;
            } finally {
               this.claiming.remove(lockKey);
            }

            return commandExecution;
         }
      }
   }

   private boolean hasSpaceFor(Player player, Kit kit) {
      PlayerInventory inv = player.getInventory();
      int freeMain = 0;

      for (ItemStack item : inv.getStorageContents()) {
         if (item == null || item.getType().isAir()) {
            freeMain++;
         }
      }

      int neededMain = 0;

      for (ItemStack itemx : kit.getContents()) {
         if (itemx != null && !itemx.getType().isAir()) {
            neededMain++;
         }
      }

      if (neededMain > freeMain) {
         return false;
      } else {
         ItemStack[] armorSlots = inv.getArmorContents();
         String[] var10000 = new String[]{"boots", "leggings", "chestplate", "helmet"};
         ItemStack[] kitArmor = kit.getArmor();

         for (int i = 0; i < kitArmor.length; i++) {
            ItemStack kitPiece = kitArmor[i];
            if (kitPiece != null && !kitPiece.getType().isAir()) {
               int armorSlotIndex = 3 - i;
               ItemStack current = armorSlots[armorSlotIndex];
               if (current != null && !current.getType().isAir()) {
                  if (freeMain <= 0) {
                     return false;
                  }

                  freeMain--;
               }
            }
         }

         if (kit.getOffhand() != null && !kit.getOffhand().getType().isAir()) {
            ItemStack currentOffhand = inv.getItemInOffHand();
            if (currentOffhand != null && !currentOffhand.getType().isAir() && freeMain <= 0) {
               return false;
            }
         }

         return true;
      }
   }

   private boolean deliverItems(Player player, Kit kit, boolean allowDrop) {
      PlayerInventory inv = player.getInventory();
      List<ItemStack> overflow = new ArrayList<>();

      for (ItemStack item : kit.getContents()) {
         if (item != null && !item.getType().isAir()) {
            Map<Integer, ItemStack> leftover = inv.addItem(new ItemStack[]{item.clone()});
            overflow.addAll(leftover.values());
         }
      }

      ItemStack[] kitArmor = kit.getArmor();

      for (int i = 0; i < kitArmor.length; i++) {
         ItemStack piece = kitArmor[i];
         if (piece != null && !piece.getType().isAir()) {
            ItemStack current = switch (i) {
               case 0 -> inv.getHelmet();
               case 1 -> inv.getChestplate();
               case 2 -> inv.getLeggings();
               default -> inv.getBoots();
            };
            if (current != null && !current.getType().isAir()) {
               Map<Integer, ItemStack> leftover = inv.addItem(new ItemStack[]{piece.clone()});
               overflow.addAll(leftover.values());
            } else {
               switch (i) {
                  case 0:
                     inv.setHelmet(piece.clone());
                     break;
                  case 1:
                     inv.setChestplate(piece.clone());
                     break;
                  case 2:
                     inv.setLeggings(piece.clone());
                     break;
                  default:
                     inv.setBoots(piece.clone());
               }
            }
         }
      }

      if (kit.getOffhand() != null && !kit.getOffhand().getType().isAir()) {
         ItemStack currentOffhand = inv.getItemInOffHand();
         if (currentOffhand != null && !currentOffhand.getType().isAir()) {
            Map<Integer, ItemStack> leftover = inv.addItem(new ItemStack[]{kit.getOffhand().clone()});
            overflow.addAll(leftover.values());
         } else {
            inv.setItemInOffHand(kit.getOffhand().clone());
         }
      }

      if (overflow.isEmpty()) {
         return false;
      } else if (allowDrop) {
         int max = this.module.getConfig().getAdminGiveMaxDropEntities();
         int dropped = 0;

         for (ItemStack itemx : overflow) {
            if (dropped++ >= max) {
               break;
            }

            DarkGuards.drop(player.getWorld(), player.getLocation(), itemx);
         }

         return true;
      } else {
         for (ItemStack itemx : overflow) {
            DarkGuards.drop(player.getWorld(), player.getLocation(), itemx);
         }

         return true;
      }
   }

   private void runCommands(Player player, Kit kit) {
      for (String command : kit.getCommands()) {
         String parsed = command.replace("%player%", player.getName());
         DarkGuards.dispatch(Bukkit.getConsoleSender(), parsed);
      }
   }

   private void playSuccessSound(Player player) {
      this.module.getConfig().getSound("claim-success").play(player);
   }

   private void playFailSound(Player player) {
      this.module.getConfig().getSound("claim-failed").play(player);
   }

   public static enum Result {
      SUCCESS,
      KIT_NOT_FOUND,
      KIT_DISABLED,
      NO_PERMISSION,
      ON_COOLDOWN,
      INVENTORY_FULL,
      BUSY,
      ERROR;
   }
}
