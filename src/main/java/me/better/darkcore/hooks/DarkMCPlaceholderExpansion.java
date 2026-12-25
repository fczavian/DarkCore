package me.better.darkcore.hooks;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.better.darkcore.DarkCore;
import me.better.darkcore.cosmetics.tag.TagModule;
import me.better.darkcore.crates.CrateModule;
import me.better.darkcore.economy.Currency;
import me.better.darkcore.economy.EconomyModule;
import me.better.darkcore.economy.LeaderboardEntry;
import me.better.darkcore.killstreak.KillStreakModule;
import me.better.darkcore.leaderboard.LeaderboardModule;
import me.better.darkcore.leaderboard.LeaderboardTopEntry;
import me.better.darkcore.rtp.RtpModule;
import me.better.darkcore.rtp.queue.RtpQueueModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.NumberFormatUtil;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

public class DarkMCPlaceholderExpansion extends PlaceholderExpansion {
   private static final Pattern TOP_PATTERN = Pattern.compile("^top_([a-z]+)_(name|value|value_short)_(\\d+)$");
   private static final List<String> OWN_STATS = List.of("kills", "deaths", "blockmined", "playtime");
   private final DarkCore plugin;

   public DarkMCPlaceholderExpansion(DarkCore plugin) {
      this.plugin = plugin;
   }

   public String getIdentifier() {
      return "darkcore";
   }

   public String getAuthor() {
      return "better";
   }

   public String getVersion() {
      return this.plugin.getDescription().getVersion();
   }

   public boolean persist() {
      return true;
   }

   public String onRequest(OfflinePlayer player, String params) {
      if (player != null && params != null) {
         String lower = params.toLowerCase(Locale.ROOT);
         if (lower.equals("player_name") || lower.equals("player")) {
            String name = player.getName();
            return name == null ? "" : name;
         }
         if (lower.equals("tag")) {
            return this.tagModule().map(module -> ColorUtil.color(module.getTabSuffix(player.getUniqueId()))).orElse("");
         } else if (lower.equals("tag_raw")) {
            return this.tagModule().flatMap(module -> module.getEquippedDisplay(player.getUniqueId())).map(ColorUtil::color).orElse("");
         } else if (lower.equals("claimblocks")) {
         return claimBlocks(player);
      } else if (lower.equals("playtime_hours")) {
            Player online = player.getPlayer();
            return online == null ? "0" : String.valueOf(online.getStatistic(Statistic.PLAY_ONE_MINUTE) / 72000);
         } else if (lower.equals("hearts")) {
            Player online = player.getPlayer();
            if (online == null) {
               return "0";
            } else {
               AttributeInstance max = online.getAttribute(Attribute.MAX_HEALTH);
               double health = max != null ? max.getValue() : 20.0;
               return String.valueOf(Math.round(health / 2.0));
            }
         } else if (lower.startsWith("rtpzone_")) {
            Optional<RtpQueueModule> zone = this.plugin
               .getModuleManager()
               .get("rtp")
               .filter(RtpModule.class::isInstance)
               .map(RtpModule.class::cast)
               .map(RtpModule::getQueueModule)
               .filter(Objects::nonNull);
            if (!zone.isEmpty() && zone.get().getZoneService() != null) {
               return switch (lower) {
                  case "rtpzone_timer" -> String.valueOf(zone.get().getZoneService().getSecondsLeft());
                  case "rtpzone_players" -> String.valueOf(zone.get().getZoneService().getPlayersInZone());
                  case "rtpzone_world" -> zone.get().getConfig().getZoneWorldDisplay();
                  default -> null;
               };
            } else {
               return lower.equals("rtpzone_world") ? "" : "0";
            }
         } else if (lower.equals("killstreak_best") || lower.startsWith("killstreak_top_")) {
            Optional<KillStreakModule> module = this.plugin
               .getModuleManager()
               .get("killstreak")
               .filter(KillStreakModule.class::isInstance)
               .map(KillStreakModule.class::cast);
            if (module.isEmpty()) {
               return "0";
            } else if (lower.equals("killstreak_best")) {
               return String.valueOf(module.get().getBest(player.getUniqueId()));
            } else {
               String[] parts = lower.substring("killstreak_top_".length()).split("_", 2);

               try {
                  int rank = Integer.parseInt(parts[0]);
                  List<Entry<UUID, Integer>> top = module.get().getTopBest();
                  boolean wantsName = parts.length > 1 && parts[1].equals("name");
                  if (rank >= 1 && rank <= top.size()) {
                     Entry<UUID, Integer> entry = top.get(rank - 1);
                     if (!wantsName) {
                        return String.valueOf(entry.getValue());
                     } else {
                        String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
                        return name != null ? name : "-";
                     }
                  } else {
                     return wantsName ? "-" : "0";
                  }
               } catch (NumberFormatException var12) {
                  return "";
               }
            }
         } else if (lower.equals("killstreak")) {
            return this.plugin
               .getModuleManager()
               .get("killstreak")
               .filter(KillStreakModule.class::isInstance)
               .map(module -> String.valueOf(((KillStreakModule)module).getStreak(player.getUniqueId())))
               .orElse("0");
         } else {
            if (lower.startsWith("balance_short_")) {
               String currencyId = lower.substring("balance_short_".length());
               return this.economyModule()
                  .flatMap(
                     module -> module.getCurrencies()
                        .get(currencyId)
                        .map(currency -> NumberFormatUtil.abbreviate(module.getService().getBalance(player.getUniqueId(), currency)))
                  )
                  .orElse("0");
            } else if (lower.startsWith("balance_")) {
               String currencyId = lower.substring("balance_".length());
               return this.economyModule()
                  .flatMap(module -> module.getCurrencies().get(currencyId).map(currency -> this.formatBalance(module, player, currency)))
                  .orElse("0");
            } else if (lower.startsWith("crate_key_")) {
               String key = lower.substring("crate_key_".length());
               return this.crateModule().map(module -> {
                  if (!module.getKeyRegistry().exists(key)) {
                     return "0";
                  } else {
                     Player online = player.getPlayer();
                     if (online != null) {
                        return String.valueOf(module.getKeyCount(online, key));
                     } else {
                        return module.getKeyRegistry().isPhysical(key) ? "0" : String.valueOf(module.getKeyStorage().getBalance(player.getUniqueId(), key));
                     }
                  }
               }).orElse("0");
            } else if (lower.startsWith("stat_")) {
               String stat = lower.substring("stat_".length());
               return !OWN_STATS.contains(stat)
                  ? null
                  : this.leaderboardModule()
                     .map(module -> this.formatStat(stat, module.getService().getValue(player.getUniqueId(), stat)))
                     .orElse(stat.equals("playtime") ? "0h 0m" : "0");
            } else {
               Matcher topMatcher = TOP_PATTERN.matcher(lower);
               if (topMatcher.matches()) {
                  String stat = topMatcher.group(1);
                  String mode = topMatcher.group(2);
                  int rank = Integer.parseInt(topMatcher.group(3));
                  if (rank < 1) {
                     return mode.equals("name") ? "" : "0";
                  } else {
                     return this.resolveTop(stat, rank, mode);
                  }
               } else {
                  return null;
               }
            }
         }
      } else {
         return "";
      }
   }

   private String resolveTop(String stat, int rank, String mode) {
      boolean wantName = mode.equals("name");
      boolean wantShort = mode.equals("value_short");
      Optional<EconomyModule> economy = this.economyModule();
      Optional<Currency> currency = economy.flatMap(module -> module.getCurrencies().get(stat));
      if (economy.isPresent() && currency.isPresent()) {
         List<LeaderboardEntry> top = economy.get().getService().getLeaderboard(currency.get().getId());
         if (rank > top.size()) {
            return wantName ? "" : "0";
         } else {
            LeaderboardEntry entry = top.get(rank - 1);
            if (wantName) {
               return entry.getName();
            } else {
               return wantShort ? NumberFormatUtil.abbreviate(entry.getBalance()) : this.formatStat(stat, entry.getBalance());
            }
         }
      } else if (OWN_STATS.contains(stat)) {
         List<LeaderboardTopEntry> top = this.leaderboardModule().map(module -> module.getService().getTop(stat)).orElse(List.of());
         if (rank > top.size()) {
            return wantName ? "" : (stat.equals("playtime") ? "0h 0m" : "0");
         } else {
            LeaderboardTopEntry entry = top.get(rank - 1);
            if (wantName) {
               return entry.name();
            } else {
               return wantShort && !stat.equals("playtime") ? NumberFormatUtil.abbreviate(entry.value()) : this.formatStat(stat, entry.value());
            }
         }
      } else {
         return null;
      }
   }

   private String formatBalance(EconomyModule module, OfflinePlayer player, Currency currency) {
      double balance = module.getService().getBalance(player.getUniqueId(), currency);
      return this.formatStat(currency.getId(), currency.isDecimal() ? balance : Math.round(balance));
   }

   private String formatStat(String stat, double value) {
      if (stat.equals("playtime")) {
         return this.formatPlaytime(value);
      } else {
         Optional<Currency> currency = this.economyModule().flatMap(module -> module.getCurrencies().get(stat));
         if (currency.isPresent() && currency.get().isDecimal()) {
            return value == Math.rint(value) ? String.valueOf((long)value) : String.format(Locale.ROOT, "%.2f", value);
         } else {
            return String.valueOf(Math.round(value));
         }
      }
   }

   private String formatPlaytime(double totalSeconds) {
      long seconds = Math.max(0L, Math.round(totalSeconds));
      long hours = seconds / 3600L;
      long minutes = seconds % 3600L / 60L;
      return hours + "h " + minutes + "m";
   }

   private Optional<TagModule> tagModule() {
      return this.plugin.getModuleManager().get("tag").filter(TagModule.class::isInstance).map(TagModule.class::cast);
   }

   private Optional<EconomyModule> economyModule() {
      return this.plugin.getModuleManager().get("economy").filter(EconomyModule.class::isInstance).map(EconomyModule.class::cast);
   }

   private Optional<LeaderboardModule> leaderboardModule() {
      return this.plugin.getModuleManager().get("leaderboard").filter(LeaderboardModule.class::isInstance).map(LeaderboardModule.class::cast);
   }

   private Optional<CrateModule> crateModule() {
      return this.plugin.getModuleManager().get("crates").filter(CrateModule.class::isInstance).map(CrateModule.class::cast);
   }

   /** Claim blocks the player can still spend, from GriefPrevention (0 if it isn't installed). */
   private static String claimBlocks(OfflinePlayer player) {
      if (org.bukkit.Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) {
         return "0";
      }
      try {
         me.ryanhamshire.GriefPrevention.PlayerData data =
            me.ryanhamshire.GriefPrevention.GriefPrevention.instance.dataStore.getPlayerData(player.getUniqueId());
         return String.format(java.util.Locale.ROOT, "%,d", data.getRemainingClaimBlocks());
      } catch (Throwable ex) {
         return "0";
      }
   }}
