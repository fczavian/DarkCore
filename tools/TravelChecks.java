package me.better.darkcore.protection;
class TravelChecks {
   public static void main(String[] args) {
      var paste = PasteArea.of(-20,0,-20,40,50,40);
      assert paste.intersects(-1,-1,1,1);
      assert paste.intersects(19,19,24,24);
      assert paste.intersects(-21,-21,-20,-20);
      assert !paste.intersects(20,-10,30,10);
      assert !paste.intersects(-40,-40,-21,-21);
      try {
         PasteArea.of(Integer.MAX_VALUE,0,0,2,1,1);
         throw new AssertionError("overflow");
      } catch (ArithmeticException expected) {}
      assert SafeTravel.dangerous("LAVA");
      assert SafeTravel.dangerous("POWDER_SNOW");
      assert !SafeTravel.dangerous("STONE");
      System.out.println("9 travel and paste checks passed");
   }
}
