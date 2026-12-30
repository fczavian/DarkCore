package me.better.darkcore.duel;

import java.util.*;
import java.util.jar.JarFile;
import me.better.darkcore.crates.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.yaml.snakeyaml.Yaml;

public class ModuleChecks {
   public static void main(String[] args) throws Exception {
      var data = new YamlConfiguration();
      var upgrade = me.better.darkcore.essentials.WorldLoader.class.getDeclaredMethod("upgradeSpawnPvp", org.bukkit.configuration.ConfigurationSection.class);
      upgrade.setAccessible(true);
      var spawn = data.createSection("spawn-world");
      spawn.set("pvp",false);
      spawn.set("hunger",false);
      assert (boolean)upgrade.invoke(null,spawn) && spawn.getBoolean("pvp") && !spawn.getBoolean("hunger");
      spawn.set("pvp",false);
      assert !(boolean)upgrade.invoke(null,spawn) && !spawn.getBoolean("pvp");
      var weights = CrateRegistry.class.getDeclaredMethod("weight", double.class, double.class);
      weights.setAccessible(true);
      for (double percent : new double[]{0, 1, 12.5, 50, 99.99}) {
         double weight = (double) weights.invoke(null, 31.0, percent);
         assert Math.abs(100*weight/(31+weight) - percent) < 0.00001;
      }
      for (double invalid : new double[]{-1, 100, 101, Double.NaN}) {
         try { weights.invoke(null, 31.0, invalid); throw new AssertionError(); }
         catch (java.lang.reflect.InvocationTargetException error) { assert error.getCause() instanceof IllegalArgumentException; }
      }
      var crate = new CrateDefinition("demo");
      var restore = CrateRegistry.class.getDeclaredMethod("restoreOrder", CrateDefinition.class, YamlConfiguration.class);
      restore.setAccessible(true);
      String a = "built:a:nbt:1", b = "built:b:nbt:2";
      crate.getRewards().addAll(List.of("sword","bread",a,b));
      data.set("reward-order", List.of("built:b","manual","built:a","manual"));
      restore.invoke(null, crate, YamlConfiguration.loadConfiguration(new java.io.StringReader(data.saveToString())));
      assert crate.getRewards().equals(List.of(b,"sword",a,"bread"));
      crate.getRewards().remove(b);
      restore.invoke(null, crate, data);
      assert crate.getRewards().equals(List.of("sword",a,"bread"));
      var world = (org.bukkit.World)java.lang.reflect.Proxy.newProxyInstance(ModuleChecks.class.getClassLoader(),
         new Class[]{org.bukkit.World.class}, (proxy, method, values) -> {if (method.getName().equals("getMaxHeight")) return 320; throw new UnsupportedOperationException();});
      var arena = new Arena("test", new org.bukkit.Location(world, 20, 80, 30), new org.bukkit.Location(world, -10, 60, -20));
      assert arena.contains(new org.bukkit.Location(world, -10, 60, -20), 0);
      assert !arena.contains(new org.bukkit.Location(world, -9, 65, 10), 2);
      assert arena.contains(new org.bukkit.Location(world, -8, 65, 10), 2);
      assert !arena.contains(new org.bukkit.Location(world, 19, 65, 10), 2);
      assert !arena.contains(new org.bukkit.Location(world, 21, 65, 10), 0);
      assert arena.overlaps(arena);
      int files = 0;
      try (JarFile jar = new JarFile(args[0])) {
         assert ArenaMaps.NAMES.size() == 10;
         for (String theme : ArenaMaps.NAMES) {
            var blueprint = ArenaMaps.read(jar.getInputStream(jar.getJarEntry("duels/maps/"+theme+".schem")));
            for (String block : blueprint.palette()) {
               String material = block.substring(10).split("\\[")[0].toUpperCase(Locale.ROOT);
               assert org.bukkit.Material.valueOf(material) != null;
            }
            var region = new Arena(theme, new org.bukkit.Location(world,0,0,0), new org.bukkit.Location(world,72,37,72));
            region.generated = true;
            region.enabled = true;
            region.spawns[0] = new org.bukkit.Location(world,13.5,4,36.5);
            region.spawns[1] = new org.bukkit.Location(world,59.5,4,36.5);
            var config = new YamlConfiguration();
            region.save(config.createSection(theme));
            assert config.getBoolean(theme+".generated") && config.getLocation(theme+".spawn2").getX()==59.5;
            assert region.roofY()==318 && !region.inFlightBounds(new org.bukkit.Location(world,36,318,36),0);
            assert region.ready() && region.editable(region.spawns[0]);
            assert region.inFlightBounds(new org.bukkit.Location(world,36,100,36), 2);
            assert !region.inFlightBounds(new org.bukkit.Location(world,68,100,36), 0);
            assert !region.inFlightBounds(new org.bukkit.Location(world,36,-1,36), 0);
            assert !region.editable(new org.bukkit.Location(world,56,5,56));
            assert !region.editable(new org.bukkit.Location(world,36,1,36));
            assert !region.editable(new org.bukkit.Location(world,36,36,36));
            for (int x=0;x<73;x++) for (int z=0;z<73;z++) for (int y=0;y<356;y++) {
               String block = blueprint.palette()[blueprint.blocks()[(y*73+z)*73+x]];
               if (y<2) assert block.equals("minecraft:bedrock");
               if (y>=38) {
                  double radius = Math.hypot(x-36,z-36);
                  assert block.equals(radius<34 && (radius>=32 || y>=354) ? "minecraft:barrier" : "minecraft:air");
                  continue;
               }
               if (y>=36) assert block.equals(Math.hypot(x-36,z-36)>=32 ? "minecraft:barrier" : "minecraft:air");
               if (y>=4 && Math.hypot(x-36,z-36)>=32) assert !block.equals("minecraft:air");
            }
            for (int x : new int[]{13,59}) {
               for (int y=3;y<=5;y++) {
                  int id = blueprint.blocks()[(y*73 + 36)*73+x];
                  assert blueprint.palette()[id].equals("minecraft:air") == (y>3);
               }
            }
         }
         System.out.println("10 packaged Sponge maps, block names and opposed spawns verified");
         for (var entry : Collections.list(jar.entries())) {
            if (!entry.getName().endsWith(".yml")) continue;
            try (var stream = jar.getInputStream(entry)) {
               Map<String,Object> cfg = new Yaml().load(stream);
               if (entry.getName().matches("essentials/menus/tpa(here|ccept)?[.]yml")) {
                  boolean accept = entry.getName().endsWith("tpaccept.yml");
                  var buttons = (Map<?,?>)cfg.get("items");
                  assert "GREEN_SHULKER_BOX".equals(((Map<?,?>)buttons.get(accept ? "accept" : "send")).get("material"));
                  assert "RED_SHULKER_BOX".equals(((Map<?,?>)buttons.get(accept ? "deny" : "cancel")).get("material"));
               }
               if (entry.getName().equals("plugin.yml")) {
                  var commands = (Map<?,?>) cfg.get("commands");
                  var permissions = (Map<?,?>) cfg.get("permissions");
                  assert "op".equals(((Map<?,?>)permissions.get("darkcore.essentials.item.admin")).get("default"));
                  assert "op".equals(((Map<?,?>)permissions.get("darkcore.invrestore.export")).get("default"));
                  assert "op".equals(((Map<?,?>)permissions.get("darkcore.invrestore.reload")).get("default"));
                  for (String name : List.of("invsave", "invview", "invrestore")) {
                     String node = "darkcore.invrestore." + name.substring(3);
                     assert commands.containsKey(name) : name;
                     assert node.equals(((Map<?,?>)commands.get(name)).get("permission"));
                     assert "op".equals(((Map<?,?>)permissions.get(node)).get("default"));
                  }
                  for (String name : List.of("sit","lay","playtime","top","queue","duel","leave"))
                     assert !((Map<?,?>)commands.get(name)).containsKey("permission");
                  assert "darkcore.duel.admin".equals(((Map<?,?>)commands.get("map")).get("permission"));
                  assert commands.keySet().containsAll(List.of("map","duel","queue","queueleave","leave","item","crate","trade"));
               }
               files++;
            }
         }
      }
      System.out.println("Reward reload, command registration and " + files + " YAML files passed");
   }
}
