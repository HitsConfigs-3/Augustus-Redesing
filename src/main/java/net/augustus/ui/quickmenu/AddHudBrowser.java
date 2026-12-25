package net.augustus.ui.quickmenu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.modules.Module;
import net.augustus.modules.ModuleManager;
import net.augustus.render.RenderUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.settings.SelectableOption;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.ui.icons.IconManager;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.popup.ColorPickerFloatingPopup;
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

   // Inline module settings view (right-click on a module without a HUD sheet). It lives inside this
   // same browser panel, reusing the sheet's section-card visual language instead of opening a sheet.
   private Module detailModule;
   private float detailAnim;
   private float detailScroll;
   private float detailScrollTarget;
   private float detailMaxScroll;
   private float detailViewTop;
   private float detailViewBottom;
   private int detailPointerX = -9999;
   private int detailPointerY = -9999;
   private String detailHoverId;
   private final List<String> detailSectionTitles = new ArrayList<String>();
   private final List<List<Setting>> detailSectionRows = new ArrayList<List<Setting>>();
   private final Set<String> detailCollapsed = new LinkedHashSet<String>();
   private final List<float[]> detailSectionRects = new ArrayList<float[]>();
   private final List<String> detailSectionKeys = new ArrayList<String>();
   private final List<float[]> detailToggleRects = new ArrayList<float[]>();
   private final List<BooleanValue> detailToggleValues = new ArrayList<BooleanValue>();
   private final List<float[]> detailSliderRects = new ArrayList<float[]>();
   private final List<DoubleValue> detailSliderValues = new ArrayList<DoubleValue>();
   private final List<double[]> detailSliderBounds = new ArrayList<double[]>();
   private final List<float[]> detailChipRects = new ArrayList<float[]>();
   private final List<DoubleValue> detailChipValues = new ArrayList<DoubleValue>();
   private final List<double[]> detailChipBounds = new ArrayList<double[]>();
   private final List<float[]> detailSegmentRects = new ArrayList<float[]>();
   private final List<StringValue> detailSegmentValues = new ArrayList<StringValue>();
   private final List<String[]> detailSegmentOptions = new ArrayList<String[]>();
   private final List<Integer> detailSegmentIndex = new ArrayList<Integer>();
   private final List<float[]> detailDropdownRects = new ArrayList<float[]>();
   private final List<Setting> detailDropdownValues = new ArrayList<Setting>();
   private final List<float[]> detailOptionRects = new ArrayList<float[]>();
   private final List<Setting> detailOptionValues = new ArrayList<Setting>();
   private final List<String[]> detailOptionOptionList = new ArrayList<String[]>();
   private final List<Integer> detailOptionIndex = new ArrayList<Integer>();
   private final List<float[]> detailColorRects = new ArrayList<float[]>();
   private final List<ColorSetting> detailColorValues = new ArrayList<ColorSetting>();
   private final List<float[]> detailKebabRects = new ArrayList<float[]>();
   private final List<Setting> detailKebabSettings = new ArrayList<Setting>();
   private DoubleValue detailActiveSlider;
   private float[] detailActiveTrack;
   private double detailActiveMin;
   private double detailActiveMax;
   private Setting detailDropdownOpen;
   private float detailDropdownX;
   private float detailDropdownY;
   private float detailDropdownW;
   private float detailDropdownH;
   private float detailDropdownViewH;
   private float detailDropdownMaxScroll;
   private float detailDropdownScroll;
   private float detailPopupPillX;
   private float detailPopupPillY;
   private float detailPopupPillW;
   private float detailPopupPillH;
   private ColorSetting detailColorOpen;
   private ColorPickerFloatingPopup detailColorPopup;
   private float detailCardRightX;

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
      this.closeDetail();
   }

   public void close() {
      this.open = false;
      this.searchFocused = false;
      this.sortOpen = false;
      this.scrollbarDrag = false;
      this.closeDetail();
   }

   /** Closes without the slide-out envelope, used when a right-click hands over to the settings sheet. */
   public void closeImmediate() {
      this.close();
      this.anim = 0.0F;
      this.lastHoverId = null;
   }

   public boolean isInModuleDetail() {
      return this.detailModule != null;
   }

   /** Shows a non-HUD module's settings as an inline view inside this browser panel. */
   public void openModuleSettings(Module module) {
      if (module == null) {
         return;
      }
      this.open = true;
      this.searchFocused = false;
      this.sortOpen = false;
      this.scrollbarDrag = false;
      this.detailModule = module;
      this.detailAnim = 0.0F;
      this.detailScroll = 0.0F;
      this.detailScrollTarget = 0.0F;
      this.detailMaxScroll = 0.0F;
      this.detailActiveSlider = null;
      this.detailActiveTrack = null;
      this.detailDropdownOpen = null;
      this.detailDropdownScroll = 0.0F;
      this.dismissDetailColor();
      this.detailCollapsed.clear();
      this.buildDetailSections(module);
   }

   private void closeDetail() {
      this.detailModule = null;
      this.detailAnim = 0.0F;
      this.detailScroll = 0.0F;
      this.detailScrollTarget = 0.0F;
      this.detailMaxScroll = 0.0F;
      this.detailActiveSlider = null;
      this.detailActiveTrack = null;
      this.detailDropdownOpen = null;
      this.dismissDetailColor();
   }

   private void dismissDetailColor() {
      this.detailColorOpen = null;
      this.detailColorPopup = null;
   }

   private static boolean detailDisplayable(Setting s) {
      if (s == null || !s.isVisible()) {
         return false;
      }
      return s instanceof DoubleValue || s instanceof BooleanValue || s instanceof StringValue
         || s instanceof ColorSetting || s instanceof MultiOptionSetting;
   }

   private static String detailSectionFor(Setting s) {
      String n = ((s.getDisplayName() == null ? "" : s.getDisplayName()) + " "
         + (s.getName() == null ? "" : s.getName())).toLowerCase(Locale.ROOT);
      if (n.contains("background") || n.contains("fondo") || n.contains("round")) return "Background";
      if (n.contains("blur") || n.contains("shadow") || n.contains("glow") || n.contains("sombra")) return "Effects";
      if (n.contains("color") || n.contains("colour")) return "Color";
      if (n.contains("anim") || n.contains("easing") || n.contains("transition")) return "Animation";
      if (n.contains("font") || n.contains("text") || n.contains("casing") || n.contains("case")
         || n.contains("letter") || n.contains("char") || n.contains("suffix") || n.contains("prefix")
         || n.contains("spacing") || n.contains("bold") || n.contains("italic")) return "Text";
      if (n.contains("side") || n.contains("sort") || n.contains("align") || n.contains("order")
         || n.contains("position") || n.contains("direction") || n.contains("offset")
         || n.contains("orient") || n.contains("margin") || n.contains("padding")) return "Layout";
      return "General";
   }

   private void buildDetailSections(Module module) {
      this.detailSectionTitles.clear();
      this.detailSectionRows.clear();
      Map<String, List<Setting>> buckets = new LinkedHashMap<String, List<Setting>>();
      for (Object o : module.getSettings()) {
         Setting s = (Setting)o;
         if (s instanceof SettingGroup) {
            List<Setting> kids = new ArrayList<Setting>();
            for (Object c : ((SettingGroup)s).getChildren()) {
               Setting cs = (Setting)c;
               if (detailDisplayable(cs)) {
                  kids.add(cs);
               }
            }
            if (!kids.isEmpty()) {
               String title = s.getFormattedDisplayName();
               List<Setting> list = buckets.get(title);
               if (list == null) {
                  list = new ArrayList<Setting>();
                  buckets.put(title, list);
               }
               list.addAll(kids);
            }
            continue;
         }
         if (!detailDisplayable(s)) {
            continue;
         }
         String key = detailSectionFor(s);
         List<Setting> list = buckets.get(key);
         if (list == null) {
            list = new ArrayList<Setting>();
            buckets.put(key, list);
         }
         list.add(s);
      }
      for (Map.Entry<String, List<Setting>> e : buckets.entrySet()) {
         this.detailSectionTitles.add(e.getKey());
         this.detailSectionRows.add(e.getValue());
      }
   }

   private static String detailSummarize(String desc) {
      if (desc == null) {
         return "";
      }
      String s = desc.replaceAll("\\s*\\([^()]*\\)", " ").replaceAll("\\s+", " ").trim();
      int end = -1;
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c == ';' || c == '!' || c == '?') {
            end = i;
            break;
         }
         if (c == '.') {
            boolean decimal = i > 0 && i + 1 < s.length() && Character.isDigit(s.charAt(i - 1))
               && Character.isDigit(s.charAt(i + 1));
            if (!decimal) {
               end = i;
               break;
            }
         }
      }
      return end > 0 ? s.substring(0, end).trim() : s;
   }

   public void tick() {
      // Snappy open/close so the rise reads as a quick reveal; closing is a touch quicker than opening.
      this.anim = UiAnimation.smooth(this.anim, this.open ? 1.0F : 0.0F, this.open ? 11.0F : 16.0F);
      this.tabSwitch = UiAnimation.smooth(this.tabSwitch, 1.0F, 10.0F);
      // Eased scrolling: the wheel nudges a target and the view glides toward it, so it feels fluid.
      this.scroll = UiAnimation.smooth(this.scroll, this.scrollTarget, 17.0F);
      this.detailAnim = UiAnimation.smooth(this.detailAnim, this.detailModule != null ? 1.0F : 0.0F, 14.0F);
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
      if (this.detailModule != null) {
         this.drawDetailTopBar(u, a, accent, bold, body, slide, mouseX, mouseY);
         this.drawDetailView(u, a, accent, bold, body, slide, mouseX, mouseY);
         this.drawDetailDropdownPopup(mouseX, mouseY);
         if (this.detailColorPopup != null) {
            this.detailColorPopup.draw(mouseX, mouseY);
         }
      } else {
         this.drawTopBar(u, a, accent, bold, body, slide, mouseX, mouseY);
         this.drawTabs(u, a, accent, bold, body, slide, mouseX, mouseY);
         this.drawGrid(u, a, accent, body, slide, mouseX, mouseY);
         this.drawSortMenu(u, a, accent, body, slide, mouseX, mouseY);
      }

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

      int topFill;
      int botFill;
      if (UiTheme.isSolidMode()) {
         topFill = UiTheme.lerpArgb(UiTheme.SOLID_BG_SURFACE, accent, 0.04F + 0.12F * ton + 0.06F * hv);
         botFill = topFill;
      } else {
         // Translucent body that keeps its depth: the accent rides the border, pill and corner dot.
         topFill = UiTheme.lerpArgb(0x700C0B14, accent, 0.04F + 0.08F * ton + 0.05F * hv);
         botFill = UiTheme.lerpArgb(0x5C08080E, accent, 0.03F + 0.04F * ton + 0.03F * hv);
      }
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
      float iconSize = Math.min(dw * 0.30F, this.viewMode == 1 ? dh * 0.62F : dh * 0.52F);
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

   // ---------------------------------------------------------------------------------------------
   // Inline module settings view (inside the Modules browser)
   // ---------------------------------------------------------------------------------------------

   private void drawDetailTopBar(float u, float a, int accent, InterFontUtil bold, InterFontUtil body,
         float slide, int mouseX, int mouseY) {
      float y = this.topBarY + slide;
      float cy = y + this.topBarH * 0.5F;
      boolean bHov = RenderUtil.isHovered(this.backRect[0], this.backRect[1] + slide, this.backRect[2],
         this.backRect[3], mouseX, mouseY);
      if (bHov) {
         this.hoverId = "detailback";
      }
      float bA = UiTheme.smoothState("ahb.detailback", bHov ? 1.0F : 0.0F);
      LucideIcon.ARROW_LEFT.drawCentered(this.backCx, cy, 13.0F * u,
         this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, bA), a), false);
      if (bold != null) {
         float ts = 16.0F * u;
         float tx = this.contentX + 32.0F * u;
         float maxW = Math.max(40.0F, this.contentX + this.contentW - tx - 22.0F * u);
         String title = this.detailModule != null ? this.detailModule.getGuiTitle() : "";
         bold.drawStringAtSize(this.fit(bold, title, ts, maxW), tx, cy - this.textH(bold, ts) * 0.5F, ts,
            this.fade(0xFFFFFFFF, a), false);
      }
   }

   private void drawDetailView(float u, float a, int accent, InterFontUtil bold, InterFontUtil body,
         float slide, int mouseX, int mouseY) {
      if (this.detailModule == null) {
         return;
      }
      float da = a * UiAnimation.easeOutCubic(UiAnimation.clamp01(this.detailAnim));
      this.detailPointerX = mouseX;
      this.detailPointerY = mouseY;
      // Visibility conditions can change when a toggle is flipped (e.g. reveal more settings).
      this.buildDetailSections(this.detailModule);
      this.detailHoverId = null;
      this.detailSectionRects.clear();
      this.detailSectionKeys.clear();
      this.detailToggleRects.clear();
      this.detailToggleValues.clear();
      this.detailSliderRects.clear();
      this.detailSliderValues.clear();
      this.detailSliderBounds.clear();
      this.detailChipRects.clear();
      this.detailChipValues.clear();
      this.detailChipBounds.clear();
      this.detailSegmentRects.clear();
      this.detailSegmentValues.clear();
      this.detailSegmentOptions.clear();
      this.detailSegmentIndex.clear();
      this.detailDropdownRects.clear();
      this.detailDropdownValues.clear();
      this.detailOptionRects.clear();
      this.detailOptionValues.clear();
      this.detailOptionOptionList.clear();
      this.detailOptionIndex.clear();
      this.detailColorRects.clear();
      this.detailColorValues.clear();
      this.detailKebabRects.clear();
      this.detailKebabSettings.clear();

      float padX = 15.0F * u;
      float cx = this.contentX;
      float cw = this.contentW;
      float top = this.topBarY + this.topBarH + 9.0F * u + slide;
      float bottom = this.panelY + this.panelH - 15.0F * u;
      float viewH = Math.max(1.0F, bottom - top);
      this.detailViewTop = top;
      this.detailViewBottom = bottom;

      float contentH = 0.0F;
      for (int i = 0; i < this.detailSectionTitles.size(); i++) {
         contentH += 26.0F * u;
         if (!this.detailCollapsed.contains(this.detailSectionTitles.get(i))) {
            contentH += 12.0F * u + this.detailRowsHeight(this.detailSectionRows.get(i), u);
         }
         contentH += 8.0F * u;
      }
      float maxScroll = Math.max(0.0F, contentH - viewH);
      this.detailMaxScroll = maxScroll;
      this.detailScrollTarget = Math.max(0.0F, Math.min(maxScroll, this.detailScrollTarget));
      this.detailScroll = Math.max(0.0F, Math.min(maxScroll, UiAnimation.smooth(this.detailScroll, this.detailScrollTarget, 17.0F)));

      Minecraft mc = Minecraft.getMinecraft();
      float sf = mc != null && this.guiH > 0.0F ? (float)mc.displayHeight / this.guiH : 1.0F;
      GlassRenderer.pushVerticalScissor(top * sf, bottom * sf);
      try {
         float cursor = top - this.detailScroll;
         for (int i = 0; i < this.detailSectionTitles.size(); i++) {
            String title = this.detailSectionTitles.get(i);
            boolean collapsed = this.detailCollapsed.contains(title);
            this.detailSectionRects.add(new float[] {cx, cursor, cw, 26.0F * u});
            this.detailSectionKeys.add(title);
            boolean secHov = RenderUtil.isHovered(cx, cursor, cw, 26.0F * u, mouseX, mouseY);
            float secCy = cursor + 13.0F * u;
            if (bold != null) {
               bold.drawStringAtSize(title, cx + 4.0F * u, secCy - this.textH(bold, 13.0F * u) * 0.5F,
                  13.0F * u, this.fade(UiTheme.lerpArgb(UiTheme.primaryTextColor(), 0xFFFFFFFF, 0.15F), da), false);
            }
            (collapsed ? LucideIcon.CHEVRON_RIGHT : LucideIcon.CHEVRON_DOWN).drawCentered(cx + cw - 10.0F * u,
               secCy, 13.0F * u, this.fade(UiTheme.mutedTextColor(), da), false);
            if (secHov) {
               this.detailHoverId = "dsec:" + i;
            }
            cursor += 26.0F * u;
            if (!collapsed) {
               List<Setting> rows = this.detailSectionRows.get(i);
               float cardH = 12.0F * u + this.detailRowsHeight(rows, u);
               this.drawDetailCard(cx, cursor, cw, cardH, u, da);
               float ry = cursor + 6.0F * u;
               for (int j = 0; j < rows.size(); j++) {
                  if (j > 0) {
                     GlassRenderer.drawSeparator(cx + 14.0F * u, ry, cx + cw - 14.0F * u, ry, 1.0F,
                        this.fade(UiTheme.GLASS_DIVIDER, da));
                  }
                  Setting s = rows.get(j);
                  float rowH = this.detailRowHeight(s, u);
                  this.drawDetailRow(s, cx, ry, cw, rowH, u, da, bold, body);
                  ry += rowH;
               }
               cursor += cardH;
            }
            cursor += 8.0F * u;
         }
      } finally {
         GlassRenderer.popScissor();
      }

      if (maxScroll > 0.5F) {
         float trackH = viewH - 8.0F * u;
         float thumbH = Math.max(18.0F * u, trackH * (viewH / Math.max(viewH, contentH)));
         float frac = maxScroll <= 0.0F ? 0.0F : UiAnimation.clamp01(this.detailScroll / maxScroll);
         float thumbY = top + 4.0F * u + frac * (trackH - thumbH);
         float barX = this.panelX + this.panelW - 8.0F * u;
         GlassRenderer.drawRoundedRect(barX, top + 4.0F * u, 3.0F * u, trackH, 1.5F * u,
            this.fade(0x1EFFFFFF, (0.55F) * da));
         GlassRenderer.drawRoundedRect(barX, thumbY, 3.0F * u, thumbH, 1.5F * u,
            this.fade(UiTheme.withAlpha(0xFFFFFFFF, 140), da));
      }
   }

   private float detailRowsHeight(List<Setting> rows, float u) {
      float h = 0.0F;
      if (rows != null) {
         for (int i = 0; i < rows.size(); i++) {
            h += this.detailRowHeight(rows.get(i), u);
         }
      }
      return h;
   }

   private float detailRowHeight(Setting s, float u) {
      return this.detailDesc(s).isEmpty() ? 34.0F * u : 44.0F * u;
   }

   private String detailDesc(Setting s) {
      return s == null ? "" : detailSummarize(s.getDescription());
   }

   private void drawDetailCard(float cx, float cy, float cw, float ch, float u, float a) {
      int accent = UiTheme.accentColor();
      float cr = Math.min(12.0F * u, UiTheme.cardRadius() * u);
      int neutral = UiTheme.glassNeutralRgb(Math.min(1.0F, UiTheme.glassDarkness() + 0.06F));
      int top = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFFFFFFFF, 0.04F), 148);
      int bot = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFF05050B, 0.28F), 176);
      GlassRenderer.drawRoundedGradientBox(cx, cy, cw, ch, cr,
         this.fade(top, a), this.fade(bot, a), this.fade(UiTheme.withAlpha(accent, 90), a), 1.0F, 0.0F);
   }

   private void drawDetailRow(Setting s, float x, float y, float w, float rowH, float u, float a,
         InterFontUtil bold, InterFontUtil body) {
      float padX = 12.0F * u;
      float titleSize = 10.0F * u;
      float descSize = 8.5F * u;
      String desc = this.detailDesc(s);
      boolean hasDesc = !desc.isEmpty();
      float cy = y + rowH * 0.5F;
      float controlRight = x + w - padX - 17.0F * u;
      float trackX = 0.0F;
      float trackW = 0.0F;
      float chipX = 0.0F;
      float chipW = 44.0F * u;
      float tx0 = x + padX;

      // Work out the control footprint first so the label can never collide with it.
      float textMaxW;
      if (s instanceof BooleanValue) {
         textMaxW = controlRight - 30.0F * u - 16.0F * u - tx0;
      } else if (s instanceof DoubleValue) {
         trackX = x + w * 0.50F;
         chipX = controlRight - chipW;
         trackW = Math.max(24.0F * u, chipX - 8.0F * u - trackX);
         textMaxW = trackX - 12.0F * u - tx0;
      } else if (s instanceof StringValue && ((StringValue)s).getOptions() != null
            && ((StringValue)s).getOptions().length > 0 && ((StringValue)s).getOptions().length <= 3) {
         String[] opts = ((StringValue)s).getOptions();
         float avail = Math.max(64.0F * u, controlRight - (x + w * 0.42F));
         float segW = this.detailSegmentWidth(opts, avail, u);
         textMaxW = controlRight - segW * (float)opts.length - 10.0F * u - tx0;
      } else {
         float pillW;
         if (s instanceof MultiOptionSetting) {
            pillW = 106.0F * u;
         } else if (s instanceof ColorSetting) {
            pillW = Math.max(86.0F * u, 52.0F * u + (body != null ? this.textW(body, "#000000", 10.0F * u) : 40.0F * u));
         } else {
            String sel = ((StringValue)s).getSelectedValue();
            float tw = body != null ? this.textW(body, sel == null ? "" : sel, 10.0F * u) : 40.0F * u;
            pillW = Math.max(74.0F * u, Math.min(190.0F * u, tw + 36.0F * u));
         }
         textMaxW = controlRight - pillW - 10.0F * u - tx0;
      }
      textMaxW = Math.max(40.0F * u, textMaxW);

      if (bold != null) {
         float ly = hasDesc ? y + 8.0F * u : cy - this.textH(bold, titleSize) * 0.5F;
         bold.drawStringAtSize(this.fit(bold, s.getFormattedDisplayName(), titleSize, textMaxW), tx0, ly, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      if (hasDesc && body != null) {
         float dy = y + 8.0F * u + this.textH(bold, titleSize) + 2.0F * u;
         body.drawStringAtSize(this.fit(body, desc, descSize, textMaxW), tx0, dy, descSize,
            this.fade(UiTheme.mutedTextColor(), a), false);
      }

      float hoverRow = RenderUtil.isHovered(x, y, w, rowH, this.detailPointerX, this.detailPointerY) ? 1.0F : 0.0F;
      if (s instanceof BooleanValue) {
         this.drawDetailSwitch((BooleanValue)s, controlRight - 30.0F * u, cy - 8.0F * u, 30.0F * u, 16.0F * u, u, a);
      } else if (s instanceof DoubleValue) {
         this.drawDetailSlider((DoubleValue)s, trackX, chipX, chipW, cy, trackW, u, a);
      } else if (s instanceof StringValue) {
         StringValue sv = (StringValue)s;
         String[] opts = sv.getOptions();
         if (opts != null && opts.length > 0 && opts.length <= 3) {
            this.drawDetailSegmented(sv, controlRight, cy, u, a);
         } else {
            this.drawDetailDropdownControl(sv, sv.getSelectedValue(), controlRight, cy, u, a);
         }
      } else if (s instanceof MultiOptionSetting) {
         int selected = 0;
         for (SelectableOption option : this.detailVisibleChoices((MultiOptionSetting)s)) {
            if (option.isSelected()) {
               selected++;
            }
         }
         this.drawDetailDropdownControl(s, selected + " selected", controlRight, cy, u, a);
      } else if (s instanceof ColorSetting) {
         this.drawDetailColorControl((ColorSetting)s, controlRight, cy, u, a, body);
      }
      this.drawDetailKebab(x, y, w, u, a, s, cy);
      if (hoverRow > 0.0F) {
         this.detailHoverId = "drow:" + s.getName();
      }
   }

   private float detailSegmentWidth(String[] opts, float avail, float u) {
      InterFontUtil face = FontManager.interMedium != null ? FontManager.interMedium : FontManager.body();
      float contentPer = 46.0F * u;
      if (opts != null) {
         for (String o : opts) {
            if (face != null && o != null) {
               contentPer = Math.max(contentPer, this.textW(face, o, 9.0F * u) + 22.0F * u);
            }
         }
      }
      return Math.max(36.0F * u, Math.min(contentPer, avail / (float)Math.max(1, opts == null ? 1 : opts.length)));
   }

   private void drawDetailSwitch(BooleanValue value, float x, float y, float w, float h, float u, float a) {
      int accent = UiTheme.accentColor();
      boolean hov = RenderUtil.isHovered(x - 5.0F * u, y - 5.0F * u, w + 10.0F * u, h + 10.0F * u,
         this.detailPointerX, this.detailPointerY);
      float anim = UiTheme.smoothState("ahb.dtog." + value.getName(), value.getValue() ? 1.0F : 0.0F);
      float hover = UiTheme.smoothState("ahb.dtogh." + value.getName(), hov ? 1.0F : 0.0F);
      int offTop = UiTheme.lerpArgb(0xFF6E7789, 0xFF828C9E, hover);
      int offBot = UiTheme.lerpArgb(0xFF555D6D, 0xFF6A7486, hover);
      int onTop = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.18F);
      int onBot = UiTheme.lerpArgb(accent, 0xFF07050E, 0.30F);
      int trackTop = UiTheme.lerpArgb(offTop, onTop, anim);
      int trackBot = UiTheme.lerpArgb(offBot, onBot, anim);
      int trackBorder = UiTheme.lerpArgb(UiTheme.GLASS_BORDER_STRONG,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), anim);
      GlassRenderer.drawRoundedGradientBox(x, y, w, h, h * 0.5F,
         this.fade(trackTop, a), this.fade(trackBot, a), this.fade(trackBorder, a), 1.0F, 0.06F);
      float knobD = h - 4.0F * u;
      float knobR = knobD * 0.5F;
      float minX = x + 2.0F * u + knobR;
      float maxX = x + w - 2.0F * u - knobR;
      float knobX = minX + (maxX - minX) * anim;
      GlassRenderer.drawCircle(knobX, y + h * 0.5F, knobR, this.fade(0xFFFFFFFF, a));
      this.detailToggleRects.add(new float[] {x - 6.0F * u, y - 6.0F * u, w + 12.0F * u, h + 12.0F * u});
      this.detailToggleValues.add(value);
      if (hov) {
         this.detailHoverId = "dtog:" + value.getName();
      }
   }

   private void drawDetailSlider(DoubleValue value, float trackX, float chipX, float chipW, float cy,
         float trackW, float u, float a) {
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      float barH = 5.0F * u;
      float barY = cy - barH * 0.5F;
      float chipH = 16.0F * u;
      float chipY = cy - chipH * 0.5F;
      boolean trackHov = RenderUtil.isHovered(trackX - 5.0F * u, cy - 9.0F * u, trackW + 10.0F * u, 18.0F * u,
         this.detailPointerX, this.detailPointerY);
      boolean dragging = this.detailActiveSlider == value;
      float hh = UiTheme.smoothState("ahb.dsl." + value.getName(), (trackHov || dragging) ? 1.0F : 0.0F);
      double min = value.getMinValue();
      double max = value.getMaxValue();
      double val = value.getValue();
      float frac = UiAnimation.clamp01((float)((val - min) / (max - min == 0.0 ? 1.0 : max - min)));

      int railTop = UiTheme.glassRecessedFillArgb(hh, 0.0F, accent);
      int railAlpha = railTop >>> 24;
      GlassRenderer.drawRoundedGradientBox(trackX, barY, trackW, barH, barH * 0.5F,
         this.fade(railTop, a),
         this.fade(UiTheme.withAlpha(UiTheme.lerpArgb(railTop, UiTheme.glassRecessedDepthRgb(), 0.24F), railAlpha), a),
         this.fade(UiTheme.scaleAlpha(UiTheme.glassBorderFocusedOrHover(hh * 0.65F, accent), 0.42F), a), 1.0F,
         0.04F + hh * 0.05F);
      float fillW = Math.max(barH, trackW * frac);
      if (frac > 0.004F) {
         GlassRenderer.drawRoundedGradientBox(trackX, barY, fillW, barH, barH * 0.5F,
            this.fade(UiTheme.withAlpha(UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.12F), 214), a),
            this.fade(UiTheme.withAlpha(UiTheme.accentSoftGlow(), 226), a), 0, 0.0F, 0.0F);
      }
      float knobX = trackX + frac * trackW;
      float knobR = 5.0F * u;
      GlassRenderer.drawCircle(knobX, barY + barH * 0.5F, knobR, this.fade(0xFFFFFFFF, a));

      boolean chipHov = RenderUtil.isHovered(chipX, chipY, chipW, chipH, this.detailPointerX, this.detailPointerY);
      float chipHovT = UiTheme.smoothState("ahb.dchip." + value.getName(), chipHov ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(chipX, chipY, chipW, chipH, Math.min(chipH * 0.5F, UiTheme.controlRadius() * u),
         chipHovT, 0.0F, this.detailPointerX, this.detailPointerY, this.fade(accent, a),
         UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      if (body != null) {
         String s = Integer.toString((int)Math.round(val));
         float fs = 9.5F * u;
         float tw = this.textW(body, s, fs);
         body.drawStringAtSize(s, chipX + (chipW - tw) * 0.5F, chipY + (chipH - this.textH(body, fs)) * 0.5F, fs,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      this.detailSliderRects.add(new float[] {trackX, barY, trackW, barH});
      this.detailSliderValues.add(value);
      this.detailSliderBounds.add(new double[] {min, max});
      this.detailChipRects.add(new float[] {chipX, chipY, chipW, chipH});
      this.detailChipValues.add(value);
      this.detailChipBounds.add(new double[] {min, max});
      if (trackHov || dragging) {
         this.detailHoverId = "dsl:" + value.getName();
      }
   }

   private void drawDetailSegmented(StringValue value, float controlRight, float cy, float u, float a) {
      InterFontUtil face = FontManager.interMedium != null ? FontManager.interMedium : FontManager.body();
      int accent = UiTheme.accentColor();
      String[] opts = value.getOptions();
      if (opts == null || opts.length == 0) {
         return;
      }
      float avail = Math.max(64.0F * u, controlRight - (this.contentX + this.contentW * 0.42F));
      float segW = this.detailSegmentWidth(opts, avail, u);
      float total = segW * (float)opts.length;
      float pillH = 22.0F * u;
      float radius = Math.min(6.0F * u, pillH * 0.5F);
      float sx = controlRight - total;
      float py = cy - pillH * 0.5F;
      float trayHov = UiTheme.smoothState("ahb.dsegt." + value.getName(),
         RenderUtil.isHovered(sx, py, total, pillH, this.detailPointerX, this.detailPointerY) ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(sx, py, total, pillH, radius, trayHov, 0.0F, this.detailPointerX,
         this.detailPointerY, this.fade(accent, a), UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      String sel = value.getSelectedValue();
      float px = sx;
      for (int i = 0; i < opts.length; i++) {
         boolean selected = opts[i] != null && opts[i].equals(sel);
         boolean hov = RenderUtil.isHovered(px, py, segW, pillH, this.detailPointerX, this.detailPointerY);
         float selT = UiTheme.smoothState("ahb.dsegf." + value.getName() + "." + i, selected ? 1.0F : 0.0F);
         float hovT = UiTheme.smoothState("ahb.dsegh." + value.getName() + "." + i, hov ? 1.0F : 0.0F);
         float inset = 3.0F * u;
         float fx = px + (i == 0 ? inset : 1.0F);
         float fw = segW - (i == 0 ? inset : 1.0F) - (i == opts.length - 1 ? inset : 0.0F);
         float rr = Math.max(2.0F, radius - inset);
         float tl = i == 0 ? rr : 0.0F;
         float bl = i == 0 ? rr : 0.0F;
         float tr = i == opts.length - 1 ? rr : 0.0F;
         float br = i == opts.length - 1 ? rr : 0.0F;
         if (selT > 0.01F) {
            GlassRenderer.drawRoundedGradientBox(fx, py + inset, fw, pillH - inset * 2.0F, tl, tr, br, bl,
               this.fade(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.16F), (0.86F + 0.10F * hovT) * selT * a),
               this.fade(UiTheme.lerpArgb(accent, 0xFF090612, 0.30F), 0.90F * selT * a),
               this.fade(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), 0.55F * selT * a), 1.0F, 0.10F);
         } else if (hovT > 0.01F) {
            GlassRenderer.drawRoundedRect(px, py + 1.0F, segW, pillH - 2.0F, 0.0F,
               this.fade(0xFFFFFFFF, 0.06F * hovT * a));
         }
         if (face != null) {
            String label = opts[i] == null ? "" : opts[i];
            float fs = 9.0F * u;
            float tw = this.textW(face, label, fs);
            face.drawStringAtSize(label, px + (segW - tw) * 0.5F, py + (pillH - this.textH(face, fs)) * 0.5F, fs,
               this.fade(selected ? 0xFFFFFFFF : UiTheme.secondaryTextColor(), a), false);
         }
         this.detailSegmentRects.add(new float[] {px, py, segW, pillH});
         this.detailSegmentValues.add(value);
         this.detailSegmentOptions.add(opts);
         this.detailSegmentIndex.add(i);
         if (hov) {
            this.detailHoverId = "dseg:" + value.getName() + ":" + i;
         }
         px += segW;
      }
   }

   private void drawDetailDropdownControl(Setting value, String label, float controlRight, float cy,
         float u, float a) {
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      String sel = label == null ? "" : label;
      float fs = 10.0F * u;
      float tw = body != null ? this.textW(body, sel, fs) : 40.0F * u;
      float pillH = 22.0F * u;
      float pillW = value instanceof MultiOptionSetting ? 106.0F * u
         : Math.max(74.0F * u, Math.min(190.0F * u, tw + 36.0F * u));
      float pillX = controlRight - pillW;
      float pillY = cy - pillH * 0.5F;
      boolean open = this.detailDropdownOpen == value;
      boolean hov = RenderUtil.isHovered(pillX, pillY, pillW, pillH, this.detailPointerX, this.detailPointerY);
      float hh = UiTheme.smoothState("ahb.ddrop." + value.getName(), (hov || open) ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(pillX, pillY, pillW, pillH, Math.min(5.0F * u, UiTheme.controlRadius() * u),
         hh, open ? 1.0F : 0.0F, this.detailPointerX, this.detailPointerY, this.fade(accent, a),
         open ? UiTheme.THICK_BORDER_THICKNESS : UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      if (body != null) {
         body.drawStringAtSize(this.fit(body, sel, fs, pillW - 28.0F * u), pillX + 10.0F * u,
            pillY + (pillH - this.textH(body, fs)) * 0.5F, fs, this.fade(UiTheme.primaryTextColor(), a), false);
      }
      LucideIcon.CHEVRON_DOWN.drawCentered(pillX + pillW - 10.0F * u, cy, 11.0F * u,
         this.fade(UiTheme.secondaryTextColor(), a), false);
      this.detailDropdownRects.add(new float[] {pillX, pillY, pillW, pillH});
      this.detailDropdownValues.add(value);
      if (hov) {
         this.detailHoverId = "ddrop:" + value.getName();
      }
   }

   private void drawDetailColorControl(ColorSetting value, float controlRight, float cy, float u, float a,
         InterFontUtil body) {
      int accent = UiTheme.accentColor();
      int live = value.getColorInt((byte)0);
      Color c = value.isClientColorEnabled() ? new Color(live, true) : value.getPrimaryColor();
      if (c == null) {
         c = new Color(live, true);
      }
      int argb = c.getRGB();
      String hex = String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
      float fs = 10.0F * u;
      float tw = body != null ? this.textW(body, hex, fs) : 50.0F * u;
      float pillH = 22.0F * u;
      float pillW = Math.max(86.0F * u, tw + 50.0F * u);
      float pillX = controlRight - pillW;
      float pillY = cy - pillH * 0.5F;
      boolean open = this.detailColorOpen == value;
      boolean hov = RenderUtil.isHovered(pillX, pillY, pillW, pillH, this.detailPointerX, this.detailPointerY);
      float hh = UiTheme.smoothState("ahb.dcol." + value.getName(), (hov || open) ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(pillX, pillY, pillW, pillH, Math.min(5.0F * u, UiTheme.controlRadius() * u),
         hh, open ? 1.0F : 0.0F, this.detailPointerX, this.detailPointerY, this.fade(accent, a),
         open ? UiTheme.THICK_BORDER_THICKNESS : UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      GlassRenderer.drawRoundedBox(pillX + 5.0F * u, pillY + 4.0F * u, 18.0F * u, 14.0F * u, 4.5F * u,
         this.fade(argb, a), this.fade(0xEEFFFFFF, a), 1.3F);
      if (body != null) {
         body.drawStringAtSize(hex, pillX + 28.0F * u, pillY + (pillH - this.textH(body, fs)) * 0.5F, fs,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      LucideIcon.PIPETTE.drawCentered(pillX + pillW - 11.0F * u, cy, 12.0F * u,
         this.fade(hov || open ? UiTheme.accentSoftGlow() : UiTheme.secondaryTextColor(), a), false);
      this.detailColorRects.add(new float[] {pillX, pillY, pillW, pillH});
      this.detailColorValues.add(value);
      if (hov) {
         this.detailHoverId = "dcol:" + value.getName();
      }
   }

   private void drawDetailKebab(float x, float y, float w, float u, float a, Setting s, float cy) {
      float kx = x + w - 11.0F * u;
      boolean hov = RenderUtil.isHovered(kx - 7.0F * u, cy - 9.0F * u, 14.0F * u, 18.0F * u,
         this.detailPointerX, this.detailPointerY);
      float hh = UiTheme.smoothState("ahb.dkebab." + s.getName(), hov ? 1.0F : 0.0F);
      float dr = 0.85F * u;
      for (int i = -1; i <= 1; i++) {
         GlassRenderer.drawCircle(kx, cy + (float)i * 3.2F * u, dr,
            this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, 0.4F * hh), a));
      }
      this.detailKebabRects.add(new float[] {kx - 5.5F * u, cy - 8.0F * u, 11.0F * u, 16.0F * u});
      this.detailKebabSettings.add(s);
      if (hov) {
         this.detailHoverId = "dkebab:" + s.getName();
      }
   }

   private List<SelectableOption> detailVisibleChoices(MultiOptionSetting setting) {
      List<SelectableOption> choices = new ArrayList<SelectableOption>();
      for (SelectableOption option : setting.getOptions()) {
         if (option != null && option.isVisible() && option.getName() != null && !option.getName().isEmpty()) {
            choices.add(option);
         }
      }
      return choices;
   }

   private void drawDetailDropdownPopup(int mouseX, int mouseY) {
      if (this.detailDropdownOpen == null) {
         return;
      }
      float u = this.u;
      float pillX = 0.0F;
      float pillY = 0.0F;
      float pillW = 0.0F;
      float pillH = 0.0F;
      for (int i = 0; i < this.detailDropdownRects.size(); i++) {
         if (this.detailDropdownValues.get(i) == this.detailDropdownOpen) {
            float[] r = this.detailDropdownRects.get(i);
            pillX = r[0];
            pillY = r[1];
            pillW = r[2];
            pillH = r[3];
            break;
         }
      }
      if (pillW == 0.0F) {
         this.detailDropdownOpen = null;
         return;
      }
      this.detailPopupPillX = pillX;
      this.detailPopupPillY = pillY;
      this.detailPopupPillW = pillW;
      this.detailPopupPillH = pillH;
      List<SelectableOption> multi = this.detailDropdownOpen instanceof MultiOptionSetting
         ? this.detailVisibleChoices((MultiOptionSetting)this.detailDropdownOpen) : null;
      String[] opts = multi == null
         ? (this.detailDropdownOpen instanceof StringValue ? ((StringValue)this.detailDropdownOpen).getOptions() : new String[0])
         : new String[multi.size()];
      if (multi != null) {
         for (int i = 0; i < multi.size(); i++) {
            opts[i] = multi.get(i).getName();
         }
      }
      if (opts == null || opts.length == 0) {
         this.detailDropdownOpen = null;
         return;
      }
      InterFontUtil body = FontManager.body();
      float rowH = 26.0F * u;
      float padV = 6.0F * u;
      int visible = Math.min(opts.length, 5);
      float viewH = (float)visible * rowH;
      float ph = viewH + padV * 2.0F;
      float maxOptW = 0.0F;
      for (int i = 0; i < opts.length; i++) {
         if (body != null && opts[i] != null) {
            maxOptW = Math.max(maxOptW, this.textW(body, opts[i], 10.0F * u));
         }
      }
      float pw = Math.min(Math.max(pillW, maxOptW + 42.0F * u), 220.0F * u);
      float px = Math.max(8.0F, Math.min((float)this.guiW - pw - 8.0F, pillX));
      float below = pillY + pillH + 3.0F * u;
      float above = pillY - 3.0F * u - ph;
      float py;
      if (below + ph <= (float)this.guiH - 8.0F) {
         py = below;
      } else if (above >= 8.0F) {
         py = above;
      } else {
         py = Math.max(8.0F, Math.min((float)this.guiH - ph - 8.0F, below));
      }
      this.detailDropdownX = px;
      this.detailDropdownY = py;
      this.detailDropdownW = pw;
      this.detailDropdownH = ph;
      this.detailDropdownViewH = viewH;
      this.detailDropdownMaxScroll = Math.max(0.0F, (float)opts.length * rowH - viewH);
      this.detailDropdownScroll = Math.max(0.0F, Math.min(this.detailDropdownMaxScroll, this.detailDropdownScroll));

      float cr = 6.0F * u;
      int neutral = UiTheme.glassNeutralRgb(Math.min(1.0F, UiTheme.glassDarkness() + 0.06F));
      int top = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFFFFFFFF, 0.04F), 220);
      int bot = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFF05050B, 0.28F), 236);
      GlassRenderer.drawRoundedGradientBox(px, py, pw, ph, cr, top, bot,
         UiTheme.withAlpha(UiTheme.accentColor(), 110), 1.0F, 0.0F);

      String sel = multi == null ? ((StringValue)this.detailDropdownOpen).getSelectedValue() : null;
      float fs = 10.0F * u;
      float contentTop = py + padV;
      float contentBottom = contentTop + viewH;
      Minecraft mc = Minecraft.getMinecraft();
      float sf = mc != null && this.guiH > 0.0F ? (float)mc.displayHeight / this.guiH : 1.0F;
      GlassRenderer.pushVerticalScissor(contentTop * sf, contentBottom * sf);
      try {
         for (int i = 0; i < opts.length; i++) {
            float ry = contentTop - this.detailDropdownScroll + (float)i * rowH;
            if (ry + rowH < contentTop - 1.0F || ry > contentBottom + 1.0F) {
               continue;
            }
            boolean overRow = mouseX >= px && mouseX < px + pw && mouseY >= contentTop && mouseY < contentBottom;
            boolean hovered = overRow && RenderUtil.isHovered(px, ry, pw, rowH, mouseX, mouseY);
            if (hovered) {
               GlassRenderer.drawRoundedRect(px + 3.0F * u, ry, pw - 6.0F * u, rowH, 5.0F * u, 0x14FFFFFF);
            }
            boolean selected = multi != null ? multi.get(i).isSelected()
               : (opts[i] != null && opts[i].equals(sel));
            if (body != null) {
               body.drawStringAtSize(opts[i] == null ? "" : opts[i], px + 12.0F * u,
                  ry + (rowH - this.textH(body, fs)) * 0.5F, fs,
                  selected ? UiTheme.accentSoftGlow() : UiTheme.primaryTextColor(), false);
            }
            if (selected) {
               LucideIcon.CHECK.drawCentered(px + pw - 22.0F * u, ry + rowH * 0.5F, 11.0F * u,
                  UiTheme.accentSoftGlow(), false);
            }
            float clipTop = Math.max(ry, contentTop);
            float clipBot = Math.min(ry + rowH, contentBottom);
            this.detailOptionRects.add(new float[] {px, clipTop, pw, clipBot - clipTop, ry, rowH});
            this.detailOptionValues.add(this.detailDropdownOpen);
            this.detailOptionOptionList.add(opts);
            this.detailOptionIndex.add(i);
         }
      } finally {
         GlassRenderer.popScissor();
      }
      if (this.detailDropdownMaxScroll > 0.5F) {
         float trackY = contentTop + 2.0F * u;
         float trackH = viewH - 4.0F * u;
         float thumbH = Math.max(14.0F * u, trackH * (viewH / (viewH + this.detailDropdownMaxScroll)));
         float frac = UiAnimation.clamp01(this.detailDropdownScroll / this.detailDropdownMaxScroll);
         float thumbY = trackY + frac * (trackH - thumbH);
         GlassRenderer.drawRoundedRect(px + pw - 5.0F * u, thumbY, 2.5F * u, thumbH, 1.25F * u, 0x99FFFFFF);
      }
   }

   private void applyDetailSlider(int mouseX) {
      if (this.detailActiveSlider == null || this.detailActiveTrack == null) {
         return;
      }
      float frac = UiAnimation.clamp01((mouseX - this.detailActiveTrack[0]) / Math.max(1.0F, this.detailActiveTrack[2]));
      this.detailActiveSlider.setValue(this.detailActiveMin + frac * (this.detailActiveMax - this.detailActiveMin));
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

   private boolean handleDetailMouseClicked(int mouseX, int mouseY, int button) {
      this.detailPointerX = mouseX;
      this.detailPointerY = mouseY;
      if (button == 0 && RenderUtil.isHovered(this.backRect[0], this.backRect[1], this.backRect[2],
            this.backRect[3], mouseX, mouseY)) {
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
         this.closeDetail();
         return true;
      }
      if (this.overClose(mouseX, mouseY)) {
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
         this.close();
         return true;
      }
      if (button != 0) {
         return true;
      }
      if (this.detailColorPopup != null) {
         if (this.detailColorPopup.contains(mouseX, mouseY)) {
            this.detailColorPopup.mouseClicked(mouseX, mouseY, 0);
            return true;
         }
         this.dismissDetailColor();
      }
      if (this.detailDropdownOpen != null) {
         for (int i = 0; i < this.detailOptionRects.size(); i++) {
            float[] r = this.detailOptionRects.get(i);
            if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
               Setting setting = this.detailOptionValues.get(i);
               String[] opts = this.detailOptionOptionList.get(i);
               int idx = this.detailOptionIndex.get(i);
               if (opts != null && idx >= 0 && idx < opts.length) {
                  if (setting instanceof MultiOptionSetting) {
                     for (SelectableOption option : this.detailVisibleChoices((MultiOptionSetting)setting)) {
                        if (opts[idx].equals(option.getName())) {
                           option.setSelected(!option.isSelected());
                           setting.notifyValueChanged();
                           setting.notifyUserChanged();
                           break;
                        }
                     }
                     ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
                     return true;
                  }
                  ((StringValue)setting).setSelectedValue(opts[idx]);
               }
               this.detailDropdownOpen = null;
               ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
               return true;
            }
         }
         if (RenderUtil.isHovered(this.detailDropdownX, this.detailDropdownY, this.detailDropdownW,
               this.detailDropdownH, mouseX, mouseY)) {
            return true;
         }
         boolean overPill = RenderUtil.isHovered(this.detailPopupPillX, this.detailPopupPillY,
            this.detailPopupPillW, this.detailPopupPillH, mouseX, mouseY);
         if (!overPill) {
            this.detailDropdownOpen = null;
            return true;
         }
         // Clicking the trigger again falls through so the trigger loop toggles the popup closed.
      }
      if (mouseY < this.detailViewTop || mouseY > this.detailViewBottom) {
         if (!RenderUtil.isHovered(this.panelX, this.panelY, this.panelW, this.panelH, mouseX, mouseY)) {
            this.close();
         }
         return true;
      }
      for (int i = 0; i < this.detailSectionRects.size(); i++) {
         float[] r = this.detailSectionRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            String key = this.detailSectionKeys.get(i);
            if (!this.detailCollapsed.remove(key)) {
               this.detailCollapsed.add(key);
            }
            this.detailScrollTarget = Math.max(0.0F, this.detailScrollTarget);
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      for (int i = 0; i < this.detailKebabRects.size(); i++) {
         float[] r = this.detailKebabRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.detailKebabSettings.get(i).resetToDefault();
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      for (int i = 0; i < this.detailColorRects.size(); i++) {
         float[] r = this.detailColorRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            ColorSetting cs = this.detailColorValues.get(i);
            this.detailDropdownOpen = null;
            if (this.detailColorOpen == cs && this.detailColorPopup != null) {
               this.dismissDetailColor();
            } else {
               this.detailColorOpen = cs;
               this.detailColorPopup = new ColorPickerFloatingPopup(null, cs, 0.6F);
               this.detailColorPopup.updateAnchor(r[0], r[1] + r[3], (int)this.guiW, (int)this.guiH);
            }
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      for (int i = 0; i < this.detailDropdownRects.size(); i++) {
         float[] r = this.detailDropdownRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            Setting setting = this.detailDropdownValues.get(i);
            this.detailDropdownOpen = this.detailDropdownOpen == setting ? null : setting;
            this.detailDropdownScroll = 0.0F;
            this.dismissDetailColor();
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      for (int i = 0; i < this.detailSegmentRects.size(); i++) {
         float[] r = this.detailSegmentRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            StringValue sv = this.detailSegmentValues.get(i);
            String[] opts = this.detailSegmentOptions.get(i);
            int idx = this.detailSegmentIndex.get(i);
            if (opts != null && idx >= 0 && idx < opts.length) {
               sv.setSelectedValue(opts[idx]);
            }
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      for (int i = 0; i < this.detailToggleRects.size(); i++) {
         float[] r = this.detailToggleRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            BooleanValue v = this.detailToggleValues.get(i);
            v.setValue(!v.getValue());
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      for (int i = 0; i < this.detailSliderRects.size(); i++) {
         float[] r = this.detailSliderRects.get(i);
         if (RenderUtil.isHovered(r[0] - 6.0F, r[1] - 10.0F, r[2] + 12.0F, r[3] + 20.0F, mouseX, mouseY)) {
            this.detailActiveSlider = this.detailSliderValues.get(i);
            this.detailActiveTrack = r;
            this.detailActiveMin = this.detailSliderBounds.get(i)[0];
            this.detailActiveMax = this.detailSliderBounds.get(i)[1];
            this.applyDetailSlider(mouseX);
            ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
            return true;
         }
      }
      if (!RenderUtil.isHovered(this.panelX, this.panelY, this.panelW, this.panelH, mouseX, mouseY)) {
         this.close();
      }
      return true;
   }

   public boolean mouseClicked(int mouseX, int mouseY, int button) {
      if (!this.open) {
         return false;
      }
      if (this.detailModule != null) {
         return this.handleDetailMouseClicked(mouseX, mouseY, button);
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
      if (this.detailModule != null) {
         if (keyCode == 1) {
            if (this.detailColorPopup != null) {
               this.dismissDetailColor();
            } else if (this.detailDropdownOpen != null) {
               this.detailDropdownOpen = null;
            } else {
               this.closeDetail();
            }
         }
         return true;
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
      if (this.detailModule != null) {
         if (this.detailDropdownOpen != null && this.detailDropdownMaxScroll > 0.5F
               && RenderUtil.isHovered(this.detailDropdownX, this.detailDropdownY, this.detailDropdownW,
                  this.detailDropdownH, this.detailPointerX, this.detailPointerY)) {
            this.detailDropdownScroll -= (float)amount * 26.0F * this.u;
            this.detailDropdownScroll = Math.max(0.0F,
               Math.min(this.detailDropdownMaxScroll, this.detailDropdownScroll));
            return true;
         }
         this.detailScrollTarget = Math.max(0.0F,
            Math.min(this.detailMaxScroll, this.detailScrollTarget - (float)amount * 28.0F * this.u));
         return true;
      }
      this.scrollTarget = Math.max(0.0F,
         Math.min(this.maxScroll, this.scrollTarget - (float)amount * 26.0F * this.u));
      return true;
   }

   /** Drags the scrollbar thumb while the primary button is held. Returns true when it consumed the move. */
   public boolean mouseDragged(int mouseX, int mouseY) {
      if (!this.open) {
         return false;
      }
      if (this.detailModule != null) {
         if (this.detailActiveSlider != null) {
            this.detailPointerX = mouseX;
            this.applyDetailSlider(mouseX);
            return true;
         }
         if (this.detailColorPopup != null) {
            this.detailColorPopup.mouseClickMove(mouseX, mouseY, 0, 0L);
         }
         return false;
      }
      if (!this.scrollbarDrag) {
         return false;
      }
      this.setScrollFromThumb((float)mouseY - this.scrollbarGrab);
      return true;
   }

   /** Ends any scrollbar drag on mouse-up. */
   public void mouseReleased() {
      this.scrollbarDrag = false;
      this.detailActiveSlider = null;
      this.detailActiveTrack = null;
      if (this.detailColorPopup != null) {
         this.detailColorPopup.mouseReleased(0, 0, 0);
      }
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

   /** Shortens text with an ellipsis so it never exceeds {@code maxW} at the given size. */
   private String fit(InterFontUtil face, String text, float size, float maxW) {
      if (face == null || text == null || this.textW(face, text, size) <= maxW) {
         return text == null ? "" : text;
      }
      String ell = "...";
      int n = text.length();
      while (n > 0 && this.textW(face, text.substring(0, n) + ell, size) > maxW) {
         n--;
      }
      return text.substring(0, n) + ell;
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
