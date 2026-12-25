package me.better.darkcore.homes;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public class Home {
   private final int slot;
   private final String world;
   private final double x;
   private final double y;
   private final double z;
   private final float yaw;
   private final float pitch;

   public Home(int slot, String world, double x, double y, double z, float yaw, float pitch) {
      this.slot = slot;
      this.world = world;
      this.x = x;
      this.y = y;
      this.z = z;
      this.yaw = yaw;
      this.pitch = pitch;
   }

   public static Home fromLocation(int slot, Location location) {
      return new Home(slot, location.getWorld().getName(), location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
   }

   public int getSlot() {
      return this.slot;
   }

   public String getWorld() {
      return this.world;
   }

   public double getX() {
      return this.x;
   }

   public double getY() {
      return this.y;
   }

   public double getZ() {
      return this.z;
   }

   public float getYaw() {
      return this.yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public Location toLocation() {
      World bukkitWorld = Bukkit.getWorld(this.world);
      return bukkitWorld == null ? null : new Location(bukkitWorld, this.x, this.y, this.z, this.yaw, this.pitch);
   }
}
