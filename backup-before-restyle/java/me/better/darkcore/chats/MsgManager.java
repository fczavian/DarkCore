package me.better.darkcore.chats;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class MsgManager {
   private final JavaPlugin plugin;
   private final File toggleFile;
   private YamlConfiguration toggleYaml;
   private final Map<UUID, UUID> lastMessagedBy = new HashMap<>();
   private final Set<UUID> toggledOff = new HashSet<>();
   private final Map<UUID, Long> lastSend = new HashMap<>();

   public MsgManager(JavaPlugin plugin) {
      this.plugin = plugin;
      this.toggleFile = new File(plugin.getDataFolder(), "database/chats/togglemsg.yml");
   }

   public void load() {
      if (!this.toggleFile.getParentFile().exists()) {
         this.toggleFile.getParentFile().mkdirs();
      }

      this.toggleYaml = YamlConfiguration.loadConfiguration(this.toggleFile);
      this.toggledOff.clear();

      for (String key : this.toggleYaml.getKeys(false)) {
         if (this.toggleYaml.getBoolean(key)) {
            try {
               this.toggledOff.add(UUID.fromString(key));
            } catch (IllegalArgumentException var4) {
            }
         }
      }
   }

   public void save() {
      try {
         this.toggleYaml.save(this.toggleFile);
      } catch (IOException var2) {
         this.plugin.getLogger().warning("Failed to save togglemsg state: " + var2.getMessage());
      }
   }

   public boolean isToggledOff(UUID player) {
      return this.toggledOff.contains(player);
   }

   public boolean toggle(UUID player) {
      boolean nowOff;
      if (this.toggledOff.contains(player)) {
         this.toggledOff.remove(player);
         this.toggleYaml.set(player.toString(), false);
         nowOff = false;
      } else {
         this.toggledOff.add(player);
         this.toggleYaml.set(player.toString(), true);
         nowOff = true;
      }

      this.save();
      return nowOff;
   }

   public void setToggledOff(UUID player, boolean off) {
      if (off) {
         this.toggledOff.add(player);
      } else {
         this.toggledOff.remove(player);
      }

      this.toggleYaml.set(player.toString(), off);
      this.save();
   }

   public void recordConversation(Player sender, Player receiver) {
      this.lastMessagedBy.put(receiver.getUniqueId(), sender.getUniqueId());
   }

   public UUID getLastMessagedBy(UUID player) {
      return this.lastMessagedBy.get(player);
   }

   public long checkCooldown(UUID player, long cooldownMs) {
      long now = System.currentTimeMillis();
      Long last = this.lastSend.get(player);
      return last != null && now - last < cooldownMs ? cooldownMs - (now - last) : 0L;
   }

   public void recordSend(UUID player) {
      this.lastSend.put(player, System.currentTimeMillis());
   }
}
