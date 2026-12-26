package me.better.darkcore.essentials.service;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.ban.BanListType;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.storage.PunishmentStorage;
import me.better.darkcore.essentials.util.TimeUtil;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ModerationService {
   private final EssentialsModule module;

   public ModerationService(EssentialsModule module) {
      this.module = module;
   }

   private PunishmentStorage storage() {
      return this.module.getPunishmentStorage();
   }

   private String staffName(CommandSender sender) {
      return sender instanceof Player player ? player.getName() : "CONSOLE";
   }

   private boolean guard(CommandSender staff, OfflinePlayer target) {
      if (staff instanceof Player player && player.getUniqueId().equals(target.getUniqueId())) {
         staff.sendMessage(this.module.getMessages().get("cannot-punish-self"));
         return false;
      } else if (target.isOp()) {
         staff.sendMessage(this.module.getMessages().get("cannot-punish-op"));
         return false;
      } else {
         return true;
      }
   }

   private void notifyStaff(CommandSender staff, String action, OfflinePlayer target, String reason) {
      String notification = this.module
         .getMessages()
         .get("staff-notify", Map.of("%staff%", this.staffName(staff), "%action%", action, "%player%", this.nameOf(target), "%reason%", reason));

      for (Player online : Bukkit.getOnlinePlayers()) {
         if (online.hasPermission("darkcore.essentials.moderation.notify")) {
            online.sendMessage(notification);
         }
      }
   }

   private void broadcastPunishment(OfflinePlayer target, String type, String reason) {
      for (String line : this.module
         .getMessages()
         .getLines("punish-broadcast", Map.of("%player%", this.nameOf(target), "%punish_type%", type, "%reason%", reason))) {
         Bukkit.broadcastMessage(line);
      }
   }

   private String nameOf(OfflinePlayer player) {
      return player.getName() != null ? player.getName() : player.getUniqueId().toString();
   }

   public void ban(CommandSender staff, OfflinePlayer target, String reason) {
      if (this.applyBan(staff, target, reason, null, this.module.getMessages().get("ban-reason", Map.of("%reason%", reason)))) {
         staff.sendMessage(this.module.getMessages().get("ban-player", Map.of("%player%", this.nameOf(target))));
         this.notifyStaff(staff, "banned", target, reason);
         this.broadcastPunishment(target, "banned", reason);
      }
   }

   public void tempban(CommandSender staff, OfflinePlayer target, String reason, long durationMs) {
      String time = TimeUtil.formatDuration(durationMs);
      String kick = this.module.getMessages().get("tempban-reason", Map.of("%time%", time, "%reason%", reason));
      if (this.applyBan(staff, target, reason, new Date(System.currentTimeMillis() + durationMs), kick)) {
         staff.sendMessage(this.module.getMessages().get("tempban-player", Map.of("%player%", this.nameOf(target), "%time%", time)));
         this.notifyStaff(staff, "temp-banned (" + time + ")", target, reason);
         this.broadcastPunishment(target, "temporarily banned", reason);
      }
   }

   public void unban(CommandSender staff, OfflinePlayer target) {
      this.unban(staff, target, this.nameOf(target));
   }

   /** Lifts the ban saved by DarkCore (found by UUID or name) and any Minecraft ban list entry for the player. */
   public void unban(CommandSender staff, OfflinePlayer target, String typedName) {
      String name = target != null && target.getName() != null ? target.getName() : typedName;
      UUID uuid = target == null ? null : target.getUniqueId();
      boolean darkcore = (uuid != null && this.storage().getActive(uuid, "BAN") != null) || this.storage().findActiveByName(name, "BAN") != null;
      boolean vanilla = this.pardonVanilla(target, name);
      if (darkcore || vanilla) {
         // Queue this behind any ban record that is still being committed.
         this.storage().revokeAll(uuid, name, "BAN");
         staff.sendMessage(this.module.getMessages().get("unban-player", Map.of("%player%", name)));
         this.notifyStaff(staff, "unbanned", target, "-");
      } else {
         staff.sendMessage(this.module.getMessages().get("unban-not-banned", Map.of("%player%", name)));
      }
   }

   // ------------------------------------------------------------ Minecraft's own ban list
   private boolean applyBan(CommandSender staff, OfflinePlayer target, String reason, Date expires, String kick) {
      if (!this.guard(staff, target)) return false;
      String name = this.nameOf(target);
      String source = this.staffName(staff);
      try {
         BanList<PlayerProfile> bans = this.vanillaList();
         PlayerProfile profile = target.getPlayerProfile();
         if (!target.getUniqueId().equals(profile.getId()) || bans.addBan(profile, reason, expires, source) == null
            || !bans.isBanned(profile)) {
            throw new IllegalStateException("Profile ban was not confirmed");
         }
      } catch (RuntimeException ex) {
         this.module.getPlugin().getLogger().log(Level.SEVERE, "Could not confirm Minecraft ban for " + name, ex);
         staff.sendMessage(this.module.getMessages().getOrDefault("ban-failed",
            "&cCould not confirm the Minecraft ban for %player%. Check the server log.", Map.of("%player%", name)));
         return false;
      }

      var plugin = this.module.getPlugin();
      this.storage().recordBan(target.getUniqueId(), name, reason, source, expires == null ? -1L : expires.getTime())
         .whenComplete((ignored, failure) -> {
            if (failure == null) return;
            plugin.getLogger().log(Level.SEVERE, "Minecraft banned " + name + " but DarkCore could not save the ban history", failure);
            if (plugin.isEnabled()) FoliaTasks.globalLater(plugin, () -> staff.sendMessage(this.module.getMessages().getOrDefault(
               "ban-history-failed", "&cMinecraft banned %player%, but saving the DarkCore record failed.", Map.of("%player%", name))), 1L);
         });
      Player online = target.getPlayer();
      if (online != null) {
         FoliaTasks.entity(plugin, online, () -> {
            if (this.vanillaList().isBanned(online.getPlayerProfile())) online.kickPlayer(kick);
         });
      }
      return true;
   }

   private BanList<PlayerProfile> vanillaList() {
      return Bukkit.getBanList(BanListType.PROFILE);
   }

   private BanEntry<PlayerProfile> vanillaEntry(OfflinePlayer target, String name) {
      try {
         for (BanEntry<PlayerProfile> entry : this.vanillaList().<BanEntry<PlayerProfile>>getEntries()) {
            PlayerProfile p = entry.getBanTarget();
            if (p == null) {
               continue;
            }
            boolean sameId = target != null && target.getUniqueId().equals(p.getId());
            boolean sameName = name != null && name.equalsIgnoreCase(p.getName());
            boolean live = entry.getExpiration() == null || entry.getExpiration().after(new Date());
            if ((sameId || sameName) && live) {
               return entry;
            }
         }
      } catch (RuntimeException ex) {
         this.module.getPlugin().getLogger().log(Level.WARNING, "Could not read Minecraft ban for " + name, ex);
      }
      return null;
   }

   private boolean pardonVanilla(OfflinePlayer target, String name) {
      boolean removed = false;
      try {
         BanEntry<PlayerProfile> entry;
         while ((entry = this.vanillaEntry(target, name)) != null) {
            this.vanillaList().pardon(entry.getBanTarget());
            removed = true;
         }
      } catch (RuntimeException ex) {
         this.module.getPlugin().getLogger().warning("[Bans] Could not remove " + name + " from banned-players.json: " + ex.getMessage());
      }
      return removed;
   }
   public PunishmentStorage.PunishmentRecord getActiveBan(UUID uuid) {
      return this.storage().getActive(uuid, "BAN");
   }

   public void checkban(CommandSender staff, OfflinePlayer target) {
      this.checkban(staff, target, this.nameOf(target));
   }

   public void checkban(CommandSender staff, OfflinePlayer target, String typedName) {
      String name = target != null && target.getName() != null ? target.getName() : typedName;
      PunishmentStorage.PunishmentRecord record = target == null ? null : this.getActiveBan(target.getUniqueId());
      if (record == null) {
         record = this.storage().findActiveByName(name, "BAN");
      }

      if (record != null) {
         staff.sendMessage(this.module.getMessages().get("checkban-banned",
            Map.of("%player%", name, "%reason%", record.reason(), "%expires%", TimeUtil.formatRemaining(record.expiresAt()))));
         return;
      }

      BanEntry<PlayerProfile> entry = this.vanillaEntry(target, name);
      if (entry != null) {
         String expires = entry.getExpiration() == null ? TimeUtil.formatRemaining(-1L) : TimeUtil.formatRemaining(entry.getExpiration().getTime());
         staff.sendMessage(this.module.getMessages().get("checkban-banned",
            Map.of("%player%", name, "%reason%", entry.getReason() == null ? "-" : entry.getReason(), "%expires%", expires)));
      } else {
         staff.sendMessage(this.module.getMessages().get("checkban-not-banned", Map.of("%player%", name)));
      }
   }

   public void banlist(CommandSender staff) {
      List<PunishmentStorage.PunishmentRecord> records = this.storage().listActive("BAN");
      java.util.Set<String> shown = new java.util.HashSet<>();
      java.util.List<String[]> rows = new java.util.ArrayList<>();
      for (PunishmentStorage.PunishmentRecord record : records) {
         if (shown.add(record.name().toLowerCase(java.util.Locale.ROOT))) {
            rows.add(new String[]{record.name(), record.reason()});
         }
      }

      try {
         for (BanEntry<PlayerProfile> entry : this.vanillaList().<BanEntry<PlayerProfile>>getEntries()) {
            PlayerProfile p = entry.getBanTarget();
            boolean live = entry.getExpiration() == null || entry.getExpiration().after(new Date());
            if (p != null && p.getName() != null && live && shown.add(p.getName().toLowerCase(java.util.Locale.ROOT))) {
               rows.add(new String[]{p.getName(), entry.getReason() == null ? "-" : entry.getReason()});
            }
         }
      } catch (RuntimeException ex) {
         this.module.getPlugin().getLogger().log(Level.WARNING, "Could not list Minecraft bans", ex);
      }

      if (rows.isEmpty()) {
         staff.sendMessage(this.module.getMessages().get("banlist-empty"));
      } else {
         staff.sendMessage(this.module.getMessages().get("banlist-header"));
         for (String[] row : rows) {
            staff.sendMessage(this.module.getMessages().get("banlist-entry", Map.of("%player%", row[0], "%reason%", row[1])));
         }
      }
   }
   public void banIp(CommandSender staff, String ip, String reason) {
      this.storage().addIpBan(ip, reason, this.staffName(staff));

      for (Player online : Bukkit.getOnlinePlayers()) {
         if (ip.equals(online.getAddress() != null ? online.getAddress().getAddress().getHostAddress() : null)) {
            online.kickPlayer(this.module.getMessages().get("ban-reason", Map.of("%reason%", reason)));
         }
      }

      staff.sendMessage(this.module.getMessages().get("ban-ip", Map.of("%value%", ip)));
   }

   public void unbanIp(CommandSender staff, String ip) {
      if (this.storage().removeIpBan(ip)) {
         staff.sendMessage(this.module.getMessages().get("unbanip-success", Map.of("%value%", ip)));
      } else {
         staff.sendMessage(this.module.getMessages().get("ban-ip-invalid"));
      }
   }

   public String getIpBanReason(String ip) {
      return this.storage().getIpBanReason(ip);
   }

   public void mute(CommandSender staff, OfflinePlayer target, String reason) {
      if (this.guard(staff, target)) {
         this.storage().addPunishment(target.getUniqueId(), this.nameOf(target), "MUTE", reason, this.staffName(staff), -1L);
         staff.sendMessage(this.module.getMessages().get("mute-player", Map.of("%player%", this.nameOf(target))));
         Player online = target.getPlayer();
         if (online != null) {
            online.sendMessage(this.module.getMessages().get("mute-reason", Map.of("%reason%", reason)));
         }

         this.notifyStaff(staff, "muted", target, reason);
      }
   }

   public void tempmute(CommandSender staff, OfflinePlayer target, String reason, long durationMs) {
      if (this.guard(staff, target)) {
         long expiresAt = System.currentTimeMillis() + durationMs;
         this.storage().addPunishment(target.getUniqueId(), this.nameOf(target), "MUTE", reason, this.staffName(staff), expiresAt);
         String time = TimeUtil.formatDuration(durationMs);
         staff.sendMessage(this.module.getMessages().get("tempmute-player", Map.of("%player%", this.nameOf(target), "%time%", time)));
         Player online = target.getPlayer();
         if (online != null) {
            online.sendMessage(this.module.getMessages().get("tempmute-reason", Map.of("%time%", time, "%reason%", reason)));
         }

         this.notifyStaff(staff, "temp-muted (" + time + ")", target, reason);
      }
   }

   public void unmute(CommandSender staff, OfflinePlayer target) {
      if (this.storage().revoke(target.getUniqueId(), "MUTE")) {
         staff.sendMessage(this.module.getMessages().get("unmute-player", Map.of("%player%", this.nameOf(target))));
         this.notifyStaff(staff, "unmuted", target, "-");
      } else {
         staff.sendMessage(this.module.getMessages().get("unmute-not-muted", Map.of("%player%", this.nameOf(target))));
      }
   }

   public PunishmentStorage.PunishmentRecord getActiveMute(UUID uuid) {
      return this.storage().getActive(uuid, "MUTE");
   }

   public String getMuteBlockMessage(UUID uuid) {
      PunishmentStorage.PunishmentRecord record = this.getActiveMute(uuid);
      if (record == null) {
         return null;
      } else {
         return record.isPermanent()
            ? this.module.getMessages().get("chat-muted", Map.of("%reason%", record.reason()))
            : this.module.getMessages().get("chat-tempmuted", Map.of("%time%", TimeUtil.formatRemaining(record.expiresAt()), "%reason%", record.reason()));
      }
   }

   public void checkmute(CommandSender staff, OfflinePlayer target) {
      PunishmentStorage.PunishmentRecord record = this.getActiveMute(target.getUniqueId());
      if (record == null) {
         staff.sendMessage(this.module.getMessages().get("checkmute-not-muted", Map.of("%player%", this.nameOf(target))));
      } else {
         staff.sendMessage(
            this.module
               .getMessages()
               .get(
                  "checkmute-muted",
                  Map.of("%player%", this.nameOf(target), "%reason%", record.reason(), "%expires%", TimeUtil.formatRemaining(record.expiresAt()))
               )
         );
      }
   }

   public void mutelist(CommandSender staff) {
      List<PunishmentStorage.PunishmentRecord> records = this.storage().listActive("MUTE");
      if (records.isEmpty()) {
         staff.sendMessage(this.module.getMessages().get("mutelist-empty"));
      } else {
         staff.sendMessage(this.module.getMessages().get("mutelist-header"));

         for (PunishmentStorage.PunishmentRecord record : records) {
            staff.sendMessage(this.module.getMessages().get("mutelist-entry", Map.of("%player%", record.name(), "%reason%", record.reason())));
         }
      }
   }

   public void warn(CommandSender staff, OfflinePlayer target, String reason) {
      if (this.guard(staff, target)) {
         this.storage().addPunishment(target.getUniqueId(), this.nameOf(target), "WARN", reason, this.staffName(staff), -1L);
         staff.sendMessage(this.module.getMessages().get("warn-player", Map.of("%player%", this.nameOf(target))));
         Player online = target.getPlayer();
         if (online != null) {
            online.sendMessage(this.module.getMessages().get("warn-reason", Map.of("%reason%", reason)));
         }

         this.notifyStaff(staff, "warned", target, reason);
      }
   }

   public void recordKick(CommandSender staff, Player target, String reason) {
      this.storage().addKick(target.getUniqueId(), this.nameOf(target), reason, this.staffName(staff));
   }

   public void unwarn(CommandSender staff, OfflinePlayer target) {
      if (this.storage().revoke(target.getUniqueId(), "WARN")) {
         staff.sendMessage(this.module.getMessages().get("unwarn-player", Map.of("%player%", this.nameOf(target))));
      } else {
         staff.sendMessage(this.module.getMessages().get("unwarn-none", Map.of("%player%", this.nameOf(target))));
      }
   }

   public void warnlist(CommandSender staff, OfflinePlayer target) {
      List<PunishmentStorage.PunishmentRecord> records = this.storage().listAll(target.getUniqueId(), "WARN");
      if (records.isEmpty()) {
         staff.sendMessage(this.module.getMessages().get("warnlist-empty", Map.of("%player%", this.nameOf(target))));
      } else {
         staff.sendMessage(this.module.getMessages().get("warnlist-header", Map.of("%player%", this.nameOf(target))));

         for (PunishmentStorage.PunishmentRecord record : records) {
            staff.sendMessage(
               this.module
                  .getMessages()
                  .get(
                     "warnlist-entry",
                     Map.of(
                        "%date%",
                        new SimpleDateFormat("MMM d, HH:mm").format(new Date(record.createdAt())),
                        "%reason%",
                        record.reason(),
                        "%staff%",
                        record.staff()
                     )
                  )
            );
         }
      }
   }

   public void checkwarn(CommandSender staff, OfflinePlayer target) {
      int count = this.storage().countActive(target.getUniqueId(), "WARN");
      staff.sendMessage(this.module.getMessages().get("checkwarn-count", Map.of("%player%", this.nameOf(target), "%count%", String.valueOf(count))));
   }

   public void recordJoinIp(Player player) {
      if (player.getAddress() != null) {
         this.storage().recordIp(player.getUniqueId(), player.getName(), player.getAddress().getAddress().getHostAddress());
      }
   }

   public List<PunishmentStorage.AltEntry> getAlts(UUID uuid) {
      return this.storage().getAlts(uuid);
   }

   public String formatAltsInline(UUID uuid) {
      List<PunishmentStorage.AltEntry> alts = this.getAlts(uuid);
      if (alts.isEmpty()) {
         return "None";
      } else {
         StringBuilder sb = new StringBuilder();

         for (PunishmentStorage.AltEntry alt : alts) {
            if (!sb.isEmpty()) {
               sb.append(", ");
            }

            sb.append(alt.name());
         }

         return sb.toString();
      }
   }

   public boolean isIpBanned(String ip) {
      return this.storage().getIpBanReason(ip) != null;
   }
}
