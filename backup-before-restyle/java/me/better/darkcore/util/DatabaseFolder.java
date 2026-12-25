package me.better.darkcore.util;

import java.io.File;
import org.bukkit.plugin.java.JavaPlugin;

public final class DatabaseFolder {
   private DatabaseFolder() {
   }

   public static File root(JavaPlugin plugin) {
      File dir = new File(plugin.getDataFolder(), "database");
      if (!dir.exists()) {
         dir.mkdirs();
      }

      return dir;
   }

   public static File of(JavaPlugin plugin, String feature) {
      File dir = new File(root(plugin), feature);
      if (!dir.exists()) {
         dir.mkdirs();
      }

      return dir;
   }
}
