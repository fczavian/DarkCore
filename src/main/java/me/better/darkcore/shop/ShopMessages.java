package me.better.darkcore.shop;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.configuration.file.YamlConfiguration;

public class ShopMessages {
   private final ModuleConfig config;
   /** messages.yml as shipped in the jar, so keys added in updates work before the server file has them. */
   private final YamlConfiguration bundled;

   public ShopMessages(ModuleConfig config) {
      this.config = config;
      YamlConfiguration defaults = new YamlConfiguration();
      try (InputStream in = config.plugin().getResource("shop/messages.yml")) {
         if (in != null) {
            defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
         }
      } catch (Exception ignored) {
      }
      this.bundled = defaults;
   }

   private String lookup(String path) {
      String value = this.config.yaml().getString(path);
      if (value == null) {
         value = this.bundled.getString(path, path);
      }
      return value;
   }

   public String get(String path) {
      return this.get(path, Map.of());
   }

   public String get(String path, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("prefix", "");
      String result = prefix + this.lookup(path);

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public String getRaw(String path, Map<String, String> placeholders) {
      String raw = this.lookup(path);

      for (Entry<String, String> entry : placeholders.entrySet()) {
         raw = raw.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(raw);
   }

   public void reload() {
      this.config.reload();
   }
}
