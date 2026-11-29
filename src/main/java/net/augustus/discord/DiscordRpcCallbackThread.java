package net.augustus.discord;

import net.arikia.dev.drpc.DiscordEventHandlers;
import net.arikia.dev.drpc.DiscordRPC;
import net.augustus.utils.TimeHelper;

public class DiscordRpcCallbackThread extends Thread {
   public final DiscordRpcManager discordRpcManager;
   public final DiscordEventHandlers handlers;

   public DiscordRpcCallbackThread(DiscordRpcManager discordRpcManager2, String str, DiscordEventHandlers discordEventHandlers) {
      super(str);
      this.discordRpcManager = discordRpcManager2;
      this.handlers = discordEventHandlers;
      this.setDaemon(true);
   }

   @Override
   public void finalize() {
      DiscordRpcManager.setConnected(this.discordRpcManager, false);
      if (!this.discordRpcManager.isUsingIpc()) {
         DiscordRPC.discordShutdown();
      }
   }

   @Override
   public void run() {
      long lastRefreshMs = System.currentTimeMillis();
      if (this.discordRpcManager.isUsingIpc()) {
         while (!this.isInterrupted() && DiscordRpcManager.isConnected(this.discordRpcManager)) {
            this.discordRpcManager.pollIpc();
            long now = System.currentTimeMillis();
            if (now - lastRefreshMs >= 15000L) {
               lastRefreshMs = now;
               this.discordRpcManager.refreshPresence();
            }
            try {
               Thread.sleep(100L);
            } catch (InterruptedException e) {
               return;
            }
         }
         return;
      }

      while (!this.isInterrupted() && DiscordRPC.isAvailable()) {
         if (!DiscordRpcManager.isConnected(this.discordRpcManager)) {
            if (DiscordRpcManager.getConnectTimer(this.discordRpcManager).reached(10000L)) {
               return;
            }
         } else {
            long now = System.currentTimeMillis();
            if (now - lastRefreshMs >= 15000L) {
               lastRefreshMs = now;
               this.discordRpcManager.refreshPresence();
            }
         }

         DiscordRPC.discordRunCallbacks();
         DiscordRPC.discordUpdateEventHandlers(this.handlers);

         try {
            Thread.sleep(100L);
         } catch (InterruptedException e) {
            return;
         }
      }
   }

}
