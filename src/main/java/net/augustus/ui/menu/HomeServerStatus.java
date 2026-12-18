package net.augustus.ui.menu;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.common.net.InternetDomainName;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.OldServerPinger;
import net.minecraft.client.resources.I18n;

/** Status of the visible Quickplay shortcuts. DNS and connection setup run off the render thread. */
public final class HomeServerStatus {
   private static final long REFRESH = TimeUnit.SECONDS.toNanos(30);
   private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(8);
   private static final ExecutorService WORKERS = Executors.newFixedThreadPool(4,
         new ThreadFactoryBuilder().setDaemon(true).setNameFormat("Quickplay status #%d").build());
   private final Map<String, Query> queries = new HashMap<>();
   private long nextRefresh;

   public static String displayName(ServerData server) {
      String name = server.serverName.trim();
      if (!name.isEmpty() && !name.equalsIgnoreCase("Minecraft Server")
            && !name.equalsIgnoreCase(I18n.format("selectServer.defaultName", new Object[0]))) {
         return name;
      }
      // A status response contains a MOTD, not a canonical name. Use the host for default bookmarks.
      String host = server.serverIP.trim();
      int colon = host.indexOf(':');
      if (colon > 0 && colon == host.lastIndexOf(':')) {
         host = host.substring(0, colon);
      }
      if (!InternetDomainName.isValid(host)) {
         return host;
      }
      InternetDomainName domain = InternetDomainName.from(host);
      String label = domain.isUnderPublicSuffix() ? domain.topPrivateDomain().parts().get(0) : host;
      return label.isEmpty() ? host : Character.toUpperCase(label.charAt(0)) + label.substring(1);
   }

   void refresh(List<ServerData> servers) {
      long now = System.nanoTime();
      nextRefresh = now + REFRESH;
      queries.entrySet().removeIf(entry -> {
         if (servers.stream().anyMatch(s -> entry.getKey().equals(s.serverIP))) return false;
         entry.getValue().close();
         return true;
      });
      for (ServerData server : servers) {
         Query last = queries.get(server.serverIP);
         if (last == null || now - last.started >= REFRESH) {
            if (last != null) last.close();
            Query query = new Query(server.serverIP);
            queries.put(server.serverIP, query);
            WORKERS.execute(query);
         } else {
            nextRefresh = Math.min(nextRefresh, last.started + REFRESH);
         }
      }
   }

   void tick(List<ServerData> servers) {
      if (System.nanoTime() - nextRefresh >= 0) refresh(servers);
      for (Query query : queries.values()) query.tick();
   }

   long latency(String address) {
      Query query = queries.get(address);
      return query == null ? -2L : query.result;
   }

   void close() {
      for (Query query : queries.values()) query.close();
      queries.values().removeIf(query -> query.result == -2L);
   }

   private static final class Query implements Runnable {
      final long started = System.nanoTime();
      final OldServerPinger pinger = new OldServerPinger();
      final ServerData data;
      volatile boolean closed;
      volatile boolean connected;
      long result = -2L;

      Query(String address) {
         data = new ServerData("", address, false);
         data.pingToServer = -1L;
      }

      @Override
      public void run() {
         if (closed) return;
         try {
            pinger.ping(data);
         } catch (Exception unavailable) {
            data.pingToServer = -1L;
            closed = true;
         } finally {
            connected = true;
            // The menu may have closed while the worker was resolving the address.
            if (closed) pinger.clearPendingNetworks();
         }
      }

      void tick() {
         if (result != -2L) return;
         if (closed || System.nanoTime() - started > TIMEOUT) {
            result = -1L;
            close();
         } else if (connected) {
            pinger.pingPendingNetworks();
            if (data.pingToServer >= 0L) {
               result = data.pingToServer;
               close();
            }
         }
      }

      void close() {
         closed = true;
         if (connected) pinger.clearPendingNetworks();
      }
   }
}
