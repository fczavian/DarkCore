import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.Set;
import me.better.darkcore.essentials.EssentialsModule;
import org.bukkit.entity.Player;

class VanishChecks {
   static Player player(boolean op, boolean see) {
      UUID id = UUID.randomUUID();
      return (Player)Proxy.newProxyInstance(Player.class.getClassLoader(), new Class[]{Player.class},
         (p, m, a) -> switch (m.getName()) {
            case "getUniqueId" -> id;
            case "isOp" -> op;
            case "hasPermission" -> see && "darkcore.essentials.vanish.see".equals(a[0]);
            default -> throw new AssertionError(m.getName());
         });
   }

   public static void main(String[] args) throws Exception {
      var module = new EssentialsModule(null);
      var target = player(false, false);
      var normal = player(false, false);
      assert module.canView(normal, target);
      var field = EssentialsModule.class.getDeclaredField("vanishedPlayers");
      field.setAccessible(true);
      ((Set<UUID>)field.get(module)).add(target.getUniqueId());
      assert !module.canView(normal, target);
      assert module.canView(target, target);
      assert module.canView(player(true, false), target);
      assert module.canView(player(false, true), target);
      System.out.println("Vanish checks passed");
   }
}
