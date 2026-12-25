import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Reads a Sponge v2 .schem (as written by Litematic2Schem) and answers questions about it in
 * WORLD coordinates of the DarkMC spawn paste (centre x/z = 0, bottom y = baseY).
 *
 *   java SchemQuery.java <file.schem> <baseY> blocks <x1> <z1> <x2> <z2> <y1> <y2> [filter]
 *       lists every block whose id contains [filter] in the box
 *   java SchemQuery.java <file.schem> <baseY> top <x1> <z1> <x2> <z2>
 *       prints the highest non-air block per column (id, world y)
 */
public class SchemQuery {
   static Object read(DataInputStream in, int type) throws IOException {
      switch (type) {
         case 1: return in.readByte();
         case 2: return in.readShort();
         case 3: return in.readInt();
         case 4: return in.readLong();
         case 5: return in.readFloat();
         case 6: return in.readDouble();
         case 7: { byte[] b = new byte[in.readInt()]; in.readFully(b); return b; }
         case 8: return in.readUTF();
         case 9: { int t = in.readByte(); int n = in.readInt(); List<Object> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(read(in, t)); return l; }
         case 10: { Map<String, Object> m = new LinkedHashMap<>(); while (true) { int t = in.readByte(); if (t == 0) return m; String k = in.readUTF(); m.put(k, read(in, t)); } }
         case 11: { int[] a = new int[in.readInt()]; for (int i = 0; i < a.length; i++) a[i] = in.readInt(); return a; }
         case 12: { long[] a = new long[in.readInt()]; for (int i = 0; i < a.length; i++) a[i] = in.readLong(); return a; }
         default: throw new IOException("bad tag " + type);
      }
   }

   @SuppressWarnings("unchecked")
   public static void main(String[] a) throws Exception {
      Map<String, Object> root;
      try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of(a[0])))))) {
         in.readByte(); in.readUTF(); root = (Map<String, Object>) read(in, 10);
      }
      int W = (Short) root.get("Width") & 0xFFFF, H = (Short) root.get("Height") & 0xFFFF, L = (Short) root.get("Length") & 0xFFFF;
      String[] names = new String[(Integer) root.get("PaletteMax")];
      for (Map.Entry<String, Object> e : ((Map<String, Object>) root.get("Palette")).entrySet()) names[(Integer) e.getValue()] = e.getKey();
      byte[] data = (byte[]) root.get("BlockData");
      int[] blocks = new int[W * H * L];
      for (int i = 0, p = 0; i < blocks.length; i++) { int v = 0, s = 0, b; do { b = data[p++]; v |= (b & 0x7F) << s; s += 7; } while ((b & 0x80) != 0); blocks[i] = v; }
      int baseY = Integer.parseInt(a[1]), offX = -(W / 2), offZ = -(L / 2);
      String mode = a[2];
      int x1 = Integer.parseInt(a[3]), z1 = Integer.parseInt(a[4]), x2 = Integer.parseInt(a[5]), z2 = Integer.parseInt(a[6]);
      for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
         for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            int ix = x - offX, iz = z - offZ;
            if (ix < 0 || iz < 0 || ix >= W || iz >= L) continue;
            if (mode.equals("top")) {
               for (int iy = H - 1; iy >= 0; iy--) {
                  String n = names[blocks[(iy * L + iz) * W + ix]];
                  if (!n.contains("air")) { System.out.println(x + " " + (baseY + iy) + " " + z + " " + n); break; }
               }
            } else {
               int y1 = Integer.parseInt(a[7]), y2 = Integer.parseInt(a[8]);
               String filter = a.length > 9 ? a[9] : "";
               for (int y = y1; y <= y2; y++) {
                  int iy = y - baseY;
                  if (iy < 0 || iy >= H) continue;
                  String n = names[blocks[(iy * L + iz) * W + ix]];
                  if (!n.contains("air") && n.contains(filter)) System.out.println(x + " " + y + " " + z + " " + n);
               }
            }
         }
      }
   }
}
