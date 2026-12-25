package me.better.darkcore.essentials;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Creates, loads, unloads and deletes extra worlds. Worlds made with /worlds create are saved to
 * essentials/worlds.yml (name -> type) and loaded again on every start.
 */
public final class WorldLoader {
   /** World kinds /worlds create understands. */
   public enum Kind {
      NORMAL, FLAT, VOID, NETHER, END, AMPLIFIED;

      public String id() {
         return this.name().toLowerCase(Locale.ROOT);
      }

      public static Kind parse(String raw) {
         if (raw == null) {
            return null;
         }
         for (Kind kind : values()) {
            if (kind.id().equalsIgnoreCase(raw.trim())) {
               return kind;
            }
         }
         return null;
      }

      public static List<String> ids() {
         return Stream.of(values()).map(Kind::id).toList();
      }
   }

   private static final String FLAT_LAYERS =
      "{\"layers\":[{\"block\":\"minecraft:bedrock\",\"height\":1},{\"block\":\"minecraft:dirt\",\"height\":2},{\"block\":\"minecraft:grass_block\",\"height\":1}],\"biome\":\"minecraft:plains\"}";

   /** Always-present worlds that DarkCore loads if their folder exists. */
   private static final String[] BUILT_IN = new String[]{"spawn"};

   private WorldLoader() {
   }

   public static void loadAll(JavaPlugin plugin) {
      for (String name : BUILT_IN) {
         load(plugin, name, Kind.VOID, false);
      }
      ConfigurationSection worlds = YamlConfiguration.loadConfiguration(file(plugin)).getConfigurationSection("worlds");
      if (worlds != null) {
         for (String name : worlds.getKeys(false)) {
            Kind kind = Kind.parse(worlds.getString(name));
            load(plugin, name, kind == null ? Kind.NORMAL : kind, false);
         }
      }
   }

   public static String nameProblem(String name) {
      if (!name.matches("[a-z0-9_]{1,32}")) {
         return "World names can only use a-z, 0-9 and _ (up to 32 characters).";
      } else if (Bukkit.getWorld(name) != null || Bukkit.getWorld(NamespacedKey.minecraft(name)) != null) {
         return "A world called " + name + " already exists.";
      } else if (new File(Bukkit.getWorldContainer(), name).exists()) {
         return "A folder called " + name + " already exists in the server folder. Use /worlds load " + name + " <type>.";
      }
      return null;
   }

   /** Creates a brand new world. Must run on the global/main thread. */
   public static World create(JavaPlugin plugin, String name, Kind kind, Long seed) {
      if (nameProblem(name) != null) {
         return null;
      }
      World world = build(plugin, name, kind, seed);
      if (world == null) {
         return null;
      }
      if (kind == Kind.VOID) {
         for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
               world.getBlockAt(x, 64, z).setType(Material.STONE);
            }
         }
         world.setSpawnLocation(new Location(world, 0.5, 65.0, 0.5));
      }
      remember(plugin, name, kind);
      return world;
   }

   /** Loads an existing world folder (e.g. one copied in by hand) and remembers it. */
   public static World load(JavaPlugin plugin, String name, Kind kind, boolean remember) {
      World loaded = Bukkit.getWorld(name);
      if (loaded != null) {
         return loaded;
      }
      World clash = Bukkit.getWorld(NamespacedKey.minecraft(name));
      if (clash != null) {
         plugin.getLogger().severe("World key minecraft:" + name + " is already used by '" + clash.getName() + "'.");
         return null;
      }
      if (!new File(Bukkit.getWorldContainer(), name).isDirectory()) {
         if (remember) {
            plugin.getLogger().warning("No '" + name + "' world folder found; nothing to load.");
         }
         return null;
      }
      World world = build(plugin, name, kind, null);
      if (world != null && remember) {
         remember(plugin, name, kind);
      }
      return world;
   }

   /** Unloads a world (saving it). Players in it must already be moved out. */
   public static boolean unload(JavaPlugin plugin, World world, boolean forget) {
      String name = world.getName();
      if (!Bukkit.unloadWorld(world, true)) {
         return false;
      }
      if (forget) {
         forget(plugin, name);
      }
      return true;
   }

   /** Unloads (without saving) and deletes a world folder. */
   public static boolean delete(JavaPlugin plugin, World world) {
      String name = world.getName();
      File folder = world.getWorldFolder();
      if (!Bukkit.unloadWorld(world, false)) {
         return false;
      }
      forget(plugin, name);
      Bukkit.getAsyncScheduler().runNow(plugin, task -> {
         try (Stream<Path> walk = Files.walk(folder.toPath())) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
         } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not fully delete world folder " + folder, e);
         }
      });
      return true;
   }

   public static boolean isMainWorld(World world) {
      return Bukkit.getWorlds().indexOf(world) <= 2 && Bukkit.getWorlds().indexOf(world) >= 0;
   }

   public static Kind kindOf(JavaPlugin plugin, World world) {
      Kind saved = Kind.parse(YamlConfiguration.loadConfiguration(file(plugin)).getString("worlds." + world.getName()));
      if (saved != null) {
         return saved;
      }
      return switch (world.getEnvironment()) {
         case NETHER -> Kind.NETHER;
         case THE_END -> Kind.END;
         default -> Kind.NORMAL;
      };
   }

   private static void remember(JavaPlugin plugin, String name, Kind kind) {
      File file = file(plugin);
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      yaml.set("worlds." + name, kind.id());
      save(plugin, yaml, file, name);
   }

   private static void forget(JavaPlugin plugin, String name) {
      File file = file(plugin);
      YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
      if (yaml.contains("worlds." + name)) {
         yaml.set("worlds." + name, null);
         save(plugin, yaml, file, name);
      }
   }

   private static void save(JavaPlugin plugin, YamlConfiguration yaml, File file, String name) {
      try {
         yaml.save(file);
      } catch (IOException e) {
         plugin.getLogger().log(Level.SEVERE, "Could not update worlds.yml for '" + name + "'.", e);
      }
   }

   private static File file(JavaPlugin plugin) {
      return new File(plugin.getDataFolder(), "essentials/worlds.yml");
   }

   private static World build(JavaPlugin plugin, String name, Kind kind, Long seed) {
      long started = System.currentTimeMillis();
      World world;
      try {
         WorldCreator creator = new WorldCreator(name);
         switch (kind) {
            case NETHER -> creator.environment(Environment.NETHER);
            case END -> creator.environment(Environment.THE_END);
            case FLAT -> creator.environment(Environment.NORMAL).type(WorldType.FLAT).generateStructures(false).generatorSettings(FLAT_LAYERS);
            case AMPLIFIED -> creator.environment(Environment.NORMAL).type(WorldType.AMPLIFIED);
            case VOID -> creator.environment(Environment.NORMAL).generator(new VoidGenerator()).generateStructures(false);
            default -> creator.environment(Environment.NORMAL);
         }
         if (seed != null) {
            creator.seed(seed);
         }
         world = creator.createWorld();
      } catch (RuntimeException e) {
         plugin.getLogger().log(Level.SEVERE, "Could not load the " + name + " world.", e);
         return null;
      }
      if (world == null) {
         plugin.getLogger().warning("Could not load the " + name + " world.");
         return null;
      }
      plugin.getLogger().info("Loaded " + kind.id() + " world '" + world.getName() + "' in " + (System.currentTimeMillis() - started) + " ms.");
      return world;
   }

   /** Empty generator; also exposed as the 'DarkCore' generator so Multiverse can use it. */
   public static final class VoidGenerator extends ChunkGenerator {
   }
}
