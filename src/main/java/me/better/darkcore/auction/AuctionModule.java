package me.better.darkcore.auction;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import me.better.darkcore.auction.gui.AuctionGuiListener;
import me.better.darkcore.auction.gui.ConfirmGui;
import me.better.darkcore.auction.storage.AuctionStorage;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ColorUtil;
import me.better.darkcore.util.DatabaseFolder;
import me.better.darkcore.util.FoliaTasks;
import me.better.darkcore.util.ModuleConfig;
import me.better.darkcore.util.DarkGuards;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class AuctionModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private ModuleConfig menuMainFile;
   private ModuleConfig menuMyItemsFile;
   private ModuleConfig menuConfirmFile;
   private ModuleConfig menuShulkerFile;
   private AuctionConfig config;
   private AuctionMessages messages;
   private AuctionStorage storage;
   private AuctionBlacklist blacklist;
   private AuctionService service;
   private AuctionCommand command;
   private AuctionGuiListener guiListener;
   private ScheduledTask expiryTask;
   private ScheduledTask actionBarTask;
   private final Map<UUID, AuctionModule.PendingSell> pendingSells = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Integer> pendingAdminRemoves = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Integer> pendingBuys = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Long> lastClick = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Integer> lastMainPage = Collections.synchronizedMap(new HashMap<>());

   public AuctionModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "auction";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "auction/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "auction/messages.yml");
      this.menuMainFile = new ModuleConfig(this.plugin, "auction/menu/main.yml");
      this.menuMyItemsFile = new ModuleConfig(this.plugin, "auction/menu/myitems.yml");
      this.menuConfirmFile = new ModuleConfig(this.plugin, "auction/menu/confirm.yml");
      this.menuShulkerFile = new ModuleConfig(this.plugin, "auction/menu/shulkerpreview.yml");
      this.config = new AuctionConfig(this.configFile);
      this.messages = new AuctionMessages(this.messagesFile);
      this.storage = new AuctionStorage(this.plugin, DatabaseFolder.of(this.plugin, "auction"));
      this.storage.connect();
      this.blacklist = new AuctionBlacklist(this.config);
      this.service = new AuctionService(this.storage, this.config, this.blacklist, this.messages);
      this.command = new AuctionCommand(this);
      if (this.plugin.getCommand("auctionhouse") != null) {
         this.plugin.getCommand("auctionhouse").setExecutor(this.command);
         this.plugin.getCommand("auctionhouse").setTabCompleter(this.command);
      }

      this.guiListener = new AuctionGuiListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.guiListener, this.plugin);
      this.startExpiryTask();
   }

   private void startExpiryTask() {
      this.expiryTask = FoliaTasks.asyncTimer(
         this.plugin, new AuctionExpiryTask(this.storage, this.config), 100L, this.config.getExpirationCheckIntervalTicks()
      );
   }

   @Override
   public void disable() {
      if (this.actionBarTask != null) {
         this.actionBarTask.cancel();
         this.actionBarTask = null;
      }
      if (this.expiryTask != null) {
         this.expiryTask.cancel();
      }

      for (Player player : this.plugin.getServer().getOnlinePlayers()) {
         if (player.getOpenInventory().getTopInventory().getHolder() instanceof ConfirmGui.ConfirmHolder) {
            player.closeInventory();
         }
      }

      for (Entry<UUID, AuctionModule.PendingSell> entry : this.pendingSells.entrySet()) {
         Player owner = this.plugin.getServer().getPlayer(entry.getKey());
         if (owner != null) {
            for (ItemStack overflow : owner.getInventory().addItem(new ItemStack[]{entry.getValue().item()}).values()) {
               DarkGuards.drop(owner.getWorld(), owner.getLocation(), overflow);
            }
         }
      }

      if (this.guiListener != null) {
         HandlerList.unregisterAll(this.guiListener);
      }

      if (this.storage != null) {
         this.storage.disconnect();
      }

      this.pendingSells.clear();
      this.pendingAdminRemoves.clear();
      this.pendingBuys.clear();
   }

   @Override
   public void reload() {
      this.expiryTask.cancel();
      this.configFile.reload();
      this.messagesFile.reload();
      this.menuMainFile.reload();
      this.menuMyItemsFile.reload();
      this.menuConfirmFile.reload();
      this.menuShulkerFile.reload();
      this.startExpiryTask();
   }

   public ConfigurationSection menu(String name) {
      return switch (name) {
         case "main" -> this.menuMainFile.yaml();
         case "myitems" -> this.menuMyItemsFile.yaml();
         case "confirm" -> this.menuConfirmFile.yaml();
         case "shulkerpreview" -> this.menuShulkerFile.yaml();
         default -> throw new IllegalArgumentException("Unknown auction menu: " + name);
      };
   }

   public AuctionConfig getConfig() {
      return this.config;
   }

   public AuctionMessages getMessages() {
      return this.messages;
   }

   public AuctionService getService() {
      return this.service;
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public Map<UUID, AuctionModule.PendingSell> pendingSells() {
      return this.pendingSells;
   }

   public Map<UUID, Integer> pendingAdminRemoves() {
      return this.pendingAdminRemoves;
   }

   public Map<UUID, Integer> pendingBuys() {
      return this.pendingBuys;
   }

   public int getLastMainPage(UUID uuid) {
      return this.lastMainPage.getOrDefault(uuid, 0);
   }

   public void setLastMainPage(UUID uuid, int page) {
      this.lastMainPage.put(uuid, page);
   }

   public boolean tryClick(Player player) {
      long now = System.currentTimeMillis();
      Long last = this.lastClick.get(player.getUniqueId());
      if (last != null && now - last < this.config.getClickCooldownMs()) {
         return false;
      } else {
         this.lastClick.put(player.getUniqueId(), now);
         return true;
      }
   }

   public void playSound(Player player, String key) {
      Sound sound = this.config.getSound(key);
      if (sound != null) {
         player.playSound(player.getLocation(), sound, this.config.getSoundVolume(key), this.config.getSoundPitch(key));
      }
   }

   public void sendSellError(Player player, AuctionService.SellResult result, double price) {
      switch (result) {
         case NO_ITEM:
            player.sendMessage(this.messages.get("sell.no-item"));
            break;
         case CREATIVE_MODE:
            player.sendMessage(this.messages.get("sell.creative-mode"));
            break;
         case INVALID_PRICE:
            player.sendMessage(
               this.messages
                  .get("sell.invalid-price", Map.of("{min}", String.valueOf(this.config.getMinPrice()), "{max}", String.valueOf(this.config.getMaxPrice())))
            );
            break;
         case BLACKLISTED:
            player.sendMessage(this.messages.get("sell.blacklisted"));
            break;
         case LIMIT_REACHED:
            player.sendMessage(this.messages.get("sell.limit-reached", Map.of("{limit}", String.valueOf(this.config.getListingLimit(player)))));
            break;
         case LISTING_FEE_INSUFFICIENT:
            double fee = price * (this.config.getListingFeePercent() / 100.0);
            player.sendMessage(this.messages.get("sell.listing-fee-insufficient", Map.of("{fee}", String.valueOf(fee))));
            break;
         default:
            player.sendMessage(this.messages.get("errors.generic"));
      }
   }

   public record PendingSell(ItemStack item, double price) {
   }

   public void broadcastListing(Player player, ItemStack item, double price) {
      if (this.config.showListingBar()) {
         this.announce(this.config.getActionBarFormat(), player, item, price, this.config.announceListings());
      }
   }

   public void broadcastActionBar(String format, Player player, ItemStack item, double price) {
      if (this.config.isActionBarEnabled()) this.announce(format, player, item, price, false);
   }

   private synchronized void announce(String format, Player player, ItemStack item, double price, boolean chat) {
      if (format == null || format.isBlank()) return;
      String name;
      var meta = item.getItemMeta();
      if (meta != null && meta.hasDisplayName()) {
         name = PlainTextComponentSerializer.plainText().serialize(meta.displayName()).replaceAll("[\\r\\n]+", " ");
      } else {
         StringBuilder sb = new StringBuilder();
         for (String w : item.getType().name().toLowerCase(java.util.Locale.ROOT).split("_")) {
            if (!w.isEmpty()) {
               sb.append(sb.length() == 0 ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
         }
         name = sb.toString();
      }
      if (item.getAmount() > 1) {
         name = item.getAmount() + "x " + name;
      }
      String priceText = price == Math.floor(price) ? String.format(java.util.Locale.US, "%,.0f", price) : String.format(java.util.Locale.US, "%,.2f", price);
      String itemName = name;
      Component line = LegacyComponentSerializer.legacySection().deserialize(ColorUtil.color(format)
         .replace("{player}", player.getName()).replace("{price}", priceText))
         .replaceText(builder -> builder.matchLiteral("{item}").replacement(Component.text(itemName)));
      if (chat) {
         for (Player online : Bukkit.getOnlinePlayers()) online.sendMessage(line);
      }
      if (this.actionBarTask != null) this.actionBarTask.cancel();
      int[] left = {this.config.getActionBarSeconds()};
      this.actionBarTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(this.plugin, task -> {
         for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendActionBar(line);
         }
         if (--left[0] <= 0) task.cancel();
      }, 1L, 20L);
   }
}
