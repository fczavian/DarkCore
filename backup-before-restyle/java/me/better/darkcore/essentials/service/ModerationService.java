package me.better.darkcore.essentials.service;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.essentials.storage.PunishmentStorage;
import me.better.darkcore.essentials.util.TimeUtil;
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
      if (this.guard(staff, target)) {
         this.storage().addPunishment(target.getUniqueId(), this.nameOf(target), "BAN", reason, this.staffName(staff), -1L);
         Player online = target.getPlayer();
         if (online != null) {
            online.kickPlayer(this.module.getMessages().get("ban-reason", Map.of("%reason%", reason)));
         }

         staff.sendMessage(this.module.getMessages().get("ban-player", Map.of("%player%", this.nameOf(target))));
         this.notifyStaff(staff, "banned", target, reason);
         this.broadcastPunishment(target, "banned", reason);
      }
   }

   public void tempban(CommandSender staff, OfflinePlayer target, String reason, long durationMs) {
      if (this.guard(staff, target)) {
         long expiresAt = System.currentTimeMillis() + durationMs;
         this.storage().addPunishment(target.getUniqueId(), this.nameOf(target), "BAN", reason, this.staffName(staff), expiresAt);
         String time = TimeUtil.formatDuration(durationMs);
         Player online = target.getPlayer();
         if (online != null) {
            online.kickPlayer(this.module.getMessages().get("tempban-reason", Map.of("%time%", time, "%reason%", reason)));
         }

         staff.sendMessage(this.module.getMessages().get("tempban-player", Map.of("%player%", this.nameOf(target), "%time%", time)));
         this.notifyStaff(staff, "temp-banned (" + time + ")", target, reason);
         this.broadcastPunishment(target, "temporarily banned", reason);
      }
   }

   public void unban(CommandSender staff, OfflinePlayer target) {
      if (this.storage().revoke(target.getUniqueId(), "BAN")) {
         staff.sendMessage(this.module.getMessages().get("unban-player", Map.of("%player%", this.nameOf(target))));
         this.notifyStaff(staff, "unbanned", target, "-");
      } else {
         staff.sendMessage(this.module.getMessages().get("unban-not-banned", Map.of("%player%", this.nameOf(target))));
      }
   }

   public PunishmentStorage.PunishmentRecord getActiveBan(UUID uuid) {
      return this.storage().getActive(uuid, "BAN");
   }

   public void checkban(CommandSender staff, OfflinePlayer target) {
      PunishmentStorage.PunishmentRecord record = this.getActiveBan(target.getUniqueId());
      if (record == null) {
         staff.sendMessage(this.module.getMessages().get("checkban-not-banned", Map.of("%player%", this.nameOf(target))));
      } else {
         staff.sendMessage(
            this.module
               .getMessages()
               .get(
                  "checkban-banned",
                  Map.of("%player%", this.nameOf(target), "%reason%", record.reason(), "%expires%", TimeUtil.formatRemaining(record.expiresAt()))
               )
         );
      }
   }

   public void banlist(CommandSender staff) {
      List<PunishmentStorage.PunishmentRecord> records = this.storage().listActive("BAN");
      if (records.isEmpty()) {
         staff.sendMessage(this.module.getMessages().get("banlist-empty"));
      } else {
         staff.sendMessage(this.module.getMessages().get("banlist-header"));

         for (PunishmentStorage.PunishmentRecord record : records) {
            staff.sendMessage(this.module.getMessages().get("banlist-entry", Map.of("%player%", record.name(), "%reason%", record.reason())));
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
