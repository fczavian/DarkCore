package me.better.darkcore.economy;

import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class EconomyMessages {
   private final ModuleConfig config;

   public EconomyMessages(ModuleConfig config) {
      this.config = config;
   }

   public String get(String key) {
      return this.get(key, Map.of());
   }

   public String get(String key, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("Prefix", "");
      String raw = this.config.yaml().getString("Messages." + key, key);
      String result = prefix + " " + raw;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public String[] getLines(String key, Map<String, String> placeholders) {
      return this.get(key, placeholders).split("\n");
   }

   public void reload() {
      this.config.reload();
   }
}
