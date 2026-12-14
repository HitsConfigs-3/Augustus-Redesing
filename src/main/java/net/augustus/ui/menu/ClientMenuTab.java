package net.augustus.ui.menu;

import java.awt.Color;
import net.augustus.font.FontManager;
import net.augustus.ui.AugustusGuiScreen;
import net.augustus.ui.TabbedMenuScreen;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;

/**
 * Base page of the tabbed client menu ({@link TabbedMenuScreen}) and shared Augustus Redesing
 * glass, typography, and cursor-hover primitives.
 */
public abstract class ClientMenuTab extends AugustusGuiScreen {
   private static final int PILL_FILL_TOP = MenuScreenSkin.FILL_TOP;
   private static final int PILL_FILL_BOTTOM = MenuScreenSkin.FILL_BOTTOM;
   private static final float PILL_VEIL = MenuScreenSkin.VEIL;
   private static final float PILL_EDGE_MIX = MenuScreenSkin.EDGE_MIX;
   private static final int PILL_EDGE_ALPHA = MenuScreenSkin.EDGE_ALPHA;
   private static final int PILL_EDGE_HOVER_ALPHA = MenuScreenSkin.EDGE_HOVER_ALPHA;
   private static final float PILL_LIGHT_PEAK = MenuScreenSkin.LIGHT_PEAK;
   private static final float PILL_LIGHT_RADIUS = 0.46F;
   private static final float PILL_LIGHT_LIFT = MenuScreenSkin.LIGHT_LIFT;
   private static final float PILL_PRESS_DARKEN = MenuScreenSkin.PRESS_DARKEN;
   private static final float FROST_STRENGTH = 1.0F;
   private static final int FROST_ARC_STEPS = 6;

   public static final int TEXT_BASE = MenuScreenSkin.LABEL_COLOR;
   public static final int TEXT_SUB = 0xFFD2D6E2;
   protected static final int FIELD_HINT = 0xFFADB3C4;
   public static final int CONTAINER_TOP = 0xFF140D22;
   public static final int CONTAINER_BOTTOM = 0xFF0E0919;

   private static InterFontUtil cachedTitleFont;
   private static InterFontUtil cachedSectionFont;
   private static InterFontUtil cachedHeadingFont;
   private static InterFontUtil cachedBodyFont;
   private static InterFontUtil cachedSmallFont;
   private static InterFontUtil cachedCaptionFont;

   private Color statusColor;
   private final String tabTitle;
   private String statusText = null;

   public static Color getStatusColor(ClientMenuTab clientMenuTab) {
      return clientMenuTab.statusColor;
   }

   public void setStatus(String str, Color color) {
      this.statusText = str;
      this.statusColor = color;
   }

   public ClientMenuTab(String str) {
      this.statusColor = null;
      this.tabTitle = str;
   }

   public static String getStatusText(ClientMenuTab clientMenuTab) {
      return clientMenuTab.statusText;
   }

   public String getTabTitle() {
      return this.tabTitle;
   }

   public LucideIcon getTabIcon() {
      return null;
   }

   /**
    * Optional sub-tab labels drawn as the frame's underlined sub-tab strip (the Settings
    * GENERAL / QUALITY / DETAILS row). Returning null or an empty array hides the strip.
    */
   public String[] menuSubTabs() {
      return null;
   }

   /** Index of the active sub-tab, 0-based. */
   public int menuActiveSubTab() {
      return 0;
   }

   /** Called by the frame when one of {@link #menuSubTabs()} is clicked. */
   public void onMenuSubTabSelected(int index) {
   }

   public boolean cancelPendingAction() {
      return false;
   }

   /**
    * Surfaces painted behind widgets (cards behind text fields, right-side list containers).
    */
   public void drawChromeBehind() {
   }

   // ---------------------------------------------------------------------------------------------
   // Surfaces
   // ---------------------------------------------------------------------------------------------

   protected static float cardRadius(float width, float height) {
      return Math.max(0.0F, Math.min(Math.min(width, height) * 0.5F, 8.5F));
   }

   /**
    * Outer frosted glass container panel (sidebar frame, right list container, changelog sheet).
    */
   public final void menuGlassPanel(float x, float y, float width, float height, float hover, float alpha) {
      if (width <= 0.0F || height <= 0.0F) {
         return;
      }
      float h = UiAnimation.clamp01(hover);
      float a = UiAnimation.clamp01(alpha);
      if (a <= 0.004F) {
         return;
      }
      float r = cardRadius(width, height);
      GlassRenderer.drawSoftShadow(
         x, y, width, height, r, 10.0F, 3.0F,
         UiTheme.scaleAlpha(0x45030408, a)
      );
      this.menuFrost(x, y, width, height, r, a);

      int accent = UiTheme.accentColor();
      int topFill = UiTheme.lerpArgb(UiTheme.menuContainerTopArgb(), accent, 0.06F);
      int botFill = UiTheme.lerpArgb(UiTheme.menuContainerBottomArgb(), UiTheme.accentDeep(), 0.05F);
      int restBorder = UiTheme.lerpArgb(0x28FFFFFF, accent, 0.24F);
      int hovBorder = UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFF8FAFC, 0.22F), 210);
      int border = UiTheme.lerpArgb(restBorder, hovBorder, h);

      float lightX = Math.max(x + 12.0F, Math.min(x + width - 12.0F, TabbedMenuScreen.mouseX()));
      float lightY = Math.max(y + 12.0F, Math.min(y + height - 12.0F, TabbedMenuScreen.mouseY()));

      boolean shaderBg = net.augustus.Augustus.getInstance() != null
         && net.augustus.Augustus.getInstance().getBackgroundShaderManager() != null
         && net.augustus.Augustus.getInstance().getBackgroundShaderManager().isShaderBackdropActive();
      float topAlphaScale = shaderBg ? 0.56F : 0.72F;
      float botAlphaScale = shaderBg ? 0.64F : 0.78F;

      GlassRenderer.drawMenuGlassBox(
         x,
         y,
         width,
         height,
         r,
         UiTheme.scaleAlpha(topFill, topAlphaScale * a),
         UiTheme.scaleAlpha(botFill, botAlphaScale * a),
         UiTheme.scaleAlpha(border, a),
         UiTheme.BORDER_THICKNESS,
         lightX,
         lightY,
         0.10F * h * a,
         Math.max(width, height) * 0.42F,
         UiTheme.scaleAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F), a)
      );

      // Inner top highlight: one crisp line so the pane reads as lit from above.
      GlassRenderer.drawSeparator(
         x + r * 0.55F, y + 1.15F, x + width - r * 0.55F, y + 1.15F, 1.0F,
         UiTheme.scaleAlpha(0xFFFFFFFF, 0.085F * a * (0.75F + 0.25F * h))
      );
   }

   public final void menuCard(float x, float y, float width, float height, float hover, float alpha) {
      this.menuGlassPanel(x, y, width, height, hover, alpha);
   }

   public final void menuRow(float x, float y, float width, float height, float hover, float alpha) {
      this.menuSurface(x, y, width, height, Math.min(6.0F, Math.min(width, height) * 0.5F), hover, 0.0F, alpha);
   }

   public final void menuSurface(float x, float y, float width, float height, float radius, float hover,
         float press, float alpha) {
      if (width <= 0.0F || height <= 0.0F) {
         return;
      }
      float h = UiAnimation.clamp01(hover);
      float p = UiAnimation.clamp01(press);
      float a = UiAnimation.clamp01(alpha);
      if (a <= 0.004F) {
         return;
      }
      float r = Math.min(radius, Math.min(width, height) * 0.5F);
      this.menuFrost(x, y, width, height, r, a);

      int accent = UiTheme.accentColor();
      if (h > 0.04F) {
         GlassRenderer.drawSoftShadow(
            x, y, width, height, r, 6.0F, 0.5F,
            UiTheme.scaleAlpha(UiTheme.withAlpha(accent, Math.round(32.0F * h)), a)
         );
      }

      float lightX = Math.max(x + width * 0.12F, Math.min(x + width * 0.88F, TabbedMenuScreen.mouseX()));
      float lightY = Math.max(y + height * 0.20F, Math.min(y + height * 0.80F, TabbedMenuScreen.mouseY()));

      int pillTop = UiTheme.menuPillFillTopArgb();
      int pillBot = UiTheme.menuPillFillBottomArgb();
      int edgeRgb = UiTheme.lerpArgb(accent, pillTop, PILL_EDGE_MIX);
      int edgeAlpha = Math.round(PILL_EDGE_ALPHA + (PILL_EDGE_HOVER_ALPHA - PILL_EDGE_ALPHA) * h);

      GlassRenderer.drawMenuGlassBox(
         x,
         y,
         width,
         height,
         r,
         UiTheme.scaleAlpha(pillTop, PILL_VEIL * a * (1.0F - PILL_PRESS_DARKEN * p)),
         UiTheme.scaleAlpha(pillBot, PILL_VEIL * a * (1.0F - PILL_PRESS_DARKEN * p)),
         UiTheme.scaleAlpha(UiTheme.withAlpha(edgeRgb, edgeAlpha), a),
         UiTheme.BORDER_THICKNESS,
         lightX,
         lightY,
         PILL_LIGHT_PEAK * h * a,
         Math.max(width, height) * PILL_LIGHT_RADIUS,
         UiTheme.scaleAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, PILL_LIGHT_LIFT), a)
      );

      if (r > 1.0F) {
         GlassRenderer.drawSeparator(
            x + r * 0.55F, y + 1.0F, x + width - r * 0.55F, y + 1.0F, 1.0F,
            UiTheme.scaleAlpha(0xFFFFFFFF, 0.07F * a)
         );
      }
   }

   protected void menuFrost(float x, float y, float width, float height, float radius, float alpha) {
      if (net.augustus.Augustus.getInstance() == null
         || net.augustus.Augustus.getInstance().getBackgroundShaderManager() == null
         || !net.augustus.Augustus.getInstance().getBackgroundShaderManager().isAnimatedSceneActive()) {
         return;
      }
      MenuBackdrop backdrop = TabbedMenuScreen.backdrop();
      float strength = FROST_STRENGTH * UiAnimation.clamp01(alpha);
      if (backdrop == null || strength <= 0.004F || width < 2.0F || height < 2.0F) {
         return;
      }
      float inset = 1.0F;
      float fx = x + inset;
      float fy = y + inset;
      float fw = width - inset * 2.0F;
      float fh = height - inset * 2.0F;
      if (fw <= 1.0F || fh <= 1.0F) {
         return;
      }
      float r = Math.min(Math.max(0.0F, radius - inset), Math.min(fw, fh) * 0.5F);
      if (r < 0.5F) {
         backdrop.drawFrost(fx, fy, fw, fh, strength);
         return;
      }
      backdrop.drawFrost(fx, fy + r, fw, fh - r * 2.0F, strength);
      for (int i = 0; i < FROST_ARC_STEPS; i++) {
         float outer = r * (float)i / (float)FROST_ARC_STEPS;
         float inner = r * (float)(i + 1) / (float)FROST_ARC_STEPS;
         float insetStep = arcInset(r, outer);
         float rowW = fw - insetStep * 2.0F;
         if (rowW <= 0.0F) {
            continue;
         }
         backdrop.drawFrost(fx + insetStep, fy + outer, rowW, inner - outer, strength);
         backdrop.drawFrost(fx + insetStep, fy + fh - inner, rowW, inner - outer, strength);
      }
   }

   private static float arcInset(float radius, float distance) {
      float d = Math.max(0.0F, Math.min(radius, distance));
      float k = radius - d;
      float square = radius * radius - k * k;
      return radius - (float)Math.sqrt((double)Math.max(0.0F, square));
   }

   public final void menuEmptyState(float x, float y, float width, float height, LucideIcon icon, String title,
         String hint) {
      this.menuEmptyState(x, y, width, height, icon, title, hint, true);
   }

   public final void menuEmptyState(float x, float y, float width, float height, LucideIcon icon, String title,
         String hint, boolean drawContainer) {
      if (width < 40.0F || height < 32.0F) {
         return;
      }
      if (drawContainer) {
         this.menuGlassPanel(x, y, width, height, 0.0F, 0.92F);
      }

      InterFontUtil titleFace = menuHeadingFont();
      InterFontUtil hintFace = menuBodyFont() != null ? menuBodyFont() : menuSmallFont();
      float cx = x + width * 0.5F;
      float cy = y + height * 0.5F;
      float cursorY = cy - (icon != null ? 22.0F : 10.0F);
      int accent = UiTheme.accentColor();

      if (icon != null && icon.isAvailable()) {
         GlassRenderer.drawSoftShadow(cx - 15.0F, cursorY - 15.0F, 30.0F, 30.0F, 15.0F, 12.0F, 0.0F,
               UiTheme.withAlpha(accent, 95));
         GlassRenderer.drawCircle(cx, cursorY, 15.0F, UiTheme.withAlpha(accent, 34),
               UiTheme.withAlpha(UiTheme.accentSoftGlow(), 90), 1.0F);
         icon.drawCentered(cx, cursorY, 16.0F, UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.35F), false);
         cursorY += 23.0F;
      }

      if (titleFace != null && title != null) {
         titleFace.drawStringWithShadow(title, (double)Math.round(cx - titleFace.getStringWidth(title) * 0.5F),
               (double)Math.round(cursorY), TEXT_BASE);
         cursorY += titleFace.getFontHeight() + 5.0F;
      }

      if (hintFace != null && hint != null && height > 76.0F) {
         float maxW = Math.max(40.0F, width - 28.0F);
         int hintColor = UiTheme.scaleAlpha(TEXT_SUB, 0.94F);
         if (hintFace.getStringWidth(hint) <= maxW) {
            hintFace.drawString(hint, (double)Math.round(cx - hintFace.getStringWidth(hint) * 0.5F),
                  (double)Math.round(cursorY), hintColor);
         } else {
            String[] words = hint.split(" ");
            StringBuilder line = new StringBuilder();
            for (String w : words) {
               String test = line.length() == 0 ? w : line + " " + w;
               if (hintFace.getStringWidth(test) > maxW && line.length() > 0) {
                  String s = line.toString();
                  hintFace.drawString(s, (double)Math.round(cx - hintFace.getStringWidth(s) * 0.5F),
                        (double)Math.round(cursorY), hintColor);
                  cursorY += hintFace.getFontHeight() + 2.0F;
                  line = new StringBuilder(w);
               } else {
                  line = new StringBuilder(test);
               }
            }
            if (line.length() > 0) {
               String s = line.toString();
               hintFace.drawString(s, (double)Math.round(cx - hintFace.getStringWidth(s) * 0.5F),
                     (double)Math.round(cursorY), hintColor);
            }
         }
      }
   }

   /** Renders a compact pill badge (e.g. "Latest", "SOCKS5", count pill). Returns width drawn. */
   public static float menuBadge(String text, float x, float y, int bgArgb, int textArgb) {
      InterFontUtil face = menuCaptionFont();
      if (face == null || text == null || text.isEmpty()) {
         return 0.0F;
      }
      float padX = 5.5F;
      float h = Math.max(12.0F, face.getFontHeight() + 3.5F);
      float w = face.getStringWidth(text) + padX * 2.0F;
      GlassRenderer.drawRoundedRect(x, y, w, h, 4.0F, bgArgb);
      face.drawCenteredStringInBox(text, (double)x, (double)y, (double)w, (double)h, textArgb);
      return w;
   }

   protected static int menuAccentTint(float alpha) {
      return UiTheme.scaleAlpha(UiTheme.lerpArgb(UiTheme.accentColor(), 0xFFFFFFFF, 0.24F), alpha);
   }

   public static void menuAccentRail(float x, float y, float height, float alpha) {
      float thickness = Math.max(1.5F, UiTheme.BORDER_THICKNESS * 2.2F);
      float radius = thickness * 0.5F;
      float railH = Math.min(height, height * 0.56F);
      GlassRenderer.drawRoundedRect(x, y + (height - railH) * 0.5F, thickness,
            railH, radius, UiTheme.scaleAlpha(UiTheme.accentColor(), alpha));
   }

   // ---------------------------------------------------------------------------------------------
   // Crisp Smaller Typography System
   // ---------------------------------------------------------------------------------------------

   public static InterFontUtil menuTitleFont() {
      if (cachedTitleFont == null && FontManager.interSemiBold != null) {
         cachedTitleFont = FontManager.interSemiBold.deriveSize(14.5F);
      }
      return cachedTitleFont != null ? cachedTitleFont : FontManager.body();
   }

   public static InterFontUtil menuHeadingFont() {
      if (cachedHeadingFont == null && FontManager.interSemiBold != null) {
         cachedHeadingFont = FontManager.interSemiBold.deriveSize(12.5F);
      }
      return cachedHeadingFont != null ? cachedHeadingFont : FontManager.body();
   }

   public static InterFontUtil menuBodyFont() {
      if (cachedBodyFont == null && FontManager.interMedium != null) {
         cachedBodyFont = FontManager.interMedium.deriveSize(10.5F);
      }
      return cachedBodyFont != null ? cachedBodyFont : FontManager.body();
   }

   public static InterFontUtil menuSmallFont() {
      if (cachedSmallFont == null && FontManager.interRegular != null) {
         cachedSmallFont = FontManager.interRegular.deriveSize(9.5F);
      }
      return cachedSmallFont != null ? cachedSmallFont : menuBodyFont();
   }

   public static InterFontUtil menuCaptionFont() {
      if (cachedCaptionFont == null && FontManager.interSemiBold != null) {
         cachedCaptionFont = FontManager.interSemiBold.deriveSize(8.5F);
      }
      return cachedCaptionFont != null ? cachedCaptionFont : menuSmallFont();
   }

   protected static InterFontUtil menuFace() {
      return menuBodyFont();
   }

   public static float menuTextWidth(String text) {
      InterFontUtil face = menuFace();
      return face == null || text == null ? 0.0F : face.getStringWidthFormatted(text);
   }

   public static float menuTextHeight() {
      InterFontUtil face = menuFace();
      return face == null ? 8.5F : face.getFontHeight();
   }

   public static float menuSmallHeight() {
      InterFontUtil face = menuSmallFont();
      return face == null ? 8.0F : face.getFontHeight();
   }

   public static float menuCaptionHeight() {
      InterFontUtil face = menuCaptionFont();
      return face == null ? 7.5F : face.getFontHeight();
   }

   public static void menuHeading(String text, float x, float y, int argb) {
      InterFontUtil face = menuHeadingFont();
      if (face != null && text != null && !text.isEmpty()) {
         face.drawStringWithShadow(text, (double)x, (double)y, argb);
      }
   }

   public static float menuHeadingHeight() {
      InterFontUtil face = menuHeadingFont();
      return face == null ? 10.0F : face.getFontHeight();
   }

   public static void menuText(String text, float x, float y, int argb) {
      InterFontUtil face = menuFace();
      if (face != null && text != null && !text.isEmpty()) {
         face.drawStringFormatted(text, (double)x, (double)y, argb, true);
      }
   }

   public static void menuSmallText(String text, float x, float y, int argb) {
      InterFontUtil face = menuSmallFont();
      if (face != null && text != null && !text.isEmpty()) {
         face.drawStringFormatted(text, (double)x, (double)y, argb, true);
      }
   }

   public static void menuTextRight(String text, float rightX, float y, int argb) {
      menuText(text, rightX - menuTextWidth(text), y, argb);
   }

   public static void menuTextCentered(String text, float centreX, float y, int argb) {
      menuText(text, centreX - menuTextWidth(text) * 0.5F, y, argb);
   }

   protected static void menuSectionLabel(String text, float x, float y, float alpha) {
      InterFontUtil face = menuCaptionFont();
      if (face == null || text == null) {
         return;
      }
      // Small accent tick before the label - one shared detail that marks every section header.
      float tickH = Math.max(5.0F, face.getFontHeight() - 1.0F);
      GlassRenderer.drawRoundedRect(
         x - 6.0F, y + (face.getFontHeight() - tickH) * 0.5F, 2.0F, tickH, 1.0F,
         UiTheme.scaleAlpha(UiTheme.accentColor(), 0.85F * alpha)
      );
      face.drawStringSpaced(text, x, y, 0.65F, UiTheme.scaleAlpha(TEXT_SUB, 0.85F * alpha));
   }

   public static String menuFit(String text, float maxWidth) {
      return menuFit(menuFace(), text, maxWidth);
   }

   public static String menuFit(InterFontUtil face, String text, float maxWidth) {
      if (face == null || text == null) {
         return text == null ? "" : text;
      }
      if (face.getStringWidthFormatted(text) <= maxWidth) {
         return text;
      }
      String plain = InterFontUtil.stripFormatting(text);
      return face.trimToWidth(plain, Math.max(0.0F, maxWidth - face.getStringWidth("..."))) + "...";
   }

   protected static void menuSpreadRow(String left, String right, float x, float rightX, float y) {
      menuText(left, x, y, TEXT_SUB);
      menuTextRight(right, rightX, y, TEXT_BASE);
   }

   // ---------------------------------------------------------------------------------------------
   // Motion
   // ---------------------------------------------------------------------------------------------

   public final float menuHover(String id, boolean active) {
      return UiTheme.smoothState("tabs." + this.tabTitle + "." + id, active ? 1.0F : 0.0F);
   }

   protected static boolean menuHovered(float x, float y, float width, float height, int mouseX, int mouseY) {
      return (float)mouseX >= x && (float)mouseX <= x + width && (float)mouseY >= y && (float)mouseY <= y + height;
   }

   protected static float clamp(float value, float min, float max) {
      return value < min ? min : (value > max ? max : value);
   }

   // ---------------------------------------------------------------------------------------------
   // Workspace controls - the shared, single-material control set every Augustus option page draws.
   //
   // WHY here and not in a separate class: every page of the tabbed client menu already extends this
   // type, so the helpers can reuse the menu fonts, the pill tokens and the cursor light without a new
   // dependency edge. Everything below is painted with the menu's own material (MenuScreenSkin), never
   // the light accents the stock Options screen used, so a toggle on the Account page and a pill on the
   // home screen are the same object.
   // ---------------------------------------------------------------------------------------------

   /** Corner radius of a control (switch track, field, segmented tray, stepper). */
   public static final float CTRL_RADIUS = 5.5F;
   /** Corner radius of a list/row surface. */
   public static final float ROW_RADIUS = 7.0F;

   /** Dark control fill that respects the user's Glass Darkness, kept a touch denser than a card. */
   private static int ctrlFillArgb() {
      return UiTheme.lerpArgb(MenuScreenSkin.fillBottom(), 0xFF090711, 0.35F);
   }

   /** Ring at rest / on hover for a control surface. */
   private static int ctrlRingArgb(float hover) {
      float h = UiAnimation.clamp01(hover);
      return UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 30), UiTheme.withAlpha(0xFFFFFFFF, 62), h);
   }

   /**
    * A hoverable workspace row: the menu pill fill over the surface, with the cursor light and a single
    * accent ring. Used for list rows and setting rows across the pages.
    */
   public final void menuWorkspaceRow(float x, float y, float width, float height, float radius, float hover) {
      this.menuSurface(x, y, width, height, radius, hover, 0.0F, 1.0F);
   }

   /** One-pixel rule under a row, so a stack of rows reads as a list without a second plate. */
   public static void menuRowRule(float x, float y, float width) {
      GlassRenderer.drawSeparator(x, y, x + width, y, 1.0F, UiTheme.withAlpha(0xFFFFFFFF, 18));
   }

   public static void menuSelection(float x, float y, float w, float h, boolean selected, float hover) {
      if (!selected && hover < 0.01F) return;
      int alpha = selected ? 44 : Math.round(24.0F * hover);
      GlassRenderer.drawRoundedBox(x, y, w, h, 2.0F, UiTheme.withAlpha(0xFFF4F5FA, alpha), 0, 0.0F);
      if (selected) GlassRenderer.drawRoundedBox(x, y + 3.0F, 2.0F, h - 6.0F, 0.0F, 0xFFF8FAFC, 0, 0.0F);
   }

   /**
    * Settings-style section heading: a plain uppercase white label with no accent tick and no rule,
    * exactly like CORE DISPLAY & FRAME / LIGHTING & CAMERA in the redesigned Options screen.
    */
   public static void menuSettingsSection(String title, float x, float y) {
      if (cachedSectionFont == null && FontManager.interSemiBold != null) {
         cachedSectionFont = FontManager.interSemiBold.deriveSize(14.0F);
      }
      InterFontUtil face = cachedSectionFont != null ? cachedSectionFont : menuHeadingFont();
      if (face == null || title == null || title.isEmpty()) {
         return;
      }
      face.drawString(title.toUpperCase(java.util.Locale.ROOT), (double)x, (double)y, 0xFFF8FAFC);
   }

   /** A full-height hairline separating two columns, like the Options workspace divider. */
   public static void menuColumnDivider(float x, float top, float bottom) {
      GlassRenderer.drawSeparator(x, top, x, bottom, 1.0F, UiTheme.withAlpha(0xFFFFFFFF, 22));
   }

   /** A horizontal divider that fades out to the right, used between workspace rows. */
   public static void menuFadeDivider(float x, float y, float width) {
      GlassRenderer.drawRoundedGradientBoxHorizontal(x, y, width, 1.0F, 0.0F,
            UiTheme.withAlpha(0xFFFFFFFF, 34), UiTheme.withAlpha(0xFFFFFFFF, 0), 1.0F);
   }

   /**
    * Workspace section header: a letterspaced accent-captioned label with a trailing hairline rule,
    * the grammar the redesigned Options screen uses to separate groups.
    */
   public static void menuWorkspaceSection(String text, float x, float y, float width) {
      InterFontUtil face = menuCaptionFont();
      if (face == null || text == null || text.isEmpty()) {
         return;
      }
      String label = InterFontUtil.stripFormatting(text).toUpperCase(java.util.Locale.ROOT);
      float tickH = Math.max(5.0F, face.getFontHeight() - 1.0F);
      GlassRenderer.drawRoundedRect(x - 6.0F, y + (face.getFontHeight() - tickH) * 0.5F, 2.0F, tickH, 1.0F,
            UiTheme.scaleAlpha(UiTheme.accentColor(), 0.85F));
      face.drawStringSpaced(label, x, y, 0.65F, UiTheme.TEXT_MUTED);
      float lineStart = x + face.getStringWidthSpaced(label, 0.65F) + 10.0F;
      if (x + width - lineStart > 16.0F) {
         GlassRenderer.drawSeparator(lineStart, y + face.getFontHeight() * 0.5F, x + width,
               y + face.getFontHeight() * 0.5F, 1.0F, UiTheme.GLASS_DIVIDER);
      }
   }

   /**
    * Animated switch in the menu material: a dark track that wears the accent when on, with a white
    * knob. {@code animT} and {@code hoverT} are 0..1.
    */
   public static void menuSwitch(float x, float y, float width, float height, float animT, float hoverT) {
      float t = UiAnimation.clamp01(animT);
      float h = UiAnimation.clamp01(hoverT);
      float r = height * 0.5F;
      int accent = UiTheme.accentColor();
      int offTrack = UiTheme.withAlpha(UiTheme.lerpArgb(0xFFCBD2DC, 0xFFFFFFFF, 0.10F), Math.round(205.0F + 20.0F * h));
      int onTrack = UiTheme.withAlpha(UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.12F), 240);
      int trackFill = UiTheme.lerpArgb(offTrack, onTrack, t);
      int trackBorder = UiTheme.withAlpha(0xFFFFFFFF, Math.round(34.0F + 30.0F * h));
      GlassRenderer.drawRoundedBox(x, y, width, height, r, trackFill, trackBorder, 0.8F);

      float pad = 2.2F;
      float knobSize = Math.max(4.0F, height - pad * 2.0F);
      float knobX = x + pad + (width - pad * 2.0F - knobSize) * t;
      float knobY = y + pad;
      int knobCol = UiTheme.lerpArgb(0xFFFFFFFF, 0xFF15131E, t);
      GlassRenderer.drawRoundedBox(knobX, knobY, knobSize, knobSize, knobSize * 0.5F, knobCol, 0, 0.0F);
   }

   /** A single recessed tray of uniform segments with one accent-filled selected plate. */
   public static void menuSegmented(float x, float y, float width, float height, String[] labels, int activeIndex, int hoverIndex) {
      if (labels == null || labels.length == 0 || width <= 8.0F) {
         return;
      }
      int accent = UiTheme.accentColor();
      GlassRenderer.drawRoundedBox(x, y, width, height, CTRL_RADIUS, UiTheme.withAlpha(ctrlFillArgb(), 210),
            UiTheme.withAlpha(0xFFFFFFFF, 26), 1.0F);
      float segW = width / (float)labels.length;
      InterFontUtil face = menuSmallFont();
      for (int i = 0; i < labels.length; i++) {
         float sx = x + segW * (float)i;
         boolean active = i == activeIndex;
         boolean hovered = i == hoverIndex;
         if (active) {
            int fill = UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFF15131E, 0.30F), 238);
            GlassRenderer.drawRoundedBox(sx + 1.0F, y + 1.0F, segW - 2.0F, height - 2.0F, Math.max(1.0F, CTRL_RADIUS - 1.0F),
                  fill, UiTheme.withAlpha(UiTheme.accentSoftGlow(), 205), 1.0F);
         } else if (hovered) {
            GlassRenderer.drawRoundedBox(sx + 1.0F, y + 1.0F, segW - 2.0F, height - 2.0F, Math.max(1.0F, CTRL_RADIUS - 1.0F),
                  UiTheme.withAlpha(0xFFFFFFFF, 20), 0, 0.0F);
         }
         int text = active ? 0xFFFFFFFF : (hovered ? UiTheme.TEXT_PRIMARY : UiTheme.scaleAlpha(TEXT_SUB, 0.92F));
         if (face != null) {
            face.drawCenteredStringInBox(menuFit(face, labels[i], Math.max(6.0F, segW - 8.0F)),
                  (double)sx, (double)y, (double)segW, (double)height, text);
         }
      }
   }

   /**
    * Numeric stepper: a dark pill with a "-" zone, a centred value and a "+" zone. Disabled zones dim.
    */
   public static void menuStepper(float x, float y, float width, float height, String value,
         boolean canDec, boolean canInc, float decHover, float incHover) {
      GlassRenderer.drawRoundedBox(x, y, width, height, 4.0F, UiTheme.withAlpha(0xFFFFFFFF, 8),
            UiTheme.withAlpha(0xFFFFFFFF, 55), 1.0F);
      float zoneW = Math.min(22.0F, width * 0.28F);
      float dh = UiAnimation.clamp01(decHover);
      float ih = UiAnimation.clamp01(incHover);
      if (canDec && dh > 0.02F) {
         GlassRenderer.drawRoundedBox(x + 1.0F, y + 1.0F, zoneW - 1.0F, height - 2.0F, CTRL_RADIUS - 1.0F,
               UiTheme.withAlpha(0xFFFFFFFF, Math.round(26.0F * dh)), 0, 0.0F);
      }
      if (canInc && ih > 0.02F) {
         GlassRenderer.drawRoundedBox(x + width - zoneW, y + 1.0F, zoneW - 1.0F, height - 2.0F, CTRL_RADIUS - 1.0F,
               UiTheme.withAlpha(0xFFFFFFFF, Math.round(26.0F * ih)), 0, 0.0F);
      }
      InterFontUtil face = menuSmallFont();
      if (face != null) {
         int decCol = canDec ? (dh > 0.02F ? 0xFFFFFFFF : UiTheme.TEXT_SECONDARY) : UiTheme.TEXT_DISABLED;
         int incCol = canInc ? (ih > 0.02F ? 0xFFFFFFFF : UiTheme.TEXT_SECONDARY) : UiTheme.TEXT_DISABLED;
         if (LucideIcon.MINUS.isAvailable()) {
            LucideIcon.MINUS.drawCentered(x + zoneW * 0.5F, y + height * 0.5F, 10.0F, decCol, false);
            LucideIcon.PLUS.drawCentered(x + width - zoneW * 0.5F, y + height * 0.5F, 10.0F, incCol, false);
         } else {
            face.drawCenteredStringInBox("-", (double)x, (double)y, (double)zoneW, (double)height, decCol);
            face.drawCenteredStringInBox("+", (double)(x + width - zoneW), (double)y, (double)zoneW, (double)height, incCol);
         }
         float midX = x + zoneW + 2.0F;
         float midW = Math.max(10.0F, width - zoneW * 2.0F - 4.0F);
         face.drawCenteredStringInBox(menuFit(face, value == null ? "" : value, midW),
               (double)midX, (double)y, (double)midW, (double)height, UiTheme.TEXT_PRIMARY);
      }
   }

   /** Slider rail with accent fill, a white knob and an optional right-side value badge. */
   public static void menuSlider(float x, float y, float width, float height, float progress, String valueBadge, float hoverT) {
      float p = UiAnimation.clamp01(progress);
      float h = UiAnimation.clamp01(hoverT);
      int accent = UiTheme.accentColor();
      InterFontUtil face = menuSmallFont();
      float badgeW = valueBadge != null && !valueBadge.isEmpty() && face != null
            ? Math.max(34.0F, Math.min(width * 0.36F, face.getStringWidth(valueBadge) + 12.0F)) : 0.0F;
      float gap = badgeW > 0.0F ? 8.0F : 0.0F;
      float trackW = Math.max(30.0F, width - badgeW - gap);
      float barH = 4.5F;
      float barY = y + (height - barH) * 0.5F;

      GlassRenderer.drawRoundedBox(x, barY, trackW, barH, barH * 0.5F, UiTheme.withAlpha(0xFF0A0812, 175),
            UiTheme.withAlpha(0xFFFFFFFF, 26), 0.75F);
      float fillW = trackW * p;
      if (fillW > 1.0F) {
         GlassRenderer.drawRoundedGradientBoxHorizontal(x, barY, Math.max(barH, fillW), barH, barH * 0.5F,
               UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.20F),
               UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F), 1.0F);
      }
      float knobX = x + fillW;
      float knobY = barY + barH * 0.5F;
      GlassRenderer.drawCircle(knobX, knobY, 5.2F + h * 1.0F, UiTheme.withAlpha(accent, Math.round(90.0F + 75.0F * h)));
      GlassRenderer.drawCircle(knobX, knobY, 3.2F, 0xFFF8FAFC);

      if (badgeW > 0.0F && face != null) {
         float bx = x + trackW + gap;
         float bh = Math.min(height, 18.0F);
         float by = y + (height - bh) * 0.5F;
         GlassRenderer.drawRoundedBox(bx, by, badgeW, bh, 4.0F, UiTheme.withAlpha(0xFFFFFFFF, 8),
               UiTheme.withAlpha(0xFFFFFFFF, 55), 1.0F);
         face.drawCenteredStringInBox(menuFit(face, valueBadge, badgeW - 6.0F), (double)bx, (double)by, (double)badgeW, (double)bh,
               UiTheme.TEXT_PRIMARY);
      }
   }

   /** Dropdown trigger: a dark control showing the current value with a trailing chevron. */
   public static void menuDropdown(float x, float y, float width, float height, String value, boolean open, float hoverT) {
      float h = UiAnimation.clamp01(hoverT);
      int ring = open ? UiTheme.withAlpha(UiTheme.lerpArgb(UiTheme.accentColor(), 0xFFFFFFFF, 0.35F), 165)
            : ctrlRingArgb(h);
      GlassRenderer.drawRoundedBox(x, y, width, height, 4.0F, UiTheme.withAlpha(0xFFFFFFFF, 8), ring, 1.0F);
      InterFontUtil face = menuSmallFont();
      if (face != null) {
         face.drawVerticallyCenteredString(menuFit(face, value == null ? "" : value, width - 24.0F),
               (double)(x + 9.0F), (double)y, (double)height, UiTheme.TEXT_PRIMARY);
      }
      if (LucideIcon.CHEVRON_DOWN.isAvailable()) {
         LucideIcon.CHEVRON_DOWN.draw(x + width - 15.0F, y + (height - 10.0F) * 0.5F, 10.0F,
               open ? UiTheme.TEXT_PRIMARY : UiTheme.scaleAlpha(TEXT_SUB, 0.9F), false);
      }
   }

   /** Search / filter field in the menu material with a search glyph and a blinking caret. */
   public static void menuSearch(float x, float y, float width, float height, String query, String placeholder,
         boolean focused, float hoverT) {
      float h = UiAnimation.clamp01(hoverT);
      int ring = focused ? UiTheme.withAlpha(UiTheme.lerpArgb(UiTheme.accentColor(), 0xFFFFFFFF, 0.30F), 170) : ctrlRingArgb(h);
      GlassRenderer.drawRoundedBox(x, y, width, height, CTRL_RADIUS, UiTheme.withAlpha(ctrlFillArgb(), 205), ring, 1.0F);
      float iconSize = 10.0F;
      if (LucideIcon.SEARCH.isAvailable()) {
         LucideIcon.SEARCH.draw(x + 9.0F, y + (height - iconSize) * 0.5F, iconSize,
               focused ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED, false);
      }
      InterFontUtil face = menuSmallFont();
      if (face == null) {
         return;
      }
      boolean empty = query == null || query.isEmpty();
      float textX = x + 24.0F;
      float textW = Math.max(12.0F, x + width - 22.0F - textX);
      boolean caret = focused && (System.currentTimeMillis() / 500L) % 2L == 0L;
      if (empty) {
         if (caret) {
            face.drawVerticallyCenteredString("|", (double)textX, (double)y, (double)height, UiTheme.TEXT_PRIMARY);
         }
         face.drawVerticallyCenteredString(menuFit(face, placeholder, textW), (double)(textX + (focused ? 4.0F : 0.0F)),
               (double)y, (double)height, UiTheme.TEXT_MUTED);
      } else {
         face.drawVerticallyCenteredString(menuFit(face, caret ? query + "|" : query, textW), (double)textX, (double)y,
               (double)height, UiTheme.TEXT_PRIMARY);
      }
   }

   /**
    * Floating popover list in the menu material. {@code selectedIndex}/{-1} and {@code hoveredIndex}
    * highlight rows; a scissor keeps the list inside the box while {@code scrollY} shifts it.
    */
   public static void menuPopover(float x, float y, float width, float height, float scrollY, java.util.List<String> items,
         int selectedIndex, int hoveredIndex) {
      GlassRenderer.drawFloatingGlassPopup(x, y, width, height, 7.0F, 1.0F,
            UiTheme.withAlpha(UiTheme.lerpArgb(UiTheme.accentColor(), 0xFFFFFFFF, 0.30F), 150));
      InterFontUtil face = menuSmallFont();
      float rowH = 17.0F;
      float pad = 4.0F;
      float listTop = y + 4.0F;
      float listBottom = y + height - 4.0F;
      AugustusGuiScreen.enableScissor(Math.round(x + 2.0F), Math.round(listTop), Math.round(x + width - 2.0F), Math.round(listBottom));
      int accent = UiTheme.accentColor();
      for (int i = 0; i < items.size(); i++) {
         float ry = listTop - scrollY + (float)i * rowH;
         if (ry + rowH < listTop || ry > listBottom) {
            continue;
         }
         boolean sel = i == selectedIndex;
         boolean hov = i == hoveredIndex;
         if (sel) {
            GlassRenderer.drawRoundedBox(x + pad, ry, width - pad * 2.0F, rowH - 1.0F, CTRL_RADIUS,
                  UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFF15131E, 0.30F), 230),
                  UiTheme.withAlpha(UiTheme.accentSoftGlow(), 190), 1.0F);
         } else if (hov) {
            GlassRenderer.drawRoundedBox(x + pad, ry, width - pad * 2.0F, rowH - 1.0F, CTRL_RADIUS,
                  UiTheme.withAlpha(0xFFFFFFFF, 26), 0, 0.0F);
         }
         if (face != null) {
            int col = sel ? 0xFFFFFFFF : (hov ? UiTheme.TEXT_PRIMARY : UiTheme.scaleAlpha(TEXT_SUB, 0.95F));
            face.drawVerticallyCenteredString(menuFit(face, items.get(i), width - pad * 2.0F - 26.0F),
                  (double)(x + pad + 8.0F), (double)ry, (double)(rowH - 1.0F), col);
         }
      }
      AugustusGuiScreen.disableScissor();
   }

   /** Which segment of {@code count} uniform segments the cursor is over, or -1. */
   public static int menuHitSegment(float x, float y, float width, float height, int count, int mouseX, int mouseY) {
      if (count <= 0 || !menuHovered(x, y, width, height, mouseX, mouseY)) {
         return -1;
      }
      float segW = width / (float)count;
      int idx = (int)(((float)mouseX - x) / Math.max(1.0F, segW));
      return idx >= 0 && idx < count ? idx : -1;
   }

   /** A small pill badge (counts, status). Returns the width drawn. */
   public static float menuPillBadge(String text, float x, float y, int bgArgb, int textArgb) {
      return menuBadge(text, x, y, bgArgb, textArgb);
   }
}
