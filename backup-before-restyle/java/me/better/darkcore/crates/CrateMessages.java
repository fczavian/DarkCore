package me.better.darkcore.crates;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class CrateMessages {
   private final ModuleConfig config;

   public CrateMessages(ModuleConfig config) {
      this.config = config;
   }

   public String get(String key) {
      return this.get(key, Map.of());
   }

   public String get(String key, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("prefix", "");
      String result = prefix + this.config.yaml().getString(key, "");

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public List<String> getLines(String key, Map<String, String> placeholders) {
      List<String> result = new ArrayList<>();

      for (String line : this.config.yaml().getStringList(key)) {
         for (Entry<String, String> entry : placeholders.entrySet()) {
            line = line.replace(entry.getKey(), entry.getValue());
         }

         result.add(ColorUtil.color(line));
      }

      return result;
   }

   public void reload() {
      this.config.reload();
   }
}
