import me.better.darkcore.crates.CrateDefinition;

class CrateChecks {
   public static void main(String[] args) {
      var crate = new CrateDefinition("test");
      crate.getRewards().add("legacy");
      assert !crate.isWeighted();
      crate.addBuiltReward("rare", 99, "Rare");
      crate.addBuiltReward("disabled", 0, "Disabled");
      assert crate.getChance("legacy") == 1;
      assert crate.getChance("disabled") == 0;
      assert crate.getRewards().stream().mapToDouble(crate::getChance).sum() == 100;
      assert crate.getChance("nbt:example") == 1;
      System.out.println("5 crate weight checks passed");
   }
}
