package me.better.darkcore.spawner;

import java.util.UUID;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.protection.LandAccess.Action;
import me.better.darkcore.spawner.listener.SpawnerBlockListener;
import me.better.darkcore.spawner.model.SpawnerData;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** One live inventory per tile. The address alone cannot identify a replacement spawner. */
public final class SpawnerAccess {
   private static final NamespacedKey ID = NamespacedKey.fromString("darkcore:spawner_instance");

   private SpawnerAccess() {}

   public static boolean bind(Block block, SpawnerData data) {
      if (data.getOwner() == null || data.getInstanceId() != null || block.getType() != Material.SPAWNER
         || !(block.getState() instanceof TileState tile) || tile.getPersistentDataContainer().has(ID)) return false;
      String id = UUID.randomUUID().toString();
      tile.getPersistentDataContainer().set(ID, PersistentDataType.STRING, id);
      if (!tile.update(false, false)) return false;
      data.bind(block.getWorld().getUID().toString(), id);
      return true;
   }

   /** The vanilla client renders the miniature and particles. Only DarkCore produces drops. */
   public static void display(Block block, org.bukkit.entity.EntityType type) {
      if (!(block.getState(false) instanceof org.bukkit.block.CreatureSpawner live)) return;
      if (live.getSpawnedType() == type && live.getSpawnCount() == 0 && live.getRequiredPlayerRange() == 16) return;
      if (!(block.getState() instanceof org.bukkit.block.CreatureSpawner tile)) return;
      tile.setSpawnedType(type);
      tile.setSpawnCount(0);
      tile.setRequiredPlayerRange(16);
      tile.setDelay(200);
      tile.update(false, false);
   }

   public static boolean marked(Block block) {
      return block.getType() == Material.SPAWNER && block.getState(false) instanceof TileState tile
         && tile.getPersistentDataContainer().has(ID);
   }

   public static boolean matches(Block block, SpawnerData data) {
      return data.getOwner() != null && data.getInstanceId() != null
         && block.getWorld().getUID().toString().equals(data.getWorldId())
         && SpawnerBlockListener.keyOf(block.getLocation()).equals(data.getLocationKey())
         && block.getType() == Material.SPAWNER && block.getState(false) instanceof TileState tile
         && data.getInstanceId().equals(tile.getPersistentDataContainer().get(ID, PersistentDataType.STRING));
   }

   public static boolean allowed(SpawnerModule module, Player player, SpawnerData data, Action action) {
      return allowed(module, player, data, action, null);
   }

   public static boolean allowed(SpawnerModule module, Player player, SpawnerData data, Action action, String ticket) {
      return denial(module, player, data, action, ticket) == null;
   }

   public static String denial(SpawnerModule module, Player player, SpawnerData data, Action action, String ticket) {
      if (data == null || module.getStorage().get(data.getLocationKey()) != data) return "stale spawner record";
      if (!player.hasPermission("darkcore.spawner.use")) return "missing darkcore.spawner.use";
      if (action == Action.PLACE && !player.hasPermission("darkcore.spawner.place")) return "missing darkcore.spawner.place";
      Location target = SpawnerBlockListener.locationOf(data.getLocationKey());
      String reason = LandAccess.spawnerDenial(player, target, action);
      if (reason != null) return reason;
      if (data.getInstanceId() != null && ("recover-place " + data.getInstanceId()).equals(data.getPending())) {
         if (!matches(target.getBlock(), data)) return "placement record does not match the block";
         data.setPending(null);
         module.getStorage().save();
      }
      if (!java.util.Objects.equals(data.getPending(), ticket)) return "pending transfer or recovery lock";
      if (data.getInstanceId() == null && data.getWorldId() == null) {
         if (!bind(target.getBlock(), data)) return "legacy record could not be linked to this block";
         module.getStorage().save();
      }
      return matches(target.getBlock(), data) ? null : "world or spawner ID mismatch";
   }
}
