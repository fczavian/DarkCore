package me.better.darkcore.essentials.command;

import java.util.List;
import java.util.Locale;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.protection.SafeTravel;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class PublicCommand implements TabExecutor {
   private static final String[] DIRECTIONS = {"South", "Southwest", "West", "Northwest", "North", "Northeast", "East", "Southeast"};
   private final EssentialsModule module;

   public PublicCommand(EssentialsModule module) {
      this.module = module;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(module.getMessages().get("player-only"));
         return true;
      }
      if (args.length != 0) return false;
      if (!me.better.darkcore.util.DarkGuards.allowedByDefault(player, "darkcore.essentials." + command.getName())) {
         player.sendMessage("§cYou do not have permission to use this command.");
         return true;
      }
      Location at = player.getLocation();
      switch (command.getName().toLowerCase(Locale.ROOT)) {
         case "ping" -> tell(player, "Ping", player.getPing() + " ms");
         case "coords" -> tell(player, at.getWorld().getName(), "X " + at.getBlockX() + "  Y " + at.getBlockY() + "  Z " + at.getBlockZ());
         case "compass" -> tell(player, "Facing", direction(at.getYaw()));
         case "biome" -> tell(player, "Biome", at.getBlock().getBiome().getKey().getKey().replace('_', ' '));
         case "playtime" -> tell(player, "Playtime", duration(player.getStatistic(Statistic.PLAY_ONE_MINUTE)));
         case "top" -> module.getTeleportService().startDelay(player, 5, () -> {
            if (me.better.darkcore.util.DarkGuards.allowedByDefault(player, "darkcore.essentials.top")) top(player, player.getLocation());
         });
         default -> { return false; }
      }
      return true;
   }

   private static void tell(Player player, String title, String value) {
      player.sendMessage(ColorUtil.color("&#64E9FF&l" + title + " &8» &f" + value));
   }

   static String direction(float yaw) {
      return DIRECTIONS[Math.floorMod(Math.round(yaw / 45f), 8)];
   }

   static String duration(int ticks) {
      int minutes = ticks / 1200;
      return minutes / 1440 + "d " + minutes / 60 % 24 + "h " + minutes % 60 + "m";
   }

   static boolean allowedFloor(Material type) {
      return type != Material.BARRIER && type != Material.BEDROCK && type != Material.AIR && type != Material.CAVE_AIR
         && type != Material.VOID_AIR && !SafeTravel.dangerous(type.name());
   }

   private void top(Player player, Location at) {
      World world = at.getWorld();
      int x = at.getBlockX(), z = at.getBlockZ();
      int ceiling = world.getMaxHeight();
      if (world.getEnvironment() == World.Environment.NETHER) ceiling = Math.min(ceiling, world.getLogicalHeight());
      int start = Math.min(ceiling - 3, world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING));
      for (int y = start; y >= at.getBlockY(); y--) {
         Block floor = world.getBlockAt(x, y, z);
         if (!floor.getType().isSolid() || !allowedFloor(floor.getType())) continue;
         Block feet = world.getBlockAt(x, y + 1, z);
         Block head = world.getBlockAt(x, y + 2, z);
         if (!clear(feet) || !clear(head)) continue;
         double surface = floor.getBoundingBox().getMaxY();
         if (surface <= at.getY() + 0.001 || surface > y + 1) continue;
         Location to = new Location(world, x + 0.5, surface, z + 0.5, at.getYaw(), at.getPitch());
         SafeTravel.checked(module.getPlugin(), player, to, LandAccess.Action.ENTER).whenComplete((result, error) ->
            FoliaTasks.entity(module.getPlugin(), player, () -> {
               if (result == SafeTravel.Outcome.SUCCESS) tell(player, "Top", "Reached Y " + to.getBlockY());
               else if (result == SafeTravel.Outcome.DENIED) player.sendMessage(ColorUtil.color("&cYou cannot teleport there."));
               else player.sendMessage(ColorUtil.color("&cCould not reach the top safely."));
            }));
         return;
      }
      player.sendMessage(ColorUtil.color("&cNo safe surface above you."));
   }

   private static boolean clear(Block block) {
      return block.isPassable() && !block.isLiquid() && !SafeTravel.dangerous(block.getType().name());
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return List.of();
   }
}
