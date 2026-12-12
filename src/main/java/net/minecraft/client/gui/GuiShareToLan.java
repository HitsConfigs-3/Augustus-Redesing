package net.minecraft.client.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.augustus.font.FontManager;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MaskedTexture;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.render.BlurComponent;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldSettings;

/**
 * The "Open to LAN" screen, drawn in the same visual language as the redesigned pause menu it is opened
 * from: the live scene blurred and graded, a dark leading panel holding the Augustus badge, the screen
 * title and the two host options, a titled column of actions on the right, and a bottom band of input
 * hints.
 *
 * <p>Only drawing and geometry live here. The interactive controls are still the same {@link GuiButton}s
 * with the same ids, the same {@code buttonList} order (101 start, 102 cancel, 104 game mode, 103 cheats)
 * and the same {@code actionPerformed} switch, so every transition, text and WDL-agnostic flow is
 * untouched; the buttons are merely positioned for the new layout and painted by this class. The two
 * host options read as the leading list, the start/cancel pair as the trailing action column - exactly the
 * mapping the pause menu uses.</p>
 */
public class GuiShareToLan extends GuiScreen {
   private final GuiScreen lastScreen;
   private GuiButton allowCheatsButton;
   private GuiButton gameModeButton;
   private GuiButton startButton;
   private GuiButton cancelButton;
   private String gameMode = "survival";
   private boolean allowCheats;

   /** The Augustus badge, drawn top-left as the pause menu draws it, recoloured to the accent. */
   private static final MaskedTexture BRAND = MaskedTexture.of("/assets/augustus/textures/menu/logo_badge.png");

   /** Host options, painted as the leading list. */
   private final List<GuiButton> leftRows = new ArrayList<GuiButton>();
   /** Start / cancel, painted as the trailing, titled action column. */
   private final List<GuiButton> rightRows = new ArrayList<GuiButton>();

   // Geometry resolved once per open, in raw GUI px, shared by the painter and the hit-tests.
   private int pad;
   private int brandH;
   private int sideX;
   private int sideW;
   private int rowH;
   private int rowGap;
   private int colX;
   private int colW;
   private int colRight;
   private int titleY;
   private int subtitleY;
   private int rowsTop;
   private int actionHeadY;
   private int actionTop;
   private int actionRowH;

   // Presentation envelope: 0 hidden, 1 shown.
   private float reveal = 0.0F;
   private boolean closing;
   private int pendingClose;
   private float offBrand;
   private float offSide;
   private float offCol;

   public GuiShareToLan(GuiScreen screen) {
      this.lastScreen = screen;
   }

   @Override
   public void initGui() {
      this.buttonList.clear();
      this.leftRows.clear();
      this.rightRows.clear();

      // Same ids and same buttonList order as the stock screen.
      this.startButton = new GuiButton(101, 0, 0, 200, 20, I18n.format("lanServer.start", new Object[0]));
      this.cancelButton = new GuiButton(102, 0, 0, 200, 20, I18n.format("gui.cancel", new Object[0]));
      this.gameModeButton = new GuiButton(104, 0, 0, 200, 20, I18n.format("selectWorld.gameMode", new Object[0]));
      this.allowCheatsButton = new GuiButton(103, 0, 0, 200, 20, I18n.format("selectWorld.allowCommands", new Object[0]));

      this.buttonList.add(this.startButton);
      this.buttonList.add(this.cancelButton);
      this.buttonList.add(this.gameModeButton);
      this.buttonList.add(this.allowCheatsButton);

      this.updateDisplayNames();

      this.layout();

      this.leftRows.add(this.gameModeButton);
      this.leftRows.add(this.allowCheatsButton);
      this.rightRows.add(this.startButton);
      this.rightRows.add(this.cancelButton);

      this.placeRows();
   }

   /** Resolves the layout in the pause menu's own proportions, so the two screens read as one family. */
   private void layout() {
      float u = Math.min((float)this.width / 1024.0F, (float)this.height / 576.0F);
      u = Math.max(0.70F, Math.min(1.25F, u));

      this.pad = Math.round(24.0F * u);
      this.brandH = Math.round(88.0F * u);
      this.sideX = this.pad;
      this.sideW = Math.round(300.0F * u);
      this.rowH = Math.round(34.0F * u);
      this.rowGap = Math.round(12.0F * u);

      this.colRight = this.width - this.pad;
      this.colW = Math.round(240.0F * u);
      int minGap = Math.round(28.0F * u);
      if (this.colRight - this.colW < this.sideX + this.sideW + minGap) {
         this.colW = Math.max(Math.round(160.0F * u), this.colRight - (this.sideX + this.sideW + minGap));
      }
      this.colX = this.colRight - this.colW;

      this.titleY = this.pad + this.brandH + Math.round(12.0F * u);
      this.subtitleY = this.titleY + Math.round(24.0F * u);
      this.rowsTop = this.subtitleY + Math.round(34.0F * u);
      this.actionHeadY = this.rowsTop - Math.round(28.0F * u);
      this.actionTop = this.rowsTop;
      this.actionRowH = Math.round(34.0F * u);
   }

   private void placeRows() {
      int y = this.rowsTop;
      for (int i = 0; i < this.leftRows.size(); i++) {
         GuiButton b = this.leftRows.get(i);
         b.xPosition = this.sideX;
         b.yPosition = y;
         b.width = this.sideW;
         b.height = this.rowH;
         y += this.rowH + this.rowGap;
      }

      y = this.actionTop;
      for (int i = 0; i < this.rightRows.size(); i++) {
         GuiButton b = this.rightRows.get(i);
         b.xPosition = this.colX;
         b.yPosition = y;
         b.width = this.colW;
         b.height = this.actionRowH;
         y += this.actionRowH;
      }
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      // Exactly one clock for this screen (GuiScreen.ensureFrameClock skips GuiShareToLan, like the pause
      // menu), so the scene backdrop, the reveal and the hover smoothing all share the same delta time.
      UiAnimation.beginFrame();
      this.drawDefaultBackground();

      this.advanceEnvelope();
      if (this.closing && this.reveal <= 0.002F) {
         this.completeClose();
         return;
      }

      float inv = 1.0F - this.reveal;
      this.offBrand = -inv * 16.0F;
      this.offSide = -inv * 30.0F;
      this.offCol = inv * 30.0F;

      this.drawBackdrop();
      this.drawSidePanel();
      this.drawBrand();
      this.drawTitles();
      this.drawLeftRows(mouseX, mouseY);
      this.drawActionColumn(mouseX, mouseY);
      this.drawHints();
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
         this.mc.displayGuiScreen((GuiScreen)null);
         String str = this.mc.getIntegratedServer().shareToLAN(WorldSettings.GameType.getByName(this.gameMode), this.allowCheats);
         Object obj;
         if (str != null) {
            obj = new ChatComponentTranslation("commands.publish.started", new Object[]{str});
         } else {
            obj = new ChatComponentText("commands.publish.failed");
         }
         this.mc.ingameGUI.getChatGUI().printChatMessage((IChatComponent)obj);
      } else if (action == 1) {
         this.mc.displayGuiScreen(this.lastScreen);
      } else {
         this.mc.displayGuiScreen(this.parentScreen);
         if (this.mc.currentScreen == null) {
            this.mc.setIngameFocus();
         }
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Background: real blur + colour grade (the pause menu's recipe)
   // ---------------------------------------------------------------------------------------------

   private void drawBackdrop() {
      float r = this.reveal;
      if (r <= 0.01F) {
         return;
      }
      float w = (float)this.width;
      float h = (float)this.height;

      GlassBackdrop.beginGlassFrame();
      float base = UiTheme.blurRadius();
      float radius = base > 0.05F ? Math.max(26.0F, Math.min(48.0F, base * 2.4F)) : 34.0F;
      BlurComponent.drawLiquidGlass(
         0.0F, 0.0F, w, h, 0.0F, 0.0F, 0.0F, 0.0F, radius,
         0.0F, 0, 0.0F, 0.0F, 0, 0.0F, 0.0F, 1.16F, r
      );

      // The HUD sits top-left; a soft dark falloff dims it without any rectangular edge.
      GlassRenderer.drawRadialGlow(
         0.0F, 0.0F, w, h, 0.0F,
         0.0F, 0.0F, w * 0.36F, h * 0.38F, 1.7F, 1.7F,
         this.fadeTo(0xFF04060C, 0xA6)
      );

      // Slightly lighter than the pause menu's scrim, because drawWorldBackground already laid a heavier
      // gradient under this screen and the blur baked it in.
      this.drawGradientRect(
         0, 0, this.width, this.height,
         this.fadeTo(UiTheme.menuScrimTopArgb(), 0x40),
         this.fadeTo(UiTheme.menuScrimBottomArgb(), 0x88)
      );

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

   /** The leading panel: a dark strip behind the badge and the host options, closed by one hairline. */
   private void drawSidePanel() {
      float h = (float)this.height;
      float leftW = (float)(this.sideX + this.sideW + this.pad);
      int panel = 0xFF05070D;
      int top = this.fadeTo(panel, 0x52);
      int bottom = this.fadeTo(panel, 0x84);
      int seam = UiTheme.withAlpha(0xFFFFFFFF, Math.round(0x14 * this.reveal));

      this.drawGradientRect(0, 0, Math.round(leftW), this.height, top, bottom);
      GlassRenderer.drawSeparator(leftW, 0.0F, leftW, h, UiTheme.SEPARATOR_THICKNESS, seam);
   }

   private void drawBrand() {
      int accent = UiTheme.accentColor();
      // Violet (top) -> near white (bottom), the pause menu's badge gradient.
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
   // Titles
   // ---------------------------------------------------------------------------------------------

   private void drawTitles() {
      InterFontUtil titleFace = FontManager.uiTitle();
      InterFontUtil cap = FontManager.uiCaption();
      InterFontUtil headFace = ClientMenuTab.menuHeadingFont();
      int accent = UiTheme.accentColor();
      float x = (float)this.sideX + this.offSide;

      String title = InterFontUtil.stripFormatting(I18n.format("lanServer.title", new Object[0])).toUpperCase(Locale.ROOT);
      String subtitle = InterFontUtil.stripFormatting(I18n.format("lanServer.otherPlayers", new Object[0])).toUpperCase(Locale.ROOT);
      int titleColor = UiTheme.scaleAlpha(0xFFF2F4FA, this.reveal);
      int subColor = UiTheme.scaleAlpha(0xFF9AA2B2, this.reveal);

      if (titleFace != null) {
         if (titleFace.getStringWidthFormatted(title) > (float)this.sideW) {
            title = titleFace.trimToWidth(title, (float)this.sideW);
         }
         titleFace.drawStringWithShadow(title, (double)x, (double)this.titleY, titleColor);
      } else {
         this.fontRendererObj.drawStringWithShadow(title, x, (float)this.titleY, titleColor);
      }

      if (cap != null) {
         if (cap.getStringWidthFormatted(subtitle) > (float)this.sideW) {
            subtitle = cap.trimToWidth(subtitle, (float)this.sideW);
         }
         cap.drawStringWithShadow(subtitle, (double)x, (double)this.subtitleY, subColor);
      } else {
         this.fontRendererObj.drawStringWithShadow(subtitle, x, (float)this.subtitleY, subColor);
      }

      // Trailing column heading: the shared world's name, as the pause menu titles its action column.
      String heading = this.worldHeading();
      int headColor = UiTheme.scaleAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F), this.reveal);
      float spacing = 1.5F;
      if (headFace != null) {
         if (headFace.getStringWidthSpaced(heading, spacing) > (float)this.colW) {
            heading = headFace.trimToWidth(heading, Math.max(0.0F, (float)this.colW - headFace.getStringWidth("...")) ) + "...";
         }
         float hw = headFace.getStringWidthSpaced(heading, spacing);
         headFace.drawStringSpaced(heading, (float)this.colRight - hw + this.offCol, (float)this.actionHeadY, spacing, headColor);
      } else {
         this.fontRendererObj.drawStringWithShadow(
            heading, (float)this.colRight - this.fontRendererObj.getStringWidth(heading) + this.offCol, (float)this.actionHeadY, headColor
         );
      }
   }

   private String worldHeading() {
      String name = null;
      if (this.mc.theWorld != null) {
         name = this.mc.theWorld.getWorldInfo().getWorldName();
      }
      if (name == null || name.trim().isEmpty()) {
         name = I18n.format("lanServer.title", new Object[0]);
      }
      return InterFontUtil.stripFormatting(name).toUpperCase(Locale.ROOT);
   }

   // ---------------------------------------------------------------------------------------------
   // Leading list: the two host options
   // ---------------------------------------------------------------------------------------------

   private void drawLeftRows(int mouseX, int mouseY) {
      int hovered = -1;
      if (!this.closing && this.reveal > 0.98F) {
         for (int i = 0; i < this.leftRows.size(); i++) {
            GuiButton candidate = this.leftRows.get(i);
            if (candidate.enabled && hit(candidate, mouseX, mouseY)) {
               hovered = i;
               break;
            }
         }
      }

      for (int i = 0; i < this.leftRows.size(); i++) {
         GuiButton b = this.leftRows.get(i);
         float t = UiTheme.smoothState("shareto.left." + b.id, i == hovered ? 1.0F : 0.0F);
         this.drawLeftRow(b, t);
      }
   }

   private void drawLeftRow(GuiButton b, float t) {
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
      int labelColor = enabled ? UiTheme.lerpArgb(MenuScreenSkin.LABEL_COLOR, 0xFF14101F, t) : UiTheme.disabledTextColor();
      // The value sits on the trailing end where the plate is already clear, so it keeps the accent tint and
      // just brightens a touch on hover - no white-detection problem like a darkened label would have.
      int valueColor = enabled
         ? UiTheme.lerpArgb(UiTheme.accentColor(), 0xFFFFFFFF, 0.30F + 0.26F * t)
         : UiTheme.disabledTextColor();
      iconColor = UiTheme.scaleAlpha(iconColor, env);
      labelColor = UiTheme.scaleAlpha(labelColor, env);
      valueColor = UiTheme.scaleAlpha(valueColor, env);

      float iconSize = Math.min(15.0F, h * 0.52F);
      float iconX = x + 14.0F;
      float cy = y + h * 0.5F;
      LucideIcon icon = iconFor(b.id);
      if (icon != null && icon.isAvailable()) {
         icon.draw(iconX, cy - iconSize * 0.5F, iconSize, iconColor, false);
      }

      // Label on the left, current value right-aligned, so a toggle reads as "Game Mode .... Survival".
      String label = rowLabel(b.id);
      String value = rowValue(b.id);
      float textX = iconX + iconSize + 12.0F;
      float valueRight = x + w - 14.0F;

      if (face != null) {
         float vy = cy - face.getFontHeight() * 0.5F;
         float vw = face.getStringWidthFormatted(value);
         face.drawStringFormatted(value, (double)(valueRight - vw), (double)vy, valueColor, false);

         float maxLabel = Math.max(0.0F, valueRight - 12.0F - vw - textX);
         String fitted = label;
         if (face.getStringWidthFormatted(label) > maxLabel) {
            String plain = InterFontUtil.stripFormatting(label);
            fitted = face.trimToWidth(plain, Math.max(0.0F, maxLabel - face.getStringWidth("..."))) + "...";
         }
         face.drawStringFormatted(fitted, (double)textX, (double)vy, labelColor, false);
      } else {
         this.fontRendererObj.drawStringWithShadow(value, valueRight - this.fontRendererObj.getStringWidth(value), cy - 4.0F, valueColor);
         this.fontRendererObj.drawStringWithShadow(label, textX, cy - 4.0F, labelColor);
      }
   }

   /** The static half of a toggle's label (the part that never changes). */
   private String rowLabel(int id) {
      if (id == 104) {
         return I18n.format("selectWorld.gameMode", new Object[0]);
      }
      return id == 103 ? I18n.format("selectWorld.allowCommands", new Object[0]) : "";
   }

   /** The live value of a toggle, drawn right-aligned in the accent. */
   private String rowValue(int id) {
      if (id == 104) {
         return I18n.format("selectWorld.gameMode." + this.gameMode, new Object[0]);
      }
      if (id == 103) {
         return this.allowCheats ? I18n.format("options.on", new Object[0]) : I18n.format("options.off", new Object[0]);
      }
      return "";
   }

   private static LucideIcon iconFor(int id) {
      switch (id) {
         case 103:
            return LucideIcon.SHIELD;
         case 104:
            return LucideIcon.SWORDS;
         default:
            return null;
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Trailing action column: start / cancel
   // ---------------------------------------------------------------------------------------------

   private void drawActionColumn(int mouseX, int mouseY) {
      int accent = UiTheme.accentColor();
      InterFontUtil face = FontManager.uiBody();
      float left = (float)this.colX + this.offCol;
      float right = (float)this.colRight + this.offCol;
      int rule = UiTheme.withAlpha(0xFFFFFFFF, Math.round(0x22 * this.reveal));
      float rowTop = (float)this.actionTop;
      GlassRenderer.drawSeparator(left, rowTop, right, rowTop, UiTheme.SEPARATOR_THICKNESS, rule);

      for (int i = 0; i < this.rightRows.size(); i++) {
         GuiButton b = this.rightRows.get(i);
         float h = (float)b.height;
         boolean hovered = b.enabled && !this.closing && this.reveal > 0.98F && hit(b, mouseX, mouseY);
         float hov = UiTheme.smoothState("shareto.act." + b.id, hovered ? 1.0F : 0.0F);

         // Square wash, clear on the left and brightest on the right, as the pause menu's action rows.
         if (hov > 0.01F && b.enabled) {
            GlassRenderer.drawRoundedGradientBoxHorizontal(
               left, rowTop, right - left, h, 0.0F,
               UiTheme.withAlpha(0xFFFFFFFF, 0),
               UiTheme.withAlpha(0xFFFFFFFF, Math.round(30.0F * hov * this.reveal)),
               1.0F
            );
         }

         int rest = b.id == 101 ? UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.16F) : 0xFFC6CBD8;
         int c = b.enabled ? UiTheme.lerpArgb(rest, 0xFFFFFFFF, hov) : UiTheme.disabledTextColor();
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

   /** The leading selection: a square white wash, brightest on the left and fading out to the right. */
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

   // ---------------------------------------------------------------------------------------------
   // Bottom band: input hints
   // ---------------------------------------------------------------------------------------------

   private void drawHints() {
      InterFontUtil cap = FontManager.uiCaption();
      float cy = (float)this.height - (float)this.pad - 8.0F;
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
   // Helpers + input
   // ---------------------------------------------------------------------------------------------

   private int fadeTo(int argb, int alpha0to255) {
      return UiTheme.withAlpha(argb, Math.round((float)alpha0to255 * this.reveal));
   }

   private static boolean hit(GuiButton b, int mouseX, int mouseY) {
      return mouseX >= b.xPosition && mouseY >= b.yPosition
         && mouseX < b.xPosition + b.width && mouseY < b.yPosition + b.height;
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.closing || this.reveal < 0.995F) {
         return;
      }
      super.mouseClicked(mouseX, mouseY, mouseButton);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == 1) {
         this.beginClose(3);
         return;
      }
      super.keyTyped(typedChar, keyCode);
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      switch (button.id) {
         case 101:
            this.beginClose(2);
            break;
         case 102:
            this.beginClose(1);
            break;
         case 103:
            this.allowCheats = !this.allowCheats;
            this.updateDisplayNames();
            break;
         case 104:
            if (this.gameMode.equals("spectator")) {
               this.gameMode = "creative";
            } else if (this.gameMode.equals("creative")) {
               this.gameMode = "adventure";
            } else if (this.gameMode.equals("adventure")) {
               this.gameMode = "survival";
            } else {
               this.gameMode = "spectator";
            }
            this.updateDisplayNames();
            break;
         default:
            break;
      }
   }

   private void updateDisplayNames() {
      this.gameModeButton.displayString = I18n.format("selectWorld.gameMode", new Object[0]) + " " + I18n.format("selectWorld.gameMode." + this.gameMode, new Object[0]);
      this.allowCheatsButton.displayString = I18n.format("selectWorld.allowCommands", new Object[0]) + " ";
      if (this.allowCheats) {
         this.allowCheatsButton.displayString = this.allowCheatsButton.displayString + I18n.format("options.on", new Object[0]);
      } else {
         this.allowCheatsButton.displayString = this.allowCheatsButton.displayString + I18n.format("options.off", new Object[0]);
      }
   }
}