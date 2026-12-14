package net.augustus.ui.account;

import com.google.common.base.Charsets;
import com.google.common.collect.Lists;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.base64.Base64;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import net.augustus.Augustus;
import net.augustus.alt.AltUsernameGenerator;
import net.augustus.config.ClientSettingsConfigFile;
import net.augustus.irc.IrcManager;
import net.augustus.render.RenderUtil;
import net.augustus.settings.property.BooleanProperty;
import net.augustus.settings.property.StringProperty;
import net.augustus.ui.AugustusGuiScreen;
import net.augustus.ui.GuiButtonClickHandler;
import net.augustus.ui.GuiPasswordField;
import net.augustus.ui.TabbedMenuScreen;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.components.GlassMenuButton;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.widgets.ScrollBar;
import net.augustus.utils.TuplePair;
import net.augustus.utils.file.ClientFileUtil;
import net.augustus.utils.file.ClientPaths;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import org.apache.commons.lang3.Validate;

/** The selected row is independent of the session currently in use. */
public class AccountManagerScreen extends ClientMenuTab {
   public static AccountManagerScreen instance;
   public static List randomNames = new ArrayList();
   private final List savedServers;
   public static final CopyOnWriteArrayList accounts = new CopyOnWriteArrayList();
   public final BooleanProperty removeInvalidAccounts;
   private CompletableFuture activeLoginTask;
   private final StringProperty apiKey;
   private GuiTextField emailOrTokenField;
   private AccountEntry selectedAccount;
   public static final ScrollBar scrollBar;
   private GuiPasswordField passwordField;

   private float leftX;
   private float leftW;
   private float cardPad;
   private float colGap;
   private float signInY;
   private float signInH;
   private float emailLabelY;
   private float emailFieldY;
   private float passwordLabelY;
   private float passwordFieldY;
   private float signInButtonY;
   private float methodsY;
   private float methodsH;
   private float methodsRow1Y;
   private float methodsRow2Y;
   private float manageY;
   private float manageRow1Y;
   private float manageRow2Y;
   private float detailY;
   private float detailH;
   private float listX;
   private float listW;
   private float listTop;
   private float listHeadingY;
   private float rowsTop;
   private float rowsBottom;
   private float loginX;
   private float loginW;
   private float generateX;
   private float generateW;
   private float controlX;
   private float controlW;
   private static final String[] MODES = {"Profiles", "+ Add account"};
   private boolean adding;
   private AccountEntry pendingRemoval;
   private final List<GuiButton> signInButtons = new ArrayList<>();
   private GlassMenuButton switchButton, linkButton, removeButton, cleanButton, signOutButton, cancelButton, confirmButton;

   @Override public String[] menuSubTabs() { return MODES; }
   @Override public int menuActiveSubTab() { return this.adding ? 1 : 0; }

   @Override
   public void onMenuSubTabSelected(int index) {
      this.pendingRemoval = null;
      this.adding = index == 1;
      this.refreshControls();
   }

   @Override
   public boolean cancelPendingAction() {
      if (this.pendingRemoval == null) return false;
      this.pendingRemoval = null;
      this.refreshControls();
      return true;
   }

   @Override
   public void onGuiClosed() {
      this.pendingRemoval = null;
      super.onGuiClosed();
   }

   public boolean loginPending() {
      return this.activeLoginTask != null && !this.activeLoginTask.isDone();
   }

   public void onSessionChanged(AccountEntry entry) {
      this.selectedAccount = entry;
      this.pendingRemoval = null;
      this.adding = entry == null && accounts.isEmpty();
      if (this.emailOrTokenField != null) this.emailOrTokenField.setText("");
      if (this.passwordField != null) this.passwordField.setText("");
   }

   @Override
   public LucideIcon getTabIcon() {
      return LucideIcon.USER;
   }

   private void layoutCards() {
      float pageX = TabbedMenuScreen.contentX();
      float pageW = TabbedMenuScreen.contentW();
      float gap = TabbedMenuScreen.gap();
      float row = TabbedMenuScreen.rowH();
      float top = TabbedMenuScreen.bodyTop();

      this.cardPad = 0.0F;
      this.colGap = 8.0F;
      float listW = Math.round((pageW - gap) * 0.45F);
      this.listX = pageX;
      this.listW = listW;
      this.listTop = top;
      this.listHeadingY = top;
      this.rowsTop = top + 28.0F;
      this.rowsBottom = TabbedMenuScreen.bodyBottom() - row - 10.0F;

      this.leftX = pageX + listW + gap;
      this.leftW = Math.max(190.0F, pageX + pageW - this.leftX);

      this.signInY = top;
      this.controlX = this.leftX + Math.round(this.leftW * 0.31F);
      this.controlW = this.leftX + this.leftW - this.controlX;

      this.emailLabelY = this.signInY + 28.0F;
      this.emailFieldY = this.emailLabelY;
      this.passwordLabelY = this.emailLabelY + row + 8.0F;
      this.passwordFieldY = this.passwordLabelY;
      this.signInButtonY = this.passwordLabelY + row + 8.0F;
      this.signInH = this.signInButtonY + row + 2.0F - this.signInY;

      this.loginW = Math.round((this.controlW - this.colGap) * 0.50F);
      this.loginX = this.controlX;
      this.generateX = this.loginX + this.loginW + this.colGap;
      this.generateW = Math.max(40.0F, this.controlW - this.loginW - this.colGap);

      this.methodsY = this.signInY + this.signInH + 22.0F;
      this.methodsRow1Y = this.methodsY + 26.0F;
      this.methodsRow2Y = this.methodsRow1Y + row + 8.0F;
      this.methodsH = this.methodsRow2Y + row - this.methodsY;
      this.manageRow1Y = top + 30.0F;
      this.detailY = this.manageRow1Y + row + 16.0F;
      boolean hasServers = this.selectedAccount != null && (!this.selectedAccount.getBannedServerIcons().isEmpty()
            || !this.selectedAccount.getUnbannedServerIcons().isEmpty());
      this.detailH = Math.min(hasServers ? 190.0F : 120.0F, TabbedMenuScreen.bodyBottom() - this.detailY - row - 48.0F);
      this.manageY = this.detailY + this.detailH + 12.0F;
      this.manageRow2Y = this.manageY + 26.0F;
   }

   @Override
   public void drawChromeBehind() {
      this.layoutCards();
      this.refreshControls();
      float columnGap = TabbedMenuScreen.gap();
      menuColumnDivider(this.listX + this.listW + columnGap * 0.5F, this.listTop, TabbedMenuScreen.bodyBottom());
      menuSettingsSection("SAVED ACCOUNTS", this.listX, this.listHeadingY);
      menuTextRight(String.valueOf(accounts.size()), this.listX + this.listW, this.listHeadingY + 2.0F, TEXT_SUB);
      if (accounts.isEmpty()) {
         this.menuEmptyState(this.listX, this.rowsTop, this.listW, this.rowsBottom - this.rowsTop,
               LucideIcon.USERS, "No saved accounts", "Use Add account to sign in.", false);
      }
      float footer = this.rowsBottom + 10.0F;
      menuFadeDivider(this.listX, footer - 6.0F, this.listW);
      String active = this.mc.getSession() == null ? "None" : this.mc.getSession().getUsername();
      menuText(menuFit(menuBodyFont(), "Playing as: " + active, this.listW - 110.0F), this.listX,
            footer + (TabbedMenuScreen.rowH() - menuTextHeight()) * 0.5F, TEXT_BASE);
      if (!this.adding) {
         if (this.pendingRemoval != null) {
            menuSettingsSection("REMOVE ACCOUNT?", this.leftX, this.listTop);
            menuText(menuFit(menuBodyFont(), "Remove " + this.pendingRemoval.getUsername() + " from this device?",
                  this.leftW), this.leftX, this.listTop + 30.0F, TEXT_BASE);
            menuSmallText(this.pendingRemoval.isActive() ? "You will switch to a temporary local profile."
                  : "Your current session will stay active.", this.leftX, this.listTop + 50.0F, TEXT_SUB);
            if (IrcManager.getInstance().isLinkedAccount(this.pendingRemoval)) {
               menuSmallText("The local IRC link will also be removed.", this.leftX, this.listTop + 66.0F, TEXT_SUB);
            }
         } else if (this.selectedAccount != null) {
            menuSettingsSection("SELECTED ACCOUNT", this.leftX, this.listTop);
            menuTextRight(menuFit(menuBodyFont(), this.selectedAccount.getUsername(), this.leftW - 164.0F),
                  this.leftX + this.leftW, this.listTop + 2.0F, TEXT_BASE);
            menuFadeDivider(this.leftX, this.manageY - 12.0F, this.leftW);
            menuSettingsSection("MANAGE ACCOUNTS", this.leftX, this.manageY);
         } else {
            this.menuEmptyState(this.leftX, this.listTop, this.leftW, this.rowsBottom - this.listTop,
                  LucideIcon.USER, "Select an account", "Choose a saved profile or use Add account.", false);
         }
         return;
      }
      menuSettingsSection("SIGN IN", this.leftX, this.signInY);
      menuSettingsSection("MORE OPTIONS", this.leftX, this.methodsY);

      float layoutRow = TabbedMenuScreen.rowH();
      float labelOffset = Math.max(0.0F, (layoutRow - menuTextHeight()) * 0.5F);
      menuText("Account", this.leftX, this.emailLabelY + labelOffset, 0xFFE2E8F0);
      menuText("Password", this.leftX, this.passwordLabelY + labelOffset, 0xFFE2E8F0);

      menuFadeDivider(this.leftX, this.emailFieldY + layoutRow + 4.0F, this.leftW);
      menuFadeDivider(this.leftX, this.passwordFieldY + layoutRow + 4.0F, this.leftW);
      menuFadeDivider(this.leftX, this.signInButtonY + layoutRow + 4.0F, this.leftW);

   }

   @Override
   public void initContent() {
      super.initContent();
      this.loadSavedServerList();
      HashMap map = new HashMap();

      for (ServerData serverData : (Iterable<ServerData>)(this.savedServers)) {
         ResourceLocation location = new ResourceLocation("servers/" + serverData.serverIP + "/icon");
         map.put(serverData.serverIP, this.loadServerIconTexture(serverData, location));
      }

      for (AccountEntry accountEntry : (Iterable<AccountEntry>)(accounts)) {
         accountEntry.refreshServerIcons(map);
      }

      this.pendingRemoval = null;
      this.signInButtons.clear();
      if (!accounts.contains(this.selectedAccount)) {
         AccountEntry active = this.mc.getSession() == null ? null : this.mc.getSession().getAccountEntry();
         this.selectedAccount = accounts.contains(active) ? active : accounts.isEmpty() ? null : (AccountEntry)accounts.get(0);
      }
      this.adding = accounts.isEmpty();
      this.layoutCards();

      float row = TabbedMenuScreen.rowH();
      float innerX = this.leftX + this.cardPad;
      float innerW = this.leftW - this.cardPad * 2.0F;
      float columnW = (innerW - this.colGap) * 0.5F;

      this.emailOrTokenField = this.addTextField(Math.round(this.controlX), Math.round(this.emailFieldY),
            Math.round(this.controlW), Math.round(row));
      this.emailOrTokenField.setCustomFont(menuBodyFont());
      this.passwordField = this.addPasswordField(Math.round(this.controlX), Math.round(this.passwordFieldY),
            Math.round(this.controlW), Math.round(row));
      this.passwordField.setCustomFont(menuBodyFont());

      this.addGlassButton(Math.round(this.loginX), Math.round(this.signInButtonY), Math.round(this.loginW),
            Math.round(row), "Login", button -> this.onLoginButtonClick(button))
            .withIcon(LucideIcon.LOGIN)
            .withVariant(GlassMenuButton.Variant.PRIMARY);
      this.addGlassButton(Math.round(this.generateX), Math.round(this.signInButtonY), Math.round(this.generateW),
            Math.round(row), "Generate", button -> this.onGenerateAlteningClick(button))
            .withIcon(LucideIcon.REFRESH_CW);

      GuiButtonClickHandler reconnectClick = button -> {
         String[] strings = new String[]{"igd", ""};
         String str4 = "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:ForceTermination xmlns:u=\"urn:schemas-upnp-org:service:WANIPConnection:1\" /></s:Body></s:Envelope>";

         for (String str5 : strings) {
            try {
               String str6 = "http://fritz.box:49000/" + str5 + "upnp/control/WANIPConn1";
               HttpURLConnection conn = (HttpURLConnection)new URL(str6).openConnection();
               conn.setRequestMethod("POST");
               conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
               conn.setRequestProperty("Connection", "close");
               conn.setRequestProperty("Content-Length", String.valueOf(str4.length()));
               conn.setRequestProperty("HOST", "fritz.box:49000");
               conn.setRequestProperty("SOAPACTION", "\"urn:schemas-upnp-org:service:WANIPConnection:1#ForceTermination\"");
               conn.setDoOutput(true);

               try (OutputStream outputStream = conn.getOutputStream()) {
                  outputStream.write(str4.getBytes("UTF-8"));
               }

               int responseCode = conn.getResponseCode();
               System.out.println("Response Code: " + responseCode);
            } catch (Exception e) {
               System.err.println("Fehler: " + e.getMessage());
            }
         }
      };

      this.addGlassButton(Math.round(innerX), Math.round(this.methodsRow1Y), Math.round(columnW), Math.round(row),
            "Reconnect", reconnectClick).withIcon(LucideIcon.REFRESH_CW);
      this.addGlassButton(Math.round(innerX + columnW + this.colGap), Math.round(this.methodsRow1Y),
            Math.round(columnW), Math.round(row), "Clipboard login", button4 -> this.onClipboardLoginClick(button4))
            .withIcon(LucideIcon.CLIPBOARD);
      this.addGlassButton(Math.round(innerX), Math.round(this.methodsRow2Y), Math.round(columnW), Math.round(row),
            "Device code login", button5 -> this.onDeviceCodeLoginClick(button5))
            .withIcon(LucideIcon.DEVICE_DESKTOP);
      this.addGlassButton(Math.round(innerX + columnW + this.colGap), Math.round(this.methodsRow2Y),
            Math.round(columnW), Math.round(row), "External browser login", button6 -> this.onExternalBrowserLoginClick(button6))
            .withIcon(LucideIcon.GLOBE);

      for (Object button : this.buttonList) this.signInButtons.add((GuiButton)button);
      int secondX = Math.round(innerX + columnW + this.colGap);
      this.switchButton = this.addGlassButton(Math.round(innerX), Math.round(this.manageRow1Y), Math.round(columnW),
            Math.round(row), "Switch account", button -> this.switchSelected())
            .withIcon(LucideIcon.LOGIN).withVariant(GlassMenuButton.Variant.PRIMARY);
      this.removeButton = this.addGlassButton(secondX, Math.round(this.manageRow2Y), Math.round(columnW), Math.round(row),
            "Remove account", button -> this.requestRemoval())
            .withIcon(LucideIcon.TRASH_2)
            .withVariant(GlassMenuButton.Variant.DANGER);

      boolean remInv = Boolean.TRUE.equals(this.removeInvalidAccounts.getValue());
      String toggleLabel = "Auto-remove invalid: " + (remInv ? "On" : "Off");
      this.cleanButton = this.addGlassButton(Math.round(innerX), Math.round(this.manageRow2Y),
            Math.round(columnW), Math.round(row), toggleLabel, button8 -> this.onToggleRemoveInvalidClick(button8))
            .withIcon(LucideIcon.ALERT_TRIANGLE)
            .withToggleState(remInv);

      this.linkButton = this.addGlassButton(secondX, Math.round(this.manageRow1Y), Math.round(columnW), Math.round(row),
            "Link Premium IRC", button9 -> this.onLinkSelectedPremiumClick(button9))
            .withIcon(LucideIcon.LINK);
      this.signOutButton = this.addGlassButton(Math.round(this.listX + this.listW - 100.0F),
            Math.round(this.rowsBottom + 10.0F), 100, Math.round(row), "Sign out", b -> this.signOut())
            .withIcon(LucideIcon.LOGOUT);
      int confirmY = Math.round(this.listTop + 96.0F);
      this.cancelButton = this.addGlassButton(Math.round(innerX), confirmY, Math.round(columnW), Math.round(row),
            "Cancel", b -> this.cancelPendingAction());
      this.confirmButton = this.addGlassButton(secondX, confirmY, Math.round(columnW), Math.round(row),
            "Remove from device", b -> this.removeConfirmed()).withVariant(GlassMenuButton.Variant.DANGER);

      GuiButtonClickHandler altshopClick = button10 -> {
         try {
            Desktop.getDesktop().browse(new URI("https://alts.fernan.club/"));
         } catch (URISyntaxException | IOException e2) {
            e2.printStackTrace();
         }
      };
      this.signInButtons.add(this.addGlassButton(Math.round(innerX), Math.round(this.methodsY + this.methodsH + 8.0F),
            Math.round(innerW), Math.round(row), "Fernan's Altshop", altshopClick).withIcon(LucideIcon.SHOPPING_CART));

      scrollBar.setBounds(
         Math.round(this.listX + this.listW - 10.0F),
         Math.round(this.rowsTop),
         Math.round(this.listX + this.listW - 5.0F),
         Math.round(this.rowsBottom - 10.0F)
      );
      scrollBar.setItemCount(accounts.size());
      this.refreshControls();
   }

   private void refreshControls() {
      this.removeButton.yPosition = this.cleanButton.yPosition = Math.round(this.manageRow2Y);
      if (this.selectedAccount != null && !accounts.contains(this.selectedAccount)) {
         this.selectedAccount = null;
         this.pendingRemoval = null;
         scrollBar.setItemCount(accounts.size());
      }
      boolean busy = this.loginPending();
      boolean confirming = this.pendingRemoval != null;
      boolean manage = !this.adding && !confirming && this.selectedAccount != null;
      this.emailOrTokenField.setVisible(this.adding);
      this.passwordField.setVisible(this.adding);
      // Legacy fields accept clicks even while their drawing is disabled.
      this.emailOrTokenField.yPosition = this.adding ? Math.round(this.emailFieldY) : -100;
      this.passwordField.yPosition = this.adding ? Math.round(this.passwordFieldY) : -100;
      if (!this.adding) {
         this.emailOrTokenField.setFocused(false);
         this.passwordField.setFocused(false);
      }
      for (GuiButton button : this.signInButtons) {
         button.visible = this.adding;
         button.enabled = !busy;
      }
      this.switchButton.visible = this.linkButton.visible = this.cleanButton.visible = this.removeButton.visible = manage;
      this.switchButton.enabled = manage && !busy && !this.selectedAccount.isActive();
      this.switchButton.displayString = busy ? "Signing in..." : manage && this.selectedAccount.isActive()
            ? "In use" : "Switch account";
      boolean linked = manage && IrcManager.getInstance().isLinkedAccount(this.selectedAccount);
      this.linkButton.displayString = linked ? "Linked to IRC" : "Link Premium IRC";
      this.linkButton.enabled = !busy && !linked;
      this.signOutButton.visible = !confirming && this.mc.getSession() != null
            && (this.mc.getSession().getAccountEntry() != null || IrcManager.isPremiumSession(this.mc.getSession()));
      this.signOutButton.enabled = this.removeButton.enabled = this.confirmButton.enabled = !busy;
      this.confirmButton.visible = this.cancelButton.visible = confirming;
   }

   @Override
   public void drawContent(int n, int n2, float f) {
      super.drawContent(n, n2, f);
      float row = TabbedMenuScreen.rowH();
      int hintColor = FIELD_HINT;

      if (this.adding && this.emailOrTokenField.getText().isEmpty()
            && !this.emailOrTokenField.isFocused()) {
         this.drawFieldPlaceholder("Username, email or token", this.emailOrTokenField.xPosition,
               this.emailOrTokenField.yPosition, Math.round(row), hintColor, menuBodyFont(), 8.0F);
      }

      if (this.adding && this.passwordField.getText().isEmpty() && !this.passwordField.isFocused()) {
         this.drawFieldPlaceholder("Optional for local profiles", this.passwordField.xPosition, this.passwordField.yPosition,
               Math.round(row), hintColor, menuBodyFont(), 8.0F);
      }

      this.drawAccountRows(n, n2);
      if (!this.adding && this.pendingRemoval == null) this.drawSelectedAccountDetails();
      scrollBar.updateAndDraw();
   }

   private void drawAccountRows(int mouseX, int mouseY) {
      if (accounts.isEmpty()) {
         return;
      }
      float rowH = 38.0F;
      float pitch = 42.0F;
      float innerPad = 2.0F;
      float barReserve = scrollBar.fitsWithoutScrolling() ? innerPad : 16.0F;
      float rowX = this.listX + innerPad;
      float rowW = Math.max(40.0F, this.listW - innerPad - barReserve);
      int clampedScrollOffset = (int)scrollBar.getClampedScrollOffset();

      AugustusGuiScreen.enableScissor(
         Math.round(this.listX + 2.0F),
         Math.round(this.rowsTop),
         Math.round(this.listX + this.listW - 2.0F),
         Math.round(this.rowsBottom - 8.0F)
      );
      float y = this.rowsTop + (float)clampedScrollOffset;
      for (int pass = 0; pass < 2; pass++) {
         for (AccountEntry accountEntry : (Iterable<AccountEntry>)(accounts)) {
            if (accountEntry.isMarked() != (pass == 0)) {
               continue;
            }
            accountEntry.drawEntry(Math.round(rowX), Math.round(y), Math.round(rowW), Math.round(rowH),
                  mouseX, mouseY, accountEntry == this.selectedAccount, this);
            menuRowRule(rowX, y + rowH, rowW);
            y += pitch;
         }
      }
      AugustusGuiScreen.disableScissor();
   }

   private void drawSelectedAccountDetails() {
      if (this.detailH <= 0.0F || this.selectedAccount == null) {
         return;
      }
      InterFontUtil face = menuSmallFont();
      if (face == null) {
         return;
      }
      float paragraph = 26.0F;
      float x = this.leftX + this.cardPad;
      float right = this.leftX + this.leftW - this.cardPad;
      float y = this.detailY + this.cardPad;

      menuSpreadRow("Login type", this.selectedAccount.displayType(), x, right, y);
      menuFadeDivider(x, y + paragraph - 5.0F, this.leftW);
      y += paragraph;
      String state = this.selectedAccount.isActive() ? "Active" : this.selectedAccount.isWorking() ? "Saved" : "Sign in again";
      menuSpreadRow("Status", state, x, right, y);
      menuFadeDivider(x, y + paragraph - 5.0F, this.leftW);
      y += paragraph;
      DateFormat dateInstance = DateFormat.getDateInstance(2);
      DateFormat timeInstance = DateFormat.getTimeInstance(3);
      String str6 = dateInstance.format(this.selectedAccount.getLastLoginTime());
      String str7 = timeInstance.format(this.selectedAccount.getLastLoginTime());
      menuSpreadRow("Last sign-in", str6 + " " + str7, x, right, y);
      menuFadeDivider(x, y + paragraph - 5.0F, this.leftW);
      y += paragraph;
      menuSpreadRow("Play time", this.selectedAccount.getPlayTimeMillis() / 60000L + " min", x, right, y);
      y += paragraph + 2.0F;

      int banned = this.countLoadedServerIcons(this.selectedAccount.getBannedServerIcons().values());
      if (banned > 0 && y + paragraph + 12 < this.detailY + this.detailH) {
         this.menuDetailLine("§7Banned on servers:", x, y, right);
         y += paragraph;
         this.drawServerIconRow(this.selectedAccount.getBannedServerIcons().values(), Math.round(x), Math.round(right),
               Math.round(y), 10);
         y += 14.0F;
      }

      int unbanned = this.countLoadedServerIcons(this.selectedAccount.getUnbannedServerIcons().values());
      if (unbanned > 0 && y + paragraph + 12 < this.detailY + this.detailH) {
         this.menuDetailLine("§7Unbanned on servers:", x, y, right);
         y += paragraph;
         this.drawServerIconRow(this.selectedAccount.getUnbannedServerIcons().values(), Math.round(x), Math.round(right),
               Math.round(y), 10);
      }
   }

   private void menuDetailLine(String text, float x, float y, float right) {
      InterFontUtil face = menuSmallFont();
      if (face == null) {
         return;
      }
      String line = text;
      float available = right - x;
      if (face.getStringWidthFormatted(line) > available) {
         String plain = InterFontUtil.stripFormatting(line);
         line = face.trimToWidth(plain, Math.max(0.0F, available - face.getStringWidth("..."))) + "...";
      }
      face.drawStringFormatted(line, (double)x, (double)y, Color.white.getRGB(), true);
   }

   private void drawServerIconRow(Collection items, int startX, int right, int y, int iconSize) {
      int cursorX = startX;
      for (TuplePair tuplePair : (Iterable<TuplePair>)(items)) {
         if (tuplePair.getSecond() != null && cursorX + iconSize <= right) {
            GlStateManager.color(1.0F, 1.0F, 1.0F);
            this.drawDetailServerIcon(cursorX, y, (ResourceLocation)tuplePair.getFirst(), iconSize);
            cursorX += iconSize + 3;
         }
      }
   }

   private void drawDetailServerIcon(int n, int n2, ResourceLocation location, int size) {
      this.mc.getTextureManager().bindTexture(location);
      GlStateManager.enableBlend();
      Gui.drawModalRectWithCustomSizedTexture(n, n2, 0.0F, 0.0F, size, size, (float)size, (float)size);
      GlStateManager.disableBlend();
   }

   public void loadSavedServerList() {
      try {
         this.savedServers.clear();
         NBTTagCompound tag = CompressedStreamTools.read(new File(this.mc.mcDataDir, "servers.dat"));
         if (tag == null) {
            return;
         }
         NBTTagList tagList = tag.getTagList("servers", 10);
         for (int i = 0; i < tagList.tagCount(); i++) {
            this.savedServers.add(ServerData.getServerDataFromNBTCompound(tagList.getCompoundTagAt(i)));
         }
      } catch (Exception e) {
      }
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      this.layoutCards();
      if (mouseY < this.rowsTop || mouseY >= this.rowsBottom - 8.0F || this.pendingRemoval != null) return;

      for (AccountEntry accountEntry : (Iterable<AccountEntry>)(accounts)) {
         accountEntry.mouseClicked(mouseX, mouseY, mouseButton);
         if ((mouseButton == 1 || mouseButton == 0)
               && RenderUtil.isHovered((float)accountEntry.getRenderX(), (float)accountEntry.getRenderY(),
                     (float)accountEntry.getRenderWidth(), (float)accountEntry.getRenderHeight(), mouseX, mouseY)) {
            this.selectedAccount = accountEntry;
            this.onMenuSubTabSelected(0);
            return;
         }
      }

      scrollBar.handleMouseClick((double)mouseX, (double)mouseY);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (this.pendingRemoval != null) return;
      if (keyCode == 28 || keyCode == 156) {
         if (this.adding) this.performFieldLogin();
         else this.switchSelected();
         return;
      }
      if (keyCode == 15 && this.adding) {
         boolean password = this.emailOrTokenField.isFocused();
         this.emailOrTokenField.setFocused(!password);
         this.passwordField.setFocused(password);
         return;
      }
      super.keyTyped(typedChar, keyCode);
      if (keyCode == 211 && !this.adding) this.requestRemoval();
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      scrollBar.handleMouseDrag((double)mouseY);
   }

   @Override
   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      scrollBar.handleMouseWheel();
   }

   public AccountManagerScreen() {
      super("Account Manager");
      this.activeLoginTask = null;
      this.savedServers = Lists.newArrayList();
      this.apiKey = new StringProperty(ClientSettingsConfigFile.abstractFeature, "API-Key", "");
      this.removeInvalidAccounts = new BooleanProperty(ClientSettingsConfigFile.abstractFeature,
            "RemoveInvalidAccounts", false);
      instance = this;
      this.loadRandomNames();
   }

   static {
      scrollBar = new ScrollBar(42);
   }

   // ---------------------------------------------------------------------------------------------
   // Behaviour - unchanged
   // ---------------------------------------------------------------------------------------------

   private void loginFromClipboard() {
      if (this.activeLoginTask == null || this.activeLoginTask.isDone()) {
         String clipboardString = GuiScreen.getClipboardString();
         String[] parts = clipboardString.split(":");
         if (parts.length == 1 && parts[0].contains("@alt")) {
            this.setActiveLoginTask(CompletableFuture.runAsync(() -> loginClipboardAlteningToken(parts)));
         } else if (clipboardString.startsWith("eyJra") && clipboardString.length() > 16) {
            this.setActiveLoginTask(CompletableFuture.runAsync(() -> loginClipboardAccessToken(clipboardString)));
         } else if (parts.length == 1) {
            this.setActiveLoginTask(CompletableFuture.runAsync(() -> loginClipboardEasyMc(clipboardString)));
         } else if (parts.length == 2) {
            this.setActiveLoginTask(CompletableFuture.runAsync(() -> {
               AccountAuthenticator.loginMicrosoftCredentials(parts[0], parts[1]);
            }));
         }
      }
   }

   private void loadRandomNames() {
      randomNames.clear();
      String str = Augustus.getInstance().getName().toLowerCase() + "/names";
      ClientFileUtil.extractResource("assets/augustus/RandomNames.txt", str, false);

      try {
         BufferedReader reader = new BufferedReader(new FileReader(ClientPaths.CLIENT_DIR + "/names/RandomNames.txt"));
         String str3;
         while ((str3 = reader.readLine()) != null) {
            if (!str3.equals("")) {
               randomNames.add(str3.trim());
            }
         }
         reader.close();
      } catch (IOException e) {
      }

      Collections.shuffle(randomNames);
   }

   private static void loginAlteningApiKey(String str) {
      AccountAuthenticator.generateAndLoginTheAltening(str);
   }

   private void loginInputCredentials() {
      AccountAuthenticator.loginMicrosoftCredentials(this.emailOrTokenField.getText(), this.passwordField.getText());
   }

   private void performFieldLogin() {
      if (this.activeLoginTask == null || this.activeLoginTask.isDone()) {
         if (this.emailOrTokenField.getText().isEmpty() && this.passwordField.getText().isEmpty()) {
            CompletableFuture completableFuture = CompletableFuture.runAsync(() -> {
               String str;
               if (ThreadLocalRandom.current().nextBoolean()) {
                  str = SyllableUsernameGenerator.generateUsername();
               } else {
                  str = AltUsernameGenerator.generateUsername(16);
               }
               AccountAuthenticator.loginCracked(str, false);
            });
            this.setActiveLoginTask(completableFuture);
         } else if (!this.emailOrTokenField.getText().isEmpty() && !this.passwordField.getText().isEmpty()) {
            this.setActiveLoginTask(CompletableFuture.runAsync(() -> this.loginInputCredentials()));
         } else if (!this.emailOrTokenField.getText().isEmpty() && this.passwordField.getText().isEmpty()) {
            String str2 = this.emailOrTokenField.getText().trim();
            if (str2.contains("@alt")) {
               this.setActiveLoginTask(CompletableFuture.runAsync(() -> loginInputAlteningToken(str2)));
            } else if (str2.contains(":") && str2.contains("@")) {
               String[] parts = str2.split(":");
               this.setActiveLoginTask(CompletableFuture.runAsync(() -> loginSplitCredentials(parts)));
            } else if (str2.startsWith("eyJra") && str2.length() > 16) {
               this.setActiveLoginTask(CompletableFuture.runAsync(() -> {
                  AccountAuthenticator.loginWithAccessToken(str2);
               }));
            } else {
               this.setActiveLoginTask(CompletableFuture.runAsync(() -> {
                  AccountAuthenticator.loginCracked(str2, true);
               }));
            }
         }
      }
   }

   private void switchSelected() {
      if (this.selectedAccount != null && accounts.contains(this.selectedAccount)) {
         this.selectedAccount.authenticateAsync();
      }
   }

   private void requestRemoval() {
      if (this.loginPending() || this.selectedAccount == null) return;
      this.setStatus(null, null);
      this.pendingRemoval = this.selectedAccount;
      this.refreshControls();
   }

   private void removeConfirmed() {
      AccountEntry removed = this.pendingRemoval;
      if (removed == null || this.loginPending() || !accounts.remove(removed)) return;
      this.pendingRemoval = null;
      IrcManager irc = IrcManager.getInstance();
      if (irc.isLinkedAccount(removed)) irc.clearLinkedPremium();
      if (EasyMcAuthenticator.previousSession != null && EasyMcAuthenticator.previousSession.getAccountEntry() == removed) {
         EasyMcAuthenticator.previousSession = null;
      }
      if (removed.isActive()) this.useTemporaryProfile();
      this.selectedAccount = this.mc.getSession().getAccountEntry();
      if (this.selectedAccount == null && !accounts.isEmpty()) this.selectedAccount = (AccountEntry)accounts.get(0);
      this.adding = accounts.isEmpty();
      scrollBar.setItemCount(accounts.size());
      Augustus.getInstance().getConfigManager().saveAllAsync();
      this.setStatus("Removed " + removed.getUsername() + " from this device", Color.GREEN);
      this.refreshControls();
      AccountAuthenticator.playSuccessSound();
   }

   private void useTemporaryProfile() {
      IrcManager.getInstance().disableAutoNick();
      String name = "Player" + ThreadLocalRandom.current().nextInt(1000, 10000);
      this.mc.setSession(new Session(name, "", "", "legacy", null, null));
      AccountAuthenticator.recordLoggedInUsername(name);
   }

   private void signOut() {
      if (this.loginPending()) return;
      if (IrcManager.isPremiumSession(this.mc.getSession()) && this.mc.getSession().getAccountEntry() == null) {
         IrcManager.getInstance().clearLinkedPremium();
      }
      this.useTemporaryProfile();
      Augustus.getInstance().getConfigManager().saveAllAsync();
      this.setStatus("Signed out. Using a temporary local profile.", Color.GREEN);
      this.refreshControls();
   }

   private void onLinkSelectedPremiumClick(GuiButton button) {
      if (this.selectedAccount != null && net.augustus.irc.IrcManager.isMicrosoftType(this.selectedAccount.getLoginType())) {
         net.augustus.irc.IrcManager.getInstance().linkAccountEntry(this.selectedAccount);
         this.setStatus("Linking " + this.selectedAccount.getUsername() + " to IRC...", Color.GREEN);
         AccountAuthenticator.playSuccessSound();
      } else {
         net.augustus.irc.IrcManager.getInstance().startInteractiveMicrosoftLink();
         this.setStatus("Opening Microsoft login for IRC...", Color.ORANGE);
      }
   }

   private static void loginClipboardEasyMc(String str) {
      AccountAuthenticator.loginEasyMc(str);
   }

   private void onExternalBrowserLoginClick(GuiButton button) {
      this.startExternalBrowserLogin();
   }

   public void setActiveLoginTask(CompletableFuture completableFuture) {
      this.activeLoginTask = completableFuture;
   }

   private TuplePair loadServerIconTexture(ServerData serverData, ResourceLocation location) {
      DynamicTexture dynamicTexture = null;
      if (serverData.getBase64EncodedIconData() == null) {
         this.mc.getTextureManager().deleteTexture(location);
         dynamicTexture = null;
      } else {
         ByteBuf buf = Unpooled.copiedBuffer(serverData.getBase64EncodedIconData(), Charsets.UTF_8);
         ByteBuf buf2 = Base64.decode(buf);

         BufferedImage image;
         try {
            image = TextureUtil.readBufferedImage(new ByteBufInputStream(buf2));
            Validate.validState(image.getWidth() == 64, "Must be 64 pixels wide", new Object[0]);
            Validate.validState(image.getHeight() == 64, "Must be 64 pixels high", new Object[0]);
         } catch (Throwable e) {
            serverData.setBase64EncodedIconData((String)null);
            return new TuplePair(location, null);
         } finally {
            buf.release();
            buf2.release();
         }

         dynamicTexture = new DynamicTexture(image.getWidth(), image.getHeight());
         this.mc.getTextureManager().loadTexture(location, dynamicTexture);

         try {
            image.getRGB(0, 0, image.getWidth(), image.getHeight(), dynamicTexture.getTextureData(), 0,
                  image.getWidth());
         } catch (Throwable e2) {
         }

         dynamicTexture.updateDynamicTexture();
      }

      return new TuplePair(location, dynamicTexture);
   }

   private static void loginClipboardAccessToken(String str) {
      AccountAuthenticator.loginWithAccessToken(str);
   }

   private static void loginSplitCredentials(String[] strings) {
      AccountAuthenticator.loginMicrosoftCredentials(strings[0], strings[1]);
   }

   public void startExternalBrowserLogin() {
      if (!this.loginPending()) this.setActiveLoginTask(CompletableFuture.runAsync(AccountAuthenticator::loginExternalBrowser));
   }

   private static void loginClipboardAlteningToken(String[] strings) {
      AccountAuthenticator.loginTheAlteningToken(strings[0]);
   }

   public CompletableFuture getActiveLoginTask() {
      return this.activeLoginTask;
   }

   private void onClipboardLoginClick(GuiButton button) {
      this.loginFromClipboard();
   }

   private void onLoginButtonClick(GuiButton button) {
      this.performFieldLogin();
   }

   private void onGenerateAlteningClick(GuiButton button) {
      this.generateAlteningAccount();
   }

   private void onToggleRemoveInvalidClick(GuiButton button) {
      boolean next = !Boolean.TRUE.equals(this.removeInvalidAccounts.getValue());
      this.removeInvalidAccounts.setValue(Boolean.valueOf(next));
      button.displayString = "Auto-remove invalid: " + (next ? "On" : "Off");
      if (button instanceof GlassMenuButton) {
         ((GlassMenuButton)button).setToggleState(next);
      }
   }

   private void onDeviceCodeLoginClick(GuiButton button) {
      this.startDeviceCodeLogin();
   }

   public void startDeviceCodeLogin() {
      if (!this.loginPending()) this.setActiveLoginTask(CompletableFuture.runAsync(AccountAuthenticator::loginDeviceCode));
   }

   private void generateAlteningAccount() {
      String clipboardString = getClipboardString();
      if (clipboardString.contains("api-")) {
         this.apiKey.setValue(clipboardString);
      }

      if (this.activeLoginTask == null || this.activeLoginTask.isDone()) {
         String value = (String)this.apiKey.getValue();
         if (value != null && !value.isEmpty()) {
            this.setActiveLoginTask(CompletableFuture.runAsync(() -> loginAlteningApiKey(value)));
         }
      }
   }

   private int countLoadedServerIcons(Collection items) {
      int n = 0;
      for (TuplePair tuplePair : (Iterable<TuplePair>)(items)) {
         if (tuplePair.getSecond() != null) {
            n++;
         }
      }
      return n;
   }

   private static void loginInputAlteningToken(String str) {
      AccountAuthenticator.loginTheAlteningToken(str);
   }
}
