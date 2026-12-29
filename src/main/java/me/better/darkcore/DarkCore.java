package me.better.darkcore;

import me.better.darkcore.afkzone.AfkZoneModule;
import me.better.darkcore.autofarm.AutoFarmModule;
import me.better.darkcore.auction.AuctionModule;
import me.better.darkcore.chatgames.ChatGamesModule;
import me.better.darkcore.chats.ChatsModule;
import me.better.darkcore.clearlag.ClearLagModule;
import me.better.darkcore.coinflip.CoinflipModule;
import me.better.darkcore.commands.DarkMCCommand;
import me.better.darkcore.cosmetics.chatcolor.ChatColorModule;
import me.better.darkcore.cosmetics.tag.TagModule;
import me.better.darkcore.crates.CrateModule;
import me.better.darkcore.drills.DrillModule;
import me.better.darkcore.economy.EconomyModule;
import me.better.darkcore.essentials.EssentialsModule;
import me.better.darkcore.gems.GemsModule;
import me.better.darkcore.homes.HomeModule;
import me.better.darkcore.hooks.DarkMCPlaceholderExpansion;
import me.better.darkcore.killmessages.KillMessagesModule;
import me.better.darkcore.killstreak.KillStreakModule;
import me.better.darkcore.kits.KitModule;
import me.better.darkcore.leaderboard.LeaderboardModule;
import me.better.darkcore.module.ModuleManager;
import me.better.darkcore.protection.ProtectionModule;
import me.better.darkcore.rtp.RtpModule;
import me.better.darkcore.shop.ShopModule;
import me.better.darkcore.socials.SocialsModule;
import me.better.darkcore.spawner.SpawnerModule;
import me.better.darkcore.trade.TradeModule;
import me.better.darkcore.util.GuiDragGuard;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class DarkCore extends JavaPlugin {
   private static DarkCore instance;
   private ModuleManager moduleManager;

   @Override
   public void onEnable() {
      instance = this;
      this.saveDefaultConfig();
      me.better.darkcore.util.ActionMenu.register(this);
      me.better.darkcore.essentials.command.ItemMenu.register(this);
      new me.better.darkcore.essentials.command.SpectateCommand(this);
      this.moduleManager = new ModuleManager();

      // Core services other modules depend on
      this.moduleManager.register(new EconomyModule(this));
      this.moduleManager.register(new LeaderboardModule(this));
      this.moduleManager.register(new ProtectionModule(this));

      // Cosmetics & chat
      this.moduleManager.register(new ChatColorModule(this));
      this.moduleManager.register(new TagModule(this));
      this.moduleManager.register(new ChatsModule(this));
      this.moduleManager.register(new SocialsModule(this));
      this.moduleManager.register(new ChatGamesModule(this));

      // Economy
      this.moduleManager.register(new AuctionModule(this));
      this.moduleManager.register(new TradeModule(this));
      this.moduleManager.register(new ShopModule(this));
      this.moduleManager.register(new KitModule(this));
      this.moduleManager.register(new CrateModule(this));
      this.moduleManager.register(new CoinflipModule(this));

      // Player systems
      this.moduleManager.register(new EssentialsModule(this));
      this.moduleManager.register(new me.better.darkcore.duel.DuelModule(this));
      this.moduleManager.register(new me.better.darkcore.invrestore.InventoryRestoreModule(this));
      this.moduleManager.register(new HomeModule(this));
      this.moduleManager.register(new RtpModule(this));
      this.moduleManager.register(new SpawnerModule(this));
      this.moduleManager.register(new DrillModule(this));
      this.moduleManager.register(new AfkZoneModule(this));
      this.moduleManager.register(new AutoFarmModule(this));
      this.moduleManager.register(new ClearLagModule(this));

      // Keep PvP rewards and abilities independent of combat tagging and logout penalties.
      this.moduleManager.register(new GemsModule(this));
      this.moduleManager.register(new KillStreakModule(this));
      this.moduleManager.register(new KillMessagesModule(this));

      this.getServer().getPluginManager().registerEvents(new GuiDragGuard(), this);

      DarkMCCommand command = new DarkMCCommand(this);
      this.getCommand("darkcore").setExecutor(command);
      this.getCommand("darkcore").setTabCompleter(command);

      if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
         new DarkMCPlaceholderExpansion(this).register();
      }

      this.getLogger().info("DarkCore has been enabled.");
   }

   @Override
   public void onDisable() {
      me.better.darkcore.essentials.command.ItemMenu.stop();
      if (this.moduleManager != null) {
         this.moduleManager.disableAll();
      }
      this.getLogger().info("DarkCore has been disabled.");
   }

   /** Lets other plugins (e.g. Multiverse: generator 'DarkCore') create void worlds. */
   @Override
   public org.bukkit.generator.ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
      return new me.better.darkcore.essentials.WorldLoader.VoidGenerator();
   }

   public static DarkCore getInstance() {
      return instance;
   }

   public ModuleManager getModuleManager() {
      return this.moduleManager;
   }
}
