package me.better.darkcore.duel;

import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.GZIPInputStream;
import me.better.darkcore.protection.LandAccess;
import me.better.darkcore.protection.PasteArea;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

final class ArenaMaps implements TabExecutor {
   static final List<String> NAMES = List.of("briar", "sunspire", "glacier", "inferno", "sakura",
      "atlantis", "eclipse", "foundry", "citadel", "badlands");
   static final int SIZE = 73, HEIGHT = 38, SCHEM_HEIGHT = 356, CENTER = SIZE / 2;
   private final DuelModule module;
   private boolean busy;

   ArenaMaps(DuelModule module) { this.module = module; }

   public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
      return args.length == 1 ? java.util.stream.Stream.concat(NAMES.stream(), java.util.stream.Stream.of("editor")).filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList() : List.of();
   }

   public synchronized boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player p)) return true;
      if (args.length == 1 && args[0].equalsIgnoreCase("editor")) {
         module.admin(p);
         return true;
      }
      if (args.length != 1 || !NAMES.contains(args[0].toLowerCase(Locale.ROOT))) {
         p.sendMessage(DuelModule.TAG + "§f/map <name|editor> §8• §e" + String.join(" §8• §e", NAMES));
         return true;
      }
      if (busy) {
         p.sendMessage(DuelModule.TAG + "§eAn arena is already being pasted.");
         return true;
      }
      String name = args[0].toLowerCase(Locale.ROOT);
      Location center = p.getLocation().toBlockLocation().add(p.getFacing().getDirection().multiply(44));
      var arena = new Arena(name, center.clone().subtract(CENTER,0,CENTER), center.clone().add(CENTER,HEIGHT-1,CENTER));
      arena.generated = true;
      arena.spawns[0] = center.clone().add(-22.5,4,.5);
      arena.spawns[1] = center.clone().add(23.5,4,.5);
      for (int i=0; i<2; i++) {
         arena.spawns[i].setYaw(i == 0 ? -90 : 90);
         arena.spawns[i].setPitch(0);
      }
      busy = true;
      p.sendMessage(DuelModule.TAG + "Checking empty space for §6" + name + " §7at §f" + center.toVector());
      Bukkit.getGlobalRegionScheduler().execute(module.plugin, () -> begin(p, arena));
      return true;
   }

   private void begin(Player p, Arena arena) {
      try {
         Location low = arena.low;
         World world = low.getWorld();
         var area = PasteArea.of(low.getBlockX(), low.getBlockY(), low.getBlockZ(), SIZE, arena.topY()-low.getBlockY()+1, SIZE);
         if (!LandAccess.clearForPaste(world, area) || !world.getWorldBorder().isInside(low)
               || !world.getWorldBorder().isInside(arena.high))
            throw new IllegalArgumentException("Choose an unclaimed area inside the world and height limits.");
         var data = read(module.plugin.getResource("duels/maps/" + arena.name + ".schem"));
         var palette = Arrays.stream(data.palette).map(Bukkit::createBlockData).toArray(BlockData[]::new);
         module.reserve(arena);
         visit(arena, data.blocks, palette, false).thenCompose(v -> visit(arena, data.blocks, palette, true))
            .whenComplete((unused, error) -> Bukkit.getGlobalRegionScheduler().execute(module.plugin, () -> {
               try {
                  if (error != null) throw new IllegalStateException(error.getCause() == null ? error.getMessage() : error.getCause().getMessage());
                  module.install(arena);
                  p.sendMessage(DuelModule.TAG + "§aReady §8• §6" + arena.name + " §7with both spawns. §f/duel admin preview " + arena.name);
                  FoliaTasks.entity(module.plugin, p, () -> p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1));
               } catch (Exception | LinkageError failure) {
                  fail(p, failure);
               } finally {
                  module.release(arena);
                  synchronized (this) { busy = false; }
               }
            }));
      } catch (Exception | LinkageError failure) {
         module.release(arena);
         fail(p, failure);
         synchronized (this) { busy = false; }
      }
   }

   private void fail(Player p, Throwable failure) {
      p.sendMessage(DuelModule.TAG + "§cMap unavailable §8• §e" + failure.getMessage());
   }

   private CompletableFuture<Void> visit(Arena arena, byte[] blocks, BlockData[] palette, boolean paste) {
      var tasks = new ArrayList<CompletableFuture<Void>>();
      Location base = arena.low;
      World world = base.getWorld();
      for (int x=base.getBlockX() >> 4; x <= arena.high.getBlockX() >> 4; x++) {
         for (int z=base.getBlockZ() >> 4; z <= arena.high.getBlockZ() >> 4; z++) {
            int cx = x, cz = z;
            var task = new CompletableFuture<Void>();
            tasks.add(task);
            FoliaTasks.globalLater(module.plugin, () -> world.getChunkAtAsync(cx, cz).whenComplete((chunk, error) -> {
               if (error != null) { task.completeExceptionally(error); return; }
               Bukkit.getRegionScheduler().execute(module.plugin, world, cx, cz, () -> {
                  try {
                     if (!module.reserved(arena)) throw new IllegalStateException("Arena setup was cancelled.");
                     int dx = cx*16 - base.getBlockX(), dz = cz*16 - base.getBlockZ();
                     for (int y=0; y<HEIGHT; y++) {
                        for (int i=Math.max(0,dx); i<Math.min(SIZE,dx+16); i++) {
                           for (int j=Math.max(0,dz); j<Math.min(SIZE,dz+16); j++) {
                              BlockData data = palette[blocks[(y*SIZE+j)*SIZE+i] & 255];
                              if (paste && data.getMaterial().isAir()) continue;
                              var block = chunk.getBlock(i-dx,base.getBlockY()+y,j-dz);
                              if (!block.getType().isAir()) throw new IllegalArgumentException(
                                 "Space occupied at " + block.getX() + ", " + block.getY() + ", " + block.getZ() + ". Fly higher or use a void world.");
                              if (paste) block.setBlockData(data, false);
                           }
                        }
                     }
                     task.complete(null);
                  } catch (RuntimeException failure) { task.completeExceptionally(failure); }
               });
            }), 1 + (tasks.size()-1)/(paste ? 2 : 5));
         }
      }
      return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new));
   }

   record Blueprint(String[] palette, byte[] blocks) {}

   // Only read the fixed Sponge v2 layout emitted by tools/GenerateArenas.py for bundled maps.
   static Blueprint read(InputStream source) throws IOException {
      if (source == null) throw new IOException("Missing map resource");
      try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(source)))) {
         tag(in,10,"Schematic");
         tag(in,3,"Version");
         if (in.readInt()!=2) throw new IOException("Expected Sponge v2");
         tag(in,3,"DataVersion"); in.readInt();
         for (String key : List.of("Width", "Height", "Length")) {
            tag(in,2,key);
            if (in.readShort() != (key.equals("Height") ? SCHEM_HEIGHT : SIZE)) throw new IOException("Invalid dimensions");
         }
         tag(in,11,"Offset");
         if (in.readInt()!=3) throw new IOException("Invalid offset");
         in.skipNBytes(12);
         tag(in,3,"PaletteMax");
         int count = in.readInt();
         if (count < 1 || count >= 128) throw new IOException("Invalid palette");
         String[] palette = new String[count];
         tag(in,10,"Palette");
         for (int i=0;i<count;i++) {
            if (in.readByte()!=3) throw new IOException("Invalid entry");
            String name = in.readUTF();
            if (in.readInt()!=i) throw new IOException("Unexpected block ID");
            palette[i]=name;
         }
         if (in.readByte()!=0) throw new IOException("Missing palette end");
         tag(in,7,"BlockData");
         if (in.readInt()!=SIZE*SIZE*SCHEM_HEIGHT) throw new IOException("Invalid volume");
         byte[] blocks = new byte[SIZE*SIZE*SCHEM_HEIGHT];
         in.readFully(blocks);
         for (byte id : blocks) if (id<0 || id>=count) throw new IOException("Unknown block ID");
         return new Blueprint(palette,blocks);
      }
   }

   private static void tag(DataInputStream in, int type, String name) throws IOException {
      if (in.readByte()!=type || !in.readUTF().equals(name)) throw new IOException("Missing " + name);
   }
}
