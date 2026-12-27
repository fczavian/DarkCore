package me.better.darkcore.spawner.service;

import java.util.List;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.bukkit.Material;
import me.better.darkcore.spawner.model.MobDefinition;
import me.better.darkcore.spawner.model.SpawnerData;
import me.better.darkcore.util.ColorUtil;

class SpawnerLabelChecks {
   private static final class Stack extends ItemStack {
      private int amount;
      Stack(int amount) { this.amount = amount; }
      public int getAmount() { return amount; }
      public int getMaxStackSize() { return 64; }
      public void setAmount(int amount) { this.amount = amount; }
      public ItemStack clone() { return new Stack(amount); }
      public boolean equals(Object other) { return this == other; }
      public int hashCode() { return System.identityHashCode(this); }
   }

   private static Inventory hopper(int room) {
      int[] space = {room};
      return (Inventory) Proxy.newProxyInstance(Inventory.class.getClassLoader(), new Class[]{Inventory.class}, (proxy, method, args) -> {
         if (!method.getName().equals("addItem")) throw new AssertionError(method);
         ItemStack offered = ((ItemStack[])args[0])[0];
         var leftover = new HashMap<Integer, ItemStack>();
         int accepted = Math.min(space[0], offered.getAmount());
         space[0] -= accepted;
         if (offered.getAmount() > accepted) {
            offered.setAmount(offered.getAmount() - accepted);
            leftover.put(0, offered);
         }
         return leftover;
      });
   }

   public static void main(String[] args) {
      var data = new SpawnerData("world;0;64;0", "zombie", 12, null);
      data.setExp(95);
      for (int max : new int[]{150, 0}) {
         var mob = new MobDefinition("zombie", null, null, "&cZombie Spawner", 10, 45, List.of(), 3, max);
         String text = ColorUtil.strip(SpawnerProductionTask.labelText(data, mob,
            "&#123456&l%mob_name% %amount%x\n\nXP %xp%/%max_xp%\nItems %items%/%max_items%"));
         assert text.equals("Zombie Spawner 12x\n\nXP 95/" + (max == 0 ? "∞" : "1800")
            + "\nItems 0/34560") : text;
         assert mob.nextXp(95, 12, 10) == 455;
         assert mob.nextXp(1799, 12, 10) == (max == 0 ? 2159 : 1800);
         assert mob.slotsFor(12) == 540;
      }
      var mob = new MobDefinition("test", null, null, "Test", 10, 45, List.of(), 15, 300);
      assert mob.nextXp(0, 1, 10) == 150 && mob.nextXp(0, 3, 10) == 450;
      assert mob.nextXp(0, 3, 2) == 90 && mob.nextXp(51, 2, 0) == 51;
      assert mob.nextXp(0, 3, 1.5) == 69;
      var source = new Stack(42);
      data.getItems().add(source);
      SpawnerProductionTask.transfer(data, 64, hopper(0));
      assert source.getAmount() == 42 && data.revision() == 0;
      SpawnerProductionTask.transfer(data, 64, hopper(10));
      assert source.getAmount() == 32 && data.revision() == 1;
      assert SpawnerProductionTask.labelText(data, mob, "%items%/%max_items%").equals("32/34560");
      SpawnerProductionTask.transfer(data, 64, hopper(64));
      assert data.getItems().isEmpty() && data.revision() == 2;
      data.getItems().add(new Stack(5));
      data.getItems().add(new Stack(32));
      SpawnerProductionTask.transfer(data, 8, hopper(64));
      assert data.getItems().size() == 1 && data.getItems().getFirst().getAmount() == 29;
      SpawnerProductionTask.transfer(data, 8, hopper(2));
      assert data.getItems().getFirst().getAmount() == 27;
      for (int x = -4; x <= 4; x++) {
         Vector aim = new Vector(x, -1, 6).normalize();
         double score = SpawnerProductionTask.focusScore(aim, new Vector(x, -1, 6));
         for (int other = -4; other <= 4; other++) {
            if (other != x) assert score < SpawnerProductionTask.focusScore(aim, new Vector(other, -1, 6));
         }
      }
      Vector forward = new Vector(0, 0, 1);
      assert SpawnerProductionTask.labelLift(0.75, 3, y -> Material.AIR) == 0;
      assert SpawnerProductionTask.labelLift(0.75, 3, y -> y <= 2 ? Material.SPAWNER : Material.AIR) == 2;
      assert SpawnerProductionTask.labelLift(0.75, 3, y -> y == 1 ? Material.SPAWNER : Material.OAK_PLANKS) == -1;
      assert SpawnerProductionTask.labelLift(0.75, 3, y -> Material.OAK_PLANKS) == -1;
      assert SpawnerProductionTask.labelLift(0.75, 5, y -> y == 1 ? Material.AIR : Material.STONE) == -1;
      assert SpawnerProductionTask.labelLift(0.75, 3, y -> Material.SPAWNER) == -1;
      Vector lower = new Vector(0, -1, 5);
      Vector upper = new Vector(0, 0, 5);
      Vector aimLow = lower.clone().normalize();
      assert SpawnerProductionTask.focusScore(aimLow, lower) < SpawnerProductionTask.focusScore(aimLow, upper);
      assert SpawnerProductionTask.focusScore(forward, upper) < SpawnerProductionTask.focusScore(forward, lower);
      assert SpawnerProductionTask.focusScore(forward, new Vector(0, 0, 3)) < SpawnerProductionTask.focusScore(forward, new Vector(0, 0, 4));
      assert Double.isInfinite(SpawnerProductionTask.focusScore(forward, new Vector(0, 0, -1)));
      System.out.println("Spawner focus, labels, scaled XP, capacity and hopper checks passed");
   }
}
