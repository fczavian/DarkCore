package me.better.darkcore.rtp.service;
import java.util.Random;
class RtpBoundsChecks {
   public static void main(String[] args) {
      var rng = new Random(42);
      for (var bounds : new SearchBounds[]{
         new SearchBounds(0,0,500,2000,0,0,400),
         new SearchBounds(-70,130,500,2000,-900,135,8),
         new SearchBounds(5,5,0,0,5.5,5.5,1),
         new SearchBounds(-500,20,25,25,0,0,5000),
         new SearchBounds(0,0,500,2000,0,0,29999984)}) {
         for (int i=0;i<1000;i++) {
            var point=bounds.sample(rng);
            assert point!=null : bounds;
            double r=Math.hypot(point.x()-bounds.x(),point.z()-bounds.z());
            assert r>=bounds.min() && r<=bounds.max();
            assert Math.abs(point.x()+.5-bounds.borderX())+.3<bounds.half();
            assert Math.abs(point.z()+.5-bounds.borderZ())+.3<bounds.half();
         }
      }
      assert new SearchBounds(0,0,500,2000,0,0,100).sample(rng)==null;
      assert new SearchBounds(0,0,500,2000,4000,4000,25).sample(rng)==null;
      assert new SearchBounds(0,0,500,50,0,0,2000).sample(rng)==null;
      var normal = new SearchBounds(0,0,500,2000,0,0,29999984);
      var seen = new java.util.HashSet<Long>();
      for (int i=0; i<80; i++) assert normal.sample(rng,seen) != null;
      assert seen.size() == 80;
      int inner = 0;
      for (int i=0; i<10000; i++) {
         var c = normal.sample(rng);
         if (Math.hypot(c.x(), c.z()) < 1250) inner++;
      }
      // Inner half by distance contains 35% of the area.
      assert inner > 3250 && inner < 3750 : inner;
      System.out.println("80 distinct chunks, inner sample count " + inner);
      System.out.println("5000 bounded samples and 3 invalid or unreachable ranges passed");
   }
}
