package me.better.darkcore.protection;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.essentials.service.TeleportService;
import me.better.darkcore.essentials.service.TeleportService.TpaRequest;

class TpaChecks {
   @SuppressWarnings("unchecked")
   public static void main(String[] args) throws Exception {
      assert Arrays.equals(SafeTravel.footingColumns(4.5), new int[]{4});
      assert Arrays.equals(SafeTravel.footingColumns(4.9), new int[]{4,5});
      assert Arrays.equals(SafeTravel.footingColumns(-0.2), new int[]{-1,0});
      assert Arrays.equals(SafeTravel.footingColumns(-16.0), new int[]{-16,-17});
      var service = new TeleportService(null);
      var field = TeleportService.class.getDeclaredField("pendingRequests");
      field.setAccessible(true);
      var pending = (Map<UUID,TpaRequest>)field.get(service);
      UUID sender = UUID.randomUUID(), receiver = UUID.randomUUID();
      var old = new TpaRequest(sender, "sender", false, Long.MAX_VALUE);
      var current = new TpaRequest(sender, "sender", true, Long.MAX_VALUE);
      assert !old.token().equals(current.token());
      pending.put(receiver, current);
      assert !service.consumeRequest(receiver, old);
      assert service.getRequest(receiver) == current;
      assert service.consumeRequest(receiver, current);
      assert !service.consumeRequest(receiver, current);
      var expired = new TpaRequest(sender, "sender", false, 0);
      pending.put(receiver, expired);
      assert !service.consumeRequest(receiver, expired);
      pending.put(receiver, old);
      pending.put(sender, new TpaRequest(receiver, "receiver", true, Long.MAX_VALUE));
      service.clearRequestsFor(sender);
      assert pending.isEmpty();
      System.out.println("TPA footing, replacement, single acceptance, expiry and logout checks passed");
   }
}
