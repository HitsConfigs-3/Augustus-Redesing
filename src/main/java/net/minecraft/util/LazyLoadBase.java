package net.minecraft.util;

public abstract class LazyLoadBase {
   private Object value;
   private boolean isLoaded = false;

   public abstract Object load();

   // Concurrent server status queries must all see the same fully initialized event loop.
   public synchronized Object getValue() {
      if (!this.isLoaded) {
         this.value = this.load();
         this.isLoaded = true;
      }

      return this.value;
   }
}
