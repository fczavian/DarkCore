package me.better.darkcore.rtp.service;
import me.better.darkcore.protection.SafeTravel.Outcome;
class RtpChecks {
   public static void main(String[] args) {
      for (var result : Outcome.values()) {
         assert RtpSearchService.startsCooldown(result) == (result == Outcome.SUCCESS);
         assert RtpSearchService.retryable(result) == (result == Outcome.UNSAFE || result == Outcome.DENIED);
      }
      System.out.println("10 RTP outcome checks passed");
   }
}
