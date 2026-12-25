package me.better.darkcore.shop.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class ShopCategory {
   private final String id;
   private final String title;
   private final int size;
   private final String permission;
   private final int[] itemSlots;
   private final Map<String, ShopItem> items = new LinkedHashMap<>();

   public ShopCategory(String id, String title, int size, String permission, int[] itemSlots) {
      this.id = id;
      this.title = title;
      this.size = size;
      this.permission = permission;
      this.itemSlots = itemSlots;
   }

   public String getId() {
      return this.id;
   }

   public String getTitle() {
      return this.title;
   }

   public int getSize() {
      return this.size;
   }

   public String getPermission() {
      return this.permission;
   }

   public boolean hasPermission() {
      return this.permission != null && !this.permission.isBlank();
   }

   public int[] getItemSlots() {
      return this.itemSlots;
   }

   public Map<String, ShopItem> getItems() {
      return this.items;
   }
}
