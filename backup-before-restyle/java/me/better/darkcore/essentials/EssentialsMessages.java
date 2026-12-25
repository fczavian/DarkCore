package me.better.darkcore.essentials;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class EssentialsMessages {
   private final ModuleConfig config;

   public EssentialsMessages(ModuleConfig config) {
      this.config = config;
   }

   public String get(String key) {
      return this.get(key, Map.of());
   }

   public String getRaw(String key) {
      return ColorUtil.color(this.config.yaml().getString(key, key));
   }

   public String getFormatted(String key, Map<String, String> placeholders) {
      String result = this.config.yaml().getString(key, key);

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public String getOrDefault(String key, String def, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("prefix", "");
      String result = prefix + this.config.yaml().getString(key, def);

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public String getRawOrDefault(String key, String def) {
      return ColorUtil.color(this.config.yaml().getString(key, def));
   }

   public String get(String key, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("prefix", "");
      String result = prefix + this.config.yaml().getString(key, key);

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
