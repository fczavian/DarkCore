package me.better.darkcore.auction;

import java.util.List;
import java.util.concurrent.TimeUnit;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;

public class AuctionConfig {
   private static final String LISTING_ANNOUNCEMENTS = "action-bar.listing-announcements";
   private static final String LISTING_FORMAT = "&#38D9FF&lAUCTION &8» &f{player} &7listed &#FFD166{item} &7for &#67F5A5${price}";
   private final ModuleConfig config;

   public AuctionConfig(ModuleConfig config) {
      this.config = config;
   }

   public double getMinPrice() {
      return this.config.yaml().getDouble("economy.min-price", 1.0);
   }

   public double getMaxPrice() {
      return this.config.yaml().getDouble("economy.max-price", 1.0E8);
   }

   public double getListingFeePercent() {
      return this.config.yaml().getDouble("economy.listing-fee-percent", 0.0);
   }

   public double getTaxPercent() {
      return this.config.yaml().getDouble("economy.tax-percent", 0.0);
   }

   public long getExpiryMillis() {
      return TimeUnit.HOURS.toMillis(this.config.yaml().getLong("auction.expiry-hours", 72L));
   }

   public long getExpirationCheckIntervalTicks() {
      return this.config.yaml().getLong("auction.expiration-check-interval-seconds", 300L) * 20L;
   }

   public int getListingLimit() {
      return this.config.yaml().getInt("auction.listing-limit", 3);
   }

   public int getListingLimit(Player player) {
      int limit = this.getListingLimit();

      for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
         String node = info.getPermission();
         if (info.getValue() && node.toLowerCase().startsWith("darkcore.auction.limit.")) {
            String suffix = node.substring("darkcore.auction.limit.".length());

            try {
               int value = Integer.parseInt(suffix);
               if (limit != 0 && (value == 0 || value > limit)) {
                  limit = value;
               }
            } catch (NumberFormatException var8) {
            }
         }
      }

      return limit;
   }

   public long getClickCooldownMs() {
      return this.config.yaml().getLong("gui.click-cooldown-ms", 250L);
   }

   public boolean isActionBarEnabled() {
      return this.config.yaml().getBoolean("action-bar.enabled", false);
   }

   public boolean announceListings() {
      return this.config.yaml().getBoolean(LISTING_ANNOUNCEMENTS, false);
   }

   public boolean showListingBar() {
      // Older configs keep their action-bar-only behavior until an admin uses /ah admin abar.
      return this.config.yaml().getBoolean(LISTING_ANNOUNCEMENTS, isActionBarEnabled());
   }

   public synchronized boolean toggleListingAnnouncements() {
      Object previous = this.config.yaml().get(LISTING_ANNOUNCEMENTS);
      this.config.yaml().set(LISTING_ANNOUNCEMENTS, !announceListings());
      if (this.config.trySave()) return true;
      this.config.yaml().set(LISTING_ANNOUNCEMENTS, previous);
      return false;
   }

   public String getActionBarBoughtFormat() {
      return this.config.yaml().getString("action-bar.bought-format", "&b&lAUCTION &7▶ &b{player} &fbought &b{item} &ffor &b${price}");
   }

   public int getActionBarSeconds() {
      return Math.max(1, this.config.yaml().getInt("action-bar.duration-seconds", 4));
   }

   public String getActionBarFormat() {
      String format = this.config.yaml().getString("action-bar.format", LISTING_FORMAT);
      return announceListings() && format.isBlank() ? LISTING_FORMAT : format;
   }

   public String getClaimReason(String key) {
      return this.config.yaml().getString("claim-reasons." + key, key);
   }

   public List<String> getBlacklistedMaterials() {
      return this.config.yaml().getStringList("blacklist.materials");
   }

   public List<String> getBlacklistedEnchantments() {
      return this.config.yaml().getStringList("blacklist.enchantments");
   }

   public List<Integer> getBlacklistedCustomModelData() {
      return this.config.yaml().getIntegerList("blacklist.custom-model-data");
   }

   public List<String> getBlacklistedNameSubstrings() {
      return this.config.yaml().getStringList("blacklist.name-substrings");
   }

   public List<String> getBlacklistedNbtKeys() {
      return this.config.yaml().getStringList("blacklist.nbt-keys");
   }

   public Sound getSound(String key) {
      String type = this.config.yaml().getString("sounds." + key + ".type", "");
      if (type != null && !type.isBlank()) {
         try {
            return Sound.valueOf(type.toUpperCase());
         } catch (IllegalArgumentException var4) {
            return null;
         }
      } else {
         return null;
      }
   }

   public float getSoundVolume(String key) {
      return (float)this.config.yaml().getDouble("sounds." + key + ".volume", 1.0);
   }

   public float getSoundPitch(String key) {
      return (float)this.config.yaml().getDouble("sounds." + key + ".pitch", 1.0);
   }

   public void reload() {
      this.config.reload();
   }
}
