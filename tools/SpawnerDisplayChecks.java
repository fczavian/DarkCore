package me.better.darkcore.spawner;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.jar.JarFile;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.yaml.snakeyaml.Yaml;

class SpawnerDisplayChecks {
   public static void main(String[] args) throws Exception {
      var loader = SpawnerAccess.class.getClassLoader();
      var state = new HashMap<String,Object>();
      var tile = (CreatureSpawner)Proxy.newProxyInstance(loader,new Class[]{CreatureSpawner.class}, (proxy,m,a) -> {
         String key = m.getName();
         if (key.startsWith("get")) return state.get(key.substring(3));
         if (key.startsWith("set")) { state.put(key.substring(3),a[0]); return null; }
         if (key.equals("update")) { state.put("updated",true); return true; }
         throw new AssertionError(key);
      });
      var block = (Block)Proxy.newProxyInstance(loader,new Class[]{Block.class}, (proxy,m,a) -> tile);
      int count = 0;
      try (var jar = new JarFile(new java.io.File(SpawnerAccess.class.getProtectionDomain().getCodeSource().getLocation().toURI()))) {
         for (var entry : Collections.list(jar.entries())) {
            if (!entry.getName().matches("spawners/mobs/.*[.]yml")) continue;
            Map<?,?> yaml = new Yaml().load(jar.getInputStream(entry));
            var type = EntityType.valueOf((String)yaml.get("mob-type"));
            state.clear();
            SpawnerAccess.display(block,type);
            assert state.get("SpawnedType")==type && state.get("SpawnCount").equals(0);
            assert state.get("RequiredPlayerRange").equals(16) && state.remove("updated")!=null;
            SpawnerAccess.display(block,type);
            assert !state.containsKey("updated");
            count++;
         }
      }
      assert count>=18;
      System.out.println(count+" spawner displays passed");
   }
}
