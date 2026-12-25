import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Converts a Litematica .litematic into a Sponge schematic v2 (.schem) that WorldEdit/FAWE can paste.
 * Usage: java Litematic2Schem.java <in.litematic> [out.schem]   (no out = just print info)
 */
public class Litematic2Schem {
   // ----------------------------------------------------------------- minimal NBT
   static final class Tag {
      final byte type; final Object v;
      Tag(int type, Object v) { this.type = (byte) type; this.v = v; }
      @SuppressWarnings("unchecked") Map<String, Tag> c() { return (Map<String, Tag>) v; }
      @SuppressWarnings("unchecked") List<Tag> l() { return (List<Tag>) v; }
      int i() { return ((Number) v).intValue(); }
      String s() { return (String) v; }
   }
   static byte listType(Tag t) { return t.l().isEmpty() ? 0 : t.l().get(0).type; }

   static Tag read(DataInputStream in, int type) throws IOException {
      switch (type) {
         case 1: return new Tag(1, in.readByte());
         case 2: return new Tag(2, in.readShort());
         case 3: return new Tag(3, in.readInt());
         case 4: return new Tag(4, in.readLong());
         case 5: return new Tag(5, in.readFloat());
         case 6: return new Tag(6, in.readDouble());
         case 7: { byte[] b = new byte[in.readInt()]; in.readFully(b); return new Tag(7, b); }
         case 8: return new Tag(8, in.readUTF());
         case 9: { int et = in.readByte(); int n = in.readInt(); List<Tag> l = new ArrayList<>(n);
                   for (int k = 0; k < n; k++) l.add(read(in, et)); return new Tag(9, l); }
         case 10: { Map<String, Tag> m = new LinkedHashMap<>(); int t;
                   while ((t = in.readByte()) != 0) { String name = in.readUTF(); m.put(name, read(in, t)); } return new Tag(10, m); }
         case 11: { int[] a = new int[in.readInt()]; for (int k = 0; k < a.length; k++) a[k] = in.readInt(); return new Tag(11, a); }
         case 12: { long[] a = new long[in.readInt()]; for (int k = 0; k < a.length; k++) a[k] = in.readLong(); return new Tag(12, a); }
         default: throw new IOException("Bad NBT tag type " + type);
      }
   }
   static void write(DataOutputStream out, Tag t) throws IOException {
      switch (t.type) {
         case 1: out.writeByte((Byte) t.v); break;
         case 2: out.writeShort((Short) t.v); break;
         case 3: out.writeInt((Integer) t.v); break;
         case 4: out.writeLong((Long) t.v); break;
         case 5: out.writeFloat((Float) t.v); break;
         case 6: out.writeDouble((Double) t.v); break;
         case 7: { byte[] b = (byte[]) t.v; out.writeInt(b.length); out.write(b); break; }
         case 8: out.writeUTF(t.s()); break;
         case 9: { out.writeByte(listType(t)); out.writeInt(t.l().size()); for (Tag e : t.l()) write(out, e); break; }
         case 10: { for (Map.Entry<String, Tag> e : t.c().entrySet()) { out.writeByte(e.getValue().type); out.writeUTF(e.getKey()); write(out, e.getValue()); } out.writeByte(0); break; }
         case 11: { int[] a = (int[]) t.v; out.writeInt(a.length); for (int x : a) out.writeInt(x); break; }
         case 12: { long[] a = (long[]) t.v; out.writeInt(a.length); for (long x : a) out.writeLong(x); break; }
         default: throw new IOException("Bad tag " + t.type);
      }
   }

   // ----------------------------------------------------------------- conversion
   static String stateString(Tag paletteEntry) {
      Map<String, Tag> m = paletteEntry.c();
      String name = m.get("Name").s();
      Tag props = m.get("Properties");
      if (props == null || props.c().isEmpty()) return name;
      StringJoiner j = new StringJoiner(",", name + "[", "]");
      for (Map.Entry<String, Tag> e : new TreeMap<>(props.c()).entrySet()) j.add(e.getKey() + "=" + e.getValue().s());
      return j.toString();
   }

   /** Block entity ids whose block names differ from the block-entity id. */
   static String blockEntityId(String block) {
      String b = block.replace("minecraft:", "");
      if (b.endsWith("_hanging_sign")) return "minecraft:hanging_sign";
      if (b.endsWith("_sign")) return "minecraft:sign";
      if (b.endsWith("_bed")) return "minecraft:bed";
      if (b.endsWith("_banner")) return "minecraft:banner";
      if (b.endsWith("shulker_box")) return "minecraft:shulker_box";
      if (b.endsWith("_head") || b.endsWith("_skull")) return "minecraft:skull";
      if (b.equals("trapped_chest")) return "minecraft:trapped_chest";
      if (b.endsWith("command_block")) return "minecraft:command_block";
      if (b.equals("spawner")) return "minecraft:mob_spawner";
      if (b.endsWith("_shelf") && !b.equals("chiseled_bookshelf")) return "minecraft:shelf";
      if (b.endsWith("copper_golem_statue")) return "minecraft:copper_golem_statue";
      return "minecraft:" + b;
   }

   public static void main(String[] args) throws Exception {
      Tag root;
      try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of(args[0])))))) {
         int t = in.readByte(); in.readUTF(); root = read(in, t);
      }
      Map<String, Tag> r = root.c();
      int dataVersion = r.containsKey("MinecraftDataVersion") ? r.get("MinecraftDataVersion").i() : 4671;
      Map<String, Tag> regions = r.get("Regions").c();
      System.out.println("Litematic version " + r.get("Version").i() + ", MC data version " + dataVersion + ", regions: " + regions.size());
      if (r.containsKey("Metadata")) {
         Map<String, Tag> md = r.get("Metadata").c();
         for (String k : List.of("Name", "Author", "TotalBlocks", "TotalVolume")) if (md.containsKey(k)) System.out.println("  " + k + ": " + md.get(k).v);
      }

      // Bounding box over all regions (region size may be negative = extends the other way).
      int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
      for (Map.Entry<String, Tag> e : regions.entrySet()) {
         Map<String, Tag> reg = e.getValue().c(); Map<String, Tag> pos = reg.get("Position").c(), size = reg.get("Size").c();
         int[] p = {pos.get("x").i(), pos.get("y").i(), pos.get("z").i()}, s = {size.get("x").i(), size.get("y").i(), size.get("z").i()};
         int[] lo = new int[3], hi = new int[3];
         for (int a = 0; a < 3; a++) { lo[a] = s[a] >= 0 ? p[a] : p[a] + s[a] + 1; hi[a] = lo[a] + Math.abs(s[a]) - 1; }
         minX = Math.min(minX, lo[0]); minY = Math.min(minY, lo[1]); minZ = Math.min(minZ, lo[2]);
         maxX = Math.max(maxX, hi[0]); maxY = Math.max(maxY, hi[1]); maxZ = Math.max(maxZ, hi[2]);
         System.out.printf("  region '%s': pos %s size %dx%dx%d, palette %d, block entities %d, entities %d%n", e.getKey(), Arrays.toString(p), s[0], s[1], s[2],
            reg.get("BlockStatePalette").l().size(), reg.containsKey("TileEntities") ? reg.get("TileEntities").l().size() : 0, reg.containsKey("Entities") ? reg.get("Entities").l().size() : 0);
      }
      int W = maxX - minX + 1, H = maxY - minY + 1, L = maxZ - minZ + 1;
      System.out.println("Combined size: " + W + " x " + H + " x " + L + " (W x H x L)");
      if (args.length < 2) return;

      Map<String, Integer> palette = new LinkedHashMap<>();
      palette.put("minecraft:air", 0);
      int[] blocks = new int[W * H * L];
      List<Tag> blockEntities = new ArrayList<>();
      long nonAir = 0;
      List<String> globalNames = new ArrayList<>(List.of("minecraft:air"));

      for (Tag regTag : regions.values()) {
         Map<String, Tag> reg = regTag.c(); Map<String, Tag> pos = reg.get("Position").c(), size = reg.get("Size").c();
         int sx = size.get("x").i(), sy = size.get("y").i(), sz = size.get("z").i();
         int ax = Math.abs(sx), ay = Math.abs(sy), az = Math.abs(sz);
         int ox = (sx >= 0 ? pos.get("x").i() : pos.get("x").i() + sx + 1) - minX;
         int oy = (sy >= 0 ? pos.get("y").i() : pos.get("y").i() + sy + 1) - minY;
         int oz = (sz >= 0 ? pos.get("z").i() : pos.get("z").i() + sz + 1) - minZ;
         List<Tag> pal = reg.get("BlockStatePalette").l();
         int[] remap = new int[pal.size()]; String[] names = new String[pal.size()];
         for (int k = 0; k < pal.size(); k++) {
            String st = stateString(pal.get(k)); names[k] = st;
            remap[k] = palette.computeIfAbsent(st, x -> { globalNames.add(x); return palette.size(); });
         }
         long[] packed = (long[]) reg.get("BlockStates").v;
         int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(pal.size() - 1));
         long mask = (1L << bits) - 1L;
         long total = (long) ax * ay * az;
         for (long idx = 0; idx < total; idx++) {
            long startBit = idx * bits; int startLong = (int) (startBit >> 6); int off = (int) (startBit & 63);
            long val = packed[startLong] >>> off;
            if (off + bits > 64) val |= packed[startLong + 1] << (64 - off);
            int pi = (int) (val & mask);
            if (pi == 0 && names[0].equals("minecraft:air")) continue;
            int x = (int) (idx % ax), z = (int) ((idx / ax) % az), y = (int) (idx / ((long) ax * az));
            int X = ox + x, Y = oy + y, Z = oz + z;
            int id = remap[pi];
            blocks[X + Z * W + Y * W * L] = id;
            if (!names[pi].equals("minecraft:air") && !names[pi].equals("minecraft:cave_air") && !names[pi].equals("minecraft:void_air")) nonAir++;
         }
         if (reg.containsKey("TileEntities")) {
            for (Tag te : reg.get("TileEntities").l()) {
               Map<String, Tag> m = new LinkedHashMap<>(te.c());
               int X = ox + m.remove("x").i(), Y = oy + m.remove("y").i(), Z = oz + m.remove("z").i();
               String block = globalNames.get(blocks[X + Z * W + Y * W * L]);
               String bare = block.contains("[") ? block.substring(0, block.indexOf('[')) : block;
               if (bare.equals("minecraft:air")) continue;
               Tag id = m.remove("id");
               Map<String, Tag> be = new LinkedHashMap<>();
               be.put("Pos", new Tag(11, new int[]{X, Y, Z}));
               be.put("Id", new Tag(8, id != null ? id.s() : blockEntityId(bare)));
               be.putAll(m);
               blockEntities.add(new Tag(10, be));
            }
         }
      }

      // varint-encode block data
      ByteArrayOutputStream data = new ByteArrayOutputStream();
      for (int b : blocks) { int v = b; while ((v & ~0x7F) != 0) { data.write((v & 0x7F) | 0x80); v >>>= 7; } data.write(v); }

      Map<String, Tag> pal = new LinkedHashMap<>();
      for (Map.Entry<String, Integer> e : palette.entrySet()) pal.put(e.getKey(), new Tag(3, e.getValue()));
      Map<String, Tag> schem = new LinkedHashMap<>();
      schem.put("Version", new Tag(3, 2));
      schem.put("DataVersion", new Tag(3, dataVersion));
      schem.put("Width", new Tag(2, (short) W));
      schem.put("Height", new Tag(2, (short) H));
      schem.put("Length", new Tag(2, (short) L));
      schem.put("Offset", new Tag(11, new int[]{0, 0, 0}));
      schem.put("PaletteMax", new Tag(3, palette.size()));
      schem.put("Palette", new Tag(10, pal));
      schem.put("BlockData", new Tag(7, data.toByteArray()));
      schem.put("BlockEntities", new Tag(9, blockEntities));
      try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(Path.of(args[1])))))) {
         out.writeByte(10); out.writeUTF("Schematic"); write(out, new Tag(10, schem));
      }
      System.out.println("Wrote " + args[1] + ": " + nonAir + " blocks, " + palette.size() + " block states, " + blockEntities.size() + " block entities");
   }
}
