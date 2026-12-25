package me.better.darkcore.homes;

import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class HomeMessages {
   private final ModuleConfig config;

   public HomeMessages(ModuleConfig config) {
      this.config = config;
   }

   public String get(String key) {
      String prefix = this.config.yaml().getString("home-prefix", "");
      String raw = this.config.yaml().getString(key, key).replace("{prefix}", prefix);
      return ColorUtil.color(raw);
   }

   public String get(String key, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("home-prefix", "");
      String raw = this.config.yaml().getString(key, key).replace("{prefix}", prefix);

      for (Entry<String, String> entry : placeholders.entrySet()) {
         raw = raw.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(raw);
   }

   public void reload() {
      this.config.reload();
   }
}
