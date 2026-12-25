package me.better.darkcore.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.logging.Level;
import me.better.darkcore.DarkCore;
import me.better.darkcore.auction.AuctionModule;
import me.better.darkcore.auction.gui.ConfirmGui;
import me.better.darkcore.combat.CombatModule;
import me.better.darkcore.economy.Currency;
import me.better.darkcore.economy.EconomyService;
import me.better.darkcore.kits.Kit;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.module.HuntModule;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerKickEvent.Cause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class DarkGuards {
   public static volatile boolean restarting;
   private static final long LAG_MS = 3000L;
   private static final long LAG_GRACE_MS = 45000L;
   private static volatile long globalBeat = System.currentTimeMillis();
   private static volatile long watchBeat = globalBeat;
   private static volatile long lagUntil;
   private static final Map<UUID, Long> probes = new ConcurrentHashMap<>();
   private static final Map<UUID, Long> playerLagUntil = new ConcurrentHashMap<>();
   private static volatile long liveSince;
   private static final ThreadLocal<Boolean> DRILLING = ThreadLocal.withInitial(() -> false);

   private DarkGuards() {
   }

   public static void resetBeats() {
      liveSince = 0L;
      lagUntil = 0L;
      probes.clear();
      playerLagUntil.clear();
   }

   public static void beatGlobal() {
      long var0 = System.currentTimeMillis();
      if (liveSince == 0L) {
         liveSince = var0;
         watchBeat = var0;
      }

      globalBeat = var0;
   }

   public static void watch() {
      long var0 = System.currentTimeMillis();
      if (liveSince != 0L) {
         if (var0 - globalBeat > 3000L || var0 - watchBeat > 3000L) {
            lagUntil = var0 + 45000L;
         }

         watchBeat = var0;
         CombatModule var2 = module("combat", CombatModule.class);
         if (var2 != null) {
            for (UUID var4 : var2.getTagService().getAll().keySet()) {
               if (var2.getTagService().isInCombat(var4)) {
                  Player var5 = Bukkit.getPlayer(var4);
                  if (var5 != null) {
                     Long var6 = probes.putIfAbsent(var4, var0);
                     if (var6 == null) {
                        if (var5.getScheduler().run(var2.getPlugin(), var1 -> probes.remove(var4), () -> probes.remove(var4)) == null) {
                           probes.remove(var4);
                        }
                     } else if (var0 - var6 > 3000L) {
                        playerLagUntil.put(var4, var0 + 45000L);
                     }
                  }
               }
            }

            playerLagUntil.values().removeIf(var2x -> var2x < var0);
         }
      }
   }

   public static boolean serverFault(UUID var0) {
      if (liveSince == 0L) {
         return false;
      } else {
         long var1 = System.currentTimeMillis();
         Long var3 = playerLagUntil.get(var0);
         Long var4 = probes.get(var0);
         return var1 < lagUntil || var1 - globalBeat > 3000L || var3 != null && var1 < var3 || var4 != null && var1 - var4 > 3000L;
      }
   }

   public static boolean stopping() {
      return restarting || Bukkit.isStopping();
   }

   public static void onLeave(CombatModule var0, PlayerQuitEvent var1) {
      UUID var2 = var1.getPlayer().getUniqueId();
      if (stopping() || serverFault(var2)) {
         spare(var0, var1.getPlayer());
      }

      probes.remove(var2);
      playerLagUntil.remove(var2);
   }

   public static boolean onKick(CombatModule var0, PlayerKickEvent var1) {
      if (var1.isCancelled()) {
         return true;
      } else {
         UUID var2 = var1.getPlayer().getUniqueId();
         boolean var3 = stopping()
            || var1.getCause() == Cause.RESTART_COMMAND
            || serverFault(var2) && var1.getCause() != Cause.PLUGIN && var1.getCause() != Cause.KICK_COMMAND && var1.getCause() != Cause.BANNED;
         if (var3) {
            spare(var0, var1.getPlayer());
         }

         return var3;
      }
   }

   private static void spare(CombatModule var0, Player var1) {
      if (var0.getTagService().isInCombat(var1.getUniqueId())) {
         var0.getPlugin().getLogger().info(var1.getName() + " left in combat because of the server (restart, crash or freeze): no combat-log penalty.");
      }

      var0.getTagService().untag(var1.getUniqueId());
   }

   public static void disableAll(Map<String, HuntModule> var0) {
      ArrayList<HuntModule> var1 = new ArrayList<>(var0.values());
      Collections.reverse(var1);

      for (String var5 : new String[]{"economy"}) {
         HuntModule var6 = (HuntModule)var0.get(var5);
         if (var6 != null && var1.remove(var6)) {
            var1.add(var6);
         }
      }

      for (HuntModule var9 : var1) {
         try {
            var9.disable();
         } catch (Throwable var7) {
            DarkCore.getInstance().getLogger().log(Level.SEVERE, "Module '" + var9.getName() + "' failed while closing; the others still close normally", var7);
         }
      }
   }

   public static boolean dispatch(CommandSender var0, String var1) {
      if (var0 instanceof ConsoleCommandSender && !Bukkit.isGlobalTickThread() && !Bukkit.isStopping()) {
         Bukkit.getGlobalRegionScheduler().execute(DarkCore.getInstance(), () -> Bukkit.dispatchCommand(var0, var1));
         return true;
      } else {
         return Bukkit.dispatchCommand(var0, var1);
      }
   }

   public static String serialize(Runnable var0, Supplier<YamlConfiguration> var1, String var2) {
      RuntimeException var3 = null;

      for (int var4 = 0; var4 < 25; var4++) {
         try {
            if (var0 != null) {
               var0.run();
            }

            YamlConfiguration var5 = (YamlConfiguration)var1.get();
            return var5 == null ? null : var5.saveToString();
         } catch (RuntimeException var8) {
            var3 = var8;

            try {
               Thread.sleep(2L);
            } catch (InterruptedException var7) {
               Thread.currentThread().interrupt();
            }
         }
      }

      DarkCore.getInstance().getLogger().log(Level.SEVERE, "[" + var2 + "] could not save", (Throwable)var3);
      return null;
   }

   public static Item drop(World var0, Location var1, ItemStack var2) {
      int var3 = Math.max(1, var2.getMaxStackSize());
      int var4 = var2.getAmount();
      if (var4 <= var3) {
         return var0.dropItemNaturally(var1, var2);
      } else {
         Item var5 = null;

         while (var4 > 0) {
            ItemStack var6 = var2.clone();
            var6.setAmount(Math.min(var3, var4));
            var4 -= var6.getAmount();
            var5 = var0.dropItemNaturally(var1, var6);
         }

         return var5;
      }
   }

   public static void closePendingSell(AuctionModule var0, Player var1) {
      if (var0.pendingSells().containsKey(var1.getUniqueId()) && var1.getOpenInventory().getTopInventory().getHolder() instanceof ConfirmGui.ConfirmHolder) {
         var1.closeInventory();
      }
   }

   public static String[] enderArgs(CommandSender var0, String[] var1) {
      return var1.length != 0 && !var0.hasPermission("darkcore.essentials.enderchest.others") && !var0.hasPermission("darkcore.essentials.utility")
         ? new String[0]
         : var1;
   }

   public static void kitCooldown(KitModule var0, Player var1, Kit var2, boolean var3) {
      if (var3 && var2.getCooldownSeconds() > 0L) {
         long var4 = System.currentTimeMillis();
         var0.getStorage().setCooldown(var1.getUniqueId(), var2.getName().toLowerCase(), var4, var4 + var2.getCooldownSeconds() * 1000L);
      }
   }

   public static Material sellType(ItemStack var0) {
      ItemMeta var1 = var0.hasItemMeta() ? var0.getItemMeta() : null;
      return var1 != null && !var1.getPersistentDataContainer().isEmpty() ? Material.AIR : var0.getType();
   }

   public static ItemStack single(ItemStack var0) {
      ItemMeta var1 = var0.getItemMeta();
      if (var1 != null) {
         var1.setMaxStackSize(1);
         var0.setItemMeta(var1);
      }

      return var0;
   }

   public static void splitWand(Player var0, ItemStack var1) {
      int var2 = var1.getAmount() - 1;
      if (var2 > 0) {
         var1.setAmount(1);
         single(var1);
         ItemStack var3 = var1.clone();
         var0.getInventory().setItemInMainHand(var1);

         for (int var4 = 0; var4 < var2; var4++) {
            for (ItemStack var6 : var0.getInventory().addItem(new ItemStack[]{var3.clone()}).values()) {
               var0.getWorld().dropItemNaturally(var0.getLocation(), var6);
            }
         }
      }
   }

   public static double alreadyPaid(EconomyService var0, UUID var1, Currency var2, double var3, String var5, String var6) {
      return var0.getBalance(var1, var2);
   }

   public static boolean drilling() {
      return DRILLING.get();
   }

   public static boolean mayDrill(Location var0, UUID var1) {
      Player var2 = Bukkit.getPlayer(var1);
      if (var2 != null && Bukkit.isOwnedByCurrentRegion(var2)) {
         Block var3 = var0.getBlock();
         if (var3.getType().isAir()) {
            return true;
         } else if (var3.getType().getHardness() < 0.0F) {
            return false;
         } else if (var3.getState() instanceof Container var4 && !var3.getType().name().endsWith("SHULKER_BOX") && !var4.getInventory().isEmpty()) {
            return false;
         } else {
            DRILLING.set(true);

            boolean var9;
            try {
               var9 = new BlockBreakEvent(var3, var2).callEvent();
            } finally {
               DRILLING.set(false);
            }

            return var9;
         }
      } else {
         return false;
      }
   }

   public static <T> T module(String var0, Class<T> var1) {
      DarkCore var2 = DarkCore.getInstance();
      return var2 != null && var2.getModuleManager() != null ? var2.getModuleManager().get(var0).filter(var1::isInstance).map(var1::cast).orElse(null) : null;
   }
}
