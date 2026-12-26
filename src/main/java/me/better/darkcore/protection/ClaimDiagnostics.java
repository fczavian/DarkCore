package me.better.darkcore.protection;

import java.util.ArrayList;
import java.util.List;
import me.better.darkcore.hooks.GriefPreventionHook;
import me.better.darkcore.hooks.WorldGuardHook;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class ClaimDiagnostics {
   private ClaimDiagnostics() {}

   public static String summary() {
      List<String> bindings = new ArrayList<>();
      for (String name : List.of("claim", "trust", "untrust", "claimslist", "abandonclaim", "lands", "res", "rg")) {
         var command = Bukkit.getPluginCommand(name);
         if (command != null) bindings.add("/" + name + "=" + command.getPlugin().getName());
      }
      return "GriefPrevention=" + status("GriefPrevention") + ", WorldGuard=" + status("WorldGuard")
         + ". Bukkit command owners: " + (bindings.isEmpty() ? "none detected" : String.join(", ", bindings));
   }

   private static String status(String name) {
      var plugin = Bukkit.getPluginManager().getPlugin(name);
      return plugin == null ? "absent" : plugin.isEnabled() ? "enabled " + plugin.getDescription().getVersion() : "disabled";
   }

   public static void report(CommandSender sender) {
      sender.sendMessage(summary());
      sender.sendMessage("Required provider availability: " + (LandAccess.providersReady() ? "ready" : "blocked"));
      if (!(sender instanceof Player player)) return;
      var block = player.getTargetBlockExact(6);
      if (block == null || !Bukkit.isOwnedByCurrentRegion(block.getLocation())) {
         sender.sendMessage("Look directly at a nearby block and run /darkcore claims again.");
         return;
      }
      var at = block.getLocation();
      sender.sendMessage(block.getType() + " in " + at.getWorld().getName() + " at " + block.getX() + ", " + block.getY() + ", " + block.getZ());
      try {
         if (Bukkit.getPluginManager().isPluginEnabled("GriefPrevention")) sender.sendMessage(GriefPreventionHook.describe(at));
         if (WorldGuardHook.isPresent()) sender.sendMessage("WorldGuard regions: " + WorldGuardHook.regionIds(at));
         sender.sendMessage("Land storage check for YOU: " + LandAccess.allows(player, at, LandAccess.Action.STORAGE)
            + ". Separate ownership, locks and other players' permissions may differ.");
      } catch (RuntimeException | LinkageError ex) {
         sender.sendMessage("Provider query failed: " + ex.getClass().getSimpleName());
      }
   }
}
