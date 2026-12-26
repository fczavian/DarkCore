package me.better.darkcore.rtp;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;
class RtpMessageChecks {
   public static void main(String[] args) throws Exception {
      var settings = new org.bukkit.configuration.file.YamlConfiguration();
      assert RtpConfig.allowGeneration(settings);
      settings.set("settings.allow-chunk-generation", false);
      assert !RtpConfig.allowGeneration(settings);
      settings.set("settings.allow-chunk-generation", true);
      assert RtpConfig.allowGeneration(settings);
      try (var resource = RtpConfig.class.getResourceAsStream("/rtp/config.yml")) {
         Map<?,?> config = new Yaml().load(resource);
         String raw = (String)((Map<?,?>)config.get("messages")).get("failed");
         String text = RtpConfig.substitute(raw, Map.of("%attempts%", "17"));
         assert !text.contains("%attempts%") && text.contains("17");
         System.out.println("RTP message substitution passed");
      }
   }
}
