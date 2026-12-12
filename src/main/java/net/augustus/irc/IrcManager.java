package net.augustus.irc;

import com.mojang.authlib.GameProfile;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.augustus.Augustus;
import net.augustus.ui.account.AccountAuthenticator;
import net.augustus.ui.account.AccountEntry;
import net.augustus.ui.account.AccountLoginType;
import net.augustus.ui.account.AccountManagerScreen;
import net.augustus.ui.account.EasyMcAuthenticator;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.ui.notifications.NotificationManager;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.MinotarAvatarCache;
import net.augustus.utils.interfaces.MC;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketThreadUtil;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.Session;

/**
 * Central Augustus IRC service: manages Premium account linking, auto-syncing the original
 * Minecraft nickname across client & servers, usage-time levels, live user identification,
 * and exclusive Augustus IRC chat routing.
 */
public final class IrcManager implements MC {
   private static final IrcManager INSTANCE = new IrcManager();
   private static final int MAX_HISTORY = 120;
   private static final long REMOTE_TIMEOUT_MS = 65_000L;

   private final IrcConfigFile config = new IrcConfigFile();
   private final String localNodeId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
   private final Map<String, IrcUserRecord> remoteUsers = new ConcurrentHashMap<String, IrcUserRecord>();
   private final CopyOnWriteArrayList<IrcChatMessage> chatHistory = new CopyOnWriteArrayList<IrcChatMessage>();
   private final IrcNetworkClient networkClient = new IrcNetworkClient(this);

   private volatile boolean initialized = false;
   private volatile boolean linkingInProgress = false;
   private volatile String linkStatusMessage = "";
   private volatile Session cachedLinkedPremiumSession = null;
   private volatile IrcUserRecord localUser;
   private volatile String lastPrivatePeer = "";

   private long lastTickClockMs = 0L;
   private long lastSaveClockMs = 0L;
   private int lastKnownLevel = 1;
   /** Identity of the world we are in, so entering a new one resets the chat to Global. */
   private String lastWorldKey = null;

   private IrcManager() {
   }

   public static IrcManager getInstance() {
      return INSTANCE;
   }

   public IrcConfigFile getConfig() {
      return this.config;
   }

   public IrcUserRecord getLocalUser() {
      return this.localUser;
   }

   public synchronized void init() {
      if (this.initialized) {
         return;
      }
      this.initialized = true;
      this.lastTickClockMs = System.currentTimeMillis();
      this.lastSaveClockMs = this.lastTickClockMs;

      // Seed playtime once from previously tracked account playtime if IRC time is still 0.
      if (this.config.getTotalPlayTimeMillis() == 0L && AccountManagerScreen.accounts != null) {
         long maxAccountPlayTime = 0L;
         for (Object obj : AccountManagerScreen.accounts) {
            if (obj instanceof AccountEntry) {
               AccountEntry entry = (AccountEntry)obj;
               if (entry.getPlayTimeMillis() > maxAccountPlayTime) {
                  maxAccountPlayTime = entry.getPlayTimeMillis();
               }
            }
         }
         if (maxAccountPlayTime > 0L) {
            this.config.setTotalPlayTimeMillis(maxAccountPlayTime);
         }
      }

      this.lastKnownLevel = ClientLevelSystem.levelForPlayTime(this.config.getTotalPlayTimeMillis());
      this.refreshLocalUserSnapshot();
      this.autoLinkAndRestoreOnStartup();

      if (this.config.isIrcEnabled()) {
         this.networkClient.start();
      }
   }

   public synchronized void shutdown() {
      this.accumulateUsageTime();
      this.config.save(true);
      this.networkClient.stop();
   }

   /**
    * Called every client tick/loop regardless of whether in a world or main menu.
    */
   public void onClientLoopTick() {
      if (!this.initialized) {
         return;
      }

      this.accumulateUsageTime();
      this.refreshLocalUserSnapshot();

      // Every time we enter a world, the chat defaults back to Global (never sticky IRC mode).
      String worldKey = null;
      if (mc != null && mc.theWorld != null) {
         String server = mc.getCurrentServerData() != null && mc.getCurrentServerData().serverIP != null
            ? mc.getCurrentServerData().serverIP : "singleplayer";
         worldKey = server + "#" + mc.theWorld.provider.getDimensionId();
      }
      if (!java.util.Objects.equals(worldKey, this.lastWorldKey)) {
         this.lastWorldKey = worldKey;
         if (worldKey != null) {
            this.config.setExclusiveChatMode(false);
         }
      }

      long now = System.currentTimeMillis();
      if (now - this.lastSaveClockMs >= 60_000L) {
         this.lastSaveClockMs = now;
         if (Augustus.getInstance() != null && Augustus.getInstance().getConfigManager() != null) {
            Augustus.getInstance().getConfigManager().saveAllAsync();
         } else {
            this.config.save(true);
         }
      }

      // Prune stale remote peers
      for (Map.Entry<String, IrcUserRecord> entry : this.remoteUsers.entrySet()) {
         if (now - entry.getValue().getLastSeenMillis() > REMOTE_TIMEOUT_MS) {
            this.remoteUsers.remove(entry.getKey());
         }
      }

      if (this.config.isIrcEnabled()) {
         this.networkClient.tickHeartbeat(this.localUser);
      }
   }

   private void accumulateUsageTime() {
      long now = System.currentTimeMillis();
      if (this.lastTickClockMs <= 0L) {
         this.lastTickClockMs = now;
         return;
      }
      long delta = now - this.lastTickClockMs;
      this.lastTickClockMs = now;
      if (delta > 0L && delta <= 5_000L) {
         this.config.addPlayTimeMillis(delta);
         int newLevel = ClientLevelSystem.levelForPlayTime(this.config.getTotalPlayTimeMillis());
         if (newLevel > this.lastKnownLevel) {
            this.lastKnownLevel = newLevel;
            this.onLevelUp(newLevel);
         }
      }
   }

   private void onLevelUp(int newLevel) {
      String msg = "Subiste al Nivel " + newLevel + " (" + ClientLevelSystem.formatDuration(this.config.getTotalPlayTimeMillis()) + " de uso)";
      this.appendSystemHistory("Nivel " + newLevel + " alcanzado! Tiempo total: " + ClientLevelSystem.formatDuration(this.config.getTotalPlayTimeMillis()));
      if (mc != null && mc.thePlayer != null && mc.theWorld != null) {
         ChatUtil.sendPrefixedChat("IRC", "§d¡" + msg + "!");
         try {
            NotificationManager.pushNotification("Augustus IRC", "Nivel " + newLevel + " desbloqueado", NotificationLevel.INFO);
         } catch (Throwable ignored) {
         }
      }
      if (this.config.isIrcEnabled()) {
         this.refreshLocalUserSnapshot();
         this.networkClient.sendPresenceNow(this.localUser);
      }
   }

   public void refreshLocalUserSnapshot() {
      Session session = mc != null ? mc.getSession() : null;
      String currentNick = session != null && session.getUsername() != null ? session.getUsername() : "Player";
      boolean hasLinked = !this.config.getLinkedOriginalNick().isEmpty();
      String origNick = hasLinked ? this.config.getLinkedOriginalNick() : currentNick;
      String uuid = hasLinked ? this.config.getLinkedUuid() : (session != null ? session.getPlayerID() : "");
      int level = ClientLevelSystem.levelForPlayTime(this.config.getTotalPlayTimeMillis());
      String context = this.resolveCurrentServerContext();

      if (this.localUser == null) {
         this.localUser = new IrcUserRecord(
            this.localNodeId,
            origNick,
            currentNick,
            uuid,
            hasLinked,
            level,
            this.config.getTotalPlayTimeMillis(),
            context,
            true
         );
      } else {
         this.localUser.updateFrom(origNick, currentNick, uuid, hasLinked, level, this.config.getTotalPlayTimeMillis(), context);
      }
   }

   private String resolveCurrentServerContext() {
      if (!this.config.isShareServerStatus() || mc == null) {
         return "Augustus";
      }
      if (mc.isIntegratedServerRunning() || mc.isSingleplayer()) {
         return "Singleplayer";
      }
      if (mc.getCurrentServerData() != null && mc.getCurrentServerData().serverIP != null) {
         return mc.getCurrentServerData().serverIP;
      }
      return "Menu";
   }

   // ---------------------------------------------------------------------------------------------
   // Requirement 1: Premium Minecraft Account Link & Automatic Original Nick Sync
   // ---------------------------------------------------------------------------------------------

   public static boolean isPremiumSession(Session session) {
      if (session == null || session.getUsername() == null || session.getUsername().isEmpty()) {
         return false;
      }
      AccountEntry entry = session.getAccountEntry();
      if (entry != null) {
         AccountLoginType t = entry.getLoginType();
         if (t == AccountLoginType.CRACKED || t == AccountLoginType.THE_ALTENING) {
            return false;
         }
         return isMicrosoftType(t);
      }
      if (EasyMcAuthenticator.currentSessionInfo != null && EasyMcAuthenticator.previousSession != session) {
         return false;
      }
      String token = session.getToken();
      if (token == null || token.length() < 20 || "0".equals(token)) {
         return false;
      }
      return !IrcUserRecord.normalizeUuid(session.getPlayerID()).isEmpty();
   }

   public static boolean isMicrosoftType(AccountLoginType type) {
      return type == AccountLoginType.MICROSOFT_EXTERNAL_BROWSER
         || type == AccountLoginType.MICROSOFT_DEVICE_CODE
         || type == AccountLoginType.MICROSOFT_CREDENTIALS
         || type == AccountLoginType.MICROSOFT_ACCESS_TOKEN;
   }

   public void onSessionApplied(Session session) {
      if (session == null) {
         return;
      }
      if (isPremiumSession(session)) {
         String nick = session.getUsername();
         String uuid = session.getPlayerID();
         String typeName = session.getAccountEntry() != null ? session.getAccountEntry().getLoginType().name() : "LAUNCHER_SESSION";

         this.cachedLinkedPremiumSession = session;
         boolean nickChanged = !nick.equals(this.config.getLinkedOriginalNick());
         this.config.setLinkedOriginalNick(nick);
         this.config.setLinkedUuid(uuid);
         this.config.setLinkedAccountType(typeName);
         this.linkStatusMessage = "Vinculada: " + nick;
         this.linkingInProgress = false;
         MinotarAvatarCache.getAvatar(nick, 64);
         if (nickChanged && Augustus.getInstance() != null && Augustus.getInstance().getConfigManager() != null) {
            Augustus.getInstance().getConfigManager().saveAllAsync();
         }
      }
      this.refreshLocalUserSnapshot();
      this.networkClient.sendPresenceNow(this.localUser);
   }

   public void linkAccountEntry(AccountEntry entry) {
      if (entry == null || !isMicrosoftType(entry.getLoginType())) {
         this.linkStatusMessage = "Selecciona una cuenta Microsoft Premium";
         return;
      }
      this.config.setLinkedOriginalNick(entry.getUsername());
      this.config.setLinkedAccountType(entry.getLoginType().name());
      this.config.setAutoUseOriginalNick(true);
      this.linkStatusMessage = "Autenticando " + entry.getUsername() + "...";
      this.linkingInProgress = true;
      MinotarAvatarCache.getAvatar(entry.getUsername(), 64);
      this.authenticateSavedMicrosoftEntryAsync(entry);
   }

   public void startInteractiveMicrosoftLink() {
      if (this.linkingInProgress) {
         return;
      }
      this.linkingInProgress = true;
      this.linkStatusMessage = "Abriendo navegador para vincular cuenta Microsoft...";
      CompletableFuture.runAsync(() -> {
         try {
            AccountAuthenticator.loginExternalBrowser();
         } finally {
            this.linkingInProgress = false;
         }
      });
   }

   public void clearLinkedPremium() {
      this.config.setLinkedOriginalNick("");
      this.config.setLinkedUuid("");
      this.config.setLinkedAccountType("");
      this.cachedLinkedPremiumSession = null;
      this.linkStatusMessage = "Cuenta desvinculada";
      this.refreshLocalUserSnapshot();
      this.networkClient.sendPresenceNow(this.localUser);
   }

   private void autoLinkAndRestoreOnStartup() {
      Session launchSession = mc != null ? mc.getSession() : null;
      if (isPremiumSession(launchSession)) {
         this.onSessionApplied(launchSession);
         return;
      }

      if (!this.config.isAutoUseOriginalNick()) {
         return;
      }

      AccountEntry candidate = this.findLinkedOrFirstMicrosoftAccount();
      if (candidate != null) {
         this.linkStatusMessage = "Sincronizando " + candidate.getUsername() + "...";
         this.authenticateSavedMicrosoftEntryAsync(candidate);
      } else if (!this.config.getLinkedOriginalNick().isEmpty() && mc != null) {
         this.applyFallbackLinkedSessionIfPlaceholder();
      }
   }

   /**
    * Ensures the linked Premium original nickname & session are active before joining a server or world
    * when {@code autoUseOriginalNick} is enabled.
    */
   public void ensureOriginalNickBeforeConnect() {
      if (!this.config.isAutoUseOriginalNick() || mc == null) {
         return;
      }

      Session current = mc.getSession();
      String linkedNick = this.config.getLinkedOriginalNick();
      if (linkedNick.isEmpty()) {
         AccountEntry candidate = this.findLinkedOrFirstMicrosoftAccount();
         if (candidate != null) {
            linkedNick = candidate.getUsername();
         }
      }
      if (linkedNick.isEmpty()) {
         return;
      }

      if (current != null && linkedNick.equals(current.getUsername()) && isPremiumSession(current)) {
         return;
      }

      if (this.cachedLinkedPremiumSession != null && isPremiumSession(this.cachedLinkedPremiumSession)) {
         mc.setSession(this.cachedLinkedPremiumSession);
         this.refreshLocalUserSnapshot();
         this.networkClient.sendPresenceNow(this.localUser);
         return;
      }

      this.applyFallbackLinkedSessionIfPlaceholder();
   }

   private void applyFallbackLinkedSessionIfPlaceholder() {
      if (mc == null || this.config.getLinkedOriginalNick().isEmpty()) {
         return;
      }
      Session cur = mc.getSession();
      // Only overwrite placeholder ("Player..." / token "0" / empty) or non-matching session when auto-use is enabled
      String linkedNick = this.config.getLinkedOriginalNick();
      if (cur == null || !linkedNick.equals(cur.getUsername())) {
         String uuid = this.config.getLinkedUuid().isEmpty() ? linkedNick : this.config.getLinkedUuid();
         String token = cur != null && cur.getToken() != null ? cur.getToken() : "0";
         mc.setSession(new Session(linkedNick, uuid, token, "mojang", null, cur != null ? cur.getAccountEntry() : null));
         this.refreshLocalUserSnapshot();
      }
   }

   private AccountEntry findLinkedOrFirstMicrosoftAccount() {
      if (AccountManagerScreen.accounts == null) {
         return null;
      }
      String linkedNick = this.config.getLinkedOriginalNick();
      AccountEntry firstMs = null;
      for (Object obj : AccountManagerScreen.accounts) {
         if (!(obj instanceof AccountEntry)) {
            continue;
         }
         AccountEntry entry = (AccountEntry)obj;
         if (!isMicrosoftType(entry.getLoginType())) {
            continue;
         }
         if (!linkedNick.isEmpty() && linkedNick.equalsIgnoreCase(entry.getUsername())) {
            return entry;
         }
         if (firstMs == null && entry.isWorking()) {
            firstMs = entry;
         }
      }
      return firstMs;
   }

   private void authenticateSavedMicrosoftEntryAsync(AccountEntry entry) {
      if (entry == null) {
         return;
      }
      CompletableFuture.runAsync(() -> {
         try {
            switch (entry.getLoginType()) {
               case MICROSOFT_EXTERNAL_BROWSER:
                  AccountAuthenticator.refreshExternalBrowserAccount(entry);
                  break;
               case MICROSOFT_CREDENTIALS:
                  AccountAuthenticator.refreshCredentialsAccount(entry);
                  break;
               case MICROSOFT_DEVICE_CODE:
                  AccountAuthenticator.refreshDeviceCodeAccount(entry);
                  break;
               case MICROSOFT_ACCESS_TOKEN:
                  AccountAuthenticator.loginWithSavedAccessToken(entry);
                  break;
               default:
                  break;
            }
         } catch (Throwable t) {
            this.linkStatusMessage = "Sin conexión para refrescar Microsoft";
         } finally {
            this.linkingInProgress = false;
         }
      });
   }

   public boolean isLinkedAccount(AccountEntry entry) {
      if (entry == null || this.config.getLinkedOriginalNick().isEmpty() || !isMicrosoftType(entry.getLoginType())) {
         return false;
      }
      return entry.getUsername().equalsIgnoreCase(this.config.getLinkedOriginalNick());
   }

   // ---------------------------------------------------------------------------------------------
   // Requirement 2 & 5: User Identification & Nametag / Tab Helpers
   // ---------------------------------------------------------------------------------------------

   public IrcUserRecord resolveUserForPlayer(EntityPlayer player) {
      if (player == null) {
         return null;
      }
      GameProfile profile = player.getGameProfile();
      String name = profile != null ? profile.getName() : player.getName();
      String uuid = profile != null && profile.getId() != null ? profile.getId().toString() : "";
      return this.resolveUserByNameOrUuid(name, uuid);
   }

   public IrcUserRecord resolveUserByNameOrUuid(String gameNick, String uuid) {
      if (!this.config.isIrcEnabled()) {
         return null;
      }
      if (this.localUser != null && this.localUser.matchesPlayer(gameNick, uuid)) {
         return this.localUser;
      }
      for (IrcUserRecord user : this.remoteUsers.values()) {
         if (user.matchesPlayer(gameNick, uuid)) {
            return user;
         }
      }
      return null;
   }

   public List<IrcUserRecord> getOnlineUsersSorted() {
      List<IrcUserRecord> list = new ArrayList<IrcUserRecord>();
      if (this.localUser != null) {
         list.add(this.localUser);
      }
      list.addAll(this.remoteUsers.values());
      Collections.sort(list, new Comparator<IrcUserRecord>() {
         @Override
         public int compare(IrcUserRecord a, IrcUserRecord b) {
            if (a.isLocalUser() != b.isLocalUser()) {
               return a.isLocalUser() ? -1 : 1;
            }
            boolean aFriend = IrcManager.this.config.isIrcFriend(a.getDisplayOriginalNick());
            boolean bFriend = IrcManager.this.config.isIrcFriend(b.getDisplayOriginalNick());
            if (aFriend != bFriend) {
               return aFriend ? -1 : 1;
            }
            int lvlCmp = Integer.compare(b.getLevel(), a.getLevel());
            if (lvlCmp != 0) {
               return lvlCmp;
            }
            return a.getDisplayOriginalNick().compareToIgnoreCase(b.getDisplayOriginalNick());
         }
      });
      return list;
   }

   public int getOnlineUserCount() {
      return (this.localUser != null ? 1 : 0) + this.remoteUsers.size();
   }

   public IrcUserRecord resolveRemoteUserByAnyNick(String query) {
      if (query == null || query.trim().isEmpty()) {
         return null;
      }
      for (IrcUserRecord user : this.remoteUsers.values()) {
         if (user.matchesAnyNick(query)) {
            return user;
         }
      }
      return null;
   }

   public IrcUserRecord resolveOnlineFriend(String friendName) {
      if (friendName == null || friendName.trim().isEmpty()) {
         return null;
      }
      for (IrcUserRecord user : this.remoteUsers.values()) {
         if (user.matchesAnyNick(friendName)) {
            return user;
         }
      }
      return null;
   }

   public boolean isIrcFriendMatch(String gameNick, String uuid) {
      if (gameNick == null || gameNick.trim().isEmpty()) {
         return false;
      }
      if (this.config.isIrcFriend(gameNick)) {
         return true;
      }
      if (this.config.isIrcEnabled() && this.config.isAutoFriendIrcFriends()) {
         IrcUserRecord user = this.resolveUserByNameOrUuid(gameNick, uuid);
         if (user != null && !user.isLocalUser()) {
            return this.config.isIrcFriend(user.getDisplayOriginalNick())
               || this.config.isIrcFriend(user.getCurrentNick());
         }
      }
      return false;
   }

   public boolean addIrcFriend(String nameOrNick) {
      if (nameOrNick == null || nameOrNick.trim().isEmpty()) {
         return false;
      }
      String resolved = nameOrNick.trim();
      IrcUserRecord remote = this.resolveRemoteUserByAnyNick(resolved);
      if (remote != null) {
         resolved = remote.getDisplayOriginalNick();
      }
      boolean added = this.config.addIrcFriend(resolved);
      if (added && Augustus.getInstance() != null && Augustus.getInstance().getConfigManager() != null) {
         Augustus.getInstance().getConfigManager().saveAllAsync();
      }
      return added;
   }

   public boolean removeIrcFriend(String nameOrNick) {
      if (nameOrNick == null || nameOrNick.trim().isEmpty()) {
         return false;
      }
      boolean removed = this.config.removeIrcFriend(nameOrNick.trim());
      if (!removed) {
         IrcUserRecord remote = this.resolveRemoteUserByAnyNick(nameOrNick);
         if (remote != null) {
            removed = this.config.removeIrcFriend(remote.getDisplayOriginalNick())
               || this.config.removeIrcFriend(remote.getCurrentNick());
         }
      }
      if (removed && Augustus.getInstance() != null && Augustus.getInstance().getConfigManager() != null) {
         Augustus.getInstance().getConfigManager().saveAllAsync();
      }
      return removed;
   }

   void upsertRemoteUser(
         String nodeId, String orig, String cur, String uuid, boolean prem, int level, long playMs, String server, String ircNick) {
      if (nodeId == null || nodeId.isEmpty() || nodeId.equals(this.localNodeId)) {
         return;
      }
      IrcUserRecord existing = this.remoteUsers.get(nodeId);
      if (existing == null) {
         IrcUserRecord created = new IrcUserRecord(nodeId, orig, cur, uuid, prem, level, playMs, server, false);
         if (ircNick != null && !ircNick.isEmpty()) {
            created.setIrcNick(ircNick);
         }
         this.remoteUsers.put(nodeId, created);
         final String avatarNick = created.getDisplayOriginalNick();
         if (!avatarNick.isEmpty()) {
            Runnable loadAvatar = () -> {
               try {
                  MinotarAvatarCache.getAvatar(avatarNick, 40);
               } catch (Throwable ignored) {
               }
            };
            if (mc != null && mc.isCallingFromMinecraftThread()) {
               loadAvatar.run();
            } else if (mc != null) {
               PacketThreadUtil.runOnMainThreadImmediate(loadAvatar);
            }
         }
         if (this.config.isFriendJoinNotifications()
               && (this.config.isIrcFriend(created.getDisplayOriginalNick()) || this.config.isIrcFriend(created.getCurrentNick()))) {
            this.notifyFriendOnline(created);
         }
      } else {
         existing.updateFrom(orig, cur, uuid, prem, level, playMs, server);
         if (ircNick != null && !ircNick.isEmpty()) {
            existing.setIrcNick(ircNick);
         }
      }
   }

   private void notifyFriendOnline(final IrcUserRecord friend) {
      final String line = "§a§lFriend §8» §f" + friend.getDisplayOriginalNick() + " §7conectado en §d" + friend.getServerContext();
      this.appendSystemHistory(friend.getDisplayOriginalNick() + " (amigo) conectado en " + friend.getServerContext());
      Runnable task = () -> {
         if (mc != null && mc.thePlayer != null && mc.ingameGUI != null && mc.ingameGUI.getChatGUI() != null) {
            mc.ingameGUI.getChatGUI().printIrcChatMessage(ChatUtil.parseChatComponent(line));
         }
         try {
            NotificationManager.pushNotification(
               "Amigo conectado",
               friend.getDisplayOriginalNick() + " (" + friend.getServerContext() + ")",
               NotificationLevel.INFO
            );
         } catch (Throwable ignored) {
         }
      };
      if (mc != null && mc.isCallingFromMinecraftThread()) {
         task.run();
      } else if (mc != null) {
         PacketThreadUtil.runOnMainThreadImmediate(task);
      }
   }

   void removeRemoteUser(String nodeId) {
      if (nodeId != null) {
         this.remoteUsers.remove(nodeId);
      }
   }

   void clearRemoteUsers() {
      this.remoteUsers.clear();
   }

   IrcUserRecord getRemoteUser(String nodeId) {
      return this.remoteUsers.get(nodeId);
   }

   // ---------------------------------------------------------------------------------------------
   // Requirement 3: Exclusive Augustus IRC Chat
   // ---------------------------------------------------------------------------------------------

   public List<IrcChatMessage> getChatHistory() {
      return this.chatHistory;
   }

   public List<IrcChatMessage> getChatMessagesForConversation(String peerNickOrNull) {
      List<IrcChatMessage> filtered = new ArrayList<IrcChatMessage>();
      boolean wantDm = peerNickOrNull != null && !peerNickOrNull.trim().isEmpty();
      for (IrcChatMessage msg : this.chatHistory) {
         if (wantDm) {
            if (msg.isPrivateMessage() && msg.belongsToConversation(peerNickOrNull)) {
               filtered.add(msg);
            }
         } else {
            filtered.add(msg);
         }
      }
      return filtered;
   }

   public String getLastPrivatePeer() {
      return this.lastPrivatePeer;
   }

   public boolean sendIrcChat(String rawMessage) {
      if (rawMessage == null) {
         return false;
      }
      String msg = rawMessage.trim();
      if (msg.isEmpty()) {
         return false;
      }
      if (!this.config.isIrcEnabled()) {
         this.appendSystemHistory("El IRC está desactivado.");
         return false;
      }
      if (isCommandMessage(msg)) {
         this.rejectCommandInIrcChat();
         return false;
      }

      this.refreshLocalUserSnapshot();
      IrcUserRecord local = this.localUser;
      IrcChatMessage outgoing = new IrcChatMessage(
         System.currentTimeMillis(),
         local.getDisplayOriginalNick(),
         local.getLevel(),
         local.isPremiumLinked(),
         msg,
         false
      );
      this.recordChatMessage(outgoing, true);
      if (!this.networkClient.sendChat(local, msg)) {
         this.appendSystemHistory("Aún conectando al servidor IRC global...");
      }
      return true;
   }

   public boolean sendPrivateChat(String targetQuery, String rawMessage) {
      if (targetQuery == null || targetQuery.trim().isEmpty() || rawMessage == null || rawMessage.trim().isEmpty()) {
         return false;
      }
      if (!this.config.isIrcEnabled()) {
         this.appendSystemHistory("El IRC está desactivado.");
         return false;
      }
      if (isCommandMessage(rawMessage)) {
         this.rejectCommandInIrcChat();
         return false;
      }

      IrcUserRecord target = this.resolveRemoteUserByAnyNick(targetQuery);
      if (target == null) {
         String notice = "Usuario '" + targetQuery.trim() + "' no está conectado al IRC de Augustus.";
         this.appendSystemHistory(notice);
         if (mc != null && mc.thePlayer != null) {
            ChatUtil.sendPrefixedChat("IRC", "§c" + notice);
         }
         return false;
      }

      this.refreshLocalUserSnapshot();
      IrcUserRecord local = this.localUser;
      String targetNick = target.getDisplayOriginalNick();
      String clean = rawMessage.trim();
      this.lastPrivatePeer = targetNick;

      IrcChatMessage outgoing = new IrcChatMessage(
         System.currentTimeMillis(),
         local.getDisplayOriginalNick(),
         local.getLevel(),
         local.isPremiumLinked(),
         clean,
         false,
         true,
         true,
         targetNick
      );
      this.recordChatMessage(outgoing, true);
      this.networkClient.sendPrivateChat(local, target, clean);
      return true;
   }

   public boolean replyLastPrivateChat(String rawMessage) {
      if (this.lastPrivatePeer == null || this.lastPrivatePeer.isEmpty()) {
         if (mc != null && mc.thePlayer != null) {
            ChatUtil.sendPrefixedChat("IRC", "§cNo tienes mensajes privados recientes para responder.");
         }
         return false;
      }
      return this.sendPrivateChat(this.lastPrivatePeer, rawMessage);
   }

   void onIncomingRemoteMessage(IrcChatMessage msg) {
      this.recordChatMessage(msg, this.config.isShowIrcInGlobalChat() || this.config.isExclusiveChatMode());
   }

   void onIncomingPrivateMessage(final IrcChatMessage msg) {
      this.lastPrivatePeer = msg.getSenderOriginalNick();
      this.recordChatMessage(msg, true);
      if (mc != null && !(mc.currentScreen instanceof net.augustus.ui.menu.ClientTabContainerScreen)) {
         Runnable task = () -> {
            try {
               NotificationManager.pushNotification(
                  "DM de " + msg.getSenderOriginalNick(),
                  msg.getContent(),
                  NotificationLevel.INFO
               );
            } catch (Throwable ignored) {
            }
         };
         if (mc.isCallingFromMinecraftThread()) {
            task.run();
         } else {
            PacketThreadUtil.runOnMainThreadImmediate(task);
         }
      }
   }

   /**
    * True when the text is a client or server command and must never be posted to IRC chat.
    * Central guard used by public IRC messages and private messages, so the in-game exclusive
    * chat, the IRC menu tab and Spotlight DMs all reject commands the same way.
    */
   public static boolean isCommandMessage(String rawMessage) {
      if (rawMessage == null) {
         return false;
      }
      String msg = rawMessage.trim();
      if (msg.isEmpty()) {
         return false;
      }
      if (msg.startsWith("/")) {
         return true;
      }
      try {
         Augustus augustus = Augustus.getInstance();
         if (augustus != null && augustus.getModuleManager() != null
               && augustus.getModuleManager().clientSettings != null) {
            String prefix = augustus.getModuleManager().clientSettings.commandPrefixes.getSelectedValue();
            if (prefix != null && !prefix.isEmpty() && msg.startsWith(prefix)) {
               return true;
            }
         }
      } catch (Throwable ignored) {
      }
      return false;
   }

   private void rejectCommandInIrcChat() {
      String notice = "Los comandos no se pueden enviar por el chat IRC. Usa el chat normal.";
      this.appendSystemHistory(notice);
      if (mc != null && mc.thePlayer != null) {
         ChatUtil.sendPrefixedChat("IRC", "§c" + notice);
      }
   }

   private void appendSystemHistory(String text) {
      IrcChatMessage notice = new IrcChatMessage(System.currentTimeMillis(), "Augustus", this.getCurrentLevel(), true, text, true);
      this.recordChatMessage(notice, false);
   }

   private void recordChatMessage(IrcChatMessage msg, boolean printToInGameChat) {
      this.chatHistory.add(msg);
      while (this.chatHistory.size() > MAX_HISTORY) {
         this.chatHistory.remove(0);
      }

      if (printToInGameChat && mc != null && mc.ingameGUI != null && mc.ingameGUI.getChatGUI() != null) {
         final String line = formatExclusiveChatLine(msg);
         Runnable task = () -> {
            if (mc != null && mc.ingameGUI != null && mc.ingameGUI.getChatGUI() != null) {
               IChatComponent component = ChatUtil.parseChatComponent(line);
               mc.ingameGUI.getChatGUI().printIrcChatMessage(component);
            }
         };
         if (mc.isCallingFromMinecraftThread()) {
            task.run();
         } else {
            PacketThreadUtil.runOnMainThreadImmediate(task);
         }
      }
   }

   public static String formatExclusiveChatLine(IrcChatMessage msg) {
      String levelColor = ClientLevelSystem.minecraftColorCode(msg.getSenderLevel());
      if (msg.isSystemMessage()) {
         return "§5§lA §8» §d" + msg.getContent();
      }
      if (msg.isPrivateMessage()) {
         if (msg.isOutgoing()) {
            return "§d§lPM §7-> §f" + msg.getPeerNick() + " §8» §7" + msg.getContent();
         }
         return "§d§lPM §7<- §8[" + levelColor + "Lv." + msg.getSenderLevel() + "§8] §f" + msg.getSenderOriginalNick() + " §8» §f" + msg.getContent();
      }
      // Exclusively shows the Augustus user's original nickname and level (no server tags, alts or clutter).
      return "§5§lIRC §8[" + levelColor + "Lv." + msg.getSenderLevel() + "§8] §f" + msg.getSenderOriginalNick() + " §8» §7" + msg.getContent();
   }

   // ---------------------------------------------------------------------------------------------
   // Accessors & Settings Sync
   // ---------------------------------------------------------------------------------------------

   public int getCurrentLevel() {
      return ClientLevelSystem.levelForPlayTime(this.config.getTotalPlayTimeMillis());
   }

   public long getPlayTimeMillis() {
      return this.config.getTotalPlayTimeMillis();
   }

   public String getConnectionStateLabel() {
      if (!this.config.isIrcEnabled()) {
         return "Desactivado";
      }
      return this.networkClient.getState().getLabel();
   }

   public Color getConnectionStatusColor() {
      switch (this.networkClient.getState()) {
         case CONNECTED_EXTERNAL:
         case CONNECTED_HUB_HOST:
         case CONNECTED_HUB_PEER:
            return new Color(74, 222, 128);
         case CONNECTING:
            return Color.ORANGE;
         default:
            return new Color(248, 113, 113);
      }
   }

   public String getActiveServerLabel() {
      return this.networkClient.getActiveServerLabel();
   }

   public String getLinkStatusMessage() {
      if (!this.linkStatusMessage.isEmpty()) {
         return this.linkStatusMessage;
      }
      if (!this.config.getLinkedOriginalNick().isEmpty()) {
         return "Vinculada: " + this.config.getLinkedOriginalNick();
      }
      return "Sin cuenta Premium vinculada";
   }

   public boolean isLinkingInProgress() {
      return this.linkingInProgress;
   }

   public void setEnabled(boolean enabled) {
      this.config.setIrcEnabled(enabled);
      if (enabled) {
         this.refreshLocalUserSnapshot();
         this.networkClient.start();
      } else {
         this.networkClient.stop();
         this.remoteUsers.clear();
      }
   }

   public void reconnect() {
      this.refreshLocalUserSnapshot();
      if (this.config.isIrcEnabled()) {
         this.networkClient.restart();
      } else {
         this.setEnabled(true);
      }
   }
}
