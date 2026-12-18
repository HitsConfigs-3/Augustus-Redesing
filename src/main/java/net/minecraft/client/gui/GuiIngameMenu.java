package net.minecraft.client.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.clickgui.HudEditorScreen;
import net.augustus.irc.ClientLevelSystem;
import net.augustus.irc.IrcManager;
import net.augustus.ui.menu.AbstractMainMenuScreen;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.menu.ClientTabContainerScreen;
import net.augustus.ui.menu.HomeServerStatus;
import net.augustus.ui.menu.IrcMenuTab;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MaskedTexture;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.multiplayer.ServerListHost;
import net.augustus.utils.render.BlurComponent;
import net.minecraft.client.gui.achievement.GuiAchievements;
import net.minecraft.client.gui.achievement.GuiStats;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.network.OldServerPinger;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.resources.I18n;
import net.minecraft.stats.StatList;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import wdl.WDLHooks;

/** All actions live in one keyboard-navigable column. The stage on the right is informational. */
public class GuiIngameMenu extends GuiScreen implements ServerListHost {
   private static final MaskedTexture BRAND = MaskedTexture.of("/assets/augustus/textures/menu/logo_mark.png");
   private static final int HUD = 1002, RECONNECT = 1003, DOWNLOAD = 1464093811, GEAR = 1464093807;
   private final OldServerPinger pinger = new OldServerPinger();
   private final List<GuiButton> rows = new ArrayList<>();
   private ServerData reconnectServerData;
   private String hoveringText, session;
   private boolean customLayout, local;
   private int left, top, panelW, panelH, inset, rowH, gap, brandH, focus, pendingClose;
   private float reveal;
   private GuiButton gear;
   private ITextureObject serverIcon;

   private static String tr(String key) {
      return I18n.format(key, new Object[0]);
   }

   protected final void baseDrawScreen(int mouseX, int mouseY, float partialTicks) {
      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   protected final void baseMouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
   }

   protected final void baseKeyTyped(char typedChar, int keyCode) throws IOException {
      super.keyTyped(typedChar, keyCode);
   }

   protected final void baseUpdateScreen() {
      super.updateScreen();
   }

   private GuiButton add(int id, String key) {
      GuiButton b = new GuiButton(id, 0, 0, 200, 20, tr(key));
      this.buttonList.add(b);
      return b;
   }

   @Override
   public void initGui() {
      buttonList.clear();
      rows.clear();
      gear = null;
      focus = pendingClose = 0;
      local = mc.isIntegratedServerRunning();
      customLayout = !(ClientManagers.moduleManager.invisMode.isToggled()
            && ClientManagers.moduleManager.invisMode.shouldDisableCustomEscapeMenu());
      // Keep the quit button at index zero for the existing menu hooks.
      GuiButton quit = add(1, local ? "menu.returnToMenu" : "menu.disconnect");
      rows.add(add(4, "menu.returnToGame"));
      rows.add(add(0, "menu.options"));
      if (customLayout) {
         rows.add(add(1000, "augustus.pause.client"));
         rows.add(add(HUD, "augustus.pause.hud"));
      }
      rows.add(add(5, "gui.achievements"));
      rows.add(add(6, "gui.stats"));
      ServerData server = mc.getCurrentServerData();
      serverIcon = null;
      if (local) {
         session = mc.getIntegratedServer().getWorldName();
         if (!mc.getIntegratedServer().getPublic()) rows.add(add(7, "menu.shareToLan"));
      } else {
         session = tr("menu.multiplayer");
         if (server != null && server.serverIP != null && !server.serverIP.isEmpty()) {
            if (!mc.gameSettings.hideServerAddress) session = HomeServerStatus.displayName(server);
            serverIcon = mc.getTextureManager().getTexture(new ResourceLocation("servers/" + server.serverIP + "/icon"));
            if (customLayout) rows.add(add(RECONNECT, "augustus.pause.reconnect"));
         }
         if (customLayout) {
            rows.add(add(1001, "selectServer.direct"));
            int start = buttonList.size();
            WDLHooks.injectWDLButtons(this, buttonList);
            if (buttonList.size() >= start + 2) {
               rows.add((GuiButton)buttonList.get(start));
               gear = (GuiButton)buttonList.get(start + 1);
            }
         }
      }
      rows.add(quit);
      if (!customLayout) {
         int y = (height - rows.size() * 24) / 2;
         for (GuiButton b : rows) {
            b.xPosition = width / 2 - 100;
            b.yPosition = y;
            y += 24;
         }
         return;
      }
      inset = Math.max(8, Math.min(18, height / 30));
      panelW = Math.min(Math.max(174, width * 30 / 100), 280);
      left = Math.max(8, (width - panelW * 3) / 3);
      brandH = Math.min(42, height / 11);
      gap = Math.max(2, height / 104);
      int fixed = 2 * inset + brandH + gap * (rows.size() + 2);
      rowH = Math.min(34, (height - 2 * inset - fixed) / rows.size());
      panelH = fixed + rows.size() * rowH;
      top = (height - panelH) / 2;
      int y = top + inset + brandH + gap;
      for (GuiButton b : rows) {
         if (b == quit) y += gap * 2;
         b.xPosition = left + inset;
         b.yPosition = y;
         b.height = rowH;
         b.width = panelW - inset * 2;
         if (b.id == DOWNLOAD && gear != null) {
            b.width -= rowH + gap;
            gear.xPosition = b.xPosition + b.width + gap;
            gear.yPosition = y;
            gear.width = gear.height = rowH;
         }
         y += rowH + gap;
      }
      if (gear != null) rows.add(rows.size() - 1, gear);
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiAnimation.beginFrame();
      drawDefaultBackground();
      if (!customLayout) {
         super.drawScreen(mouseX, mouseY, partialTicks);
         return;
      }
      reveal = UiAnimation.moveTowards(reveal, pendingClose == 0 ? 1 : 0, pendingClose == 0 ? 6.5F : 10);
      if (pendingClose != 0 && reveal <= 0.001F) {
         finish(pendingClose);
         return;
      }
      float t = UiAnimation.easeOutCubic(reveal);
      GlassBackdrop.beginGlassFrame();
      float blur = Math.min(12, UiTheme.blurRadius());
      if (blur > 0.1F) {
         BlurComponent.drawLiquidGlass(0, 0, width, height, 0, 0, 0, 0, blur * t, 0, 0, 0, 0, 0, 0, 0, 1, 0.56F * t);
      }
      drawGradientRect(0, 0, width, height, UiTheme.scaleAlpha(0x40060812, t), UiTheme.scaleAlpha(0x9805050E, t));
      float x = left - (1 - t) * 14;
      int accent = UiTheme.accentColor();
      GlassRenderer.drawSoftShadow(x, top, panelW, panelH, 12, 14, 4, UiTheme.scaleAlpha(0x80000000, t));
      GlassRenderer.drawRoundedGradientBox(x, top, panelW, panelH, 12, UiTheme.scaleAlpha(UiTheme.withAlpha(UiTheme.menuPillFillTopArgb(), 220), t),
            UiTheme.scaleAlpha(0xEB0C0B15, t), UiTheme.scaleAlpha(0x36FFFFFF, t), 1, 0);
      float logo = brandH * 0.76F;
      BRAND.draw(x + inset, top + inset, logo * 0.92F, logo, accent, UiTheme.scaleAlpha(-1, t), UiTheme.scaleAlpha(-1, t));
      ClientMenuTab.menuHeading("AUGUSTUS", x + inset + logo + 7, top + inset + (logo - ClientMenuTab.menuHeadingHeight()) / 2,
            UiTheme.scaleAlpha(0xFFF7F6FF, t));
      for (int i = 0; i < rows.size(); i++) {
         GuiButton b = rows.get(i);
         float bx = b.xPosition + x - left;
         boolean hot = b.enabled && (hit(b, mouseX, mouseY) || focus == i);
         float hover = UiAnimation.smoothState("pause." + b.id, hot ? 1 : 0, 18);
         boolean primary = b.id == 4;
         int ink = !b.enabled ? 0xFF9996A3 : primary ? 0xFF191622 : b.id == 1 ? 0xFFFFACB6 : 0xFFF5F5FA;
         int fill = primary ? 0xFFF3F1FF : UiTheme.withAlpha(b.id == 1 ? 0xFFFF526B : accent, Math.round((b.id == 1 ? 24 : 6) + 66 * hover));
         GlassRenderer.drawRoundedBox(bx, b.yPosition, b.width, rowH, 5, UiTheme.scaleAlpha(fill, t),
               UiTheme.scaleAlpha(0xBAFFFFFF, hover * t), 0.8F);
         ink = UiTheme.scaleAlpha(ink, t);
         float cy = b.yPosition + rowH / 2.0F;
         icon(b.id).drawCentered(b == gear ? bx + rowH / 2.0F : bx + 14, cy, Math.min(13, rowH * 0.6F), ink);
         if (b != gear) {
            ClientMenuTab.menuText(ClientMenuTab.menuFit(b.displayString, b.width - 36), bx + 27, cy - ClientMenuTab.menuTextHeight() / 2, ink);
         }
      }
      drawSession(mouseX, mouseY, t);
   }

   private void drawSession(int mouseX, int mouseY, float t) {
      if (mc.thePlayer == null || mc.theWorld == null) return;
      int start = left + panelW + inset;
      int w = Math.min(width - start - inset, 254);
      int cx = (start + width - inset) / 2;
      int y = top + 1;
      int bottom = top + panelH;
      int white = UiTheme.scaleAlpha(0xFFF8F7FF, t);
      int muted = UiTheme.scaleAlpha(0xFFDBDDEA, t);
      GlassRenderer.drawRadialGlow(0, 0, width, height, 0, cx, y, w * 0.8F, 70, 2, 2, UiTheme.scaleAlpha(0xAF060814, t));
      String name = ClientMenuTab.menuFit(ClientMenuTab.menuHeadingFont(), session, w - 24);
      float nameWidth = ClientMenuTab.menuHeadingFont().getStringWidth(name);
      float nameX = cx - nameWidth / 2 + (serverIcon == null ? 0 : 10);
      if (serverIcon != null) {
         GlStateManager.color(1, 1, 1, t);
         GlStateManager.bindTexture(serverIcon.getGlTextureId());
         Gui.drawModalRectWithCustomSizedTexture((int)nameX - 21, y - 1, 0, 0, 16, 16, 16, 16);
         GlStateManager.color(1, 1, 1, 1);
      }
      ClientMenuTab.menuHeading(name, nameX, y, white);
      String info;
      if (local) {
         int minutes = mc.thePlayer.getStatFileWriter().readStat(StatList.minutesPlayedStat) / 1200;
         String mode = mc.theWorld.getWorldInfo().isHardcoreModeEnabled() ? "hardcore" : mc.playerController.getCurrentGameType().getName();
         info = tr("gameMode." + mode) + "  ·  " + minutes / 60 + "h " + minutes % 60 + "m";
      } else {
         NetworkPlayerInfo player = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
         info = mc.getNetHandler().getPlayerInfoMap().size() + " " + tr("augustus.pause.players")
               + (player == null ? "" : "  ·  " + player.getResponseTime() + " ms");
      }
      ClientMenuTab.menuTextCentered(ClientMenuTab.menuFit(info, w), cx, y + 18, muted);
      int feet = bottom - 54;
      int scale = Math.min((feet - y - 41) / 2, (int)(w * 0.55F));
      if (scale > 10 && t > 0.03F) {
         RenderManager renderer = mc.getRenderManager();
         float yaw = renderer.playerViewY;
         boolean shadow = renderer.isRenderShadow();
         GlStateManager.enableDepth();
         try {
            GuiInventory.drawEntityOnScreen(cx, feet + (int)((1 - t) * 12), scale,
                  (cx - mouseX) * 0.12F, (feet - scale * 1.55F - mouseY) * 0.14F, mc.thePlayer);
         } finally {
            renderer.setPlayerViewY(yaw);
            renderer.setRenderShadow(shadow);
            GlStateManager.disableDepth();
            GlStateManager.disableColorMaterial();
            GlStateManager.color(1, 1, 1, 1);
         }
      }
      long played = IrcManager.getInstance().getPlayTimeMillis();
      float progress = ClientLevelSystem.progressWithinLevel(played);
      int profileX = cx - w / 2;
      GlassRenderer.drawRoundedBox(profileX, bottom - 45, w, 45, 7, UiTheme.scaleAlpha(0xC010101C, t), UiTheme.scaleAlpha(0x33FFFFFF, t), 1);
      mc.getTextureManager().bindTexture(mc.thePlayer.getLocationSkin());
      GlStateManager.color(1, 1, 1, t);
      Gui.drawScaledCustomSizeModalRect(profileX + 9, bottom - 37, 8, 8, 8, 8, 19, 19, 64, 64);
      GlStateManager.color(1, 1, 1, 1);
      ClientMenuTab.menuText(ClientMenuTab.menuFit(mc.thePlayer.getName(), w - 46), profileX + 35, bottom - 40, white);
      String level = tr("augustus.pause.level") + " " + ClientLevelSystem.levelForPlayTime(played) + "  ·  " + Math.round(progress * 100) + "%";
      ClientMenuTab.menuSmallText(level, profileX + 35, bottom - 27, muted);
      GlassRenderer.drawRoundedRect(profileX + 9, bottom - 10, w - 18, 3, 1.5F, UiTheme.scaleAlpha(0x42FFFFFF, t));
      GlassRenderer.drawRoundedRect(profileX + 9, bottom - 10, (w - 18) * progress, 3, 1.5F, UiTheme.scaleAlpha(UiTheme.accentColor(), t));
   }

   private static LucideIcon icon(int id) {
      switch (id) {
         case 4: return LucideIcon.PLAYER_PLAY;
         case 1: return LucideIcon.LOGOUT;
         case 5: return LucideIcon.TROPHY;
         case 6: return LucideIcon.CHART_BAR;
         case 7: return LucideIcon.BROADCAST;
         case HUD: return LucideIcon.EDIT_HUD;
         case 1000: return LucideIcon.SHIELD;
         case 1001: return LucideIcon.LINK;
         case RECONNECT: return LucideIcon.REFRESH_CW;
         case DOWNLOAD: return LucideIcon.DOWNLOAD;
         case GEAR: return LucideIcon.SLIDERS_HORIZONTAL;
         default: return LucideIcon.SETTINGS;
      }
   }

   private static boolean hit(GuiButton b, int x, int y) {
      return x >= b.xPosition && x < b.xPosition + b.width && y >= b.yPosition && y < b.yPosition + b.height;
   }

   @Override
   public void mouseClicked(int x, int y, int button) throws IOException {
      if (customLayout && (pendingClose != 0 || reveal < 0.95F)) return;
      if (customLayout && button == 0) {
         int start = left + panelW + inset;
         int cx = (start + width - inset) / 2;
         if (Math.abs(x - cx) < Math.min(width - start - inset, 254) / 2 && y >= top + panelH - 45 && y < top + panelH) {
            mc.displayGuiScreen(new ClientTabContainerScreen(this, Augustus.getInstance().getClientTabManager().indexOf(IrcMenuTab.class)));
            return;
         }
      }
      super.mouseClicked(x, y, button);
   }

   @Override
   public void keyTyped(char ch, int key) throws IOException {
      if (!customLayout) { super.keyTyped(ch, key); return; }
      if (pendingClose != 0) return;
      if (key == Keyboard.KEY_ESCAPE) pendingClose = 4;
      else if (key == Keyboard.KEY_UP || key == Keyboard.KEY_DOWN || key == Keyboard.KEY_TAB) {
         int delta = key == Keyboard.KEY_UP || key == Keyboard.KEY_TAB && isShiftKeyDown() ? -1 : 1;
         do { focus = Math.floorMod(focus + delta, rows.size()); } while (!rows.get(focus).enabled);
      } else if ((key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) && !Keyboard.isRepeatEvent()) {
         GuiButton b = rows.get(focus);
         b.playPressSound(mc.getSoundHandler());
         actionPerformed(b);
      }
   }

   @Override
   public void actionPerformed(GuiButton b) throws IOException {
      if (!b.enabled || pendingClose != 0) return;
      switch (b.id) {
         case 0: mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)); break;
         case 1: case 4:
            if (customLayout) pendingClose = b.id; else finish(b.id);
            break;
         case 5: mc.displayGuiScreen(new GuiAchievements(this, mc.thePlayer.getStatFileWriter())); break;
         case 6: mc.displayGuiScreen(new GuiStats(this, mc.thePlayer.getStatFileWriter())); break;
         case 7: mc.displayGuiScreen(new GuiShareToLan(this)); break;
         case 1000: mc.displayGuiScreen(new ClientTabContainerScreen(this, 0)); break;
         case HUD: mc.displayGuiScreen(new HudEditorScreen(this)); break;
         case 1001:
            reconnectServerData = new ServerData("", "", false);
            mc.displayGuiScreen(new GuiScreenServerList(this, reconnectServerData));
            break;
         case RECONNECT:
            reconnectServerData = mc.getCurrentServerData();
            if (reconnectServerData != null) pendingClose = RECONNECT;
            break;
         default: WDLHooks.handleWDLButtonClick(this, b);
      }
   }

   private void finish(int action) {
      pendingClose = 0;
      if (action == 4) {
         mc.displayGuiScreen(null);
         mc.setIngameFocus();
         return;
      }
      mc.theWorld.sendQuittingDisconnectingPacket();
      mc.loadWorld(null);
      GuiScreen home = AbstractMainMenuScreen.createMainMenuScreen();
      if (local) mc.displayGuiScreen(home);
      else {
         GuiMultiplayer list = new GuiMultiplayer(home);
         mc.displayGuiScreen(action == RECONNECT ? new GuiConnecting(list, mc, reconnectServerData) : list);
      }
   }

   public void confirmClicked(boolean result, int id) {
      if (result) finish(RECONNECT); else mc.displayGuiScreen(this);
   }

   public void setHoveringText(String text) { hoveringText = text; }
   public OldServerPinger getOldServerPinger() { return pinger; }
   public void renderHoveringText(GuiScreen screen, int x, int y) {
      if (hoveringText != null) screen.drawHoveringText(Arrays.asList(hoveringText.split("\n")), x, y);
   }
}
