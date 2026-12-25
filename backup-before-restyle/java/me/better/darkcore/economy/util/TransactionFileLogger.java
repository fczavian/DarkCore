package me.better.darkcore.economy.util;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

public class TransactionFileLogger {
   private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;
   private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
   private final JavaPlugin plugin;
   private final File logsDir;

   public TransactionFileLogger(JavaPlugin plugin) {
      this.plugin = plugin;
      this.logsDir = new File(plugin.getDataFolder(), "database/economy/logs");
   }

   public synchronized void log(UUID uuid, String currency, String type, double amount, double balanceAfter, String actor) {
      if (!this.logsDir.exists()) {
         this.logsDir.mkdirs();
      }

      File file = new File(this.logsDir, "economy-" + LocalDate.now().format(DATE) + ".log");
      String line = String.format(
         "[%s] %s %s %s amount=%s balance_after=%s actor=%s",
         STAMP.format(LocalDateTime.now()),
         uuid,
         currency,
         type,
         amount,
         balanceAfter,
         actor == null ? "SYSTEM" : actor
      );

      try (
         FileWriter fw = new FileWriter(file, true);
         PrintWriter pw = new PrintWriter(fw);
      ) {
         pw.println(line);
      } catch (IOException var19) {
         this.plugin.getLogger().log(Level.WARNING, "Failed to write economy transaction log", (Throwable)var19);
      }
   }
}
