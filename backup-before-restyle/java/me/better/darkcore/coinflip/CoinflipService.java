package me.better.darkcore.coinflip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import me.better.darkcore.hooks.EconomyHook;
import me.better.darkcore.util.DarkFixes;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class CoinflipService {
   private final CoinflipModule module;
   private final Map<Integer, CoinflipEntry> entries = Collections.synchronizedMap(new LinkedHashMap<>());
   private final AtomicInteger idGenerator = new AtomicInteger(1);

   public CoinflipService(CoinflipModule module) {
      this.module = module;
   }

   private CoinflipConfig config() {
      return this.module.getConfig();
   }

   private CoinflipMessages messages() {
      return this.module.getMessages();
   }

   public synchronized List<CoinflipEntry> getWaitingEntries() {
      List<CoinflipEntry> waiting = new ArrayList<>();

      for (CoinflipEntry entry : this.entries.values()) {
         if (entry.getState() == CoinflipEntry.State.WAITING) {
            waiting.add(entry);
         }
      }

      waiting.sort(Comparator.comparingLong(CoinflipEntry::getCreatedAt).reversed());
      return waiting;
   }

   public synchronized Optional<CoinflipEntry> get(int id) {
      return Optional.ofNullable(this.entries.get(id));
   }

   public synchronized Optional<CoinflipEntry> getOwnEntry(UUID uuid) {
      for (CoinflipEntry entry : this.entries.values()) {
         if (entry.getCreator().equals(uuid) && entry.getState() == CoinflipEntry.State.WAITING) {
            return Optional.of(entry);
         }
      }

      return Optional.empty();
   }

   public void create(Player player, double amount) {
      if (!EconomyHook.isPresent()) {
         player.sendMessage(this.messages().get("no-economy"));
      } else if (!(amount < this.config().getMinAmount()) && !(amount > this.config().getMaxAmount())) {
         synchronized (this) {
            if (this.getOwnEntry(player.getUniqueId()).isPresent()) {
               player.sendMessage(this.messages().get("already-has-active"));
               return;
            }

            if (this.entries.size() >= this.config().getMaxActiveEntries()) {
               player.sendMessage(this.messages().get("too-many-active"));
               return;
            }

            if (!EconomyHook.has(player, amount)) {
               player.sendMessage(this.messages().get("insufficient-funds"));
               return;
            }

            if (!EconomyHook.withdraw(player, amount)) {
               player.sendMessage(this.messages().get("insufficient-funds"));
               return;
            }

            int id = this.idGenerator.getAndIncrement();
            CoinflipEntry entry = new CoinflipEntry(id, player.getUniqueId(), player.getName(), amount, System.currentTimeMillis());
            this.entries.put(id, entry);
            DarkFixes.betAdded(this);
         }

         player.sendMessage(this.messages().get("coinflip-created", Map.of("<amount>", this.format(amount))));
         if (this.config().isBroadcastCreate()) {
            Bukkit.broadcastMessage(this.messages().get("broadcast-create", Map.of("<creator>", player.getName(), "<amount>", this.format(amount))));
         }
      } else {
         player.sendMessage(
            this.messages()
               .get("invalid-amount", Map.of("<min>", this.format(this.config().getMinAmount()), "<max>", this.format(this.config().getMaxAmount())))
         );
      }
   }

   public void cancel(Player player) {
      CoinflipEntry entry;
      synchronized (this) {
         Optional<CoinflipEntry> own = this.getOwnEntry(player.getUniqueId());
         if (own.isEmpty()) {
            player.sendMessage(this.messages().get("no-coinflip-found"));
            return;
         }

         entry = own.get();
         this.entries.remove(entry.getId());
         DarkFixes.betRemoved(this);
      }

      EconomyHook.deposit(player, entry.getAmount());
      player.sendMessage(this.messages().get("coinflip-deleted", Map.of("<amount>", this.format(entry.getAmount()))));
   }

   public void join(Player joiner, int id) {
      CoinflipEntry entry;
      synchronized (this) {
         Optional<CoinflipEntry> found = this.get(id);
         if (found.isEmpty()) {
            joiner.sendMessage(this.messages().get("coinflip-not-found"));
            return;
         }

         entry = found.get();
         if (entry.getCreator().equals(joiner.getUniqueId())) {
            joiner.sendMessage(this.messages().get("cannot-join-own"));
            return;
         }

         if (entry.getState() != CoinflipEntry.State.WAITING) {
            joiner.sendMessage(this.messages().get("coinflip-in-progress", Map.of("<creator>", entry.getCreatorName())));
            return;
         }

         if (this.config().isSameIpCheck() && this.sameIp(entry.getCreator(), joiner)) {
            joiner.sendMessage(this.messages().get("same-ip-detected"));
            return;
         }

         if (!EconomyHook.has(joiner, entry.getAmount())) {
            joiner.sendMessage(this.messages().get("insufficient-funds"));
            return;
         }

         if (!EconomyHook.withdraw(joiner, entry.getAmount())) {
            joiner.sendMessage(this.messages().get("insufficient-funds"));
            return;
         }

         entry.setState(CoinflipEntry.State.IN_PROGRESS);
         entry.setOpponent(joiner.getUniqueId());
         entry.setOpponentName(joiner.getName());
         DarkFixes.betAdded(this);
      }

      boolean creatorWon = Math.random() < 0.5;
      this.module.getAnimationGui().play(entry, joiner, creatorWon, () -> this.resolve(entry, creatorWon));
   }

   private void resolve(CoinflipEntry entry, boolean creatorWon) {
      synchronized (this) {
         Object var10000 = this.entries.remove(entry.getId());
         DarkFixes.betRemoved(this);
         if (var10000 == null) {
            return;
         }
      }

      UUID winnerUuid = creatorWon ? entry.getCreator() : entry.getOpponent();
      String winnerName = creatorWon ? entry.getCreatorName() : entry.getOpponentName();
      UUID loserUuid = creatorWon ? entry.getOpponent() : entry.getCreator();
      String loserName = creatorWon ? entry.getOpponentName() : entry.getCreatorName();
      double pot = entry.getAmount() * 2.0;
      OfflinePlayer winner = Bukkit.getOfflinePlayer(winnerUuid);
      EconomyHook.deposit(winner, pot);
      this.module.getStats().recordWin(winnerUuid, entry.getAmount());
      this.module.getStats().recordLoss(loserUuid, entry.getAmount());
      Player winnerOnline = Bukkit.getPlayer(winnerUuid);
      if (winnerOnline != null) {
         winnerOnline.sendMessage(this.messages().get("coinflip-won", Map.of("<amount>", this.format(pot))));
      }

      Player loserOnline = Bukkit.getPlayer(loserUuid);
      if (loserOnline != null) {
         loserOnline.sendMessage(this.messages().get("coinflip-lost", Map.of("<amount>", this.format(entry.getAmount()))));
      }

      if (this.config().isBroadcastWin()) {
         Bukkit.broadcastMessage(
            this.messages().get("broadcast-win", Map.of("<winner>", winnerName, "<loser>", loserName, "<amount>", this.format(entry.getAmount())))
         );
      }
   }

   private boolean sameIp(UUID creatorUuid, Player joiner) {
      Player creator = Bukkit.getPlayer(creatorUuid);
      return creator != null && creator.getAddress() != null && joiner.getAddress() != null
         ? creator.getAddress().getAddress().getHostAddress().equals(joiner.getAddress().getAddress().getHostAddress())
         : false;
   }

   public synchronized void refundAllAndClear() {
      DarkFixes.betsClearing(this);

      for (CoinflipEntry entry : this.entries.values()) {
         EconomyHook.deposit(Bukkit.getOfflinePlayer(entry.getCreator()), entry.getAmount());
         if (entry.getOpponent() != null) {
            EconomyHook.deposit(Bukkit.getOfflinePlayer(entry.getOpponent()), entry.getAmount());
         }
      }

      this.entries.clear();
   }

   private String format(double amount) {
      return amount == Math.floor(amount) ? String.valueOf((long)amount) : String.format("%.2f", amount);
   }
}
