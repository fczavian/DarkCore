package me.better.darkcore.module;

public interface HuntModule {
   String getName();

   void enable();

   default void reload() {
      this.disable();
      this.enable();
   }

   void disable();
}
