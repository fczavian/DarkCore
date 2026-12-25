package me.better.darkcore.kits;

import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class KitMessages {
   private final ModuleConfig config;

   public KitMessages(ModuleConfig config) {
      this.config = config;
   }

   public String get(String key) {
      return this.get(key, Map.of());
   }

   public String get(String key, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("prefix", "");
      String result = this.config.yaml().getString(key, key).replace("%prefix%", prefix);

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public void reload() {
      this.config.reload();
   }
}
