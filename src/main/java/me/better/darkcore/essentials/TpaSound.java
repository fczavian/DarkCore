package me.better.darkcore.essentials;

import me.better.darkcore.DarkCore;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public enum TpaSound {
   OPEN(Sound.BLOCK_SHULKER_BOX_OPEN, 0.35f, 1.4f),
   CANCEL(Sound.BLOCK_SHULKER_BOX_CLOSE, 0.35f, 1.2f),
   SENT(Sound.ENTITY_ENDER_PEARL_THROW, 0.45f, 1.3f),
   RECEIVED(Sound.BLOCK_NOTE_BLOCK_BELL, 0.65f, 1.25f),
   ACCEPT(Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.55f, 1.3f),
   DECLINE(Sound.BLOCK_NOTE_BLOCK_BASS, 0.55f, 0.8f),
   ERROR(Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 0.45f, 0.75f),
   TICK(Sound.UI_BUTTON_CLICK, 0.25f, 1.5f),
   ARRIVE(Sound.ENTITY_ENDERMAN_TELEPORT, 0.45f, 1.15f);

   private final Sound sound;
   private final float volume, pitch;

   TpaSound(Sound sound, float volume, float pitch) {
      this.sound = sound;
      this.volume = volume;
      this.pitch = pitch;
   }

   public void play(Player player) {
      Runnable action = () -> player.playSound(player.getLocation(), sound, volume, pitch);
      if (Bukkit.isOwnedByCurrentRegion(player)) action.run();
      else FoliaTasks.entity(DarkCore.getInstance(), player, action);
   }
}
