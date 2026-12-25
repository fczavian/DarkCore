package me.better.darkcore.module;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import me.better.darkcore.util.DarkGuards;

public class ModuleManager {
   private final Map<String, HuntModule> modules = new LinkedHashMap<>();

   public void register(HuntModule module) {
      this.modules.put(module.getName().toLowerCase(), module);
      module.enable();
   }

   public Optional<HuntModule> get(String name) {
      return Optional.ofNullable(this.modules.get(name.toLowerCase()));
   }

   public Map<String, HuntModule> getModules() {
      return this.modules;
   }

   public void reloadAll() {
      for (HuntModule module : this.modules.values()) {
         module.reload();
      }
   }

   public void disableAll() {
      DarkGuards.disableAll(this.modules);
   }
}
