package me.better.darkcore.shop.service;
class SellHandChecks {
   public static void main(String[] args) {
      assert ShopSellService.saleAmount(32, 0, 1.5) == 32;
      assert ShopSellService.saleAmount(32, 10, 1.5) == 10;
      assert ShopSellService.saleAmount(1, 64, 2) == 1;
      assert ShopSellService.saleAmount(0, 64, 2) == 0;
      assert ShopSellService.saleAmount(64, 64, 0) == 0;
      assert ShopSellService.saleAmount(64, 64, -1) == 0;
      assert ShopSellService.saleAmount(64, 64, Double.NaN) == 0;
      assert ShopSellService.saleAmount(64, 64, Double.MAX_VALUE) == 0;
      assert java.util.Arrays.equals(ShopSellService.saleSlots(true, 5, 36), new int[]{5});
      int[] all = ShopSellService.saleSlots(false, 5, 36);
      assert all.length == 36;
      for (int i = 0; i < all.length; i++) assert all[i] == i;
      System.out.println("Sale quantity, hotbar and inventory slot checks passed");
   }
}
