package net.augustus.commands.impl;

import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.commands.Command;
import net.augustus.irc.IrcManager;
import net.augustus.irc.IrcUserRecord;
import net.augustus.utils.TextFormatUtil;
import net.minecraft.client.network.NetworkPlayerInfo;

public class FriendCommand extends Command {

   public FriendCommand() {
      super("friend");
   }

   @Override
   public void commandAction(String[] args, String rawMessage) {
      IrcManager irc = IrcManager.getInstance();
      if (args.length == 2 && "list".equalsIgnoreCase(args[1])) {
         List<String> ircFriends = irc.getConfig().getIrcFriends();
         this.sendChat("§dAmigos de Augustus IRC (" + ircFriends.size() + ") §7| En sesión (" + ClientManagers.moduleManager.midClick.friends.size() + "):");
         for (String friend : ircFriends) {
            IrcUserRecord online = irc.resolveOnlineFriend(friend);
            if (online != null) {
               this.sendChat("§a● §f" + friend + " §8(§d" + online.getServerContext() + "§8)");
            } else {
               this.sendChat("§7○ §8" + friend + " §7(Offline)");
            }
         }
         for (Object localObj : ClientManagers.moduleManager.midClick.friends) {
            String localName = String.valueOf(localObj);
            if (!irc.getConfig().isIrcFriend(localName)) {
               this.sendChat("§2• §f" + localName + " §8(Local)");
            }
         }
         return;
      }

      if (args.length != 3) {
         if (args.length == 2 && args[1].equalsIgnoreCase("removeall")) {
            ClientManagers.moduleManager.midClick.clearAllFriends();
            this.sendChat("Removed all local and IRC friends successfully.");
         } else {
            this.sendUsageMessage();
         }
         return;
      }

      String str3 = args[2];
      if (!TextFormatUtil.isCleanPlayerName(str3)) {
         this.sendChat("Invalid name");
         return;
      }

      if ("add".equalsIgnoreCase(args[1]) || "permaAdd".equalsIgnoreCase(args[1])) {
         boolean isLocal = ClientManagers.moduleManager.midClick.friends.contains(str3);
         boolean isIrc = irc.getConfig().isIrcFriend(str3);
         if (isLocal && (!"permaAdd".equalsIgnoreCase(args[1]) || isIrc)) {
            this.sendChat("Player §c" + str3 + "§7 is already your friend.");
            return;
         }

         boolean foundOnServer = false;
         if (mc.thePlayer != null && mc.thePlayer.sendQueue != null) {
            for (NetworkPlayerInfo networkPlayerInfo : (Iterable<NetworkPlayerInfo>)(mc.thePlayer.sendQueue.getPlayerInfoMap())) {
               String name = networkPlayerInfo.getGameProfile().getName();
               if (!name.equals(mc.thePlayer.getGameProfile().getName()) && str3.equalsIgnoreCase(name)) {
                  ClientManagers.moduleManager.midClick.friends.add(name);
                  if ("permaAdd".equalsIgnoreCase(args[1])) {
                     ClientManagers.moduleManager.midClick.saveFriend(name);
                     irc.addIrcFriend(name);
                  }
                  this.sendChat("Player §c" + name + "§7 successfully added.");
                  foundOnServer = true;
                  break;
               }
            }
         }

         if (!foundOnServer) {
            IrcUserRecord ircUser = irc.resolveRemoteUserByAnyNick(str3);
            String targetName = ircUser != null ? ircUser.getDisplayOriginalNick() : str3;
            boolean addedIrc = irc.addIrcFriend(targetName);
            ClientManagers.moduleManager.midClick.friends.add(targetName);
            if ("permaAdd".equalsIgnoreCase(args[1])) {
               ClientManagers.moduleManager.midClick.saveFriend(targetName);
            }
            if (ircUser != null) {
               this.sendChat("Amigo de Augustus IRC §d" + targetName + "§7 agregado (§aOnline en " + ircUser.getServerContext() + "§7).");
            } else if (addedIrc) {
               this.sendChat("Amigo §d" + targetName + "§7 agregado a Augustus Friends (se detectará automáticamente en IRC/partida).");
            } else {
               this.sendChat("Player §c" + targetName + "§7 is already your friend.");
            }
         }
      } else if ("remove".equalsIgnoreCase(args[1])) {
         boolean removedLocal = ClientManagers.moduleManager.midClick.friends.remove(str3);
         if (removedLocal) {
            ClientManagers.moduleManager.midClick.removeSavedFriend(str3);
         }
         boolean removedIrc = irc.removeIrcFriend(str3);
         if (removedLocal || removedIrc) {
            this.sendChat("Player §c" + str3 + "§7 successfully removed.");
         } else {
            this.sendChat("Player §c" + str3 + "§7 isn't in your friend list.");
         }
      } else if ("removeall".equalsIgnoreCase(args[1])) {
         ClientManagers.moduleManager.midClick.clearAllFriends();
         this.sendChat("Removed all local and IRC friends successfully.");
      } else {
         this.sendUsageMessage();
      }
   }

   public void sendUsageMessage() {
      this.sendChat("§7" + this.getCommand() + "§7 [§cadd/permaAdd/remove/removeall/list§7] [§2playername§7]");
   }

   @Override
   public void helpMessage() {
      this.sendChat("§c" + this.getCommand() + "§7 (Add, remove or list local & Augustus IRC friends)");
   }
}
