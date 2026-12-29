package me.better.darkcore.essentials.command;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.DarkGuards;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpectateCommand implements TabExecutor, Listener {
   private final JavaPlugin plugin;
   private final NamespacedKey origin;
   private final Map<UUID, Player> pending = new ConcurrentHashMap<>();
   private final java.util.Set<UUID> returning = ConcurrentHashMap.newKeySet();

   public SpectateCommand(JavaPlugin plugin) {
      this.plugin = plugin;
      origin = new NamespacedKey(plugin, "spectate_origin");
      plugin.getCommand("spectate").setExecutor(this);
      Bukkit.getPluginManager().registerEvents(this, plugin);
      for (Player p : Bukkit.getOnlinePlayers()) recover(p);
   }

   @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player p) || !p.hasPermission("darkcore.spectate")) return true;
      if (args.length == 0) {
         if (!p.getPersistentDataContainer().has(origin)) p.sendMessage("§b/spectate §f<player>");
         else restore(p);
         return true;
      }
      if (args.length != 1) return false;
      Player target = Bukkit.getPlayerExact(args[0]);
      if (target == null || target == p || !p.canSee(target)) {
         p.sendMessage("§cChoose another online player.");
         return true;
      }
      if (p.getPersistentDataContainer().has(origin)) {
         leaveLink(p);
         return true;
      }
      p.getPersistentDataContainer().set(origin, PersistentDataType.STRING, p.getGameMode().name());
      pending.put(p.getUniqueId(), target);
      p.setGameMode(GameMode.SPECTATOR);
      if (target.getScheduler().run(plugin, task -> {
         Location destination = target.getLocation();
         FoliaTasks.entity(plugin, p, () -> {
            if (pending.get(p.getUniqueId()) != target) return;
            if (p.getGameMode() != GameMode.SPECTATOR) { restore(p); return; }
            p.teleportAsync(destination).whenComplete((ok, error) -> FoliaTasks.entity(plugin, p, () -> {
               if (pending.get(p.getUniqueId()) != target) return;
               pending.remove(p.getUniqueId(), target);
               if (error != null || !ok || p.getGameMode() != GameMode.SPECTATOR) {
                  p.sendMessage("§cCould not reach that player.");
                  restore(p);
                  return;
               }
               leaveLink(p);
            }));
         });
      }, () -> FoliaTasks.entity(plugin, p, () -> {
         if (pending.remove(p.getUniqueId(), target)) restore(p);
      })) == null) restore(p);
      return true;
   }

   private void leaveLink(Player p) {
      p.sendMessage(net.kyori.adventure.text.Component.text("◆ Leave spectator",
            net.kyori.adventure.text.format.NamedTextColor.RED, net.kyori.adventure.text.format.TextDecoration.BOLD)
         .hoverEvent(net.kyori.adventure.text.Component.text("Return to spawn"))
         .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/darkcore:spectate")));
   }

   private void restore(Player p) {
      String value = p.getPersistentDataContainer().get(origin, PersistentDataType.STRING);
      if (value == null || !returning.add(p.getUniqueId())) return;
      pending.remove(p.getUniqueId());
      if (p.getGameMode() == GameMode.SPECTATOR) p.setSpectatorTarget(null);
      GameMode previous = GameMode.valueOf(value.substring(value.lastIndexOf(" ") + 1));
      var essentials = DarkGuards.module("essentials", EssentialsModule.class);
      Location back = essentials == null ? null : essentials.getLocationStorage().getSpawn();
      if (back == null) back = Bukkit.getWorlds().getFirst().getSpawnLocation();
      p.teleportAsync(back).whenComplete((ok, error) -> FoliaTasks.entity(plugin, p, () -> {
         returning.remove(p.getUniqueId());
         if (error == null && ok) {
            p.setGameMode(previous);
            if (p.getGameMode() == previous) {
               p.getPersistentDataContainer().remove(origin);
               p.sendMessage("§aSpectating ended.");
               return;
            }
         }
         p.sendMessage("§cReturn failed. §fUse /spectate to retry.");
      }));
   }

   private void recover(Player p) {
      if (p.getPersistentDataContainer().has(origin)) FoliaTasks.entity(plugin, p, () -> restore(p));
   }

   @EventHandler public void join(PlayerJoinEvent e) { recover(e.getPlayer()); }

   @EventHandler public void quit(PlayerQuitEvent e) {
      pending.remove(e.getPlayer().getUniqueId());
      returning.remove(e.getPlayer().getUniqueId());
   }

   @Override public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player p) || !p.hasPermission("darkcore.spectate") || args.length != 1) return List.of();
      return Bukkit.getOnlinePlayers().stream().filter(t -> t != p && p.canSee(t)).map(Player::getName)
         .filter(name -> name.regionMatches(true, 0, args[0], 0, args[0].length())).toList();
   }
}
