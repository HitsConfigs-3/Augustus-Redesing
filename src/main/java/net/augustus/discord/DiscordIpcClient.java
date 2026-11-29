package net.augustus.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class DiscordIpcClient {
   private static final int OP_HANDSHAKE = 0;
   private static final int OP_FRAME = 1;
   private static final int OP_CLOSE = 2;
   private static final int OP_PING = 3;
   private static final int OP_PONG = 4;

   private final Object ioLock = new Object();
   private RandomAccessFile pipe;
   private FileInputStream pipeIn;
   private volatile boolean connected;

   public boolean isConnected() {
      return this.connected && this.pipe != null;
   }

   public JsonObject connect(String applicationId) {
      this.close();
      String os = System.getProperty("os.name", "").toLowerCase();
      if (!os.contains("win")) {
         return null;
      }

      for (int i = 0; i < 10; i++) {
         String pipePath = "\\\\.\\pipe\\discord-ipc-" + i;
         RandomAccessFile candidate = null;
         try {
            candidate = new RandomAccessFile(pipePath, "rw");
            FileInputStream in = new FileInputStream(candidate.getFD());
            synchronized (this.ioLock) {
               this.pipe = candidate;
               this.pipeIn = in;
            }

            JsonObject handshake = new JsonObject();
            handshake.addProperty("v", 1);
            handshake.addProperty("client_id", applicationId);
            this.sendPacket(OP_HANDSHAKE, handshake.toString());

            Packet response = this.readPacketBlocking();
            if (response != null && response.opcode == OP_FRAME) {
               JsonObject json = new JsonParser().parse(response.payload).getAsJsonObject();
               String evt = json.has("evt") && !json.get("evt").isJsonNull() ? json.get("evt").getAsString() : "";
               if ("READY".equals(evt)) {
                  this.connected = true;
                  return json;
               }
            }
            this.close();
         } catch (Throwable ignored) {
            if (candidate != null) {
               try {
                  candidate.close();
               } catch (IOException ignored2) {
               }
            }
            this.close();
         }
      }
      return null;
   }

   public void sendPresence(
         String details,
         String state,
         long startTimestamp,
         String largeImageKey,
         String largeImageText,
         String buttonLabel,
         String buttonUrl) {
      if (!this.isConnected()) {
         return;
      }

      JsonObject activity = new JsonObject();
      if (details != null && !details.isEmpty()) {
         activity.addProperty("details", details);
      }
      if (state != null && !state.isEmpty()) {
         activity.addProperty("state", state);
      }

      if (startTimestamp > 0L) {
         JsonObject timestamps = new JsonObject();
         timestamps.addProperty("start", startTimestamp);
         activity.add("timestamps", timestamps);
      }

      if (largeImageKey != null && !largeImageKey.isEmpty()) {
         JsonObject assets = new JsonObject();
         assets.addProperty("large_image", largeImageKey);
         if (largeImageText != null && !largeImageText.isEmpty()) {
            assets.addProperty("large_text", largeImageText);
         }
         activity.add("assets", assets);
      }

      if (buttonLabel != null && !buttonLabel.isEmpty() && buttonUrl != null && !buttonUrl.isEmpty()) {
         JsonArray buttons = new JsonArray();
         JsonObject button = new JsonObject();
         button.addProperty("label", buttonLabel);
         button.addProperty("url", buttonUrl);
         buttons.add(button);
         activity.add("buttons", buttons);
      }

      JsonObject args = new JsonObject();
      args.addProperty("pid", getPid());
      args.add("activity", activity);

      JsonObject payload = new JsonObject();
      payload.addProperty("cmd", "SET_ACTIVITY");
      payload.add("args", args);
      payload.addProperty("nonce", UUID.randomUUID().toString());

      try {
         this.sendPacket(OP_FRAME, payload.toString());
      } catch (IOException e) {
         this.connected = false;
         this.close();
      }
   }

   public void poll() {
      if (!this.isConnected()) {
         return;
      }
      try {
         synchronized (this.ioLock) {
            if (this.pipeIn == null || this.pipe == null) {
               return;
            }
            while (this.pipeIn.available() >= 8) {
               Packet packet = this.readPacketBlocking();
               if (packet == null) {
                  this.connected = false;
                  this.close();
                  return;
               }
               if (packet.opcode == OP_PING) {
                  this.sendPacket(OP_PONG, packet.payload);
               } else if (packet.opcode == OP_CLOSE) {
                  this.connected = false;
                  this.close();
                  return;
               }
            }
         }
      } catch (IOException e) {
         this.connected = false;
         this.close();
      }
   }

   public void close() {
      this.connected = false;
      synchronized (this.ioLock) {
         if (this.pipe != null) {
            try {
               this.sendPacketInternal(OP_CLOSE, "{}");
            } catch (Throwable ignored) {
            }
            try {
               this.pipe.close();
            } catch (Throwable ignored) {
            }
            this.pipe = null;
         }
         this.pipeIn = null;
      }
   }

   private void sendPacket(int opcode, String json) throws IOException {
      synchronized (this.ioLock) {
         this.sendPacketInternal(opcode, json);
      }
   }

   private void sendPacketInternal(int opcode, String json) throws IOException {
      if (this.pipe == null) {
         throw new IOException("Discord IPC pipe is closed");
      }
      byte[] data = json.getBytes(StandardCharsets.UTF_8);
      ByteBuffer buf = ByteBuffer.allocate(8 + data.length).order(ByteOrder.LITTLE_ENDIAN);
      buf.putInt(opcode);
      buf.putInt(data.length);
      buf.put(data);
      this.pipe.write(buf.array());
   }

   private Packet readPacketBlocking() throws IOException {
      if (this.pipe == null) {
         return null;
      }
      byte[] header = new byte[8];
      this.pipe.readFully(header);
      ByteBuffer hb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
      int opcode = hb.getInt();
      int length = hb.getInt();
      if (length < 0 || length > 1024 * 1024) {
         throw new IOException("Invalid Discord IPC packet length: " + length);
      }
      byte[] data = new byte[length];
      if (length > 0) {
         this.pipe.readFully(data);
      }
      return new Packet(opcode, new String(data, StandardCharsets.UTF_8));
   }

   private static int getPid() {
      try {
         String name = ManagementFactory.getRuntimeMXBean().getName();
         int idx = name.indexOf('@');
         if (idx > 0) {
            return Integer.parseInt(name.substring(0, idx));
         }
      } catch (Throwable ignored) {
      }
      return 1;
   }

   public static String extractUserTag(JsonObject readyJson) {
      try {
         if (readyJson != null && readyJson.has("data")) {
            JsonObject data = readyJson.getAsJsonObject("data");
            if (data != null && data.has("user")) {
               JsonElement userEl = data.get("user");
               if (userEl != null && userEl.isJsonObject()) {
                  JsonObject user = userEl.getAsJsonObject();
                  String id = user.has("id") ? user.get("id").getAsString() : "";
                  String username = user.has("username") ? user.get("username").getAsString() : "";
                  if (!id.isEmpty() || !username.isEmpty()) {
                     return id + "###" + username;
                  }
               }
            }
         }
      } catch (Throwable ignored) {
      }
      return "";
   }

   private static final class Packet {
      final int opcode;
      final String payload;

      Packet(int opcode, String payload) {
         this.opcode = opcode;
         this.payload = payload;
      }
   }
}
