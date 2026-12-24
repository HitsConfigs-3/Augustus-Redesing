package net.augustus.discord;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.augustus.Augustus;
import net.arikia.dev.drpc.DiscordEventHandlers;
import net.arikia.dev.drpc.DiscordRPC;
import net.arikia.dev.drpc.DiscordRichPresence;
import net.arikia.dev.drpc.DiscordUser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenAddServer;
import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.Util;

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
   public static String discordUserTag = "";
   private final long startTimestamp = System.currentTimeMillis();
   private boolean running;
   private boolean connected;
   private String presence;
   private long nextDiscordCheck;
   private long shutdownTime;
   private String largeImageCache;
   // The native library keeps raw pointers to these JNA callbacks, so they must stay reachable for the whole session.
   private final DiscordEventHandlers handlers = new DiscordEventHandlers.Builder()
      .setReadyEventHandler(this::onReady)
      .setErroredEventHandler((code, message) -> System.err.println("Discord RPC error " + code + ": " + message))
      .setDisconnectedEventHandler((code, message) -> {
         this.connected = false;
         System.err.println("Discord RPC disconnected " + code + ": " + message);
      })
      .build();

   private void onReady(DiscordUser discordUser) {
      this.connected = true;
      System.out.println("Discord RPC connected");
      if (discordUser != null) {
         discordUserTag = discordUser.userId + "###" + discordUser.username;
      }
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

   public void onTick() {
      if (Augustus.getInstance().getModuleManager().noDiscordRPC.isToggled()) {
         if (this.presence != null) {
            // Discord can keep the activity after the pipe closes (it is bound to our pid), so clear it first
            // and give the native IO thread (wakes within 500 ms) time to send that before shutting down.
            this.presence = null;
            this.shutdownTime = System.currentTimeMillis() + 1000L;
            DiscordRPC.discordClearPresence();
         } else if (System.currentTimeMillis() >= this.shutdownTime) {
            this.shutdown();
         }

         return;
      }

      if (!DiscordRPC.isAvailable()) {
         return;
      }

      // discord-rpc retries with a growing backoff (up to 60 s) that also delays reading Discord's handshake reply
      // once it is back, and Shutdown/Initialize do not reset it. So only keep a session while Discord's IPC endpoint exists.
      long now = System.currentTimeMillis();
      if (!this.connected && now >= this.nextDiscordCheck) {
         this.nextDiscordCheck = now + 1000L;
         if (!isDiscordRunning()) {
            this.shutdown();
         } else if (!this.running) {
            this.running = true;
            DiscordRPC.discordInitialize(resolveApplicationId(), this.handlers, false);
         }
      }

      if (!this.running) {
         return;
      }

      Minecraft mc = Minecraft.getMinecraft();
      if (mc.theWorld == null) {
         GuiScreen screen = mc.currentScreen;
         boolean multiplayerMenu = screen instanceof GuiMultiplayer
            || screen instanceof GuiScreenServerList
            || screen instanceof GuiScreenAddServer
            || screen instanceof GuiConnecting
            || screen instanceof GuiDisconnected;
         this.updatePresence("Idle", multiplayerMenu ? "Multiplayer Menu" : "Main Menu");
      } else if (mc.isSingleplayer()) {
         this.updatePresence("Playing lonely in singleplayer", "Ingame");
      } else {
         // Joins that bypass the server list (e.g. --server) have no ServerData, so fall back to the live connection.
         ServerData serverData = mc.getCurrentServerData();
         SocketAddress address = mc.getNetHandler() != null ? mc.getNetHandler().getNetworkManager().getRemoteAddress() : null;
         String ip = serverData != null ? serverData.serverIP : address instanceof InetSocketAddress ? ((InetSocketAddress)address).getHostString() : "a server";
         this.updatePresence("Maybe cheating on " + ip, "Cheating");
      }

      DiscordRPC.discordRunCallbacks();
   }

   // The native library queues the presence until Discord is connected and resends it after every reconnect,
   // so it only has to be pushed when it changes.
   private void updatePresence(String details, String state) {
      String presence = details + '\n' + state;
      if (presence.equals(this.presence)) {
         return;
      }

      this.presence = presence;
      DiscordRPC.discordUpdatePresence(
         new DiscordRichPresence.Builder(state)
            .setDetails(details)
            .setBigImage(this.resolveLargeImage(), LARGE_IMAGE_TEXT)
            .setStartTimestamps(this.startTimestamp)
            .build()
      );
   }

   // Same endpoints discord-rpc connects to: \\?\pipe\discord-ipc-N on Windows, <temp dir>/discord-ipc-N elsewhere.
   private static boolean isDiscordRunning() {
      if (Util.getOSType() == Util.EnumOS.WINDOWS) {
         String[] pipes = new File("\\\\.\\pipe\\").list();
         if (pipes == null) {
            return true;
         }

         for (String pipe : pipes) {
            if (pipe.startsWith("discord-ipc-")) {
               return true;
            }
         }

         return false;
      }

      String dir = System.getenv("XDG_RUNTIME_DIR");
      dir = dir != null ? dir : System.getenv("TMPDIR");
      dir = dir != null ? dir : System.getenv("TMP");
      dir = dir != null ? dir : System.getenv("TEMP");
      dir = dir != null ? dir : "/tmp";
      for (int i = 0; i < 10; i++) {
         if (new File(dir, "discord-ipc-" + i).exists()) {
            return true;
         }
      }

      return false;
   }

   public void shutdown() {
      if (this.running) {
         this.running = false;
         this.connected = false;
         this.presence = null;
         DiscordRPC.discordShutdown();
      }
   }
}
