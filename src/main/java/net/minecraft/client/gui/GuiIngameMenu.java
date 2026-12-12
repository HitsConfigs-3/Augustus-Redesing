package net.minecraft.client.gui;

import com.google.common.base.Splitter;
import com.google.common.collect.Lists;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.ui.menu.AbstractMainMenuScreen;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.menu.ClientTabContainerScreen;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MaskedTexture;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.multiplayer.ServerListHost;
import net.augustus.utils.render.BlurComponent;
import net.minecraft.client.gui.achievement.GuiAchievements;
import net.minecraft.client.gui.achievement.GuiStats;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.OldServerPinger;
import net.minecraft.client.resources.I18n;
import wdl.WDLHooks;

/**
 * The in-game pause menu, laid out after the reference the user asked to copy: a full-bleed blurred,
 * darkened scene with the brand badge and a vertical navigation list on the left, a titled column of
 * session actions on the right, and a bottom band carrying the player's level, name and input hints.
 *
 * <p>Only the drawing, the geometry and the presentation envelope live here. The interactive controls
 * are still the same {@link GuiButton}s with the same ids and the same {@code actionPerformed} switch,
 * so the WDL hooks ({@link WDLHooks}, which expect {@code buttonList.get(0)} to be the quit/return
 * button) and every screen transition keep working untouched. The buttons are positioned for the new
 * layout and painted by this class instead of by {@link GuiButton#drawButton}: the reference's rows are
 * flat labels on a single highlighted plate, not centered glass pills. Interaction is unchanged,
 * because {@link GuiScreen#mouseClicked} hit-tests the {@code buttonList} geometrically.</p>
 *
 * <p>The blur is real: the live frame is blurred with the client's own per-frame Kawase capture
 * ({@link GlassBackdrop} + {@link BlurComponent}) and graded with violet / magenta / cyan washes, and
 * the hover plate is {@link GlassRenderer#drawRoundedGradientBoxHorizontal} - the primitive that exists
 * precisely because "the reference draws its selected item as a plate that is brightest on its leading
 * edge".</p>
 */
public class GuiIngameMenu extends GuiScreen implements ServerListHost {
   private ServerData reconnectServerData;
   private static final OldServerPinger oldServerPinger = new OldServerPinger();
   private String hoveringText;

   /** The Augustus badge, drawn top-left as the reference draws its monogram, recoloured to the accent. */
   private static final MaskedTexture BRAND = MaskedTexture.of("/assets/augustus/textures/menu/logo_badge.png");

   /** True while the redesigned layout is in charge; false is the InvisMode fallback. */
   private boolean customLayout;
   /** Rows painted as left navigation, in visual order. */
   private final List<GuiButton> sidebarRows = new ArrayList<GuiButton>();
   /** Rows painted in the right-hand, titled action column. */
   private final List<GuiButton> actionRows = new ArrayList<GuiButton>();
   /** The two WDL buttons, when the mod injected them; the gear is drawn apart from the status row. */
   private GuiButton wdlStatus;
   private GuiButton wdlGear;

   // Geometry resolved once per open, in raw GUI px, shared by the painter and the hit-tests.
   private boolean showLevelStrip;
   private int pad;
   private int brandH;
   private int sideX;
   private int sideW;
   private int rowH;
   private int rowGap;
   private int colX;
   private int colW;
   private int colRight;
   private int contentTop;
   private int actionHeadY;
   private int actionTop;
   private int actionRowH;
   private int bottomBandTop;
   private int levelStripX;
   private int levelStripY;
   private int levelStripW;
   private int levelStripH;

   // Presentation envelope: 0 hidden, 1 shown. Drives the fade, the slide and the blur strength.
   private float reveal = 0.0F;
   private boolean closing;
   /** Deferred action once the exit envelope finishes: 0 none, 1 back to game, 2 save and quit. */
   private int pendingClose;
   private float offBrand;
   private float offSide;
   private float offCol;
   private float offBottom;

   @Override
   public void initGui() {
      this.buttonList.clear();
      this.sidebarRows.clear();
      this.actionRows.clear();
      this.wdlStatus = null;
      this.wdlGear = null;

      boolean hideCustomMenu = ClientManagers.moduleManager.invisMode.isToggled()
         && ClientManagers.moduleManager.invisMode.shouldDisableCustomEscapeMenu();
      this.customLayout = !hideCustomMenu;

      // Button index 0 must remain the quit/return button because WDLHooks expects get(0) when injecting.
      String quitLabel = this.mc.isIntegratedServerRunning()
         ? I18n.format("menu.returnToMenu", new Object[0])
         : I18n.format("menu.disconnect", new Object[0]);
      GuiButton quitBtn = new GuiButton(1, 0, 0, 200, 20, quitLabel);
      GuiButton backBtn = new GuiButton(4, 0, 0, 200, 20, I18n.format("menu.returnToGame", new Object[0]));
      GuiButton achBtn = new GuiButton(5, 0, 0, 200, 20, I18n.format("gui.achievements", new Object[0]));
      GuiButton statsBtn = new GuiButton(6, 0, 0, 200, 20, I18n.format("gui.stats", new Object[0]));
      GuiButton optBtn = new GuiButton(0, 0, 0, 200, 20, I18n.format("menu.options", new Object[0]));
      GuiButton lanBtn = new GuiButton(7, 0, 0, 200, 20, I18n.format("menu.shareToLan", new Object[0]));
      lanBtn.enabled = this.mc.isSingleplayer() && !this.mc.getIntegratedServer().getPublic();

      this.buttonList.add(quitBtn);
      this.buttonList.add(backBtn);
      this.buttonList.add(achBtn);
      this.buttonList.add(statsBtn);

      GuiButton augBtn = null;
      GuiButton directBtn = null;
      if (!hideCustomMenu) {
         augBtn = new GuiButton(1000, 0, 0, 200, 20, Augustus.getInstance().getName());
         directBtn = new GuiButton(1001, 0, 0, 200, 20, I18n.format("selectServer.direct", new Object[0]));
         this.buttonList.add(augBtn);
         this.buttonList.add(directBtn);
      }

      this.buttonList.add(optBtn);
      this.buttonList.add(lanBtn);

      int beforeWdl = this.buttonList.size();
      if (!hideCustomMenu) {
         WDLHooks.injectWDLButtons(this, this.buttonList);
      }
      if (this.buttonList.size() > beforeWdl) {
         this.wdlStatus = (GuiButton)this.buttonList.get(beforeWdl);
         this.wdlGear = (GuiButton)this.buttonList.get(beforeWdl + 1);
      }

      if (!this.customLayout) {
         this.layoutVanillaFallback();
         return;
      }

      this.layoutReference();

      // Navigation list; the WDL "download world" row closes the list, as its last entry.
      this.sidebarRows.add(backBtn);
      this.sidebarRows.add(achBtn);
      this.sidebarRows.add(statsBtn);
      if (augBtn != null) {
         this.sidebarRows.add(augBtn);
      }
      if (directBtn != null) {
         this.sidebarRows.add(directBtn);
      }
      this.sidebarRows.add(optBtn);
      if (this.wdlStatus != null) {
         this.sidebarRows.add(this.wdlStatus);
      }

      // Session actions: the two "leave the world" choices, under the world/server name.
      this.actionRows.add(lanBtn);
      this.actionRows.add(quitBtn);

      this.placeSidebar();
      this.placeActionColumn();
   }

   /**
    * Resolves the layout in the reference's own proportions.
    *
    * <p>The unit {@code u} is the screen measured against the reference's 1024x576 frame, so at a
    * matching logical size every measure below equals the reference's pixel value: an 88 px badge, 30 px
    * navigation rows 8 px apart, a 250 px navigation column, a 210 px action column with 34 px rows.
    * Below the reference the whole composition shrinks together instead of the two columns colliding.</p>
    */
   private void layoutReference() {
      float u = Math.min((float)this.width / 1024.0F, (float)this.height / 576.0F);
      u = Math.max(0.70F, Math.min(1.25F, u));

      this.pad = Math.round(24.0F * u);
      this.brandH = Math.round(88.0F * u);
      this.sideX = this.pad;
      this.sideW = Math.round(250.0F * u);
      this.rowH = Math.round(30.0F * u);
      this.rowGap = Math.round(8.0F * u);
      this.colRight = this.width - this.pad;
      this.colW = Math.round(210.0F * u);
      int minGap = Math.round(28.0F * u);
      if (this.colRight - this.colW < this.sideX + this.sideW + minGap) {
         this.colW = Math.max(Math.round(150.0F * u), this.colRight - (this.sideX + this.sideW + minGap));
      }
      this.colX = this.colRight - this.colW;

      this.contentTop = this.pad + this.brandH + Math.round(40.0F * u);
      this.actionTop = this.contentTop;
      this.actionHeadY = this.contentTop - Math.round(30.0F * u);
      this.actionRowH = Math.round(34.0F * u);

      this.levelStripH = Math.round(40.0F * u);
      this.bottomBandTop = this.height - this.pad - this.levelStripH;
      this.levelStripX = this.pad;
      this.levelStripY = this.bottomBandTop;
      this.levelStripW = Math.round(252.0F * u);
      if (this.levelStripX + this.levelStripW > this.colX - minGap) {
         this.levelStripW = Math.max(Math.round(150.0F * u), this.colX - minGap - this.levelStripX);
      }
      this.showLevelStrip = true;
   }

   private void placeSidebar() {
      int y = this.contentTop;
      for (int i = 0; i < this.sidebarRows.size(); i++) {
         GuiButton b = this.sidebarRows.get(i);
         b.yPosition = y;
         b.height = this.rowH;
         if (b == this.wdlStatus && this.wdlGear != null) {
            int gear = this.rowH;
            int gap = Math.round(6.0F * (float)this.rowH / 30.0F);
            b.xPosition = this.sideX;
            b.width = this.sideW - gear - gap;
            this.wdlGear.xPosition = this.sideX + this.sideW - gear;
            this.wdlGear.yPosition = y;
            this.wdlGear.width = gear;
            this.wdlGear.height = this.rowH;
         } else {
            b.xPosition = this.sideX;
            b.width = this.sideW;
         }
         y += this.rowH + this.rowGap;
      }
   }

   private void placeActionColumn() {
      int y = this.actionTop;
      for (int i = 0; i < this.actionRows.size(); i++) {
         GuiButton b = this.actionRows.get(i);
         b.xPosition = this.colX;
         b.yPosition = y;
         b.width = this.colW;
         b.height = this.actionRowH;
         y += this.actionRowH;
      }
   }

   private void layoutVanillaFallback() {
      this.showLevelStrip = false;
      this.reveal = 1.0F;
      int bw = 200;
      int bh = 20;
      int gap = 24;
      int cx = this.width / 2 - bw / 2;
      int y = Math.max(24, this.height / 4);
      for (int i = 0; i < this.buttonList.size(); i++) {
         GuiButton b = (GuiButton)this.buttonList.get(i);
         b.xPosition = cx;
         b.yPosition = y;
         b.width = bw;
         b.height = bh;
         y += gap;
      }
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiAnimation.beginFrame();
      this.drawDefaultBackground();

      if (!this.customLayout) {
         super.drawScreen(mouseX, mouseY, partialTicks);
         return;
      }

      this.advanceEnvelope();
      if (this.closing && this.reveal <= 0.002F) {
         this.completeClose();
         return;
      }

      float inv = 1.0F - this.reveal;
      this.offBrand = -inv * 16.0F;
      this.offSide = -inv * 30.0F;
      this.offCol = inv * 30.0F;
      this.offBottom = inv * 18.0F;

      this.drawBackdropSheen();
      this.drawSidePanels();
      this.drawBrand();
      this.drawSidebar(mouseX, mouseY);
      this.drawActionColumn(mouseX, mouseY);
      this.drawBottomBand(mouseX, mouseY);
   }

   private void advanceEnvelope() {
      if (this.closing) {
         this.reveal = UiAnimation.moveTowards(this.reveal, 0.0F, 8.0F);
      } else {
         this.reveal = UiAnimation.moveTowards(this.reveal, 1.0F, 6.0F);
      }
   }

   private void beginClose(int action) {
      if (this.closing) {
         return;
      }
      this.pendingClose = action;
      this.closing = true;
   }

   private void completeClose() {
      int action = this.pendingClose;
      this.pendingClose = 0;
      this.closing = false;
      this.reveal = 0.0F;
      if (action == 2) {
         this.disconnectFromWorld();
      } else {
         this.mc.displayGuiScreen(null);
         this.mc.setIngameFocus();
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Background: real blur + colour grade
   // ---------------------------------------------------------------------------------------------

   private void drawBackdropSheen() {
      float r = this.reveal;
      if (r <= 0.01F) {
         return;
      }
      float w = (float)this.width;
      float h = (float)this.height;

      // 1) Blur the whole escape menu with the client's per-frame Kawase capture. The radius is pushed
      //    well past the material so the frosted read is unmistakable.
      GlassBackdrop.beginGlassFrame();
      float base = UiTheme.blurRadius();
      float radius = base > 0.05F ? Math.max(26.0F, Math.min(48.0F, base * 2.4F)) : 34.0F;
      BlurComponent.drawLiquidGlass(
         0.0F, 0.0F, w, h, 0.0F, 0.0F, 0.0F, 0.0F, radius,
         0.0F, 0, 0.0F, 0.0F, 0, 0.0F, 0.0F, 1.16F, r
      );

      // 1b) The player's HUD sits in the top-left. A second blur region would leave a visible edge, so the
      //     corner is graded down instead. The quad is the full screen (not a smaller box) because the
      //     glow falloff never reaches exactly zero, so a sub-screen box would show its own rectangular
      //     boundary - that hard edge is what read as a "square".
      GlassRenderer.drawRadialGlow(
         0.0F, 0.0F, w, h, 0.0F,
         0.0F, 0.0F, w * 0.36F, h * 0.38F, 1.7F, 1.7F,
         this.fadeTo(0xFF04060C, 0xA6)
      );

      // 2) Dark scrim, deeper at the bottom so the bottom band and the right column keep contrast.
      this.drawGradientRect(
         0, 0, this.width, this.height,
         this.fadeTo(UiTheme.menuScrimTopArgb(), 0x54),
         this.fadeTo(UiTheme.menuScrimBottomArgb(), 0xA6)
      );

      // 3) Colour grade: violet top-left, magenta right, cyan bottom-left.
      int accent = UiTheme.accentColor();
      GlassRenderer.drawRadialGlow(
         0.0F, 0.0F, w, h, 0.0F,
         w * 0.08F, h * 0.05F, w * 0.50F, h * 0.46F, 2.0F, 2.4F,
         this.fadeTo(accent, 0x44)
      );
      GlassRenderer.drawRadialGlow(
         0.0F, 0.0F, w, h, 0.0F,
         w * 0.72F, h * 0.52F, w * 0.40F, h * 0.40F, 2.0F, 2.0F,
         this.fadeTo(0xFFD946EF, 0x2A)
      );
      GlassRenderer.drawRadialGlow(
         0.0F, 0.0F, w, h, 0.0F,
         w * 0.16F, h * 0.94F, w * 0.44F, h * 0.32F, 2.0F, 2.0F,
         this.fadeTo(0xFF22D3EE, 0x18)
      );
   }

   /**
    * The leading side panel the reference frames the scene with: a dark vertical strip holding the brand
    * and the navigation, closed by a single hairline on its inner edge. Only the leading side is panelled
    * - the session actions on the right sit on the blurred scene itself.
    */
   private void drawSidePanels() {
      float h = (float)this.height;
      float leftW = (float)(this.sideX + this.sideW + this.pad);
      int panelTop = 0xFF05070D;
      int top = this.fadeTo(panelTop, 0x52);
      int bottom = this.fadeTo(panelTop, 0x84);
      int seam = UiTheme.withAlpha(0xFFFFFFFF, Math.round(0x14 * this.reveal));

      this.drawGradientRect(0, 0, Math.round(leftW), this.height, top, bottom);
      GlassRenderer.drawSeparator(leftW, 0.0F, leftW, h, UiTheme.SEPARATOR_THICKNESS, seam);
   }

   private void drawBrand() {
      int accent = UiTheme.accentColor();
      // A two-stop vertical gradient on the strokes themselves: the live accent violet at the top down to
      // near-white at the feet, so the fade is unmistakable. The texture is a white silhouette, so both
      // stops come from the live accent rather than the artwork.
      int top = accent;
      int bottom = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.88F);
      float aspect = BRAND.isReady() && BRAND.getAspect() > 0.0F ? BRAND.getAspect() : 1.2F;
      float markH = (float)this.brandH;
      float markW = markH * aspect;
      float x = (float)this.pad + this.offBrand;
      float y = (float)this.pad;

      BRAND.draw(
         x, y, markW, markH, -1,
         this.fadeTo(top, 0xF2), this.fadeTo(bottom, 0xF2)
      );
   }

   // ---------------------------------------------------------------------------------------------
   // Left navigation
   // ---------------------------------------------------------------------------------------------

   private void drawSidebar(int mouseX, int mouseY) {
      int hoveredIdx = -1;
      if (!this.closing && this.reveal > 0.98F) {
         for (int i = 0; i < this.sidebarRows.size(); i++) {
            GuiButton candidate = this.sidebarRows.get(i);
            if (candidate.enabled && hit(candidate, mouseX, mouseY)) {
               hoveredIdx = i;
               break;
            }
         }
      }

      for (int i = 0; i < this.sidebarRows.size(); i++) {
         GuiButton b = this.sidebarRows.get(i);
         float t = UiTheme.smoothState("ingame.side." + b.id, i == hoveredIdx ? 1.0F : 0.0F);
         this.drawSidebarRow(b, t);
      }

      if (this.wdlGear != null && this.reveal > 0.6F) {
         this.drawGearButton(this.wdlGear, mouseX, mouseY);
      }
   }

   private void drawSidebarRow(GuiButton b, float t) {
      float x = (float)b.xPosition + this.offSide;
      float y = (float)b.yPosition;
      float w = (float)b.width;
      float h = (float)b.height;
      boolean enabled = b.enabled;
      float env = this.reveal;

      if (t > 0.01F && enabled) {
         drawSelectionPlate(x, y, w, h, t * env);
      }

      InterFontUtil face = FontManager.uiBody();
      int iconColor = enabled ? UiTheme.lerpArgb(0xFFC6CBD8, 0xFF1B1526, t) : UiTheme.disabledTextColor();
      int textColor = enabled ? UiTheme.lerpArgb(MenuScreenSkin.LABEL_COLOR, 0xFF14101F, t) : UiTheme.disabledTextColor();
      iconColor = UiTheme.scaleAlpha(iconColor, env);
      textColor = UiTheme.scaleAlpha(textColor, env);

      float iconSize = Math.min(15.0F, h * 0.52F);
      float iconX = x + 14.0F;
      float cy = y + h * 0.5F;
      LucideIcon icon = iconFor(b.id);
      if (icon != null && icon.isAvailable()) {
         icon.draw(iconX, cy - iconSize * 0.5F, iconSize, iconColor, false);
      }

      String label = b.displayString == null ? "" : b.displayString;
      float textX = iconX + iconSize + 12.0F;
      if (face != null) {
         float maxW = x + w - 12.0F - textX;
         String fitted = label;
         if (face.getStringWidthFormatted(label) > maxW) {
            String plain = InterFontUtil.stripFormatting(label);
            fitted = face.trimToWidth(plain, Math.max(0.0F, maxW - face.getStringWidth("..."))) + "...";
         }
         face.drawStringFormatted(fitted, (double)textX, (double)(cy - face.getFontHeight() * 0.5F), textColor, false);
      } else {
         this.fontRendererObj.drawStringWithShadow(label, textX, cy - 4.0F, textColor);
      }
   }

   /** The WDL settings affordance: just the glyph in the row, with the same plate hover as the sidebar. */
   private void drawGearButton(GuiButton b, int mouseX, int mouseY) {
      float x = (float)b.xPosition + this.offSide;
      float y = (float)b.yPosition;
      float w = (float)b.width;
      float h = (float)b.height;
      boolean hovered = b.enabled && this.reveal > 0.98F && hit(b, mouseX, mouseY);
      float hov = UiTheme.smoothState("ingame.wdlgear.hover", hovered ? 1.0F : 0.0F);

      if (hov > 0.01F && b.enabled) {
         drawSelectionPlate(x, y, w, h, hov * this.reveal);
      }

      // Adjustments glyph rather than a gear, so it never reads as the Options row. Darkens on hover to
      // stay legible over the white plate.
      int c = UiTheme.scaleAlpha(UiTheme.lerpArgb(0xFFC6CBD8, 0xFF1B1526, hov), this.reveal);
      LucideIcon.SLIDERS_HORIZONTAL.drawCentered(x + w * 0.5F, y + h * 0.5F, Math.min(15.0F, h * 0.52F), c, false);
   }

   // ---------------------------------------------------------------------------------------------
   // Right, titled action column
   // ---------------------------------------------------------------------------------------------

   private void drawActionColumn(int mouseX, int mouseY) {
      int accent = UiTheme.accentColor();
      InterFontUtil headFace = ClientMenuTab.menuHeadingFont();
      InterFontUtil face = FontManager.uiBody();
      float spacing = 1.5F;
      String heading = this.sessionHeading();
      int headColor = UiTheme.scaleAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F), this.reveal);

      if (headFace != null) {
         String fitted = heading;
         if (headFace.getStringWidthSpaced(fitted, spacing) > (float)this.colW) {
            fitted = headFace.trimToWidth(fitted, Math.max(0.0F, (float)this.colW - headFace.getStringWidth("..."))) + "...";
         }
         float hw = headFace.getStringWidthSpaced(fitted, spacing);
         headFace.drawStringSpaced(fitted, (float)this.colRight - hw + this.offCol, (float)this.actionHeadY, spacing, headColor);
      } else {
         this.fontRendererObj.drawStringWithShadow(
            heading, (float)this.colRight - this.fontRendererObj.getStringWidth(heading) + this.offCol, (float)this.actionHeadY, headColor
         );
      }

      float left = (float)this.colX + this.offCol;
      float right = (float)this.colRight + this.offCol;
      int rule = UiTheme.withAlpha(0xFFFFFFFF, Math.round(0x22 * this.reveal));
      float rowTop = (float)this.actionTop;
      GlassRenderer.drawSeparator(left, rowTop, right, rowTop, UiTheme.SEPARATOR_THICKNESS, rule);

      for (int i = 0; i < this.actionRows.size(); i++) {
         GuiButton b = this.actionRows.get(i);
         float h = (float)b.height;
         boolean hovered = b.enabled && this.reveal > 0.98F && hit(b, mouseX, mouseY);
         float hov = UiTheme.smoothState("ingame.act." + b.id, hovered ? 1.0F : 0.0F);

         // The right column answers the pointer with a square wash that fades in from the left: the row
         // stays clear on its leading edge and brightens towards the right edge the labels sit on.
         if (hov > 0.01F && b.enabled) {
            GlassRenderer.drawRoundedGradientBoxHorizontal(
               left, rowTop, right - left, h, 0.0F,
               UiTheme.withAlpha(0xFFFFFFFF, 0),
               UiTheme.withAlpha(0xFFFFFFFF, Math.round(30.0F * hov * this.reveal)),
               1.0F
            );
         }

         int c = b.enabled
            ? UiTheme.lerpArgb(0xFFE6EAF2, 0xFFFFFFFF, hov)
            : UiTheme.disabledTextColor();
         c = UiTheme.scaleAlpha(c, this.reveal);
         String label = b.displayString == null ? "" : b.displayString;
         float textRight = right - 14.0F;
         if (face != null) {
            face.drawStringFormatted(
               label, (double)(textRight - face.getStringWidthFormatted(label)),
               (double)(rowTop + (h - face.getFontHeight()) * 0.5F), c, false
            );
         } else {
            this.fontRendererObj.drawStringWithShadow(
               label, textRight - this.fontRendererObj.getStringWidth(label), rowTop + (h - 8.0F) * 0.5F, c
            );
         }

         float rowBottom = rowTop + h;
         GlassRenderer.drawSeparator(left, rowBottom, right, rowBottom, UiTheme.SEPARATOR_THICKNESS, rule);
         rowTop = rowBottom;
      }
   }

   /**
    * The leading selection: a square white wash, brightest on the left and fading out to the right, so it
    * hugs the icon and label. The trailing column mirrors it (clear on the left, white on the right).
    */
   private static void drawSelectionPlate(float x, float y, float w, float h, float t) {
      float amount = UiAnimation.clamp01(t);
      if (amount <= 0.01F) {
         return;
      }
      GlassRenderer.drawRoundedGradientBoxHorizontal(
         x, y, w, h, 0.0F,
         UiTheme.withAlpha(0xFFF6F8FD, Math.round(232.0F * amount)),
         UiTheme.withAlpha(0xFFF6F8FD, 0),
         1.0F
      );
   }

   private String sessionHeading() {
      String heading;
      if (this.mc.isSingleplayer()) {
         heading = "Mundo local";
      } else {
         ServerData data = this.mc.getCurrentServerData();
         if (data != null && data.serverName != null && !data.serverName.isEmpty()) {
            heading = data.serverName;
         } else if (data != null && data.serverIP != null && !data.serverIP.isEmpty()) {
            heading = data.serverIP;
         } else {
            heading = "Multijugador";
         }
      }
      return InterFontUtil.stripFormatting(heading).toUpperCase(Locale.ROOT);
   }

   // ---------------------------------------------------------------------------------------------
   // Bottom band: level strip, player name, input hints
   // ---------------------------------------------------------------------------------------------

   private void drawBottomBand(int mouseX, int mouseY) {
      float cy = (float)this.bottomBandTop + (float)this.levelStripH * 0.5F + this.offBottom;

      if (this.showLevelStrip) {
         this.drawLevelStrip(mouseX, mouseY);
      }

      InterFontUtil title = FontManager.uiTitle();
      String user = this.mc.getSession() != null && this.mc.getSession().getUsername() != null
         ? this.mc.getSession().getUsername().toUpperCase(Locale.ROOT)
         : "";
      float spacing = 1.8F;
      int userColor = UiTheme.scaleAlpha(0xFFE8ECF5, this.reveal);
      if (title != null) {
         float w = title.getStringWidthSpaced(user, spacing);
         title.drawStringSpaced(user, ((float)this.width - w) * 0.5F, cy - title.getFontHeight() * 0.5F, spacing, userColor);
      } else {
         this.fontRendererObj.drawStringWithShadow(
            user, (float)(this.width / 2 - this.fontRendererObj.getStringWidth(user) / 2), cy - 4.0F, userColor
         );
      }

      this.drawHints(cy);
   }

   private void drawLevelStrip(int mouseX, int mouseY) {
      net.augustus.irc.IrcManager irc = net.augustus.irc.IrcManager.getInstance();
      long playMs = irc.getPlayTimeMillis();
      int currentLevel = net.augustus.irc.ClientLevelSystem.levelForPlayTime(playMs);
      int nextLevel = currentLevel + 1;
      float targetProgress = net.augustus.irc.ClientLevelSystem.progressWithinLevel(playMs);
      float animProgress = UiAnimation.smoothState("ingame.level.progress", targetProgress, 10.0F);
      long remainingMs = net.augustus.irc.ClientLevelSystem.millisToNextLevel(playMs);
      int pct = Math.max(0, Math.min(100, Math.round(targetProgress * 100.0F)));

      float x = (float)this.levelStripX;
      float y = (float)this.levelStripY + this.offBottom;
      float w = (float)this.levelStripW;
      float h = (float)this.levelStripH;
      boolean hovered = this.reveal > 0.98F
         && hitRect(this.levelStripX, this.levelStripY, this.levelStripW, this.levelStripH, mouseX, mouseY);
      float hov = UiTheme.smoothState("ingame.level.hover", hovered ? 1.0F : 0.0F);
      int accent = UiTheme.accentColor();

      if (hov > 0.01F) {
         GlassRenderer.drawRoundedBox(
            x, y, w, h, 6.0F, UiTheme.withAlpha(0xFFFFFFFF, Math.round(12.0F * hov * this.reveal)), 0, 0.0F
         );
      }

      InterFontUtil small = FontManager.uiSmall();
      InterFontUtil cap = FontManager.uiCaption();
      float lineY = y + 5.5F;
      String lvlText = "NIVEL " + currentLevel;

      if (small != null && cap != null) {
         small.drawStringWithShadow(lvlText, (double)(x + 2.0F), (double)lineY, UiTheme.scaleAlpha(0xFFF3F5FA, this.reveal));
         float afterLvl = x + 2.0F + small.getStringWidth(lvlText) + 6.0F;
         LucideIcon.ARROW_RIGHT.draw(afterLvl, lineY + 1.0F, 8.0F, UiTheme.scaleAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.40F), this.reveal), false);
         cap.drawStringWithShadow("NV." + nextLevel, (double)(afterLvl + 11.0F), (double)(lineY + 1.0F), UiTheme.scaleAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F), this.reveal));

         String remText = pct + "%  \u00b7  FALTAN " + net.augustus.irc.ClientLevelSystem.formatDuration(remainingMs);
         float remW = cap.getStringWidth(remText);
         cap.drawStringWithShadow(remText, (double)(x + w - 2.0F - remW), (double)(lineY + 1.0F), UiTheme.scaleAlpha(0xFFB8C2D4, this.reveal));
      } else {
         String remText = pct + "%";
         this.fontRendererObj.drawStringWithShadow(lvlText, x + 2.0F, lineY, UiTheme.scaleAlpha(0xFFF3F5FA, this.reveal));
         this.fontRendererObj.drawStringWithShadow(remText, x + w - 2.0F - this.fontRendererObj.getStringWidth(remText), lineY, UiTheme.scaleAlpha(0xFFB8C2D4, this.reveal));
      }

      float barY = y + h - 9.0F;
      float barH = 4.0F;
      float barX = x + 2.0F;
      float barW = w - 4.0F;
      GlassRenderer.drawRoundedRect(barX, barY, barW, barH, barH * 0.5F, UiTheme.scaleAlpha(0x9906080F, this.reveal));
      float fillW = animProgress > 0.005F ? Math.max(4.0F, barW * animProgress) : 0.0F;
      if (fillW > 0.0F) {
         GlassRenderer.drawRoundedGradientBoxHorizontal(
            barX, barY, Math.min(barW, fillW), barH, barH * 0.5F,
            UiTheme.withAlpha(accent, Math.round(238.0F * this.reveal)),
            UiTheme.withAlpha(UiTheme.accentSoftGlow(), Math.round(250.0F * this.reveal)),
            1.0F
         );
      }
   }

   private void drawHints(float cy) {
      InterFontUtil cap = FontManager.uiCaption();
      float right = (float)this.width - (float)this.pad;
      float x = right;
      x = this.drawHint(x, cy, "ESC", "VOLVER", cap);
      x -= 18.0F;
      this.drawHint(x, cy, "LMB", "SELECCIONAR", cap);
   }

   private float drawHint(float right, float cy, String key, String label, InterFontUtil cap) {
      float labelW = cap != null ? cap.getStringWidthSpaced(label, 0.6F) : (float)this.fontRendererObj.getStringWidth(label);
      float keyW = (cap != null ? cap.getStringWidth(key) : (float)this.fontRendererObj.getStringWidth(key)) + 10.0F;
      float keyH = 15.0F;
      float labelX = right - labelW;
      float keyX = labelX - 8.0F - keyW;

      GlassRenderer.drawRoundedBox(
         keyX, cy - keyH * 0.5F, keyW, keyH, 3.5F,
         UiTheme.withAlpha(0xFFFFFFFF, Math.round(0x1C * this.reveal)),
         UiTheme.withAlpha(0xFFFFFFFF, Math.round(0x33 * this.reveal)), 1.0F
      );

      int keyColor = UiTheme.scaleAlpha(0xFFD5DAE6, this.reveal);
      int labelColor = UiTheme.scaleAlpha(0xFF9AA2B2, this.reveal);
      if (cap != null) {
         cap.drawCenteredStringInBox(key, (double)keyX, (double)(cy - keyH * 0.5F), (double)keyW, (double)keyH, keyColor);
         cap.drawStringSpaced(label, labelX, cy - cap.getFontHeight() * 0.5F, 0.6F, labelColor);
      } else {
         this.fontRendererObj.drawStringWithShadow(key, keyX + 5.0F, cy - 4.0F, keyColor);
         this.fontRendererObj.drawStringWithShadow(label, labelX, cy - 4.0F, labelColor);
      }
      return keyX;
   }

   // ---------------------------------------------------------------------------------------------
   // Helpers
   // ---------------------------------------------------------------------------------------------

   private int fadeTo(int argb, int alpha0to255) {
      return UiTheme.withAlpha(argb, Math.round((float)alpha0to255 * this.reveal));
   }

   private static LucideIcon iconFor(int id) {
      switch (id) {
         case 0:
            return LucideIcon.SETTINGS;
         case 1:
            return LucideIcon.LOGOUT;
         case 4:
            return LucideIcon.PLAYER_PLAY;
         case 5:
            return LucideIcon.SPARKLES;
         case 6:
            return LucideIcon.ACTIVITY;
         case 7:
            return LucideIcon.BROADCAST;
         case 1000:
            return LucideIcon.SHIELD;
         case 1001:
            return LucideIcon.LINK;
         case 1464093811:
            return LucideIcon.DOWNLOAD;
         default:
            return null;
      }
   }

   private static boolean hit(GuiButton b, int mouseX, int mouseY) {
      return mouseX >= b.xPosition && mouseY >= b.yPosition
         && mouseX < b.xPosition + b.width && mouseY < b.yPosition + b.height;
   }

   private static boolean hitRect(int x, int y, int w, int h, int mouseX, int mouseY) {
      return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (!this.customLayout) {
         super.mouseClicked(mouseX, mouseY, mouseButton);
         return;
      }
      if (this.reveal < 0.995F) {
         return;
      }
      if (mouseButton == 0 && this.showLevelStrip
         && hitRect(this.levelStripX, this.levelStripY, this.levelStripW, this.levelStripH, mouseX, mouseY)) {
         int ircIdx = Augustus.getInstance().getClientTabManager().indexOf(net.augustus.ui.menu.IrcMenuTab.class);
         this.mc.displayGuiScreen(new ClientTabContainerScreen(this, ircIdx));
         return;
      }
      super.mouseClicked(mouseX, mouseY, mouseButton);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == 1 && this.customLayout) {
         this.beginClose(1);
         return;
      }
      super.keyTyped(typedChar, keyCode);
   }

   public OldServerPinger getOldServerPinger() {
      return oldServerPinger;
   }

   public void renderHoveringText(GuiScreen screen, int mouseX, int mouseY) {
      if (this.hoveringText != null) {
         screen.drawHoveringText(Lists.newArrayList(Splitter.on("\n").split(this.hoveringText)), mouseX, mouseY);
      }
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      WDLHooks.handleWDLButtonClick(this, button);
      switch (button.id) {
         case 0:
            this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
            break;
         case 1:
            button.enabled = false;
            this.beginClose(2);
            break;
         case 4:
            this.beginClose(1);
            break;
         case 5:
            this.mc.displayGuiScreen(new GuiAchievements(this, this.mc.thePlayer.getStatFileWriter()));
            break;
         case 6:
            this.mc.displayGuiScreen(new GuiStats(this, this.mc.thePlayer.getStatFileWriter()));
            break;
         case 7:
            this.mc.displayGuiScreen(new GuiShareToLan(this));
            break;
         case 1000:
            this.mc.displayGuiScreen(new ClientTabContainerScreen(this, 0));
            break;
         case 1001:
            this.mc.displayGuiScreen(new GuiScreenServerList(
               this, this.reconnectServerData = new ServerData("", this.mc.isSingleplayer() ? "" : this.mc.getCurrentServerData().serverIP, false)
            ));
            break;
         default:
            break;
      }
   }

   private void disconnectFromWorld() {
      boolean singleplayer = this.mc.isIntegratedServerRunning();
      this.mc.theWorld.sendQuittingDisconnectingPacket();
      this.mc.loadWorld(null);
      if (singleplayer) {
         this.mc.displayGuiScreen(new GuiMainMenu());
      } else {
         this.mc.displayGuiScreen(new GuiMultiplayer(new GuiMainMenu()));
      }
   }

   @Override
   public void confirmClicked(boolean result, int id) {
      if (result) {
         this.disconnectFromWorld();
         this.mc.displayGuiScreen(new GuiConnecting(new GuiMultiplayer(AbstractMainMenuScreen.createMainMenuScreen()), this.mc, this.reconnectServerData));
      } else {
         this.mc.displayGuiScreen(this);
      }
   }

   public void setHoveringText(String text) {
      this.hoveringText = text;
   }

   @Override
   public void updateScreen() {
      super.updateScreen();
   }
}
