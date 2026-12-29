package me.better.darkcore.crates.listener;

import me.better.darkcore.protection.LandAccess;
import org.bukkit.Location;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import me.better.darkcore.crates.CrateDefinition;
import me.better.darkcore.crates.CrateModule;
import me.better.darkcore.util.ItemSerializer;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class RewardPicker implements InventoryHolder {
   private static final int PAGE_SIZE = 45;
   private final UUID owner;
   private final CrateDefinition crate;
   private final String key;
   private final List<String> rewards;
   private final Inventory inventory;
   private int page;
   private boolean redeemed;

   private final Location source;
   private final String claim;
   private final Material material;

   private boolean authorized(CrateModule module, Player player) {
      if (!LandAccess.active(player)) return false;
      if (source == null) return player.hasPermission("darkcore.crate.admin");
      return LandAccess.near(player, source) && source.getBlock().getType() == material
         && module.getRegistry().getByLocation(CrateModule.locationKey(source.getBlock())).orElse(null) == crate
         && claim.equals(LandAccess.claimIdentity(source))
         && LandAccess.allows(player, source, LandAccess.Action.INTERACT);
   }

   private RewardPicker(Player var1, CrateDefinition var2, Location source, String claim) {
      this.source = source;
      this.claim = claim;
      this.material = source == null ? null : source.getBlock().getType();
      this.owner = var1.getUniqueId();
      this.crate = var2;
      this.key = var2.getKeyName();
      this.rewards = List.copyOf(var2.getRewards());
      this.inventory = Bukkit.createInventory(this, 54, "ᴄʜᴏᴏѕᴇ ᴀ ʀᴇᴡᴀʀᴅ | " + var2.getName());
      this.draw();
   }

   public static void open(CrateModule var0, Player var1, CrateDefinition var2) {
      open(var0, var1, var2, null);
   }

   public static void open(CrateModule var0, Player var1, CrateDefinition var2, Location source) {
      String claim = source == null ? "admin" : LandAccess.claimIdentity(source);
      if (claim == null || !LandAccess.active(var1)) return;
      if (var2.getRewards().isEmpty()) {
         var1.sendMessage(var0.getMessages().get("open-no-rewards"));
      } else if (var2.getKeyName() != null && var0.getKeyCount(var1, var2.getKeyName()) >= 1) {
         var1.openInventory((new RewardPicker(var1, var2, source, claim)).inventory);
      } else {
         var1.sendMessage("You need one matching crate key.");
      }
   }

   public Inventory getInventory() {
      return this.inventory;
   }

   private void draw() {
      this.inventory.clear();

      for (int var1 = 0; var1 < 45 && this.page * 45 + var1 < this.rewards.size(); var1++) {
         ItemStack var2 = ItemSerializer.deserialize(this.rewards.get(this.page * 45 + var1));
         if (var2 != null && !var2.getType().isAir()) {
            this.inventory.setItem(var1, var2.clone());
         }
      }

      if (this.page > 0) {
         this.button(45, "Previous page");
      }

      if ((this.page + 1) * 45 < this.rewards.size()) {
         this.button(53, "Next page");
      }
   }

   private void button(int var1, String var2) {
      ItemStack var3 = new ItemStack(Material.ARROW);
      var3.editMeta(var1x -> var1x.setDisplayName(var2));
      this.inventory.setItem(var1, var3);
   }

   void click(CrateModule var1, InventoryClickEvent var2) {
      if (!this.redeemed
         && var2.getClick() == ClickType.LEFT
         && var2.getClickedInventory() == this.inventory
         && var2.getWhoClicked() instanceof Player var3
         && this.owner.equals(var3.getUniqueId())) {
         if (!authorized(var1, var3)) {
            redeemed = true;
            var3.getScheduler().run(var1.getPlugin(), t -> {
               if (var3.getOpenInventory().getTopInventory().getHolder() == this) var3.closeInventory();
            }, null);
            return;
         }
         int var9 = var2.getRawSlot();
         if (var9 == 45 && this.page > 0) {
            this.page--;
            this.draw();
         } else if (var9 == 53 && (this.page + 1) * 45 < this.rewards.size()) {
            this.page++;
            this.draw();
         } else if (var9 >= 0 && var9 < 45 && this.inventory.getItem(var9) != null) {
            int var5 = this.page * 45 + var9;
            if (var1.getRegistry().get(this.crate.getName()).orElse(null) == this.crate
               && var1.getConfig().isSelection(this.crate.getName())
               && Objects.equals(this.key, this.crate.getKeyName())
               && var5 < this.crate.getRewards().size()
               && this.rewards.get(var5).equals(this.crate.getRewards().get(var5))) {
               ItemStack var6 = ItemSerializer.deserialize(this.rewards.get(var5));
               if (!fits(var3, var6)) {
                  var3.sendMessage("Make room in your inventory before choosing a reward.");
               } else if (!var1.consumeKey(var3, this.key)) {
                  var3.sendMessage("You need one matching crate key.");
               } else {
                  this.redeemed = true;
                  var1.announceWin(var3, this.crate, this.rewards.get(var5), var6);

                  for (ItemStack var8 : var3.getInventory().addItem(new ItemStack[]{var6}).values()) {
                     DarkGuards.drop(var3.getWorld(), var3.getLocation(), var8);
                  }

                  var3.sendMessage("You claimed your reward from " + this.crate.getName() + ".");
                  var3.getScheduler().run(var1.getPlugin(), var2x -> {
                     if (var3.getOpenInventory().getTopInventory().getHolder() == this) {
                        var3.closeInventory();
                     }
                  }, null);
               }
            } else {
               var3.sendMessage("This crate changed. Reopen it to choose a reward.");
            }
         }
      }
   }

   private static boolean fits(Player var0, ItemStack var1) {
      int var2 = var1.getAmount();
      int var3 = Math.min(var1.getMaxStackSize(), var0.getInventory().getMaxStackSize());

      for (ItemStack var7 : var0.getInventory().getStorageContents()) {
         if (var7 == null || var7.getType().isAir()) {
            var2 -= var3;
         } else if (var7.isSimilar(var1)) {
            var2 -= Math.max(0, var3 - var7.getAmount());
         }

         if (var2 <= 0) {
            return true;
         }
      }

      return false;
   }
}
