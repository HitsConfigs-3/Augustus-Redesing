package net.augustus.ui.quickmenu;

import java.io.IOException;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.config.VisualsConfigFile;
import net.augustus.font.FontManager;
import net.augustus.modules.Module;
import net.augustus.modules.render.ClickGui;
import net.augustus.render.RenderUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.settings.SelectableOption;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.ui.modern.components.ModernTooltip;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.popup.ColorPickerFloatingPopup;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.render.KawaseBlurEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * The AUGUSTUS launcher and the HUD editor.
 *
 * <h2>Two surfaces, one identity</h2>
 * <ul>
 *   <li><b>Launcher</b> - the compact centred bar (CLICKGUI, + ADD HUD, gear). Pressing the gear slides the
 *       bar to the left and opens the bar's own settings sheet so its glass can be tuned while it stays in
 *       view.</li>
 *   <li><b>Editor</b> - the movable HUD elements become transparent frames over their own real Minecraft
 *       renders (the game already drew them behind the screen); drag to move with smart guides, resize from
 *       the corner mark. Editor mode deliberately does not blur, so the real elements stay crisp.</li>
 * </ul>
 *
 * <p>The bar sheet carries <b>only</b> the floating bar's own glass controls (opacity, darkness, blur,
 * corner radius and outline). ClickGUI and HUD settings live in the ClickGUI window, not here.
 */
public class QuickMenuScreen extends GuiScreen {
   private static final float OPEN_SPEED = 8.5F;
   private static final float CLOSE_SPEED = 13.5F;
   private static final float SHEET_SPEED = 15.0F;

   // Bar settings sheet, in design pixels scaled by sheetU(). The panel is sized to its own content (not
   // the full frame height) and vertically centred, so it reads as one deliberate card rather than a tall
   // empty column.
   private static final float SHEET_W = 330.0F;
   private static final float SHEET_MARGIN = 14.0F;
   private static final float SHEET_PAD = 14.0F;
   private static final float SHEET_HEADER_H = 40.0F;
   private static final float SHEET_TAB_GAP = 12.0F;
   /** Vertical band holding the underline tab labels; its bottom is where the settings card starts. */
   private static final float SHEET_TAB_BAND = 24.0F;
   /** Height of one slider row and one switch row inside the single settings card. Both use the same
    *  height as the module sheet's described rows so the two sheets share one vertical rhythm. */
   private static final float SHEET_ROW_SLIDER = 44.0F;
   private static final float SHEET_ROW_TOGGLE = 44.0F;
   /** Vertical padding above the first and below the last row inside the card. */
   private static final float SHEET_CARD_PAD_V = 6.0F;
   /** Action row (Restablecer & Aplicar) lives in its own short card under the settings card. */
   private static final float SHEET_ACTION_H = 26.0F;
   private static final float SHEET_ACTION_CARD_PAD_V = 7.0F;
   private static final float SHEET_ACTION_GAP = 12.0F;
   private static final float SHEET_BOTTOM_PAD = 12.0F;

   // Module settings sheet: compact label/control rows so a whole module fits without a tall column.
   private static final float MOD_SHEET_W = 330.0F;
   private static final float MOD_HEADER_H = 46.0F;
   private static final float MOD_TITLE_GAP = 10.0F;
   private static final float MOD_ROW_H = 34.0F;
   private static final float MOD_ROW_H_DESC = 44.0F;
   private static final float MOD_ROW_H_DESC2 = 54.0F;
   private static final float MOD_SECTION_H = 26.0F;
   private static final float MOD_SECTION_GAP = 6.0F;
   private static final float MOD_CARD_PAD_V = 5.0F;
   /** Band under the sheet header that holds the tab labels (hidden when a module has no second tab). */
   private static final float MOD_TAB_BAND = 32.0F;
   private static final float MOD_TAB_SIZE = 11.0F;
   /** Rows a setting dropdown shows before it becomes scrollable (long lists stay compact). */
   private static final int MOD_DROPDOWN_ROWS = 5;

   private final LauncherBar launcher = new LauncherBar();
   private final AddHudBrowser browser = new AddHudBrowser(this::openModuleSheetFromBrowser);
   private final List<HudEditorKit.Widget> hudWidgets = new ArrayList<HudEditorKit.Widget>();

   private float openAnim;
   private boolean closing;
   private float editorAge;

   // Bar settings sheet state.
   private boolean barSheetOpen;
   private float barSheetAnim;
   private float sheetCursorLight;
   /** Cursor-following wash for the module settings sheet (the bar sheet has its own). */
   private float modCursorLight;
   private int barSheetTab;          // 0 = Cristal, 1 = Forma
   private float sheetU = 1.0F;
   private float sheetX;
   private float sheetY;
   private float sheetW;
   private float sheetH;
   private float sheetCloseCx;
   private float sheetCloseCy;
   private float sheetCloseR;
   private final List<float[]> sheetTabRects = new ArrayList<float[]>();
   private final List<float[]> sheetSliderRects = new ArrayList<float[]>();
   private final List<DoubleValue> sheetSliderValues = new ArrayList<DoubleValue>();
   private final List<double[]> sheetSliderBounds = new ArrayList<double[]>();
   private final List<float[]> sheetToggleRects = new ArrayList<float[]>();
   private final List<BooleanValue> sheetToggleValues = new ArrayList<BooleanValue>();
   private final List<float[]> sheetChipRects = new ArrayList<float[]>();
   private final List<DoubleValue> sheetChipValues = new ArrayList<DoubleValue>();
   private final List<double[]> sheetChipBounds = new ArrayList<double[]>();
   // Inline numeric editing of a slider chip (click the chip, type a value, Enter to commit).
   private DoubleValue sheetEditingValue;
   private String sheetEditBuffer = "";
   private double sheetEditMin;
   private double sheetEditMax;
   /** Id of whatever sheet control the cursor is over, used to tick one hover cue when it changes. */
   private String sheetHoverId;
   private String sheetLastHoverId;
   // Last applied values, so Restablecer can roll the live preview back to them.
   private final double[] sheetSnapshot = new double[5];
   private final boolean[] sheetSnapshotBool = new boolean[2];
   private boolean sheetSnapshotValid;
   // The sheet can be dragged freely; the bar only moves when it would collide with it.
   private float sheetDragX = -1.0F;    // left X once dragged; < 0 keeps the default (right side)
   private float sheetTop = -1.0F;      // top Y once dragged; < 0 keeps it vertically centred
   private boolean sheetDragging;
   private float sheetGrabDX;
   private float sheetGrabDY;
   private float[] sheetResetRect;
   private float[] sheetApplyRect;
   private float sheetApplyFlash;
   private DoubleValue sheetActiveSlider;
   private float[] sheetActiveTrack;
   private double sheetActiveMin;
   private double sheetActiveMax;
   /** Description of whatever sheet control the cursor is over this frame, shown as a floating tooltip. */
   private String sheetTooltip;
   // Lightweight success toast shown after Aplicar / Restablecer.
   private String sheetToastText;
   private boolean sheetToastSuccess;
   private long sheetToastUntilMs;
   private float sheetToastAnim;

   // Module settings sheet (opened from an element's gear/double-click, or from the Modules browser).
   private HudEditorKit.Widget modWidget;
   private Module modModule;
   private float modAnim;
   private float modU = 1.0F;
   private float modX;
   private float modY;
   private float modW;
   private float modH;
   private float modScroll;
   private float modContentH;
   private float modCardTop;
   private float modCardBottom;
   private boolean modDragging;
   private float modGrabDX;
   private float modGrabDY;
   private float modDragX = Float.NaN;
   private float modDragY = Float.NaN;
   private float modCloseR;
   private float modCloseCx;
   private float modCloseCy;
   private final List<Setting> modRows = new ArrayList<Setting>();
   private final List<float[]> sheetChoiceRects = new ArrayList<float[]>();
    private final List<Setting> sheetChoiceValues = new ArrayList<Setting>();
   private final List<float[]> sheetColorRects = new ArrayList<float[]>();
   private final List<ColorSetting> sheetColorValues = new ArrayList<ColorSetting>();
   private final List<float[]> sheetColorSliderRects = new ArrayList<float[]>();
   private final List<ColorSetting> sheetColorSliderSettings = new ArrayList<ColorSetting>();
   private final List<Integer> sheetColorSliderChannel = new ArrayList<Integer>();
   private ColorSetting modColorOpen;
   private ColorPickerFloatingPopup modColorPopup;
   private ColorSetting modColorPopupSetting;
   private float modColorX;
   private float modColorY;
   private float modColorW;
   private float modColorH;
   // Section model for the redesigned module sheet.
   private final List<String> modSectionTitles = new ArrayList<String>();
   private final List<List<Setting>> modSectionRows = new ArrayList<List<Setting>>();
   /** Parallel to the two lists above: which tab (0 General, 1 Appearance) each section belongs to. */
   private final List<Integer> modSectionTab = new ArrayList<Integer>();
   private final java.util.Set<String> modCollapsed = new java.util.HashSet<String>();
   /** The sheet's tabs: names in draw order and their hit rects, rebuilt every frame. */
   private final List<String> modTabNames = new ArrayList<String>();
   private final List<float[]> modTabRects = new ArrayList<float[]>();
   private int modTab;
   private boolean modHasTabs;
   private float modTabBand;
    private Setting modDropdownOpen;
   private float modDropdownX;
   private float modDropdownY;
   private float modDropdownW;
   private float modDropdownH;
   /** Inner scroll of the open setting dropdown (only the first {@link #MOD_DROPDOWN_ROWS} rows are visible). */
   private float modDropdownScroll;
   private float modDropdownMaxScroll;
   private float modDropdownViewH;
   private final List<float[]> sheetDropdownRects = new ArrayList<float[]>();
    private final List<Setting> sheetDropdownValues = new ArrayList<Setting>();
   private final List<String[]> sheetDropdownOptions = new ArrayList<String[]>();
   private final List<Integer> sheetDropdownIndex = new ArrayList<Integer>();
   private final List<float[]> sheetSegRects = new ArrayList<float[]>();
   private final List<StringValue> sheetSegValues = new ArrayList<StringValue>();
   private final List<String[]> sheetSegOptions = new ArrayList<String[]>();
   private final List<Integer> sheetSegIndex = new ArrayList<Integer>();
   private final List<float[]> sheetSectionRects = new ArrayList<float[]>();
   private final List<String> sheetSectionTitles = new ArrayList<String>();
   private final List<float[]> sheetKebabRects = new ArrayList<float[]>();
   private final List<Setting> sheetKebabSettings = new ArrayList<Setting>();
   private final List<Setting> modSnapshotSettings = new ArrayList<Setting>();
   private final List<Object> modSnapshotValues = new ArrayList<Object>();
   private boolean modSnapshotValid;
   private boolean modClosing;
   private DoubleValue modActiveSlider;
   private float[] modActiveTrack;
   private double modActiveMin;
   private double modActiveMax;
   private ColorSetting modActiveColor;
   private int modActiveChannel = -1;
   private float resizeSpan;
   private HudEditorKit.Widget lastElementWidget;
   private long lastElementClickMs;

   private int pointerX = -9999;
   private int pointerY = -9999;

   // Editor state.
   private HudEditorKit.Widget draggingWidget;
   private HudEditorKit.Widget resizingWidget;
   private HudEditorKit.Widget selectedWidget;
   private float dragOffsetX;
   private float dragOffsetY;
   private float resizeStartMouse;
   private float resizeStartY;
   private float resizeStartFraction;
   private float guideX = -1.0F;
   private float guideY = -1.0F;

   public static void open() {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc.currentScreen == null && mc.thePlayer != null) {
         ClientSounds.playSound(ClientSounds.UI_OPEN, 1.0F, 1.0F);
         mc.displayGuiScreen(new QuickMenuScreen());
      }
   }

   @Override
   public void initGui() {
      super.initGui();
      this.allowUserInput = true;
      GuiScreen.NO_TOGGLE_SCREENS.add(this);
      this.editorAge = 0.0F;
      if (this.hudWidgets.isEmpty()) {
         this.hudWidgets.addAll(HudEditorKit.build());
      }
   }

   @Override
   public void onGuiClosed() {
      GuiScreen.NO_TOGGLE_SCREENS.remove(this);
      this.closing = false;
      if (this.barSheetOpen) {
         this.closeBarSheet();
      }
      if (this.hasModuleSheet()) {
         this.closeModuleSheet();
      }
      this.launcher.setPinnedTop(false);
      VisualsConfigFile.setDeferBarSaves(false);
      this.barSheetAnim = 0.0F;
      super.onGuiClosed();
   }

   @Override
   public boolean doesGuiPauseGame() {
      return false;
   }

   // ---------------------------------------------------------------------------------------------
   // Frame
   // ---------------------------------------------------------------------------------------------

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiAnimation.beginFrame();
      // Reset the icon upload budget once per frame so a freshly opened screen streams its masks in a
      // few frames instead of trickling in on the 50 ms fallback timer (which read as icons flickering).
      net.augustus.ui.icons.IconManager.beginFrame();
      this.pointerX = mouseX;
      this.pointerY = mouseY;
      this.editorAge += UiAnimation.dt();
      if (this.hudWidgets.isEmpty()) {
         this.hudWidgets.addAll(HudEditorKit.build());
      }

      this.openAnim = UiAnimation.smooth(this.openAnim, this.closing ? 0.0F : 1.0F,
         this.closing ? CLOSE_SPEED : OPEN_SPEED);
      this.barSheetAnim = UiAnimation.smooth(this.barSheetAnim, this.barSheetOpen ? 1.0F : 0.0F, SHEET_SPEED);
      this.modAnim = UiAnimation.smooth(this.modAnim,
         this.hasModuleSheet() && !this.modClosing ? 1.0F : 0.0F, SHEET_SPEED);
      if (this.modClosing && this.modAnim < 0.02F) {
         this.modWidget = null;
         this.modModule = null;
         this.modClosing = false;
      }
      this.launcher.setPinnedTop(this.hasModuleSheet() && !this.modClosing);
      if (this.closing && this.openAnim <= 0.012F) {
         Minecraft.getMinecraft().displayGuiScreen((GuiScreen)null);
         return;
      }
      this.computeLayout();

      if (this.openAnim > 0.002F) {
         this.drawEdgeVignette(this.openAnim);
         // Capture the backdrop once, before any glass is drawn this frame (the editor's floating toolbar,
         // the launcher and the sheets all reuse this single sample).
         KawaseBlurEngine.invalidateFrame();
         this.sheetTooltip = null;
         this.sheetHoverId = null;
         this.browser.tick();
         boolean browserVisible = this.browser.isVisible();
         // The HUD frames stay live under the module/bar sheets so their elements can still be moved; the
         // browser hides the editor so its own surface reads as the whole window.
         if (this.barSheetAnim < 0.02F && !browserVisible) {
            this.drawEditor();
         }
         // While the browser is open the launcher stays on screen and becomes its navbar: it rises, grows
         // and swaps the bare "+ ADD HUD" action for the browser's search field, view modes and ClickGUI.
         this.launcher.setExpanded(browserVisible);
         this.launcher.setSearchText(this.browser.searchText());
         this.launcher.setViewMode(this.browser.viewMode());
         float barReveal = this.openAnim;
         if (barReveal > 0.002F) {
            this.launcher.draw((float)mouseX, (float)mouseY, barReveal, this.editorAge, !this.closing);
            this.consumeLauncherSound();
         }
         if (browserVisible) {
            this.browser.layout((float)this.width, (float)this.height, this.launcher.getExpandedCapsuleX(),
                this.launcher.getExpandedCapsuleWidth(),
               this.launcher.getCapsuleY() + this.launcher.getCapsuleHeight());
            this.browser.draw(mouseX, mouseY);
         } else if (this.barSheetAnim > 0.002F) {
            this.drawBarSheet(mouseX, mouseY);
         } else if (this.modAnim > 0.002F) {
            this.drawModuleSheet(mouseX, mouseY);
         } else {
            this.sheetLastHoverId = this.sheetHoverId; // no reset: see the once-per-hover cue below
         }
         if (this.sheetHoverId != null && !this.sheetHoverId.equals(this.sheetLastHoverId)) {
            ClientSounds.playSound(ClientSounds.UI_HOVER, 0.6F, 0.94F + (float)Math.random() * 0.12F);
         }
         this.sheetLastHoverId = this.sheetHoverId;
         if (!browserVisible && this.sheetTooltip != null && this.sheetActiveSlider == null && !this.sheetDragging && !this.modDragging) {
            ClickGui cgT = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
            boolean neutralTooltip = cgT == null || cgT.barTintedGlass == null || !cgT.barTintedGlass.getValue();
            ModernTooltip.draw(FontManager.body(), this.sheetTooltip, mouseX, mouseY, 170, 0.45F, neutralTooltip);
         }
         if (!browserVisible) {
            this.drawSheetToast();
         }
      }

      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   /**
    * Darkens the four borders of the frame and leaves the middle alone.
    *
    * <p>The launcher is a glass pill: any full-screen wash would flatten the material it is made of, so
    * the world stays untouched behind it and only the edges fall off into the dark.
    */
   private void drawEdgeVignette(float env) {
      float strength = 0.46F * UiAnimation.clamp01(env);
      if (strength <= 0.004F) {
         return;
      }
      int dark = this.fade(0xFF04060C, strength);
      int clear = this.fade(0xFF04060C, 0.0F);
      float bandY = (float)this.height * 0.30F;
      float bandX = (float)this.width * 0.22F;
      GlassRenderer.drawRoundedGradientBox(0.0F, 0.0F, (float)this.width, bandY, 0.0F, dark, clear, 0, 0.0F, 0.0F);
      GlassRenderer.drawRoundedGradientBox(0.0F, (float)this.height - bandY, (float)this.width, bandY, 0.0F,
         clear, dark, 0, 0.0F, 0.0F);
      GlassRenderer.drawRoundedGradientBoxHorizontal(0.0F, 0.0F, bandX, (float)this.height, 0.0F, dark, clear,
         1.0F);
      GlassRenderer.drawRoundedGradientBoxHorizontal((float)this.width - bandX, 0.0F, bandX, (float)this.height,
         0.0F, clear, dark, 1.0F);
   }

   private void computeLayout() {
      for (HudEditorKit.Widget widget : this.hudWidgets) widget.updatePlacement();
      // Fluid dragging/resizing: read the live cursor every frame, never from the discrete mouse events, so
      // the elements track the pointer 1:1 with the render (the same treatment the sheet already had).
      if (this.draggingWidget != null) {
         float nx = (float)this.pointerX - this.dragOffsetX;
         float ny = (float)this.pointerY - this.dragOffsetY;
         nx = Math.max(0.0F, Math.min((float)this.width - this.draggingWidget.width(), nx));
         ny = Math.max(0.0F, Math.min((float)this.height - this.draggingWidget.height(), ny));
         float[] snapped = this.snap(nx, ny, this.draggingWidget);
         this.draggingWidget.setFromScreen(snapped[0] - this.draggingWidget.avoidX,
               snapped[1] - this.draggingWidget.avoidY, this.width, this.height);
      }
      if (this.resizingWidget != null) {
         float dx = this.pointerX - this.resizeStartMouse;
         if (HudEditorKit.resizeFromLeft(this.resizingWidget)) dx = -dx;
         float dy = this.pointerY - this.resizeStartY;
         float f = this.resizeStartFraction + (dx + dy) / (Math.max(60.0F, this.resizeSpan) * 1.6F);
         this.resizingWidget.setScaleFromFraction(f);
      }
      if (this.sheetDragging) {
         float dragMargin = SHEET_MARGIN * this.sheetU;
         float maxDragX = Math.max(dragMargin, (float)this.width - this.sheetW - dragMargin);
         this.sheetDragX = Math.max(dragMargin,
            Math.min(maxDragX, (float)this.pointerX - this.sheetGrabDX));
         this.sheetTop = (float)this.pointerY - this.sheetGrabDY;
      }
      if (this.modDragging) {
         float margin = SHEET_MARGIN * this.modU;
         float maxX = Math.max(margin, (float)this.width - this.modW - margin);
         this.modDragX = Math.max(margin, Math.min(maxX, (float)this.pointerX - this.modGrabDX));
         this.modDragY = (float)this.pointerY - this.modGrabDY;
      }
      if (this.sheetActiveSlider != null) {
         this.applySheetSlider(this.pointerX);
      }
      if (this.modActiveSlider != null) {
         this.applyModSlider(this.pointerX);
      }
      if (this.modActiveColor != null) {
         this.applyModColorSlider(this.pointerX);
      }
      if (this.modColorOpen != null && this.modColorPopup != null) {
         this.modColorPopup.mouseClickMove(this.pointerX, this.pointerY, 0, 0L);
      }
      this.computeSheetLayout();
      this.computeModuleSheetLayout();

      // Whichever settings sheet is up defines the rectangle everything else has to keep clear of.
      boolean hasSheet = this.barSheetOpen ? this.barSheetAnim > 0.02F : this.hasModuleSheet() && this.modAnim > 0.02F;
      float sX = this.barSheetOpen ? this.sheetX : this.modX;
      float sY = this.barSheetOpen ? this.sheetY : this.modY;
      float sW = this.barSheetOpen ? this.sheetW : this.modW;
      float sH = this.barSheetOpen ? this.sheetH : this.modH;
      float sheetFade = this.barSheetOpen ? this.barSheetAnim : this.modAnim;

      // The bar slides aside only when it would overlap the sheet, then only as far as needed.
      float half = this.launcher.getAssemblyWidth() * 0.5F;
      float margin = 8.0F;
      float gap = 16.0F * this.sheetU;
      float pivotX = (float)this.width * 0.5F;
      float target = pivotX;
      if (hasSheet) {
         float leftLimit = sX - gap - half;
         float rightLimit = sX + sW + gap + half;
         if (pivotX > leftLimit && pivotX < rightLimit) {
            boolean leftFits = leftLimit >= half + margin;
            boolean rightFits = rightLimit <= (float)this.width - half - margin;
            boolean preferLeft = pivotX <= (sX + sW) * 0.5F;
            if (preferLeft && leftFits) {
               target = leftLimit;
            } else if (rightFits) {
               target = rightLimit;
            } else if (leftFits) {
               target = leftLimit;
            }
         }
      }
      this.launcher.requestShiftX((target - pivotX) * sheetFade);
      this.launcher.layout((float)this.width, (float)this.height);
      this.updateWidgetAvoidance(hasSheet, sX, sY, sW, sH);
      this.dumpLauncherGeometry();
   }

   /** Keeps the HUD frames pinned exactly to their elements (the sheet is an overlay, never a repulsion). */
   private void updateWidgetAvoidance(boolean hasSheet, float sx, float sy, float sw, float sh) {
      for (int i = 0; i < this.hudWidgets.size(); i++) {
         HudEditorKit.Widget w = this.hudWidgets.get(i);
         w.avoidX = UiAnimation.smooth(w.avoidX, 0.0F, 12.0F);
         w.avoidY = UiAnimation.smooth(w.avoidY, 0.0F, 12.0F);
      }
   }

   private boolean hasModuleSheet() {
      return this.modWidget != null || this.modModule != null;
   }

   private Module currentSheetModule() {
      return this.modWidget != null ? this.modWidget.module : this.modModule;
   }

   private void computeModuleSheetLayout() {
      if (!this.hasModuleSheet()) {
         return;
      }
      this.rebuildSections();
      this.modU = Math.max(0.72F, Math.min(1.0F, (float)this.height / 700.0F));
      float u = this.modU;
      this.modTabBand = this.modHasTabs ? MOD_TAB_BAND : 0.0F;
      float designW = Math.max(MOD_SHEET_W, this.moduleContentDesignWidth());
      this.modW = Math.min(designW * u, (float)this.width * 0.78F);
      float minX = SHEET_MARGIN * u;
      float maxX = Math.max(minX, (float)this.width - this.modW - minX);
      // Free position once dragged; otherwise the side opposite the element so the sheet never covers it.
      float defaultX = ((float)this.width - this.modW) * 0.5F;
      if (this.modWidget != null) {
         float elemCx = this.modWidget.baseX((float)this.width) + this.modWidget.width() * 0.5F;
         defaultX = elemCx < (float)this.width * 0.5F ? maxX : minX;
      }
      this.modX = Float.isNaN(this.modDragX)
         ? defaultX
         : Math.max(minX, Math.min(maxX, this.modDragX));
      float fixedTop = MOD_HEADER_H * u;
      // No action bar anymore: every change is applied live, so the last card only needs bottom breathing room.
      float fixedBottom = SHEET_BOTTOM_PAD * u;
      this.modContentH = this.modContentDesignHeight() * u;
      float contentH = fixedTop + this.modTabBand * u + this.modContentH + fixedBottom;
      float targetH = Math.min(contentH, (float)this.height - SHEET_MARGIN * u * 2.0F);
      this.modH = this.modH <= 0.0F ? targetH : UiAnimation.smooth(this.modH, targetH, 13.0F);
      float minY = SHEET_MARGIN * u;
      float maxY = Math.max(minY, (float)this.height - this.modH - minY);
      this.modY = Float.isNaN(this.modDragY)
         ? ((float)this.height - this.modH) * 0.5F
         : Math.max(minY, Math.min(maxY, this.modDragY));
      this.modCardTop = this.modY + fixedTop + this.modTabBand * u;
      this.modCardBottom = this.modY + this.modH - fixedBottom;
      this.clampModScroll();
      this.modCloseR = 10.0F * u;
      this.modCloseCx = this.modX + this.modW - SHEET_PAD * u - this.modCloseR;
      this.modCloseCy = this.modY + MOD_HEADER_H * u * 0.5F;
   }

   private void clampModScroll() {
      float viewH = Math.max(1.0F, this.modCardBottom - this.modCardTop);
      float maxScroll = Math.max(0.0F, this.modContentH - viewH);
      this.modScroll = Math.max(0.0F, Math.min(maxScroll, this.modScroll));
   }

   /** Rebuilds the sections and their rows for the open module (visibility can change after a toggle). */
   private void rebuildSections() {
      this.modRows.clear();
      this.modSectionTitles.clear();
      this.modSectionRows.clear();
      this.modSectionTab.clear();
      Module sheetModule = this.currentSheetModule();
      if (sheetModule == null) {
         return;
      }
      // Each SettingGroup becomes its own titled section; the rest is bucketed by a light heuristic so the
      // sheet still reads as several titled cards when a module does not declare groups.
      java.util.Map<String, List<Setting>> buckets = new java.util.LinkedHashMap<String, List<Setting>>();
      List<Setting> placement = new ArrayList<Setting>();
      if (this.modWidget != null) {
         for (Setting s : new Setting[]{ this.modWidget.posX, this.modWidget.posY, this.modWidget.activeScale() }) {
            if (this.displayable(s) && !placement.contains(s)) placement.add(s);
         }
      }
      if (!placement.isEmpty()) buckets.put("Position & size", placement);
      for (Object o : sheetModule.getSettings()) {
         Setting s = (Setting)o;
         if (s instanceof SettingGroup) {
            List<Setting> kids = new ArrayList<Setting>();
            for (Object c : ((SettingGroup)s).getChildren()) {
               Setting cs = (Setting)c;
                if (this.displayable(cs) && !placement.contains(cs)) {
                  kids.add(cs);
               }
            }
            if (!kids.isEmpty()) {
               buckets.put(s.getFormattedDisplayName(), kids);
            }
            continue;
         }
          if (!this.displayable(s) || placement.contains(s)) {
            continue;
         }
         String sec = this.sectionFor(s);
         List<Setting> list = buckets.get(sec);
         if (list == null) {
            list = new ArrayList<Setting>();
            buckets.put(sec, list);
         }
         list.add(s);
      }
      List<String> allTitles = new ArrayList<String>();
      List<List<Setting>> allRows = new ArrayList<List<Setting>>();
      for (java.util.Map.Entry<String, List<Setting>> e : buckets.entrySet()) {
         allTitles.add(e.getKey());
         allRows.add(e.getValue());
         this.modRows.addAll(e.getValue());
      }
      // Tabs: General holds everything behavioural; Appearance gathers the colour/background/effects cards.
      // The tab bar only appears when both sides actually have cards, so a plain module keeps one flat view.
      boolean hasGeneral = false;
      boolean hasAppearance = false;
      for (int i = 0; i < allTitles.size(); i++) {
         if (tabForSection(allTitles.get(i)) == 0) {
            hasGeneral = true;
         } else {
            hasAppearance = true;
         }
      }
      this.modHasTabs = hasGeneral && hasAppearance;
      this.modTabNames.clear();
      if (this.modHasTabs) {
         this.modTabNames.add("General");
         this.modTabNames.add("Appearance");
         if (this.modTab != 0 && this.modTab != 1) {
            this.modTab = 0;
         }
      } else if (hasAppearance) {
         this.modTabNames.add("Appearance");
         this.modTab = 1;
      } else {
         this.modTabNames.add("General");
         this.modTab = 0;
      }
      // Only the active tab's cards are laid out and drawn; the rest stay parked until the tab switches.
      for (int i = 0; i < allTitles.size(); i++) {
         if (tabForSection(allTitles.get(i)) == this.modTab) {
            this.modSectionTitles.add(allTitles.get(i));
            this.modSectionRows.add(allRows.get(i));
            this.modSectionTab.add(this.modTab);
         }
      }
      if (this.modColorOpen != null && !this.modRows.contains(this.modColorOpen)) {
         this.modColorOpen = null;
      }
      if (this.modDropdownOpen != null && !this.modRows.contains(this.modDropdownOpen)) {
         this.modDropdownOpen = null;
      }
   }

   /** Which tab a card lives in: 1 (Appearance) for colour/background/effects, 0 (General) otherwise. */
   private static int tabForSection(String title) {
      if (title == null) {
         return 0;
      }
      return title.equals("Color") || title.equals("Background") || title.equals("Effects") ? 1 : 0;
   }

   private boolean sectionInActiveTab(int index) {
      return index >= 0 && index < this.modSectionTab.size() && this.modSectionTab.get(index) == this.modTab;
   }

   private boolean displayable(Setting s) {
      if (s == null || !s.isVisible()) {
         return false;
      }
      return s instanceof DoubleValue || s instanceof BooleanValue || s instanceof StringValue
             || s instanceof ColorSetting || s instanceof MultiOptionSetting;
   }

   private String sectionFor(Setting s) {
      String n = ((s.getDisplayName() == null ? "" : s.getDisplayName()) + " "
         + (s.getName() == null ? "" : s.getName())).toLowerCase(java.util.Locale.ROOT);
      if (n.contains("background") || n.contains("fondo") || n.contains("round")) {
         return "Background";
      }
      if (n.contains("blur") || n.contains("shadow") || n.contains("glow") || n.contains("sombra")) {
         return "Effects";
      }
      if (n.contains("color") || n.contains("colour")) {
         return "Color";
      }
      // Fine-grained "General" buckets, so one long card becomes a few titled ones.
      if (n.contains("anim") || n.contains("easing") || n.contains("transition")) {
         return "Animation";
      }
      if (n.contains("font") || n.contains("text") || n.contains("casing") || n.contains("case")
         || n.contains("letter") || n.contains("char") || n.contains("suffix") || n.contains("prefix")
         || n.contains("spacing") || n.contains("bold") || n.contains("italic")) {
         return "Text";
      }
      if (n.contains("side") || n.contains("sort") || n.contains("align") || n.contains("order")
         || n.contains("position") || n.contains("direction") || n.contains("offset")
         || n.contains("orient") || n.contains("margin") || n.contains("padding")) {
         return "Layout";
      }
      return "General";
   }

   private float designRowHeight(Setting s) {
      return summarize(s.getDescription()).isEmpty() ? MOD_ROW_H : MOD_ROW_H_DESC;
   }

   private String[] descLines(Setting s, String desc) {
      float u = this.modU;
      return new String[] { truncate(FontManager.body(), summarize(desc), 8.5F * u, this.rowTextWidth(s)) };
   }

   /**
    * Condenses a setting's help text to one short clause: drops trailing parenthetical enumerations, keeps
    * only the first sentence, and collapses whitespace. What still does not fit is ellipsised by the caller.
    */
   private static String summarize(String desc) {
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
            // Skip decimals like "0.5" and ellipses.
            boolean decimal = i > 0 && i + 1 < s.length() && Character.isDigit(s.charAt(i - 1))
               && Character.isDigit(s.charAt(i + 1));
            if (!decimal) {
               end = i;
               break;
            }
         }
      }
      if (end > 0) {
         s = s.substring(0, end).trim();
      }
      return s;
   }

   /** Screen width of a row's control, measured exactly the way the draw methods place it. */
   private float controlWidth(Setting s, float rowW, float u) {
      if (s instanceof MultiOptionSetting) return 106.0F * u;
      if (s instanceof BooleanValue) {
         return 28.0F * u;
      }
      float padX = 12.0F * u;
      float controlRight = rowW - padX - 16.0F * u;
      if (s instanceof DoubleValue) {
         return Math.max(50.0F * u, controlRight - rowW * 0.46F);
      }
      if (s instanceof StringValue) {
         String[] opts = ((StringValue)s).getOptions();
         if (opts != null && opts.length > 0 && opts.length <= 3) {
            return this.segmentedGroupWidth((StringValue)s, 0.0F, rowW, controlRight, u);
         }
         return this.dropdownPillWidth((StringValue)s, u);
      }
      if (s instanceof ColorSetting) {
         return this.colorPillWidth((ColorSetting)s, u);
      }
      return 0.0F;
   }

   /** One uniform segment width: wide enough for the longest option and to fill the control column. */
   private float segmentedSegmentWidth(StringValue value, float rowX, float rowW, float controlRight, float u) {
      InterFontUtil body = FontManager.body();
      String[] opts = value.getOptions();
      if (opts == null || opts.length == 0) {
         return 0.0F;
      }
      float labelReserve = Math.max(72.0F * u, rowW * 0.30F);
      float avail = Math.max(64.0F * u, controlRight - (rowX + labelReserve));
      float contentPer = 44.0F * u;
      for (String o : opts) {
         if (body != null && o != null) {
            contentPer = Math.max(contentPer, textWidth(body, o, 9.0F * u) + 24.0F * u);
         }
      }
      return Math.max(contentPer, avail / (float)opts.length);
   }

   /** Total width of a connected segmented group (mirrors {@link #drawModSegmentedControl}). */
   private float segmentedGroupWidth(StringValue value, float rowX, float rowW, float controlRight, float u) {
      String[] opts = value.getOptions();
      if (opts == null || opts.length == 0) {
         return 0.0F;
      }
      return this.segmentedSegmentWidth(value, rowX, rowW, controlRight, u) * (float)opts.length;
   }

   private float dropdownPillWidth(StringValue value, float u) {
      InterFontUtil body = FontManager.body();
      String sel = value.getSelectedValue() == null ? "" : value.getSelectedValue();
      float tw = body != null ? textWidth(body, sel, 10.0F * u) : 40.0F * u;
      return Math.max(74.0F * u, Math.min(190.0F * u, tw + 36.0F * u));
   }

   private float colorPillWidth(ColorSetting value, float u) {
      InterFontUtil body = FontManager.body();
      Color c = value.getPrimaryColor();
      String hex = String.format("#%02X%02X%02X", c == null ? 255 : c.getRed(), c == null ? 255 : c.getGreen(),
         c == null ? 255 : c.getBlue());
      float tw = body != null ? textWidth(body, hex, 10.0F * u) : 50.0F * u;
      return Math.max(84.0F * u, tw + 52.0F * u);
   }

   /** Width left for a row's label + description, guaranteed to stop before its control. */
   private float rowTextWidth(Setting s) {
      float u = this.modU;
      float padX = 12.0F * u;
      float rowW = this.modW - SHEET_PAD * u * 2.0F;
      if (s instanceof DoubleValue) {
         return Math.max(40.0F * u, rowW * 0.46F - padX - 10.0F * u);
      }
      float controlRight = rowW - padX - 16.0F * u;
      float cw = this.controlWidth(s, rowW, u);
      return Math.max(40.0F * u, controlRight - cw - padX - 12.0F * u);
   }

   /**
    * Design width the module's rows need so long labels and button groups are never cramped. Measured over
    * every row (not just the active tab), so switching tabs never changes the sheet's width.
    */
   private float moduleContentDesignWidth() {
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();
      float need = MOD_SHEET_W;
      for (int j = 0; j < this.modRows.size(); j++) {
         Setting s = this.modRows.get(j);
         float labelW = textWidth(bold, s.getFormattedDisplayName(), 10.0F);
         float controlW = 130.0F;
         if (s instanceof BooleanValue) {
            controlW = 34.0F;
         } else if (s instanceof DoubleValue) {
            controlW = 150.0F;
         } else if (s instanceof ColorSetting) {
            controlW = 110.0F;
         } else if (s instanceof StringValue) {
            String[] opts = ((StringValue)s).getOptions();
            if (opts != null && opts.length > 0 && opts.length <= 3) {
               // Uniform segments that fill the control column, like the drawn group.
               float labelReserve = Math.max(72.0F, MOD_SHEET_W * 0.30F);
               float avail = Math.max(64.0F, (MOD_SHEET_W - 12.0F - 16.0F) - labelReserve);
               float contentPer = 44.0F;
               for (String o : opts) {
                  if (body != null && o != null) {
                     contentPer = Math.max(contentPer, textWidth(body, o, 9.0F) + 24.0F);
                  }
               }
               controlW = Math.max(contentPer, avail / (float)opts.length) * (float)opts.length;
            } else {
               controlW = 130.0F;
            }
         }
         need = Math.max(need, 12.0F + labelW + 18.0F + controlW + 24.0F);
      }
      return need + 2.0F * SHEET_PAD;
   }

   private float modContentDesignHeight() {
      float h = 0.0F;
      for (int i = 0; i < this.modSectionTitles.size(); i++) {
         if (!this.sectionInActiveTab(i)) {
            continue;
         }
         h += MOD_SECTION_H + MOD_SECTION_GAP;
         if (!this.modCollapsed.contains(this.modSectionTitles.get(i))) {
            h += MOD_CARD_PAD_V * 2.0F;
            List<Setting> rows = this.modSectionRows.get(i);
            for (int j = 0; j < rows.size(); j++) {
               h += this.designRowHeight(rows.get(j));
            }
         }
      }
      return h;
   }

   private void collectSettings(Module module, List<Setting> out) {
      for (Object o : module.getSettings()) {
         this.collectSetting((Setting)o, out);
      }
   }

   private void collectSetting(Setting setting, List<Setting> out) {
      out.add(setting);
      if (setting instanceof SettingGroup) {
         for (Object o : ((SettingGroup)setting).getChildren()) {
            this.collectSetting((Setting)o, out);
         }
      }
   }

   private void computeSheetLayout() {
      this.sheetU = Math.max(0.72F, Math.min(1.0F, (float)this.height / 700.0F));
      float u = this.sheetU;
      this.sheetW = Math.min(SHEET_W * u, (float)this.width * 0.46F);
      float minX = SHEET_MARGIN * u;
      float maxX = Math.max(minX, (float)this.width - this.sheetW - SHEET_MARGIN * u);
      // Free horizontal position once dragged; otherwise the default right side.
      this.sheetX = this.sheetDragX < 0.0F ? maxX : Math.max(minX, Math.min(maxX, this.sheetDragX));
      // Exactly as tall as the active tab's content, animated so the two tabs share one silhouette without
      // ever leaving a dead column under the last row. The Forma tab grows an extra slider while the Outline
      // switch is on, so the panel "unfolds" by the same animated height the card is measured against.
      int sliders;
      int toggles;
      if (this.barSheetTab == 0) {
         sliders = 4;
         toggles = 2;
      } else {
         sliders = 1 + (this.barOutlineOn() ? 1 : 0);
         toggles = 1;
      }
      float contentH = (SHEET_HEADER_H + SHEET_TAB_GAP + SHEET_TAB_BAND + SHEET_BOTTOM_PAD) * u
         + this.sheetCardHeight(u, sliders, toggles);
      float targetH = Math.min(contentH, (float)this.height - SHEET_MARGIN * u * 2.0F);
      this.sheetH = this.sheetH <= 0.0F ? targetH : UiAnimation.smooth(this.sheetH, targetH, 13.0F);
      float minY = SHEET_MARGIN * u;
      float maxY = Math.max(minY, (float)this.height - this.sheetH - SHEET_MARGIN * u);
      if (this.sheetTop < 0.0F) {
         this.sheetY = ((float)this.height - this.sheetH) * 0.5F;
      } else {
         this.sheetY = Math.max(minY, Math.min(maxY, this.sheetTop));
      }
      this.sheetCloseR = 10.0F * u;
      this.sheetCloseCx = this.sheetX + this.sheetW - SHEET_PAD * u - this.sheetCloseR;
      this.sheetCloseCy = this.sheetY + SHEET_HEADER_H * u * 0.5F;
   }

   private boolean barOutlineOn() {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      return cg != null && cg.barOutline != null && cg.barOutline.getValue();
   }

   /** Height of the single settings card for a tab with {@code sliders} sliders and {@code toggles} switches. */
   private float sheetCardHeight(float u, int sliders, int toggles) {
      return (SHEET_CARD_PAD_V * 2.0F
         + (float)sliders * SHEET_ROW_SLIDER + (float)toggles * SHEET_ROW_TOGGLE) * u;
   }

   /**
    * Writes the launcher's resolved rectangles to a file when the client is started with
    * {@code -Daugustus.geom=<path>}. Purely a measuring aid; inert and off by default.
    */
   private void dumpLauncherGeometry() {
      String path = System.getProperty("augustus.geom", "");
      if (path.isEmpty()) {
         return;
      }
      StringBuilder sb = new StringBuilder();
      sb.append("client ").append(this.width).append('x').append(this.height).append('\n');
      sb.append(String.format("capsule %.2f %.2f %.2f %.2f%n", this.launcher.getCapsuleX(),
         this.launcher.getCapsuleY(), this.launcher.getCapsuleWidth(), this.launcher.getCapsuleHeight()));
      sb.append(String.format("primary %.2f %.2f %.2f %.2f%n", this.launcher.getPrimaryX(),
         this.launcher.getPrimaryY(), this.launcher.getPrimaryWidth(), this.launcher.getPrimaryHeight()));
      sb.append(String.format("gear %.2f %.2f %.2f %.2f%n", this.launcher.getGearX(), this.launcher.getGearY(),
         this.launcher.getGearWidth(), this.launcher.getGearHeight()));
      try {
         java.nio.file.Files.write(java.nio.file.Paths.get(path), sb.toString().getBytes("UTF-8"));
      } catch (Exception ignored) {
         // A missing probe file is never a reason to interrupt the overlay.
      }
   }

   // ---------------------------------------------------------------------------------------------
   // The launcher
   // ---------------------------------------------------------------------------------------------

   private void consumeLauncherSound() {
      int event = this.launcher.takeSound();
      if (event == LauncherBar.SOUND_HOVER) {
         ClientSounds.playSound(ClientSounds.UI_HOVER, 1.0F, 0.92F + (float)Math.random() * 0.16F);
      } else if (event == LauncherBar.SOUND_CLICK) {
         ClientSounds.playSound(ClientSounds.UI_CLICK, 1.0F, 1.0F);
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Editor mode
   // ---------------------------------------------------------------------------------------------

   private void drawEditor() {
      // The pill is the entry point: the HUD frames only fade in once it has landed, timed off editorAge
      // rather than off the reveal, so RSHIFT shows the capsule alone for a beat instead of immediately
      // burying it in drag handles. They fade back out with the pill's own reveal on the way out.
      float landed = UiAnimation.easeOutCubic(UiAnimation.clamp01((this.editorAge - 0.55F) / 0.45F));
      float a = landed * UiAnimation.clamp01(this.openAnim / 0.30F);
      if (a <= 0.01F) {
         return;
      }
      for (int i = 0; i < this.hudWidgets.size(); i++) {
         HudEditorKit.Widget w = this.hudWidgets.get(i);
         float env = a * UiAnimation.easeOutCubic(
            UiAnimation.clamp01((this.editorAge - 0.55F - (float)i * 0.05F) / 0.30F));
         HudEditorKit.drawFrame(w, w.screenX((float)this.width), w.screenY((float)this.height),
            (float)this.width, (float)this.height, w == this.draggingWidget || w == this.selectedWidget,
            env, this.pointerX, this.pointerY);
      }
      if (this.draggingWidget != null && !this.draggingWidget.isActive()) {
         this.draggingWidget = null;
      }
      if (this.selectedWidget != null && !this.selectedWidget.isActive()) {
         this.selectedWidget = null;
      }
      // Floating-toolbar tooltip: the topmost element whose toolbar button the cursor is over.
      for (int i = this.hudWidgets.size() - 1; i >= 0; i--) {
         HudEditorKit.Widget w = this.hudWidgets.get(i);
         if (w.isActive() && w.tbHovered >= 0) {
            this.sheetTooltip = toolbarTooltip(w.tbHovered);
            this.sheetHoverId = "etb:" + w.label + w.tbHovered;
            break;
         }
      }
      int accent = UiTheme.accentColor();
      if (this.guideX >= 0.0F) {
         this.drawRect((int)this.guideX, 0, (int)this.guideX + 1, this.height, this.fade(UiTheme.withAlpha(accent, 160), a));
      }
      if (this.guideY >= 0.0F) {
         this.drawRect(0, (int)this.guideY, this.width, (int)this.guideY + 1, this.fade(UiTheme.withAlpha(accent, 160), a));
      }
   }

   private float[] snap(float x, float y, HudEditorKit.Widget widget) {
      this.guideX = -1.0F;
      this.guideY = -1.0F;
      if (isAltKeyDown()) return new float[]{x, y};
      float[] horizontal = this.snapAxis(x, widget, true);
      float[] vertical = this.snapAxis(y, widget, false);
      this.guideX = horizontal[1];
      this.guideY = vertical[1];
      return new float[]{horizontal[0], vertical[0]};
   }

   private float[] snapAxis(float start, HudEditorKit.Widget widget, boolean horizontal) {
      float screen = horizontal ? this.width : this.height;
      float size = horizontal ? widget.width() : widget.height();
      if (!(horizontal ? widget.posX : widget.posY).isVisible()) return new float[]{start, -1.0F};
      float[] result = {start, -1.0F};
      trySnap(start, size, screen, 0, 0, result);
      trySnap(start, size, screen, size * 0.5F, screen * 0.5F, result);
      trySnap(start, size, screen, size, screen, result);
      for (HudEditorKit.Widget other : this.hudWidgets) {
         if (other == widget || !other.isActive()) continue;
         float origin = horizontal ? other.screenX(this.width) : other.screenY(this.height);
         float extent = horizontal ? other.width() : other.height();
         for (float anchor : new float[]{0.0F, 0.5F, 1.0F}) {
            trySnap(start, size, screen, size * anchor, origin + extent * anchor, result);
         }
      }
      return result;
   }

   private static void trySnap(float start, float size, float screen, float offset, float guide, float[] result) {
      float candidate = guide - offset;
      float best = result[1] < 0 ? 5.0F : Math.abs(result[0] - start);
      if (candidate >= 0 && candidate + size <= screen && Math.abs(candidate - start) < best) {
         result[0] = candidate;
         result[1] = guide;
      }
   }

   private static String toolbarTooltip(int button) {
      switch (button) {
         case HudEditorKit.BTN_EYE:
            return "Show or hide this element.";
         case HudEditorKit.BTN_RESET:
            return "Reset position and scale.";
         case HudEditorKit.BTN_CLOSE:
            return "Close the options.";
         case HudEditorKit.BTN_GEAR:
            return "Open the module settings.";
         default:
            return "";
      }
   }

   /** Acts on one floating-toolbar button of an element: show/hide, reset, close or open the settings. */
   private void handleElementToolbar(HudEditorKit.Widget w, int button) {
      if (w == null || button < 0) {
         return;
      }
      ClientSounds.playSound(ClientSounds.UI_CLICK, 0.9F, 1.0F);
      switch (button) {
         case HudEditorKit.BTN_EYE:
            w.module.toggle();
            break;
         case HudEditorKit.BTN_RESET:
            if (w.posX != null) {
               w.posX.resetToDefault();
            }
            if (w.posY != null) {
               w.posY.resetToDefault();
            }
            if (w.activeScale() != null) {
               w.activeScale().resetToDefault();
            }
            break;
         case HudEditorKit.BTN_CLOSE:
            this.selectedWidget = null;
            this.lastElementWidget = null;
            break;
         case HudEditorKit.BTN_GEAR:
            this.openModuleSheet(w);
            break;
         default:
            break;
      }
   }

   // ---------------------------------------------------------------------------------------------
   // The bar settings sheet
   // ---------------------------------------------------------------------------------------------

   private void openBarSheet() {
      this.barSheetOpen = true;
      this.barSheetTab = 0;
      this.closeModuleSheet();
      this.sheetActiveSlider = null;
      this.sheetEditingValue = null;
      this.sheetDragX = -1.0F;
      this.sheetTop = -1.0F;
      this.sheetDragging = false;
   }

   private void closeBarSheet() {
      // Several callers fire this unconditionally (a CLICKGUI click closes any open sheet).
      if (!this.barSheetOpen) {
         return;
      }
      // Every edit is already applied; flush any debounced bar save so the final value lands on disk.
      VisualsConfigFile.flushBarSaves();
      this.barSheetOpen = false;
      this.sheetActiveSlider = null;
      this.sheetActiveTrack = null;
      this.sheetEditingValue = null;
   }

   /** Remembers the currently applied bar settings, the point Restablecer rolls the preview back to. */
   private void captureSheetSnapshot() {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      if (cg == null) {
         return;
      }
      this.sheetSnapshot[0] = cg.barGlassOpacity.getValue();
      this.sheetSnapshot[1] = cg.barGlassDarkness.getValue();
      this.sheetSnapshot[2] = cg.barBlurIntensity.getValue();
      this.sheetSnapshot[3] = cg.barCornerRadius.getValue();
      this.sheetSnapshot[4] = cg.barOutlineOpacity.getValue();
      this.sheetSnapshotBool[0] = cg.barTintedGlass.getValue();
      this.sheetSnapshotBool[1] = cg.barOutline.getValue();
      this.sheetSnapshotValid = true;
   }

   /** Discards the live preview in memory: the bar snaps back to the last applied settings (nothing saved). */
   private void resetSheetChanges() {
      if (!this.sheetSnapshotValid) {
         return;
      }
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      if (cg == null) {
         return;
      }
      cg.barGlassOpacity.setValue(this.sheetSnapshot[0]);
      cg.barGlassDarkness.setValue(this.sheetSnapshot[1]);
      cg.barBlurIntensity.setValue(this.sheetSnapshot[2]);
      cg.barCornerRadius.setValue(this.sheetSnapshot[3]);
      cg.barOutlineOpacity.setValue(this.sheetSnapshot[4]);
      cg.barTintedGlass.setValue(this.sheetSnapshotBool[0]);
      cg.barOutline.setValue(this.sheetSnapshotBool[1]);
      this.sheetApplyFlash = 0.0F;
   }

   /** Persists the live preview and makes it the new rollback point. */
   private void applySheetChanges() {
      VisualsConfigFile.setDeferBarSaves(false);
      VisualsConfigFile.saveNow();
      VisualsConfigFile.setDeferBarSaves(true);
      this.captureSheetSnapshot();
      this.sheetApplyFlash = 1.0F;
   }

   private void drawBarSheet(int mouseX, int mouseY) {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      float a = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.barSheetAnim));
      if (a <= 0.01F) {
         return;
      }
      float mu = this.sheetU;
      float slideDir = this.sheetX + this.sheetW * 0.5F < (float)this.width * 0.5F ? -1.0F : 1.0F;
      float slide = (1.0F - a) * 30.0F * mu * slideDir;
      float x = this.sheetX + slide;
      float y = this.sheetY;
      float w = this.sheetW;
      float h = this.sheetH;
      float pad = SHEET_PAD * mu;
      float radius = 14.0F * mu;
      int accent = UiTheme.accentColor();
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();

      // One material with the launcher's own glass: same tint, outline opacity and blur.
      LauncherBar.drawQuickPanelGlass(x, y, w, h, radius, a);

      this.sheetCursorLight = UiAnimation.smooth(this.sheetCursorLight,
         RenderUtil.isHovered(x, y, w, h, mouseX, mouseY) ? 1.0F : 0.0F, 9.0F);
      if (this.sheetCursorLight > 0.01F) {
         float lx = Math.max(x + radius, Math.min(x + w - radius, (float)mouseX));
         float ly = Math.max(y + radius, Math.min(y + h - radius, (float)mouseY));
         GlassRenderer.drawRadialGlow(x, y, w, h, radius, lx, ly, w * 0.24F, h * 0.30F, 2.2F, 2.2F,
            this.fade(0xFFFFFFFF, 0.10F * this.sheetCursorLight * a));
      }

      float inX = x + pad;
      float inW = w - pad * 2.0F;
      float headerH = SHEET_HEADER_H * mu;
      float headerCy = y + headerH * 0.5F;

      // Header: crisp grab handle, title and close disc.
      float dotR = 1.5F * mu;
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 2; col++) {
            GlassRenderer.drawCircle(inX + dotR + (float)col * 4.6F * mu,
               headerCy - 4.6F * mu + (float)row * 4.6F * mu, dotR, this.fade(0x8CFFFFFF, a));
         }
      }
      if (bold != null) {
         bold.drawStringAtSize("Bar", inX + 15.0F * mu,
            headerCy - textHeight(bold, 13.0F * mu) * 0.5F, 13.0F * mu,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      this.sheetCloseCx = x + w - pad - this.sheetCloseR;
      this.sheetCloseCy = headerCy;
      boolean closeHov = this.hoverCircle(mouseX, mouseY, this.sheetCloseCx, this.sheetCloseCy, this.sheetCloseR);
      if (closeHov) {
         this.sheetTooltip = "Close the sheet.";
         this.sheetHoverId = "sheet.close";
      } else if (RenderUtil.isHovered(this.sheetX, this.sheetY, this.sheetW, headerH, mouseX, mouseY)) {
         this.sheetTooltip = "Drag the header to move the sheet.";
         this.sheetHoverId = "sheet.drag";
      }
      float cp = UiAnimation.clamp01(UiTheme.smoothState("qm.sheet.close", closeHov ? 1.0F : 0.0F));
      // Bare close glyph: no disc, no outline, just a larger X that brightens on hover.
      LucideIcon.CLOSE.drawCentered(this.sheetCloseCx, this.sheetCloseCy, this.sheetCloseR * 1.85F,
         this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, cp), a), false);

      float dividerY = y + headerH;

      // Underline tabs: a plain label row, a full-width hairline under it and an accent underline under the
      // active tab - the exact treatment of the reference sheet.
      float tabsTop = dividerY + SHEET_TAB_GAP * mu;
      float labelSize = 11.5F * mu;
      float labelH = textHeight(body, labelSize);
      float underlineY = tabsTop + labelH + 6.0F * mu;
      float tabGap = 20.0F * mu;
      this.sheetTabRects.clear();
      String[] tabNames = new String[] { "Glass", "Shape" };
      GlassRenderer.drawSeparator(inX, underlineY, x + w - pad, underlineY, 0.75F,
         this.fade(UiTheme.withAlpha(accent, 130), a));
      float tabX = inX;
      for (int i = 0; i < tabNames.length; i++) {
         boolean selected = i == this.barSheetTab;
         float tw = textWidth(body, tabNames[i], labelSize);
         boolean hov = RenderUtil.isHovered(tabX - 6.0F * mu, tabsTop, tw + 12.0F * mu, labelH + 10.0F * mu,
            mouseX, mouseY);
         if (hov) {
            this.sheetTooltip = i == 0
               ? "Bar glass: opacity, darkness, blur and tint."
               : "Bar shape: rounding and outline.";
            this.sheetHoverId = "tab:" + i;
         }
         float hs = UiTheme.smoothState("qm.sheettabh." + i, hov ? 1.0F : 0.0F);
         float sel = UiTheme.smoothState("qm.sheettabsel." + i, selected ? 1.0F : 0.0F);
         if (body != null) {
            int fg = selected ? UiTheme.primaryTextColor()
               : UiTheme.lerpArgb(UiTheme.mutedTextColor(), UiTheme.secondaryTextColor(), hs);
            body.drawStringAtSize(tabNames[i], tabX, tabsTop, labelSize, this.fade(fg, a), false);
         }
         if (sel > 0.01F) {
            GlassRenderer.drawRoundedRect(tabX - 4.0F * mu, underlineY - 1.0F * mu, tw + 8.0F * mu, 2.0F * mu,
               1.0F * mu, this.fade(accent, sel * a));
         }
         this.sheetTabRects.add(new float[]{tabX - 6.0F * mu, tabsTop, tw + 12.0F * mu, labelH + 10.0F * mu, (float)i});
         tabX += tw + tabGap;
      }

      this.sheetSliderRects.clear();
      this.sheetSliderValues.clear();
      this.sheetSliderBounds.clear();
      this.sheetToggleRects.clear();
      this.sheetToggleValues.clear();
      this.sheetChipRects.clear();
      this.sheetChipValues.clear();
      this.sheetChipBounds.clear();
      this.sheetKebabRects.clear();
      this.sheetKebabSettings.clear();

      if (cg == null) {
         if (body != null) {
            body.drawStringAtSize("Unavailable", inX, tabsTop + SHEET_TAB_BAND * mu, 11.0F * mu,
               this.fade(UiTheme.mutedTextColor(), a), false);
         }
         return;
      }

      // A single card holds every row of the tab, separated by hairline dividers - like the reference sheet.
      // Its height is read back from the animated panel height, so card and panel can never disagree while
      // the Forma tab's outline slider unfolds.
      int baseSliders = this.barSheetTab == 0 ? 4 : 1;
      float fixedTop = headerH + SHEET_TAB_GAP * mu + SHEET_TAB_BAND * mu;
      float fixedBottom = SHEET_BOTTOM_PAD * mu; // no action bar: edits are applied live
      float cardY = y + fixedTop;
      float cardH = Math.max(1.0F, this.sheetH - fixedTop - fixedBottom);
      float extra = UiAnimation.clamp01(
         (cardH - this.sheetCardHeight(mu, baseSliders, this.barSheetTab == 0 ? 2 : 1))
            / Math.max(1.0F, SHEET_ROW_SLIDER * mu));
      this.drawSheetCard(inX, cardY, inW, cardH, mu, a);

      float rowH = SHEET_ROW_SLIDER * mu;
      float rowY = cardY + SHEET_CARD_PAD_V * mu;
      float divInset = 12.0F * mu;

      if (this.barSheetTab == 0) {
         rowY = this.drawSheetSlider(inX, rowY, inW, mu, a, rowH, "Glass opacity",
            "Clarity of the bar's tint.", cg.barGlassOpacity, 0.0, 100.0);
         this.drawSheetDivider(inX, rowY, inW, divInset, mu, a);
         rowY = this.drawSheetSlider(inX, rowY, inW, mu, a, rowH, "Darkness",
            "Darkens the glass tint.", cg.barGlassDarkness, 0.0, 100.0);
         this.drawSheetDivider(inX, rowY, inW, divInset, mu, a);
         rowY = this.drawSheetSlider(inX, rowY, inW, mu, a, rowH, "Blur",
            "Radius of the bar's blur.", cg.barBlurIntensity, 0.0, 30.0);
         this.drawSheetDivider(inX, rowY, inW, divInset, mu, a);
         rowY = this.drawSheetToggle(inX, rowY, inW, mu, a, "Tinted glass",
            "Tints the glass with theme.", cg.barTintedGlass);
         this.drawSheetDivider(inX, rowY, inW, divInset, mu, a);
         rowY = this.drawSheetToggle(inX, rowY, inW, mu, a, "Blur background",
            "Blurs what's behind the menu.", cg.menuBackdropBlur);
         this.drawSheetDivider(inX, rowY, inW, divInset, mu, a);
         rowY = this.drawSheetSlider(inX, rowY, inW, mu, a, rowH, "Background blur",
            "Strength of the world blur.", cg.menuBackdropBlurIntensity, 0.0, 30.0);
      } else {
         rowY = this.drawSheetSlider(inX, rowY, inW, mu, a, rowH, "Rounding",
            "Roundness of the bar's corners.", cg.barCornerRadius, 0.0, 100.0);
         this.drawSheetDivider(inX, rowY, inW, divInset, mu, a);
         rowY = this.drawSheetToggle(inX, rowY, inW, mu, a, "Outline",
            "Draws the outline with the theme colour.", cg.barOutline);
         // Fold-out intensity slider, revealed while the Outline switch is on.
         if (extra > 0.01F) {
            this.drawSheetDivider(inX, rowY, inW, divInset, mu, a);
            this.drawSheetSlider(inX, rowY, inW, mu, a * extra, rowH * extra, "Intensity",
               null, cg.barOutlineOpacity, 0.0, 100.0);
         }
      }

   }

   /** The shared neutral glass card (used by both the settings block and the actions block). */
   private void drawSheetCard(float cx, float cy, float cw, float ch, float mu, float a) {
      int accent = UiTheme.accentColor();
      float cr = Math.min(12.0F * mu, UiTheme.cardRadius() * mu);
      GlassRenderer.drawSoftShadow(cx, cy + 1.0F, cw, ch, cr, 7.0F, 2.0F, this.fade(0x3A03040A, a));
      // Neutral dark glass (no Client Colour tint). Same dark tone as before, just MORE transparent.
      int neutral = UiTheme.glassNeutralRgb(Math.min(1.0F, UiTheme.glassDarkness() + 0.06F));
      int top = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFFFFFFFF, 0.04F), 148);
      int bot = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFF05050B, 0.28F), 176);
      GlassRenderer.drawRoundedGradientBox(cx, cy, cw, ch, cr,
         this.fade(top, a), this.fade(bot, a),
         this.fade(UiTheme.withAlpha(accent, 90), a), 1.0F, 0.0F);
   }

   /**
    * The two sheet actions as in the reference: the caption "Restablecer &amp; Aplicar" (with the ampersand
    * in the accent) sitting to the left of one glass capsule that holds both icon segments, split by a
    * divider - reset on the left, apply on the right.
    */
   private void drawSheetActions(float x, float y, float w, float mu, float a, int mouseX, int mouseY) {
      InterFontUtil bold = FontManager.interBold;
      int accent = UiTheme.accentColor();
      float hgt = SHEET_ACTION_H * mu;
      float r = Math.min(6.0F * mu, hgt * 0.5F);
      float segW = hgt;
      float capW = segW * 2.0F;
      float labelSize = 10.5F * mu;
      float icy = y + hgt * 0.5F;

      String l1 = "Restablecer";
      String amp = " & ";
      String l2 = "Aplicar";
      float w1 = bold != null ? textWidth(bold, l1, labelSize) : 0.0F;
      float wa = bold != null ? textWidth(bold, amp, labelSize) : 0.0F;
      float w2 = bold != null ? textWidth(bold, l2, labelSize) : 0.0F;
      float edge = 13.0F * mu;
      float startX = x + edge;                  // caption pinned to the LEFT of the card
      float capX = x + w - edge - capW;         // capsule pinned to the RIGHT

      // Caption, right-aligned with the capsule; the whole caption (including the "&") is white.
      if (bold != null) {
         float lx = startX;
         float ly = icy - textHeight(bold, labelSize) * 0.5F;
         bold.drawStringAtSize(l1, lx, ly, labelSize, this.fade(UiTheme.primaryTextColor(), a), false);
         lx += w1;
         bold.drawStringAtSize(amp, lx, ly, labelSize, this.fade(UiTheme.primaryTextColor(), a), false);
         lx += wa;
         bold.drawStringAtSize(l2, lx, ly, labelSize, this.fade(UiTheme.primaryTextColor(), a), false);
      }

      // One glass capsule, two icon segments; both share the SAME (white) hover feedback.
      boolean resetHov = RenderUtil.isHovered(capX, y, segW, hgt, mouseX, mouseY);
      boolean applyHov = RenderUtil.isHovered(capX + segW, y, segW, hgt, mouseX, mouseY);
      if (resetHov) {
         this.sheetTooltip = "Restablece la barra a los últimos valores aplicados.";
         this.sheetHoverId = "sheet.reset";
      }
      if (applyHov) {
         this.sheetTooltip = "Aplica y guarda los cambios de la barra.";
         this.sheetHoverId = "sheet.apply";
      }
      float rh = UiTheme.smoothState("qm.sheet.reset.h", resetHov ? 1.0F : 0.0F);
      float ph = UiTheme.smoothState("qm.sheet.apply.h", applyHov ? 1.0F : 0.0F);
      this.sheetApplyFlash = UiAnimation.smooth(this.sheetApplyFlash, 0.0F, 3.5F);
      float lit = Math.max(ph, this.sheetApplyFlash);

      LauncherBar.drawQuickPanelGlass(capX, y, capW, hgt, r, a);
      if (rh > 0.01F) {
         GlassRenderer.drawRoundedBox(capX, y, segW, hgt, r, 0.0F, 0.0F, r,
            this.fade(0xFFFFFFFF, 0.16F * rh * a), 0, 0.0F);
      }
      if (lit > 0.01F) {
         GlassRenderer.drawRoundedBox(capX + segW, y, segW, hgt, 0.0F, r, r, 0.0F,
            this.fade(0xFFFFFFFF, 0.16F * lit * a), 0, 0.0F);
      }
      // Divider between the two segments.
      GlassRenderer.drawSeparator(capX + segW, y + hgt * 0.22F, capX + segW, y + hgt * 0.78F, 1.0F,
         this.fade(UiTheme.withAlpha(accent, 150), a));

      LucideIcon.ROTATE_CCW.drawCentered(capX + segW * 0.5F, icy, hgt * 0.44F,
         this.fade(0xFFFFFFFF, a), false);
      LucideIcon.CHECK.drawCentered(capX + segW * 1.5F, icy, hgt * 0.46F,
         this.fade(0xFFFFFFFF, a), false);

      this.sheetResetRect = new float[]{capX, y, segW, hgt};
      this.sheetApplyRect = new float[]{capX + segW, y, segW, hgt};
   }

   private void drawSheetDivider(float x, float y, float w, float inset, float mu, float a) {
      // Snap to a whole pixel row: a fractional separator position is what made some lines render a hair
      // thicker than others while the list scrolled.
      float yy = Math.round(y) + 0.5F;
      GlassRenderer.drawSeparator(x + inset, yy, x + w - inset, yy, 1.0F,
         this.fade(UiTheme.withAlpha(UiTheme.accentColor(), 120), a));
   }

   private float drawSheetSlider(float x, float y, float w, float mu, float a, float rowH,
         String title, String desc, DoubleValue value, double min, double max) {
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      float padX = 12.0F * mu;
      float titleSize = 10.5F * mu;
      float descSize = 8.5F * mu;
      float titleH = textHeight(bold, titleSize);
      boolean hasDesc = desc != null && !desc.isEmpty();
      float cy = y + rowH * 0.5F;

      // Two-line label on the left of the row. Its width stops at the control column so a long caption
      // can never slide under the rail or the numeric chip.
      float labelMaxW = Math.max(40.0F, w * 0.46F - padX - 8.0F * mu);
      if (bold != null) {
         float ly = hasDesc ? y + 8.0F * mu : cy - titleH * 0.5F;
         bold.drawStringAtSize(truncate(bold, title, titleSize, labelMaxW), x + padX, ly, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      if (hasDesc && body != null) {
         float dy = y + 8.0F * mu + titleH + 2.0F * mu;
         body.drawStringAtSize(truncate(body, desc, descSize, labelMaxW), x + padX, dy, descSize,
            this.fade(UiTheme.mutedTextColor(), a), false);
      }

      // Control column: glass rail + accent fill + thumb, with the deep glass numeric chip at the right.
      // The whole control is centred on the row so sliders and switches share one rhythm.
      float controlH = 18.0F * mu;
      float controlY = cy - controlH * 0.5F;
      float chipW = 46.0F * mu;
      float chipH = 18.0F * mu;
      float chipX = x + w - padX - 16.0F * mu - chipW;
      float chipY = cy - chipH * 0.5F;
      float trackX = x + w * 0.46F;
      float trackW = Math.max(24.0F * mu, chipX - 10.0F * mu - trackX);
      float barH = 5.0F * mu;
      float barY = controlY + controlH * 0.5F - barH * 0.5F;

      boolean trackHov = RenderUtil.isHovered(trackX - 5.0F * mu, controlY, trackW + 10.0F * mu, controlH,
         this.pointerX, this.pointerY);
      boolean dragging = this.sheetActiveSlider == value;
      float hh = UiTheme.smoothState("qm.sheetsl." + title, (trackHov || dragging) ? 1.0F : 0.0F);

      double val = value.getValue();
      float frac = UiAnimation.clamp01((float)((val - min) / (max - min == 0.0 ? 1.0 : max - min)));

      int railTop = UiTheme.glassRecessedFillArgb(hh, 0.0F, accent);
      int railAlpha = railTop >>> 24;
      GlassRenderer.drawRoundedGradientBox(trackX, barY, trackW, barH, barH * 0.5F,
         this.fade(railTop, a),
         this.fade(UiTheme.withAlpha(UiTheme.lerpArgb(railTop, UiTheme.glassRecessedDepthRgb(), 0.24F), railAlpha), a),
         this.fade(UiTheme.scaleAlpha(UiTheme.glassBorderFocusedOrHover(hh * 0.65F, accent), 0.42F), a),
         1.0F, 0.04F + hh * 0.05F);
      float fillW = Math.max(barH, trackW * frac);
      if (frac > 0.004F) {
         if (hh > 0.05F) {
            GlassRenderer.drawSoftShadow(trackX, barY, fillW, barH, barH * 0.5F, 5.5F, 0.0F,
               this.fade(UiTheme.withAlpha(accent, Math.round(70.0F * hh)), a));
         }
         GlassRenderer.drawRoundedGradientBox(trackX, barY, fillW, barH, barH * 0.5F,
            this.fade(UiTheme.withAlpha(UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.12F), 214), a),
            this.fade(UiTheme.withAlpha(UiTheme.accentSoftGlow(), 226), a), 0, 0.0F, 0.0F);
      }
      float knobX = trackX + frac * trackW;
      float knobR = 5.5F * mu;
      GlassRenderer.drawSoftShadow(knobX - knobR, barY + barH * 0.5F - knobR, knobR * 2.0F, knobR * 2.0F,
         knobR, 4.0F, 1.0F, this.fade(0x58020308, a));
      // Plain white knob: no accent ring, exactly like the reference.
      GlassRenderer.drawCircle(knobX, barY + barH * 0.5F, knobR, this.fade(0xFFFFFFFF, a));

      // Numeric chip: a deep glass well (same material pipeline as the rail). Click it to type a value.
      boolean chipHov = RenderUtil.isHovered(chipX, chipY, chipW, chipH, this.pointerX, this.pointerY);
      boolean chipEditing = this.sheetEditingValue == value;
      float chipR = Math.min(chipH * 0.5F, UiTheme.controlRadius() * mu);
      float chipHovT = UiTheme.smoothState("qm.sheetchip." + title, chipHov ? 1.0F : 0.0F);
      float chipFocT = UiTheme.smoothState("qm.sheetchipf." + title, chipEditing ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(chipX, chipY, chipW, chipH, chipR, chipHovT, chipFocT,
         this.pointerX, this.pointerY, this.fade(accent, a),
         chipEditing ? UiTheme.THICK_BORDER_THICKNESS : UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      if (body != null) {
         String s = chipEditing ? this.sheetEditBuffer : Integer.toString((int)Math.round(val));
         float fs = 10.0F * mu;
         float tw = textWidth(body, s, fs);
         float tx = chipX + (chipW - tw) * 0.5F;
         float ty = chipY + (chipH - textHeight(body, fs)) * 0.5F;
         body.drawStringAtSize(s, tx, ty, fs, this.fade(UiTheme.primaryTextColor(), a), false);
         if (chipEditing && (long)(this.editorAge * 2.0F) % 2L == 0L) {
            GlassRenderer.drawRoundedRect(tx + tw + 1.5F * mu, chipY + chipH * 0.24F, 1.0F * mu, chipH * 0.52F,
               0.5F * mu, this.fade(accent, a));
         }
      }

      this.sheetSliderRects.add(new float[]{trackX, barY, trackW, barH});
      this.sheetSliderValues.add(value);
      this.sheetSliderBounds.add(new double[]{min, max});
      this.sheetChipRects.add(new float[]{chipX, chipY, chipW, chipH});
      this.sheetChipValues.add(value);
      this.sheetChipBounds.add(new double[]{min, max});
      if (RenderUtil.isHovered(x, y, w, rowH, this.pointerX, this.pointerY)) {
         if (hasDesc) {
            this.sheetTooltip = desc;
         }
         this.sheetHoverId = "sl:" + title;
      }
      this.drawKebabDots(x, w, mu, a, value, y + rowH * 0.5F, "Reset this setting to its default.");
      return y + rowH;
   }

   private float drawSheetToggle(float x, float y, float w, float mu, float a,
         String title, String desc, BooleanValue value) {
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      float padX = 12.0F * mu;
      float titleSize = 10.5F * mu;
      float descSize = 8.5F * mu;
      float titleH = textHeight(bold, titleSize);
      float rowH = SHEET_ROW_TOGGLE * mu;
      float cy = y + rowH * 0.5F;

      // Two-line label on the left, switch on the right, both sharing the row's vertical centre so a
      // toggle row reads exactly like a slider row.
      float labelMaxW = Math.max(40.0F, w * 0.46F - padX - 8.0F * mu);
      if (bold != null) {
         float ly = y + 8.0F * mu;
         bold.drawStringAtSize(truncate(bold, title, titleSize, labelMaxW), x + padX, ly, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      if (body != null && desc != null && !desc.isEmpty()) {
         float dy = y + 8.0F * mu + titleH + 2.0F * mu;
         body.drawStringAtSize(truncate(body, desc, descSize, labelMaxW), x + padX, dy, descSize,
            this.fade(UiTheme.mutedTextColor(), a), false);
      }

      float trackW = 30.0F * mu;
      float trackH = 16.0F * mu;
      float tx = x + w - padX - 16.0F * mu - trackW;
      float ty = cy - trackH * 0.5F;
      boolean hov = RenderUtil.isHovered(tx - 6.0F * mu, ty - 6.0F * mu, trackW + 12.0F * mu, trackH + 12.0F * mu,
         this.pointerX, this.pointerY);
      float anim = UiTheme.smoothState("qm.sheettog." + title, value.getValue() ? 1.0F : 0.0F);
      float hover = UiTheme.smoothState("qm.sheettogh." + title, hov ? 1.0F : 0.0F);

      int offTop = UiTheme.lerpArgb(0xFF6E7789, 0xFF828C9E, hover);
      int offBot = UiTheme.lerpArgb(0xFF555D6D, 0xFF6A7486, hover);
      int onTop = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.18F);
      int onBot = UiTheme.lerpArgb(accent, 0xFF07050E, 0.30F);
      int trackTop = UiTheme.lerpArgb(offTop, onTop, anim);
      int trackBot = UiTheme.lerpArgb(offBot, onBot, anim);
      int trackBorder = UiTheme.lerpArgb(UiTheme.GLASS_BORDER_STRONG,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), anim);
      if (anim > 0.04F) {
         GlassRenderer.drawSoftShadow(tx, ty, trackW, trackH, trackH * 0.5F, 6.0F, 0.0F,
            this.fade(UiTheme.withAlpha(accent, Math.round(64.0F * anim)), a));
      }
      GlassRenderer.drawRoundedGradientBox(tx, ty, trackW, trackH, trackH * 0.5F,
         this.fade(trackTop, a), this.fade(trackBot, a), this.fade(trackBorder, a), 1.0F, 0.06F);

      float knobD = trackH - 4.0F * mu;
      float knobR = knobD * 0.5F;
      float minX = tx + 2.0F * mu + knobR;
      float maxX = tx + trackW - 2.0F * mu - knobR;
      float knobX = minX + (maxX - minX) * anim;
      float knobCy = ty + trackH * 0.5F;
      GlassRenderer.drawSoftShadow(knobX - knobR, knobCy - knobR, knobD, knobD, knobR, 3.0F, 1.0F,
         this.fade(0x66000000, a));
      // Plain white knob, no accent ring.
      GlassRenderer.drawCircle(knobX, knobCy, knobR, this.fade(0xFFFFFFFF, a));

      this.sheetToggleRects.add(new float[]{tx - 6.0F * mu, ty - 6.0F * mu, trackW + 12.0F * mu, trackH + 12.0F * mu});
      this.sheetToggleValues.add(value);
      if (RenderUtil.isHovered(x, y, w, rowH, this.pointerX, this.pointerY)) {
         if (desc != null && !desc.isEmpty()) {
            this.sheetTooltip = desc;
         }
         this.sheetHoverId = "tg:" + title;
      }
      this.drawKebabDots(x, w, mu, a, value, y + rowH * 0.5F, "Reset this setting to its default.");
      return y + rowH;
   }

   // ---------------------------------------------------------------------------------------------
   // The module settings sheet
   // ---------------------------------------------------------------------------------------------

   /** Opens the settings sheet for one HUD element: the launcher rises to the top and the sheet appears. */
   private void openModuleSheet(HudEditorKit.Widget w) {
      if (w == null || w.module == null) {
         return;
      }
      this.prepareModuleSheet(w.module);
      this.modWidget = w;
      this.modModule = null;
      this.selectedWidget = w;
      this.playSheetClick();
   }

   /** Opens the same sheet for any module (Modules browser right-click on a non-HUD module). */
   private void openModuleSheet(Module module) {
      if (module == null) {
         return;
      }
      this.prepareModuleSheet(module);
      this.playSheetClick();
   }

   private void prepareModuleSheet(Module module) {
      if (this.hasModuleSheet()) {
         this.closeModuleSheet();
      }
      this.closeBarSheet();
      this.modWidget = null;
      this.modModule = module;
      this.selectedWidget = null;
      this.draggingWidget = null;
      this.resizingWidget = null;
      this.modAnim = 0.0F;
      this.modH = 0.0F;
      this.modScroll = 0.0F;
      this.modClosing = false;
      this.modTab = 0;
      this.modDragX = Float.NaN;
      this.modDragY = Float.NaN;
      this.modColorOpen = null;
      this.modDropdownOpen = null;
      this.modActiveSlider = null;
      this.modActiveTrack = null;
      this.modActiveColor = null;
      this.modActiveChannel = -1;
      this.sheetActiveSlider = null;
      this.sheetActiveTrack = null;
   }

   private void openModuleSheetFromBrowser(Module module) {
      if (module == null) {
         return;
      }
      this.browser.closeImmediate();
      for (int i = 0; i < this.hudWidgets.size(); i++) {
         HudEditorKit.Widget widget = this.hudWidgets.get(i);
         if (widget != null && widget.module == module) {
            this.openModuleSheet(widget);
            return;
         }
      }
      this.openModuleSheet(module);
   }

   private void closeModuleSheet() {
      if (!this.hasModuleSheet() || this.modClosing) {
         return;
      }
      // Every edit is already applied and autosaved, so closing just dismisses the panel. The element is kept
      // so the sheet can animate out; drawScreen clears it once the envelope reaches zero.
      this.modClosing = true;
      this.modColorOpen = null;
      this.modActiveSlider = null;
      this.modActiveTrack = null;
      this.modActiveColor = null;
      this.modActiveChannel = -1;
      this.sheetActiveSlider = null;
      this.sheetActiveTrack = null;
      this.sheetEditingValue = null;
      this.modDragging = false;
      this.modScroll = 0.0F;
      this.modColorPopup = null;
      this.modColorPopupSetting = null;
      this.modDropdownOpen = null;
   }

   /** Remembers every setting value of the open module, the point Restablecer and close-away roll back to. */
   private void captureModuleSnapshot() {
      this.modSnapshotSettings.clear();
      this.modSnapshotValues.clear();
      Module sheetModule = this.currentSheetModule();
      if (sheetModule == null) {
         this.modSnapshotValid = false;
         return;
      }
      List<Setting> all = new ArrayList<Setting>();
      this.collectSettings(sheetModule, all);
      for (int i = 0; i < all.size(); i++) {
         Setting s = all.get(i);
         if (s instanceof DoubleValue) {
            this.modSnapshotSettings.add(s);
            this.modSnapshotValues.add(((DoubleValue)s).getValue());
         } else if (s instanceof BooleanValue) {
            this.modSnapshotSettings.add(s);
            this.modSnapshotValues.add(((BooleanValue)s).getValue());
         } else if (s instanceof StringValue) {
            this.modSnapshotSettings.add(s);
            this.modSnapshotValues.add(((StringValue)s).getSelectedValue());
         } else if (s instanceof ColorSetting) {
            this.modSnapshotSettings.add(s);
            this.modSnapshotValues.add(((ColorSetting)s).getPrimaryColor());
         }
      }
      this.modSnapshotValid = true;
   }

   private void restoreModuleSnapshot() {
      if (!this.modSnapshotValid) {
         return;
      }
      for (int i = 0; i < this.modSnapshotSettings.size(); i++) {
         Setting s = this.modSnapshotSettings.get(i);
         Object v = this.modSnapshotValues.get(i);
         if (s instanceof DoubleValue && v instanceof Double) {
            ((DoubleValue)s).setValue((Double)v);
         } else if (s instanceof BooleanValue && v instanceof Boolean) {
            ((BooleanValue)s).setValue((Boolean)v);
         } else if (s instanceof StringValue && v instanceof String) {
            ((StringValue)s).setSelectedValue((String)v);
         } else if (s instanceof ColorSetting && v instanceof Color) {
            ((ColorSetting)s).setPrimaryColor((Color)v);
         }
      }
      this.sheetApplyFlash = 0.0F;
   }

   /** Persists the live preview and rebaselines the rollback point. */
   private void applyModuleChanges() {
      Augustus.getInstance().getConfigManager().saveAllAsync();
      this.captureModuleSnapshot();
      this.sheetApplyFlash = 1.0F;
   }

   /** Draws the module sheet: header, a scrollable compact settings card and the shared action row. */
   private void drawModuleSheetLegacy(int mouseX, int mouseY) {
      Module sheetModule = this.currentSheetModule();
      if (sheetModule == null) {
         return;
      }
      String sheetTitle = this.modWidget != null ? this.modWidget.label : sheetModule.getGuiTitle();
      String sheetHint = this.modWidget != null ? this.modWidget.hint
         : (sheetModule.getDescription() == null ? "" : summarize(sheetModule.getDescription()));
      float a = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.modAnim));
      if (a <= 0.01F) {
         return;
      }
      float u = this.modU;
      float slideDir = this.modX + this.modW * 0.5F < (float)this.width * 0.5F ? -1.0F : 1.0F;
      float slide = (1.0F - a) * 30.0F * u * slideDir;
      float x = this.modX + slide;
      float y = this.modY;
      float w = this.modW;
      float h = this.modH;
      float pad = SHEET_PAD * u;
      float radius = 14.0F * u;
      int accent = UiTheme.accentColor();
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();

      LauncherBar.drawQuickPanelGlass(x, y, w, h, radius, a);

      float headerH = MOD_HEADER_H * u;
      float headerCy = y + headerH * 0.5F;
      float titleSize = 13.0F * u;
      float subSize = 8.5F * u;
      float titleH = textHeight(bold, titleSize);
      float subH = textHeight(body, subSize);
      float blockH = titleH + subH + 3.0F * u;
      float ty = headerCy - blockH * 0.5F;
      if (bold != null) {
         bold.drawStringAtSize(sheetTitle, x + pad, ty, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      if (body != null) {
         body.drawStringAtSize(sheetHint, x + pad, ty + titleH + 3.0F * u, subSize,
            this.fade(UiTheme.mutedTextColor(), a), false);
      }

      // Close disc (its own hit test uses the laid-out centre, set in layout).
      float closeCx = x + w - pad - this.modCloseR;
      boolean closeHov = this.hoverCircle(mouseX, mouseY, closeCx, headerCy, this.modCloseR);
      if (closeHov) {
         this.sheetTooltip = "Close the sheet.";
         this.sheetHoverId = "mod.close";
      } else if (RenderUtil.isHovered(x, y, w, headerH, mouseX, mouseY)) {
         this.sheetTooltip = "Drag the header to move the sheet.";
         this.sheetHoverId = "mod.drag";
      }
      float cp = UiAnimation.clamp01(UiTheme.smoothState("qm.mod.close", closeHov ? 1.0F : 0.0F));
      GlassRenderer.drawCircle(closeCx, headerCy, this.modCloseR,
         this.fade(UiTheme.withAlpha(0xFFFFFFFF, Math.round(12.0F + 20.0F * cp)), a),
         this.fade(UiTheme.withAlpha(accent, Math.round(150.0F + 80.0F * cp)), a), 1.0F);
      LucideIcon.CLOSE.drawCentered(closeCx, headerCy, this.modCloseR * 0.92F,
         this.fade(UiTheme.lerpArgb(UiTheme.secondaryTextColor(), 0xFFFFFFFF, cp), a), false);

      float cardX = x + pad;
      float cardW = w - pad * 2.0F;
      float cardTop = this.modCardTop;
      float cardBottom = this.modCardBottom;
      this.drawSheetCard(cardX, cardTop, cardW, Math.max(1.0F, cardBottom - cardTop), u, a);

      this.clearModuleRowRects();

      float rowH = MOD_ROW_H * u;
      float rowY = cardTop + MOD_CARD_PAD_V * u - this.modScroll;
      Minecraft mcSf = Minecraft.getMinecraft();
      float sf = mcSf != null && this.height > 0 ? (float)mcSf.displayHeight / (float)this.height : 1.0F;
      GlassRenderer.pushVerticalScissor(cardTop * sf, cardBottom * sf);
      try {
         boolean first = true;
         for (int i = 0; i < this.modRows.size(); i++) {
            Setting s = this.modRows.get(i);
            if (!first) {
               this.drawSheetDivider(cardX, rowY, cardW, 12.0F * u, u, a);
            }
            first = false;
            if (s instanceof DoubleValue) {
               this.drawModSlider(cardX, rowY, cardW, u, a, s.getFormattedDisplayName(), s.getDescription(),
                  (DoubleValue)s, ((DoubleValue)s).getMinValue(), ((DoubleValue)s).getMaxValue());
            } else if (s instanceof BooleanValue) {
               this.drawModToggle(cardX, rowY, cardW, u, a, s.getFormattedDisplayName(), s.getDescription(),
                  (BooleanValue)s);
            } else if (s instanceof StringValue) {
               this.drawModChoice(cardX, rowY, cardW, u, a, s.getFormattedDisplayName(), s.getDescription(),
                  (StringValue)s);
            } else if (s instanceof ColorSetting) {
               this.drawModColor(cardX, rowY, cardW, u, a, s.getFormattedDisplayName(), (ColorSetting)s);
            } else if (s instanceof SettingGroup) {
               this.drawModGroupHeader(cardX, rowY, cardW, u, a, ((SettingGroup)s).getFormattedDisplayName());
            }
            rowY += rowH;
         }
      } finally {
         GlassRenderer.popScissor();
      }

      // Scroll indicator, only when the content actually overflows.
      float viewH = Math.max(1.0F, cardBottom - cardTop);
      if (this.modContentH > viewH + 0.5F) {
         float trackH = viewH - 8.0F * u;
         float thumbH = Math.max(18.0F * u, trackH * (viewH / this.modContentH));
         float maxScroll = this.modContentH - viewH;
         float frac = maxScroll <= 0.0F ? 0.0F : UiAnimation.clamp01(this.modScroll / maxScroll);
         float thumbY = cardTop + 4.0F * u + frac * (trackH - thumbH);
         GlassRenderer.drawRoundedRect(x + w - pad - 2.5F * u, thumbY, 3.0F * u, thumbH, 1.5F * u,
            this.fade(UiTheme.withAlpha(0xFFFFFFFF, 90), a));
      }

      float actionCardH = (SHEET_ACTION_CARD_PAD_V * 2.0F + SHEET_ACTION_H) * u;
      float actionY = y + h - SHEET_BOTTOM_PAD * u - actionCardH;
      this.drawSheetCard(cardX, actionY, cardW, actionCardH, u, a);
      this.drawSheetActions(cardX, actionY + SHEET_ACTION_CARD_PAD_V * u, cardW, u, a, mouseX, mouseY);

      if (this.modColorOpen != null) {
         this.drawColorPopover(mouseX, mouseY, a);
      }
   }

   private void clearModuleRowRects() {
      this.sheetSliderRects.clear();
      this.sheetSliderValues.clear();
      this.sheetSliderBounds.clear();
      this.sheetToggleRects.clear();
      this.sheetToggleValues.clear();
      this.sheetChipRects.clear();
      this.sheetChipValues.clear();
      this.sheetChipBounds.clear();
      this.sheetChoiceRects.clear();
      this.sheetChoiceValues.clear();
      this.sheetColorRects.clear();
      this.sheetColorValues.clear();
      this.sheetColorSliderRects.clear();
      this.sheetColorSliderSettings.clear();
      this.sheetColorSliderChannel.clear();
      this.sheetDropdownRects.clear();
      this.sheetDropdownValues.clear();
      this.sheetDropdownOptions.clear();
      this.sheetDropdownIndex.clear();
      this.sheetSegRects.clear();
      this.sheetSegValues.clear();
      this.sheetSegOptions.clear();
      this.sheetSegIndex.clear();
      this.sheetSectionRects.clear();
      this.sheetSectionTitles.clear();
      this.sheetKebabRects.clear();
      this.sheetKebabSettings.clear();
   }

   private void drawModGroupHeader(float x, float y, float w, float u, float a, String title) {
      InterFontUtil bold = FontManager.interBold;
      float size = 9.0F * u;
      if (bold != null) {
         bold.drawStringAtSize(title, x + 12.0F * u, y + (MOD_ROW_H * u - textHeight(bold, size)) * 0.5F, size,
            this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, 0.25F), a), false);
      }
   }

   private float drawModSlider(float x, float y, float w, float u, float a, String title, String desc,
         DoubleValue value, double min, double max) {
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      float rowH = MOD_ROW_H * u;
      float padX = 12.0F * u;
      float titleSize = 10.0F * u;
      float cy = y + rowH * 0.5F;
      if (bold != null) {
         bold.drawStringAtSize(title, x + padX, cy - textHeight(bold, titleSize) * 0.5F, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }

      float chipW = 40.0F * u;
      float chipH = 16.0F * u;
      float chipX = x + w - padX - chipW;
      float chipY = cy - chipH * 0.5F;
      float trackX = x + w * 0.46F;
      float trackW = Math.max(20.0F * u, chipX - 9.0F * u - trackX);
      float barH = 5.0F * u;
      float barY = cy - barH * 0.5F;

      boolean trackHov = RenderUtil.isHovered(trackX - 5.0F * u, cy - 9.0F * u, trackW + 10.0F * u, 18.0F * u,
         this.pointerX, this.pointerY);
      boolean dragging = this.modActiveSlider == value;
      float hh = UiTheme.smoothState("qm.modsl." + title, (trackHov || dragging) ? 1.0F : 0.0F);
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
         if (hh > 0.05F) {
            GlassRenderer.drawSoftShadow(trackX, barY, fillW, barH, barH * 0.5F, 5.5F, 0.0F,
               this.fade(UiTheme.withAlpha(accent, Math.round(70.0F * hh)), a));
         }
         GlassRenderer.drawRoundedGradientBox(trackX, barY, fillW, barH, barH * 0.5F,
            this.fade(UiTheme.withAlpha(UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.12F), 214), a),
            this.fade(UiTheme.withAlpha(UiTheme.accentSoftGlow(), 226), a), 0, 0.0F, 0.0F);
      }
      float knobX = trackX + frac * trackW;
      float knobR = 5.0F * u;
      GlassRenderer.drawSoftShadow(knobX - knobR, barY + barH * 0.5F - knobR, knobR * 2.0F, knobR * 2.0F, knobR,
         4.0F, 1.0F, this.fade(0x58020308, a));
      GlassRenderer.drawCircle(knobX, barY + barH * 0.5F, knobR, this.fade(0xFFFFFFFF, a));

      boolean chipHov = RenderUtil.isHovered(chipX, chipY, chipW, chipH, this.pointerX, this.pointerY);
      boolean chipEditing = this.sheetEditingValue == value;
      float chipR = Math.min(chipH * 0.5F, UiTheme.controlRadius() * u);
      float chipHovT = UiTheme.smoothState("qm.modchip." + title, chipHov ? 1.0F : 0.0F);
      float chipFocT = UiTheme.smoothState("qm.modchipf." + title, chipEditing ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(chipX, chipY, chipW, chipH, chipR, chipHovT, chipFocT, this.pointerX,
         this.pointerY, this.fade(accent, a), chipEditing ? UiTheme.THICK_BORDER_THICKNESS : UiTheme.BORDER_THICKNESS,
         UiTheme.LEVEL_WELL_DEEP);
      if (body != null) {
         String s = chipEditing ? this.sheetEditBuffer : Integer.toString((int)Math.round(val));
         float fs = 9.5F * u;
         float tw = textWidth(body, s, fs);
         body.drawStringAtSize(s, chipX + (chipW - tw) * 0.5F, chipY + (chipH - textHeight(body, fs)) * 0.5F, fs,
            this.fade(UiTheme.primaryTextColor(), a), false);
         if (chipEditing && (long)(this.editorAge * 2.0F) % 2L == 0L) {
            GlassRenderer.drawRoundedRect(chipX + (chipW + tw) * 0.5F + 1.5F * u, chipY + chipH * 0.24F, 1.0F * u,
               chipH * 0.52F, 0.5F * u, this.fade(accent, a));
         }
      }

      this.sheetSliderRects.add(new float[]{trackX, barY, trackW, barH});
      this.sheetSliderValues.add(value);
      this.sheetSliderBounds.add(new double[]{min, max});
      this.sheetChipRects.add(new float[]{chipX, chipY, chipW, chipH});
      this.sheetChipValues.add(value);
      this.sheetChipBounds.add(new double[]{min, max});
      if (desc != null && !desc.isEmpty() && RenderUtil.isHovered(x, y, w, rowH, this.pointerX, this.pointerY)) {
         this.sheetTooltip = desc;
         this.sheetHoverId = "ml:" + title;
      }
      return y + rowH;
   }

   private float drawModToggle(float x, float y, float w, float u, float a, String title, String desc,
         BooleanValue value) {
      InterFontUtil bold = FontManager.interBold;
      int accent = UiTheme.accentColor();
      float rowH = MOD_ROW_H * u;
      float padX = 12.0F * u;
      float titleSize = 10.0F * u;
      float cy = y + rowH * 0.5F;
      if (bold != null) {
         bold.drawStringAtSize(title, x + padX, cy - textHeight(bold, titleSize) * 0.5F, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }

      float trackW = 28.0F * u;
      float trackH = 15.0F * u;
      float tx = x + w - padX - trackW;
      float tyy = cy - trackH * 0.5F;
      boolean hov = RenderUtil.isHovered(tx - 6.0F * u, tyy - 6.0F * u, trackW + 12.0F * u, trackH + 12.0F * u,
         this.pointerX, this.pointerY);
      float anim = UiTheme.smoothState("qm.modtog." + title, value.getValue() ? 1.0F : 0.0F);
      float hover = UiTheme.smoothState("qm.modtogh." + title, hov ? 1.0F : 0.0F);
      int offTop = UiTheme.lerpArgb(0xFF6E7789, 0xFF828C9E, hover);
      int offBot = UiTheme.lerpArgb(0xFF555D6D, 0xFF6A7486, hover);
      int onTop = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.18F);
      int onBot = UiTheme.lerpArgb(accent, 0xFF07050E, 0.30F);
      int trackTop = UiTheme.lerpArgb(offTop, onTop, anim);
      int trackBot = UiTheme.lerpArgb(offBot, onBot, anim);
      int trackBorder = UiTheme.lerpArgb(UiTheme.GLASS_BORDER_STRONG,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), anim);
      if (anim > 0.04F) {
         GlassRenderer.drawSoftShadow(tx, tyy, trackW, trackH, trackH * 0.5F, 6.0F, 0.0F,
            this.fade(UiTheme.withAlpha(accent, Math.round(64.0F * anim)), a));
      }
      GlassRenderer.drawRoundedGradientBox(tx, tyy, trackW, trackH, trackH * 0.5F, this.fade(trackTop, a),
         this.fade(trackBot, a), this.fade(trackBorder, a), 1.0F, 0.06F);
      float knobD = trackH - 4.0F * u;
      float knobR = knobD * 0.5F;
      float minX = tx + 2.0F * u + knobR;
      float maxX = tx + trackW - 2.0F * u - knobR;
      float knobX = minX + (maxX - minX) * anim;
      GlassRenderer.drawSoftShadow(knobX - knobR, cy - knobR, knobD, knobD, knobR, 3.0F, 1.0F,
         this.fade(0x66000000, a));
      GlassRenderer.drawCircle(knobX, cy, knobR, this.fade(0xFFFFFFFF, a));

      this.sheetToggleRects.add(new float[]{tx - 6.0F * u, tyy - 6.0F * u, trackW + 12.0F * u, trackH + 12.0F * u});
      this.sheetToggleValues.add(value);
      if (desc != null && !desc.isEmpty() && RenderUtil.isHovered(x, y, w, rowH, this.pointerX, this.pointerY)) {
         this.sheetTooltip = desc;
         this.sheetHoverId = "mt:" + title;
      }
      return y + rowH;
   }

   private float drawModChoice(float x, float y, float w, float u, float a, String title, String desc,
         StringValue value) {
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      float rowH = MOD_ROW_H * u;
      float padX = 12.0F * u;
      float titleSize = 10.0F * u;
      float cy = y + rowH * 0.5F;
      if (bold != null) {
         bold.drawStringAtSize(title, x + padX, cy - textHeight(bold, titleSize) * 0.5F, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      String sel = value.getSelectedValue() == null ? "" : value.getSelectedValue();
      float fs = 9.5F * u;
      float tw = body != null ? textWidth(body, sel, fs) : 40.0F;
      float pillW = Math.max(56.0F * u, tw + 22.0F * u);
      float pillH = 18.0F * u;
      float pillX = x + w - padX - pillW;
      float pillY = cy - pillH * 0.5F;
      boolean hov = RenderUtil.isHovered(pillX, pillY, pillW, pillH, this.pointerX, this.pointerY);
      float hh = UiTheme.smoothState("qm.modch." + title, hov ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(pillX, pillY, pillW, pillH, Math.min(pillH * 0.5F, UiTheme.controlRadius() * u),
         hh, 0.0F, this.pointerX, this.pointerY, this.fade(accent, a), UiTheme.BORDER_THICKNESS,
         UiTheme.LEVEL_WELL_DEEP);
      if (body != null) {
         body.drawStringAtSize(sel, pillX + (pillW - tw) * 0.5F, pillY + (pillH - textHeight(body, fs)) * 0.5F, fs,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      LucideIcon.CHEVRON_RIGHT.drawCentered(pillX + pillW - 8.0F * u, cy, 8.0F * u,
         this.fade(UiTheme.mutedTextColor(), a), false);
      this.sheetChoiceRects.add(new float[]{pillX, pillY, pillW, pillH});
      this.sheetChoiceValues.add(value);
      if (desc != null && !desc.isEmpty() && RenderUtil.isHovered(x, y, w, rowH, this.pointerX, this.pointerY)) {
         this.sheetTooltip = desc;
         this.sheetHoverId = "mc:" + title;
      }
      return y + rowH;
   }

   private float drawModColor(float x, float y, float w, float u, float a, String title, ColorSetting value) {
      InterFontUtil bold = FontManager.interBold;
      int accent = UiTheme.accentColor();
      float rowH = MOD_ROW_H * u;
      float padX = 12.0F * u;
      float titleSize = 10.0F * u;
      float cy = y + rowH * 0.5F;
      if (bold != null) {
         bold.drawStringAtSize(title, x + padX, cy - textHeight(bold, titleSize) * 0.5F, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      float swW = 40.0F * u;
      float swH = 16.0F * u;
      float swX = x + w - padX - swW;
      float swY = cy - swH * 0.5F;
      boolean hov = RenderUtil.isHovered(swX, swY, swW, swH, this.pointerX, this.pointerY);
      float hh = UiTheme.smoothState("qm.modcol." + title, hov ? 1.0F : 0.0F);
      Color c = value.getPrimaryColor();
      int argb = c == null ? 0xFFFFFFFF : c.getRGB();
      GlassRenderer.drawRoundedGradientBox(swX, swY, swW, swH, Math.min(swH * 0.5F, UiTheme.controlRadius() * u),
         this.fade(argb, a), this.fade(argb, a), this.fade(UiTheme.withAlpha(0xFFFFFFFF, 120 + (int)(100 * hh)), a),
         1.0F, 0.0F);
      this.sheetColorRects.add(new float[]{swX, swY, swW, swH});
      this.sheetColorValues.add(value);
      this.sheetHoverId = "mo:" + title;
      this.sheetTooltip = "Haz clic para editar R/G/B/A.";
      return y + rowH;
   }

   private void drawColorPopover(int mouseX, int mouseY, float a) {
      ColorSetting cs = this.modColorOpen;
      if (cs == null) {
         return;
      }
      float u = this.modU;
      float pw = 190.0F * u;
      float rowH = 24.0F * u;
      float ph = rowH * 4.0F + 16.0F * u;
      float px = this.modX + (this.modW - pw) * 0.5F;
      float py = this.modY + MOD_HEADER_H * u + 6.0F * u;
      this.modColorX = px;
      this.modColorY = py;
      this.modColorW = pw;
      this.modColorH = ph;
      this.drawSheetCard(px, py, pw, ph, u, a);
      Color base = cs.getPrimaryColor();
      int r = base == null ? 255 : base.getRed();
      int g = base == null ? 255 : base.getGreen();
      int b = base == null ? 255 : base.getBlue();
      int al = base == null ? 255 : base.getAlpha();
      int[] vals = new int[]{r, g, b, al};
      String[] labels = new String[]{"R", "G", "B", "A"};
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      for (int i = 0; i < 4; i++) {
         float ry = py + 8.0F * u + (float)i * rowH;
         float cy = ry + rowH * 0.5F;
         if (body != null) {
            body.drawStringAtSize(labels[i], px + 10.0F * u, cy - textHeight(body, 9.0F * u) * 0.5F, 9.0F * u,
               this.fade(UiTheme.secondaryTextColor(), a), false);
         }
         float trackX = px + 24.0F * u;
         float trackW = pw - 24.0F * u - 38.0F * u;
         float barH = 4.0F * u;
         float barY = cy - barH * 0.5F;
         float frac = vals[i] / 255.0F;
         GlassRenderer.drawRoundedGradientBox(trackX, barY, trackW, barH, barH * 0.5F,
            this.fade(0x40FFFFFF, a), this.fade(0x40FFFFFF, a), 0, 0.0F, 0.0F);
         GlassRenderer.drawRoundedGradientBox(trackX, barY, Math.max(barH, trackW * frac), barH, barH * 0.5F,
            this.fade(UiTheme.withAlpha(accent, 220), a), this.fade(UiTheme.withAlpha(UiTheme.accentSoftGlow(), 230), a),
            0, 0.0F, 0.0F);
         float knobR = 5.0F * u;
         GlassRenderer.drawCircle(trackX + frac * trackW, cy, knobR, this.fade(0xFFFFFFFF, a));
         if (body != null) {
            String s = Integer.toString(vals[i]);
            float fs = 9.0F * u;
            body.drawStringAtSize(s, px + pw - 30.0F * u, cy - textHeight(body, fs) * 0.5F, fs,
               this.fade(UiTheme.primaryTextColor(), a), false);
         }
         this.sheetColorSliderRects.add(new float[]{trackX, barY, trackW, barH});
         this.sheetColorSliderSettings.add(cs);
         this.sheetColorSliderChannel.add(i);
      }
   }

   /** Consumes a click while the module sheet is up: close, header drag, rows, actions, click-away. */
   private boolean handleModuleSheetClickLegacy(int mouseX, int mouseY) {
      float u = this.modU;
      if (this.hoverCircle(mouseX, mouseY, this.modCloseCx, this.modCloseCy, this.modCloseR)) {
         this.playSheetClick();
         this.closeModuleSheet();
         return true;
      }
      if (RenderUtil.isHovered(this.modX, this.modY, this.modW, MOD_HEADER_H * u, mouseX, mouseY)) {
         this.modDragging = true;
         this.modGrabDX = (float)mouseX - this.modX;
         this.modGrabDY = (float)mouseY - this.modY;
         this.modActiveSlider = null;
         this.modActiveTrack = null;
         this.playSheetClick();
         return true;
      }
      for (int i = 0; i < this.sheetColorSliderRects.size(); i++) {
         float[] r = this.sheetColorSliderRects.get(i);
         if (RenderUtil.isHovered(r[0] - 4.0F, r[1] - 8.0F, r[2] + 8.0F, r[3] + 16.0F, mouseX, mouseY)) {
            this.modActiveColor = this.sheetColorSliderSettings.get(i);
            this.modActiveChannel = this.sheetColorSliderChannel.get(i);
            this.modActiveTrack = r;
            this.applyModColorSlider(mouseX);
            this.playSheetClick();
            return true;
         }
      }
      for (int i = 0; i < this.sheetColorRects.size(); i++) {
         float[] r = this.sheetColorRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            ColorSetting cs = this.sheetColorValues.get(i);
            this.modColorOpen = this.modColorOpen == cs ? null : cs;
            this.playSheetClick();
            return true;
         }
      }
      if (this.modColorOpen != null
         && RenderUtil.isHovered(this.modColorX, this.modColorY, this.modColorW, this.modColorH, mouseX, mouseY)) {
         return true;
      }
      for (int i = 0; i < this.sheetChoiceRects.size(); i++) {
         float[] r = this.sheetChoiceRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
             StringValue sv = (StringValue)this.sheetChoiceValues.get(i);
            String[] opts = sv.getOptions();
            if (opts != null && opts.length > 0) {
               int idx = sv.getSelectedIndex();
               int next = mouseX < r[0] + r[2] * 0.5F
                  ? (idx - 1 + opts.length) % opts.length
                  : (idx + 1) % opts.length;
               sv.setSelectedValue(opts[next]);
            }
            return true;
         }
      }
      for (int i = 0; i < this.sheetChipRects.size(); i++) {
         float[] r = this.sheetChipRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            DoubleValue v = this.sheetChipValues.get(i);
            this.sheetEditingValue = v;
            this.sheetEditBuffer = Integer.toString((int)Math.round(v.getValue()));
            this.sheetEditMin = this.sheetChipBounds.get(i)[0];
            this.sheetEditMax = this.sheetChipBounds.get(i)[1];
            this.modActiveSlider = null;
            this.modActiveTrack = null;
            this.playSheetClick();
            return true;
         }
      }
      if (this.sheetEditingValue != null) {
         this.sheetEditingValue = null;
      }
      for (int i = 0; i < this.sheetToggleRects.size(); i++) {
         float[] r = this.sheetToggleRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            BooleanValue v = this.sheetToggleValues.get(i);
            v.setValue(!v.getValue());
            return true;
         }
      }
      for (int i = 0; i < this.sheetSliderRects.size(); i++) {
         float[] r = this.sheetSliderRects.get(i);
         if (RenderUtil.isHovered(r[0] - 6.0F, r[1] - 10.0F, r[2] + 12.0F, r[3] + 20.0F, mouseX, mouseY)) {
            this.playSheetClick();
            this.modActiveSlider = this.sheetSliderValues.get(i);
            this.modActiveTrack = r;
            this.modActiveMin = this.sheetSliderBounds.get(i)[0];
            this.modActiveMax = this.sheetSliderBounds.get(i)[1];
            this.applyModSlider(mouseX);
            return true;
         }
      }
      if (this.sheetResetRect != null && RenderUtil.isHovered(this.sheetResetRect[0], this.sheetResetRect[1],
            this.sheetResetRect[2], this.sheetResetRect[3], mouseX, mouseY)) {
         this.playSheetClick();
         this.restoreModuleSnapshot();
         this.showSheetToast("Configuración restablecida", true);
         return true;
      }
      if (this.sheetApplyRect != null && RenderUtil.isHovered(this.sheetApplyRect[0], this.sheetApplyRect[1],
            this.sheetApplyRect[2], this.sheetApplyRect[3], mouseX, mouseY)) {
         this.playSheetClick();
         this.applyModuleChanges();
         this.showSheetToast("Cambios aplicados correctamente", true);
         return true;
      }
      if (!RenderUtil.isHovered(this.modX, this.modY, this.modW, this.modH, mouseX, mouseY)) {
         // Clicks outside the sheet fall through to the editor so its elements stay movable; the sheet is
         // only dismissed with its close disc or Escape.
         return false;
      }
      return true;
   }

   private void applyModSlider(int mouseX) {
      if (this.modActiveSlider == null || this.modActiveTrack == null) {
         return;
      }
      float frac = UiAnimation.clamp01((mouseX - this.modActiveTrack[0]) / Math.max(1.0F, this.modActiveTrack[2]));
      this.modActiveSlider.setValue(this.modActiveMin + frac * (this.modActiveMax - this.modActiveMin));
   }

   private void applyModColorSlider(int mouseX) {
      if (this.modActiveColor == null || this.modActiveTrack == null || this.modActiveChannel < 0) {
         return;
      }
      float frac = UiAnimation.clamp01((mouseX - this.modActiveTrack[0]) / Math.max(1.0F, this.modActiveTrack[2]));
      int v = (int)Math.round(frac * 255.0);
      Color c = this.modActiveColor.getPrimaryColor();
      int r = c == null ? 255 : c.getRed();
      int g = c == null ? 255 : c.getGreen();
      int b = c == null ? 255 : c.getBlue();
      int al = c == null ? 255 : c.getAlpha();
      switch (this.modActiveChannel) {
         case 0:
            r = v;
            break;
         case 1:
            g = v;
            break;
         case 2:
            b = v;
            break;
         default:
            al = v;
            break;
      }
      this.modActiveColor.setPrimaryColor(new Color(r, g, b, al));
   }

   // ---------------------------------------------------------------------------------------------
   // The module settings sheet (sectioned, ClickGUI-style controls)
   // ---------------------------------------------------------------------------------------------

   /** Draws the redesigned module sheet: drag handle, titled section cards, scroll and the action row. */
   private void drawModuleSheet(int mouseX, int mouseY) {
      Module sheetModule = this.currentSheetModule();
      if (sheetModule == null) {
         return;
      }
      String sheetTitle = this.modWidget != null ? this.modWidget.label : sheetModule.getGuiTitle();
      String sheetHint = this.modWidget != null ? this.modWidget.hint
         : (sheetModule.getDescription() == null ? "" : summarize(sheetModule.getDescription()));
      float a = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.modAnim));
      if (a <= 0.01F) {
         return;
      }
      float u = this.modU;
      float slideDir = this.modX + this.modW * 0.5F < (float)this.width * 0.5F ? -1.0F : 1.0F;
      float slide = (1.0F - a) * 30.0F * u * slideDir;
      float x = this.modX + slide;
      float y = this.modY;
      float w = this.modW;
      float h = this.modH;
      float pad = SHEET_PAD * u;
      float radius = 14.0F * u;
      int accent = UiTheme.accentColor();
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();

      LauncherBar.drawQuickPanelGlass(x, y, w, h, radius, a);

      // Cursor light: the module sheet now shares the bar sheet's pointer-following wash.
      this.modCursorLight = UiAnimation.smooth(this.modCursorLight,
         RenderUtil.isHovered(x, y, w, h, mouseX, mouseY) ? 1.0F : 0.0F, 9.0F);
      if (this.modCursorLight > 0.01F) {
         float lx = Math.max(x + radius, Math.min(x + w - radius, (float)mouseX));
         float ly = Math.max(y + radius, Math.min(y + h - radius, (float)mouseY));
         GlassRenderer.drawRadialGlow(x, y, w, h, radius, lx, ly, w * 0.24F, h * 0.30F, 2.2F, 2.2F,
            this.fade(0xFFFFFFFF, 0.10F * this.modCursorLight * a));
      }

      float headerH = MOD_HEADER_H * u;
      float headerCy = y + headerH * 0.5F;
      // Six-dot grab handle, the same affordance the bar sheet uses to say "drag me".
      float dotR = 1.5F * u;
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 2; col++) {
            GlassRenderer.drawCircle(x + pad + dotR + (float)col * 4.6F * u,
               headerCy - 4.6F * u + (float)row * 4.6F * u, dotR, this.fade(0x8CFFFFFF, a));
         }
      }
      float titleX = x + pad + 15.0F * u;
      float titleSize = 13.0F * u;
      float subSize = 8.5F * u;
      float titleH = textHeight(bold, titleSize);
      float blockH = titleH + textHeight(body, subSize) + 3.0F * u;
      float ty = headerCy - blockH * 0.5F;
      float headerTextMax = Math.max(40.0F, w - (titleX - x) - SHEET_PAD * u - this.modCloseR * 2.0F - 8.0F * u);
      if (bold != null) {
         bold.drawStringAtSize(truncate(bold, sheetTitle, titleSize, headerTextMax), titleX, ty, titleSize,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      if (body != null) {
         body.drawStringAtSize(truncate(body, sheetHint, subSize, headerTextMax), titleX, ty + titleH + 3.0F * u, subSize,
            this.fade(UiTheme.mutedTextColor(), a), false);
      }

      float closeCx = x + w - pad - this.modCloseR;
      boolean closeHov = this.hoverCircle(mouseX, mouseY, closeCx, headerCy, this.modCloseR);
      if (closeHov) {
         this.sheetTooltip = "Close the sheet.";
         this.sheetHoverId = "mod.close";
      } else if (RenderUtil.isHovered(this.modX, this.modY, this.modW, headerH, mouseX, mouseY)) {
         this.sheetTooltip = "Drag the header to move the sheet.";
         this.sheetHoverId = "mod.drag";
      }
      float cp = UiAnimation.clamp01(UiTheme.smoothState("qm.mod.close", closeHov ? 1.0F : 0.0F));
      // Bare close glyph: no disc, no outline, just a larger X that brightens on hover.
      LucideIcon.CLOSE.drawCentered(closeCx, headerCy, this.modCloseR * 1.85F,
         this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, cp), a), false);

      this.clearModuleRowRects();

      float cardX = x + pad;
      float cardW = w - pad * 2.0F;
      // Tab band, fixed under the header (never scrolls), spanning the same width as the cards.
      this.drawModTabs(cardX, this.modY + MOD_HEADER_H * u, cardW, u, a, mouseX, mouseY);
      // Cards use the full width; the scrollbar lives in the sheet's own right padding, near the edge.
      float scrollW = cardW;
      float cardTop = this.modCardTop;
      float cardBottom = this.modCardBottom;
      Minecraft mcSf = Minecraft.getMinecraft();
      float sf = mcSf != null && this.height > 0 ? (float)mcSf.displayHeight / (float)this.height : 1.0F;
      GlassRenderer.pushVerticalScissor(cardTop * sf, cardBottom * sf);
      try {
         float cursor = cardTop - this.modScroll;
         for (int i = 0; i < this.modSectionTitles.size(); i++) {
            String title = this.modSectionTitles.get(i);
            boolean collapsed = this.modCollapsed.contains(title);
            this.drawModSectionTitle(cardX, cursor, scrollW, u, a, title, collapsed);
            cursor += MOD_SECTION_H * u;
            if (!collapsed) {
               List<Setting> rows = this.modSectionRows.get(i);
               float cardH = (MOD_CARD_PAD_V * 2.0F + this.sectionRowsHeight(rows)) * u;
               this.drawSheetCard(cardX, cursor, scrollW, cardH, u, a);
               float ry = cursor + MOD_CARD_PAD_V * u;
               boolean firstRow = true;
               for (int j = 0; j < rows.size(); j++) {
                  Setting s = rows.get(j);
                  float rowH = this.designRowHeight(s) * u;
                  if (!firstRow) {
                     this.drawSheetDivider(cardX, ry, scrollW, 14.0F * u, u, a);
                  }
                  firstRow = false;
                  this.drawModRowFull(s, cardX, ry, scrollW, rowH, u, a);
                  ry += rowH;
               }
               cursor += cardH;
            }
            cursor += MOD_SECTION_GAP * u;
         }
      } finally {
         GlassRenderer.popScissor();
      }

      // Scroll indicator, only when the content actually overflows. It sits in its own lane so it never
      // grazes the cards or their controls.
      float viewH = Math.max(1.0F, cardBottom - cardTop);
      if (this.modContentH > viewH + 0.5F) {
         float trackH = viewH - 8.0F * u;
         float thumbH = Math.max(18.0F * u, trackH * (viewH / this.modContentH));
         float maxScroll = this.modContentH - viewH;
         float frac = maxScroll <= 0.0F ? 0.0F : UiAnimation.clamp01(this.modScroll / maxScroll);
         float thumbY = cardTop + 4.0F * u + frac * (trackH - thumbH);
         float barX = x + w - SHEET_PAD * u + 5.0F * u;
         GlassRenderer.drawRoundedRect(barX, thumbY, 3.0F * u, thumbH, 1.5F * u,
            this.fade(UiTheme.withAlpha(0xFFFFFFFF, 120), a));
      }

      if (this.modDropdownOpen != null) {
         this.drawModDropdownPopup(a);
      }
      if (this.modColorOpen != null && this.modColorPopup != null) {
         // Keep the popup anchored to its pill: its bounds depend on the enabled colour modes.
         for (int i = 0; i < this.sheetColorRects.size(); i++) {
            if (this.sheetColorValues.get(i) == this.modColorOpen) {
               float[] r = this.sheetColorRects.get(i);
               this.modColorPopup.updateAnchor(r[0], r[1] + r[3], this.width, this.height);
            }
         }
         this.modColorPopup.draw(mouseX, mouseY);
      }
   }

   private float sectionRowsHeight(List<Setting> rows) {
      float h = 0.0F;
      for (int i = 0; i < rows.size(); i++) {
         h += this.designRowHeight(rows.get(i));
      }
      return h;
   }

   /**
    * The sheet's tabs: clustered labels with the active one underlined, sitting on one darkened-accent rule.
    * Drawn only when the module has both a General and an Appearance group, so a plain module stays flat.
    */
   private void drawModTabs(float x, float y, float w, float u, float a, int mouseX, int mouseY) {
      this.modTabRects.clear();
      if (!this.modHasTabs) {
         return;
      }
      InterFontUtil bold = FontManager.interBold;
      int accent = UiTheme.accentColor();
      float size = MOD_TAB_SIZE * u;
      float bandH = MOD_TAB_BAND * u;
      float textBand = bandH - 3.0F * u;
      float lineY = y + textBand;
      int divider = UiTheme.lerpArgb(accent, 0xFF000000, 0.45F);
      GlassRenderer.drawRoundedRect(x, lineY, w, 2.0F * u, 1.0F * u,
         this.fade(UiTheme.withAlpha(divider, 150), a));
      float cx = x;
      float gap = 20.0F * u;
      for (int i = 0; i < this.modTabNames.size(); i++) {
         String name = this.modTabNames.get(i);
         float tw = bold != null ? textWidth(bold, name, size) : 40.0F * u;
         boolean active = this.modTab == i;
         boolean hov = RenderUtil.isHovered(cx - 3.0F * u, y, tw + 6.0F * u, textBand, mouseX, mouseY);
         if (hov) {
            this.sheetHoverId = "modtab:" + i;
         }
         float act = UiAnimation.clamp01(UiTheme.smoothState("qm.modtab." + i, active ? 1.0F : 0.0F));
         if (bold != null) {
            int col = this.fade(active ? 0xFFFFFFFF
               : UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, hov ? 0.35F : 0.0F), a);
            bold.drawStringAtSize(name, cx, y + (textBand - textHeight(bold, size)) * 0.5F, size, col, active);
         }
         if (act > 0.01F) {
            GlassRenderer.drawRoundedRect(cx, lineY, tw * act, 2.0F * u, 1.0F * u,
               this.fade(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F), a));
         }
         this.modTabRects.add(new float[] { cx - 3.0F * u, y, tw + 6.0F * u, textBand });
         cx += tw + gap;
      }
   }

   private void drawModSectionTitle(float x, float y, float w, float u, float a, String title, boolean collapsed) {
      InterFontUtil bold = FontManager.interBold;
      float size = 13.0F * u;
      float cy = y + MOD_SECTION_H * u * 0.5F;
      boolean hov = RenderUtil.isHovered(x, y, w, MOD_SECTION_H * u, this.pointerX, this.pointerY);
      if (hov) {
         this.sheetTooltip = collapsed ? "Expand section." : "Collapse section.";
         this.sheetHoverId = "sec:" + title;
      }
      if (bold != null) {
         bold.drawStringAtSize(title, x + 4.0F * u, cy - textHeight(bold, size) * 0.5F, size,
            this.fade(UiTheme.lerpArgb(UiTheme.primaryTextColor(), 0xFFFFFFFF, 0.15F), a), false);
      }
      LucideIcon chevron = collapsed ? LucideIcon.CHEVRON_RIGHT : LucideIcon.CHEVRON_DOWN;
      chevron.drawCentered(x + w - 10.0F * u, cy, 13.0F * u,
         this.fade(UiTheme.mutedTextColor(), a), false);
      this.sheetSectionRects.add(new float[]{x, y, w, MOD_SECTION_H * u});
      this.sheetSectionTitles.add(title);
   }

   /** One titled row: label (+ description) on the left, its control and a small kebab on the right. */
   private void drawModRowFull(Setting s, float x, float y, float w, float rowH, float u, float a) {
      InterFontUtil bold = FontManager.interBold;
      InterFontUtil body = FontManager.body();
      float padX = 12.0F * u;
      float titleSize = 10.0F * u;
      String desc = summarize(s.getDescription());
      boolean hasDesc = !desc.isEmpty();
      float cy = y + rowH * 0.5F;
      // Text stops before the control so a long label or description can never run under it.
      float maxTextW = this.rowTextWidth(s);
      if (bold != null) {
         float ly = hasDesc ? y + 8.0F * u : cy - textHeight(bold, titleSize) * 0.5F;
         bold.drawStringAtSize(this.truncate(bold, s.getFormattedDisplayName(), titleSize, maxTextW), x + padX, ly,
            titleSize, this.fade(UiTheme.primaryTextColor(), a), false);
      }
      if (hasDesc && body != null) {
         float descSize = 8.5F * u;
         float lineH = textHeight(body, descSize) + 2.0F * u;
         float dy = y + 8.0F * u + textHeight(bold, titleSize) + 2.0F * u;
         String[] lines = this.descLines(s, desc);
         for (int k = 0; k < lines.length; k++) {
            body.drawStringAtSize(lines[k], x + padX, dy + (float)k * lineH, descSize,
               this.fade(UiTheme.mutedTextColor(), a), false);
         }
      }

      float controlRight = x + w - padX - 16.0F * u;
      if (s instanceof BooleanValue) {
         this.drawModSwitchControl((BooleanValue)s, controlRight, cy, u, a);
      } else if (s instanceof DoubleValue) {
         this.drawModSliderControl((DoubleValue)s, x, w, controlRight, y, rowH, u, a);
      } else if (s instanceof StringValue) {
         StringValue sv = (StringValue)s;
         String[] opts = sv.getOptions();
         if (opts != null && opts.length <= 3) {
            this.drawModSegmentedControl(sv, x, w, controlRight, cy, u, a);
         } else {
             this.drawModDropdownControl(sv, sv.getSelectedValue(), controlRight, cy, u, a);
          }
      } else if (s instanceof MultiOptionSetting) {
         int selected = 0;
         for (SelectableOption option : visibleChoices((MultiOptionSetting)s)) {
            if (option.isSelected()) selected++;
         }
         this.drawModDropdownControl(s, selected + " selected", controlRight, cy, u, a);
      } else if (s instanceof ColorSetting) {
         this.drawModColorControl((ColorSetting)s, controlRight, cy, u, a);
      }

      this.drawModKebab(x, y, w, u, a, s, cy);
   }

   private void drawModSwitchControl(BooleanValue value, float rightX, float cy, float u, float a) {
      int accent = UiTheme.accentColor();
      float trackW = 28.0F * u;
      float trackH = 15.0F * u;
      float tx = rightX - trackW;
      float tyy = cy - trackH * 0.5F;
      boolean hov = RenderUtil.isHovered(tx - 6.0F * u, tyy - 6.0F * u, trackW + 12.0F * u, trackH + 12.0F * u,
         this.pointerX, this.pointerY);
      float anim = UiTheme.smoothState("qm.modtog." + value.getName(), value.getValue() ? 1.0F : 0.0F);
      float hover = UiTheme.smoothState("qm.modtogh." + value.getName(), hov ? 1.0F : 0.0F);
      int offTop = UiTheme.lerpArgb(0xFF6E7789, 0xFF828C9E, hover);
      int offBot = UiTheme.lerpArgb(0xFF555D6D, 0xFF6A7486, hover);
      int onTop = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.18F);
      int onBot = UiTheme.lerpArgb(accent, 0xFF07050E, 0.30F);
      int trackTop = UiTheme.lerpArgb(offTop, onTop, anim);
      int trackBot = UiTheme.lerpArgb(offBot, onBot, anim);
      int trackBorder = UiTheme.lerpArgb(UiTheme.GLASS_BORDER_STRONG,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), anim);
      if (anim > 0.04F) {
         GlassRenderer.drawSoftShadow(tx, tyy, trackW, trackH, trackH * 0.5F, 6.0F, 0.0F,
            this.fade(UiTheme.withAlpha(accent, Math.round(64.0F * anim)), a));
      }
      GlassRenderer.drawRoundedGradientBox(tx, tyy, trackW, trackH, trackH * 0.5F, this.fade(trackTop, a),
         this.fade(trackBot, a), this.fade(trackBorder, a), 1.0F, 0.06F);
      float knobD = trackH - 4.0F * u;
      float knobR = knobD * 0.5F;
      float knobX = tx + 2.0F * u + knobR + (trackW - 4.0F * u - knobD) * anim;
      GlassRenderer.drawSoftShadow(knobX - knobR, cy - knobR, knobD, knobD, knobR, 3.0F, 1.0F,
         this.fade(0x66000000, a));
      GlassRenderer.drawCircle(knobX, cy, knobR, this.fade(0xFFFFFFFF, a));
      this.sheetToggleRects.add(new float[]{tx - 6.0F * u, tyy - 6.0F * u, trackW + 12.0F * u, trackH + 12.0F * u});
      this.sheetToggleValues.add(value);
   }

   private void drawModSliderControl(DoubleValue value, float rowX, float rowW, float controlRight, float y,
         float rowH, float u, float a) {
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      float cy = y + rowH * 0.5F;
      float chipW = 40.0F * u;
      float chipH = 16.0F * u;
      float chipX = controlRight - chipW;
      float chipY = cy - chipH * 0.5F;
      float trackX = rowX + rowW * 0.46F;
      float trackW = Math.max(20.0F * u, chipX - 9.0F * u - trackX);
      float barH = 5.0F * u;
      float barY = cy - barH * 0.5F;
      double min = value.getMinValue();
      double max = value.getMaxValue();
      boolean trackHov = RenderUtil.isHovered(trackX - 5.0F * u, cy - 9.0F * u, trackW + 10.0F * u, 18.0F * u,
         this.pointerX, this.pointerY);
      boolean dragging = this.modActiveSlider == value;
      float hh = UiTheme.smoothState("qm.modsl." + value.getName(), (trackHov || dragging) ? 1.0F : 0.0F);
      double val = value.getValue();
      float frac = UiAnimation.clamp01((float)((val - min) / (max - min == 0.0 ? 1.0 : max - min)));
      int railTop = UiTheme.glassRecessedFillArgb(hh, 0.0F, accent);
      int railAlpha = railTop >>> 24;
      GlassRenderer.drawRoundedGradientBox(trackX, barY, trackW, barH, barH * 0.5F, this.fade(railTop, a),
         this.fade(UiTheme.withAlpha(UiTheme.lerpArgb(railTop, UiTheme.glassRecessedDepthRgb(), 0.24F), railAlpha), a),
         this.fade(UiTheme.scaleAlpha(UiTheme.glassBorderFocusedOrHover(hh * 0.65F, accent), 0.42F), a), 1.0F,
         0.04F + hh * 0.05F);
      float fillW = Math.max(barH, trackW * frac);
      if (frac > 0.004F) {
         if (hh > 0.05F) {
            GlassRenderer.drawSoftShadow(trackX, barY, fillW, barH, barH * 0.5F, 5.5F, 0.0F,
               this.fade(UiTheme.withAlpha(accent, Math.round(70.0F * hh)), a));
         }
         GlassRenderer.drawRoundedGradientBox(trackX, barY, fillW, barH, barH * 0.5F,
            this.fade(UiTheme.withAlpha(UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.12F), 214), a),
            this.fade(UiTheme.withAlpha(UiTheme.accentSoftGlow(), 226), a), 0, 0.0F, 0.0F);
      }
      float knobX = trackX + frac * trackW;
      float knobR = 5.0F * u;
      GlassRenderer.drawSoftShadow(knobX - knobR, cy - knobR, knobR * 2.0F, knobR * 2.0F, knobR, 4.0F, 1.0F,
         this.fade(0x58020308, a));
      GlassRenderer.drawCircle(knobX, cy, knobR, this.fade(0xFFFFFFFF, a));

      boolean chipHov = RenderUtil.isHovered(chipX, chipY, chipW, chipH, this.pointerX, this.pointerY);
      boolean chipEditing = this.sheetEditingValue == value;
      float chipR = Math.min(chipH * 0.5F, UiTheme.controlRadius() * u);
      float chipHovT = UiTheme.smoothState("qm.modchip." + value.getName(), chipHov ? 1.0F : 0.0F);
      float chipFocT = UiTheme.smoothState("qm.modchipf." + value.getName(), chipEditing ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(chipX, chipY, chipW, chipH, chipR, chipHovT, chipFocT, this.pointerX,
         this.pointerY, this.fade(accent, a), chipEditing ? UiTheme.THICK_BORDER_THICKNESS : UiTheme.BORDER_THICKNESS,
         UiTheme.LEVEL_WELL_DEEP);
      if (body != null) {
         String str = chipEditing ? this.sheetEditBuffer : Integer.toString((int)Math.round(val));
         float fs = 9.5F * u;
         float tw = textWidth(body, str, fs);
         body.drawStringAtSize(str, chipX + (chipW - tw) * 0.5F, chipY + (chipH - textHeight(body, fs)) * 0.5F, fs,
            this.fade(UiTheme.primaryTextColor(), a), false);
         if (chipEditing && (long)(this.editorAge * 2.0F) % 2L == 0L) {
            GlassRenderer.drawRoundedRect(chipX + (chipW + tw) * 0.5F + 1.5F * u, chipY + chipH * 0.24F, 1.0F * u,
               chipH * 0.52F, 0.5F * u, this.fade(accent, a));
         }
      }
      this.sheetSliderRects.add(new float[]{trackX, barY, trackW, barH});
      this.sheetSliderValues.add(value);
      this.sheetSliderBounds.add(new double[]{min, max});
      this.sheetChipRects.add(new float[]{chipX, chipY, chipW, chipH});
      this.sheetChipValues.add(value);
      this.sheetChipBounds.add(new double[]{min, max});
   }

    private void drawModDropdownControl(Setting value, String label, float controlRight, float cy, float u, float a) {
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
       String sel = label == null ? "" : label;
      float fs = 10.0F * u;
      float tw = body != null ? textWidth(body, sel, fs) : 40.0F;
      float pillH = 22.0F * u;
       float pillW = value instanceof MultiOptionSetting ? 106.0F * u
             : Math.max(74.0F * u, Math.min(190.0F * u, tw + 36.0F * u));
      float pillX = controlRight - pillW;
      float pillY = cy - pillH * 0.5F;
      boolean open = this.modDropdownOpen == value;
      boolean hov = RenderUtil.isHovered(pillX, pillY, pillW, pillH, this.pointerX, this.pointerY);
      float hh = UiTheme.smoothState("qm.moddrop." + value.getName(), (hov || open) ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(pillX, pillY, pillW, pillH, Math.min(5.0F * u, UiTheme.controlRadius() * u),
         hh, open ? 1.0F : 0.0F, this.pointerX, this.pointerY, this.fade(accent, a),
         open ? UiTheme.THICK_BORDER_THICKNESS : UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      if (body != null) {
         body.drawStringAtSize(sel, pillX + 10.0F * u, pillY + (pillH - textHeight(body, fs)) * 0.5F, fs,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      LucideIcon.CHEVRON_DOWN.drawCentered(pillX + pillW - 10.0F * u, cy, 11.0F * u,
         this.fade(UiTheme.secondaryTextColor(), a), false);
      this.sheetChoiceRects.add(new float[]{pillX, pillY, pillW, pillH});
      this.sheetChoiceValues.add(value);
   }

   /** A connected segmented "button group": one tray, one filled selected segment, no separators. */
   private void drawModSegmentedControl(StringValue value, float rowX, float rowW, float controlRight, float cy,
         float u, float a) {
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      String[] opts = value.getOptions();
      if (opts == null || opts.length == 0) {
         return;
      }
      float segW = this.segmentedSegmentWidth(value, rowX, rowW, controlRight, u);
      float total = segW * (float)opts.length;
      float pillH = 22.0F * u;
      float radius = Math.min(6.0F * u, pillH * 0.5F);
      float sx = controlRight - total;
      float py = cy - pillH * 0.5F;
      float trayHov = UiTheme.smoothState("qm.modsegt." + value.getName(),
         RenderUtil.isHovered(sx, py, total, pillH, this.pointerX, this.pointerY) ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(sx, py, total, pillH, radius, trayHov, 0.0F, this.pointerX, this.pointerY,
         this.fade(accent, a), UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      String sel = value.getSelectedValue();
      float px = sx;
      for (int i = 0; i < opts.length; i++) {
         boolean selected = opts[i] != null && opts[i].equals(sel);
         boolean hov = RenderUtil.isHovered(px, py, segW, pillH, this.pointerX, this.pointerY);
         float selT = UiTheme.smoothState("qm.modsegf." + value.getName() + "." + i, selected ? 1.0F : 0.0F);
         float hovT = UiTheme.smoothState("qm.modsegh." + value.getName() + "." + i, hov ? 1.0F : 0.0F);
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
         if (body != null) {
            String label = opts[i] == null ? "" : opts[i];
            float fs = 9.0F * u;
            float tw = textWidth(body, label, fs);
            body.drawStringAtSize(label, px + (segW - tw) * 0.5F, py + (pillH - textHeight(body, fs)) * 0.5F, fs,
               this.fade(selected ? 0xFFFFFFFF : UiTheme.secondaryTextColor(), a), false);
         }
         this.sheetSegRects.add(new float[]{px, py, segW, pillH});
         this.sheetSegValues.add(value);
         this.sheetSegOptions.add(opts);
         this.sheetSegIndex.add(i);
         px += segW;
      }
   }

   private void drawModColorControl(ColorSetting value, float controlRight, float cy, float u, float a) {
      InterFontUtil body = FontManager.body();
      int accent = UiTheme.accentColor();
      // Read the SAME live value the ClickGUI reads (mode-aware computed colour), so a change made in the
      // picker is reflected here immediately instead of showing a stale primary swatch/hex.
      int live = value.getColorInt((byte)0);
      Color c = value.isClientColorEnabled() ? new Color(live, true) : value.getPrimaryColor();
      if (c == null) {
         c = new Color(live, true);
      }
      int argb = c.getRGB();
      String hex = String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
      float fs = 10.0F * u;
      float tw = body != null ? textWidth(body, hex, fs) : 50.0F;
      float pillH = 22.0F * u;
      float pillW = Math.max(84.0F * u, tw + 52.0F * u);
      float pillX = controlRight - pillW;
      float pillY = cy - pillH * 0.5F;
      boolean open = this.modColorOpen == value;
      boolean hov = RenderUtil.isHovered(pillX, pillY, pillW, pillH, this.pointerX, this.pointerY);
      float hh = UiTheme.smoothState("qm.modcolp." + value.getName(), (hov || open) ? 1.0F : 0.0F);
      GlassRenderer.drawRecessedWell(pillX, pillY, pillW, pillH, Math.min(5.0F * u, UiTheme.controlRadius() * u),
         hh, open ? 1.0F : 0.0F, this.pointerX, this.pointerY, this.fade(accent, a),
         open ? UiTheme.THICK_BORDER_THICKNESS : UiTheme.BORDER_THICKNESS, UiTheme.LEVEL_WELL_DEEP);
      // Rounded live swatch + hex + pipette, exactly like the ClickGUI colour row.
      GlassRenderer.drawRoundedBox(pillX + 5.0F * u, pillY + 4.0F * u, 18.0F * u, 14.0F * u, 4.5F * u,
         this.fade(argb, a), this.fade(0xEEFFFFFF, a), 1.3F);
      if (body != null) {
         body.drawStringAtSize(hex, pillX + 28.0F * u, pillY + (pillH - textHeight(body, fs)) * 0.5F, fs,
            this.fade(UiTheme.primaryTextColor(), a), false);
      }
      LucideIcon.PIPETTE.drawCentered(pillX + pillW - 12.0F * u, cy, 12.0F * u,
         this.fade(hov || open ? UiTheme.accentSoftGlow() : UiTheme.secondaryTextColor(), a), false);
      this.sheetColorRects.add(new float[]{pillX, pillY, pillW, pillH});
      this.sheetColorValues.add(value);
      this.sheetHoverId = "mo:" + value.getName();
      if (hov) {
         this.sheetTooltip = "Color " + hex + ". Click to edit.";
      }
   }

   private void drawModKebab(float x, float y, float w, float u, float a, Setting s, float cy) {
      this.drawKebabDots(x, w, u, a, s, cy, "Reset this setting.");
   }

   /** Small vertical kebab (reset dots) that resets one setting; records its hit rect for the click handler. */
   private void drawKebabDots(float x, float w, float u, float a, Setting s, float cy, String tooltip) {
      float kx = x + w - 12.0F * u;
      boolean hov = RenderUtil.isHovered(kx - 7.0F * u, cy - 9.0F * u, 14.0F * u, 18.0F * u, this.pointerX,
         this.pointerY);
      float hh = UiTheme.smoothState("qm.moddot." + s.getName(), hov ? 1.0F : 0.0F);
      float dr = 0.85F * u;
      for (int i = -1; i <= 1; i++) {
         GlassRenderer.drawCircle(kx, cy + (float)i * 3.2F * u, dr,
            this.fade(UiTheme.lerpArgb(UiTheme.mutedTextColor(), 0xFFFFFFFF, 0.4F * hh), a));
      }
      this.sheetKebabRects.add(new float[]{kx - 5.5F * u, cy - 8.0F * u, 11.0F * u, 16.0F * u});
      this.sheetKebabSettings.add(s);
      if (hov) {
         this.sheetTooltip = tooltip;
         this.sheetHoverId = "kebab:" + s.getName();
      }
   }

    private static List<SelectableOption> visibleChoices(MultiOptionSetting setting) {
       List<SelectableOption> choices = new ArrayList<>();
       for (SelectableOption option : setting.getOptions()) {
          if (option != null && option.isVisible() && option.getName() != null && !option.getName().isEmpty()) {
             choices.add(option);
          }
       }
       return choices;
    }

    private void drawModDropdownPopup(float a) {
      float u = this.modU;
      float pillX = 0.0F;
      float pillY = 0.0F;
      float pillW = 0.0F;
      float pillH = 0.0F;
      for (int i = 0; i < this.sheetChoiceRects.size(); i++) {
         if (this.sheetChoiceValues.get(i) == this.modDropdownOpen) {
            float[] r = this.sheetChoiceRects.get(i);
            pillX = r[0];
            pillY = r[1];
            pillW = r[2];
            pillH = r[3];
         }
      }
       if (pillW == 0.0F) {
          this.modDropdownOpen = null;
          return;
       }
       List<SelectableOption> multi = this.modDropdownOpen instanceof MultiOptionSetting
             ? visibleChoices((MultiOptionSetting)this.modDropdownOpen) : null;
       String[] opts = multi == null ? ((StringValue)this.modDropdownOpen).getOptions()
             : multi.stream().map(SelectableOption::getName).toArray(String[]::new);
      if (opts == null || opts.length == 0) {
         return;
      }
      float rowH = 26.0F * u;
      float padV = 6.0F * u;
      InterFontUtil body = FontManager.body();
      float maxOptW = 0.0F;
      for (int i = 0; i < opts.length; i++) {
         if (body != null && opts[i] != null) {
            maxOptW = Math.max(maxOptW, textWidth(body, opts[i], 10.0F * u));
         }
      }
      // As wide as the longest option needs, never wider than the anchor wants, and capped so it stays compact.
      float pw = Math.min(Math.max(pillW, maxOptW + 42.0F * u), 196.0F * u);
      // Cap the popup at five visible rows; the rest is reached by scrolling inside it.
      int visible = Math.min(opts.length, MOD_DROPDOWN_ROWS);
      float viewH = (float)visible * rowH;
      float ph = viewH + padV * 2.0F;
      float px = Math.max(8.0F, Math.min((float)this.width - pw - 8.0F, pillX));
      float below = pillY + pillH + 3.0F * u;
      float above = pillY - 3.0F * u - ph;
      float py;
      if (below + ph <= (float)this.height - 8.0F) {
         py = below;
      } else if (above >= 8.0F) {
         py = above;
      } else {
         py = Math.max(8.0F, Math.min((float)this.height - ph - 8.0F, below));
      }
      this.modDropdownX = px;
      this.modDropdownY = py;
      this.modDropdownW = pw;
      this.modDropdownH = ph;
      this.modDropdownViewH = viewH;
      this.modDropdownMaxScroll = Math.max(0.0F, (float)opts.length * rowH - viewH);
      this.modDropdownScroll = Math.max(0.0F, Math.min(this.modDropdownMaxScroll, this.modDropdownScroll));
      // A less-rounded floating card than the sheet's own cards, per the reference dropdown.
      float cr = 6.0F * u;
      GlassRenderer.drawSoftShadow(px, py + 1.0F, pw, ph, cr, 8.0F, 2.0F, this.fade(0x66030408, a));
      int neutral = UiTheme.glassNeutralRgb(Math.min(1.0F, UiTheme.glassDarkness() + 0.06F));
      int top = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFFFFFFFF, 0.04F), 220);
      int bot = UiTheme.withAlpha(UiTheme.lerpArgb(neutral, 0xFF05050B, 0.28F), 236);
      GlassRenderer.drawRoundedGradientBox(px, py, pw, ph, cr, this.fade(top, a), this.fade(bot, a),
         this.fade(UiTheme.withAlpha(UiTheme.accentColor(), 110), a), 1.0F, 0.0F);
       String sel = multi == null ? ((StringValue)this.modDropdownOpen).getSelectedValue() : null;
      float fs = 10.0F * u;
      float contentTop = py + padV;
      float contentBottom = contentTop + viewH;
      // The list is clipped to its window so the rows outside the five visible slots never bleed out.
      Minecraft mcDrop = Minecraft.getMinecraft();
      float sf = mcDrop != null && this.height > 0 ? (float)mcDrop.displayHeight / (float)this.height : 1.0F;
      GlassRenderer.pushVerticalScissor(contentTop * sf, contentBottom * sf);
      try {
         for (int i = 0; i < opts.length; i++) {
            float ry = contentTop - this.modDropdownScroll + (float)i * rowH;
            if (ry + rowH < contentTop - 1.0F || ry > contentBottom + 1.0F) {
               continue;
            }
            boolean overRow = this.pointerX >= px && this.pointerX < px + pw
               && this.pointerY >= contentTop && this.pointerY < contentBottom;
            boolean hovered = overRow && RenderUtil.isHovered(px, ry, pw, rowH, this.pointerX, this.pointerY);
            if (hovered) {
               GlassRenderer.drawRoundedRect(px + 3.0F * u, ry, pw - 6.0F * u, rowH, 5.0F * u,
                  this.fade(0xFFFFFFFF, 0.08F * a));
            }
             boolean selected = multi != null ? multi.get(i).isSelected() : opts[i] != null && opts[i].equals(sel);
            if (body != null) {
               body.drawStringAtSize(opts[i] == null ? "" : opts[i], px + 12.0F * u,
                  ry + (rowH - textHeight(body, fs)) * 0.5F, fs,
                  this.fade(selected ? UiTheme.accentSoftGlow() : UiTheme.primaryTextColor(), a), false);
            }
            if (selected) {
               LucideIcon.CHECK.drawCentered(px + pw - 22.0F * u, ry + rowH * 0.5F, 11.0F * u,
                  this.fade(UiTheme.accentSoftGlow(), a), false);
            }
            float clipTop = Math.max(ry, contentTop);
            float clipBot = Math.min(ry + rowH, contentBottom);
            this.sheetDropdownRects.add(new float[]{px, clipTop, pw, clipBot - clipTop});
            this.sheetDropdownValues.add(this.modDropdownOpen);
            this.sheetDropdownOptions.add(opts);
            this.sheetDropdownIndex.add(i);
         }
      } finally {
         GlassRenderer.popScissor();
      }
      if (this.modDropdownMaxScroll > 0.5F) {
         float trackY = contentTop + 2.0F * u;
         float trackH = viewH - 4.0F * u;
         float thumbH = Math.max(14.0F * u, trackH * (viewH / (viewH + this.modDropdownMaxScroll)));
         float frac = this.modDropdownMaxScroll <= 0.0F ? 0.0F
            : UiAnimation.clamp01(this.modDropdownScroll / this.modDropdownMaxScroll);
         float thumbY = trackY + frac * (trackH - thumbH);
         float barX = px + pw - 5.0F * u;
         GlassRenderer.drawRoundedRect(barX, thumbY, 2.5F * u, thumbH, 1.25F * u,
            this.fade(0x99FFFFFF, a));
      }
   }

   /** Hides and forgets the floating colour picker (used by Escape and by clicks outside it). */
   private void dismissModColorPicker() {
      this.modColorOpen = null;
      this.modColorPopup = null;
   }

   /** Consumes a click inside the module sheet; outside clicks return false so the editor keeps working. */
   private boolean handleModuleSheetClick(int mouseX, int mouseY) {
      float u = this.modU;
      if (this.hoverCircle(mouseX, mouseY, this.modCloseCx, this.modCloseCy, this.modCloseR)) {
         this.playSheetClick();
         this.closeModuleSheet();
         return true;
      }
      if (RenderUtil.isHovered(this.modX, this.modY, this.modW, MOD_HEADER_H * u, mouseX, mouseY)) {
         this.modDragging = true;
         this.modGrabDX = (float)mouseX - this.modX;
         this.modGrabDY = (float)mouseY - this.modY;
         this.modActiveSlider = null;
         this.modActiveTrack = null;
         this.playSheetClick();
         return true;
      }
      // Tab labels sit just under the header; switching drops the scroll to the top and closes any popups.
      for (int i = 0; i < this.modTabRects.size(); i++) {
         float[] r = this.modTabRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            if (this.modTab != i) {
               this.modTab = i;
               this.modScroll = 0.0F;
               this.modDropdownOpen = null;
               this.dismissModColorPicker();
            }
            return true;
         }
      }
      // The floating colour picker overlays the sheet, so it takes the click first.
      if (this.modColorOpen != null && this.modColorPopup != null
            && this.modColorPopup.contains(mouseX, mouseY)) {
         this.modColorPopup.mouseClicked(mouseX, mouseY, 0);
         return true;
      }
      for (int i = 0; i < this.sheetColorRects.size(); i++) {
         float[] r = this.sheetColorRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            ColorSetting cs = this.sheetColorValues.get(i);
            this.modDropdownOpen = null;
            if (this.modColorOpen == cs) {
               this.dismissModColorPicker();
            } else {
               this.modColorOpen = cs;
               if (this.modColorPopupSetting != cs || this.modColorPopup == null) {
                  this.modColorPopup = new ColorPickerFloatingPopup(null, cs, 0.6F);
                  this.modColorPopupSetting = cs;
               }
               this.modColorPopup.updateAnchor(r[0], r[1] + r[3], this.width, this.height);
            }
            return true;
         }
      }
      // Any other click on the sheet dismisses the floating picker before it acts.
      if (this.modColorOpen != null) {
         this.dismissModColorPicker();
      }
      for (int i = 0; i < this.sheetDropdownRects.size(); i++) {
         float[] r = this.sheetDropdownRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
             Setting setting = this.sheetDropdownValues.get(i);
            String[] opts = this.sheetDropdownOptions.get(i);
            int idx = this.sheetDropdownIndex.get(i);
             if (opts != null && idx >= 0 && idx < opts.length) {
                if (setting instanceof MultiOptionSetting) {
                   for (SelectableOption option : visibleChoices((MultiOptionSetting)setting)) {
                      if (opts[idx].equals(option.getName())) {
                         option.setSelected(!option.isSelected());
                         setting.notifyValueChanged();
                         setting.notifyUserChanged();
                         break;
                      }
                   }
                   return true;
                }
                ((StringValue)setting).setSelectedValue(opts[idx]);
            }
            this.modDropdownOpen = null;
            return true;
         }
      }
      for (int i = 0; i < this.sheetSegRects.size(); i++) {
         float[] r = this.sheetSegRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            StringValue sv = this.sheetSegValues.get(i);
            String[] opts = this.sheetSegOptions.get(i);
            int idx = this.sheetSegIndex.get(i);
            if (opts != null && idx >= 0 && idx < opts.length) {
               sv.setSelectedValue(opts[idx]);
            }
            return true;
         }
      }
      for (int i = 0; i < this.sheetChoiceRects.size(); i++) {
         float[] r = this.sheetChoiceRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
             Setting sv = this.sheetChoiceValues.get(i);
            this.modDropdownOpen = this.modDropdownOpen == sv ? null : sv;
            this.modDropdownScroll = 0.0F;
            this.modColorOpen = null;
            return true;
         }
      }
      if (this.modDropdownOpen != null && RenderUtil.isHovered(this.modDropdownX, this.modDropdownY,
            this.modDropdownW, this.modDropdownH, mouseX, mouseY)) {
         return true;
      }
      for (int i = 0; i < this.sheetSectionRects.size(); i++) {
         float[] r = this.sheetSectionRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            String title = this.sheetSectionTitles.get(i);
            if (this.modCollapsed.contains(title)) {
               this.modCollapsed.remove(title);
            } else {
               this.modCollapsed.add(title);
            }
            return true;
         }
      }
      for (int i = 0; i < this.sheetKebabRects.size(); i++) {
         float[] r = this.sheetKebabRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            this.sheetKebabSettings.get(i).resetToDefault();
            return true;
         }
      }
      for (int i = 0; i < this.sheetChipRects.size(); i++) {
         float[] r = this.sheetChipRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            DoubleValue v = this.sheetChipValues.get(i);
            this.sheetEditingValue = v;
            this.sheetEditBuffer = Integer.toString((int)Math.round(v.getValue()));
            this.sheetEditMin = this.sheetChipBounds.get(i)[0];
            this.sheetEditMax = this.sheetChipBounds.get(i)[1];
            this.modActiveSlider = null;
            this.modActiveTrack = null;
            this.playSheetClick();
            return true;
         }
      }
      if (this.sheetEditingValue != null) {
         this.sheetEditingValue = null;
      }
      for (int i = 0; i < this.sheetToggleRects.size(); i++) {
         float[] r = this.sheetToggleRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            BooleanValue v = this.sheetToggleValues.get(i);
            v.setValue(!v.getValue());
            return true;
         }
      }
      for (int i = 0; i < this.sheetSliderRects.size(); i++) {
         float[] r = this.sheetSliderRects.get(i);
         if (RenderUtil.isHovered(r[0] - 6.0F, r[1] - 10.0F, r[2] + 12.0F, r[3] + 20.0F, mouseX, mouseY)) {
            this.playSheetClick();
            this.modActiveSlider = this.sheetSliderValues.get(i);
            this.modActiveTrack = r;
            this.modActiveMin = this.sheetSliderBounds.get(i)[0];
            this.modActiveMax = this.sheetSliderBounds.get(i)[1];
            this.applyModSlider(mouseX);
            return true;
         }
      }
      if (!RenderUtil.isHovered(this.modX, this.modY, this.modW, this.modH, mouseX, mouseY)) {
         return false;
      }
      return true;
   }

   // ---------------------------------------------------------------------------------------------
   // Input
   // ---------------------------------------------------------------------------------------------

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      this.pointerX = mouseX;
      this.pointerY = mouseY;
      if (this.browser.isOpen()) {
         int target = this.launcher.hit((float)mouseX, (float)mouseY);
         if (target == LauncherBar.HIT_SEARCH) {
            this.browser.setSearchFocused(true);
            this.launcher.notifyPress();
            this.consumeLauncherSound();
            return;
         }
         if (target >= LauncherBar.HIT_MODE_BASE && target < LauncherBar.HIT_MODE_BASE + 3) {
            this.browser.setViewMode(target - LauncherBar.HIT_MODE_BASE);
            this.launcher.notifyPress();
            this.consumeLauncherSound();
            return;
         }
         if (target == LauncherBar.HIT_PRIMARY) {
            this.launcher.notifyPress();
            this.consumeLauncherSound();
            this.browser.close();
            this.openClickGui();
            return;
         }
         if (target == LauncherBar.HIT_GEAR) {
            this.launcher.notifyPress();
            this.consumeLauncherSound();
            this.browser.close();
            this.openBarSheet();
            return;
         }
         // A click on the navbar itself must not count as a click outside the menu.
         if (this.launcher.isInside((float)mouseX, (float)mouseY)) {
            return;
         }
         this.browser.mouseClicked(mouseX, mouseY, mouseButton);
         return;
      }
      if (mouseButton != 0) {
         super.mouseClicked(mouseX, mouseY, mouseButton);
         return;
      }
      if (this.openAnim < 0.5F) {
         return;
      }
      if (this.barSheetAnim > 0.5F && this.handleBarSheetClick(mouseX, mouseY)) {
         return;
      }
      if (this.modAnim > 0.5F && this.handleModuleSheetClick(mouseX, mouseY)) {
         return;
      }
      int target = this.launcher.hit((float)mouseX, (float)mouseY);
      if (target == LauncherBar.HIT_PRIMARY) {
         this.closeBarSheet();
         this.launcher.notifyPress();
         this.consumeLauncherSound();
         this.openClickGui();
         return;
      }
      if (target == LauncherBar.HIT_SECONDARY) {
         // Opening the browser must drop any open sheet first: a sheet pins the bar to the top edge, and
         // the browser is anchored under the bar, so leaving the sheet open made the panel jump off-screen.
         this.closeBarSheet();
         this.closeModuleSheet();
         this.launcher.notifyPress();
         this.consumeLauncherSound();
         this.browser.open();
         return;
      }
      if (target == LauncherBar.HIT_GEAR) {
         this.launcher.notifyPress();
         this.consumeLauncherSound();
         if (this.barSheetOpen) {
            this.closeBarSheet();
         } else {
            this.openBarSheet();
         }
         return;
      }
      // The element's floating toolbar owns the click before the element body does.
      for (int i = this.hudWidgets.size() - 1; i >= 0; i--) {
         HudEditorKit.Widget w = this.hudWidgets.get(i);
         if (!w.isActive()) {
            continue;
         }
         int btn = HudEditorKit.toolbarHit(w, mouseX, mouseY);
         if (btn >= 0) {
            this.handleElementToolbar(w, btn);
            return;
         }
      }
      for (int i = this.hudWidgets.size() - 1; i >= 0; i--) {
         HudEditorKit.Widget w = this.hudWidgets.get(i);
         if (!w.isActive()) {
            continue;
         }
         float wx = w.screenX((float)this.width);
         float wy = w.screenY((float)this.height);
         if (HudEditorKit.isOverResizeGrip(w, wx, wy, mouseX, mouseY)) {
            this.resizingWidget = w;
            this.selectedWidget = w;
            this.resizeStartMouse = mouseX;
            this.resizeStartY = mouseY;
            this.resizeStartFraction = w.scaleFraction();
            this.resizeSpan = Math.max(60.0F, w.width());
            return;
         }
         if (mouseX >= wx && mouseX <= wx + w.width() && mouseY >= wy && mouseY <= wy + w.height()) {
            long now = System.currentTimeMillis();
            boolean doubleClick = this.lastElementWidget == w && now - this.lastElementClickMs < 340L;
            this.lastElementWidget = w;
            this.lastElementClickMs = now;
            this.selectedWidget = w;
            if (doubleClick) {
               // Double-click opens the module's settings sheet (the gear does the same).
               this.openModuleSheet(w);
               return;
            }
            this.draggingWidget = w.canMove() ? w : null;
            this.dragOffsetX = (float)mouseX - wx;
            this.dragOffsetY = (float)mouseY - wy;
            return;
         }
      }
      this.selectedWidget = null;
   }

   /** Consumes a click while the bar sheet is up: close disc, tabs, sliders, chips, or click-away. */
   private boolean handleBarSheetClick(int mouseX, int mouseY) {
      if (this.hoverCircle(mouseX, mouseY, this.sheetCloseCx, this.sheetCloseCy, this.sheetCloseR)) {
         this.playSheetClick();
         this.closeBarSheet();
         return true;
      }
      // Grab the sheet's header band (but not the close disc) to move it; it snaps to the nearest side.
      if (RenderUtil.isHovered(this.sheetX, this.sheetY, this.sheetW, SHEET_HEADER_H * this.sheetU,
            mouseX, mouseY)) {
         this.sheetDragging = true;
         this.sheetGrabDX = (float)mouseX - this.sheetX;
         this.sheetGrabDY = (float)mouseY - this.sheetY;
         this.sheetActiveSlider = null;
         this.sheetActiveTrack = null;
         this.playSheetClick();
         return true;
      }
      // Clicking a value chip starts inline numeric editing; the field grabs the keyboard until Enter/Esc.
      for (int i = 0; i < this.sheetChipRects.size(); i++) {
         float[] r = this.sheetChipRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            DoubleValue v = this.sheetChipValues.get(i);
            this.sheetEditingValue = v;
            this.sheetEditBuffer = Integer.toString((int)Math.round(v.getValue()));
            this.sheetEditMin = this.sheetChipBounds.get(i)[0];
            this.sheetEditMax = this.sheetChipBounds.get(i)[1];
            this.sheetActiveSlider = null;
            this.sheetActiveTrack = null;
            this.playSheetClick();
            return true;
         }
      }
      if (this.sheetEditingValue != null) {
         // Clicking anywhere other than the field itself cancels the pending edit.
         this.sheetEditingValue = null;
      }
      for (int i = 0; i < this.sheetKebabRects.size(); i++) {
         float[] r = this.sheetKebabRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            this.sheetKebabSettings.get(i).resetToDefault();
            return true;
         }
      }
      for (float[] rect : this.sheetTabRects) {
         if (RenderUtil.isHovered(rect[0], rect[1], rect[2], rect[3], mouseX, mouseY)) {
            this.playSheetClick();
            this.barSheetTab = (int)rect[4];
            return true;
         }
      }
      for (int i = 0; i < this.sheetToggleRects.size(); i++) {
         float[] r = this.sheetToggleRects.get(i);
         if (RenderUtil.isHovered(r[0], r[1], r[2], r[3], mouseX, mouseY)) {
            this.playSheetClick();
            BooleanValue v = this.sheetToggleValues.get(i);
            v.setValue(!v.getValue());
            return true;
         }
      }
      for (int i = 0; i < this.sheetSliderRects.size(); i++) {
         float[] r = this.sheetSliderRects.get(i);
         if (RenderUtil.isHovered(r[0] - 6.0F, r[1] - 10.0F, r[2] + 12.0F, r[3] + 20.0F, mouseX, mouseY)) {
            this.playSheetClick();
            this.sheetActiveSlider = this.sheetSliderValues.get(i);
            this.sheetActiveTrack = r;
            this.sheetActiveMin = this.sheetSliderBounds.get(i)[0];
            this.sheetActiveMax = this.sheetSliderBounds.get(i)[1];
            this.applySheetSlider(mouseX);
            return true;
         }
      }
      if (!RenderUtil.isHovered(this.sheetX, this.sheetY, this.sheetW, this.sheetH, mouseX, mouseY)) {
         this.closeBarSheet();
      }
      return true;
   }

   private void applySheetSlider(int mouseX) {
      if (this.sheetActiveSlider == null || this.sheetActiveTrack == null) {
         return;
      }
      float frac = UiAnimation.clamp01((mouseX - this.sheetActiveTrack[0]) / Math.max(1.0F, this.sheetActiveTrack[2]));
      this.sheetActiveSlider.setValue(this.sheetActiveMin + frac * (this.sheetActiveMax - this.sheetActiveMin));
   }

   private void playSheetClick() {
      ClientSounds.playSound(ClientSounds.UI_CLICK, 0.8F, 1.0F);
   }

   /** Drives the numeric chip's inline edit: digits/.-/, Backspace, Enter to commit, Esc to cancel. */
   private void handleSheetEditKey(char typedChar, int keyCode) {
      if (keyCode == Keyboard.KEY_ESCAPE) {
         this.sheetEditingValue = null;
         return;
      }
      if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
         this.commitSheetEdit();
         return;
      }
      if (keyCode == Keyboard.KEY_BACK) {
         if (!this.sheetEditBuffer.isEmpty()) {
            this.sheetEditBuffer = this.sheetEditBuffer.substring(0, this.sheetEditBuffer.length() - 1);
         }
         return;
      }
      boolean numeric = (typedChar >= '0' && typedChar <= '9') || typedChar == '.' || typedChar == '-';
      if (numeric && this.sheetEditBuffer.length() < 6) {
         this.sheetEditBuffer = this.sheetEditBuffer + typedChar;
      }
   }

   private void commitSheetEdit() {
      DoubleValue v = this.sheetEditingValue;
      this.sheetEditingValue = null;
      if (v == null) {
         return;
      }
      double parsed;
      try {
         parsed = Double.parseDouble(this.sheetEditBuffer);
      } catch (NumberFormatException ex) {
         return;
      }
      v.setValue(Math.max(this.sheetEditMin, Math.min(this.sheetEditMax, parsed)));
   }

   /** Queues a short success toast ("applied" / "reset"). */
   private void showSheetToast(String text, boolean success) {
      this.sheetToastText = text;
      this.sheetToastSuccess = success;
      this.sheetToastUntilMs = System.currentTimeMillis() + 2400L;
      this.sheetToastAnim = Math.max(this.sheetToastAnim, 0.15F);
   }

   /** Draws the toast as a glass pill centred near the bottom of the frame, sliding up as it fades out. */
   private void drawSheetToast() {
      if (this.sheetToastText == null) {
         return;
      }
      long now = System.currentTimeMillis();
      boolean showing = now < this.sheetToastUntilMs;
      if (!showing && this.sheetToastAnim <= 0.02F) {
         this.sheetToastText = null;
         return;
      }
      this.sheetToastAnim = UiAnimation.smooth(this.sheetToastAnim, showing ? 1.0F : 0.0F, 11.0F);
      float t = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.sheetToastAnim));
      if (t <= 0.01F) {
         return;
      }

      InterFontUtil bold = FontManager.interBold;
      int accent = UiTheme.accentColor();
      int tone = this.sheetToastSuccess ? UiTheme.enabledColor() : accent;
      float fs = 8.5F;
      float padX = 9.0F;
      float iconS = 9.0F;
      float gap = 6.0F;
      float tw = bold != null ? textWidth(bold, this.sheetToastText, fs) : 120.0F;
      float boxW = padX * 2.0F + iconS + gap + tw;
      float boxH = 20.0F;
      float bx = ((float)this.width - boxW) * 0.5F;
      // Slides in from the top edge.
      float by = 8.0F - (1.0F - t) * (boxH + 10.0F);
      float icy = by + boxH * 0.5F;

      LauncherBar.drawQuickPanelGlass(bx, by, boxW, boxH, boxH * 0.5F, t);
      LucideIcon icon = this.sheetToastSuccess ? LucideIcon.CHECK : LucideIcon.ROTATE_CCW;
      icon.drawCentered(bx + padX + iconS * 0.5F, icy, iconS, this.fade(tone, t), false);
      if (bold != null) {
         bold.drawStringAtSize(this.sheetToastText, bx + padX + iconS + gap,
            icy - textHeight(bold, fs) * 0.5F, fs, this.fade(0xFFFFFFFF, t), false);
      }
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      // All dragging (sheet, elements, sliders) is driven from the live cursor in computeLayout(), so the
      // motion is tied 1:1 to the render instead of to the discrete move events. The browser's scrollbar is
      // the one exception: it needs the raw press-move stream.
      if (this.browser.isOpen()) {
         this.browser.mouseDragged(mouseX, mouseY);
      }
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
   }

   @Override
   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      int wheel = Mouse.getEventDWheel();
      if (wheel == 0) {
         return;
      }
      if (this.browser.isOpen()) {
         this.browser.mouseScrolled(wheel / 120);
         return;
      }
      if (!this.hasModuleSheet() || this.modAnim < 0.5F) {
         return;
      }
      // A dropdown with more rows than its window scrolls on its own, and only while the cursor is over it.
      if (this.modDropdownOpen != null && this.modDropdownMaxScroll > 0.5F
            && RenderUtil.isHovered(this.modDropdownX, this.modDropdownY, this.modDropdownW, this.modDropdownH,
               this.pointerX, this.pointerY)) {
         this.modDropdownScroll -= (float)wheel / 120.0F * (26.0F * this.modU);
         this.modDropdownScroll = Math.max(0.0F, Math.min(this.modDropdownMaxScroll, this.modDropdownScroll));
         return;
      }
      this.modScroll -= (float)wheel / 120.0F * (MOD_ROW_H * this.modU);
      this.clampModScroll();
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      if (state == 0) {
         this.browser.mouseReleased();
         if (this.draggingWidget != null || this.resizingWidget != null) {
            this.draggingWidget = null;
            this.resizingWidget = null;
            this.guideX = -1.0F;
            this.guideY = -1.0F;
            VisualsConfigFile.saveNow();
         }
         this.sheetActiveSlider = null;
         this.sheetActiveTrack = null;
         this.sheetDragging = false;
         this.modDragging = false;
         this.modActiveSlider = null;
         this.modActiveColor = null;
         this.modActiveChannel = -1;
      }
      if (this.modColorPopup != null) {
         this.modColorPopup.mouseReleased(mouseX, mouseY, state);
      }
      super.mouseReleased(mouseX, mouseY, state);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      // RSHIFT is the launcher key: while the QuickMenu (including the Modules browser or a sheet) is
      // open, pressing it again hands over to the full module ClickGUI instead of closing the overlay.
      if (keyCode == Keyboard.KEY_RSHIFT) {
         this.openClickGui();
         return;
      }
      if (this.browser.isOpen()) {
         this.browser.keyTyped(typedChar, keyCode);
         return;
      }
      if (this.sheetEditingValue != null) {
         this.handleSheetEditKey(typedChar, keyCode);
         return;
      }
      if (keyCode == Keyboard.KEY_ESCAPE) {
         if (this.modColorOpen != null) {
            this.dismissModColorPicker();
         } else if (this.modDropdownOpen != null) {
            this.modDropdownOpen = null;
         } else if (this.barSheetOpen) {
            this.closeBarSheet();
         } else if (this.hasModuleSheet() && !this.modClosing) {
            this.closeModuleSheet();
         } else {
            this.beginClose();
         }
         return;
      }
      if (!this.barSheetOpen && !this.hasModuleSheet() && this.selectedWidget != null
            && this.selectedWidget.isActive() && this.nudgeSelection(keyCode)) return;
      super.keyTyped(typedChar, keyCode);
   }

   private boolean nudgeSelection(int keyCode) {
      int dx = keyCode == Keyboard.KEY_LEFT ? -1 : keyCode == Keyboard.KEY_RIGHT ? 1 : 0;
      int dy = keyCode == Keyboard.KEY_UP ? -1 : keyCode == Keyboard.KEY_DOWN ? 1 : 0;
      if ((dx == 0 && dy == 0) || !this.selectedWidget.canMove()) return false;
      HudEditorKit.Widget widget = this.selectedWidget;
      int step = isShiftKeyDown() ? 10 : 1;
      float x = widget.baseX(this.width);
      float y = widget.baseY(this.height);
      if (dx != 0) x = Math.max(0, Math.min(this.width - widget.width(), x + dx * step));
      if (dy != 0) y = Math.max(0, Math.min(this.height - widget.height(), y + dy * step));
      widget.setFromScreen(x, y, this.width, this.height);
      net.augustus.config.ConfigAutosave.markDirty();
      return true;
   }

   // ---------------------------------------------------------------------------------------------
   // Actions
   // ---------------------------------------------------------------------------------------------

   private void openClickGui() {
      ClickGui clickGui = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      Minecraft mc = Minecraft.getMinecraft();
      if (clickGui != null && !clickGui.isToggled()) {
         clickGui.setToggled(true);
      } else if (mc.currentScreen != Augustus.getInstance().getClickGui()) {
         mc.displayGuiScreen(Augustus.getInstance().getClickGui());
      }
   }

   private void beginClose() {
      if (!this.closing) {
         this.closing = true;
         this.closeBarSheet();
         this.closeModuleSheet();
         ClientSounds.playSound(ClientSounds.UI_CLOSE, 1.0F, 1.0F);
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Helpers
   // ---------------------------------------------------------------------------------------------

   private int fade(int argb, float alpha) {
      return UiTheme.scaleAlpha(argb, UiAnimation.clamp01(alpha));
   }

   private boolean hoverCircle(int mouseX, int mouseY, float cx, float cy, float r) {
      float dx = (float)mouseX - cx;
      float dy = (float)mouseY - cy;
      return dx * dx + dy * dy <= r * r;
   }

   private static float textWidth(InterFontUtil face, String text, float size) {
      if (face == null) {
         return 0.0F;
      }
      float eff = Math.max(1.0F, face.getEffectiveSize());
      return face.getStringWidth(text) * (size / eff);
   }

   private static float textHeight(InterFontUtil face, float size) {
      if (face == null) {
         return size * 0.72F;
      }
      float eff = Math.max(1.0F, face.getEffectiveSize());
      return face.getFontHeight() * (size / eff);
   }

   /** Shortens {@code text} with an ellipsis so it never exceeds {@code maxW} at the given size. */
   private static String truncate(InterFontUtil face, String text, float size, float maxW) {
      if (face == null || text == null || textWidth(face, text, size) <= maxW) {
         return text;
      }
      String ell = "…";
      int n = text.length();
      while (n > 0 && textWidth(face, text.substring(0, n) + ell, size) > maxW) {
         n--;
      }
      return text.substring(0, n) + ell;
   }

   /**
    * Word-wraps {@code text} onto at most two lines that fit {@code maxW}. The first line breaks on a word
    * boundary; whatever is left goes on the second and is ellipsised if it still does not fit. Short text
    * returns a single line, so rows only grow taller when a description genuinely needs the second line.
    */
   private static String[] wrapTwo(InterFontUtil face, String text, float size, float maxW) {
      if (face == null || text == null || textWidth(face, text, size) <= maxW) {
         return new String[]{text == null ? "" : text};
      }
      String[] words = text.split(" ");
      StringBuilder line1 = new StringBuilder();
      int i = 0;
      while (i < words.length) {
         String trial = line1.length() == 0 ? words[i] : line1.toString() + " " + words[i];
         if (line1.length() > 0 && textWidth(face, trial, size) > maxW) {
            break;
         }
         line1.setLength(0);
         line1.append(trial);
         i++;
      }
      StringBuilder line2 = new StringBuilder();
      for (; i < words.length; i++) {
         if (line2.length() > 0) {
            line2.append(' ');
         }
         line2.append(words[i]);
      }
      return new String[]{line1.toString(), truncate(face, line2.toString(), size, maxW)};
   }
}
