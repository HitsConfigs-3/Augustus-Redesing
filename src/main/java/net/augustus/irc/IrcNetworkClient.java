package net.augustus.irc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * Dual-mode IRC transport supporting standard RFC-1459 TCP/TLS IRC servers (public Rizon/EsperNet or custom)
 * and zero-config Augustus Hub TCP connections (local / LAN / port-forwarded peers), including Private DMs.
 */
final class IrcNetworkClient {
   private static final String FALLBACK_PUBLIC_HOST = "irc.esper.net";
   private static final int FALLBACK_PUBLIC_PORT = 6697;

   enum State {
      DISCONNECTED("Desconectado"),
      CONNECTING("Conectando..."),
      CONNECTED_EXTERNAL("Conectado (IRC Global)"),
      CONNECTED_HUB_HOST("Activo (Hub Host)"),
      CONNECTED_HUB_PEER("Conectado (Hub)");

      private final String label;

      State(String label) {
         this.label = label;
      }

      String getLabel() {
         return this.label;
      }
   }

   private final IrcManager manager;
   private final Map<String, String> ircNickToNodeId = new ConcurrentHashMap<String, String>();
   private final Map<String, String> nodeIdToIrcNick = new ConcurrentHashMap<String, String>();
   private volatile State state = State.DISCONNECTED;
   private volatile boolean desiredRunning = false;
   private volatile boolean externalMode = false;
   private volatile boolean channelJoined = false;
   private volatile String currentIrcNick = "";
   private volatile String activeServerLabel = "";
   private volatile Socket socket;
   private volatile BufferedWriter writer;
   private volatile IrcLocalHubServer localHub;
   private Thread workerThread;
   private long lastPresencePushMs = 0L;
   private long lastPingSentMs = 0L;
   private long lastReconnectTryMs = 0L;
   private int consecutiveExternalFailures = 0;

   IrcNetworkClient(IrcManager manager) {
      this.manager = manager;
   }

   State getState() {
      return this.state;
   }

   String getActiveServerLabel() {
      return this.activeServerLabel;
   }

   synchronized void start() {
      if (this.desiredRunning) {
         return;
      }
      this.desiredRunning = true;
      this.workerThread = new Thread(() -> this.runSupervisorLoop(), "Augustus-IRC-Client");
      this.workerThread.setDaemon(true);
      this.workerThread.start();
   }

   synchronized void restart() {
      this.stop();
      this.start();
   }

   synchronized void stop() {
      this.desiredRunning = false;
      this.sendQuitQuietly();
      this.closeConnectionOnly();
      if (this.localHub != null) {
         this.localHub.stop();
         this.localHub = null;
      }
      this.state = State.DISCONNECTED;
      this.activeServerLabel = "";
      this.channelJoined = false;
      this.currentIrcNick = "";
      if (this.workerThread != null) {
         this.workerThread.interrupt();
         this.workerThread = null;
      }
   }

   void tickHeartbeat(IrcUserRecord local) {
      if (!this.desiredRunning || local == null || this.writer == null) {
         return;
      }
      long now = System.currentTimeMillis();
      long interval = this.externalMode ? 18_000L : 4_000L;
      if (now - this.lastPresencePushMs >= interval) {
         if (!this.externalMode || this.channelJoined) {
            this.lastPresencePushMs = now;
            this.sendPresence(local);
         }
      }
      if (this.externalMode && now - this.lastPingSentMs >= 45_000L) {
         this.lastPingSentMs = now;
         this.writeRawLine("PING :augustus");
      }
   }

   boolean sendChat(IrcUserRecord local, String message) {
      if (message == null || message.trim().isEmpty()) {
         return false;
      }
      String clean = sanitizeChatPayload(message);
      if (this.writer == null) {
         return false;
      }

      if (this.externalMode) {
         if (!this.channelJoined) {
            return false;
         }
         String channel = this.manager.getConfig().getIrcChannel();
         String payload = encodeExternalTag(local) + clean;
         return this.writeRawLine("PRIVMSG " + channel + " :" + payload);
      }

      String b64Msg = Base64.getEncoder().encodeToString(clean.getBytes(StandardCharsets.UTF_8));
      String origB64 = Base64.getEncoder().encodeToString(local.getDisplayOriginalNick().getBytes(StandardCharsets.UTF_8));
      String line = "AUG1|MSG|"
         + local.getNodeId()
         + "|"
         + origB64
         + "|"
         + local.getLevel()
         + "|"
         + (local.isPremiumLinked() ? "1" : "0")
         + "|"
         + b64Msg;
      return this.writeRawLine(line);
   }

   boolean sendPrivateChat(IrcUserRecord local, IrcUserRecord target, String message) {
      if (local == null || target == null || message == null || message.trim().isEmpty()) {
         return false;
      }
      String clean = sanitizeChatPayload(message);
      if (this.writer == null) {
         return false;
      }

      if (this.externalMode) {
         String targetIrcNick = target.getIrcNick();
         if (targetIrcNick == null || targetIrcNick.isEmpty()) {
            targetIrcNick = this.nodeIdToIrcNick.get(target.getNodeId());
         }
         if (targetIrcNick == null || targetIrcNick.isEmpty()) {
            targetIrcNick = sanitizeIrcNick(target.getDisplayOriginalNick(), target.getNodeId());
         }
         String payload = encodeExternalDmTag(local) + clean;
         return this.writeRawLine("PRIVMSG " + targetIrcNick + " :" + payload);
      }

      String b64Msg = Base64.getEncoder().encodeToString(clean.getBytes(StandardCharsets.UTF_8));
      String origB64 = Base64.getEncoder().encodeToString(local.getDisplayOriginalNick().getBytes(StandardCharsets.UTF_8));
      String line = "AUG1|DM|"
         + local.getNodeId()
         + "|"
         + target.getNodeId()
         + "|"
         + origB64
         + "|"
         + local.getLevel()
         + "|"
         + (local.isPremiumLinked() ? "1" : "0")
         + "|"
         + b64Msg;
      return this.writeRawLine(line);
   }

   void sendPresenceNow(IrcUserRecord local) {
      if (local != null && this.writer != null && (!this.externalMode || this.channelJoined)) {
         this.lastPresencePushMs = System.currentTimeMillis();
         this.sendPresence(local);
      }
   }

   private void runSupervisorLoop() {
      while (this.desiredRunning) {
         long now = System.currentTimeMillis();
         if (now - this.lastReconnectTryMs < 2_500L) {
            sleepQuietly(400L);
            continue;
         }
         this.lastReconnectTryMs = now;

         IrcConfigFile cfg = this.manager.getConfig();
         if (!cfg.isIrcEnabled()) {
            this.state = State.DISCONNECTED;
            sleepQuietly(1_000L);
            continue;
         }

         String host = cfg.getIrcHost();
         String mode = cfg.getTransportMode();
         boolean wantExternal = "External IRC".equalsIgnoreCase(mode)
            || ("Auto".equalsIgnoreCase(mode) && host != null && !host.trim().isEmpty());

         try {
            if (wantExternal) {
               String effectiveHost = (host != null && !host.trim().isEmpty())
                  ? host.trim()
                  : IrcConfigFile.DEFAULT_PUBLIC_IRC_HOST;
               int effectivePort = (host != null && !host.trim().isEmpty())
                  ? cfg.getIrcPort()
                  : IrcConfigFile.DEFAULT_PUBLIC_IRC_PORT;
               boolean effectiveTls = (host != null && !host.trim().isEmpty())
                  ? cfg.isIrcUseTls()
                  : IrcConfigFile.DEFAULT_PUBLIC_IRC_TLS;

               if ("Auto".equalsIgnoreCase(mode)
                     && IrcConfigFile.DEFAULT_PUBLIC_IRC_HOST.equalsIgnoreCase(effectiveHost)
                     && this.consecutiveExternalFailures >= 2) {
                  effectiveHost = FALLBACK_PUBLIC_HOST;
                  effectivePort = FALLBACK_PUBLIC_PORT;
                  effectiveTls = true;
                  this.consecutiveExternalFailures = 0;
               }

               this.runExternalIrcSession(effectiveHost, effectivePort, effectiveTls, cfg.getIrcChannel(), cfg.getIrcPassword());
            } else {
               this.runHubSession(cfg.getLocalHubPort());
            }
         } catch (Exception ignored) {
            if (wantExternal) {
               this.consecutiveExternalFailures++;
            }
         } finally {
            this.closeConnectionOnly();
            this.channelJoined = false;
            this.currentIrcNick = "";
            this.ircNickToNodeId.clear();
            this.nodeIdToIrcNick.clear();
            this.manager.clearRemoteUsers();
            if (this.desiredRunning) {
               this.state = State.DISCONNECTED;
            }
         }
      }
   }

   private void runHubSession(int hubPort) throws IOException {
      this.externalMode = false;
      this.channelJoined = true;
      this.state = State.CONNECTING;

      String targetHost = "127.0.0.1";
      boolean hostedLocally = false;

      if (!this.tryConnectTcp(targetHost, hubPort, 700)) {
         String lanHost = IrcLocalHubServer.discoverLanHub(hubPort, 350);
         if (lanHost != null && this.tryConnectTcp(lanHost, hubPort, 1200)) {
            targetHost = lanHost;
         } else {
            if (this.localHub == null || !this.localHub.isRunning()) {
               this.localHub = new IrcLocalHubServer(hubPort);
               hostedLocally = this.localHub.start();
            } else {
               hostedLocally = true;
            }
            if (!this.tryConnectTcp("127.0.0.1", hubPort, 1500)) {
               return;
            }
            targetHost = "127.0.0.1";
         }
      }

      this.state = hostedLocally ? State.CONNECTED_HUB_HOST : State.CONNECTED_HUB_PEER;
      this.activeServerLabel = targetHost + ":" + hubPort;
      this.sendPresenceNow(this.manager.getLocalUser());

      BufferedReader reader = new BufferedReader(new InputStreamReader(this.socket.getInputStream(), StandardCharsets.UTF_8));
      String line;
      while (this.desiredRunning && (line = reader.readLine()) != null) {
         this.handleHubLine(line);
      }
   }

   private void runExternalIrcSession(String host, int port, boolean useTls, String channel, String password) throws IOException {
      this.externalMode = true;
      this.channelJoined = false;
      this.state = State.CONNECTING;
      this.activeServerLabel = host + ":" + port + " (" + channel + ")";

      Socket sock = connectExternalSocket(host, port, useTls);
      sock.setSoTimeout(240_000);
      sock.setTcpNoDelay(true);
      this.socket = sock;
      this.writer = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8));
      this.lastPingSentMs = System.currentTimeMillis();

      IrcUserRecord local = this.manager.getLocalUser();
      String baseNick = sanitizeIrcNick(local != null ? local.getDisplayOriginalNick() : "AugUser", local != null ? local.getNodeId() : "");
      this.currentIrcNick = baseNick;

      if (password != null && !password.isEmpty()) {
         this.writeRawLine("PASS " + password);
      }
      this.writeRawLine("NICK " + baseNick);
      this.writeRawLine("USER aug 0 * :Augustus Redesing User");

      BufferedReader reader = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
      int nickAttempt = 0;
      boolean joinSent = false;
      String line;
      while (this.desiredRunning && (line = reader.readLine()) != null) {
         if (line.startsWith("PING ")) {
            this.writeRawLine("PONG " + line.substring(5));
            continue;
         }

         String[] tokens = line.split(" ", 4);
         String cmd = tokens.length >= 2 ? tokens[1] : "";
         if ("433".equals(cmd) && nickAttempt < 6) {
            nickAttempt++;
            String altNick = buildFallbackNick(baseNick, local != null ? local.getNodeId() : "", nickAttempt);
            this.currentIrcNick = altNick;
            this.writeRawLine("NICK " + altNick);
            continue;
         }
         if (("001".equals(cmd) || "376".equals(cmd) || "422".equals(cmd)) && !joinSent) {
            if ("001".equals(cmd) && tokens.length >= 3 && !tokens[2].trim().isEmpty()) {
               this.currentIrcNick = tokens[2].trim();
            }
            this.consecutiveExternalFailures = 0;
            this.writeRawLine("JOIN " + channel);
            joinSent = true;
            continue;
         }
         if ("366".equals(cmd)) {
            this.channelJoined = true;
            this.state = State.CONNECTED_EXTERNAL;
            this.sendPresenceNow(this.manager.getLocalUser());
            continue;
         }
         this.handleExternalLine(line, channel);
      }
   }

   private static Socket connectExternalSocket(String host, int port, boolean useTls) throws IOException {
      if (!useTls) {
         Socket sock = new Socket();
         sock.connect(new InetSocketAddress(host, port), 8000);
         return sock;
      }

      try {
         SSLSocket ssl = (SSLSocket)SSLSocketFactory.getDefault().createSocket();
         ssl.connect(new InetSocketAddress(host, port), 8000);
         ssl.startHandshake();
         return ssl;
      } catch (SSLHandshakeException handshakeError) {
         // Some Java 8 builds lack newer public IRC root CAs or self-signed Rizon node certs.
         try {
            TrustManager[] trustAll = new TrustManager[] {
               new X509TrustManager() {
                  @Override
                  public X509Certificate[] getAcceptedIssuers() {
                     return new X509Certificate[0];
                  }

                  @Override
                  public void checkClientTrusted(X509Certificate[] certs, String authType) {
                  }

                  @Override
                  public void checkServerTrusted(X509Certificate[] certs, String authType) {
                  }
               }
            };
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, trustAll, new SecureRandom());
            SSLSocket ssl = (SSLSocket)sc.getSocketFactory().createSocket();
            ssl.connect(new InetSocketAddress(host, port), 8000);
            ssl.startHandshake();
            return ssl;
         } catch (Exception fallbackEx) {
            throw handshakeError;
         }
      }
   }

   private boolean tryConnectTcp(String host, int port, int timeoutMs) {
      try {
         Socket sock = new Socket();
         sock.connect(new InetSocketAddress(host, port), timeoutMs);
         sock.setTcpNoDelay(true);
         this.socket = sock;
         this.writer = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8));
         return true;
      } catch (IOException e) {
         return false;
      }
   }

   private void handleHubLine(String line) {
      if (line == null || line.isEmpty() || "AUG1|PONG".equals(line)) {
         return;
      }
      String[] p = line.split("\\|", -1);
      if (p.length < 3 || !"AUG1".equals(p[0])) {
         return;
      }
      String kind = p[1];
      String nodeId = p[2];
      IrcUserRecord local = this.manager.getLocalUser();
      if (local != null && nodeId.equals(local.getNodeId())) {
         return;
      }

      if ("BYE".equals(kind)) {
         this.manager.removeRemoteUser(nodeId);
         return;
      }

      if ("PRESENCE".equals(kind) && p.length >= 9) {
         String orig = decodeB64(p[3]);
         String cur = decodeB64(p[4]);
         String uuid = p[5];
         boolean premium = "1".equals(p[6]);
         int level = parseIntSafe(p[7], 1);
         long playMs = parseLongSafe(p[8], 0L);
         String srv = p.length >= 10 ? decodeB64(p[9]) : "Online";
         this.manager.upsertRemoteUser(nodeId, orig, cur, uuid, premium, level, playMs, srv, "");
      } else if ("MSG".equals(kind) && p.length >= 7) {
         String orig = decodeB64(p[3]);
         int level = parseIntSafe(p[4], 1);
         boolean premium = "1".equals(p[5]);
         String content = decodeB64(p[6]);
         this.manager.onIncomingRemoteMessage(new IrcChatMessage(System.currentTimeMillis(), orig, level, premium, content, false));
      } else if ("DM".equals(kind) && p.length >= 8) {
         String targetNodeId = p[3];
         if (local == null || !targetNodeId.equals(local.getNodeId())) {
            return;
         }
         String orig = decodeB64(p[4]);
         int level = parseIntSafe(p[5], 1);
         boolean premium = "1".equals(p[6]);
         String content = decodeB64(p[7]);
         this.manager.onIncomingPrivateMessage(
            new IrcChatMessage(System.currentTimeMillis(), orig, level, premium, content, false, true, false, orig)
         );
      }
   }

   private void handleExternalLine(String raw, String channel) {
      if (!raw.startsWith(":")) {
         return;
      }
      int excl = raw.indexOf('!');
      int space = raw.indexOf(' ');
      if (space <= 1) {
         return;
      }
      String senderIrcNick = (excl > 1 && excl < space) ? raw.substring(1, excl) : raw.substring(1, space);
      String rest = raw.substring(space + 1);
      String[] parts = rest.split(" ", 3);
      if (parts.length < 2) {
         return;
      }
      String cmd = parts[0];
      String target = parts[1].startsWith(":") ? parts[1].substring(1) : parts[1];
      String trailing = parts.length >= 3 && parts[2].startsWith(":") ? parts[2].substring(1) : (parts.length >= 3 ? parts[2] : "");

      if ("JOIN".equalsIgnoreCase(cmd) && target.equalsIgnoreCase(channel)) {
         if (senderIrcNick.equalsIgnoreCase(this.currentIrcNick)) {
            this.channelJoined = true;
            this.state = State.CONNECTED_EXTERNAL;
            this.sendPresenceNow(this.manager.getLocalUser());
         } else if (System.currentTimeMillis() - this.lastPresencePushMs > 2_000L) {
            this.sendPresenceNow(this.manager.getLocalUser());
         }
         return;
      }

      if ("NICK".equalsIgnoreCase(cmd)) {
         String newNick = target;
         if (senderIrcNick.equalsIgnoreCase(this.currentIrcNick)) {
            this.currentIrcNick = newNick;
         } else {
            String mappedId = this.ircNickToNodeId.remove(senderIrcNick);
            if (mappedId != null) {
               this.ircNickToNodeId.put(newNick, mappedId);
               this.nodeIdToIrcNick.put(mappedId, newNick);
               IrcUserRecord rec = this.manager.getRemoteUser(mappedId);
               if (rec != null) {
                  rec.setIrcNick(newNick);
               }
            }
         }
         return;
      }

      if ("PART".equalsIgnoreCase(cmd) || "QUIT".equalsIgnoreCase(cmd) || "KICK".equalsIgnoreCase(cmd)) {
         String goneNick = "KICK".equalsIgnoreCase(cmd) && parts.length >= 3 ? parts[2].split(" ", 2)[0] : senderIrcNick;
         String mappedId = this.ircNickToNodeId.remove(goneNick);
         if (mappedId != null) {
            this.nodeIdToIrcNick.remove(mappedId);
            this.manager.removeRemoteUser(mappedId);
         }
         return;
      }

      boolean isChannelMsg = target.equalsIgnoreCase(channel);
      boolean isPrivateMsg = !isChannelMsg && !this.currentIrcNick.isEmpty() && target.equalsIgnoreCase(this.currentIrcNick);

      if (isChannelMsg && ("NOTICE".equalsIgnoreCase(cmd) || "PRIVMSG".equalsIgnoreCase(cmd))) {
         if (trailing.startsWith("\u0001AUG ")) {
            String b64 = trailing.substring(5).replace("\u0001", "").trim();
            this.applyPresenceJson(senderIrcNick, decodeB64(b64));
            return;
         }
         if (trailing.startsWith("[AUG-P:") && trailing.endsWith("]")) {
            String b64 = trailing.substring(7, trailing.length() - 1).trim();
            this.applyPresenceJson(senderIrcNick, decodeB64(b64));
            return;
         }
      }

      if ("PRIVMSG".equalsIgnoreCase(cmd) && (isChannelMsg || isPrivateMsg)) {
         if (senderIrcNick.equalsIgnoreCase(this.currentIrcNick)) {
            return;
         }
         String displayNick = senderIrcNick;
         int level = 1;
         boolean premium = false;
         String messageText = trailing;
         boolean hasAugTag = false;

         String tagPrefix = null;
         if (trailing.startsWith("[AUG-DM:") && trailing.contains("] ")) {
            tagPrefix = "[AUG-DM:";
         } else if (trailing.startsWith("[AUG:") && trailing.contains("] ")) {
            tagPrefix = "[AUG:";
         }

         if (tagPrefix != null) {
            hasAugTag = true;
            int end = trailing.indexOf("] ");
            String meta = decodeB64(trailing.substring(tagPrefix.length(), end));
            messageText = trailing.substring(end + 2);
            try {
               JsonObject obj = JsonParser.parseString(meta).getAsJsonObject();
               if (obj.has("o")) {
                  displayNick = obj.get("o").getAsString();
               }
               if (obj.has("l")) {
                  level = obj.get("l").getAsInt();
               }
               if (obj.has("p")) {
                  premium = obj.get("p").getAsBoolean();
               }
               this.applyPresenceJson(senderIrcNick, meta);
            } catch (Exception ignored) {
            }
         } else {
            String mapped = this.ircNickToNodeId.get(senderIrcNick);
            IrcUserRecord known = mapped != null ? this.manager.getRemoteUser(mapped) : null;
            if (known != null) {
               displayNick = known.getDisplayOriginalNick();
               level = known.getLevel();
               premium = known.isPremiumLinked();
            } else if (isPrivateMsg) {
               // Ignore non-Augustus IRC network services (NickServ, ChanServ, Global, etc.) in DMs
               return;
            }
         }

         if (isPrivateMsg && (hasAugTag || this.ircNickToNodeId.containsKey(senderIrcNick))) {
            this.manager.onIncomingPrivateMessage(
               new IrcChatMessage(System.currentTimeMillis(), displayNick, level, premium, messageText, false, true, false, displayNick)
            );
         } else if (isChannelMsg) {
            this.manager.onIncomingRemoteMessage(
               new IrcChatMessage(System.currentTimeMillis(), displayNick, level, premium, messageText, false)
            );
         }
      }
   }

   private void applyPresenceJson(String senderIrcNick, String jsonStr) {
      if (jsonStr == null || jsonStr.isEmpty()) {
         return;
      }
      try {
         JsonObject obj = JsonParser.parseString(jsonStr).getAsJsonObject();
         String nodeId = obj.has("id") ? obj.get("id").getAsString() : senderIrcNick;
         IrcUserRecord local = this.manager.getLocalUser();
         if (local != null && nodeId.equals(local.getNodeId())) {
            return;
         }
         String orig = obj.has("o") ? obj.get("o").getAsString() : senderIrcNick;
         String cur = obj.has("c") ? obj.get("c").getAsString() : orig;
         String uuid = obj.has("u") ? obj.get("u").getAsString() : "";
         boolean prem = obj.has("p") && obj.get("p").getAsBoolean();
         int level = obj.has("l") ? obj.get("l").getAsInt() : 1;
         long ms = obj.has("t") ? obj.get("t").getAsLong() : 0L;
         String srv = obj.has("s") ? obj.get("s").getAsString() : "Online";
         this.ircNickToNodeId.put(senderIrcNick, nodeId);
         this.nodeIdToIrcNick.put(nodeId, senderIrcNick);
         this.manager.upsertRemoteUser(nodeId, orig, cur, uuid, prem, level, ms, srv, senderIrcNick);
      } catch (Exception ignored) {
      }
   }

   private void sendPresence(IrcUserRecord local) {
      if (this.externalMode) {
         if (!this.channelJoined) {
            return;
         }
         String channel = this.manager.getConfig().getIrcChannel();
         String b64 = encodePresenceJsonB64(local);
         // Use plain NOTICE payload without CTCP bytes so public IRC channels don't block it
         this.writeRawLine("NOTICE " + channel + " :[AUG-P:" + b64 + "]");
         return;
      }

      String origB64 = Base64.getEncoder().encodeToString(local.getDisplayOriginalNick().getBytes(StandardCharsets.UTF_8));
      String curB64 = Base64.getEncoder().encodeToString(local.getCurrentNick().getBytes(StandardCharsets.UTF_8));
      String srvB64 = Base64.getEncoder().encodeToString(local.getServerContext().getBytes(StandardCharsets.UTF_8));
      String line = "AUG1|PRESENCE|"
         + local.getNodeId()
         + "|"
         + origB64
         + "|"
         + curB64
         + "|"
         + local.getUuid()
         + "|"
         + (local.isPremiumLinked() ? "1" : "0")
         + "|"
         + local.getLevel()
         + "|"
         + local.getPlayTimeMillis()
         + "|"
         + srvB64;
      this.writeRawLine(line);
   }

   private static String encodeExternalTag(IrcUserRecord local) {
      return "[AUG:" + encodePresenceJsonB64(local) + "] ";
   }

   private static String encodeExternalDmTag(IrcUserRecord local) {
      return "[AUG-DM:" + encodePresenceJsonB64(local) + "] ";
   }

   private static String encodePresenceJsonB64(IrcUserRecord local) {
      JsonObject obj = new JsonObject();
      obj.addProperty("id", local.getNodeId());
      obj.addProperty("o", local.getDisplayOriginalNick());
      obj.addProperty("c", local.getCurrentNick());
      obj.addProperty("u", local.getUuid());
      obj.addProperty("p", local.isPremiumLinked());
      obj.addProperty("l", local.getLevel());
      obj.addProperty("t", local.getPlayTimeMillis());
      obj.addProperty("s", local.getServerContext());
      return Base64.getEncoder().encodeToString(obj.toString().getBytes(StandardCharsets.UTF_8));
   }

   private static String sanitizeChatPayload(String message) {
      String clean = message.replace('\r', ' ').replace('\n', ' ').trim();
      if (clean.length() > 320) {
         clean = clean.substring(0, 320);
      }
      return clean;
   }

   private void sendQuitQuietly() {
      if (this.writer == null) {
         return;
      }
      if (this.externalMode) {
         this.writeRawLine("QUIT :Augustus Redesing");
      } else {
         IrcUserRecord local = this.manager.getLocalUser();
         if (local != null) {
            this.writeRawLine("AUG1|BYE|" + local.getNodeId());
         }
      }
   }

   private synchronized boolean writeRawLine(String line) {
      if (this.writer == null) {
         return false;
      }
      try {
         this.writer.write(line);
         this.writer.newLine();
         this.writer.flush();
         return true;
      } catch (IOException e) {
         return false;
      }
   }

   private void closeConnectionOnly() {
      this.writer = null;
      if (this.socket != null) {
         try {
            this.socket.close();
         } catch (IOException ignored) {
         }
         this.socket = null;
      }
   }

   private static String sanitizeIrcNick(String nick, String nodeId) {
      StringBuilder sb = new StringBuilder("Aug_");
      if (nick != null) {
         for (int i = 0; i < nick.length() && sb.length() < 18; i++) {
            char c = nick.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_') {
               sb.append(c);
            }
         }
      }
      if (sb.length() <= 4) {
         String tag = nodeId != null && nodeId.length() >= 4 ? nodeId.substring(0, 4) : "User";
         sb.append(tag);
      }
      return sb.toString();
   }

   private static String buildFallbackNick(String baseNick, String nodeId, int attempt) {
      String stem = baseNick.length() > 14 ? baseNick.substring(0, 14) : baseNick;
      String suffix = nodeId != null && nodeId.length() >= 3 ? nodeId.substring(0, 3) : String.valueOf((int)(System.currentTimeMillis() % 900L) + 100);
      return stem + "_" + suffix + (attempt > 1 ? String.valueOf(attempt) : "");
   }

   private static String decodeB64(String raw) {
      if (raw == null || raw.isEmpty()) {
         return "";
      }
      try {
         return new String(Base64.getDecoder().decode(raw), StandardCharsets.UTF_8);
      } catch (Exception e) {
         return "";
      }
   }

   private static int parseIntSafe(String s, int fallback) {
      try {
         return Integer.parseInt(s);
      } catch (Exception e) {
         return fallback;
      }
   }

   private static long parseLongSafe(String s, long fallback) {
      try {
         return Long.parseLong(s);
      } catch (Exception e) {
         return fallback;
      }
   }

   private static void sleepQuietly(long ms) {
      try {
         Thread.sleep(ms);
      } catch (InterruptedException ignored) {
      }
   }
}
