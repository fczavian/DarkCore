package me.better.darkcore.socials;

import me.better.darkcore.util.ColorUtil;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

public class SocialsCommand implements CommandExecutor {
   private final SocialsModule module;
   private final String sectionKey;

   public SocialsCommand(SocialsModule module, String sectionKey) {
      this.module = module;
      this.sectionKey = sectionKey;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(this.module.getConsoleOnlyMessage());
         return true;
      } else {
         ConfigurationSection section = this.module.getSection(this.sectionKey);
         if (section == null) {
            return true;
         } else {
            int cooldownSeconds = section.getInt("cooldown", 0);
            long remaining = this.module.checkCooldown(player.getUniqueId(), this.sectionKey, cooldownSeconds);
            if (remaining > 0L) {
               if (this.module.shouldNotifyCooldown(player.getUniqueId(), this.sectionKey)) {
                  String message = section.getString("cooldown-message", "").replace("{time}", String.valueOf(remaining));
                  player.sendMessage(ColorUtil.color(message));
               }

               return true;
            } else {
               for (String line : section.getStringList("chat")) {
                  player.sendMessage(ColorUtil.color(line));
               }

               String soundName = section.getString("sound", "");
               if (soundName != null && !soundName.isBlank()) {
                  try {
                     player.playSound(player.getLocation(), Sound.valueOf(soundName.toUpperCase()), 1.0F, 1.0F);
                  } catch (IllegalArgumentException var13) {
                  }
               }

               return true;
            }
         }
      }
   }
}
