package me.better.darkcore.economy.util;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.plugin.java.JavaPlugin;

public final class CommandRegistrar {
   private static CommandMap commandMap;
   private static boolean lookedUp = false;

   private CommandRegistrar() {
   }

   private static CommandMap commandMap(JavaPlugin plugin) {
      if (!lookedUp) {
         lookedUp = true;

         try {
            Field field = Bukkit.getServer().getClass().getDeclaredField("commandMap");
            field.setAccessible(true);
            commandMap = (CommandMap)field.get(Bukkit.getServer());
         } catch (ReflectiveOperationException var2) {
            plugin.getLogger().log(Level.SEVERE, "Failed to access the server CommandMap for dynamic currency commands", (Throwable)var2);
         }
      }

      return commandMap;
   }

   public static void register(JavaPlugin plugin, Command command) {
      CommandMap map = commandMap(plugin);
      if (map != null) {
         map.register(plugin.getName().toLowerCase(), command);
      }
   }

   public static void unregister(JavaPlugin plugin, Command command) {
      CommandMap map = commandMap(plugin);
      if (map != null) {
         command.unregister(map);

         try {
            Field knownCommandsField = map.getClass().getDeclaredField("knownCommands");
            knownCommandsField.setAccessible(true);
            Map<?, ?> knownCommands = (Map<?, ?>)knownCommandsField.get(map);
            knownCommands.values().removeIf(value -> value == command);
         } catch (ReflectiveOperationException var5) {
         }
      }
   }
}
