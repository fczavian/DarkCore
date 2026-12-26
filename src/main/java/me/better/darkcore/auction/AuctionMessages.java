package me.better.darkcore.auction;

import java.util.Map;
import java.util.Map.Entry;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.ModuleConfig;

public class AuctionMessages {
   private final ModuleConfig config;

   public AuctionMessages(ModuleConfig config) {
      this.config = config;
   }

   public String get(String key) {
      return this.get(key, Map.of());
   }

   public String get(String key, Map<String, String> placeholders) {
      String prefix = this.config.yaml().getString("prefix", "");
      String message = this.config.yaml().getString(key, switch (key) {
         case "admin.usage" -> "&fUse &b/ah admin &7[remove <id> | reload | abar]";
         case "admin.abar-on" -> "&fNew listing announcements in chat and the action bar are &aenabled&f.";
         case "admin.abar-off" -> "&fNew listing announcements in chat and the action bar are &cdisabled&f.";
         default -> "";
      });
      String result = prefix + message;

      for (Entry<String, String> entry : placeholders.entrySet()) {
         result = result.replace(entry.getKey(), entry.getValue());
      }

      return ColorUtil.color(result);
   }

   public void reload() {
      this.config.reload();
   }
}
