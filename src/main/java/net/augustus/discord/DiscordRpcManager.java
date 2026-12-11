package net.augustus.discord;

import com.google.gson.JsonObject;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.augustus.Augustus;
import net.arikia.dev.drpc.DiscordEventHandlers;
import net.arikia.dev.drpc.DiscordRPC;
import net.arikia.dev.drpc.DiscordUser;
import net.arikia.dev.drpc.DiscordEventHandlers.Builder;
import net.augustus.utils.TimeHelper;

public class DiscordRpcManager {
   public static final String DEFAULT_APPLICATION_ID = "1576365783783571547";
   public static final String LARGE_IMAGE_KEY = "augustusredesing";
   public static final String LARGE_IMAGE_TEXT = "Redesing by Dream Visuals";
   /**
    * Animated Rich Presence art. Discord cannot play a video, but it does animate
    * <em>external URL</em> assets (GIF / animated WebP / AVIF), so we point the
    * large image at a hosted loop of the AugustusRedesing logo. Override it at
    * runtime by writing a URL into augustus/discord_art_url.txt (resolved relative
    * to the client's working folder).
    */
   public static final String DEFAULT_LARGE_IMAGE_URL =
         "https://raw.githubusercontent.com/HitsConfigs-3/Augustus-Redesing/main/discord/augustus_rdc_v3.gif";
   public static final String DEFAULT_DETAILS = "Dream Visuals";
   public static final String DEFAULT_STATE = "In discord.gg/hitsconfigs";
   public static final String REPO_BUTTON_LABEL = "Augustus Redesing";
   public static final String REPO_BUTTON_URL = "https://github.com/HitsConfigs-3/Augustus-Redesing";

   private boolean started;
   private boolean connected;
   private boolean usingIpc;
   public static String discordUserTag = "";
   private final TimeHelper timeHelper = new TimeHelper();
   private final DiscordIpcClient ipcClient = new DiscordIpcClient();
   private Thread callbackThread;
   private long startTimestamp;
   private String pendingDetails = DEFAULT_DETAILS;
   private String pendingState = DEFAULT_STATE;
   private String largeImageCache;

   /** Large image value sent to Discord: an external URL (animated) or an asset key. */
   private String resolveLargeImage() {
      if (this.largeImageCache != null) {
         return this.largeImageCache;
      }
      String value = null;
      try {
         File file = new File(Augustus.getInstance().getName().toLowerCase(), "discord_art_url.txt");
         if (file.isFile()) {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (!content.isEmpty()) {
               value = content;
            }
         }
      } catch (Throwable ignored) {
      }
      if (value == null) {
         value = DEFAULT_LARGE_IMAGE_URL;
      }
      this.largeImageCache = value;
      return value;
   }

   private void onReady(DiscordUser discordUser) {
      this.connected = true;
      if (discordUser != null) {
         discordUserTag = discordUser.userId + "###" + discordUser.username;
      }
      this.updatePresence(this.pendingDetails, this.pendingState);
   }

   public DiscordRpcManager() {
      this.connected = false;
      this.startTimestamp = System.currentTimeMillis() / 1000L;
      this.started = false;
      this.callbackThread = null;
   }

   public static boolean setConnected(DiscordRpcManager discordRpcManager, boolean flag) {
      return discordRpcManager.connected = flag;
   }

   public void shutdown() {
      this.started = false;
      if (this.callbackThread != null) {
         this.callbackThread.interrupt();
         this.callbackThread = null;
      }
      if (this.usingIpc) {
         this.usingIpc = false;
         this.connected = false;
         this.ipcClient.close();
         return;
      }
      if (this.connected) {
         this.connected = false;
         DiscordRPC.discordShutdown();
      }
   }

   public static TimeHelper getConnectTimer(DiscordRpcManager discordRpcManager) {
      return discordRpcManager.timeHelper;
   }

   private static String resolveApplicationId() {
      String prop = System.getProperty("augustus.discordAppId");
      if (prop != null && !prop.trim().isEmpty()) {
         return prop.trim();
      }
      try {
         File file = new File(Augustus.getInstance().getName().toLowerCase(), "discord_rpc_id.txt");
         if (file.isFile()) {
            String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (!content.isEmpty()) {
               return content;
            }
         }
      } catch (Throwable ignored) {
      }
      return DEFAULT_APPLICATION_ID;
   }

   public void start() {
      if (Augustus.getInstance().getModuleManager() != null
            && Augustus.getInstance().getModuleManager().noDiscordRPC != null
            && Augustus.getInstance().getModuleManager().noDiscordRPC.isToggled()) {
         return;
      }
      this.started = true;
      if (!this.connected) {
         if (this.callbackThread != null) {
            this.callbackThread.interrupt();
         }

         this.startTimestamp = System.currentTimeMillis() / 1000L;
         this.timeHelper.reset();
         String appId = resolveApplicationId();

         JsonObject readyJson = this.ipcClient.connect(appId);
         if (readyJson != null) {
            this.usingIpc = true;
            this.connected = true;
            String tag = DiscordIpcClient.extractUserTag(readyJson);
            if (!tag.isEmpty()) {
               discordUserTag = tag;
            }
            this.updatePresence(this.pendingDetails, this.pendingState);
            this.callbackThread = new DiscordRpcCallbackThread(this, "Discord RPC Callback", null);
            this.callbackThread.start();
            return;
         }

         this.usingIpc = false;
         if (!DiscordRPC.isAvailable()) {
            return;
         }
         try {
            DiscordEventHandlers handlers = new Builder()
                  .setReadyEventHandler(this::onReady)
                  .setErroredEventHandler((code, msg) -> {
                     System.err.println("[DiscordRPC] Error (" + code + "): " + msg);
                     this.connected = false;
                  })
                  .setDisconnectedEventHandler((code, msg) -> {
                     System.err.println("[DiscordRPC] Disconnected (" + code + "): " + msg);
                     this.connected = false;
                  })
                  .build();
            DiscordRPC.discordInitialize(appId, handlers, true);
            if (!DiscordRPC.isAvailable()) {
               return;
            }
            this.callbackThread = new DiscordRpcCallbackThread(this, "Discord RPC Callback", handlers);
            this.callbackThread.start();
         } catch (Throwable t) {
            this.connected = false;
         }
      }
   }

   public void updatePresence(String details, String state) {
      this.pendingDetails = (details != null && !details.trim().isEmpty()) ? details : DEFAULT_DETAILS;
      this.pendingState = (state != null && !state.trim().isEmpty()) ? state : DEFAULT_STATE;
      if (Augustus.getInstance().getModuleManager() == null) {
         return;
      }
      if (Augustus.getInstance().getModuleManager().noDiscordRPC.isToggled() || !this.connected) {
         return;
      }
      if (this.usingIpc) {
         if (!this.ipcClient.isConnected()) {
            this.connected = false;
            return;
         }
         this.ipcClient.sendPresence(
               this.pendingDetails,
               this.pendingState,
               this.startTimestamp,
               this.resolveLargeImage(),
               LARGE_IMAGE_TEXT,
               REPO_BUTTON_LABEL,
               REPO_BUTTON_URL);
         return;
      }
      net.arikia.dev.drpc.DiscordRichPresence.Builder builder = new net.arikia.dev.drpc.DiscordRichPresence.Builder(
            this.pendingState);
      builder.setBigImage(this.resolveLargeImage(), LARGE_IMAGE_TEXT);
      builder.setDetails(this.pendingDetails);
      builder.setStartTimestamps(this.startTimestamp);
      DiscordRPC.discordUpdatePresence(builder.build());
   }

   public boolean isUsingIpc() {
      return this.usingIpc;
   }

   public void pollIpc() {
      if (this.usingIpc) {
         this.ipcClient.poll();
         if (!this.ipcClient.isConnected()) {
            this.connected = false;
         }
      }
   }

   public void refreshPresence() {
      if (this.connected) {
         this.updatePresence(this.pendingDetails, this.pendingState);
      }
   }

   public static boolean isConnected(DiscordRpcManager discordRpcManager) {
      return discordRpcManager.connected;
   }
}
