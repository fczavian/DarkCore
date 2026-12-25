package me.better.darkcore.util;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * DarkCore keeps every module's config folder directly in plugins/DarkCore/
 * (auction/, shop/, homes/ ...) with no category grouping, so paths are used as-is.
 */
public final class ConfigPaths {
   private ConfigPaths() {
   }

   public static String map(String relativePath) {
      if (relativePath == null) {
         return null;
      }
      String path = relativePath.replace('\\', '/');
      while (path.startsWith("/")) {
         path = path.substring(1);
      }
      return path;
   }

   public static void migrate(JavaPlugin plugin) {
      // Nothing to migrate: DarkCore uses a flat folder layout from the start.
   }
}
