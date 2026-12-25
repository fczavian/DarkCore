package me.better.darkcore.coinflip.util;

import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

public class SoundSpec {
   private final Sound sound;
   private final float volume;
   private final float pitch;

   private SoundSpec(Sound sound, float volume, float pitch) {
      this.sound = sound;
      this.volume = volume;
      this.pitch = pitch;
   }

   public static SoundSpec of(ConfigurationSection section) {
      if (section == null) {
         return new SoundSpec(null, 1.0F, 1.0F);
      } else {
         String name = section.getString("sound", "");
         Sound sound = null;
         if (name != null && !name.isBlank()) {
            try {
               sound = Sound.valueOf(name.toUpperCase());
            } catch (IllegalArgumentException var4) {
            }
         }

         return new SoundSpec(sound, (float)section.getDouble("volume", 1.0), (float)section.getDouble("pitch", 1.0));
      }
   }

   public void play(Player player) {
      if (this.sound != null) {
         player.playSound(player.getLocation(), this.sound, this.volume, this.pitch);
      }
   }
}
