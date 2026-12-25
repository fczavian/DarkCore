package me.better.darkcore.crates;

import java.util.ArrayList;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Sound;

public class CrateConfig {
   private final ModuleConfig config;

   public CrateConfig(ModuleConfig var1) {
      this.config = var1;
   }

   public org.bukkit.configuration.file.YamlConfiguration yaml() {
      return this.config.yaml();
   }

   public long getOpenCooldownMs() {
      return this.config.yaml().getLong("Settings.crate-open-cooldown", 500L);
   }

   public long getPreviewCooldownMs() {
      return this.config.yaml().getLong("Settings.crate-preview-cooldown", 300L);
   }

   public int getMaxBalance() {
      return this.config.yaml().getInt("Limits.max-balance", 1000000);
   }

   public int getMaxRewardsPerCrate() {
      return this.config.yaml().getInt("Limits.max-rewards-per-crate", 512);
   }

   public Sound getSound(String var1) {
      String var2 = this.config.yaml().getString("Sounds." + var1, "");
      if (var2 != null && !var2.isBlank()) {
         try {
            return Sound.valueOf(var2.toUpperCase());
         } catch (IllegalArgumentException var4) {
            return null;
         }
      } else {
         return null;
      }
   }

   public synchronized boolean isSelection(String var1) {
      return this.config.yaml().getStringList("Settings.selection-crates").stream().anyMatch(var1::equalsIgnoreCase);
   }

   public synchronized void setSelection(String var1, boolean var2) {
      ArrayList<String> var3 = new ArrayList<>(this.config.yaml().getStringList("Settings.selection-crates"));
      var3.removeIf(var1::equalsIgnoreCase);
      if (var2) {
         var3.add(var1);
      }

      this.config.yaml().set("Settings.selection-crates", var3);
      this.config.save();
   }

   public void reload() {
      this.config.reload();
   }
}
