package me.better.darkcore.economy;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.better.darkcore.util.ConfigPaths;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class CurrencyRegistry {
   private static final String[] BUNDLED_DEFAULTS = new String[]{"money", "credits", "shards"};
   private final JavaPlugin plugin;
   private final File currenciesDir;
   private final Map<String, Currency> currencies = new LinkedHashMap<>();
   private final Map<String, String> aliasIndex = new LinkedHashMap<>();

   public CurrencyRegistry(JavaPlugin plugin) {
      this.plugin = plugin;
      this.currenciesDir = new File(plugin.getDataFolder(), ConfigPaths.map("economy/currencies"));
   }

   public void load() {
      if (!this.currenciesDir.exists()) {
         this.currenciesDir.mkdirs();
      }

      for (String id : BUNDLED_DEFAULTS) {
         File target = new File(this.currenciesDir, id + ".yml");
         if (!target.exists()) {
            this.plugin.saveResource(ConfigPaths.map("economy/currencies/" + id + ".yml"), false);
         }
      }

      this.currencies.clear();
      this.aliasIndex.clear();
      File[] files = this.currenciesDir.listFiles((dir, name) -> name.endsWith(".yml"));
      if (files != null) {
         for (File file : files) {
            String idx = file.getName().substring(0, file.getName().length() - 4).toLowerCase();
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            List<String> aliases = new ArrayList<>(yaml.getStringList("Command_Aliases"));
            Currency currency = new Currency(
               idx,
               yaml.getString("Name", idx),
               aliases,
               yaml.getString("Format", "%amount%"),
               yaml.getBoolean("Permission_Required", false),
               yaml.getBoolean("Decimal", true),
               yaml.getDouble("Start_Value", 0.0),
               yaml.getDouble("Max_Value", -1.0),
               yaml.getBoolean("Transfer_Allowed", true),
               yaml.getDouble("Transfer_Min_Amount", 0.0),
               yaml.getBoolean("Leaderboard.Enabled", true)
            );
            this.currencies.put(idx, currency);
            this.aliasIndex.put(idx, idx);

            for (String alias : aliases) {
               this.aliasIndex.put(alias.toLowerCase(), idx);
            }
         }
      }
   }

   public Collection<Currency> getAll() {
      return this.currencies.values();
   }

   public Optional<Currency> get(String idOrAlias) {
      if (idOrAlias == null) {
         return Optional.empty();
      } else {
         String id = this.aliasIndex.get(idOrAlias.toLowerCase());
         return Optional.ofNullable(id == null ? null : this.currencies.get(id));
      }
   }

   public boolean exists(String idOrAlias) {
      return this.get(idOrAlias).isPresent();
   }
}
