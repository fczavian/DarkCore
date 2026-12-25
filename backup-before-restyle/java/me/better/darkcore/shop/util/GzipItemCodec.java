package me.better.darkcore.shop.util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.bukkit.inventory.ItemStack;

public final class GzipItemCodec {
   private GzipItemCodec() {
   }

   public static ItemStack decode(String base64) {
      if (base64 != null && !base64.isBlank()) {
         try {
            byte[] compressed = Base64.getDecoder().decode(base64);
            ByteArrayOutputStream out = new ByteArrayOutputStream();

            try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
               gis.transferTo(out);
            }

            return ItemStack.deserializeBytes(out.toByteArray());
         } catch (Exception var8) {
            return null;
         }
      } else {
         return null;
      }
   }

   public static String encode(ItemStack item) {
      try {
         byte[] raw = item.serializeAsBytes();
         ByteArrayOutputStream out = new ByteArrayOutputStream();

         try (GZIPOutputStream gos = new GZIPOutputStream(out)) {
            gos.write(raw);
         }

         return Base64.getEncoder().encodeToString(out.toByteArray());
      } catch (Exception var8) {
         return null;
      }
   }
}
