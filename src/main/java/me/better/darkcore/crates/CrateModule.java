package me.better.darkcore.crates;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.better.darkcore.crates.gui.CratePreviewGui;
import me.better.darkcore.crates.listener.CrateInteractListener;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ItemSerializer;
import me.better.darkcore.util.ModuleConfig;
import me.better.darkcore.util.DarkGuards;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class CrateModule implements HuntModule {
   private final JavaPlugin plugin;
   me.better.darkcore.util.sign.SignPromptService rewardSigns;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private CrateConfig config;
   private CrateMessages messages;
   private CrateRegistry registry;
   private KeyRegistry keyRegistry;
   private KeyStorage keyStorage;
   private CratePreviewGui previewGui;
   private CrateInteractListener interactListener;
   private me.better.darkcore.crates.listener.CrateItemAbilities abilities;
   private final Map<UUID, Long> openCooldown = Collections.synchronizedMap(new HashMap<>());
   private final Map<UUID, Long> previewCooldown = Collections.synchronizedMap(new HashMap<>());

   public CrateModule(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public String getName() {
      return "crates";
   }

   @Override
   public void enable() {
      rewardSigns = new me.better.darkcore.util.sign.SignPromptService(plugin);
      plugin.getServer().getPluginManager().registerEvents(rewardSigns, plugin);
      this.configFile = new ModuleConfig(this.plugin, "crates/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "crates/messages.yml");
      this.config = new CrateConfig(this.configFile);
      this.messages = new CrateMessages(this.messagesFile);
      this.registry = new CrateRegistry(this.plugin);
      this.registry.loadAll();
      this.keyRegistry = new KeyRegistry(this.plugin);
      this.keyRegistry.load();
      this.keyStorage = new KeyStorage(this.plugin);
      this.keyStorage.load();
      this.previewGui = new CratePreviewGui(this);
      this.interactListener = new CrateInteractListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.interactListener, this.plugin);
      this.abilities = new me.better.darkcore.crates.listener.CrateItemAbilities(this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.abilities, this.plugin);
      this.registerCommand("crate", new CrateCommand(this));
      this.registerCommand("cratepreview", new CrateCommand(this));
      this.registerCommand("key", new KeyCommand(this));
   }

   private void registerCommand(String name, CommandExecutor executor) {
      PluginCommand command = this.plugin.getCommand(name);
      if (command != null) {
         command.setExecutor(executor);
         if (executor instanceof TabCompleter tabCompleter) {
            command.setTabCompleter(tabCompleter);
         }
      }
   }

   @Override
   public void disable() {
      if (rewardSigns != null) {
         rewardSigns.shutdown();
         HandlerList.unregisterAll(rewardSigns);
      }
      if (this.interactListener != null) {
         HandlerList.unregisterAll(this.interactListener);
      }

      if (this.abilities != null) {
         this.abilities.shutdown();
         HandlerList.unregisterAll(this.abilities);
      }

      if (this.keyStorage != null) {
         this.keyStorage.shutdown();
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.configFile.reload();
      this.messagesFile.reload();
      this.enable();
   }

   public CrateConfig getConfig() {
      return this.config;
   }

   public CrateMessages getMessages() {
      return this.messages;
   }

   public CrateRegistry getRegistry() {
      return this.registry;
   }

   public KeyRegistry getKeyRegistry() {
      return this.keyRegistry;
   }

   public KeyStorage getKeyStorage() {
      return this.keyStorage;
   }

   public CratePreviewGui getPreviewGui() {
      return this.previewGui;
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public static String locationKey(Block block) {
      return block.getWorld().getName() + "," + block.getX() + "," + block.getY() + "," + block.getZ();
   }

   public boolean tryOpenCooldown(Player player) {
      return this.tryCooldown(this.openCooldown, player.getUniqueId(), this.config.getOpenCooldownMs());
   }

   public boolean tryPreviewCooldown(Player player) {
      return this.tryCooldown(this.previewCooldown, player.getUniqueId(), this.config.getPreviewCooldownMs());
   }

   private boolean tryCooldown(Map<UUID, Long> map, UUID uuid, long cooldownMs) {
      long now = System.currentTimeMillis();
      Long last = map.get(uuid);
      if (last != null && now - last < cooldownMs) {
         return false;
      } else {
         map.put(uuid, now);
         return true;
      }
   }

   public void giveKeys(OfflinePlayer target, String key, int amount) {
      if (this.keyRegistry.isPhysical(key)) {
         Player player = target.getPlayer();
         if (player == null) {
            return;
         }

         for (int i = 0; i < amount; i++) {
            ItemStack item = PhysicalKeyItem.build(this.plugin, this.keyRegistry, key);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack[]{item});

            for (ItemStack drop : leftover.values()) {
               DarkGuards.drop(player.getWorld(), player.getLocation(), drop);
            }
         }
      } else {
         this.keyStorage.addBalance(target.getUniqueId(), key, amount);
      }
   }

   public void refundKey(Player player, String key) {
      this.giveKeys(player, key, 1);
   }

   public int getKeyCount(Player player, String key) {
      if (this.keyRegistry.isPhysical(key)) {
         int count = 0;

         for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && key.equalsIgnoreCase(PhysicalKeyItem.readKeyName(this.plugin, item))) {
               count += item.getAmount();
            }
         }

         return count;
      } else {
         return this.keyStorage.getBalance(player.getUniqueId(), key);
      }
   }

   public boolean consumeKey(Player player, String key) {
      if (this.keyRegistry.isPhysical(key)) {
         for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && key.equalsIgnoreCase(PhysicalKeyItem.readKeyName(this.plugin, item))) {
               item.setAmount(item.getAmount() - 1);
               return true;
            }
         }

         return false;
      } else {
         return this.keyStorage.consume(player.getUniqueId(), key);
      }
   }

   public ItemStack rollAndGive(Player player, CrateDefinition crate) {
      List<String> rewards = crate.getRewards();
      if (rewards.isEmpty()) {
         return null;
      } else {
         String encoded = rewards.get((int)(Math.random() * rewards.size()));
         if (crate.isWeighted()) {
            double total = 0.0;
            for (String r : rewards) {
               total += crate.getChance(r);
            }
            if (!Double.isFinite(total) || total <= 0.0) return null;
            double roll = Math.random() * total;
            for (String r : rewards) {
               roll -= crate.getChance(r);
               if (crate.getChance(r) > 0.0 && roll < 0.0) {
                  encoded = r;
                  break;
               }
            }
         }
         ItemStack item;
         try {
            item = ItemSerializer.deserialize(encoded);
            if (item == null || item.getType().isAir() || item.getAmount() < 1 || item.getAmount() > item.getMaxStackSize()) return null;
         } catch (RuntimeException invalid) {
            getPlugin().getLogger().log(java.util.logging.Level.WARNING, "Invalid reward in " + crate.getName(), invalid);
            return null;
         }
         if (player.getInventory().firstEmpty() == -1) {
            DarkGuards.drop(player.getWorld(), player.getLocation(), item);
         } else {
            player.getInventory().addItem(new ItemStack[]{item});
         }

         this.announceWin(player, crate, encoded, item);
         return item;
      }
   }

   /**
    * Tells the whole server when someone wins a special reward. Set in crates/config.yml:
    * Announce.enabled, Announce.crates (default: dark), Announce.rarities (default: epic, legendary),
    * Announce.message, and optionally Announce.messages.<crate> for one crate's own wording.
    */
   public void announceWin(Player player, CrateDefinition crate, String encoded, ItemStack item) {
      org.bukkit.configuration.file.YamlConfiguration yaml = this.config.yaml();
      if (!yaml.getBoolean("Announce.enabled", true)) {
         return;
      }
      List<String> crates = yaml.isList("Announce.crates") ? yaml.getStringList("Announce.crates") : List.of("dark");
      List<String> rarities = yaml.isList("Announce.rarities") ? yaml.getStringList("Announce.rarities") : List.of("epic", "legendary");
      String rarity = crate.getRarityKey(encoded);
      if (crates.stream().noneMatch(crate.getName()::equalsIgnoreCase) || rarities.stream().noneMatch(rarity::equalsIgnoreCase)) {
         return;
      }
      String itemName;
      org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
      if (meta != null && meta.hasDisplayName()) {
         itemName = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(meta.displayName());
      } else {
         String raw = item.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
         StringBuilder sb = new StringBuilder();
         for (String w : raw.split(" ")) {
            if (!w.isEmpty()) {
               sb.append(sb.length() == 0 ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
         }
         itemName = "&f" + sb;
      }
      if (item.getAmount() > 1) {
         itemName = "&f" + item.getAmount() + "x " + itemName;
      }
      String template = yaml.getString("Announce.messages." + crate.getName().toLowerCase(java.util.Locale.ROOT),
         yaml.getString("Announce.message", "&#FB0606&lDARK CRATE &8▶ &#FB0606%player% &fjust won %item% &8(%rarity%&8)&f!"));
      if (template.equals("&#FB0606&lDARK CRATE &8▶ &#FB0606%player% &fjust won %item% &8(%rarity%&8)&f!")) {
         template = "&6✦ &e&lSPECIAL REWARD &6✦\n&f%player% &7opened the &6%crate% &7crate\n&7Won &f%item% &8• &r%rarity%";
      }
      String message = me.better.darkcore.util.ColorUtil.color(template
         .replace("%player%", player.getName())
         .replace("%crate%", crate.getName())
         .replace("%rarity%", crate.getRarityName(encoded))
         .replace("%item%", itemName));
      for (String line : message.split("\\n")) {
         int width = org.bukkit.ChatColor.stripColor(line).length();
         org.bukkit.Bukkit.broadcastMessage(message.contains("\n") ? " ".repeat(Math.max(0, 38 - width * 3 / 4)) + line : line);
      }
   }
}
