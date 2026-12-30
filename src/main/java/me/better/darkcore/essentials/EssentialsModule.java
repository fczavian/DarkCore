package me.better.darkcore.essentials;

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.better.darkcore.util.FoliaTasks;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import me.better.darkcore.essentials.command.AdminCommand;
import me.better.darkcore.essentials.command.AnnouncementCommand;
import me.better.darkcore.essentials.command.BaltopCommand;
import me.better.darkcore.essentials.command.ItemCommand;
import me.better.darkcore.essentials.command.ModerationCommand;
import me.better.darkcore.essentials.command.PublicCommand;
import me.better.darkcore.essentials.command.RestCommand;
import me.better.darkcore.essentials.command.OnlineCommand;
import me.better.darkcore.essentials.command.RankWorkstationCommand;
import me.better.darkcore.essentials.command.ResetStatsCommand;
import me.better.darkcore.essentials.command.TeleportCommand;
import me.better.darkcore.essentials.command.TpaCommand;
import me.better.darkcore.essentials.command.TrashCommand;
import me.better.darkcore.essentials.command.UtilityCommand;
import me.better.darkcore.essentials.command.WorldsCommand;
import me.better.darkcore.essentials.gui.BaltopGui;
import me.better.darkcore.essentials.gui.TpaMenuGui;
import me.better.darkcore.essentials.listener.BaltopGuiListener;
import me.better.darkcore.essentials.listener.CommandSpamListener;
import me.better.darkcore.essentials.listener.EssentialsPlayerListener;
import me.better.darkcore.essentials.listener.FoliaSpawnRepair;
import me.better.darkcore.essentials.listener.GodListener;
import me.better.darkcore.essentials.listener.TpaGuiListener;
import me.better.darkcore.essentials.service.ItemCustomEffectService;
import me.better.darkcore.essentials.service.JailService;
import me.better.darkcore.essentials.command.JailCommand;
import me.better.darkcore.essentials.service.ModerationService;
import me.better.darkcore.essentials.service.TeleportService;
import me.better.darkcore.essentials.storage.LocationStorage;
import me.better.darkcore.essentials.storage.PlayerDataStorage;
import me.better.darkcore.essentials.storage.PunishmentStorage;
import me.better.darkcore.module.HuntModule;
import me.better.darkcore.util.ConfigPaths;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.GameMode;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public class EssentialsModule implements HuntModule {
   private final JavaPlugin plugin;
   private ModuleConfig configFile;
   private ModuleConfig messagesFile;
   private EssentialsConfig config;
   private EssentialsMessages messages;
   private PunishmentStorage punishmentStorage;
   private LocationStorage locationStorage;
   private PlayerDataStorage dataStorage;
   private ModerationService moderationService;
   private TeleportService teleportService;
   private ItemCustomEffectService itemCustomEffectService;
   private TpaMenuGui tpaMenuGui;
   private BaltopGui baltopGui;
   private EssentialsPlayerListener playerListener;
   private CommandSpamListener commandSpamListener;
   private TpaGuiListener tpaGuiListener;
   private GodListener godListener;
   private BaltopGuiListener baltopGuiListener;
   private NickFeature nickFeature;
   private TrashCommand trashCommand;
   private RestCommand restCommand;
   private JailService jailService;
   private final Set<UUID> godPlayers = new HashSet<>();
   private final Set<UUID> vanishedPlayers = ConcurrentHashMap.newKeySet();
   private final Map<UUID, Boolean> flightBeforeVanish = Collections.synchronizedMap(new HashMap<>());

   public EssentialsModule(JavaPlugin var1) {
      this.plugin = var1;
   }

   public boolean isJailed(java.util.UUID id) {
      return this.jailService == null || this.jailService.isJailed(id);
   }

   @Override
   public String getName() {
      return "essentials";
   }

   @Override
   public void enable() {
      this.configFile = new ModuleConfig(this.plugin, "essentials/config.yml");
      this.messagesFile = new ModuleConfig(this.plugin, "essentials/messages.yml");
      if (WorldLoader.upgradeSpawnPvp(this.configFile.yaml().getConfigurationSection("spawn-world"))) this.configFile.save();
      this.config = new EssentialsConfig(this.configFile);
      this.messages = new EssentialsMessages(this.messagesFile);
      WorldLoader.loadAll(this.plugin);
      this.ensureResource("essentials/menus/tpa.yml");
      this.ensureResource("essentials/menus/tpahere.yml");
      this.ensureResource("essentials/menus/tpaccept.yml");
      this.ensureResource("essentials/menus/baltop.yml");
      this.punishmentStorage = new PunishmentStorage(this.plugin);
      this.punishmentStorage.connect();
      this.locationStorage = new LocationStorage(this.plugin);
      this.locationStorage.load();
      this.dataStorage = new PlayerDataStorage(this.plugin);
      this.dataStorage.load();
      this.moderationService = new ModerationService(this);
      this.teleportService = new TeleportService(this);
      this.itemCustomEffectService = new ItemCustomEffectService(this);
      this.itemCustomEffectService.start();
      this.tpaMenuGui = new TpaMenuGui(this);
      this.baltopGui = new BaltopGui(this);
      this.playerListener = new EssentialsPlayerListener(this);
      this.commandSpamListener = new CommandSpamListener(this);
      this.tpaGuiListener = new TpaGuiListener(this);
      this.godListener = new GodListener(this);
      this.baltopGuiListener = new BaltopGuiListener(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.playerListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.commandSpamListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.tpaGuiListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.godListener, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.baltopGuiListener, this.plugin);
      this.nickFeature = new NickFeature(this, this.plugin);
      this.trashCommand = new TrashCommand(this);
      this.plugin.getServer().getPluginManager().registerEvents(this.nickFeature, this.plugin);
      this.plugin.getServer().getPluginManager().registerEvents(this.trashCommand, this.plugin);
      this.nickFeature.applyAll();
      this.jailService = new JailService(this);
      this.jailService.start();
      this.registerCommands();
      FoliaSpawnRepair.install(this);
   }

   private void ensureResource(String var1) {
      File var2 = new File(this.plugin.getDataFolder(), ConfigPaths.map(var1));
      if (!var2.exists()) {
         this.plugin.saveResource(ConfigPaths.map(var1), false);
      }
   }

   private void registerCommands() {
      this.restCommand = new RestCommand(this);
      this.plugin.getServer().getPluginManager().registerEvents(restCommand, plugin);
      this.setExecutor("sit", restCommand);
      this.setExecutor("lay", restCommand);
      PublicCommand utilities = new PublicCommand(this);
      for (String name : new String[]{"top", "ping", "coords", "compass", "biome", "playtime"}) {
         this.setExecutor(name, utilities);
      }
      TpaCommand var1 = new TpaCommand(this);
      this.setExecutor("tpa", var1);
      this.setExecutor("tpahere", var1);
      this.setExecutor("tpaccept", var1);
      this.setExecutor("tpdeny", var1);
      this.setExecutor("tptoggle", var1);
      TeleportCommand var2 = new TeleportCommand(this);
      this.setExecutor("tp", var2);
      this.setExecutor("tphere", var2);
      this.setExecutor("tpall", var2);
      this.setExecutor("back", var2);
      this.setExecutor("spawn", var2);
      this.setExecutor("setspawn", var2);
      this.setExecutor("otp", var2);
      this.setExecutor("warp", var2);
      this.setExecutor("setwarp", var2);
      this.setExecutor("delwarp", var2);
      this.setExecutor("world", var2);
      this.setExecutor("worlds", new WorldsCommand(this));
      ModerationCommand var3 = new ModerationCommand(this);
      this.setExecutor("ban", var3);
      this.setExecutor("tempban", var3);
      this.setExecutor("unban", var3);
      this.setExecutor("banip", var3);
      this.setExecutor("unbanip", var3);
      this.setExecutor("banlist", var3);
      this.setExecutor("checkban", var3);
      this.setExecutor("mute", var3);
      this.setExecutor("tempmute", var3);
      this.setExecutor("unmute", var3);
      this.setExecutor("mutelist", var3);
      this.setExecutor("checkmute", var3);
      this.setExecutor("warn", var3);
      this.setExecutor("unwarn", var3);
      this.setExecutor("warnlist", var3);
      this.setExecutor("checkwarn", var3);
      this.setExecutor("kick", var3);
      this.setExecutor("kickall", var3);
      this.setExecutor("alts", var3);
      UtilityCommand var4 = new UtilityCommand(this);
      this.setExecutor("hat", var4);
      this.setExecutor("enderchest", var4);
      this.setExecutor("feed", var4);
      this.setExecutor("heal", var4);
      this.setExecutor("clearinventory", var4);
      this.setExecutor("clear", var4);
      this.setExecutor("whois", var4);
      this.setExecutor("repair", var4);
      this.setExecutor("repairall", var4);
      this.setExecutor("gamemode", var4);
      this.setExecutor("gmc", var4);
      this.setExecutor("gms", var4);
      this.setExecutor("gmsp", var4);
      this.setExecutor("god", var4);
      this.setExecutor("fly", var4);
      this.setExecutor("flyspeed", var4);
      this.setExecutor("vanish", var4);
      AdminCommand var5 = new AdminCommand(this);
      this.setExecutor("whitelist", var5);
      this.setExecutor("essentialsreload", var5);
      this.setExecutor("essentialsversion", var5);
      this.setExecutor("item", new ItemCommand(this));
      this.setExecutor("baltop", new BaltopCommand(this));
      this.setExecutor("online", new OnlineCommand(this));
      ResetStatsCommand var6 = new ResetStatsCommand(this);
      this.setExecutor("resetstats", var6);
      this.setExecutor("announcement", new AnnouncementCommand(this));
      this.setExecutor("trash", this.trashCommand);
      this.setExecutor("nick", this.nickFeature);
      this.setExecutor("craft", new RankWorkstationCommand());
      this.setExecutor("recipe", new RankWorkstationCommand());
      this.setExecutor("smithingtable", new RankWorkstationCommand());
      this.setExecutor("anvil", new RankWorkstationCommand());
      this.setExecutor("stonecutter", new RankWorkstationCommand());
      JailCommand jailCommand = new JailCommand(this, this.jailService);
      this.setExecutor("jail", jailCommand);
      this.setExecutor("unjail", jailCommand);
      this.setExecutor("setjail", jailCommand);
      this.setExecutor("deljail", jailCommand);
      this.setExecutor("jaillist", jailCommand);
   }

   private void setExecutor(String var1, CommandExecutor var2) {
      PluginCommand var3 = this.plugin.getCommand(var1);
      if (var3 == null) {
         this.plugin.getLogger().warning("Essentials command '" + var1 + "' is missing from plugin.yml!");
      } else {
         var3.setExecutor(var2);
         if (var2 instanceof TabCompleter var4) {
            var3.setTabCompleter(var4);
         }
      }
   }

   @Override
   public void disable() {
      if (restCommand != null) {
         HandlerList.unregisterAll(restCommand);
         restCommand.shutdown();
      }
      FoliaSpawnRepair.uninstall(this);
      if (this.playerListener != null) {
         HandlerList.unregisterAll(this.playerListener);
      }

      if (this.commandSpamListener != null) {
         HandlerList.unregisterAll(this.commandSpamListener);
      }

      if (this.tpaGuiListener != null) {
         HandlerList.unregisterAll(this.tpaGuiListener);
      }

      if (this.godListener != null) {
         HandlerList.unregisterAll(this.godListener);
      }

      if (this.baltopGuiListener != null) {
         HandlerList.unregisterAll(this.baltopGuiListener);
      }

      if (this.nickFeature != null) {
         HandlerList.unregisterAll(this.nickFeature);
         this.nickFeature.shutdown();
      }

      if (this.trashCommand != null) {
         HandlerList.unregisterAll(this.trashCommand);
      }

      if (this.jailService != null) {
         this.jailService.stop();
      }

      if (this.punishmentStorage != null) {
         this.punishmentStorage.disconnect();
      }

      if (this.itemCustomEffectService != null) {
         this.itemCustomEffectService.stop();
      }

      this.godPlayers.clear();
      if (this.dataStorage != null) {
         this.dataStorage.shutdown();
      }

      if (this.locationStorage != null) {
         this.locationStorage.shutdown();
      }
   }

   @Override
   public void reload() {
      this.disable();
      this.enable();
   }

   public JavaPlugin getPlugin() {
      return this.plugin;
   }

   public ModuleConfig getConfigFile() {
      return this.configFile;
   }

   public EssentialsConfig getConfig() {
      return this.config;
   }

   public EssentialsMessages getMessages() {
      return this.messages;
   }

   public PunishmentStorage getPunishmentStorage() {
      return this.punishmentStorage;
   }

   public LocationStorage getLocationStorage() {
      return this.locationStorage;
   }

   public PlayerDataStorage getDataStorage() {
      return this.dataStorage;
   }

   public ModerationService getModerationService() {
      return this.moderationService;
   }

   public ItemCustomEffectService getItemCustomEffectService() {
      return this.itemCustomEffectService;
   }

   public TeleportService getTeleportService() {
      return this.teleportService;
   }

   public TpaMenuGui getTpaMenuGui() {
      return this.tpaMenuGui;
   }

   public BaltopGui getBaltopGui() {
      return this.baltopGui;
   }

   public boolean isGod(UUID var1) {
      return this.godPlayers.contains(var1);
   }

   public void setGod(UUID var1, boolean var2) {
      if (var2) {
         this.godPlayers.add(var1);
      } else {
         this.godPlayers.remove(var1);
      }
   }

   public boolean isVanished(UUID var1) {
      return this.vanishedPlayers.contains(var1);
   }

   public Set<UUID> getVanishedPlayers() {
      return Collections.unmodifiableSet(this.vanishedPlayers);
   }

   public void setVanished(Player var1, boolean var2) {
      if (var2 && restCommand != null) restCommand.stand(var1);
      if (var2) {
         if (this.vanishedPlayers.add(var1.getUniqueId())) {
            this.flightBeforeVanish.put(var1.getUniqueId(), var1.getAllowFlight());
         }
      } else {
         this.vanishedPlayers.remove(var1.getUniqueId());
      }

      this.updateViewers(var1);

      if (var2) {
         this.applyVanishEffects(var1);
      } else {
         this.removeVanishEffects(var1);
      }
   }

   public void applyVanishEffects(Player var1) {
      var1.setAllowFlight(true);
      if (!var1.isOnGround()) {
         var1.setFlying(true);
      }
   }

   private void removeVanishEffects(Player var1) {
      boolean var2 = this.flightBeforeVanish.getOrDefault(var1.getUniqueId(), false);
      this.flightBeforeVanish.remove(var1.getUniqueId());
      GameMode var3 = var1.getGameMode();
      if (!var2 && var3 != GameMode.CREATIVE && var3 != GameMode.SPECTATOR) {
         var1.setFlying(false);
         var1.setAllowFlight(false);
      }
   }

   public void reapplyVanish(Player var1) {
      if (this.isVanished(var1.getUniqueId())) {
         this.updateViewers(var1);
         this.applyVanishEffects(var1);
      }
   }

   public boolean canView(CommandSender viewer, Player target) {
      return !isVanished(target.getUniqueId()) || !(viewer instanceof Player player)
         || player.getUniqueId().equals(target.getUniqueId()) || player.isOp()
         || player.hasPermission("darkcore.essentials.vanish.see");
   }

   public Player visiblePlayer(CommandSender viewer, String name) {
      Player target = Bukkit.getPlayerExact(name);
      return target != null && canView(viewer, target) ? target : null;
   }

   private void updateViewers(Player target) {
      for (Player viewer : Bukkit.getOnlinePlayers()) {
         if (viewer == target) continue;
         if (Bukkit.isOwnedByCurrentRegion(viewer)) updateVisibility(viewer, target);
         else FoliaTasks.entity(plugin, viewer, () -> updateVisibility(viewer, target));
      }
   }

   private void updateVisibility(Player viewer, Player target) {
      if (!target.isOnline()) return;
      if (canView(viewer, target)) viewer.showPlayer(plugin, target);
      else viewer.hidePlayer(plugin, target);
   }

   public void hideVanishedFrom(Player viewer) {
      for (UUID id : vanishedPlayers) {
         Player target = Bukkit.getPlayer(id);
         if (target != null && target != viewer) updateVisibility(viewer, target);
      }
   }
}
