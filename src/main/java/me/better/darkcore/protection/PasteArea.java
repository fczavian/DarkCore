package me.better.darkcore.protection;

/** Inclusive block bounds. Claim checks intentionally cover the full column. */
public record PasteArea(int x, int y, int z, int maxX, int maxY, int maxZ) {
   public static PasteArea of(int x, int y, int z, int width, int height, int depth) {
      if (width <= 0 || height <= 0 || depth <= 0) throw new IllegalArgumentException("Empty paste");
      return new PasteArea(x,y,z,Math.addExact(x,width-1),Math.addExact(y,height-1),Math.addExact(z,depth-1));
   }
   public boolean intersects(int left, int front, int right, int back) {
      return left <= maxX && right >= x && front <= maxZ && back >= z;
   }
}
