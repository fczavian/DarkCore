package me.better.darkcore.util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

public final class ItemSerializer {
   private ItemSerializer() {
   }

   public static String serialize(ItemStack item) {
      try {
         String var3;
         try (ByteArrayOutputStream byteStream = new ByteArrayOutputStream()) {
            BukkitObjectOutputStream dataStream = new BukkitObjectOutputStream(byteStream);

            try {
               dataStream.writeObject(item);
               var3 = Base64.getEncoder().encodeToString(byteStream.toByteArray());
            } catch (Throwable var7) {
               try {
                  dataStream.close();
               } catch (Throwable var6) {
                  var7.addSuppressed(var6);
               }

               throw var7;
            }

            dataStream.close();
         }

         return var3;
      } catch (IOException var9) {
         throw new RuntimeException("Failed to serialize ItemStack", var9);
      }
   }

   public static String reward(ItemStack item) {
      return "nbt:" + Base64.getEncoder().encodeToString(item.serializeAsBytes());
   }

   public static ItemStack deserialize(String data) {
      if (data.startsWith("built:")) data = data.substring(data.indexOf(':', 6) + 1);
      if (data.startsWith("nbt:")) return ItemStack.deserializeBytes(Base64.getDecoder().decode(data.substring(4)));
      try {
         ItemStack var3;
         try (ByteArrayInputStream byteStream = new ByteArrayInputStream(Base64.getDecoder().decode(data))) {
            BukkitObjectInputStream dataStream = new BukkitObjectInputStream(byteStream);

            try {
               var3 = (ItemStack)dataStream.readObject();
            } catch (Throwable var7) {
               try {
                  dataStream.close();
               } catch (Throwable var6) {
                  var7.addSuppressed(var6);
               }

               throw var7;
            }

            dataStream.close();
         }

         return var3;
      } catch (ClassNotFoundException | IOException var9) {
         throw new RuntimeException("Failed to deserialize ItemStack", var9);
      }
   }
}
