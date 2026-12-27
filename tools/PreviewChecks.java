package me.better.darkcore.auction.gui;

import org.bukkit.Material;

class PreviewChecks {
   public static void main(String[] args) {
      assert AuctionGui.isShulker(Material.SHULKER_BOX);
      assert AuctionGui.isShulker(Material.CYAN_SHULKER_BOX);
      assert !AuctionGui.isShulker(Material.CHEST);
      var preview = new AuctionGui.ShulkerPreviewHolder();
      assert !preview.shouldReturn(preview);
      preview.pinned = false;
      assert preview.shouldReturn(preview);
      assert !preview.shouldReturn(new AuctionGui.ShulkerPreviewHolder());
      assert !preview.shouldReturn(null);
      preview.pinned = true;
      assert !preview.shouldReturn(preview);
      System.out.println("Shulker detection, preview timeout and pinning passed");
   }
}
