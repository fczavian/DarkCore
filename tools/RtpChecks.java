package me.better.darkcore.rtp.service;
import me.better.darkcore.protection.SafeTravel.Outcome;
class RtpChecks {
   public static void main(String[] args) {
      for (var result : Outcome.values()) {
         assert RtpSearchService.startsCooldown(result) == (result == Outcome.SUCCESS);
      }
      var batch = java.util.List.of(1,2,3,4,5,6,7,8,9);
      assert RtpSearchService.firstAllowed(batch, n -> n == 9) == 9;
      assert RtpSearchService.firstAllowed(batch, n -> false) == null;
      assert RtpSearchService.firstAllowed(java.util.List.of(), n -> true) == null;
      System.out.println("RTP cooldown and batch fallback checks passed");
   }
}
