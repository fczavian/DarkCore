package me.better.darkcore.shop;

import java.util.List;
import java.util.Map;
import me.better.darkcore.util.ModuleConfig;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

public class ShopConfig {
   private final ModuleConfig config;

   public ShopConfig(ModuleConfig config) {
      this.config = config;
   }

   public String getFillMaterial() {
      return this.config.yaml().getString("gui.fillItem.material", "GRAY_STAINED_GLASS_PANE");
   }

   public String getFillName() {
      return this.config.yaml().getString("gui.fillItem.name", " ");
   }

   public boolean isBackButtonEnabled() {
      return this.config.yaml().getBoolean("gui.backButton.enabled", true);
   }

   public String getBackButtonMaterial() {
      return this.config.yaml().getString("gui.backButton.material", "BARRIER");
   }

   public String getBackButtonName() {
      return this.config.yaml().getString("gui.backButton.name", "&cBack");
   }

   public List<String> getBackButtonLore() {
      return this.config.yaml().getStringList("gui.backButton.lore");
   }

   public int getBackButtonSlot() {
      return this.config.yaml().getInt("gui.backButton.slot", -1);
   }

   public List<String> getBuyLoreFormat() {
      return this.config.yaml().getStringList("gui.buyLoreFormat");
   }

   public void playSound(Player player, String key) {
      String name = this.config.yaml().getString("gui.sounds." + key, null);
      if (name != null) {
         try {
            player.playSound(player.getLocation(), Sound.valueOf(name.toUpperCase()), 1.0F, 1.0F);
         } catch (IllegalArgumentException var5) {
         }
      }
   }

   public int getConfirmGuiSize() {
      return this.config.yaml().getInt("gui.confirmGui.size", 27);
   }

   public String getConfirmGuiTitle() {
      return this.config.yaml().getString("gui.confirmGui.title", "Buying");
   }

   public String getConfirmFillMaterial() {
      return this.config.yaml().getString("gui.confirmGui.fillItem.material", "BLACK_STAINED_GLASS_PANE");
   }

   public String getConfirmFillName() {
      return this.config.yaml().getString("gui.confirmGui.fillItem.name", " ");
   }

   public int getConfirmItemSlot() {
      return this.config.yaml().getInt("gui.confirmGui.itemSlot", 13);
   }

   public ConfigurationSection getConfirmButtonSection() {
      return this.config.yaml().getConfigurationSection("gui.confirmGui.confirmButton");
   }

   public ConfigurationSection getCancelButtonSection() {
      return this.config.yaml().getConfigurationSection("gui.confirmGui.cancelButton");
   }

   public int getConfirmMaxTotalItems() {
      return Math.max(1, this.config.yaml().getInt("gui.confirmGui.maxTotalItems", 64));
   }

   public List<String> getConfirmQuantityLoreFormat() {
      return this.config.yaml().getStringList("gui.confirmGui.quantityLoreFormat");
   }

   public List<Map<?, ?>> getConfirmDecreaseButtons() {
      return this.config.yaml().getMapList("gui.confirmGui.decreaseButtons");
   }

   public List<Map<?, ?>> getConfirmIncreaseButtons() {
      return this.config.yaml().getMapList("gui.confirmGui.increaseButtons");
   }

   public boolean isSellGuiEnabled() {
      return this.config.yaml().getBoolean("gui.sellGui.enabled", true);
   }

   public int getSellGuiSize() {
      return this.config.yaml().getInt("gui.sellGui.size", 54);
   }

   public String getSellGuiTitle() {
      return this.config.yaml().getString("gui.sellGui.title", "Sell");
   }

   public int getMaxSellPerTransaction() {
      return this.config.yaml().getInt("gui.sellGui.max-sell-per-transaction", 0);
   }

   public double getDefaultSellPrice() {
      return this.config.yaml().getDouble("gui.sellGui.default-sell-price", 1.0);
   }

   public boolean isShulkerUnpackEnabled() {
      return this.config.yaml().getBoolean("gui.sellGui.shulker.unpack-contents", true);
   }

   public boolean isSellShulkerShell() {
      return this.config.yaml().getBoolean("gui.sellGui.shulker.sell-shell", true);
   }

   public double getShulkerShellPrice() {
      return this.config.yaml().getDouble("gui.sellGui.shulker.shell-price", -1.0);
   }

   public void playSellSound(Player player, String key) {
      String name = this.config.yaml().getString("gui.sellGui.sounds." + key, null);
      if (name != null) {
         try {
            player.playSound(player.getLocation(), Sound.valueOf(name.toUpperCase()), 1.0F, 1.0F);
         } catch (IllegalArgumentException var5) {
         }
      }
   }

   public void reload() {
      this.config.reload();
   }
}
