package me.better.darkcore.essentials.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class OnlineCommand implements CommandExecutor {
   private final EssentialsModule module;

   public OnlineCommand(EssentialsModule module) {
      this.module = module;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      boolean seesVanished = !(sender instanceof Player) || sender.hasPermission("darkcore.essentials.vanish");
      List<Player> shown = new ArrayList<>();

      for (Player online : Bukkit.getOnlinePlayers()) {
         if (!this.module.isVanished(online.getUniqueId()) || seesVanished) {
            shown.add(online);
         }
      }

      shown.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
      String nameFormat = this.module.getMessages().getRawOrDefault("online-name", "&f%player%");
      String vanishedFormat = this.module.getMessages().getRawOrDefault("online-name-vanished", "&7%player% &8(vanished)");
      String separator = this.module.getMessages().getRawOrDefault("online-separator", "&7, ");
      StringBuilder names = new StringBuilder();

      for (int i = 0; i < shown.size(); i++) {
         Player player = shown.get(i);
         String format = this.module.isVanished(player.getUniqueId()) ? vanishedFormat : nameFormat;
         if (i > 0) {
            names.append(separator);
         }

         names.append(format.replace("%player%", player.getName()));
      }

      Map<String, String> placeholders = Map.of("%online%", String.valueOf(shown.size()), "%max%", String.valueOf(Bukkit.getMaxPlayers()));
      sender.sendMessage(this.module.getMessages().getOrDefault("online-header", "&fThere are &#FF003E%online% &fplayers online:", placeholders));
      if (!shown.isEmpty()) {
         sender.sendMessage(names.toString());
      }

      return true;
   }
}
