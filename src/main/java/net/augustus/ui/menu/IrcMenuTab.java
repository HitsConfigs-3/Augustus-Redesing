package net.augustus.ui.menu;

import java.io.IOException;
import java.util.List;
import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.irc.ClientLevelSystem;
import net.augustus.irc.IrcChatMessage;
import net.augustus.irc.IrcConfigFile;
import net.augustus.irc.IrcManager;
import net.augustus.irc.IrcUserRecord;
import net.augustus.ui.TabbedMenuScreen;
import net.augustus.ui.UiIconResources;
import net.augustus.ui.modern.components.GlassMenuButton;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.MinotarAvatarCache;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;

/**
 * Augustus IRC workspace tab: linked Premium account + automatic original nick,
 * client usage level & progress, live Augustus user roster & Friends list, and global/private IRC chat.
 */
public class IrcMenuTab extends ClientMenuTab {
   private float leftX;
   private float leftW;
   private float rightX;
   private float rightW;
   private float cardPad;
   private float gap;

   private float profileY;
   private float profileH;
   private float networkY;
   private float networkH;

   private float usersY;
   private float usersH;
   private float usersRowsTop;
   private float usersRowsBottom;

   private float chatY;
   private float chatH;
   private float chatFeedTop;
   private float chatFeedBottom;

   private GuiTextField hostField;
   private GuiTextField channelField;
   private GuiTextField chatInputField;

   private GlassMenuButton linkBtn;
   private GlassMenuButton autoNickBtn;
   private GlassMenuButton exclusiveChatBtn;
   private GlassMenuButton nametagLogoBtn;
   private GlassMenuButton transportBtn;
   private GlassMenuButton applyNetBtn;
   private GlassMenuButton sendChatBtn;

   private float usersScrollPx = 0.0F;
   private float chatScrollPx = 0.0F;
   private boolean showFriendsTab = false;
   private String selectedDmPeer = null;

   public IrcMenuTab() {
      super("Augustus IRC");
   }

   @Override
   public LucideIcon getTabIcon() {
      return LucideIcon.USERS_GROUP;
   }

   private void layoutCards() {
      float pageX = TabbedMenuScreen.contentX();
      float pageW = TabbedMenuScreen.contentW();
      this.gap = TabbedMenuScreen.gap();
      float row = TabbedMenuScreen.rowH();
      float top = TabbedMenuScreen.bodyTop();
      float bottom = TabbedMenuScreen.bodyBottom();
      float totalH = Math.max(220.0F, bottom - top);

      this.cardPad = clamp(Math.round(row * 0.45F), 9.0F, 12.0F);
      this.leftW = clamp(Math.round(pageW * 0.42F), 165.0F, 355.0F);
      if (this.leftW > pageW - 180.0F) {
         this.leftW = Math.max(150.0F, pageW - 180.0F);
      }
      this.leftX = pageX;
      this.rightX = this.leftX + this.leftW + this.gap;
      this.rightW = Math.max(170.0F, pageX + pageW - this.rightX);

      // Left Card 1: Profile & Level
      this.profileY = top;
      this.profileH = clamp(Math.round(totalH * 0.50F), 138.0F, 210.0F);

      // Left Card 2: Network & Display Settings
      this.networkY = this.profileY + this.profileH + this.gap;
      this.networkH = Math.max(105.0F, bottom - this.networkY);

      // Right Top: Online Augustus Users / Friends
      this.usersY = top;
      this.usersH = clamp(Math.round(totalH * 0.37F), 100.0F, 185.0F);
      this.usersRowsTop = this.usersY + this.cardPad + menuCaptionHeight() + 7.0F;
      this.usersRowsBottom = this.usersY + this.usersH - this.cardPad;

      // Right Bottom: Exclusive Augustus Global / Private Chat
      this.chatY = this.usersY + this.usersH + this.gap;
      this.chatH = Math.max(115.0F, bottom - this.chatY);
      this.chatFeedTop = this.chatY + this.cardPad + menuCaptionHeight() + 7.0F;
      this.chatFeedBottom = this.chatY + this.chatH - this.cardPad - row - 8.0F;
   }

   @Override
   public void initContent() {
      super.initContent();
      this.layoutCards();

      IrcManager irc = IrcManager.getInstance();
      IrcConfigFile cfg = irc.getConfig();
      float row = TabbedMenuScreen.rowH();
      float colGap = clamp(Math.round(this.gap * 0.65F), 6.0F, 8.0F);
      float innerLeftX = this.leftX + this.cardPad;
      float innerLeftW = this.leftW - this.cardPad * 2.0F;
      float halfLeftW = (innerLeftW - colGap) * 0.5F;

      // Profile bottom buttons
      float profBtnY = this.profileY + this.profileH - this.cardPad - row;
      this.linkBtn = this.addGlassButton(
         Math.round(innerLeftX), Math.round(profBtnY), Math.round(halfLeftW), Math.round(row),
         cfg.getLinkedOriginalNick().isEmpty() ? "Vincular Premium" : "Sincronizar Nick",
         btn -> this.onLinkClick()
      ).withIcon(LucideIcon.LINK).withVariant(GlassMenuButton.Variant.PRIMARY);

      this.autoNickBtn = this.addGlassButton(
         Math.round(innerLeftX + halfLeftW + colGap), Math.round(profBtnY), Math.round(halfLeftW), Math.round(row),
         this.formatToggle("Auto Nick", cfg.isAutoUseOriginalNick()),
         btn -> this.onToggleAutoNick()
      ).withIcon(LucideIcon.USER).withToggleState(cfg.isAutoUseOriginalNick());

      // Network card buttons & inputs
      float netCurY = this.networkY + this.cardPad + menuCaptionHeight() + 7.0F;
      this.exclusiveChatBtn = this.addGlassButton(
         Math.round(innerLeftX), Math.round(netCurY), Math.round(halfLeftW), Math.round(row),
         this.formatToggle("Chat IRC", cfg.isExclusiveChatMode()),
         btn -> this.onToggleExclusiveChat()
      ).withIcon(LucideIcon.USERS_GROUP).withToggleState(cfg.isExclusiveChatMode());

      this.nametagLogoBtn = this.addGlassButton(
         Math.round(innerLeftX + halfLeftW + colGap), Math.round(netCurY), Math.round(halfLeftW), Math.round(row),
         this.formatToggle("Logo Tag", cfg.isShowLogoOnNametags()),
         btn -> this.onToggleNametagLogo()
      ).withIcon(LucideIcon.EYE).withToggleState(cfg.isShowLogoOnNametags());

      float fieldsY = netCurY + row + 7.0F;
      float hostW = Math.round(innerLeftW * 0.62F);
      float chanX = innerLeftX + hostW + colGap;
      float chanW = Math.max(55.0F, innerLeftW - hostW - colGap);

      this.hostField = this.addTextField(Math.round(innerLeftX), Math.round(fieldsY), Math.round(hostW), Math.round(row));
      this.hostField.setCustomFont(menuBodyFont());
      this.hostField.setMaxStringLength(96);
      if (!cfg.getIrcHost().isEmpty()) {
         this.hostField.setText(cfg.getIrcHost() + ":" + cfg.getIrcPort());
      }

      this.channelField = this.addTextField(Math.round(chanX), Math.round(fieldsY), Math.round(chanW), Math.round(row));
      this.channelField.setCustomFont(menuBodyFont());
      this.channelField.setMaxStringLength(40);
      this.channelField.setText(cfg.getIrcChannel());

      float netBottomY = Math.max(fieldsY + row + 7.0F, this.networkY + this.networkH - this.cardPad - row);
      this.applyNetBtn = this.addGlassButton(
         Math.round(innerLeftX), Math.round(netBottomY), Math.round(halfLeftW), Math.round(row),
         "Conectar", btn -> this.onApplyNetwork()
      ).withIcon(LucideIcon.REFRESH_CW);

      this.transportBtn = this.addGlassButton(
         Math.round(innerLeftX + halfLeftW + colGap), Math.round(netBottomY), Math.round(halfLeftW), Math.round(row),
         "Modo: " + cfg.getTransportMode(), btn -> this.onCycleTransportMode()
      ).withIcon(LucideIcon.BROADCAST);

      // Exclusive Chat bottom input + Send button
      float chatBarY = this.chatY + this.chatH - this.cardPad - row;
      float sendW = 68.0F;
      float chatFieldX = this.rightX + this.cardPad;
      float chatFieldW = Math.max(80.0F, this.rightW - this.cardPad * 2.0F - sendW - colGap);

      this.chatInputField = this.addTextField(Math.round(chatFieldX), Math.round(chatBarY), Math.round(chatFieldW), Math.round(row));
      this.chatInputField.setCustomFont(menuBodyFont());
      this.chatInputField.setMaxStringLength(260);

      this.sendChatBtn = this.addGlassButton(
         Math.round(chatFieldX + chatFieldW + colGap), Math.round(chatBarY), Math.round(sendW), Math.round(row),
         "Enviar", btn -> this.submitMenuChat()
      ).withIcon(LucideIcon.ARROW_RIGHT).withVariant(GlassMenuButton.Variant.PRIMARY);
   }

   @Override
   public void drawChromeBehind() {
      this.layoutCards();
      this.menuGlassPanel(this.leftX, this.profileY, this.leftW, this.profileH, 0.0F, 1.0F);
      this.menuGlassPanel(this.leftX, this.networkY, this.leftW, this.networkH, 0.0F, 1.0F);
      this.menuGlassPanel(this.rightX, this.usersY, this.rightW, this.usersH, 0.0F, 1.0F);
      this.menuGlassPanel(this.rightX, this.chatY, this.rightW, this.chatH, 0.0F, 1.0F);

      menuSectionLabel("PERFIL & NIVEL AUGUSTUS", this.leftX + this.cardPad, this.profileY + this.cardPad, 1.0F);
      menuSectionLabel("CONEXIÓN & CHAT IRC", this.leftX + this.cardPad, this.networkY + this.cardPad, 1.0F);
      menuSectionLabel(this.showFriendsTab ? "AMIGOS AUGUSTUS" : "USUARIOS CONECTADOS", this.rightX + this.cardPad, this.usersY + this.cardPad, 1.0F);
      String chatTitle = (this.selectedDmPeer != null && !this.selectedDmPeer.isEmpty())
         ? ("PRIVADO: " + this.selectedDmPeer.toUpperCase())
         : "CHAT GLOBAL AUGUSTUS";
      menuSectionLabel(chatTitle, this.rightX + this.cardPad, this.chatY + this.cardPad, 1.0F);
   }

   @Override
   public void drawContent(int mouseX, int mouseY, float partialTicks) {
      IrcManager irc = IrcManager.getInstance();
      IrcConfigFile cfg = irc.getConfig();
      this.setStatus(irc.getConnectionStateLabel(), irc.getConnectionStatusColor());

      super.drawContent(mouseX, mouseY, partialTicks);
      this.layoutCards();
      this.refreshButtonStates(cfg);

      this.drawProfileDetails(irc, cfg);
      this.drawFieldPlaceholders();
      this.drawRosterHeaderTabs(irc, cfg, mouseX, mouseY);
      if (this.showFriendsTab) {
         this.drawFriendsList(irc, cfg, mouseX, mouseY);
      } else {
         this.drawUsersList(irc, cfg, mouseX, mouseY);
      }
      this.drawChatHeaderControls(mouseX, mouseY);
      this.drawExclusiveChatFeed(irc);
   }

   private void refreshButtonStates(IrcConfigFile cfg) {
      if (this.linkBtn != null) {
         this.linkBtn.displayString = cfg.getLinkedOriginalNick().isEmpty() ? "Vincular Premium" : "Sincronizar Nick";
      }
      if (this.autoNickBtn != null) {
         this.autoNickBtn.displayString = this.formatToggle("Auto Nick", cfg.isAutoUseOriginalNick());
         this.autoNickBtn.setToggleState(cfg.isAutoUseOriginalNick());
      }
      if (this.exclusiveChatBtn != null) {
         this.exclusiveChatBtn.displayString = this.formatToggle("Chat IRC", cfg.isExclusiveChatMode());
         this.exclusiveChatBtn.setToggleState(cfg.isExclusiveChatMode());
      }
      if (this.nametagLogoBtn != null) {
         this.nametagLogoBtn.displayString = this.formatToggle("Logo Tag", cfg.isShowLogoOnNametags());
         this.nametagLogoBtn.setToggleState(cfg.isShowLogoOnNametags());
      }
      if (this.transportBtn != null) {
         this.transportBtn.displayString = "Modo: " + cfg.getTransportMode();
      }
   }

   private void drawProfileDetails(IrcManager irc, IrcConfigFile cfg) {
      float x = this.leftX + this.cardPad;
      float innerW = this.leftW - this.cardPad * 2.0F;
      float y = this.profileY + this.cardPad + menuCaptionHeight() + 8.0F;
      int accent = UiTheme.accentColor();

      IrcUserRecord local = irc.getLocalUser();
      String origNick = local != null ? local.getDisplayOriginalNick() : "Player";
      String curNick = local != null ? local.getCurrentNick() : origNick;
      boolean linked = !cfg.getLinkedOriginalNick().isEmpty();

      float head = 28.0F;
      GlassRenderer.drawRoundedBox(
         x - 1.0F, y - 1.0F, head + 2.0F, head + 2.0F, 5.0F,
         UiTheme.withAlpha(UiTheme.menuPillFillBottomArgb(), 0x80),
         UiTheme.withAlpha(accent, linked ? 185 : 70), 0.9F
      );
      ResourceLocation avatar = (ResourceLocation)MinotarAvatarCache.avatarCache.get(origNick);
      if (avatar != null) {
         UiIconResources.drawIcon(avatar, (int)x, (int)y, (int)head, (int)head, 1.0);
      } else {
         LucideIcon.USER.drawCentered(x + head * 0.5F, y + head * 0.5F, 14.0F, TEXT_SUB, false);
      }

      float tx = x + head + 9.0F;
      float availW = Math.max(40.0F, innerW - head - 9.0F);
      InterFontUtil titleFace = menuBodyFont();
      InterFontUtil smallFace = menuSmallFont();

      String fittedNick = menuFit(titleFace, origNick, Math.max(30.0F, availW - 56.0F));
      if (titleFace != null) {
         titleFace.drawStringWithShadow(fittedNick, (double)tx, (double)(y + 1.0F), TEXT_BASE);
         float badgeX = tx + titleFace.getStringWidth(fittedNick) + 6.0F;
         if (linked) {
            menuBadge("PREMIUM", badgeX, y, 0x334ADE80, 0xFF86EFAC);
         } else {
            menuBadge("LOCAL", badgeX, y, 0x3394A3B8, 0xFFCBD5E1);
         }
      }

      String sub = linked
         ? ("En cliente/servidor: §f" + curNick)
         : irc.getLinkStatusMessage();
      if (smallFace != null) {
         smallFace.drawStringFormatted(menuFit(smallFace, sub, availW), (double)tx, (double)(y + 15.0F), TEXT_SUB, true);
      }

      // Client usage Level & Progress Bar
      long playMs = irc.getPlayTimeMillis();
      int level = irc.getCurrentLevel();
      float progress = ClientLevelSystem.progressWithinLevel(playMs);
      int lvlColor = ClientLevelSystem.badgeAccentArgb(level, accent);

      float lvlY = y + head + 10.0F;
      float lvlBadgeW = menuBadge("NIVEL " + level, x, lvlY, UiTheme.withAlpha(lvlColor, 48), UiTheme.lerpArgb(lvlColor, 0xFFFFFFFF, 0.35F));
      if (smallFace != null) {
         String timeLabel = "Uso: " + ClientLevelSystem.formatDuration(playMs)
            + "  •  Sig: " + ClientLevelSystem.formatDuration(ClientLevelSystem.millisToNextLevel(playMs));
         smallFace.drawStringWithShadow(
            menuFit(smallFace, timeLabel, Math.max(30.0F, innerW - lvlBadgeW - 8.0F)),
            (double)(x + lvlBadgeW + 7.0F), (double)(lvlY + 2.0F), TEXT_SUB
         );
      }

      float barY = lvlY + 17.0F;
      float barH = 6.0F;
      GlassRenderer.drawRoundedRect(x, barY, innerW, barH, 3.0F, 0x55090B12);
      float fillW = Math.max(progress > 0.01F ? 6.0F : 0.0F, innerW * progress);
      if (fillW > 0.0F) {
         GlassRenderer.drawRoundedGradientBoxHorizontal(
            x, barY, fillW, barH, 3.0F,
            UiTheme.withAlpha(accent, 235), UiTheme.withAlpha(UiTheme.accentSoftGlow(), 245), 1.0F
         );
      }
   }

   private void drawFieldPlaceholders() {
      int hintColor = UiTheme.scaleAlpha(TEXT_SUB, 0.58F);
      float row = TabbedMenuScreen.rowH();
      if (this.hostField != null && this.hostField.getText().isEmpty() && !this.hostField.isFocused()) {
         this.drawFieldPlaceholder("Host:Puerto (ej. irc.rizon.net:6697)", this.hostField.xPosition, this.hostField.yPosition, Math.round(row), hintColor, menuBodyFont(), 7.0F);
      }
      if (this.channelField != null && this.channelField.getText().isEmpty() && !this.channelField.isFocused()) {
         this.drawFieldPlaceholder("#canal", this.channelField.xPosition, this.channelField.yPosition, Math.round(row), hintColor, menuBodyFont(), 7.0F);
      }
      if (this.chatInputField != null && this.chatInputField.getText().isEmpty() && !this.chatInputField.isFocused()) {
         String hint = (this.selectedDmPeer != null && !this.selectedDmPeer.isEmpty())
            ? ("Mensaje privado para " + this.selectedDmPeer + "...")
            : "Chat global (o @nick texto para PM, /friend add nick)...";
         this.drawFieldPlaceholder(hint, this.chatInputField.xPosition, this.chatInputField.yPosition, Math.round(row), hintColor, menuBodyFont(), 7.0F);
      }
   }

   private void drawRosterHeaderTabs(IrcManager irc, IrcConfigFile cfg, int mouseX, int mouseY) {
      int accent = UiTheme.accentColor();
      InterFontUtil cap = menuSmallFont();
      if (cap == null) {
         return;
      }
      String friendsLabel = "Amigos (" + cfg.getIrcFriends().size() + ")";
      String onlineLabel = "Online (" + irc.getOnlineUserCount() + ")";
      float tabH = 13.0F;
      float tabY = this.usersY + this.cardPad - 1.5F;
      float rightEdge = this.rightX + this.rightW - this.cardPad;

      float friendsW = cap.getStringWidth(friendsLabel) + 12.0F;
      float onlineW = cap.getStringWidth(onlineLabel) + 12.0F;
      float friendsX = rightEdge - friendsW;
      float onlineX = friendsX - 5.0F - onlineW;

      drawHeaderPill(onlineX, tabY, onlineW, tabH, onlineLabel, !this.showFriendsTab, mouseX, mouseY, accent, cap);
      drawHeaderPill(friendsX, tabY, friendsW, tabH, friendsLabel, this.showFriendsTab, mouseX, mouseY, accent, cap);
   }

   private void drawChatHeaderControls(int mouseX, int mouseY) {
      InterFontUtil cap = menuSmallFont();
      if (cap == null) {
         return;
      }
      int accent = UiTheme.accentColor();
      float tabH = 13.0F;
      float tabY = this.chatY + this.cardPad - 1.5F;
      float rightEdge = this.rightX + this.rightW - this.cardPad;

      if (this.selectedDmPeer != null && !this.selectedDmPeer.isEmpty()) {
         String backLabel = "Volver a Global";
         float backW = cap.getStringWidth(backLabel) + 12.0F;
         drawHeaderPill(rightEdge - backW, tabY, backW, tabH, backLabel, true, mouseX, mouseY, accent, cap);
      } else {
         String tag = "Clic en usuario = PM";
         cap.drawStringWithShadow(tag, (double)(rightEdge - cap.getStringWidth(tag)), (double)(this.chatY + this.cardPad), UiTheme.scaleAlpha(TEXT_SUB, 0.80F));
      }
   }

   private static void drawHeaderPill(
      float x, float y, float w, float h, String label, boolean active, int mouseX, int mouseY, int accent, InterFontUtil font
   ) {
      boolean hovered = menuHovered(x, y, w, h, mouseX, mouseY);
      int bg = active ? UiTheme.withAlpha(accent, 75) : (hovered ? 0x44FFFFFF : 0x26090B12);
      int border = active ? UiTheme.withAlpha(accent, 210) : (hovered ? 0x55FFFFFF : 0x28FFFFFF);
      GlassRenderer.drawRoundedBox(x, y, w, h, 4.0F, bg, border, 0.8F);
      font.drawCenteredStringInBox(label, (double)x, (double)y, (double)w, (double)h, active ? 0xFFFFFFFF : TEXT_SUB);
   }

   private void drawUsersList(IrcManager irc, IrcConfigFile cfg, int mouseX, int mouseY) {
      List<IrcUserRecord> users = irc.getOnlineUsersSorted();
      float viewH = Math.max(10.0F, this.usersRowsBottom - this.usersRowsTop);
      float rowH = 26.0F;
      float pitch = 30.0F;
      float maxScroll = Math.max(0.0F, (float)users.size() * pitch - viewH);
      this.usersScrollPx = clamp(this.usersScrollPx, 0.0F, maxScroll);

      this.enableScissor(
         Math.round(this.rightX + 2.0F), Math.round(this.usersRowsTop),
         Math.round(this.rightX + this.rightW - 2.0F), Math.round(this.usersRowsBottom)
      );

      float rowX = this.rightX + this.cardPad;
      float rowW = Math.max(60.0F, this.rightW - this.cardPad * 2.0F);
      float y = this.usersRowsTop - this.usersScrollPx;
      InterFontUtil body = menuBodyFont();
      InterFontUtil small = menuSmallFont();
      int accent = UiTheme.accentColor();

      for (IrcUserRecord user : users) {
         if (y + rowH >= this.usersRowsTop - 4.0F && y <= this.usersRowsBottom + 4.0F) {
            boolean hovered = menuHovered(rowX, y, rowW, rowH, mouseX, mouseY);
            boolean selectedDm = !user.isLocalUser() && this.selectedDmPeer != null
               && this.selectedDmPeer.equalsIgnoreCase(user.getDisplayOriginalNick());
            float hover = Math.max(selectedDm ? 0.8F : 0.0F, this.menuHover("user." + user.getNodeId(), hovered));
            this.menuRow(rowX, y, rowW, rowH, hover, 1.0F);

            float head = 18.0F;
            float hx = rowX + 6.0F;
            float hy = y + (rowH - head) * 0.5F;
            ResourceLocation avatar = (ResourceLocation)MinotarAvatarCache.avatarCache.get(user.getDisplayOriginalNick());
            if (avatar != null) {
               UiIconResources.drawIcon(avatar, (int)hx, (int)hy, (int)head, (int)head, 1.0);
            } else {
               LucideIcon.USER.drawCentered(hx + head * 0.5F, hy + head * 0.5F, 10.0F, TEXT_SUB, false);
            }

            float actionReserve = user.isLocalUser() ? 42.0F : 96.0F;
            float tx = hx + head + 7.0F;
            float availNameW = Math.max(40.0F, rowW - (tx - rowX) - actionReserve - 6.0F);

            String orig = user.getDisplayOriginalNick();
            boolean isFriend = !user.isLocalUser() && cfg.isIrcFriend(orig);
            String displayLine = (isFriend ? "§a[Amigo] §f" : "")
               + (user.usesDifferentServerNick() ? (orig + " §8(§7" + user.getCurrentNick() + "§8)") : orig);
            if (body != null) {
               body.drawStringFormatted(menuFit(body, displayLine, availNameW), (double)tx, (double)(y + 4.0F), TEXT_BASE, true);
            }
            if (small != null) {
               String meta = (user.isPremiumLinked() ? "§a✔ Premium" : "§7Usuario") + "  •  §7" + user.getServerContext();
               small.drawStringFormatted(menuFit(small, meta, availNameW), (double)tx, (double)(y + 15.0F), TEXT_SUB, true);
            }

            int lvlColor = ClientLevelSystem.badgeAccentArgb(user.getLevel(), accent);
            String lvlText = "Lv." + user.getLevel();
            if (user.isLocalUser()) {
               menuBadge(lvlText, rowX + rowW - 42.0F, y + (rowH - 13.0F) * 0.5F,
                  UiTheme.withAlpha(lvlColor, 42), UiTheme.lerpArgb(lvlColor, 0xFFFFFFFF, 0.30F));
            } else {
               float btnY = y + (rowH - 14.0F) * 0.5F;
               float dmBtnW = 24.0F;
               float frBtnW = 24.0F;
               float dmX = rowX + rowW - 6.0F - dmBtnW;
               float frX = dmX - 4.0F - frBtnW;
               float lvlX = frX - 36.0F;

               menuBadge(lvlText, lvlX, y + (rowH - 13.0F) * 0.5F,
                  UiTheme.withAlpha(lvlColor, 42), UiTheme.lerpArgb(lvlColor, 0xFFFFFFFF, 0.30F));

               if (small != null) {
                  drawHeaderPill(frX, btnY, frBtnW, 14.0F, isFriend ? "-" : "+", isFriend, mouseX, mouseY, 0xFF4ADE80, small);
                  drawHeaderPill(dmX, btnY, dmBtnW, 14.0F, "PM", selectedDm, mouseX, mouseY, accent, small);
               }
            }
         }
         y += pitch;
      }

      this.disableScissor();
   }

   private void drawFriendsList(IrcManager irc, IrcConfigFile cfg, int mouseX, int mouseY) {
      List<String> friends = cfg.getIrcFriends();
      float viewH = Math.max(10.0F, this.usersRowsBottom - this.usersRowsTop);
      if (friends.isEmpty()) {
         this.menuEmptyState(
            this.rightX + this.cardPad, this.usersRowsTop, this.rightW - this.cardPad * 2.0F, viewH,
            LucideIcon.USERS_GROUP, "Sin amigos en Augustus",
            "Pulsa + en un usuario online o usa .friend add <nick>.", false
         );
         return;
      }

      float rowH = 26.0F;
      float pitch = 30.0F;
      float maxScroll = Math.max(0.0F, (float)friends.size() * pitch - viewH);
      this.usersScrollPx = clamp(this.usersScrollPx, 0.0F, maxScroll);

      this.enableScissor(
         Math.round(this.rightX + 2.0F), Math.round(this.usersRowsTop),
         Math.round(this.rightX + this.rightW - 2.0F), Math.round(this.usersRowsBottom)
      );

      float rowX = this.rightX + this.cardPad;
      float rowW = Math.max(60.0F, this.rightW - this.cardPad * 2.0F);
      float y = this.usersRowsTop - this.usersScrollPx;
      InterFontUtil body = menuBodyFont();
      InterFontUtil small = menuSmallFont();
      int accent = UiTheme.accentColor();

      for (String friendName : friends) {
         if (y + rowH >= this.usersRowsTop - 4.0F && y <= this.usersRowsBottom + 4.0F) {
            IrcUserRecord online = irc.resolveOnlineFriend(friendName);
            boolean hovered = menuHovered(rowX, y, rowW, rowH, mouseX, mouseY);
            float hover = this.menuHover("friend." + friendName, hovered);
            this.menuRow(rowX, y, rowW, rowH, hover, 1.0F);

            float head = 18.0F;
            float hx = rowX + 6.0F;
            float hy = y + (rowH - head) * 0.5F;
            ResourceLocation avatar = (ResourceLocation)MinotarAvatarCache.avatarCache.get(friendName);
            if (avatar != null) {
               UiIconResources.drawIcon(avatar, (int)hx, (int)hy, (int)head, (int)head, online != null ? 1.0 : 0.45);
            } else {
               LucideIcon.USER.drawCentered(hx + head * 0.5F, hy + head * 0.5F, 10.0F, TEXT_SUB, false);
            }

            float btnY = y + (rowH - 14.0F) * 0.5F;
            float delW = 20.0F;
            float delX = rowX + rowW - 6.0F - delW;
            float pmW = online != null ? 24.0F : 0.0F;
            float pmX = delX - (online != null ? 4.0F + pmW : 0.0F);
            float tx = hx + head + 7.0F;
            float availNameW = Math.max(40.0F, pmX - tx - 6.0F);

            if (body != null) {
               String statusDot = online != null ? "§a● §f" : "§7○ §8";
               body.drawStringFormatted(menuFit(body, statusDot + friendName, availNameW), (double)tx, (double)(y + 4.0F), TEXT_BASE, true);
            }
            if (small != null) {
               String meta = online != null
                  ? ("§aOnline §8• §7" + online.getServerContext() + (online.usesDifferentServerNick() ? " (" + online.getCurrentNick() + ")" : ""))
                  : "§7Desconectado (auto-friend activo en partida)";
               small.drawStringFormatted(menuFit(small, meta, availNameW), (double)tx, (double)(y + 15.0F), TEXT_SUB, true);
               if (online != null) {
                  boolean selectedDm = this.selectedDmPeer != null && this.selectedDmPeer.equalsIgnoreCase(online.getDisplayOriginalNick());
                  drawHeaderPill(pmX, btnY, pmW, 14.0F, "PM", selectedDm, mouseX, mouseY, accent, small);
               }
               drawHeaderPill(delX, btnY, delW, 14.0F, "×", false, mouseX, mouseY, 0xFFF87171, small);
            }
         }
         y += pitch;
      }

      this.disableScissor();
   }

   private void drawExclusiveChatFeed(IrcManager irc) {
      List<IrcChatMessage> messages = irc.getChatMessagesForConversation(this.selectedDmPeer);
      float feedX = this.rightX + this.cardPad;
      float feedW = Math.max(60.0F, this.rightW - this.cardPad * 2.0F);
      float viewH = Math.max(12.0F, this.chatFeedBottom - this.chatFeedTop);
      InterFontUtil face = menuSmallFont();
      float lineH = face != null ? Math.max(12.0F, face.getFontHeight() + 3.0F) : 12.0F;

      if (messages.isEmpty()) {
         String emptyTitle = this.selectedDmPeer != null ? ("Sin mensajes con " + this.selectedDmPeer) : "Sin mensajes en IRC";
         String emptySub = this.selectedDmPeer != null
            ? "Escribe abajo para enviar un mensaje privado directo."
            : "Escribe abajo para chatear globalmente o @nick texto para PM.";
         this.menuEmptyState(
            feedX, this.chatFeedTop, feedW, viewH,
            LucideIcon.USERS_GROUP, emptyTitle, emptySub, false
         );
         return;
      }

      float contentH = (float)messages.size() * lineH;
      float maxScroll = Math.max(0.0F, contentH - viewH);
      this.chatScrollPx = clamp(this.chatScrollPx, 0.0F, maxScroll);

      this.enableScissor(
         Math.round(this.rightX + 2.0F), Math.round(this.chatFeedTop),
         Math.round(this.rightX + this.rightW - 2.0F), Math.round(this.chatFeedBottom)
      );

      // Anchor newest messages to bottom (minus chatScrollPx when scrolling up)
      float startY = Math.max(this.chatFeedTop, this.chatFeedBottom - contentH) + this.chatScrollPx;
      float y = startY;
      for (IrcChatMessage msg : messages) {
         if (y + lineH >= this.chatFeedTop - 2.0F && y <= this.chatFeedBottom + 2.0F && face != null) {
            String lvlCol = ClientLevelSystem.minecraftColorCode(msg.getSenderLevel());
            String line;
            if (msg.isSystemMessage()) {
               line = "§d• " + msg.getContent();
            } else if (msg.isPrivateMessage()) {
               line = msg.isOutgoing()
                  ? ("§d[PM -> " + msg.getPeerNick() + "] §8» §7" + msg.getContent())
                  : ("§d[PM <- " + lvlCol + "Lv." + msg.getSenderLevel() + " §f" + msg.getSenderOriginalNick() + "§d] §8» §f" + msg.getContent());
            } else {
               line = lvlCol + "[Lv." + msg.getSenderLevel() + "] §f" + msg.getSenderOriginalNick() + " §8» §7" + msg.getContent();
            }
            face.drawStringFormatted(menuFit(face, line, feedW), (double)feedX, (double)y, TEXT_BASE, true);
         }
         y += lineH;
      }

      this.disableScissor();
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (mouseButton == 0) {
         IrcManager irc = IrcManager.getInstance();
         IrcConfigFile cfg = irc.getConfig();
         InterFontUtil cap = menuSmallFont();
         if (cap != null) {
            float tabH = 13.0F;
            float tabY = this.usersY + this.cardPad - 1.5F;
            float rightEdge = this.rightX + this.rightW - this.cardPad;
            String friendsLabel = "Amigos (" + cfg.getIrcFriends().size() + ")";
            String onlineLabel = "Online (" + irc.getOnlineUserCount() + ")";
            float friendsW = cap.getStringWidth(friendsLabel) + 12.0F;
            float onlineW = cap.getStringWidth(onlineLabel) + 12.0F;
            float friendsX = rightEdge - friendsW;
            float onlineX = friendsX - 5.0F - onlineW;

            if (menuHovered(onlineX, tabY, onlineW, tabH, mouseX, mouseY)) {
               this.showFriendsTab = false;
               this.usersScrollPx = 0.0F;
               return;
            }
            if (menuHovered(friendsX, tabY, friendsW, tabH, mouseX, mouseY)) {
               this.showFriendsTab = true;
               this.usersScrollPx = 0.0F;
               return;
            }

            if (this.selectedDmPeer != null && !this.selectedDmPeer.isEmpty()) {
               String backLabel = "Volver a Global";
               float backW = cap.getStringWidth(backLabel) + 12.0F;
               float backY = this.chatY + this.cardPad - 1.5F;
               if (menuHovered(rightEdge - backW, backY, backW, tabH, mouseX, mouseY)) {
                  this.selectedDmPeer = null;
                  this.chatScrollPx = 0.0F;
                  return;
               }
            }
         }

         if (menuHovered(this.rightX, this.usersRowsTop, this.rightW, this.usersRowsBottom - this.usersRowsTop, mouseX, mouseY)) {
            if (this.handleRosterRowClick(irc, cfg, mouseX, mouseY)) {
               return;
            }
         }
      }
      super.mouseClicked(mouseX, mouseY, mouseButton);
   }

   private boolean handleRosterRowClick(IrcManager irc, IrcConfigFile cfg, int mouseX, int mouseY) {
      float rowX = this.rightX + this.cardPad;
      float rowW = Math.max(60.0F, this.rightW - this.cardPad * 2.0F);
      float rowH = 26.0F;
      float pitch = 30.0F;
      float y = this.usersRowsTop - this.usersScrollPx;

      if (!this.showFriendsTab) {
         for (IrcUserRecord user : irc.getOnlineUsersSorted()) {
            if (y + rowH >= this.usersRowsTop && y <= this.usersRowsBottom && menuHovered(rowX, y, rowW, rowH, mouseX, mouseY)) {
               if (!user.isLocalUser()) {
                  String orig = user.getDisplayOriginalNick();
                  float btnY = y + (rowH - 14.0F) * 0.5F;
                  float dmX = rowX + rowW - 6.0F - 24.0F;
                  float frX = dmX - 4.0F - 24.0F;
                  if (menuHovered(frX, btnY, 24.0F, 14.0F, mouseX, mouseY)) {
                     if (cfg.isIrcFriend(orig)) {
                        irc.removeIrcFriend(orig);
                        ClientManagers.moduleManager.midClick.friends.remove(orig);
                        ClientManagers.moduleManager.midClick.removeSavedFriend(orig);
                     } else {
                        irc.addIrcFriend(orig);
                        ClientManagers.moduleManager.midClick.friends.add(orig);
                     }
                     return true;
                  }
                  this.selectedDmPeer = orig;
                  this.chatScrollPx = 0.0F;
                  if (this.chatInputField != null) {
                     this.chatInputField.setFocused(true);
                  }
                  return true;
               }
               return false;
            }
            y += pitch;
         }
      } else {
         for (String friendName : cfg.getIrcFriends()) {
            if (y + rowH >= this.usersRowsTop && y <= this.usersRowsBottom && menuHovered(rowX, y, rowW, rowH, mouseX, mouseY)) {
               IrcUserRecord online = irc.resolveOnlineFriend(friendName);
               float btnY = y + (rowH - 14.0F) * 0.5F;
               float delW = 20.0F;
               float delX = rowX + rowW - 6.0F - delW;
               if (menuHovered(delX, btnY, delW, 14.0F, mouseX, mouseY)) {
                  irc.removeIrcFriend(friendName);
                  ClientManagers.moduleManager.midClick.friends.remove(friendName);
                  ClientManagers.moduleManager.midClick.removeSavedFriend(friendName);
                  if (this.selectedDmPeer != null && this.selectedDmPeer.equalsIgnoreCase(friendName)) {
                     this.selectedDmPeer = null;
                  }
                  return true;
               }
               if (online != null) {
                  this.selectedDmPeer = online.getDisplayOriginalNick();
                  this.chatScrollPx = 0.0F;
                  if (this.chatInputField != null) {
                     this.chatInputField.setFocused(true);
                  }
                  return true;
               }
               return true;
            }
            y += pitch;
         }
      }
      return false;
   }

   private void onLinkClick() {
      IrcManager.getInstance().startInteractiveMicrosoftLink();
   }

   private void onToggleAutoNick() {
      IrcManager irc = IrcManager.getInstance();
      IrcConfigFile cfg = irc.getConfig();
      boolean next = !cfg.isAutoUseOriginalNick();
      cfg.setAutoUseOriginalNick(next);
      if (next) {
         irc.ensureOriginalNickBeforeConnect();
      }
      this.syncModuleFromConfig();
   }

   private void onToggleExclusiveChat() {
      IrcConfigFile cfg = IrcManager.getInstance().getConfig();
      cfg.setExclusiveChatMode(!cfg.isExclusiveChatMode());
      this.syncModuleFromConfig();
   }

   private void onToggleNametagLogo() {
      IrcConfigFile cfg = IrcManager.getInstance().getConfig();
      cfg.setShowLogoOnNametags(!cfg.isShowLogoOnNametags());
      this.syncModuleFromConfig();
   }

   private void onCycleTransportMode() {
      IrcConfigFile cfg = IrcManager.getInstance().getConfig();
      String cur = cfg.getTransportMode();
      String next = "Auto".equalsIgnoreCase(cur) ? "External IRC" : ("External IRC".equalsIgnoreCase(cur) ? "Local Hub" : "Auto");
      cfg.setTransportMode(next);
   }

   private void onApplyNetwork() {
      IrcConfigFile cfg = IrcManager.getInstance().getConfig();
      if (this.hostField != null) {
         String raw = this.hostField.getText().trim();
         if (raw.isEmpty()) {
            cfg.setIrcHost("");
            if ("External IRC".equalsIgnoreCase(cfg.getTransportMode())) {
               cfg.setTransportMode("Auto");
            }
         } else {
            int colon = raw.lastIndexOf(':');
            if (colon > 0 && colon < raw.length() - 1) {
               cfg.setIrcHost(raw.substring(0, colon));
               try {
                  cfg.setIrcPort(Integer.parseInt(raw.substring(colon + 1).trim()));
               } catch (NumberFormatException ignored) {
               }
            } else {
               cfg.setIrcHost(raw);
            }
         }
      }
      if (this.channelField != null) {
         cfg.setIrcChannel(this.channelField.getText());
      }
      IrcManager.getInstance().reconnect();
      Augustus.getInstance().getConfigManager().saveAllAsync();
   }

   private void submitMenuChat() {
      if (this.chatInputField == null) {
         return;
      }
      String text = this.chatInputField.getText().trim();
      if (!text.isEmpty()) {
         IrcManager irc = IrcManager.getInstance();
         if ((text.startsWith("/friend add ") || text.startsWith(".friend add ")) && text.length() > 12) {
            String target = text.substring(12).trim();
            if (!target.isEmpty()) {
               irc.addIrcFriend(target);
               ClientManagers.moduleManager.midClick.friends.add(target);
            }
         } else if (this.selectedDmPeer != null && !this.selectedDmPeer.isEmpty()) {
            irc.sendPrivateChat(this.selectedDmPeer, text);
         } else if (text.startsWith("@") && text.indexOf(' ') > 1) {
            int sp = text.indexOf(' ');
            String target = text.substring(1, sp).trim();
            String body = text.substring(sp + 1).trim();
            if (!target.isEmpty() && !body.isEmpty()) {
               irc.sendPrivateChat(target, body);
            }
         } else {
            irc.sendIrcChat(text);
         }
         this.chatInputField.setText("");
         this.chatScrollPx = 0.0F;
      }
   }

   private void syncModuleFromConfig() {
      if (Augustus.getInstance() != null && Augustus.getInstance().getModuleManager() != null && Augustus.getInstance().getModuleManager().irc != null) {
         Augustus.getInstance().getModuleManager().irc.syncFromConfig();
      }
      if (Augustus.getInstance() != null && Augustus.getInstance().getConfigManager() != null) {
         Augustus.getInstance().getConfigManager().saveAllAsync();
      }
   }

   private String formatToggle(String name, boolean on) {
      return name + ": " + (on ? "§aON" : "§cOFF");
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if ((keyCode == 28 || keyCode == 156) && this.chatInputField != null && this.chatInputField.isFocused()) {
         this.submitMenuChat();
         return;
      }
      super.keyTyped(typedChar, keyCode);
   }

   @Override
   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         float delta = wheel > 0 ? -18.0F : 18.0F;
         float mx = TabbedMenuScreen.mouseX();
         float my = TabbedMenuScreen.mouseY();
         if (mx >= this.rightX && mx <= this.rightX + this.rightW) {
            if (my >= this.usersY && my <= this.usersY + this.usersH) {
               this.usersScrollPx = Math.max(0.0F, this.usersScrollPx + delta);
            } else if (my >= this.chatY && my <= this.chatY + this.chatH) {
               this.chatScrollPx = Math.max(0.0F, this.chatScrollPx - delta);
            }
         }
      }
   }
}
