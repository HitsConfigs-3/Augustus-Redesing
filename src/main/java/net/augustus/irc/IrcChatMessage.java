package net.augustus.irc;

/**
 * Immutable snapshot of one message in the exclusive Augustus IRC feed (global or private DM).
 */
public final class IrcChatMessage {
   private final long timestampMillis;
   private final String senderOriginalNick;
   private final int senderLevel;
   private final boolean senderPremium;
   private final String content;
   private final boolean systemMessage;
   private final boolean privateMessage;
   private final boolean outgoing;
   private final String peerNick;

   public IrcChatMessage(
      long timestampMillis,
      String senderOriginalNick,
      int senderLevel,
      boolean senderPremium,
      String content,
      boolean systemMessage
   ) {
      this(timestampMillis, senderOriginalNick, senderLevel, senderPremium, content, systemMessage, false, false, "");
   }

   public IrcChatMessage(
      long timestampMillis,
      String senderOriginalNick,
      int senderLevel,
      boolean senderPremium,
      String content,
      boolean systemMessage,
      boolean privateMessage,
      boolean outgoing,
      String peerNick
   ) {
      this.timestampMillis = timestampMillis;
      this.senderOriginalNick = senderOriginalNick == null ? "Augustus" : senderOriginalNick;
      this.senderLevel = Math.max(1, senderLevel);
      this.senderPremium = senderPremium;
      this.content = content == null ? "" : content;
      this.systemMessage = systemMessage;
      this.privateMessage = privateMessage;
      this.outgoing = outgoing;
      this.peerNick = peerNick == null ? "" : peerNick;
   }

   public long getTimestampMillis() {
      return this.timestampMillis;
   }

   public String getSenderOriginalNick() {
      return this.senderOriginalNick;
   }

   public int getSenderLevel() {
      return this.senderLevel;
   }

   public boolean isSenderPremium() {
      return this.senderPremium;
   }

   public String getContent() {
      return this.content;
   }

   public boolean isSystemMessage() {
      return this.systemMessage;
   }

   public boolean isPrivateMessage() {
      return this.privateMessage;
   }

   public boolean isOutgoing() {
      return this.outgoing;
   }

   public String getPeerNick() {
      return this.peerNick;
   }

   public boolean belongsToConversation(String otherNick) {
      if (!this.privateMessage || otherNick == null || otherNick.isEmpty()) {
         return false;
      }
      return this.peerNick.equalsIgnoreCase(otherNick) || this.senderOriginalNick.equalsIgnoreCase(otherNick);
   }
}
