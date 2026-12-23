package net.augustus.proxy;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.IDN;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.augustus.utils.file.ClientPaths;
import net.augustus.utils.network.ProxyEntry;

/**
 * Loopback HTTP proxy that lets a browser share the client's exit IP.
 *
 * <p>Chrome and Edge extensions cannot send credentials to a SOCKS5 upstream, which is why routing a
 * verification tab through the proxy from an extension fails. The browser talks to
 * {@code http://127.0.0.1:<port>} without credentials and this bridge opens the upstream SOCKS4/SOCKS5
 * tunnel with the stored credentials on its behalf. HTTPS is tunnelled with CONNECT; plain HTTP is
 * forwarded with its absolute-URI rewritten to origin-form. Host names are always handed to the
 * upstream proxy so DNS is resolved on the proxy side, like SOCKS5h.</p>
 */
public final class ProxyBrowserBridge implements Closeable {
   private static final int LOCAL_PORT = 47821;
   private static final int CONNECT_TIMEOUT_MS = 8000;
   private static final int HANDSHAKE_TIMEOUT_MS = 12000;
   private static final int CLIENT_READ_TIMEOUT_MS = 20000;
   private static final int HEADER_LIMIT = 32 * 1024;
   private static final int MAX_CAPTURE = 128;

   private static ProxyBrowserBridge active;

   private final ServerSocket server;
   private final ExecutorService pool;
   private final Set<Socket> sockets = Collections.newSetFromMap(new ConcurrentHashMap<Socket, Boolean>());
   private volatile Upstream upstream;
   private volatile boolean closed;

   /** Result of opening the verification browser. */
   public static final class Session {
      public final String ip;
      public final String browser;
      public final int port;

      Session(String ip, String browser, int port) {
         this.ip = ip;
         this.browser = browser;
         this.port = port;
      }
   }

   private static final class Upstream {
      final String host;
      final int port;
      final String username;
      final String password;
      final boolean socks4;

      Upstream(ProxyEntry entry) {
         this.host = entry.getHost();
         this.port = entry.getPort();
         String user = entry.getUsername();
         String pass = entry.getPassword();
         this.username = user == null ? "" : user;
         this.password = pass == null ? "" : pass;
         this.socks4 = "Socks 4".equals(entry.getProxyType());
      }

      boolean sameAs(Upstream other) {
         return other != null && this.socks4 == other.socks4 && this.port == other.port
            && this.host.equals(other.host) && this.username.equals(other.username) && this.password.equals(other.password);
      }
   }

   private static final class Target {
      final String host;
      final int port;
      final String path;

      Target(String host, int port, String path) {
         this.host = host;
         this.port = port;
         this.path = path;
      }
   }

   ProxyBrowserBridge() throws IOException {
      this.server = new ServerSocket();
      this.server.setReuseAddress(true);
      InetAddress loopback = InetAddress.getByName("127.0.0.1");
      try {
         this.server.bind(new InetSocketAddress(loopback, LOCAL_PORT), 16);
      } catch (IOException busy) {
         this.server.bind(new InetSocketAddress(loopback, 0), 16);
      }
      final AtomicInteger counter = new AtomicInteger();
      this.pool = Executors.newCachedThreadPool(runnable -> {
         Thread thread = new Thread(runnable, "Augustus-ProxyBridge-" + counter.incrementAndGet());
         thread.setDaemon(true);
         return thread;
      });
      Thread acceptor = new Thread(this::acceptLoop, "Augustus-ProxyBridge-accept");
      acceptor.setDaemon(true);
      acceptor.start();
   }

   /**
    * Points the bridge at {@code proxy}, confirms the exit IP through the whole chain and opens
    * {@code url} in a private browser window configured to use the bridge.
    */
   public static synchronized Session open(ProxyEntry proxy, String url) throws IOException {
      if (active == null || active.closed) {
         active = new ProxyBrowserBridge();
      }
      active.configure(proxy);
      String ip = active.checkEgressIp();
      File browser = findBrowser();
      if (browser == null) {
         throw new IOException("No Chromium browser (Chrome, Edge or Brave) was found");
      }
      launch(browser, active.port(), url);
      return new Session(ip, browserLabel(browser), active.port());
   }

   public int port() {
      return this.server.getLocalPort();
   }

   void configure(ProxyEntry proxy) {
      Upstream next = new Upstream(proxy);
      Upstream previous = this.upstream;
      this.upstream = next;
      if (previous != null && !previous.sameAs(next)) {
         // Existing keep-alive tunnels still exit through the previous proxy; drop them so a reload
         // in the already-open verification window picks up the new exit IP.
         this.closeActiveConnections();
      }
   }

   private void closeActiveConnections() {
      for (Socket socket : this.sockets) {
         closeQuietly(socket);
      }
      this.sockets.clear();
   }

   @Override
   public void close() {
      this.closed = true;
      closeQuietly(this.server);
      this.closeActiveConnections();
      this.pool.shutdownNow();
   }

   private void acceptLoop() {
      while (!this.closed) {
         try {
            Socket client = this.server.accept();
            if (this.closed) {
               closeQuietly(client);
               break;
            }
            this.sockets.add(client);
            this.pool.execute(() -> this.handleClient(client));
         } catch (IOException e) {
            if (this.closed || this.server.isClosed()) {
               break;
            }
         }
      }
   }

   private void handleClient(Socket client) {
      Socket upstream = null;
      try {
         client.setTcpNoDelay(true);
         client.setSoTimeout(CLIENT_READ_TIMEOUT_MS);
         BufferedInputStream clientIn = new BufferedInputStream(client.getInputStream());
         BufferedOutputStream clientOut = new BufferedOutputStream(client.getOutputStream());
         String head = readHead(clientIn);
         if (head == null) {
            return;
         }
         String[] lines = head.split("\r\n");
         String[] requestLine = lines[0].split(" ");
         if (requestLine.length < 3) {
            writeError(clientOut, 400, "Bad Request", "Malformed proxy request");
            return;
         }
         String method = requestLine[0];
         String target = requestLine[1];
         String version = requestLine[2];
         if ("CONNECT".equalsIgnoreCase(method)) {
            Target connect = parseAuthority(target, 443);
            try {
               upstream = this.connectUpstream(connect.host, connect.port);
            } catch (IOException failure) {
               writeError(clientOut, 502, "Bad Gateway", failure.getMessage());
               return;
            }
            clientOut.write("HTTP/1.1 200 Connection Established\r\nProxy-Agent: Augustus\r\n\r\n"
               .getBytes(StandardCharsets.ISO_8859_1));
            clientOut.flush();
            client.setSoTimeout(0);
            this.tunnel(client, clientIn, clientOut, upstream);
         } else {
            Target plain = parseAbsoluteUrl(target);
            if (plain == null) {
               writeError(clientOut, 400, "Bad Request", "Only http:// and CONNECT proxy requests are supported");
               return;
            }
            try {
               upstream = this.connectUpstream(plain.host, plain.port);
            } catch (IOException failure) {
               writeError(clientOut, 502, "Bad Gateway", failure.getMessage());
               return;
            }
            StringBuilder forwarded = new StringBuilder();
            forwarded.append(method).append(' ').append(plain.path).append(' ').append(version).append("\r\n");
            for (int i = 1; i < lines.length; i++) {
               String line = lines[i];
               int colon = line.indexOf(':');
               if (colon <= 0) {
                  continue;
               }
               String name = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
               if ("proxy-connection".equals(name) || "proxy-authorization".equals(name)
                  || "connection".equals(name) || "keep-alive".equals(name)) {
                  continue;
               }
               forwarded.append(line).append("\r\n");
            }
            forwarded.append("Connection: close\r\n\r\n");
            OutputStream upstreamOut = upstream.getOutputStream();
            upstreamOut.write(forwarded.toString().getBytes(StandardCharsets.ISO_8859_1));
            upstreamOut.flush();
            client.setSoTimeout(0);
            upstream.setSoTimeout(0);
            final Socket tunnelUpstream = upstream;
            this.pool.execute(() -> {
               copy(clientIn, streamOf(tunnelUpstream), false);
               closeQuietly(tunnelUpstream);
            });
            copy(upstream.getInputStream(), clientOut, true);
         }
      } catch (IOException ignored) {
         // The browser closes sockets freely; a failed request simply ends this connection.
      } finally {
         closeQuietly(upstream);
         closeQuietly(client);
         if (upstream != null) {
            this.sockets.remove(upstream);
         }
         this.sockets.remove(client);
      }
   }

   private void tunnel(Socket client, InputStream clientIn, OutputStream clientOut, Socket upstream) throws IOException {
      final Socket tunnelUpstream = upstream;
      this.pool.execute(() -> {
         copy(clientIn, streamOf(tunnelUpstream), false);
         closeQuietly(tunnelUpstream);
      });
      copy(upstream.getInputStream(), clientOut, true);
   }

   private static OutputStream streamOf(Socket socket) {
      try {
         return socket.getOutputStream();
      } catch (IOException e) {
         closeQuietly(socket);
         return new ByteArrayOutputStream(0);
      }
   }

   private static void copy(InputStream in, OutputStream out, boolean flushEachWrite) {
      byte[] buffer = new byte[16 * 1024];
      try {
         int read;
         while ((read = in.read(buffer)) != -1) {
            if (read == 0) {
               continue;
            }
            out.write(buffer, 0, read);
            if (flushEachWrite) {
               out.flush();
            }
         }
      } catch (IOException ignored) {
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Upstream SOCKS tunnel
   // ---------------------------------------------------------------------------------------------

   private Socket connectUpstream(String targetHost, int targetPort) throws IOException {
      Upstream tunnel = this.upstream;
      if (tunnel == null) {
         throw new IOException("No proxy is configured");
      }
      Socket socket = new Socket();
      this.sockets.add(socket);
      try {
         InetSocketAddress address = new InetSocketAddress(tunnel.host, tunnel.port);
         if (address.isUnresolved()) {
            throw new IOException("Cannot resolve proxy host " + tunnel.host);
         }
         socket.connect(address, CONNECT_TIMEOUT_MS);
         socket.setSoTimeout(HANDSHAKE_TIMEOUT_MS);
         socket.setTcpNoDelay(true);
         if (tunnel.socks4) {
            socks4Handshake(socket, tunnel, targetHost, targetPort);
         } else {
            socks5Handshake(socket, tunnel, targetHost, targetPort);
         }
         socket.setSoTimeout(0);
         return socket;
      } catch (IOException e) {
         closeQuietly(socket);
         this.sockets.remove(socket);
         throw e;
      }
   }

   private static void socks5Handshake(Socket socket, Upstream tunnel, String targetHost, int targetPort) throws IOException {
      InputStream in = socket.getInputStream();
      OutputStream out = socket.getOutputStream();
      boolean hasCredentials = !tunnel.username.isEmpty();
      out.write(hasCredentials ? new byte[]{5, 2, 0, 2} : new byte[]{5, 1, 0});
      out.flush();
      byte[] greeting = readFully(in, 2);
      if (greeting[0] != 5) {
         throw new IOException("The upstream proxy is not a SOCKS5 server");
      }
      int method = greeting[1] & 0xFF;
      if (method == 0xFF) {
         throw new IOException(hasCredentials ? "SOCKS5 proxy rejected both authentication methods"
            : "SOCKS5 proxy requires a username and password");
      }
      if (method == 0x02) {
         if (!hasCredentials) {
            throw new IOException("SOCKS5 proxy requires a username and password");
         }
         byte[] user = tunnel.username.getBytes(StandardCharsets.UTF_8);
         byte[] pass = tunnel.password.getBytes(StandardCharsets.UTF_8);
         if (user.length > 255 || pass.length > 255) {
            throw new IOException("SOCKS5 credentials are too long");
         }
         ByteArrayOutputStream auth = new ByteArrayOutputStream();
         auth.write(1);
         auth.write(user.length);
         auth.write(user);
         auth.write(pass.length);
         auth.write(pass);
         out.write(auth.toByteArray());
         out.flush();
         byte[] authReply = readFully(in, 2);
         if ((authReply[1] & 0xFF) != 0) {
            throw new IOException("SOCKS5 authentication failed - check the proxy username and password");
         }
      } else if (method != 0x00) {
         throw new IOException("SOCKS5 proxy selected an unsupported authentication method");
      }

      ByteArrayOutputStream request = new ByteArrayOutputStream();
      request.write(5);
      request.write(1);
      request.write(0);
      request.write(encodeSocks5Address(targetHost));
      request.write((targetPort >> 8) & 0xFF);
      request.write(targetPort & 0xFF);
      out.write(request.toByteArray());
      out.flush();

      byte[] reply = readFully(in, 4);
      if (reply[0] != 5) {
         throw new IOException("Invalid SOCKS5 reply from proxy");
      }
      if (reply[1] != 0) {
         throw new IOException("SOCKS5 proxy could not reach " + targetHost + ":" + targetPort
            + " (" + socks5Error(reply[1] & 0xFF) + ")");
      }
      int addressType = reply[3] & 0xFF;
      int skip;
      if (addressType == 1) {
         skip = 4 + 2;
      } else if (addressType == 4) {
         skip = 16 + 2;
      } else if (addressType == 3) {
         skip = (in.read() & 0xFF) + 2;
      } else {
         throw new IOException("Invalid SOCKS5 reply address type");
      }
      readFully(in, skip);
   }

   private static byte[] encodeSocks5Address(String host) throws IOException {
      byte[] ipv4 = ipv4Literal(host);
      if (ipv4 != null) {
         byte[] out = new byte[1 + ipv4.length];
         out[0] = 1;
         System.arraycopy(ipv4, 0, out, 1, ipv4.length);
         return out;
      }
      if (host.indexOf(':') >= 0) {
         try {
            InetAddress parsed = InetAddress.getByName(host);
            byte[] raw = parsed.getAddress();
            if (raw.length == 16) {
               byte[] out = new byte[1 + raw.length];
               out[0] = 4;
               System.arraycopy(raw, 0, out, 1, raw.length);
               return out;
            }
         } catch (IOException ignored) {
         }
      }
      byte[] domain = IDN.toASCII(host).getBytes(StandardCharsets.UTF_8);
      if (domain.length == 0 || domain.length > 255) {
         throw new IOException("Invalid target host name");
      }
      byte[] out = new byte[2 + domain.length];
      out[0] = 3;
      out[1] = (byte)domain.length;
      System.arraycopy(domain, 0, out, 2, domain.length);
      return out;
   }

   private static void socks4Handshake(Socket socket, Upstream tunnel, String targetHost, int targetPort) throws IOException {
      InputStream in = socket.getInputStream();
      OutputStream out = socket.getOutputStream();
      byte[] ipv4 = ipv4Literal(targetHost);
      ByteArrayOutputStream request = new ByteArrayOutputStream();
      request.write(4);
      request.write(1);
      request.write((targetPort >> 8) & 0xFF);
      request.write(targetPort & 0xFF);
      if (ipv4 != null) {
         request.write(ipv4);
      } else {
         // SOCKS4a: 0.0.0.x signals that the host name follows the user id and the proxy resolves it.
         request.write(new byte[]{0, 0, 0, 1});
      }
      if (!tunnel.username.isEmpty()) {
         request.write(tunnel.username.getBytes(StandardCharsets.UTF_8));
      }
      request.write(0);
      if (ipv4 == null) {
         request.write(targetHost.getBytes(StandardCharsets.UTF_8));
         request.write(0);
      }
      out.write(request.toByteArray());
      out.flush();
      byte[] reply = readFully(in, 8);
      int status = reply[1] & 0xFF;
      if (status != 90) {
         throw new IOException("SOCKS4 proxy refused the connection (status " + status + ")");
      }
   }

   private static String socks5Error(int code) {
      switch (code) {
         case 1: return "general failure";
         case 2: return "connection not allowed";
         case 3: return "network unreachable";
         case 4: return "host unreachable";
         case 5: return "connection refused";
         case 6: return "TTL expired";
         case 7: return "command not supported";
         case 8: return "address type not supported";
         default: return "error " + code;
      }
   }

   private static byte[] ipv4Literal(String host) {
      String[] parts = host.split("\\.", -1);
      if (parts.length != 4) {
         return null;
      }
      byte[] out = new byte[4];
      for (int i = 0; i < 4; i++) {
         String part = parts[i];
         if (part.isEmpty() || part.length() > 3) {
            return null;
         }
         int value = 0;
         for (int j = 0; j < part.length(); j++) {
            char c = part.charAt(j);
            if (c < '0' || c > '9') {
               return null;
            }
            value = value * 10 + (c - '0');
         }
         if (value > 255) {
            return null;
         }
         out[i] = (byte)value;
      }
      return out;
   }

   private static byte[] readFully(InputStream in, int length) throws IOException {
      byte[] data = new byte[length];
      int offset = 0;
      while (offset < length) {
         int read = in.read(data, offset, length - offset);
         if (read < 0) {
            throw new EOFException("The proxy closed the connection during the handshake");
         }
         offset += read;
      }
      return data;
   }

   // ---------------------------------------------------------------------------------------------
   // HTTP proxy framing
   // ---------------------------------------------------------------------------------------------

   private static String readHead(InputStream in) throws IOException {
      ByteArrayOutputStream buffer = new ByteArrayOutputStream(512);
      int state = 0;
      while (buffer.size() < HEADER_LIMIT) {
         int b = in.read();
         if (b == -1) {
            return null;
         }
         buffer.write(b);
         if (state == 0) {
            state = b == '\r' ? 1 : 0;
         } else if (state == 1) {
            state = b == '\n' ? 2 : b == '\r' ? 1 : 0;
         } else if (state == 2) {
            state = b == '\r' ? 3 : 0;
         } else {
            state = b == '\n' ? 4 : b == '\r' ? 1 : 0;
         }
         if (state == 4) {
            return new String(buffer.toByteArray(), StandardCharsets.ISO_8859_1);
         }
      }
      throw new IOException("Proxy request header is too large");
   }

   private static Target parseAuthority(String authority, int defaultPort) throws IOException {
      if (authority.startsWith("[")) {
         int close = authority.indexOf(']');
         if (close < 0) {
            throw new IOException("Invalid target address");
         }
         String host = authority.substring(1, close);
         int port = defaultPort;
         if (close + 1 < authority.length()) {
            if (authority.charAt(close + 1) != ':') {
               throw new IOException("Invalid target port");
            }
            port = parsePort(authority.substring(close + 2));
         }
         return new Target(host, port, "/");
      }
      int colon = authority.lastIndexOf(':');
      if (colon > 0 && authority.indexOf(':') == colon) {
         return new Target(authority.substring(0, colon), parsePort(authority.substring(colon + 1)), "/");
      }
      return new Target(authority, defaultPort, "/");
   }

   private static Target parseAbsoluteUrl(String target) {
      try {
         URL url = new URL(target);
         if (!"http".equalsIgnoreCase(url.getProtocol())) {
            return null;
         }
         String host = url.getHost();
         if (host == null || host.isEmpty()) {
            return null;
         }
         int port = url.getPort() == -1 ? 80 : url.getPort();
         if (port < 1 || port > 65535) {
            return null;
         }
         String file = url.getFile();
         return new Target(host, port, file == null || file.isEmpty() ? "/" : file);
      } catch (IOException invalid) {
         return null;
      }
   }

   private static int parsePort(String text) throws IOException {
      try {
         int port = Integer.parseInt(text.trim());
         if (port < 1 || port > 65535) {
            throw new IOException("Invalid target port");
         }
         return port;
      } catch (NumberFormatException invalid) {
         throw new IOException("Invalid target port");
      }
   }

   private static void writeError(OutputStream out, int code, String reason, String message) throws IOException {
      String text = message == null || message.isEmpty() ? reason
         : message.replace('\r', ' ').replace('\n', ' ').trim();
      byte[] body = (text + "\n").getBytes(StandardCharsets.UTF_8);
      String head = "HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: text/plain; charset=utf-8\r\n"
         + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
      out.write(head.getBytes(StandardCharsets.ISO_8859_1));
      out.write(body);
      out.flush();
   }

   // ---------------------------------------------------------------------------------------------
   // Exit IP confirmation
   // ---------------------------------------------------------------------------------------------

   String checkEgressIp() throws IOException {
      IOException first = null;
      String[] endpoints = {"http://api.ipify.org", "http://checkip.amazonaws.com", "https://api.ipify.org"};
      for (String endpoint : endpoints) {
         try {
            String body = this.fetch(new URL(endpoint));
            if (isIpLiteral(body)) {
               return body;
            }
            IOException invalid = new IOException("The proxy returned an unexpected IP check answer");
            if (first == null) {
               first = invalid;
            }
         } catch (IOException failure) {
            if (first == null) {
               first = failure;
            }
         }
      }
      throw first == null ? new IOException("Could not verify the proxy IP") : first;
   }

   String fetch(URL url) throws IOException {
      Proxy local = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(InetAddress.getLoopbackAddress(), this.port()));
      HttpURLConnection connection = (HttpURLConnection)url.openConnection(local);
      connection.setConnectTimeout(6000);
      connection.setReadTimeout(8000);
      connection.setInstanceFollowRedirects(false);
      connection.setUseCaches(false);
      connection.setRequestProperty("User-Agent", "AugustusProxyBridge/1.0");
      try {
         int code = connection.getResponseCode();
         InputStream stream = code == 200 ? connection.getInputStream() : connection.getErrorStream();
         String body = readSmall(stream);
         if (code != 200) {
            String message = body.trim();
            throw new IOException(message.isEmpty() ? "Browser proxy request failed (HTTP " + code + ")" : message);
         }
         return body.trim();
      } finally {
         connection.disconnect();
      }
   }

   private static String readSmall(InputStream stream) throws IOException {
      if (stream == null) {
         return "";
      }
      try {
         ByteArrayOutputStream data = new ByteArrayOutputStream();
         byte[] buffer = new byte[64];
         int read;
         while (data.size() < MAX_CAPTURE && (read = stream.read(buffer, 0, Math.min(buffer.length, MAX_CAPTURE - data.size()))) != -1) {
            data.write(buffer, 0, read);
         }
         return new String(data.toByteArray(), StandardCharsets.UTF_8);
      } finally {
         stream.close();
      }
   }

   static boolean isIpLiteral(String value) {
      if (value == null || value.isEmpty() || value.length() > 45) {
         return false;
      }
      boolean digit = false;
      boolean separator = false;
      boolean ipv6 = value.indexOf(':') >= 0;
      for (int i = 0; i < value.length(); i++) {
         char c = value.charAt(i);
         if (c >= '0' && c <= '9') {
            digit = true;
         } else if ((c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')) {
            if (!ipv6) {
               return false;
            }
         } else if (c == '.' || c == ':') {
            separator = true;
         } else {
            return false;
         }
      }
      return digit && separator;
   }

   // ---------------------------------------------------------------------------------------------
   // Browser discovery and launch
   // ---------------------------------------------------------------------------------------------

   private static File findBrowser() {
      List<File> candidates = new ArrayList<File>();
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      if (os.contains("win")) {
         String programFiles = System.getenv("ProgramFiles");
         String programFilesX86 = System.getenv("ProgramFiles(x86)");
         String local = System.getenv("LOCALAPPDATA");
         addCandidate(candidates, programFiles, "Google/Chrome/Application/chrome.exe");
         addCandidate(candidates, programFilesX86, "Google/Chrome/Application/chrome.exe");
         addCandidate(candidates, local, "Google/Chrome/Application/chrome.exe");
         addCandidate(candidates, programFilesX86, "Microsoft/Edge/Application/msedge.exe");
         addCandidate(candidates, programFiles, "Microsoft/Edge/Application/msedge.exe");
         addCandidate(candidates, local, "Microsoft/Edge/Application/msedge.exe");
         addCandidate(candidates, programFiles, "BraveSoftware/Brave-Browser/Application/brave.exe");
         addCandidate(candidates, programFilesX86, "BraveSoftware/Brave-Browser/Application/brave.exe");
         addCandidate(candidates, local, "BraveSoftware/Brave-Browser/Application/brave.exe");
         addCandidate(candidates, local, "Chromium/Application/chrome.exe");
      } else if (os.contains("mac")) {
         candidates.add(new File("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"));
         candidates.add(new File("/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge"));
         candidates.add(new File("/Applications/Brave Browser.app/Contents/MacOS/Brave Browser"));
         candidates.add(new File("/Applications/Chromium.app/Contents/MacOS/Chromium"));
      } else {
         String path = System.getenv("PATH");
         if (path != null) {
            String[] names = {"google-chrome", "google-chrome-stable", "chromium", "chromium-browser", "microsoft-edge", "brave-browser"};
            for (String dir : path.split(File.pathSeparator)) {
               for (String name : names) {
                  addCandidate(candidates, dir, name);
               }
            }
         }
      }
      for (File candidate : candidates) {
         if (candidate.isFile()) {
            return candidate;
         }
      }
      return null;
   }

   private static void addCandidate(List<File> candidates, String parent, String child) {
      if (parent != null && !parent.isEmpty()) {
         candidates.add(new File(parent, child));
      }
   }

   private static String browserLabel(File browser) {
      String name = browser.getName().toLowerCase(Locale.ROOT);
      if (name.contains("msedge")) {
         return "Edge";
      }
      if (name.contains("brave")) {
         return "Brave";
      }
      if (name.contains("chromium")) {
         return "Chromium";
      }
      return "Chrome";
   }

   private static void launch(File browser, int port, String url) throws IOException {
      File folder = new File(ClientPaths.CLIENT_DIR, "browser");
      File profile = new File(folder, "verify-profile");
      Files.createDirectories(profile.toPath());
      File log = new File(folder, "verify-browser.log");
      List<String> command = new ArrayList<String>();
      command.add(browser.getAbsolutePath());
      command.add("--user-data-dir=" + profile.getAbsolutePath());
      command.add("--proxy-server=http://127.0.0.1:" + port);
      command.add("--no-first-run");
      command.add("--no-default-browser-check");
      command.add("--disable-quic");
      command.add("--force-webrtc-ip-handling-policy=disable_non_proxied_udp");
      command.add("--new-window");
      command.add(url);
      ProcessBuilder builder = new ProcessBuilder(command);
      builder.redirectErrorStream(true);
      builder.redirectOutput(ProcessBuilder.Redirect.to(log));
      builder.start();
   }

   private static void closeQuietly(Closeable closeable) {
      if (closeable != null) {
         try {
            closeable.close();
         } catch (IOException ignored) {
         }
      }
   }

   private static void closeQuietly(Socket socket) {
      if (socket != null) {
         try {
            socket.close();
         } catch (IOException ignored) {
         }
      }
   }
}
