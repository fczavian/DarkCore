package me.better.darkcore.essentials.command;

import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.yaml.snakeyaml.Yaml;

class PublicCommandChecks {
   public static void main(String[] args) throws Exception {
      try (var stream = PublicCommand.class.getResourceAsStream("/plugin.yml")) {
         Map<?, ?> yaml = new Yaml().load(stream);
         Map<?, ?> commands = (Map<?, ?>) yaml.get("commands");
         Map<?, ?> permissions = (Map<?, ?>) yaml.get("permissions");
         for (String name : List.of("sit", "lay", "top", "ping", "coords", "compass", "biome", "playtime")) {
            var node = "darkcore.essentials." + name;
            assert node.equals(((Map<?, ?>)commands.get(name)).get("permission")) : name;
            assert Boolean.TRUE.equals(((Map<?, ?>)permissions.get(node)).get("default")) : name;
         }
      }
      assert PublicCommand.direction(0).equals("South");
      assert PublicCommand.direction(90).equals("West");
      assert PublicCommand.direction(-90).equals("East");
      assert PublicCommand.direction(-180).equals("North");
      assert PublicCommand.direction(405).equals("Southwest");
      assert PublicCommand.duration(0).equals("0d 0h 0m");
      assert PublicCommand.duration(1200 * 1502).equals("1d 1h 2m");
      assert PublicCommand.allowedFloor(Material.STONE);
      for (var type : List.of(Material.BEDROCK, Material.AIR, Material.CAVE_AIR, Material.VOID_AIR,
         Material.MAGMA_BLOCK, Material.LAVA, Material.CACTUS, Material.CAMPFIRE)) {
         assert !PublicCommand.allowedFloor(type) : type;
      }
      System.out.println("Eight public permissions, compass, playtime and top exclusions passed");
   }
}
