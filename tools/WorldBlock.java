import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Prints the block at world coordinates from a world's region files (read-only).
 *   java WorldBlock.java <worldFolder> <x> <y> <z> [<x> <y> <z> ...]
 */
public class WorldBlock {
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
   static String block(File world, int x, int y, int z) throws Exception {
      int cx = Math.floorDiv(x, 16), cz = Math.floorDiv(z, 16);
      File rf = new File(world, "region/r." + Math.floorDiv(cx, 32) + "." + Math.floorDiv(cz, 32) + ".mca");
      if (!rf.exists()) return "no region";
      try (RandomAccessFile raf = new RandomAccessFile(rf, "r")) {
         int idx = (Math.floorMod(cx, 32) + Math.floorMod(cz, 32) * 32) * 4;
         raf.seek(idx);
         int loc = raf.readInt();
         int off = loc >>> 8;
         if (off == 0) return "no chunk";
         raf.seek(off * 4096L);
         int len = raf.readInt();
         int comp = raf.readByte();
         byte[] data = new byte[len - 1];
         raf.readFully(data);
         InputStream is = new ByteArrayInputStream(data);
         if (comp == 1) is = new GZIPInputStream(is);
         else if (comp == 2) is = new InflaterInputStream(is);
         else return "compression " + comp;
         DataInputStream in = new DataInputStream(new BufferedInputStream(is));
         in.readByte(); in.readUTF();
         Map<String, Object> root = (Map<String, Object>) read(in, 10);
         List<Object> sections = (List<Object>) root.get("sections");
         int sy = Math.floorDiv(y, 16);
         for (Object o : sections) {
            Map<String, Object> s = (Map<String, Object>) o;
            if (((Number) s.get("Y")).intValue() != sy) continue;
            Map<String, Object> bs = (Map<String, Object>) s.get("block_states");
            List<Object> pal = (List<Object>) bs.get("palette");
            int i = 0;
            if (pal.size() > 1) {
               long[] d = (long[]) bs.get("data");
               int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(pal.size() - 1));
               int per = 64 / bits;
               int n = (Math.floorMod(y, 16) * 16 + Math.floorMod(z, 16)) * 16 + Math.floorMod(x, 16);
               i = (int) ((d[n / per] >>> ((n % per) * bits)) & ((1L << bits) - 1));
            }
            return (String) ((Map<String, Object>) pal.get(i)).get("Name");
         }
         return "no section";
      }
   }

   public static void main(String[] a) throws Exception {
      File w = new File(a[0]);
      if (a.length >= 8 && a[1].equals("scan")) {
         // scan <x1> <y1> <z1> <x2> <y2> <z2> <filter>: prints matching blocks in the box
         int x1 = Integer.parseInt(a[2]), y1 = Integer.parseInt(a[3]), z1 = Integer.parseInt(a[4]);
         int x2 = Integer.parseInt(a[5]), y2 = Integer.parseInt(a[6]), z2 = Integer.parseInt(a[7]);
         String filter = a.length > 8 ? a[8] : "";
         for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) for (int y = y1; y <= y2; y++) {
            String b = block(w, x, y, z);
            if (b.contains(filter)) System.out.println(x + " " + y + " " + z + " " + b);
         }
         return;
      }
      for (int i = 1; i + 2 < a.length; i += 3) {
         int x = Integer.parseInt(a[i]), y = Integer.parseInt(a[i + 1]), z = Integer.parseInt(a[i + 2]);
         System.out.println(x + " " + y + " " + z + " " + block(w, x, y, z));
      }
   }
}
