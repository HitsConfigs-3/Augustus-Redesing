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
import net.minecraft.client.gui.GuiButton;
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
   private float usersX;
   private float usersW;
   private float settingsContentY;
   private int settingsTab = 0;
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

   @Override
   public String[] menuSubTabs() {
      return SETTINGS_TABS;
   }

   @Override
   public int menuActiveSubTab() {
      return this.settingsTab;
   }

   @Override
   public void onMenuSubTabSelected(int index) {
      this.settingsTab = Math.max(0, Math.min(SETTINGS_TABS.length - 1, index));
      this.applySettingsTab();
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

      // Chat-app layout: a narrow settings rail on the LEFT (with tabbed options),
      // the chat in the CENTER at full height and the live people roster on the RIGHT.
      float settingsW = clamp(Math.round(pageW * 0.30F), 158.0F, 300.0F);
      float usersW = clamp(Math.round(pageW * 0.25F), 140.0F, 250.0F);
      if (settingsW + usersW + 260.0F + this.gap * 2.0F > pageW) {
         settingsW = Math.max(150.0F, settingsW - 30.0F);
         usersW = Math.max(130.0F, usersW - 30.0F);
      }
      this.leftX = pageX;
      this.leftW = settingsW;
      this.usersX = pageX + pageW - usersW;
      this.usersW = usersW;
      this.rightX = this.leftX + this.leftW + this.gap;
      this.rightW = Math.max(180.0F, this.usersX - this.gap - this.rightX);

      // Left card 1: Profile & Level
      this.profileY = top;
      this.profileH = clamp(Math.round(totalH * 0.38F), 138.0F, 168.0F);

      // Left card 2: Settings (tabbed: Cuenta / Red / Chat)
      this.networkY = this.profileY + this.profileH + this.gap;
      this.networkH = Math.max(120.0F, bottom - this.networkY);
      this.settingsContentY = this.networkY + this.cardPad + menuCaptionHeight() + 12.0F;

      // Center: exclusive chat, full height
      this.chatY = top;
      this.chatH = totalH;
      this.chatFeedTop = this.chatY + this.cardPad + menuCaptionHeight() + 7.0F;
      this.chatFeedBottom = this.chatY + this.chatH - this.cardPad - row - 26.0F;

      // Right: people roster, full height
      this.usersY = top;
      this.usersH = totalH;
      this.usersRowsTop = this.usersY + 50.0F;
      this.usersRowsBottom = this.usersY + this.usersH - this.cardPad;
   }

   // ---------------------------------------------------------------------------------------------
   // Settings tabs: Cuenta / Red / Chat
   // ---------------------------------------------------------------------------------------------

   private static final String[] SETTINGS_TABS = new String[]{"ACCOUNT", "NETWORK", "CHAT"};

   private void applySettingsTab() {
      float row = TabbedMenuScreen.rowH();
      float colGap = clamp(Math.round(this.gap * 0.65F), 6.0F, 8.0F);
      float innerX = this.leftX + this.cardPad;
      float innerW = this.leftW - this.cardPad * 2.0F;
      float halfW = (innerW - colGap) * 0.5F;
      float baseY = this.settingsContentY;
      float step = row + 8.0F;

      setSettingButton(this.autoNickBtn, innerX, baseY, innerW, row, this.settingsTab == 0);

      float hostW = Math.round(innerW * 0.58F);
      float chanX = innerX + hostW + colGap;
      float chanW = Math.max(50.0F, innerW - hostW - colGap);
      boolean network = this.settingsTab == 1;
      setSettingField(this.hostField, innerX, baseY + 14.0F, hostW, row, network);
      setSettingField(this.channelField, chanX, baseY + 14.0F, chanW, row, network);
      setSettingButton(this.applyNetBtn, innerX, baseY + step + 14.0F, halfW, row, network);
      setSettingButton(this.transportBtn, innerX + halfW + colGap, baseY + step + 14.0F, halfW, row, network);
      setSettingButton(this.exclusiveChatBtn, innerX, baseY, innerW, row, this.settingsTab == 2);
      setSettingButton(this.nametagLogoBtn, innerX, baseY + step, innerW, row, this.settingsTab == 2);
   }

   private static void setSettingButton(GuiButton b, float x, float y, float w, float h, boolean visible) {
      if (b == null) {
         return;
      }
      b.xPosition = Math.round(x);
      b.yPosition = Math.round(y);
      b.width = Math.round(w);
      b.height = Math.round(h);
      b.visible = visible;
      b.enabled = visible;
   }

   private static void setSettingField(GuiTextField f, float x, float y, float w, float h, boolean visible) {
      if (f == null) {
         return;
      }
      // GuiTextField keeps width/height private, so the field width is fixed at creation
      // (it is only ever shown on the Red tab) and only its position/visibility change here.
      f.xPosition = Math.round(x);
      f.yPosition = visible ? Math.round(y) : -100;
      f.setVisible(visible);
      if (!visible) {
         f.setFocused(false);
      }
   }

   @Override
   public void initContent() {
      super.initContent();
      this.layoutCards();

      IrcManager irc = IrcManager.getInstance();
      IrcConfigFile cfg = irc.getConfig();
      float row = TabbedMenuScreen.rowH();
      float colGap = clamp(Math.round(this.gap * 0.65F), 6.0F, 8.0F);
      float innerX = this.leftX + this.cardPad;
      float innerW = this.leftW - this.cardPad * 2.0F;
      float baseY = this.settingsContentY;

      // Profile: a single link/sync action pinned to the bottom of the profile card.
      float profBtnY = this.profileY + this.profileH - this.cardPad - row;
      this.linkBtn = this.addGlassButton(
         Math.round(innerX), Math.round(profBtnY), Math.round(innerW), Math.round(row),
         cfg.getLinkedOriginalNick().isEmpty() ? "Link Premium" : "Sync Nick",
         btn -> this.onLinkClick()
      ).withIcon(LucideIcon.LINK).withVariant(GlassMenuButton.Variant.PRIMARY);

      // Settings widgets: real positions are assigned per active tab by applySettingsTab().
      this.autoNickBtn = this.addGlassButton(
         Math.round(innerX), Math.round(baseY), Math.round(innerW), Math.round(row),
         this.formatToggle("Auto Nick", cfg.isAutoUseOriginalNick()),
         btn -> this.onToggleAutoNick()
      ).withIcon(LucideIcon.USER).withToggleState(cfg.isAutoUseOriginalNick());

      this.exclusiveChatBtn = this.addGlassButton(
         Math.round(innerX), Math.round(baseY), Math.round(innerW), Math.round(row),
         this.formatToggle("Chat IRC", cfg.isExclusiveChatMode()),
         btn -> this.onToggleExclusiveChat()
      ).withIcon(LucideIcon.USERS_GROUP).withToggleState(cfg.isExclusiveChatMode());

      this.nametagLogoBtn = this.addGlassButton(
         Math.round(innerX), Math.round(baseY), Math.round(innerW), Math.round(row),
         this.formatToggle("Logo Tag", cfg.isShowLogoOnNametags()),
         btn -> this.onToggleNametagLogo()
      ).withIcon(LucideIcon.EYE).withToggleState(cfg.isShowLogoOnNametags());

      float hostW = Math.round(innerW * 0.58F);
      float chanX = innerX + hostW + colGap;
      float chanW = Math.max(50.0F, innerW - hostW - colGap);

      this.hostField = this.addTextField(Math.round(innerX), Math.round(baseY), Math.round(hostW), Math.round(row));
      this.hostField.setCustomFont(menuBodyFont());
      this.hostField.setMaxStringLength(96);
      if (!cfg.getIrcHost().isEmpty()) {
         this.hostField.setText(cfg.getIrcHost() + ":" + cfg.getIrcPort());
      }

      this.channelField = this.addTextField(Math.round(chanX), Math.round(baseY), Math.round(chanW), Math.round(row));
      this.channelField.setCustomFont(menuBodyFont());
      this.channelField.setMaxStringLength(40);
      this.channelField.setText(cfg.getIrcChannel());

      this.applyNetBtn = this.addGlassButton(
         Math.round(innerX), Math.round(baseY), Math.round(innerW), Math.round(row),
         "Connect", btn -> this.onApplyNetwork()
      ).withIcon(LucideIcon.REFRESH_CW);

      this.transportBtn = this.addGlassButton(
         Math.round(innerX), Math.round(baseY), Math.round(innerW), Math.round(row),
         "Mode: " + cfg.getTransportMode(), btn -> this.onCycleTransportMode()
      ).withIcon(LucideIcon.BROADCAST);

      // Chat input bar spans the center chat column.
      float chatBarY = this.chatY + this.chatH - this.cardPad - row - 18.0F;
      float sendW = 68.0F;
      float chatFieldX = this.rightX + this.cardPad;
      float chatFieldW = Math.max(80.0F, this.rightW - this.cardPad * 2.0F - sendW - colGap);

      this.chatInputField = this.addTextField(Math.round(chatFieldX), Math.round(chatBarY), Math.round(chatFieldW), Math.round(row));
      this.chatInputField.setCustomFont(menuBodyFont());
      this.chatInputField.setMaxStringLength(260);

      this.sendChatBtn = this.addGlassButton(
         Math.round(chatFieldX + chatFieldW + colGap), Math.round(chatBarY), Math.round(sendW), Math.round(row),
         "Send", btn -> this.submitMenuChat()
      ).withIcon(LucideIcon.ARROW_RIGHT).withVariant(GlassMenuButton.Variant.PRIMARY);

      this.applySettingsTab();
   }

   @Override
   public void drawChromeBehind() {
      this.layoutCards();
      float gap = TabbedMenuScreen.gap();
      menuColumnDivider(this.rightX - gap * 0.5F, this.chatY, this.chatY + this.chatH);
      menuColumnDivider(this.usersX - gap * 0.5F, this.usersY, this.usersY + this.usersH);
      GlassRenderer.drawSeparator(this.leftX, this.networkY - gap * 0.5F, this.leftX + this.leftW,
            this.networkY - gap * 0.5F, 1.0F, UiTheme.withAlpha(0xFFFFFFFF, 22));

      menuSettingsSection("PROFILE & LEVEL", this.leftX, this.profileY + 2.0F);
      menuSettingsSection(SETTINGS_TABS[this.settingsTab] + " SETTINGS", this.leftX, this.networkY + 2.0F);
      if (this.settingsTab == 1) {
         menuSmallText("Host:port", this.hostField.xPosition, this.settingsContentY, TEXT_BASE);
         menuSmallText("Channel", this.channelField.xPosition, this.settingsContentY, TEXT_BASE);
      }
      menuSettingsSection("PEOPLE", this.usersX, this.usersY + 2.0F);
      String chatTitle = (this.selectedDmPeer != null && !this.selectedDmPeer.isEmpty())
         ? ("PRIVATE: " + this.selectedDmPeer.toUpperCase())
         : "GLOBAL CHAT";
      menuSettingsSection(chatTitle, this.rightX, this.chatY + 2.0F);
   }

   @Override
   public void drawContent(int mouseX, int mouseY, float partialTicks) {
      IrcManager irc = IrcManager.getInstance();
      IrcConfigFile cfg = irc.getConfig();
      this.setStatus(irc.getConnectionStateLabel(), irc.getConnectionStatusColor());

      super.drawContent(mouseX, mouseY, partialTicks);
      this.layoutCards();
      this.refreshButtonStates(cfg);
      this.applySettingsTab();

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
         this.linkBtn.displayString = cfg.getLinkedOriginalNick().isEmpty() ? "Link Premium" : "Sync Nick";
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
         this.transportBtn.displayString = "Mode: " + cfg.getTransportMode();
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
         ? ("In client/server: §f" + curNick)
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
      float lvlBadgeW = menuBadge("LEVEL " + level, x, lvlY, UiTheme.withAlpha(lvlColor, 48), UiTheme.lerpArgb(lvlColor, 0xFFFFFFFF, 0.35F));
      if (smallFace != null) {
         String timeLabel = "Usage: " + ClientLevelSystem.formatDuration(playMs)
            + "  •  Next: " + ClientLevelSystem.formatDuration(ClientLevelSystem.millisToNextLevel(playMs));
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
      int hintColor = FIELD_HINT;
      float row = TabbedMenuScreen.rowH();
      if (this.settingsTab == 1 && this.hostField.getText().isEmpty() && !this.hostField.isFocused()) {
         this.drawFieldPlaceholder("Server", this.hostField.xPosition, this.hostField.yPosition, Math.round(row), hintColor, menuBodyFont(), 7.0F);
      }
      if (this.settingsTab == 1 && this.channelField.getText().isEmpty() && !this.channelField.isFocused()) {
         this.drawFieldPlaceholder("#channel", this.channelField.xPosition, this.channelField.yPosition, Math.round(row), hintColor, menuBodyFont(), 7.0F);
      }
      if (this.chatInputField != null && this.chatInputField.getText().isEmpty() && !this.chatInputField.isFocused()) {
         String hint = (this.selectedDmPeer != null && !this.selectedDmPeer.isEmpty())
             ? ("Message " + this.selectedDmPeer)
             : "Message global chat";
         hint = menuFit(menuBodyFont(), hint, this.chatInputField.getWidth() - 10.0F);
         this.drawFieldPlaceholder(hint, this.chatInputField.xPosition, this.chatInputField.yPosition, Math.round(row), hintColor, menuBodyFont(), 7.0F);
      }
   }

   private void drawRosterHeaderTabs(IrcManager irc, IrcConfigFile cfg, int mouseX, int mouseY) {
      int accent = UiTheme.accentColor();
      InterFontUtil cap = menuSmallFont();
      if (cap == null) {
         return;
      }
      String friendsLabel = "Friends (" + cfg.getIrcFriends().size() + ")";
      String onlineLabel = "Online (" + irc.getOnlineUserCount() + ")";
      float tabH = 13.0F;
      float tabY = this.usersY + 24.0F;
      float rightEdge = this.usersX + this.usersW - this.cardPad;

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
         String backLabel = "Back to Global";
         float backW = cap.getStringWidth(backLabel) + 12.0F;
         drawHeaderPill(rightEdge - backW, tabY, backW, tabH, backLabel, true, mouseX, mouseY, accent, cap);
      } else {
          String tag = "Select a user to message";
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
      float rowH = 34.0F;
      float pitch = 38.0F;
      float maxScroll = Math.max(0.0F, (float)users.size() * pitch - viewH);
      this.usersScrollPx = clamp(this.usersScrollPx, 0.0F, maxScroll);

      this.enableScissor(
         Math.round(this.usersX + 2.0F), Math.round(this.usersRowsTop),
         Math.round(this.usersX + this.usersW - 2.0F), Math.round(this.usersRowsBottom)
      );

      float rowX = this.usersX + this.cardPad;
      float rowW = Math.max(60.0F, this.usersW - this.cardPad * 2.0F);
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
            menuSelection(rowX, y, rowW, rowH, selectedDm, hover);
            menuRowRule(rowX, y + rowH, rowW);

            float head = 18.0F;
            float hx = rowX + 6.0F;
            float hy = y + (rowH - head) * 0.5F;
            ResourceLocation avatar = (ResourceLocation)MinotarAvatarCache.avatarCache.get(user.getDisplayOriginalNick());
            if (avatar != null) {
               UiIconResources.drawIcon(avatar, (int)hx, (int)hy, (int)head, (int)head, 1.0);
            } else {
               LucideIcon.USER.drawCentered(hx + head * 0.5F, hy + head * 0.5F, 10.0F, TEXT_SUB, false);
            }

            float actionReserve = user.isLocalUser() ? 8.0F : 60.0F;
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
               String meta = "Lv. " + user.getLevel() + "  •  " + (user.isPremiumLinked() ? "Premium  •  " : "") + user.getServerContext();
               menuSmallText(menuFit(small, meta, availNameW), tx, y + 18.0F, TEXT_SUB);
            }

            if (!user.isLocalUser()) {
               float btnY = y + (rowH - 14.0F) * 0.5F;
               float dmBtnW = 24.0F;
               float frBtnW = 24.0F;
               float dmX = rowX + rowW - 6.0F - dmBtnW;
               float frX = dmX - 4.0F - frBtnW;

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
            this.usersX + this.cardPad, this.usersRowsTop, this.usersW - this.cardPad * 2.0F, viewH,
            LucideIcon.USERS_GROUP, "No Augustus friends",
            "Press + on an online user or use .friend add <nick>.", false
         );
         return;
      }

      float rowH = 34.0F;
      float pitch = 38.0F;
      float maxScroll = Math.max(0.0F, (float)friends.size() * pitch - viewH);
      this.usersScrollPx = clamp(this.usersScrollPx, 0.0F, maxScroll);

      this.enableScissor(
         Math.round(this.usersX + 2.0F), Math.round(this.usersRowsTop),
         Math.round(this.usersX + this.usersW - 2.0F), Math.round(this.usersRowsBottom)
      );

      float rowX = this.usersX + this.cardPad;
      float rowW = Math.max(60.0F, this.usersW - this.cardPad * 2.0F);
      float y = this.usersRowsTop - this.usersScrollPx;
      InterFontUtil body = menuBodyFont();
      InterFontUtil small = menuSmallFont();
      int accent = UiTheme.accentColor();

      for (String friendName : friends) {
         if (y + rowH >= this.usersRowsTop - 4.0F && y <= this.usersRowsBottom + 4.0F) {
            IrcUserRecord online = irc.resolveOnlineFriend(friendName);
            boolean hovered = menuHovered(rowX, y, rowW, rowH, mouseX, mouseY);
            float hover = this.menuHover("friend." + friendName, hovered);
            menuSelection(rowX, y, rowW, rowH, friendName.equalsIgnoreCase(this.selectedDmPeer), hover);
            menuRowRule(rowX, y + rowH, rowW);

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
                  : "§7Offline (auto-friend active in-game)";
               small.drawStringFormatted(menuFit(small, meta, availNameW), (double)tx, (double)(y + 18.0F), TEXT_SUB, true);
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
         String emptyTitle = this.selectedDmPeer != null ? ("No messages with " + this.selectedDmPeer) : "No IRC messages";
         String emptySub = this.selectedDmPeer != null
            ? "Type below to send a direct private message."
            : "Type below to chat globally or @nick text for PM.";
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
            float tabY = this.usersY + 24.0F;
            float rightEdge = this.usersX + this.usersW - this.cardPad;
            String friendsLabel = "Friends (" + cfg.getIrcFriends().size() + ")";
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
               String backLabel = "Back to Global";
               float backW = cap.getStringWidth(backLabel) + 12.0F;
               float backY = this.chatY + this.cardPad - 1.5F;
               if (menuHovered(this.rightX + this.rightW - this.cardPad - backW, backY, backW, tabH, mouseX, mouseY)) {
                  this.selectedDmPeer = null;
                  this.chatScrollPx = 0.0F;
                  return;
               }
            }
         }

         if (menuHovered(this.usersX, this.usersRowsTop, this.usersW, this.usersRowsBottom - this.usersRowsTop, mouseX, mouseY)) {
            if (this.handleRosterRowClick(irc, cfg, mouseX, mouseY)) {
               return;
            }
         }
      }
      super.mouseClicked(mouseX, mouseY, mouseButton);
   }

   private boolean handleRosterRowClick(IrcManager irc, IrcConfigFile cfg, int mouseX, int mouseY) {
      if (mouseY < this.usersRowsTop || mouseY >= this.usersRowsBottom) return false;
      float rowX = this.usersX + this.cardPad;
      float rowW = Math.max(60.0F, this.usersW - this.cardPad * 2.0F);
      float rowH = 34.0F;
      float pitch = 38.0F;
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
         if (mx >= this.usersX && mx <= this.usersX + this.usersW) {
            if (my >= this.usersY && my <= this.usersY + this.usersH) {
               this.usersScrollPx = Math.max(0.0F, this.usersScrollPx + delta);
            }
         } else if (mx >= this.rightX && mx <= this.rightX + this.rightW) {
            if (my >= this.chatY && my <= this.chatY + this.chatH) {
               this.chatScrollPx = Math.max(0.0F, this.chatScrollPx - delta);
            }
         }
      }
   }
}
