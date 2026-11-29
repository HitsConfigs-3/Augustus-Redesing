package net.augustus.commands.impl;

import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.commands.Command;
import net.augustus.irc.ClientLevelSystem;
import net.augustus.irc.IrcConfigFile;
import net.augustus.irc.IrcManager;
import net.augustus.irc.IrcUserRecord;

/**
 * CLI access to Augustus IRC chat, private messages, friends, user lookup, level stats, and linking.
 */
public class IrcCommand extends Command {
   public IrcCommand() {
      super("irc");
   }

   @Override
   public void commandAction(String[] args, String rawMessage) {
      IrcManager irc = IrcManager.getInstance();
      IrcConfigFile cfg = irc.getConfig();
      if (args.length < 2) {
         this.helpMessage();
         return;
      }

      String sub = args[1].toLowerCase();
      if ("help".equals(sub)) {
         this.helpMessage();
         return;
      }

      if ("chat".equals(sub) || "mode".equals(sub)) {
         boolean next = !cfg.isExclusiveChatMode();
         cfg.setExclusiveChatMode(next);
         this.sendChat("Chat exclusivo de Augustus IRC: " + (next ? "§aActivado" : "§cDesactivado"));
         return;
      }

      if ("msg".equals(sub) || "pm".equals(sub) || "dm".equals(sub) || "w".equals(sub) || "tell".equals(sub)) {
         if (args.length < 4) {
            this.sendChat("§7Uso: .irc msg <usuario> <mensaje>");
            return;
         }
         String target = args[2];
         String body = extractAfterTokens(rawMessage, 3);
         if (!body.isEmpty()) {
            irc.sendPrivateChat(target, body);
         }
         return;
      }

      if ("r".equals(sub) || "reply".equals(sub)) {
         String body = extractAfterTokens(rawMessage, 2);
         if (body.isEmpty()) {
            this.sendChat("§7Uso: .irc r <mensaje>");
            return;
         }
         irc.replyLastPrivateChat(body);
         return;
      }

      if ("global".equals(sub)) {
         String body = extractAfterTokens(rawMessage, 2);
         if (body.isEmpty()) {
            this.sendChat("§7Uso: .irc global <mensaje>");
            return;
         }
         irc.sendIrcChat(body);
         return;
      }

      if ("friend".equals(sub) || "friends".equals(sub)) {
         if (args.length == 2 || "list".equalsIgnoreCase(args[2])) {
            List<String> friends = cfg.getIrcFriends();
            this.sendChat("§dAmigos de Augustus IRC (" + friends.size() + "):");
            for (String f : friends) {
               IrcUserRecord online = irc.resolveOnlineFriend(f);
               if (online != null) {
                  String lvlCol = ClientLevelSystem.minecraftColorCode(online.getLevel());
                  String alt = online.usesDifferentServerNick() ? " §8(en juego: §7" + online.getCurrentNick() + "§8)" : "";
                  this.sendChat("§a● §f" + f + " " + lvlCol + "[Lv." + online.getLevel() + "] §8- §d" + online.getServerContext() + alt);
               } else {
                  this.sendChat("§7○ §8" + f + " §7(Offline)");
               }
            }
            return;
         }
         if ("add".equalsIgnoreCase(args[2]) && args.length >= 4) {
            String target = args[3];
            boolean added = irc.addIrcFriend(target);
            ClientManagers.moduleManager.midClick.friends.add(target);
            if (added) {
               this.sendChat("§aAmigo agregado a Augustus IRC: §f" + target);
            } else {
               this.sendChat("§7" + target + " ya está en tu lista de amigos.");
            }
            return;
         }
         if (("remove".equalsIgnoreCase(args[2]) || "del".equalsIgnoreCase(args[2])) && args.length >= 4) {
            String target = args[3];
            boolean removed = irc.removeIrcFriend(target);
            ClientManagers.moduleManager.midClick.friends.remove(target);
            ClientManagers.moduleManager.midClick.removeSavedFriend(target);
            if (removed) {
               this.sendChat("§cAmigo eliminado de Augustus IRC: §f" + target);
            } else {
               this.sendChat("§7" + target + " no está en tu lista de amigos.");
            }
            return;
         }
         this.sendChat("§7Uso: .irc friend <list | add <nick> | remove <nick>>");
         return;
      }

      if ("list".equals(sub) || "users".equals(sub)) {
         List<IrcUserRecord> users = irc.getOnlineUsersSorted();
         this.sendChat("§dUsuarios en Augustus IRC (" + users.size() + ") §7[" + irc.getConnectionStateLabel() + "§7]:");
         for (IrcUserRecord user : users) {
            String orig = user.getDisplayOriginalNick();
            String lvlColor = ClientLevelSystem.minecraftColorCode(user.getLevel());
            String altSuffix = user.usesDifferentServerNick() ? " §8(en servidor: §7" + user.getCurrentNick() + "§8)" : "";
            String friendTag = (!user.isLocalUser() && cfg.isIrcFriend(orig)) ? " §a[Friend]" : "";
            String badge = user.isPremiumLinked() ? "§a✔" : "§7•";
            this.sendChat(badge + " §f" + orig + " " + lvlColor + "[Lv." + user.getLevel() + "]" + friendTag + altSuffix);
         }
         return;
      }

      if ("who".equals(sub) && args.length >= 3) {
         IrcUserRecord match = irc.resolveUserByNameOrUuid(args[2], "");
         if (match == null) {
            match = irc.resolveRemoteUserByAnyNick(args[2]);
         }
         if (match == null) {
            this.sendChat("§c" + args[2] + " §7no está conectado al IRC de Augustus.");
         } else {
            this.sendChat(
               "§f" + match.getCurrentNick() + " §7-> Nick Original: §d" + match.getDisplayOriginalNick()
                  + " §8| §7Nivel: " + ClientLevelSystem.minecraftColorCode(match.getLevel()) + match.getLevel()
                  + " §8| §7Server: §f" + match.getServerContext()
                  + " §8| " + (match.isPremiumLinked() ? "§aPremium" : "§7Local")
            );
         }
         return;
      }

      if ("level".equals(sub) || "lvl".equals(sub)) {
         long ms = irc.getPlayTimeMillis();
         int lvl = irc.getCurrentLevel();
         long rem = ClientLevelSystem.millisToNextLevel(ms);
         this.sendChat(
            "§dNivel " + lvl + " §7| Uso total: §f" + ClientLevelSystem.formatDuration(ms)
               + " §7| Siguiente nivel en: §f" + ClientLevelSystem.formatDuration(rem)
         );
         return;
      }

      if ("link".equals(sub)) {
         irc.startInteractiveMicrosoftLink();
         this.sendChat("Iniciando vinculación de cuenta Premium Microsoft...");
         return;
      }

      if ("nick".equals(sub) || "autonick".equals(sub)) {
         boolean next = !cfg.isAutoUseOriginalNick();
         cfg.setAutoUseOriginalNick(next);
         this.sendChat("Usar nickname original automáticamente: " + (next ? "§aActivado" : "§cDesactivado"));
         if (next) {
            irc.ensureOriginalNickBeforeConnect();
         }
         return;
      }

      if ("local".equals(sub)) {
         cfg.setTransportMode("Local Hub");
         cfg.setIrcHost("");
         irc.reconnect();
         this.sendChat("Conectando al Hub local/LAN de Augustus IRC...");
         return;
      }

      if ("public".equals(sub)) {
         cfg.setTransportMode("Auto");
         cfg.setIrcHost(IrcConfigFile.DEFAULT_PUBLIC_IRC_HOST);
         cfg.setIrcPort(IrcConfigFile.DEFAULT_PUBLIC_IRC_PORT);
         cfg.setIrcUseTls(IrcConfigFile.DEFAULT_PUBLIC_IRC_TLS);
         irc.reconnect();
         this.sendChat("Conectando a la red global pública (" + cfg.getIrcHost() + ":" + cfg.getIrcPort() + ")...");
         return;
      }

      if ("server".equals(sub) && args.length >= 3) {
         cfg.setTransportMode("External IRC");
         cfg.setIrcHost(args[2]);
         if (args.length >= 4) {
            try {
               cfg.setIrcPort(Integer.parseInt(args[3]));
            } catch (NumberFormatException ignored) {
            }
         }
         if (args.length >= 5) {
            cfg.setIrcChannel(args[4]);
         }
         irc.reconnect();
         this.sendChat("Conectando a servidor IRC §d" + cfg.getIrcHost() + ":" + cfg.getIrcPort() + " §7(" + cfg.getIrcChannel() + ")");
         return;
      }

      String msg = extractAfterTokens(rawMessage, 1);
      if (!msg.isEmpty()) {
         irc.sendIrcChat(msg);
      }
   }

   private static String extractAfterTokens(String raw, int skipTokens) {
      if (raw == null || raw.isEmpty()) {
         return "";
      }
      int i = 0;
      int len = raw.length();
      for (int t = 0; t < skipTokens; t++) {
         while (i < len && Character.isWhitespace(raw.charAt(i))) {
            i++;
         }
         while (i < len && !Character.isWhitespace(raw.charAt(i))) {
            i++;
         }
      }
      while (i < len && Character.isWhitespace(raw.charAt(i))) {
         i++;
      }
      return i < len ? raw.substring(i).trim() : "";
   }

   @Override
   public void helpMessage() {
      this.sendChat("§c.irc §7<msg <nick> <texto> | r <texto> | friend <list/add/remove> | chat | list | who <nick> | level | link | public | local>");
   }
}
