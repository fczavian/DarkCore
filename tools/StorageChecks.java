package me.better.darkcore.protection;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
class StorageChecks {
   public static void main(String[] args) {
      var directions = new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
      for (int i = 0; i < 4; i++) {
         assert StorageProtectionListener.partner(directions[i], Chest.Type.LEFT) == directions[(i+1)%4];
         assert StorageProtectionListener.partner(directions[i], Chest.Type.RIGHT) == directions[(i+3)%4];
      }
      System.out.println("8 chest direction checks passed");
   }
}
