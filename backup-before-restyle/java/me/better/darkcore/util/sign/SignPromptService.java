package me.better.darkcore.util.sign;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import me.better.darkcore.util.FoliaTasks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class SignPromptService implements Listener {
   private final JavaPlugin plugin;
   private final Map<UUID, SignPromptService.PendingPrompt> pending = new ConcurrentHashMap<>();
   private final Map<UUID, Object> latestRequest = new ConcurrentHashMap<>();
   private static final Set<Location> occupied = ConcurrentHashMap.newKeySet();
   private static final int[][] NEARBY_OFFSETS = new int[][]{
      {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}, {0, 0, 0}, {0, 2, 0}
   };

   public SignPromptService(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public void open(Player player, List<String> initialLines, Consumer<String[]> callback) {
      this.cancel(player.getUniqueId());
      player.closeInventory();
      Object ticket = new Object();
      this.latestRequest.put(player.getUniqueId(), ticket);
      FoliaTasks.entity(this.plugin, player, () -> this.openSignFor(player, initialLines, callback, ticket));
   }

   private void openSignFor(Player player, List<String> initialLines, Consumer<String[]> callback, Object ticket) {
      if (this.latestRequest.remove(player.getUniqueId(), ticket)) {
         if (!player.isOnline()) {
            callback.accept(null);
         } else {
            World world = player.getWorld();
            Location location = this.findFreeColumn(world, player);
            if (location == null) {
               callback.accept(null);
            } else {
               Block block = location.getBlock();
               Material previousType = block.getType();
               block.setType(Material.OAK_SIGN, false);
               if (!(block.getState() instanceof Sign sign)) {
                  block.setType(previousType, false);
                  occupied.remove(location);
                  callback.accept(null);
               } else {
                  for (int var12 = 0; var12 < 4; var12++) {
                     String line = initialLines != null && var12 < initialLines.size() ? initialLines.get(var12) : "";
                     sign.getSide(Side.FRONT).line(var12, Component.text(line));
                  }

                  sign.setEditable(true);
                  sign.update(true, false);
                  this.pending.put(player.getUniqueId(), new SignPromptService.PendingPrompt(callback, location, previousType));
                  player.openSign(sign);
               }
            }
         }
      }
   }

   private Location findFreeColumn(World world, Player player) {
      int baseX = player.getLocation().getBlockX();
      int baseY = player.getLocation().getBlockY();
      int baseZ = player.getLocation().getBlockZ();
      int minY = world.getMinHeight();
      int maxY = world.getMaxHeight() - 1;

      for (int[] offset : NEARBY_OFFSETS) {
         int y = baseY + offset[1];
         if (y >= minY && y <= maxY) {
            Location candidate = new Location(world, baseX + offset[0], y, baseZ + offset[2]);
            if (candidate.getBlock().getType().isAir() && occupied.add(candidate)) {
               return candidate;
            }
         }
      }

      return null;
   }

   public void cancel(UUID uuid) {
      SignPromptService.PendingPrompt prompt = this.pending.remove(uuid);
      if (prompt != null) {
         this.restore(prompt, false);
      }
   }

   public void shutdown() {
      for (UUID uuid : new ArrayList<>(this.pending.keySet())) {
         SignPromptService.PendingPrompt prompt = this.pending.remove(uuid);
         if (prompt != null) {
            this.restore(prompt, true);
         }
      }
   }

   @EventHandler
   public void onSignChange(SignChangeEvent event) {
      SignPromptService.PendingPrompt prompt = this.pending.remove(event.getPlayer().getUniqueId());
      if (prompt != null) {
         event.setCancelled(true);
         String[] lines = new String[4];

         for (int i = 0; i < 4; i++) {
            Component line = event.line(i);
            lines[i] = line == null ? "" : PlainTextComponentSerializer.plainText().serialize(line).trim();
         }

         this.restore(prompt, false);
         prompt.callback().accept(lines);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      SignPromptService.PendingPrompt prompt = this.pending.remove(event.getPlayer().getUniqueId());
      if (prompt != null) {
         this.restore(prompt, false);
      }
   }

   private void restore(SignPromptService.PendingPrompt prompt, boolean immediate) {
      Runnable revert = () -> {
         occupied.remove(prompt.location());
         Block block = prompt.location().getBlock();
         if (block.getType().name().endsWith("_SIGN") || block.getType().name().endsWith("_WALL_SIGN")) {
            block.setType(prompt.previousType(), false);
         }
      };
      if (immediate) {
         revert.run();
      } else {
         Bukkit.getRegionScheduler().execute(this.plugin, prompt.location(), revert);
      }
   }

   private record PendingPrompt(Consumer<String[]> callback, Location location, Material previousType) {
   }
}
