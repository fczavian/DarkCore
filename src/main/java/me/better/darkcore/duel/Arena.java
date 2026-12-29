package me.better.darkcore.duel;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;

final class Arena {
   final String name;
   final Location low, high;
   final Location[] spawns = new Location[2];
   boolean enabled;
   boolean generated;
   volatile boolean updating;

   int roofY() {
      return Math.min(low.getBlockY() + ArenaMaps.SCHEM_HEIGHT - 2, low.getWorld().getMaxHeight() - 2);
   }

   Arena(String name, Location a, Location b) {
      this.name = name;
      if (a == null || b == null || a.getWorld() == null || a.getWorld() != b.getWorld())
         throw new IllegalArgumentException("Set both corners in one world.");
      low = a.toBlockLocation();
      high = b.toBlockLocation();
      low.set(Math.min(a.getBlockX(), b.getBlockX()), Math.min(a.getBlockY(), b.getBlockY()), Math.min(a.getBlockZ(), b.getBlockZ()));
      high.set(Math.max(a.getBlockX(), b.getBlockX()), Math.max(a.getBlockY(), b.getBlockY()), Math.max(a.getBlockZ(), b.getBlockZ()));
      if (high.getX()-low.getX()<6 || high.getY()-low.getY()<6 || high.getZ()-low.getZ()<6)
         throw new IllegalArgumentException("Select at least 7 blocks along each axis.");
   }

   String id() { return "darkcore_duel_" + name; }

   boolean contains(Location point, int margin) {
      return point.getWorld() == low.getWorld()
         && point.getBlockX() >= low.getX()+margin && point.getBlockX() <= high.getX()-margin
         && point.getBlockY() >= low.getY()+margin && point.getBlockY() <= high.getY()-margin
         && point.getBlockZ() >= low.getZ()+margin && point.getBlockZ() <= high.getZ()-margin;
   }

   boolean inFlightBounds(Location point, int margin) {
      if (point.getWorld() != low.getWorld() || point.getBlockY() < low.getY()) return false;
      if (!generated) return point.getBlockX() >= low.getX()+margin && point.getBlockX() <= high.getX()-margin
         && point.getBlockZ() >= low.getZ()+margin && point.getBlockZ() <= high.getZ()-margin;
      int dx = point.getBlockX() - low.getBlockX() - ArenaMaps.CENTER;
      int dz = point.getBlockZ() - low.getBlockZ() - ArenaMaps.CENTER;
      return point.getBlockY() < roofY() && dx*dx + dz*dz < (32-margin)*(32-margin);
   }

   boolean editable(Location point) {
      if (!contains(point, 2)) return false;
      if (!generated) return true;
      int dx = point.getBlockX() - low.getBlockX() - ArenaMaps.CENTER;
      int dz = point.getBlockZ() - low.getBlockZ() - ArenaMaps.CENTER;
      return dx * dx + dz * dz < 28 * 28;
   }

   int topY() { return generated ? Math.max(high.getBlockY(), roofY()+1) : high.getBlockY(); }

   boolean overlaps(Arena other) {
      return low.getWorld() == other.low.getWorld() && low.getX() <= other.high.getX() && high.getX() >= other.low.getX()
         && low.getY() <= other.topY() && topY() >= other.low.getY()
         && low.getZ() <= other.high.getZ() && high.getZ() >= other.low.getZ();
   }

   boolean ready() { return !updating && enabled && spawns[0] != null && spawns[1] != null; }

   void save(ConfigurationSection data) {
      data.set("low", low);
      data.set("high", high);
      data.set("spawn1", spawns[0]);
      data.set("spawn2", spawns[1]);
      data.set("enabled", enabled);
      data.set("generated", generated);
   }
}
