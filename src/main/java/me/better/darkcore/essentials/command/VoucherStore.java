package me.better.darkcore.essentials.command;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

// The item carries only a bearer ID. Authority, command and spent state stay on the server.
final class VoucherStore {
   record Binding(String material, String side, boolean console, String command) {}
   private final Path folder;

   VoucherStore(Path folder) { this.folder = folder; }

   UUID issue(Binding binding) throws IOException {
      if (binding.command().isBlank() || binding.command().chars().anyMatch(Character::isISOControl))
         throw new IllegalArgumentException("Invalid voucher command");
      UUID id = UUID.randomUUID();
      Files.createDirectories(folder);
      Files.writeString(folder.resolve(id + ".active"), binding.material() + "\n" + binding.side() + "\n"
         + binding.console() + "\n" + binding.command(), StandardOpenOption.CREATE_NEW, StandardOpenOption.SYNC);
      return id;
   }

   Binding read(UUID id, String material, String side) throws IOException {
      try {
         if (Files.exists(folder.resolve(id + ".spent"))) return null;
         String[] fields = Files.readString(folder.resolve(id + ".active")).split("\n", -1);
         if (fields.length != 4 || !fields[0].equals(material) || !fields[1].equals(side)
               || fields[3].isBlank() || fields[3].chars().anyMatch(Character::isISOControl)) return null;
         return new Binding(material, side, Boolean.parseBoolean(fields[2]), fields[3]);
      } catch (NoSuchFileException missing) {
         return null;
      }
   }

   // Exclusive creation has one winner even when two regions redeem copies simultaneously.
   boolean claim(UUID id) throws IOException {
      try {
         if (!Files.isRegularFile(folder.resolve(id + ".active"))) return false;
         Files.createFile(folder.resolve(id + ".spent"));
         return true;
      } catch (NoSuchFileException | FileAlreadyExistsException spent) {
         return false;
      }
   }
}
