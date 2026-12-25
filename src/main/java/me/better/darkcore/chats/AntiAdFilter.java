package me.better.darkcore.chats;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AntiAdFilter {
   private static final Pattern DISCORD_PATTERN = Pattern.compile("(discord\\.gg/|discordapp\\.com/invite/|discord\\.com/invite/)([\\w-]+)", 2);
   private static final Pattern WEBSITE_PATTERN = Pattern.compile(
      "\\b((?:https?://)?(?:www\\.)?[a-z0-9-]+\\.(?:com|net|org|fun|gg|xyz|io|me|co|store|shop|tv|gg|to|link)(?:/\\S*)?)\\b", 2
   );
   private static final Pattern IP_PATTERN = Pattern.compile("\\b(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})(:\\d{1,5})?\\b");
   private final boolean enabled;
   private final boolean blockDiscord;
   private final boolean blockWebsites;
   private final boolean blockIps;
   private final List<String> whitelist;

   public AntiAdFilter(boolean enabled, boolean blockDiscord, boolean blockWebsites, boolean blockIps, List<String> whitelist) {
      this.enabled = enabled;
      this.blockDiscord = blockDiscord;
      this.blockWebsites = blockWebsites;
      this.blockIps = blockIps;
      this.whitelist = whitelist.stream().map(String::toLowerCase).toList();
   }

   public boolean isBlocked(String message) {
      if (!this.enabled) {
         return false;
      } else {
         if (this.blockDiscord) {
            Matcher matcher = DISCORD_PATTERN.matcher(message);
            if (matcher.find() && !this.isWhitelisted(matcher.group())) {
               return true;
            }
         }

         if (this.blockIps) {
            Matcher matcher = IP_PATTERN.matcher(message);

            while (matcher.find()) {
               if (this.isValidIpOctets(matcher) && !this.isWhitelisted(matcher.group())) {
                  return true;
               }
            }
         }

         if (this.blockWebsites) {
            Matcher matcher = WEBSITE_PATTERN.matcher(message);

            while (matcher.find()) {
               String match = matcher.group();
               if (!this.isWhitelisted(match)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   private boolean isValidIpOctets(Matcher matcher) {
      for (int i = 1; i <= 4; i++) {
         int octet = Integer.parseInt(matcher.group(i));
         if (octet > 255) {
            return false;
         }
      }

      return true;
   }

   private boolean isWhitelisted(String match) {
      String lower = match.toLowerCase();

      for (String entry : this.whitelist) {
         if (lower.contains(entry) || entry.contains(lower)) {
            return true;
         }
      }

      return false;
   }
}
