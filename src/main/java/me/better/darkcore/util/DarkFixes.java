package me.better.darkcore.util;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import me.better.darkcore.drills.DrillModule;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.spawner.model.SpawnerData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class DarkFixes {
   static final long SETTLE_MS = 3000L;
   private static final Object LEDGER_LOCK = new Object();
   private static final Map<Object, Long> JOINED = new WeakHashMap<>();

   private DarkFixes() {
   }

   private static Plugin core() {
      return Bukkit.getPluginManager().getPlugin("DarkCore");
   }

   private static String kind(Object var0) {
      return var0.getClass().getSimpleName().startsWith("Rps") ? "rps" : "coinflip";
   }

   private static Path ledger(String var0) {
      return core().getDataFolder().toPath().resolve("database").resolve("escrow").resolve(var0 + ".txt");
   }

   private static Map<Integer, Object> bets(Object var0) throws ReflectiveOperationException {
      Field var1 = var0.getClass().getDeclaredField(kind(var0).equals("rps") ? "games" : "entries");
      var1.setAccessible(true);
      return (Map<Integer, Object>)var1.get(var0);
   }

   private static Object call(Object var0, String var1) throws ReflectiveOperationException {
      Method var2 = var0.getClass().getMethod(var1);
      return var2.invoke(var0);
   }

   public static void betAdded(Object var0) {
      try {
         synchronized (var0) {
            Map var2 = bets(var0);
            synchronized (var2) {
               long var4 = System.currentTimeMillis();
               synchronized (JOINED) {
                  for (Object var8 : var2.values()) {
                     if (call(var8, "getOpponent") != null && !JOINED.containsKey(var8)) {
                        JOINED.put(var8, var4);
                     }
                  }
               }
            }
         }

         Bukkit.getAsyncScheduler().runDelayed(core(), var1 -> save(var0), 3300L, TimeUnit.MILLISECONDS);
      } catch (Throwable var15) {
         core().getLogger().log(Level.WARNING, "Could not track a new bet for crash refunds.", var15);
      }
   }

   public static void betRemoved(Object var0) {
      save(var0);
   }

   public static void betsClearing(Object var0) {
      synchronized (var0) {
         synchronized (LEDGER_LOCK) {
            write(kind(var0), List.of());
         }
      }
   }

   private static void save(Object var0) {
      try {
         synchronized (var0) {
            ArrayList var2 = new ArrayList();
            Map var3 = bets(var0);
            long var4 = System.currentTimeMillis();
            synchronized (var3) {
               for (Object var8 : var3.values()) {
                  double var9 = ((Number)call(var8, "getAmount")).doubleValue();
                  long var11 = ((Number)call(var8, "getCreatedAt")).longValue();
                  if (var4 - var11 >= 3000L) {
                     var2.add(call(var8, "getCreator") + " " + var9 + " creator");
                  }

                  Object var13 = call(var8, "getOpponent");
                  Long var14;
                  synchronized (JOINED) {
                     var14 = JOINED.get(var8);
                  }

                  if (var13 != null && var14 != null && var4 - var14 >= 3000L) {
                     var2.add(var13 + " " + var9 + " opponent");
                  }
               }
            }

            synchronized (LEDGER_LOCK) {
               write(kind(var0), var2);
            }
         }
      } catch (Throwable var24) {
         core().getLogger().log(Level.WARNING, "Could not save the bet escrow file.", var24);
      }
   }

   private static void write(String var0, Collection<String> var1) {
      Path var2 = ledger(var0);

      try {
         Files.createDirectories(var2.getParent());
         if (var1.isEmpty()) {
            Files.deleteIfExists(var2);
            return;
         }

         Path var3 = var2.resolveSibling(var0 + ".tmp");
         Files.write(var3, var1, StandardCharsets.UTF_8);

         try {
            Files.move(var3, var2, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (IOException var5) {
            Files.move(var3, var2, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (IOException var6) {
         core().getLogger().log(Level.WARNING, "Could not write " + var2, (Throwable)var6);
      }
   }

   public static void recover(JavaPlugin var0, String var1) {
      Path var2 = ledger(var1);
      if (Files.isRegularFile(var2)) {
         Path var3 = var2.resolveSibling(var1 + "-refunded-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()) + ".txt");

         List<String> var4;
         try {
            Files.move(var2, var3, StandardCopyOption.ATOMIC_MOVE);
            var4 = Files.readAllLines(var3, StandardCharsets.UTF_8);
         } catch (IOException var6) {
            var0.getLogger().log(Level.SEVERE, "Could not read " + var2 + "; bets from the last crash were NOT refunded.", (Throwable)var6);
            return;
         }

         Bukkit.getGlobalRegionScheduler()
            .runDelayed(
               var0,
               var4x -> {
                  int var5 = 0;

                  for (String var7 : var4) {
                     String[] var8 = var7.trim().split(" ");
                     if (var8.length >= 2) {
                        try {
                           UUID var9 = UUID.fromString(var8[0]);
                           double var10 = Double.parseDouble(var8[1]);
                           if (!(var10 <= 0.0)) {
                              if (!EconomyHook.deposit(Bukkit.getOfflinePlayer(var9), var10)) {
                                 var0.getLogger().severe("Crash refund FAILED: " + var10 + " to " + var9 + " (" + var1 + ").");
                              } else {
                                 var0.getLogger()
                                    .info("Crash refund: gave " + var10 + " back to " + Bukkit.getOfflinePlayer(var9).getName() + " (" + var1 + " bet).");
                                 var5++;
                              }
                           }
                        } catch (RuntimeException var12) {
                           var0.getLogger().warning("Bad line in " + var3.getFileName() + ": " + var7);
                        }
                     }
                  }

                  var0.getLogger().info("Refunded " + var5 + " " + var1 + " bet(s) left over from an unexpected stop. Record: " + var3.getFileName());
               },
               40L
            );
      }
   }

   public static void spawnerContents(Player var0, SpawnerData var1, BlockBreakEvent var2) {
      try {
         ArrayList<ItemStack> var3 = new ArrayList<>(var1.getItems());
         int var4 = var1.getExp();
         var1.getItems().clear();
         var1.setExp(0);
         World var5 = var2.getBlock().getWorld();
         Location var6 = var2.getBlock().getLocation().add(0.5, 0.5, 0.5);
         int var7 = 0;

         for (ItemStack var9 : var3) {
            if (var9 != null && !var9.getType().isAir() && var9.getAmount() > 0) {
               var7 += var9.getAmount();

               for (ItemStack var11 : var0.getInventory().addItem(new ItemStack[]{var9.clone()}).values()) {
                  DarkGuards.drop(var5, var6, var11);
               }
            }
         }

         if (var4 > 0) {
            var0.giveExp(var4, true);
         }

         if (var7 > 0 || var4 > 0) {
            var0.sendMessage("§7The spawner's storage was given to you: §f" + var7 + " items§7, §f" + var4 + " XP§7.");
         }
      } catch (Throwable var12) {
         core().getLogger().log(Level.WARNING, "Could not hand out a broken spawner's storage.", var12);
      }
   }

   public static boolean drillShift(DrillModule var0, InventoryClickEvent var1) {
      if (var1.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY) {
         return false;
      } else {
         InventoryView var2 = var1.getView();
         Inventory var3 = var1.getClickedInventory();
         if (var3 != null && var3 == var2.getBottomInventory()) {
            InventoryType var4 = var2.getTopInventory().getType();
            if (var4 != InventoryType.PLAYER && var4 != InventoryType.ENDER_CHEST && var4 != InventoryType.CRAFTING) {
               if (!var0.getRegistry().isDrill(var1.getCurrentItem())) {
                  return false;
               } else {
                  var1.setCancelled(true);
                  if (var1.getWhoClicked() instanceof Player var5) {
                     var5.sendMessage(var0.getConfig().getMessage("drill-storage-restricted"));
                  }

                  return true;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }
}
