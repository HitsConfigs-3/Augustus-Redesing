package net.augustus.irc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.augustus.config.JsonConfigFile;

/**
 * Persistent configuration and client usage-time storage for the Augustus IRC system.
 */
public class IrcConfigFile extends JsonConfigFile {
   public static final String DEFAULT_PUBLIC_IRC_HOST = "irc.rizon.net";
   public static final int DEFAULT_PUBLIC_IRC_PORT = 6697;
   public static final boolean DEFAULT_PUBLIC_IRC_TLS = true;
   private static final int CURRENT_CONFIG_VERSION = 2;

   private int configVersion = CURRENT_CONFIG_VERSION;
   private boolean ircEnabled = true;
   private boolean autoUseOriginalNick = true;
   private String linkedOriginalNick = "";
   private String linkedUuid = "";
   private String linkedAccountType = "";
   private long totalPlayTimeMillis = 0L;
   private boolean exclusiveChatMode = false;
   private boolean showIrcInGlobalChat = true;
   private boolean showLogoOnNametags = true;
   private boolean showOriginalNickOnNametags = true;
   private boolean showLevelOnNametags = true;
   private boolean showOwnNametagLogo = true;
   private boolean showTabBadges = true;
   private boolean shareServerStatus = true;
   private boolean autoFriendIrcFriends = true;
   private boolean friendJoinNotifications = true;
   private final Set<String> ircFriends = new LinkedHashSet<String>();
   private String transportMode = "Auto";
   private String ircHost = DEFAULT_PUBLIC_IRC_HOST;
   private int ircPort = DEFAULT_PUBLIC_IRC_PORT;
   private boolean ircUseTls = DEFAULT_PUBLIC_IRC_TLS;
   private String ircChannel = "#augustus-redesing";
   private String ircPassword = "";
   private int localHubPort = 26877;

   @Override
   public Class getJsonType() {
      return JsonObject.class;
   }

   @Override
   public String getSubDirectory() {
      return "settings";
   }

   @Override
   public String getName() {
      return "Irc";
   }

   @Override
   public boolean markLoadedEvenIfEmpty() {
      return true;
   }

   @Override
   public boolean alwaysReserializeOnSave() {
      return true;
   }

   @Override
   public JsonElement serialize() {
      JsonObject json = new JsonObject();
      json.addProperty("ConfigVersion", this.configVersion);
      json.addProperty("IrcEnabled", this.ircEnabled);
      json.addProperty("AutoUseOriginalNick", this.autoUseOriginalNick);
      json.addProperty("LinkedOriginalNick", this.linkedOriginalNick);
      json.addProperty("LinkedUuid", this.linkedUuid);
      json.addProperty("LinkedAccountType", this.linkedAccountType);
      json.addProperty("TotalPlayTimeMillis", this.totalPlayTimeMillis);
      json.addProperty("ExclusiveChatMode", this.exclusiveChatMode);
      json.addProperty("ShowIrcInGlobalChat", this.showIrcInGlobalChat);
      json.addProperty("ShowLogoOnNametags", this.showLogoOnNametags);
      json.addProperty("ShowOriginalNickOnNametags", this.showOriginalNickOnNametags);
      json.addProperty("ShowLevelOnNametags", this.showLevelOnNametags);
      json.addProperty("ShowOwnNametagLogo", this.showOwnNametagLogo);
      json.addProperty("ShowTabBadges", this.showTabBadges);
      json.addProperty("ShareServerStatus", this.shareServerStatus);
      json.addProperty("AutoFriendIrcFriends", this.autoFriendIrcFriends);
      json.addProperty("FriendJoinNotifications", this.friendJoinNotifications);
      JsonArray friendsArr = new JsonArray();
      synchronized (this.ircFriends) {
         for (String friend : this.ircFriends) {
            friendsArr.add(friend);
         }
      }
      json.add("IrcFriends", friendsArr);
      json.addProperty("TransportMode", this.transportMode);
      json.addProperty("IrcHost", this.ircHost);
      json.addProperty("IrcPort", this.ircPort);
      json.addProperty("IrcUseTls", this.ircUseTls);
      json.addProperty("IrcChannel", this.ircChannel);
      json.addProperty("IrcPassword", this.ircPassword);
      json.addProperty("LocalHubPort", this.localHubPort);
      return json;
   }

   @Override
   public void deserialize(JsonElement elem) {
      if (elem == null || !elem.isJsonObject()) {
         return;
      }
      JsonObject json = elem.getAsJsonObject();
      int loadedVersion = getInt(json, "ConfigVersion", 1);
      this.ircEnabled = getBool(json, "IrcEnabled", this.ircEnabled);
      this.autoUseOriginalNick = getBool(json, "AutoUseOriginalNick", this.autoUseOriginalNick);
      this.linkedOriginalNick = getString(json, "LinkedOriginalNick", this.linkedOriginalNick);
      this.linkedUuid = getString(json, "LinkedUuid", this.linkedUuid);
      this.linkedAccountType = getString(json, "LinkedAccountType", this.linkedAccountType);
      this.totalPlayTimeMillis = Math.max(0L, getLong(json, "TotalPlayTimeMillis", this.totalPlayTimeMillis));
      // Chat always starts in Global: the IRC exclusive mode is a per-session choice, so a value left on
      // in the file must not make the next world default to writing in IRC.
      this.exclusiveChatMode = false;
      this.showIrcInGlobalChat = getBool(json, "ShowIrcInGlobalChat", this.showIrcInGlobalChat);
      this.showLogoOnNametags = getBool(json, "ShowLogoOnNametags", this.showLogoOnNametags);
      this.showOriginalNickOnNametags = getBool(json, "ShowOriginalNickOnNametags", this.showOriginalNickOnNametags);
      this.showLevelOnNametags = getBool(json, "ShowLevelOnNametags", this.showLevelOnNametags);
      this.showOwnNametagLogo = getBool(json, "ShowOwnNametagLogo", this.showOwnNametagLogo);
      this.showTabBadges = getBool(json, "ShowTabBadges", this.showTabBadges);
      this.shareServerStatus = getBool(json, "ShareServerStatus", this.shareServerStatus);
      this.autoFriendIrcFriends = getBool(json, "AutoFriendIrcFriends", this.autoFriendIrcFriends);
      this.friendJoinNotifications = getBool(json, "FriendJoinNotifications", this.friendJoinNotifications);
      synchronized (this.ircFriends) {
         this.ircFriends.clear();
         if (json.has("IrcFriends") && json.get("IrcFriends").isJsonArray()) {
            for (JsonElement item : json.getAsJsonArray("IrcFriends")) {
               if (item != null && item.isJsonPrimitive()) {
                  String name = item.getAsString().trim();
                  if (!name.isEmpty()) {
                     this.ircFriends.add(name);
                  }
               }
            }
         }
      }
      this.transportMode = getString(json, "TransportMode", this.transportMode);
      this.ircHost = getString(json, "IrcHost", this.ircHost);
      this.ircPort = getInt(json, "IrcPort", this.ircPort);
      this.ircUseTls = getBool(json, "IrcUseTls", this.ircUseTls);
      this.ircChannel = getString(json, "IrcChannel", this.ircChannel);
      this.ircPassword = getString(json, "IrcPassword", this.ircPassword);
      this.localHubPort = getInt(json, "LocalHubPort", this.localHubPort);

      // Migrate v1 configs that had an empty ircHost (previously LAN-only) to the public IRC network
      if (loadedVersion < CURRENT_CONFIG_VERSION && (this.ircHost == null || this.ircHost.trim().isEmpty())
            && !"Local Hub".equalsIgnoreCase(this.transportMode)) {
         this.ircHost = DEFAULT_PUBLIC_IRC_HOST;
         this.ircPort = DEFAULT_PUBLIC_IRC_PORT;
         this.ircUseTls = DEFAULT_PUBLIC_IRC_TLS;
      }
      this.configVersion = CURRENT_CONFIG_VERSION;
   }

   private static boolean getBool(JsonObject json, String key, boolean fallback) {
      return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsBoolean() : fallback;
   }

   private static String getString(JsonObject json, String key, String fallback) {
      return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : fallback;
   }

   private static long getLong(JsonObject json, String key, long fallback) {
      try {
         return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsLong() : fallback;
      } catch (Exception ignored) {
         return fallback;
      }
   }

   private static int getInt(JsonObject json, String key, int fallback) {
      try {
         return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsInt() : fallback;
      } catch (Exception ignored) {
         return fallback;
      }
   }

   public boolean isIrcEnabled() {
      return this.ircEnabled;
   }

   public void setIrcEnabled(boolean ircEnabled) {
      this.ircEnabled = ircEnabled;
   }

   public boolean isAutoUseOriginalNick() {
      return this.autoUseOriginalNick;
   }

   public void setAutoUseOriginalNick(boolean autoUseOriginalNick) {
      this.autoUseOriginalNick = autoUseOriginalNick;
   }

   public String getLinkedOriginalNick() {
      return this.linkedOriginalNick;
   }

   public void setLinkedOriginalNick(String linkedOriginalNick) {
      this.linkedOriginalNick = linkedOriginalNick == null ? "" : linkedOriginalNick.trim();
   }

   public String getLinkedUuid() {
      return this.linkedUuid;
   }

   public void setLinkedUuid(String linkedUuid) {
      this.linkedUuid = linkedUuid == null ? "" : linkedUuid.trim();
   }

   public String getLinkedAccountType() {
      return this.linkedAccountType;
   }

   public void setLinkedAccountType(String linkedAccountType) {
      this.linkedAccountType = linkedAccountType == null ? "" : linkedAccountType.trim();
   }

   public long getTotalPlayTimeMillis() {
      return this.totalPlayTimeMillis;
   }

   public void setTotalPlayTimeMillis(long totalPlayTimeMillis) {
      this.totalPlayTimeMillis = Math.max(0L, totalPlayTimeMillis);
   }

   public synchronized void addPlayTimeMillis(long delta) {
      if (delta > 0L) {
         this.totalPlayTimeMillis += delta;
      }
   }

   public boolean isExclusiveChatMode() {
      return this.exclusiveChatMode;
   }

   public void setExclusiveChatMode(boolean exclusiveChatMode) {
      this.exclusiveChatMode = exclusiveChatMode;
   }

   public boolean isShowIrcInGlobalChat() {
      return this.showIrcInGlobalChat;
   }

   public void setShowIrcInGlobalChat(boolean showIrcInGlobalChat) {
      this.showIrcInGlobalChat = showIrcInGlobalChat;
   }

   public boolean isShowLogoOnNametags() {
      return this.showLogoOnNametags;
   }

   public void setShowLogoOnNametags(boolean showLogoOnNametags) {
      this.showLogoOnNametags = showLogoOnNametags;
   }

   public boolean isShowOriginalNickOnNametags() {
      return this.showOriginalNickOnNametags;
   }

   public void setShowOriginalNickOnNametags(boolean showOriginalNickOnNametags) {
      this.showOriginalNickOnNametags = showOriginalNickOnNametags;
   }

   public boolean isShowLevelOnNametags() {
      return this.showLevelOnNametags;
   }

   public void setShowLevelOnNametags(boolean showLevelOnNametags) {
      this.showLevelOnNametags = showLevelOnNametags;
   }

   public boolean isShowOwnNametagLogo() {
      return this.showOwnNametagLogo;
   }

   public void setShowOwnNametagLogo(boolean showOwnNametagLogo) {
      this.showOwnNametagLogo = showOwnNametagLogo;
   }

   public boolean isShowTabBadges() {
      return this.showTabBadges;
   }

   public void setShowTabBadges(boolean showTabBadges) {
      this.showTabBadges = showTabBadges;
   }

   public boolean isShareServerStatus() {
      return this.shareServerStatus;
   }

   public void setShareServerStatus(boolean shareServerStatus) {
      this.shareServerStatus = shareServerStatus;
   }

   public String getTransportMode() {
      return this.transportMode;
   }

   public void setTransportMode(String transportMode) {
      this.transportMode = transportMode == null ? "Auto" : transportMode;
   }

   public String getIrcHost() {
      return this.ircHost;
   }

   public void setIrcHost(String ircHost) {
      this.ircHost = ircHost == null ? "" : ircHost.trim();
   }

   public int getIrcPort() {
      return this.ircPort;
   }

   public void setIrcPort(int ircPort) {
      this.ircPort = ircPort > 0 && ircPort <= 65535 ? ircPort : 6667;
   }

   public boolean isIrcUseTls() {
      return this.ircUseTls;
   }

   public void setIrcUseTls(boolean ircUseTls) {
      this.ircUseTls = ircUseTls;
   }

   public String getIrcChannel() {
      return this.ircChannel;
   }

   public void setIrcChannel(String ircChannel) {
      if (ircChannel == null || ircChannel.trim().isEmpty()) {
         this.ircChannel = "#augustus-redesing";
      } else {
         String clean = ircChannel.trim();
         this.ircChannel = clean.startsWith("#") ? clean : ("#" + clean);
      }
   }

   public String getIrcPassword() {
      return this.ircPassword;
   }

   public void setIrcPassword(String ircPassword) {
      this.ircPassword = ircPassword == null ? "" : ircPassword;
   }

   public int getLocalHubPort() {
      return this.localHubPort;
   }

   public void setLocalHubPort(int localHubPort) {
      this.localHubPort = localHubPort > 1024 && localHubPort <= 65535 ? localHubPort : 26877;
   }

   public boolean isAutoFriendIrcFriends() {
      return this.autoFriendIrcFriends;
   }

   public void setAutoFriendIrcFriends(boolean autoFriendIrcFriends) {
      this.autoFriendIrcFriends = autoFriendIrcFriends;
   }

   public boolean isFriendJoinNotifications() {
      return this.friendJoinNotifications;
   }

   public void setFriendJoinNotifications(boolean friendJoinNotifications) {
      this.friendJoinNotifications = friendJoinNotifications;
   }

   public List<String> getIrcFriends() {
      synchronized (this.ircFriends) {
         return new ArrayList<String>(this.ircFriends);
      }
   }

   public boolean isIrcFriend(String name) {
      if (name == null || name.trim().isEmpty()) {
         return false;
      }
      String clean = name.trim();
      synchronized (this.ircFriends) {
         for (String existing : this.ircFriends) {
            if (existing.equalsIgnoreCase(clean)) {
               return true;
            }
         }
      }
      return false;
   }

   public boolean addIrcFriend(String name) {
      if (name == null || name.trim().isEmpty()) {
         return false;
      }
      String clean = name.trim();
      synchronized (this.ircFriends) {
         for (String existing : this.ircFriends) {
            if (existing.equalsIgnoreCase(clean)) {
               return false;
            }
         }
         this.ircFriends.add(clean);
         return true;
      }
   }

   public boolean removeIrcFriend(String name) {
      if (name == null || name.trim().isEmpty()) {
         return false;
      }
      String clean = name.trim();
      synchronized (this.ircFriends) {
         String toRemove = null;
         for (String existing : this.ircFriends) {
            if (existing.equalsIgnoreCase(clean)) {
               toRemove = existing;
               break;
            }
         }
         return toRemove != null && this.ircFriends.remove(toRemove);
      }
   }

   public void clearIrcFriends() {
      synchronized (this.ircFriends) {
         this.ircFriends.clear();
      }
   }
}
