package me.better.darkcore.essentials;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Pastes WorldEdit schematics (.schem / .schematic) from the WorldEdit/FAWE schematics folder into a
 * world without needing a player. Only touches WorldEdit classes when WorldEdit is installed.
 */
public final class SchematicPaster {
   /** {@code centreTopY}: world Y of the highest non-air block in the build's centre column, or Integer.MIN_VALUE. */
   public record Result(boolean ok, String message, int width, int height, int length, int centreTopY) {
   }

   private SchematicPaster() {
   }

   public static boolean available() {
      return Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit") != null || Bukkit.getPluginManager().getPlugin("WorldEdit") != null;
   }

   public static File folder() {
      return WorldEdit.getInstance().getWorkingDirectoryPath(WorldEdit.getInstance().getConfiguration().saveDir).toFile();
   }

   public static List<String> names() {
      File[] files = folder().listFiles((dir, name) -> name.endsWith(".schem") || name.endsWith(".schematic"));
      return files == null ? List.of() : Arrays.stream(files).map(File::getName).sorted().toList();
   }

   public static File find(String name) {
      File dir = folder();
      for (String candidate : List.of(name, name + ".schem", name + ".schematic")) {
         File file = new File(dir, candidate);
         if (file.isFile() && file.getParentFile().equals(dir)) {
            return file;
         }
      }
      return null;
   }

   /**
    * Pastes asynchronously (FAWE handles the block placement). The schematic's minimum corner lands
    * at x,y,z, or with {@code center} the build is centred on x/z (y is still its bottom).
    * Air in the schematic is pasted too, so whatever was there is replaced.
    */
   public static void pasteAsync(JavaPlugin plugin, File file, World world, int x, int y, int z, boolean center, Consumer<Result> done) {
      Bukkit.getAsyncScheduler().runNow(plugin, task -> {
         Result result;
         long started = System.currentTimeMillis();
         try {
            ClipboardFormat format = ClipboardFormats.findByFile(file);
            if (format == null) {
               result = new Result(false, "Unknown schematic format: " + file.getName(), 0, 0, 0, Integer.MIN_VALUE);
            } else {
               Clipboard clipboard;
               try (ClipboardReader reader = format.getReader(new FileInputStream(file))) {
                  clipboard = reader.read();
               }
               BlockVector3 min = clipboard.getRegion().getMinimumPoint();
               BlockVector3 origin = clipboard.getOrigin();
               // Place the clipboard so its minimum corner ends up at the requested position.
               BlockVector3 size = clipboard.getDimensions();
               int startX = center ? x - size.x() / 2 : x;
               int startZ = center ? z - size.z() / 2 : z;
               BlockVector3 to = BlockVector3.at(startX, y, startZ).add(origin.subtract(min));
               // Read from the clipboard, not the world: FAWE doesn't refresh heightmaps straight away.
               int centreTopY = Integer.MIN_VALUE;
               int colX = min.x() + size.x() / 2;
               int colZ = min.z() + size.z() / 2;
               for (int cy = min.y() + size.y() - 1; cy >= min.y(); cy--) {
                  if (!clipboard.getBlock(BlockVector3.at(colX, cy, colZ)).getBlockType().getMaterial().isAir()) {
                     centreTopY = y + (cy - min.y());
                     break;
                  }
               }
               var area = me.better.darkcore.protection.PasteArea.of(startX, y, startZ, size.x(), size.y(), size.z());
               var allowed = new java.util.concurrent.CompletableFuture<Boolean>();
               Bukkit.getGlobalRegionScheduler().execute(plugin, () ->
                  allowed.complete(me.better.darkcore.protection.LandAccess.clearForPaste(world, area)));
               if (!allowed.get(10, java.util.concurrent.TimeUnit.SECONDS) || !plugin.isEnabled())
                  throw new IllegalStateException("Paste intersects protected bounds or protection unavailable");
               try (EditSession session = WorldEdit.getInstance().newEditSessionBuilder().world(BukkitAdapter.adapt(world)).maxBlocks(-1).build()) {
                  Operations.complete(new ClipboardHolder(clipboard).createPaste(session).to(to).ignoreAirBlocks(false).copyEntities(true).build());
               }
               BlockVector3 dims = clipboard.getDimensions();
               result = new Result(true, "Pasted " + file.getName() + " from " + startX + " " + y + " " + startZ + " in " + (System.currentTimeMillis() - started) / 1000L + "s",
                  dims.x(), dims.y(), dims.z(), centreTopY);
            }
         } catch (Exception e) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Could not paste " + file.getName(), e);
            result = new Result(false, "Paste failed: " + e.getClass().getSimpleName() + " - " + e.getMessage(), 0, 0, 0, Integer.MIN_VALUE);
         }
         plugin.getLogger().info("[worlds paste] " + result.message() + " (world " + world.getName() + ")");
         Result finished = result;
         Bukkit.getGlobalRegionScheduler().execute(plugin, () -> done.accept(finished));
      });
   }
}
