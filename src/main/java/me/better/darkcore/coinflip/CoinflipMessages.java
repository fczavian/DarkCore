package me.better.darkcore.coinflip;

import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class CoinflipMessages {
   private final ModuleConfig config;

   public CoinflipMessages(ModuleConfig config) {
      this.config = config;
   }

   public String get(String key) {
      return this.get(key, Map.of());
   }

   public String get(String key, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("messages.prefix", "");
      String raw = this.config.yaml().getString("messages." + key, key);
      String result = prefix + " " + raw;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public void reload() {
      this.config.reload();
   }
}
