package me.better.darkcore.essentials.command;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import me.better.darkcore.essentials.EssentialsConfig;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.FoliaTasks;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public class AnnouncementCommand implements CommandExecutor, TabCompleter {
   private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
   private static final Pattern LEGACY_CODE = Pattern.compile("(?i)&[0-9a-f]");
   private static final Pattern HEX = Pattern.compile("(?i)&?#[0-9a-f]{6}");
   private final EssentialsModule module;

   public AnnouncementCommand(EssentialsModule module) {
      this.module = module;
   }

   private EssentialsConfig config() {
      return this.module.getConfig();
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission("darkcore.essentials.announcement")) {
         sender.sendMessage(this.module.getMessages().get("no-permission"));
         return true;
      } else if (args.length == 0) {
         this.sendUsage(sender, label);
         return true;
      } else {
         this.announce(new ArrayList<>(Bukkit.getOnlinePlayers()), String.join(" ", args));
         if (!(sender instanceof Player) && this.config().isAnnouncementChat()) {
            for (String line : this.chatLines(String.join(" ", args))) {
               sender.sendMessage(line);
            }
         }

         return true;
      }
   }

   private void sendUsage(CommandSender sender, String label) {
      sender.sendMessage(this.module.getMessages().getOrDefault("announcement-usage", "&fUsage: &#FF003E/%command% <message>", Map.of("%command%", label)));
   }

   private void announce(Collection<? extends Player> targets, String rawMessage) {
      List<String> lines = this.formattedLines(rawMessage);
      Key font = fontKey(this.config().getAnnouncementFont());
      Key titleFont = fontKey(this.config().getAnnouncementTitleFont());
      Component title = withFont(LEGACY.deserialize(ColorUtil.color(this.config().getAnnouncementTitle())), titleFont);
      Component subtitle = withFont(LEGACY.deserialize(lines.get(0)), font);
      Component secondLine = lines.size() > 1 ? withFont(LEGACY.deserialize(lines.get(1)), font) : null;
      int staySeconds = this.config().getAnnouncementStaySeconds();
      Title screenTitle = Title.title(title, subtitle, Times.times(Duration.ofMillis(500L), Duration.ofSeconds(staySeconds), Duration.ofSeconds(1L)));
      List<String> chat = this.config().isAnnouncementChat() ? this.chatLines(rawMessage) : List.of();
      List<UUID> ids = new ArrayList<>();

      for (Player player : targets) {
         player.showTitle(screenTitle);
         this.playSound(player);

         for (String line : chat) {
            player.sendMessage(line);
         }

         ids.add(player.getUniqueId());
      }

      if (secondLine != null) {
         this.showSecondLine(ids, secondLine, staySeconds);
      }
   }

   private List<String> formattedLines(String rawMessage) {
      String prefix = ColorUtil.color(normalizeColorOrWhite(this.config().getAnnouncementMessageColor()) + this.styleCodes());
      return wrap(prefix + ColorUtil.color(rawMessage), this.config().getAnnouncementLineLength());
   }

   private List<String> chatLines(String rawMessage) {
      List<String> chat = new ArrayList<>();
      chat.add("");
      chat.add(ColorUtil.color(this.config().getAnnouncementTitle()));
      chat.addAll(this.formattedLines(rawMessage));
      chat.add("");
      return chat;
   }

   private void showSecondLine(List<UUID> ids, Component line, int staySeconds) {
      this.sendActionBar(ids, line);

      for (int second = 1; second < staySeconds; second++) {
         FoliaTasks.globalLater(this.module.getPlugin(), () -> this.sendActionBar(ids, line), second * 20L);
      }
   }

   private void sendActionBar(List<UUID> ids, Component line) {
      for (UUID id : ids) {
         Player player = Bukkit.getPlayer(id);
         if (player != null) {
            player.sendActionBar(line);
         }
      }
   }

   private void playSound(Player player) {
      String name = this.config().getAnnouncementSound();
      float volume = this.config().getAnnouncementVolume();
      float pitch = this.config().getAnnouncementPitch();
      Sound sound = bukkitSound(name);
      if (sound != null) {
         player.playSound(player.getLocation(), sound, volume, pitch);
      } else {
         player.playSound(player.getLocation(), name.toLowerCase(Locale.ROOT), volume, pitch);
      }
   }

   private static Sound bukkitSound(String name) {
      try {
         return Sound.valueOf(name.toUpperCase(Locale.ROOT).replace('.', '_'));
      } catch (IllegalArgumentException var2) {
         return null;
      }
   }

   private static Component withFont(Component component, Key font) {
      return font == null ? component : component.font(font);
   }

   private static Key fontKey(String font) {
      if (font != null && !font.isBlank() && !font.equalsIgnoreCase("default") && !font.equalsIgnoreCase("minecraft:default")) {
         try {
            return Key.key(font.toLowerCase(Locale.ROOT));
         } catch (InvalidKeyException var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   private String styleCodes() {
      StringBuilder codes = new StringBuilder();

      for (String style : this.config().getAnnouncementStyles()) {
         String var4 = style.toLowerCase(Locale.ROOT);
         switch (var4) {
            case "bold":
               codes.append("&l");
               break;
            case "italic":
               codes.append("&o");
               break;
            case "underline":
               codes.append("&n");
               break;
            case "strikethrough":
               codes.append("&m");
         }
      }

      return codes.toString();
   }

   static String normalizeColor(String input) {
      if (input != null && !input.isBlank()) {
         String value = input.trim();
         if (HEX.matcher(value).matches()) {
            return value.startsWith("&") ? value : "&" + value;
         } else if (LEGACY_CODE.matcher(value).matches()) {
            return value.toLowerCase(Locale.ROOT);
         } else {
            try {
               ChatColor named = ChatColor.valueOf(value.toUpperCase(Locale.ROOT).replace(' ', '_'));
               if (named.isColor()) {
                  return "&" + named.getChar();
               }
            } catch (IllegalArgumentException var3) {
            }

            return null;
         }
      } else {
         return "&f";
      }
   }

   static List<String> wrap(String message, int maxLength) {
      if (ChatColor.stripColor(message).length() <= maxLength) {
         return List.of(message);
      } else {
         String[] words = message.split(" ");
         StringBuilder first = new StringBuilder();

         int index;
         for (index = 0; index < words.length; index++) {
            String candidate = first.length() == 0 ? words[index] : first + " " + words[index];
            if (first.length() > 0 && ChatColor.stripColor(candidate).length() > maxLength) {
               break;
            }

            first.setLength(0);
            first.append(candidate);
         }

         if (index >= words.length) {
            return List.of(message);
         } else {
            StringBuilder second = new StringBuilder(ChatColor.getLastColors(first.toString()));

            for (int i = index; i < words.length; i++) {
               if (i > index) {
                  second.append(' ');
               }

               second.append(words[i]);
            }

            return List.of(first.toString(), second.toString());
         }
      }
   }

   private static String normalizeColorOrWhite(String color) {
      String normalized = normalizeColor(color);
      return normalized == null ? "&f" : normalized;
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return new ArrayList<>();
   }
}
