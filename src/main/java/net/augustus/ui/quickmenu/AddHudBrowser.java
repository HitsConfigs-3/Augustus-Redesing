package net.augustus.ui.quickmenu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.modules.Module;
import net.augustus.modules.ModuleManager;
import net.augustus.render.RenderUtil;
import net.augustus.ui.icons.IconManager;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.file.ClientFileUtil;
import net.minecraft.client.Minecraft;

/**
 * The "Add to HUD" visual-module browser.
 *
 * <p>It deploys directly under the expanded launcher bar, sharing the bar's width, so the two read as one
 * navbar + dropdown. Inside: a header (back/forward, title, filter field, order dropdown, close), a row of
 * closely-packed underline tabs, and a grid of translucent cards that cascade in when the tab changes. Only
 * the curated visual catalog is listed.
 */
public final class AddHudBrowser {
   private static final String[][] CATALOG = {
      {},
      {},
      {
         "HUD", "ArrayList", "Coordinates", "HealthDisplay", "ArmorStatus", "PotionHUD",
         "KeyStrokes", "TargetHud", "Scoreboard", "TabList", "Chat", "MiniMap", "Hotbar"
      },
      {
         "BlockAnimation", "BlockOverlay", "LegacyAnimations", "SwingAnimation",
         "MoreSwing", "ItemPhysics", "CustomGlint", "CustomItemPos"
      },
      {
         "Model", "ModelRenderer", "ChinaHat", "Cosmetics", "CustomCape", "CustomSkin",
         "NoArmorOverlay"
      },
      {
         "Particle", "MoveCircles", "Line", "ArrowHitboxes", "AttackEffects", "KillEffects",
         "FullBright"
      }
   };

   /** Status tabs (0..2) filter the current selection; category tabs (3..6) pick a category. */
   private static final String[] TAB_LABELS = {
      "All", "Favorites", "Enabled", "HUD", "Animations", "Cosmetics", "Effects"
   };

   private static final String[] SORT_LABELS = {
      "Recommended order", "A - Z order", "Z - A order"
   };

   private static final String FAV_DIR = ClientFileUtil.WORKING_DIR + "augustus";
   private static final String FAV_FILE = "hud_browser_favorites.json";

   private static final Set<String> favorites = new LinkedHashSet<String>();
   private static boolean favoritesLoaded;

   private boolean open;
   private float anim;
   private int tab;
   private float scroll;
   private float scrollTarget;
   private boolean scrollbarDrag;
   private float scrollbarGrab;
   private final float[] scrollbarRect = new float[4];
   private float scrollbarTrackY;
   private float scrollbarTrackH;
   private float scrollbarThumbY;
   private float scrollbarThumbH;
   private int sortChoice;
   private boolean sortOpen;
   private int viewMode;
   private String search = "";
   private boolean searchFocused;
   private String hoverId;
   private String lastHoverId;
   private float tabSwitch = 1.0F;
   /** Soft white wash that follows the pointer over the panel, matching the bar/module sheets. */
   private float panelCursorLight;
   /** Opens the settings sheet for a module right-clicked in the Modules view. */
   private final java.util.function.Consumer<Module> moduleOpenHandler;

   public AddHudBrowser(java.util.function.Consumer<Module> moduleOpenHandler) {
      this.moduleOpenHandler = moduleOpenHandler;
   }

   // Geometry.
   private float u = 1.0F;
   private float guiW;
   private float guiH;

   private float panelX;
   private float panelY;
   private float panelW;
   private float panelH;
   private float contentX;
   private float contentW;
   private float topBarY;
   private float topBarH;

   private float tabsY;
   private float tabsH;
   private float dividerY;
   private float gridTop;
   private float gridBottom;
   private float cardW;
   private float cardH;
   private float cardGap;
   private int cols = 4;

   private float backCx;
   private float fwdCx;
   private float closeCx;
   private float closeCy;
   private float closeR;
   private final float[] filterRect = new float[4];
   private final float[] sortRect = new float[4];
   private final float[] backRect = new float[4];
   private final float[] fwdRect = new float[4];
   private final float[] sortMenuRect = new float[4];
   private final float[][] sortOptionRects = new float[SORT_LABELS.length][4];

   private float maxScroll;

   private final float[][] tabRects = new float[TAB_LABELS.length][4];
   private final List<float[]> cardRects = new ArrayList<float[]>();
   private final List<Module> cardModules = new ArrayList<Module>();

   public boolean isVisible() {
      return this.open || this.anim > 0.01F;
   }

   public boolean isOpen() {
      return this.open;
   }

   public float anim() {
      return this.anim;
   }

   public String searchText() {
      return this.search;
   }

   public boolean isSearchFocused() {
      return this.searchFocused;
   }

   public void setSearchFocused(boolean value) {
      this.searchFocused = value;
   }

   public int viewMode() {
      return this.viewMode;
   }

   public void setViewMode(int mode) {
      int next = mode < 0 ? 0 : (mode > 2 ? 2 : mode);
      if (next != this.viewMode) {
         this.viewMode = next;
         this.scroll = 0.0F;
         this.tabSwitch = 0.0F;
      }
   }

   public void open() {
      ensureFavoritesLoaded();
      this.open = true;
      this.tab = 0;
      this.scroll = 0.0F;
      this.scrollTarget = 0.0F;
      this.scrollbarDrag = false;
      this.sortOpen = false;
      this.search = "";
      this.searchFocused = false;
      this.hoverId = null;
      this.tabSwitch = 0.0F;
   }

   public void close() {
      this.open = false;
      this.searchFocused = false;
      this.sortOpen = false;
      this.scrollbarDrag = false;
   }

   /** Closes without the slide-out envelope, used when a right-click hands over to the settings sheet. */
   public void closeImmediate() {
      this.close();
      this.anim = 0.0F;
      this.lastHoverId = null;
   }

   public void tick() {
      // Snappy open/close so the rise reads as a quick reveal; closing is a touch quicker than opening.
      this.anim = UiAnimation.smooth(this.anim, this.open ? 1.0F : 0.0F, this.open ? 11.0F : 16.0F);
      this.tabSwitch = UiAnimation.smooth(this.tabSwitch, 1.0F, 10.0F);
      // Eased scrolling: the wheel nudges a target and the view glides toward it, so it feels fluid.
      this.scroll = UiAnimation.smooth(this.scroll, this.scrollTarget, 17.0F);
   }

   // ---------------------------------------------------------------------------------------------
   // Layout
   // ---------------------------------------------------------------------------------------------

   /**
    * Anchors the panel under the launcher: it shares the bar's horizontal span and hangs from its bottom
    * edge, filling whatever vertical room is left before the screen edge.
    */
   public void layout(float screenW, float screenH, float anchorX, float anchorW, float anchorBottom) {
      this.guiW = screenW;
      this.guiH = screenH;
      this.u = Math.max(0.62F, Math.min(1.06F, Math.min(screenW / 1000.0F, screenH / 680.0F)));
      float u = this.u;

      this.panelY = anchorBottom + 12.0F * u;
      float avail = screenH - this.panelY - 30.0F * u;
      this.panelH = Math.max(150.0F * u, Math.min(620.0F * u, avail));
      float wanted = Math.min(Math.max(anchorW, 360.0F * u), screenW - 40.0F * u);
      this.panelW = Math.max(320.0F * u, wanted);
      this.panelX = anchorX + (anchorW - this.panelW) * 0.5F;

      this.cols = columnsFor(this.viewMode);
      float pad = 15.0F * u;
      this.contentX = this.panelX + pad;
      this.contentW = this.panelW - pad * 2.0F;
      this.topBarY = this.panelY + 13.0F * u;
      this.topBarH = 32.0F * u;
      this.tabsY = this.topBarY + this.topBarH + 9.0F * u;
      this.tabsH = 22.0F * u;
      this.dividerY = this.tabsY + this.tabsH;
      this.gridTop = this.dividerY + 12.0F * u;
      this.gridBottom = this.panelY + this.panelH - pad;
      this.cardGap = 14.0F * u;
      this.cardW = (this.contentW - (float)(this.cols - 1) * this.cardGap) / (float)this.cols;
      this.cardH = cardHeightFor(this.viewMode, this.cardW, u);

      float cy = this.topBarY + this.topBarH * 0.5F;
      this.closeR = 6.0F * u;
      this.closeCx = this.contentX + this.contentW - 6.0F * u;
      this.closeCy = cy;
      float fieldH = 23.0F * u;
      float sortW = Math.min(150.0F * u, this.contentW * 0.34F);
      this.sortRect[0] = this.closeCx - 13.0F * u - sortW;
      this.sortRect[1] = cy - fieldH * 0.5F;
      this.sortRect[2] = sortW;
      this.sortRect[3] = fieldH;
      float filterW = Math.min(150.0F * u, this.contentW * 0.34F);
      this.filterRect[0] = this.sortRect[0] - 8.0F * u - filterW;
      this.filterRect[1] = cy - fieldH * 0.5F;
      this.filterRect[2] = filterW;
      this.filterRect[3] = fieldH;
      this.backCx = this.contentX + 9.0F * u;
      this.fwdCx = this.backCx + 21.0F * u;
      this.backRect[0] = this.backCx - 9.0F * u;
      this.backRect[1] = cy - 9.0F * u;
      this.backRect[2] = 18.0F * u;
      this.backRect[3] = 18.0F * u;
      this.fwdRect[0] = this.fwdCx - 9.0F * u;
      this.fwdRect[1] = cy - 9.0F * u;
      this.fwdRect[2] = 18.0F * u;
      this.fwdRect[3] = 18.0F * u;

      float optH = 21.0F * u;
      this.sortMenuRect[0] = this.sortRect[0];
      this.sortMenuRect[1] = this.sortRect[1] + this.sortRect[3] + 4.0F * u;
      this.sortMenuRect[2] = this.sortRect[2];
      this.sortMenuRect[3] = optH * (float)SORT_LABELS.length + 10.0F * u;
      for (int i = 0; i < SORT_LABELS.length; i++) {
         this.sortOptionRects[i][0] = this.sortMenuRect[0] + 4.0F * u;
         this.sortOptionRects[i][1] = this.sortMenuRect[1] + 5.0F * u + (float)i * optH;
         this.sortOptionRects[i][2] = this.sortMenuRect[2] - 8.0F * u;
         this.sortOptionRects[i][3] = optH;
      }
   }

   private static int columnsFor(int mode) {
      switch (mode) {
         case 1: return 1;
         case 2: return 2;
         default: return 4;
      }
   }

   private static float cardHeightFor(int mode, float cardW, float u) {
      switch (mode) {
         case 1: return 46.0F * u;
         case 2: return cardW * 0.44F;
         default: return cardW * 0.60F;
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Drawing
   // ---------------------------------------------------------------------------------------------

   public void draw(int mouseX, int mouseY) {
      float a = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.anim));
      if (a <= 0.01F) {
         return;
      }
      float u = this.u;
      int accent = UiTheme.accentColor();
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();
      this.hoverId = null;
      this.cardRects.clear();
      this.cardModules.clear();

      float slide = (1.0F - a) * 12.0F * u;
      this.drawPanelShadow(a, slide);
      this.drawMenuPanel(u, a, accent, slide, mouseX, mouseY);
      this.drawTopBar(u, a, accent, bold, body, slide, mouseX, mouseY);
      this.drawTabs(u, a, accent, bold, body, slide, mouseX, mouseY);
      this.drawGrid(u, a, accent, body, slide, mouseX, mouseY);
      this.drawSortMenu(u, a, accent, body, slide, mouseX, mouseY);

      boolean closeHov = this.overClose(mouseX, mouseY);
      if (closeHov) {
         this.hoverId = "close";
      }
      float cp = UiAnimation.clamp01(UiTheme.smoothState("ahb.close", closeHov ? 1.0F : 0.0F));
      LucideIcon.CLOSE.drawCentered(this.closeCx, this.closeCy + slide, this.closeR * 1.9F,
         this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, cp), a), false);

      if (this.hoverId != null && !this.hoverId.equals(this.lastHoverId)) {
         ClientSounds.playSound(ClientSounds.UI_HOVER, 0.6F, 0.94F + (float)Math.random() * 0.12F);
      }
      this.lastHoverId = this.hoverId;
   }

   /**
    * Depth under the panel: a soft, dark shadow that fades to nothing.
    *
    * <p>The old implementation drew an accent radial glow whose falloff never reached zero before its
    * own rounded quad edge (the glow radius was 0.6x the panel width while the quad was only ~80 px
    * wider). The shader then clipped it into a flat, filled rounded rectangle, which is what read as a
    * light rectangle sitting behind the bar and menu. A real blurred shadow has no hard edge.
    */
   private void drawPanelShadow(float a, float slide) {
      float u = this.u;
      GlassRenderer.drawSoftShadow(this.panelX, this.panelY + slide + 3.0F * u, this.panelW, this.panelH,
         14.0F * u, 14.0F * u, 4.0F * u, this.fade(0x60030408, a));
   }

   private void drawMenuPanel(float u, float a, int accent, float slide, int mouseX, int mouseY) {
      float px = this.panelX;
      float py = this.panelY + slide;
      float r = 14.0F * u;
      LauncherBar.drawQuickPanelGlass(px, py, this.panelW, this.panelH, r, a);
      GlassRenderer.drawRoundedOutline(px, py, this.panelW, this.panelH, r, 1.0F,
         this.fade(UiTheme.withAlpha(accent, 100), a));

      // Cursor light: the same soft white wash the bar/module sheets carry, so every window responds to
      // the pointer instead of only the bar settings sheet. Drawn over the glass and under the content.
      this.panelCursorLight = UiAnimation.smooth(this.panelCursorLight,
         RenderUtil.isHovered(px, py, this.panelW, this.panelH, mouseX, mouseY) ? 1.0F : 0.0F, 9.0F);
      if (this.panelCursorLight > 0.01F) {
         float lx = Math.max(px + r, Math.min(px + this.panelW - r, (float)mouseX));
         float ly = Math.max(py + r, Math.min(py + this.panelH - r, (float)mouseY));
         GlassRenderer.drawRadialGlow(px, py, this.panelW, this.panelH, r, lx, ly,
            this.panelW * 0.24F, this.panelH * 0.30F, 2.2F, 2.2F,
            this.fade(0xFFFFFFFF, 0.10F * this.panelCursorLight * a));
      }
   }

   private void drawTopBar(float u, float a, int accent, InterFontUtil bold, InterFontUtil body,
         float slide, int mouseX, int mouseY) {
      float y = this.topBarY + slide;
      float cy = y + this.topBarH * 0.5F;

      boolean bHov = RenderUtil.isHovered(this.backRect[0], this.backRect[1] + slide, this.backRect[2],
         this.backRect[3], mouseX, mouseY);
      boolean fHov = RenderUtil.isHovered(this.fwdRect[0], this.fwdRect[1] + slide, this.fwdRect[2],
         this.fwdRect[3], mouseX, mouseY);
      if (bHov) {
         this.hoverId = "back";
      }
      if (fHov) {
         this.hoverId = "fwd";
      }
      float bA = UiTheme.smoothState("ahb.back", bHov ? 1.0F : 0.0F);
      float fA = UiTheme.smoothState("ahb.fwd", fHov ? 1.0F : 0.0F);
      LucideIcon.ARROW_LEFT.drawCentered(this.backCx, cy, 13.0F * u,
         this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, bA), a), false);
      LucideIcon.ARROW_RIGHT.drawCentered(this.fwdCx, cy, 13.0F * u,
         this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, fA), a), false);

      if (bold != null) {
         float ts = 16.0F * u;
         bold.drawStringAtSize("Modules", this.fwdCx + 23.0F * u,
            cy - this.textH(bold, ts) * 0.5F, ts, this.fade(0xFFFFFFFF, a), false);
      }

      this.drawOutlinedField(this.filterRect, u, a, accent, mouseX, mouseY, "filter",
         LucideIcon.FILTER, this.search.isEmpty() ? "Filter modules" : this.search, "ahb.filter",
         this.searchFocused ? 1.0F : 0.0F, body, cy, slide, this.search.isEmpty());

      // Order dropdown field.
      float sx = this.sortRect[0];
      float sy = this.sortRect[1] + slide;
      float sw = this.sortRect[2];
      float sh = this.sortRect[3];
      boolean sHov = RenderUtil.isHovered(sx, sy, sw, sh, mouseX, mouseY) || this.sortOpen;
      if (sHov) {
         this.hoverId = "sort";
      }
      float sA = UiTheme.smoothState("ahb.sort", sHov ? 1.0F : 0.0F);
      float sortR = sh * 0.36F;
      GlassRenderer.drawRoundedGradientBox(sx, sy, sw, sh, sortR,
         this.fade(UiTheme.lerpArgb(0xFF0A0914, accent, 0.05F), (0.20F + 0.12F * sA) * a),
         this.fade(0xFF07070C, (0.24F + 0.12F * sA) * a),
         this.fade(UiTheme.lerpArgb(UiTheme.withAlpha(accent, 120), 0xFFFFFFFF, 0.35F * sA),
            (0.60F + 0.35F * sA) * a), 1.0F, 0.05F);
      LucideIcon.ARROWS_SORT.drawCentered(sx + 12.0F * u, cy, 11.0F * u,
         this.fade(UiTheme.TEXT_SECONDARY, a), false);
      if (body != null) {
         float fs = 8.5F * u;
         body.drawStringAtSize(SORT_LABELS[this.sortChoice], sx + 23.0F * u, cy - this.textH(body, fs) * 0.5F,
            fs, this.fade(UiTheme.TEXT_SECONDARY, a), false);
      }
      float chev = this.sortOpen ? 1.0F : 0.0F;
      LucideIcon.CHEVRON_DOWN.drawCentered(sx + sw - 11.0F * u, cy + chev * 1.0F * u, 9.0F * u,
         this.fade(UiTheme.mutedTextColor(), a), false);
   }

   private void drawOutlinedField(float[] rect, float u, float a, int accent, int mouseX, int mouseY,
         String id, LucideIcon icon, String text, String animKey, float extraFocus, InterFontUtil body,
         float cy, float slide, boolean muted) {
      float fx = rect[0];
      float fy = rect[1] + slide;
      float fw = rect[2];
      float fh = rect[3];
      boolean hov = RenderUtil.isHovered(fx, fy, fw, fh, mouseX, mouseY);
      if (hov) {
         this.hoverId = id;
      }
      float st = UiTheme.smoothState(animKey, hov ? 1.0F : 0.0F);
      float sel = Math.max(st, extraFocus);
      float r = fh * 0.36F;
      GlassRenderer.drawRoundedGradientBox(fx, fy, fw, fh, r,
         this.fade(UiTheme.lerpArgb(0xFF0A0914, accent, 0.05F), (0.20F + 0.12F * sel) * a),
         this.fade(0xFF07070C, (0.24F + 0.12F * sel) * a),
         this.fade(UiTheme.lerpArgb(UiTheme.withAlpha(accent, 120), 0xFFFFFFFF, 0.35F * sel),
            (0.60F + 0.35F * sel) * a), 1.0F, 0.05F);
      icon.drawCentered(fx + 12.0F * u, cy, 11.0F * u, this.fade(UiTheme.TEXT_SECONDARY, a), false);
      if (body != null) {
         float fs = 8.5F * u;
         body.drawStringAtSize(text, fx + 23.0F * u, cy - this.textH(body, fs) * 0.5F, fs,
            this.fade(muted ? UiTheme.TEXT_MUTED : UiTheme.TEXT_PRIMARY, a), false);
      }
   }

   private void drawTabs(float u, float a, int accent, InterFontUtil bold, InterFontUtil body,
         float slide, int mouseX, int mouseY) {
      float y = this.tabsY + slide;
      float ts = 9.5F * u;
      // Medium weight, not bold: the tab captions were too heavy; the numbers keep the same face so
      // they stay consistent with the labels.
      InterFontUtil face = FontManager.interMedium != null ? FontManager.interMedium
         : (bold != null ? bold : body);

      int n = TAB_LABELS.length;
      float[] widths = new float[n];
      float total = 0.0F;
      for (int i = 0; i < n; i++) {
         float tw = face != null ? this.textW(face, TAB_LABELS[i], ts) : 24.0F * u;
         float nw = face != null ? this.textW(face, Integer.toString(this.countForTab(i)), ts * 0.92F) : 10.0F * u;
         widths[i] = tw + 6.0F * u + nw;
         total += widths[i];
      }
      // Keep the tabs clustered together instead of spreading them across the whole width.
      float gap = 15.0F * u;
      if (total + gap * (float)(n - 1) > this.contentW) {
         gap = Math.max(7.0F * u, (this.contentW - total) / (float)Math.max(1, n - 1));
      }

      // One single hairline under the tabs: a dark theme tint everywhere, brightened under the active tab.
      float lineY = this.dividerY + slide - 2.0F * u;
      float lineH = Math.max(1.0F, 1.0F * u);
      int divider = UiTheme.lerpArgb(accent, 0xFF000000, 0.45F);
      GlassRenderer.drawRoundedRect(this.contentX, lineY, this.contentW, lineH, lineH * 0.5F,
         this.fade(UiTheme.withAlpha(divider, 140), a));

      float cx = this.contentX;
      for (int i = 0; i < n; i++) {
         String label = TAB_LABELS[i];
         String num = Integer.toString(this.countForTab(i));
         float w = widths[i];
         boolean active = this.tab == i;
         boolean hov = RenderUtil.isHovered(cx - 2.0F * u, y, w + 4.0F * u, this.tabsH, mouseX, mouseY);
         if (hov) {
            this.hoverId = "tab:" + i;
         }
         this.tabRects[i][0] = cx - 2.0F * u;
         this.tabRects[i][1] = y;
         this.tabRects[i][2] = w + 4.0F * u;
         this.tabRects[i][3] = this.tabsH;
         float act = UiAnimation.clamp01(UiTheme.smoothState("ahb.tab." + i, active ? 1.0F : 0.0F));
         float labelW = this.textW(face, label, ts);
         if (face != null) {
            int color = this.fade(active ? 0xFFFFFFFF : UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF,
               hov ? 0.35F : 0.0F), a);
            float ty = y + (this.tabsH - this.textH(face, ts)) * 0.5F;
            face.drawStringAtSize(label, cx, ty, ts, color, active);
            face.drawStringAtSize(num, cx + labelW + 6.0F * u, ty + 0.5F * u, ts * 0.92F,
               this.fade(UiTheme.lerpArgb(UiTheme.TEXT_DISABLED, 0xFFFFFFFF, hov ? 0.2F : 0.0F), a), false);
         }
         // The active highlight spans the whole tab ("All 35") and sits on the very same line as the divider.
         if (act > 0.01F) {
            GlassRenderer.drawRoundedRect(cx, lineY, w * act, lineH, lineH * 0.5F,
               this.fade(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F), a));
         }
         cx += w + gap;
      }
   }

   private void drawGrid(float u, float a, int accent, InterFontUtil body, float slide,
         int mouseX, int mouseY) {
      List<Module> mods = this.filteredModules();
      int rows = Math.max(1, (mods.size() + this.cols - 1) / this.cols);
      float totalH = (float)rows * this.cardH + (float)Math.max(0, rows - 1) * this.cardGap;
      float viewH = Math.max(1.0F, this.gridBottom - this.gridTop);
      this.maxScroll = Math.max(0.0F, totalH - viewH);
      this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget));
      this.scroll = Math.max(0.0F, Math.min(this.maxScroll, this.scroll));

      Minecraft mc = Minecraft.getMinecraft();
      float sf = mc != null && this.guiH > 0.0F ? (float)mc.displayHeight / this.guiH : 1.0F;
      GlassRenderer.pushVerticalScissor((this.gridTop + slide) * sf, (this.gridBottom + slide) * sf);
      try {
         if (mods.isEmpty() && body != null) {
            String msg = "No matches";
            float fs = 10.0F * u;
            float tw = this.textW(body, msg, fs);
            body.drawStringAtSize(msg, this.contentX + (this.contentW - tw) * 0.5F,
               this.gridTop + slide + viewH * 0.4F, fs, this.fade(UiTheme.mutedTextColor(), a), false);
         }
         for (int i = 0; i < mods.size(); i++) {
            int col = i % this.cols;
            int row = i / this.cols;
            float cx = this.contentX + (float)col * (this.cardW + this.cardGap);
            float baseY = this.gridTop + slide - this.scroll + (float)row * (this.cardH + this.cardGap);
            if (baseY + this.cardH < this.gridTop + slide - 6.0F || baseY > this.gridBottom + slide + 6.0F) {
               continue;
            }
            float openAppear = UiAnimation.clamp01((a - Math.min(0.40F, (float)i * 0.012F)) / 0.55F);
            float tabAppear = UiAnimation.clamp01((this.tabSwitch - Math.min(0.35F, (float)i * 0.035F)) / 0.60F);
            float appear = Math.min(openAppear, tabAppear);
            float rise = (1.0F - appear) * 9.0F * u;
            float cy = baseY + rise;
            this.cardRects.add(new float[] { cx, cy, this.cardW, this.cardH });
            this.cardModules.add(mods.get(i));
            this.drawCard(mods.get(i), cx, cy, u, a * appear, accent, body, mouseX, mouseY);
         }
      } finally {
         GlassRenderer.popScissor();
      }

      this.drawScrollbar(u, a, slide, viewH, mouseX, mouseY);
   }

   /**
    * The draggable scrollbar in the panel's right lane. The visible thumb is slim; the hit lane around it
    * is wider so it stays easy to grab. Its track geometry is cached for the drag handler.
    */
   private void drawScrollbar(float u, float a, float slide, float viewH, int mouseX, int mouseY) {
      float laneW = 14.0F * u;
      this.scrollbarRect[0] = this.panelX + this.panelW - laneW;
      this.scrollbarRect[1] = this.gridTop + slide;
      this.scrollbarRect[2] = laneW;
      this.scrollbarRect[3] = viewH;
      if (this.maxScroll <= 0.5F) {
         return;
      }
      float trackY = this.gridTop + slide + 3.0F * u;
      float trackH = viewH - 6.0F * u;
      float thumbH = Math.max(24.0F * u, trackH * (viewH / (viewH + this.maxScroll)));
      float frac = UiAnimation.clamp01(this.scroll / this.maxScroll);
      float thumbY = trackY + frac * (trackH - thumbH);
      float barX = this.panelX + this.panelW - 8.0F * u;
      boolean hov = this.scrollbarDrag || RenderUtil.isHovered(this.scrollbarRect[0], this.scrollbarRect[1],
         this.scrollbarRect[2], this.scrollbarRect[3], mouseX, mouseY);
      GlassRenderer.drawRoundedRect(barX, trackY, 3.5F * u, trackH, 1.75F * u,
         this.fade(0x1EFFFFFF, (hov ? 1.0F : 0.55F) * a));
      GlassRenderer.drawRoundedRect(barX, thumbY, 3.5F * u, thumbH, 1.75F * u,
         this.fade(UiTheme.withAlpha(0xFFFFFFFF, hov ? 200 : 135), a));
      this.scrollbarThumbY = thumbY;
      this.scrollbarThumbH = thumbH;
      this.scrollbarTrackY = trackY;
      this.scrollbarTrackH = trackH;
   }

   private void drawCard(Module module, float cx, float cy, float u, float a, int accent,
         InterFontUtil body, int mouseX, int mouseY) {
      float cw = this.cardW;
      float ch = this.cardH;
      boolean on = module != null && module.isToggled();
      String mkey = module != null ? module.getName() : "";
      float hv = UiTheme.smoothState("ahb.chov." + mkey,
         RenderUtil.isHovered(cx, cy, cw, ch, mouseX, mouseY) ? 1.0F : 0.0F);
      // Toggle envelope: every "on" cue (tint, border, corner dot, pill, label, icon) rides this, so
      // turning a module on or off crossfades instead of snapping. The bell term adds a small pop mid-way.
      float ton = UiTheme.smoothState("ahb.cardon." + mkey, on ? 1.0F : 0.0F);
      float bell = ton * (1.0F - ton) * 4.0F;

      float s = 1.0F + 0.020F * hv + 0.020F * bell;
      float dw = cw * s;
      float dh = ch * s;
      float dx = cx - (dw - cw) * 0.5F;
      float dy = cy - (dh - ch) * 0.5F;
      float r = 10.0F * u;

      // Translucent body that keeps its depth: the accent rides the border, pill and corner dot.
      int topFill = UiTheme.lerpArgb(0x700C0B14, accent, 0.04F + 0.08F * ton + 0.05F * hv);
      int botFill = UiTheme.lerpArgb(0x5C08080E, accent, 0.03F + 0.04F * ton + 0.03F * hv);
      int offBorder = UiTheme.withAlpha(accent, 78 + (int) (52.0F * hv));
      int onBorder = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.12F + 0.22F * hv);
      GlassRenderer.drawRoundedGradientBox(dx, dy, dw, dh, r,
         this.fade(topFill, a), this.fade(botFill, a),
         this.fade(UiTheme.lerpArgb(offBorder, onBorder, ton), (0.78F + 0.14F * ton) * a), 1.0F,
         0.05F + 0.11F * ton);

      float dotCx = dx + dw - 10.0F * u;
      float dotCy = dy + 9.0F * u;
      float dotR = 2.2F * u;
      // Off dot fades out as the on dot (plus its glow) fades in.
      GlassRenderer.drawCircle(dotCx, dotCy, dotR * 0.9F, this.fade(0xFF3C3C48, a * (1.0F - ton)));
      if (ton > 0.01F) {
         GlassRenderer.drawRadialGlow(dotCx - dotR * 2.6F, dotCy - dotR * 2.6F, dotR * 5.2F, dotR * 5.2F,
            dotR * 2.0F, dotCx, dotCy, dotR * 2.2F, dotR * 2.2F, 2.0F, 2.0F,
            this.fade(accent, 0.45F * ton * a));
         GlassRenderer.drawCircle(dotCx, dotCy, dotR * (0.72F + 0.28F * ton),
            this.fade(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.12F), a * ton));
      }

      float pillH = dh * (this.viewMode == 1 ? 0.46F : 0.26F);
      float pillW = dw - 8.0F * u;
      float pillX = dx + (dw - pillW) * 0.5F;
      float pillY = dy + dh - pillH - 4.0F * u;
      float iconCx = dx + dw * 0.5F;
      float iconCy = this.viewMode == 1 ? dy + dh * 0.5F - pillH * 0.55F : dy + dh * 0.36F;
      float iconSize = Math.min(dw * 0.23F, this.viewMode == 1 ? dh * 0.55F : dh * 0.40F);
      if (ton > 0.01F) {
         GlassRenderer.drawRadialGlow(iconCx - iconSize * 1.6F, iconCy - iconSize * 1.6F,
            iconSize * 3.2F, iconSize * 3.2F, iconSize, iconCx, iconCy,
            iconSize * 0.9F, iconSize * 0.9F, 2.0F, 2.0F, this.fade(accent, 0.12F * ton * a));
      }
      int iconCol = UiTheme.lerpArgb(
         UiTheme.lerpArgb(UiTheme.TEXT_SECONDARY, 0xFFFFFFFF, hv * 0.5F), 0xFFFFFFFF, ton);
      IconManager.drawCentered(iconFor(mkey), iconCx, iconCy, iconSize, this.fade(iconCol, a));

      // Off pill first, then the accent pill crossfades over it with the toggle envelope.
      GlassRenderer.drawRoundedGradientBox(pillX, pillY, pillW, pillH, pillH * 0.32F,
         this.fade(0x3A1B1B23, 0.96F * a), this.fade(0x30131319, 0.97F * a),
         this.fade(0x1EFFFFFF, (0.40F + 0.3F * hv) * a), 1.0F, 0.08F);
      if (ton > 0.01F) {
         GlassRenderer.drawRoundedGradientBox(pillX, pillY, pillW, pillH, pillH * 0.32F,
            this.fade(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.16F), 0.97F * ton * a),
            this.fade(UiTheme.lerpArgb(accent, 0xFF0A0714, 0.26F), 0.98F * ton * a),
            this.fade(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.50F), 0.20F * ton * a), 1.0F, 0.16F);
      }
      if (body != null && module != null) {
         float fs = 8.6F * u;
         String name = module.getName();
         float tw = this.textW(body, name, fs);
         int labelCol = UiTheme.lerpArgb(UiTheme.TEXT_SECONDARY, 0xFFE7E7F0, ton);
         body.drawStringAtSize(name, dx + (dw - tw) * 0.5F,
            pillY + (pillH - this.textH(body, fs)) * 0.5F, fs,
            this.fade(labelCol, a), false);
      }
   }

   private void drawSortMenu(float u, float a, int accent, InterFontUtil body, float slide,
         int mouseX, int mouseY) {
      if (!this.sortOpen) {
         return;
      }
      float x = this.sortMenuRect[0];
      float y = this.sortMenuRect[1] + slide;
      float w = this.sortMenuRect[2];
      float h = this.sortMenuRect[3];
      GlassRenderer.drawRoundedGradientBox(x, y, w, h, 8.0F * u,
         this.fade(0xFF141320, 0.98F * a), this.fade(0xFF0B0A14, 0.99F * a),
         this.fade(UiTheme.withAlpha(accent, 170), 0.9F * a), 1.0F, 0.06F);
      for (int i = 0; i < SORT_LABELS.length; i++) {
         float[] r = this.sortOptionRects[i];
         float ry = r[1] + slide;
         boolean hov = RenderUtil.isHovered(r[0], ry, r[2], r[3], mouseX, mouseY);
         if (hov) {
            this.hoverId = "sortopt:" + i;
         }
         float hv = UiTheme.smoothState("ahb.sortopt." + i, hov ? 1.0F : 0.0F);
         if (hv > 0.01F) {
            GlassRenderer.drawRoundedGradientBox(r[0], ry, r[2], r[3], 6.0F * u,
               this.fade(0x1EFFFFFF, hv * a), this.fade(0x0A000000, hv * a),
               this.fade(0x22FFFFFF, hv * a), 1.0F, 0.08F);
         }
         if (body != null) {
            float fs = 8.5F * u;
            body.drawStringAtSize(SORT_LABELS[i], r[0] + 9.0F * u, ry + (r[3] - this.textH(body, fs)) * 0.5F,
               fs, this.fade(this.sortChoice == i ? 0xFFFFFFFF : UiTheme.TEXT_SECONDARY, a), false);
         }
         if (this.sortChoice == i) {
            LucideIcon.CHECK.drawCentered(r[0] + r[2] - 9.0F * u, ry + r[3] * 0.5F, 10.0F * u,
               this.fade(accent, a), false);
         }
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Input
   // ---------------------------------------------------------------------------------------------

   public boolean mouseClicked(int mouseX, int mouseY, int button) {
      if (!this.open) {
         return false;
      }
      if (button == 1) {
         // Right-click opens the module's settings sheet (or the generic module sheet for non-HUD
         // modules). It must never toggle the Favorites list.
         for (int i = 0; i < this.cardRects.size() && i < this.cardModules.size(); i++) {
            float[] r = this.cardRects.get(i);
            if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
               Module module = this.cardModules.get(i);
               if (module != null && this.moduleOpenHandler != null) {
                  this.moduleOpenHandler.accept(module);
               }
               return true;
            }
         }
         return true;
      }
      if (button != 0) {
         return true;
      }
      if (this.sortOpen) {
         for (int i = 0; i < this.sortOptionRects.length; i++) {
            float[] r = this.sortOptionRects[i];
            if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
               this.sortChoice = i;
               this.sortOpen = false;
               this.tabSwitch = 0.0F;
               ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
               return true;
            }
         }
         if (!RenderUtil.isHovered(this.sortMenuRect[0], this.sortMenuRect[1], this.sortMenuRect[2],
               this.sortMenuRect[3], mouseX, mouseY)
            && !RenderUtil.isHovered(this.sortRect[0], this.sortRect[1], this.sortRect[2], this.sortRect[3],
               mouseX, mouseY)) {
            this.sortOpen = false;
         }
      }
      if (RenderUtil.isHovered(this.scrollbarRect[0], this.scrollbarRect[1], this.scrollbarRect[2],
            this.scrollbarRect[3], mouseX, mouseY) && this.maxScroll > 0.5F) {
         this.searchFocused = false;
         this.scrollbarDrag = true;
         if (mouseY >= this.scrollbarThumbY && mouseY <= this.scrollbarThumbY + this.scrollbarThumbH) {
            this.scrollbarGrab = (float)mouseY - this.scrollbarThumbY;
         } else {
            this.scrollbarGrab = this.scrollbarThumbH * 0.5F;
            this.setScrollFromThumb((float)mouseY - this.scrollbarGrab);
         }
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
         return true;
      }
      if (this.overClose(mouseX, mouseY)) {
         this.close();
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
         return true;
      }
      if (RenderUtil.isHovered(this.filterRect[0], this.filterRect[1], this.filterRect[2], this.filterRect[3],
            mouseX, mouseY)) {
         this.searchFocused = true;
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
         return true;
      }
      this.searchFocused = false;
      if (RenderUtil.isHovered(this.sortRect[0], this.sortRect[1], this.sortRect[2], this.sortRect[3],
            mouseX, mouseY)) {
         this.sortOpen = !this.sortOpen;
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
         return true;
      }
      if (RenderUtil.isHovered(this.backRect[0], this.backRect[1], this.backRect[2], this.backRect[3],
            mouseX, mouseY)) {
         this.close();
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
         return true;
      }
      for (int i = 0; i < this.tabRects.length; i++) {
         float[] r = this.tabRects[i];
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            if (this.tab != i) {
               this.tab = i;
               this.scroll = 0.0F;
               this.tabSwitch = 0.0F;
            }
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      for (int i = 0; i < this.cardRects.size() && i < this.cardModules.size(); i++) {
         float[] r = this.cardRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            Module module = this.cardModules.get(i);
            if (module != null) {
               module.toggle();
            }
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      boolean inMenu = RenderUtil.isHovered(this.panelX, this.panelY, this.panelW, this.panelH, mouseX, mouseY);
      if (!inMenu) {
         this.close();
      }
      return true;
   }

   public boolean keyTyped(char typedChar, int keyCode) {
      if (!this.open) {
         return false;
      }
      if (keyCode == 1) {
         if (this.sortOpen) {
            this.sortOpen = false;
         } else if (this.searchFocused && !this.search.isEmpty()) {
            this.search = "";
         } else if (this.searchFocused) {
            this.searchFocused = false;
         } else {
            this.close();
         }
         return true;
      }
      if (!this.searchFocused) {
         return false;
      }
      if (keyCode == 14) {
         if (!this.search.isEmpty()) {
            this.search = this.search.substring(0, this.search.length() - 1);
            this.tabSwitch = 0.0F;
         }
         return true;
      }
      if (keyCode == 28) {
         this.searchFocused = false;
         return true;
      }
      if (typedChar >= 32 && typedChar != 127 && this.search.length() < 24) {
         this.search = this.search + typedChar;
         this.tabSwitch = 0.0F;
      }
      return true;
   }

   public boolean mouseScrolled(int amount) {
      if (!this.open) {
         return false;
      }
      this.scrollTarget = Math.max(0.0F,
         Math.min(this.maxScroll, this.scrollTarget - (float)amount * 26.0F * this.u));
      return true;
   }

   /** Drags the scrollbar thumb while the primary button is held. Returns true when it consumed the move. */
   public boolean mouseDragged(int mouseX, int mouseY) {
      if (!this.open || !this.scrollbarDrag) {
         return false;
      }
      this.setScrollFromThumb((float)mouseY - this.scrollbarGrab);
      return true;
   }

   /** Ends any scrollbar drag on mouse-up. */
   public void mouseReleased() {
      this.scrollbarDrag = false;
   }

   /** Maps a thumb-top Y to the scroll offset it represents. */
   private void setScrollFromThumb(float thumbY) {
      float range = this.scrollbarTrackH - this.scrollbarThumbH;
      if (range <= 0.001F || this.maxScroll <= 0.0F) {
         this.scrollTarget = 0.0F;
         return;
      }
      float frac = UiAnimation.clamp01((thumbY - this.scrollbarTrackY) / range);
      this.scrollTarget = frac * this.maxScroll;
   }

   // ---------------------------------------------------------------------------------------------
   // Catalog helpers
   // ---------------------------------------------------------------------------------------------

   private boolean overClose(int mouseX, int mouseY) {
      float dx = mouseX - this.closeCx;
      float dy = mouseY - this.closeCy;
      float r = this.closeR * 1.9F;
      return dx * dx + dy * dy <= r * r;
   }

   private int countForTab(int tabIndex) {
      int prev = this.tab;
      this.tab = tabIndex;
      int n = this.filteredModules().size();
      this.tab = prev;
      return n;
   }

   private List<Module> filteredModules() {
      List<Module> out = new ArrayList<Module>();
      ModuleManager mm = ClientManagers.moduleManager;
      if (mm == null) {
         return out;
      }
      List<String> names = new ArrayList<String>();
      if (this.tab >= 3 && this.tab <= 6) {
         for (String s : CATALOG[this.tab - 1]) {
            names.add(s);
         }
      } else {
         for (int g = 2; g < CATALOG.length; g++) {
            for (String s : CATALOG[g]) {
               if (!names.contains(s)) {
                  names.add(s);
               }
            }
         }
      }
      if (this.sortChoice == 1) {
         java.util.Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
      } else if (this.sortChoice == 2) {
         java.util.Collections.sort(names, java.util.Collections.reverseOrder(String.CASE_INSENSITIVE_ORDER));
      }
      String q = this.search == null ? "" : this.search.trim().toLowerCase(java.util.Locale.ROOT);
      for (String name : names) {
         Module m = mm.getModuleByName(name);
         if (m == null) {
            continue;
         }
         if (this.tab == 1 && !favorites.contains(name)) {
            continue;
         }
         if (this.tab == 2 && !m.isToggled()) {
            continue;
         }
         if (!q.isEmpty() && !name.toLowerCase(java.util.Locale.ROOT).contains(q)) {
            continue;
         }
         out.add(m);
      }
      return out;
   }

   /**
    * The bespoke Tabler-style glyph for a module, picked so the artwork actually depicts what the module
    * does. These are the vendored {@code aug-*} SVGs authored for the Add-HUD catalog (same 24 grid, same
    * in-memory stroke thickening); unknown names fall back to a neutral Tabler glyph.
    */
   private static String iconFor(String name) {
      if (name == null) {
         return "adjustments-horizontal";
      }
      switch (name) {
         case "HUD": return "aug-hud";
         case "ArrayList": return "aug-arraylist";
         case "Coordinates": return "aug-coordinates";
         case "HealthDisplay": return "aug-health";
         case "ArmorStatus": return "aug-armor";
         case "PotionHUD": return "aug-potion";
         case "KeyStrokes": return "aug-keystrokes";
         case "TargetHud": return "aug-target";
         case "Scoreboard": return "aug-scoreboard";
         case "TabList": return "aug-tablist";
         case "Chat": return "aug-chat";
         case "MiniMap": return "aug-minimap";
         case "Hotbar": return "aug-hotbar";
         case "BlockAnimation": return "aug-blockanimation";
         case "BlockOverlay": return "aug-blockoverlay";
         case "LegacyAnimations": return "aug-legacy";
         case "SwingAnimation": return "aug-swing";
         case "MoreSwing": return "aug-moreswing";
         case "ItemPhysics": return "aug-itemphysics";
         case "CustomGlint": return "aug-customglint";
         case "CustomItemPos": return "aug-customitempos";
         case "Model": return "aug-model";
         case "ModelRenderer": return "aug-modelrenderer";
         case "ChinaHat": return "aug-chinahat";
         case "Cosmetics": return "aug-cosmetics";
         case "CustomCape": return "aug-customcape";
         case "CustomSkin": return "aug-customskin";
         case "NoArmorOverlay": return "aug-noarmoroverlay";
         case "Particle": return "aug-particle";
         case "MoveCircles": return "aug-movecircles";
         case "Line": return "aug-line";
         case "ArrowHitboxes": return "aug-arrowhitboxes";
         case "AttackEffects": return "aug-attackeffects";
         case "KillEffects": return "aug-killeffects";
         case "FullBright": return "aug-fullbright";
         default: return "adjustments-horizontal";
      }
   }

   private int fade(int argb, float factor) {
      return UiTheme.scaleAlpha(argb, UiAnimation.clamp01(factor));
   }

   private float textW(InterFontUtil face, String text, float size) {
      if (face == null || text == null) {
         return 0.0F;
      }
      float eff = Math.max(1.0F, face.getEffectiveSize());
      return face.getStringWidth(text) * (size / eff);
   }

   private float textH(InterFontUtil face, float size) {
      if (face == null) {
         return size * 0.72F;
      }
      float eff = Math.max(1.0F, face.getEffectiveSize());
      return face.getFontHeight() * (size / eff);
   }

   // ---------------------------------------------------------------------------------------------
   // Favorites persistence
   // ---------------------------------------------------------------------------------------------

   private static void ensureFavoritesLoaded() {
      if (favoritesLoaded) {
         return;
      }
      favoritesLoaded = true;
      try {
         JsonArray array = ClientFileUtil.readJsonArray(FAV_DIR, FAV_FILE, null);
         if (array != null) {
            for (JsonElement e : array) {
               if (e != null && !e.isJsonNull()) {
                  favorites.add(e.getAsString());
               }
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static void saveFavorites() {
      try {
         JsonArray array = new JsonArray();
         for (String s : favorites) {
            array.add(s);
         }
         ClientFileUtil.writeJsonArray(FAV_DIR, FAV_FILE, array);
      } catch (Throwable ignored) {
      }
   }
}
