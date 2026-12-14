package net.augustus.ui.quickmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.augustus.ClientManagers;
import net.augustus.Augustus;
import net.augustus.font.FontManager;
import net.augustus.modules.Module;
import net.augustus.modules.ModuleManager;
import net.augustus.modules.render.HUD;
import net.augustus.render.RenderUtil;
import net.augustus.settings.DoubleValue;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

/**
 * The shared HUD-editor kit: the draggable element list and the transparent handle chrome.
 *
 * <h2>Bare white frame, floating options on hover</h2>
 * Every HUD module already draws its own real output behind the editor, so the kit authors none of it. The
 * selection frame is deliberately plain: a <b>square-cornered</b>, <b>white</b> hairline - no theme colour, no
 * glow, no name pill - so it reads as a measuring box rather than another surface. Hovering an element (or
 * its toolbar) reveals a small vertical glass toolbar to its side with the per-element actions: show/hide,
 * reset, close and the settings gear.
 */
public final class HudEditorKit {
   private HudEditorKit() {
   }

   public static final int BTN_NONE = -1;
   public static final int BTN_EYE = 0;
   public static final int BTN_RESET = 1;
   public static final int BTN_CLOSE = 2;
   public static final int BTN_GEAR = 3;

   // ---------------------------------------------------------------------------------------------
   // The element list
   // ---------------------------------------------------------------------------------------------

   /** One movable HUD element: identity, what it drives, and its footprint. */
   public static final class Widget {
      public final Module module;
      public final String label;
      public final String hint;
      public final LucideIcon icon;
      public final DoubleValue posX;
      public final DoubleValue posY;
      /** Base footprint in scaled-screen pixels, used when {@link #dynW}/{@link #dynH} are absent. */
      public final float w;
      public final float h;
      /** Optional live scale setting (module {@code scale}/{@code size}); null means a fixed footprint. */
      public final DoubleValue scale;
      public final double baseScale;

      /** 0..1 appear envelope, advanced by {@link #drawFrame} each frame. */
      public float presence = 1.0F;
      /** 0..1 hover envelope (element body or its toolbar). */
      public float hover;
      /** 0..1 toolbar reveal envelope. */
      public float toolbarAnim;
      // Resolved toolbar geometry for the frame, used by the screen for hit-testing.
      public float tbX;
      public float tbY;
      public float tbW;
      public float tbH;
      public float tbBtn;
      public float tbGap;
      /** Inner padding between the toolbar's glass edge and its buttons. */
      public float tbPad;
      /** Button index under the cursor this frame, or {@link #BTN_NONE}. */
      public int tbHovered = BTN_NONE;
      /** Smoothed nudge applied when a settings sheet would overlap this element (see the screen). */
      public float avoidX;
      public float avoidY;

      /** When set, the element's on-screen size is computed live (already scaled) instead of {@link #w}x{@link #h}. */
      private DoubleSupplier dynW;
      private DoubleSupplier dynH;
      /** When set, resolves which setting the resize handle drives (e.g. HUD size vs scale by mode). */
      private Supplier<DoubleValue> scalePicker;
      private Supplier<HudPlacement> placementSource;
      private HudPlacement placement;

      public Widget(Module module, String label, String hint, LucideIcon icon, DoubleValue posX, DoubleValue posY,
            float w, float h, DoubleValue scale) {
         this.module = module;
         this.label = label;
         this.hint = hint;
         this.icon = icon;
         this.posX = posX;
         this.posY = posY;
         this.w = w;
         this.h = h;
         this.scale = scale;
         this.baseScale = scale != null && scale.getValue() > 0.0 ? scale.getValue() : 1.0;
      }

      public Widget withDynamicSize(DoubleSupplier width, DoubleSupplier height) {
         this.dynW = width;
         this.dynH = height;
         return this;
      }

      public Widget withScalePicker(Supplier<DoubleValue> picker) {
         this.scalePicker = picker;
         return this;
      }

      public boolean isActive() {
         return this.module != null && this.module.isToggled();
      }

      /** The setting the resize handle edits right now, honouring a live picker when present. */
      public DoubleValue activeScale() {
         return this.scalePicker != null ? this.scalePicker.get() : this.scale;
      }

      public boolean canScale() {
         DoubleValue setting = this.activeScale();
         return setting != null && setting.isVisible();
      }

      public boolean canMove() {
         return this.posX.isVisible() || this.posY.isVisible();
      }

      Widget withPlacement(Supplier<HudPlacement> source) {
         this.placementSource = source;
         return this;
      }

      void updatePlacement() {
         this.placement = this.placementSource == null ? null : this.placementSource.get();
      }

      public float displayScale() {
         DoubleValue s = this.activeScale();
         if (s == null || this.baseScale <= 0.0) {
            return 1.0F;
         }
         float v = (float)(s.getValue() / this.baseScale);
         return Math.max(0.35F, Math.min(2.4F, v));
      }

      public float width() {
         if (this.placement != null) return Math.max(4.0F, this.placement.width);
         if (this.dynW != null) {
            try {
               return Math.max(4.0F, (float)this.dynW.getAsDouble());
            } catch (RuntimeException ignored) {
               // fall through to the static footprint
            }
         }
         return this.w * this.displayScale();
      }

      public float height() {
         if (this.placement != null) return Math.max(4.0F, this.placement.height);
         if (this.dynH != null) {
            try {
               return Math.max(4.0F, (float)this.dynH.getAsDouble());
            } catch (RuntimeException ignored) {
               // fall through to the static footprint
            }
         }
         return this.h * this.displayScale();
      }

      public float baseX(float fbW) {
         float offset = this.placement == null ? 0.0F : this.placement.left;
         return offset + (float)(this.posX.getValue() / 100.0 * this.travelX(fbW));
      }

      public float baseY(float fbH) {
         float offset = this.placement == null ? 0.0F : this.placement.top;
         return offset + (float)(this.posY.getValue() / 100.0 * this.travelY(fbH));
      }

      private float travelX(float width) {
         return Math.max(0.0F, width - (this.placement == null ? this.width() : this.placement.reserveX));
      }

      private float travelY(float height) {
         return Math.max(0.0F, height - (this.placement == null ? this.height() : this.placement.reserveY));
      }

      public float screenX(float fbW) {
         return this.avoidX + this.baseX(fbW);
      }

      public float screenY(float fbH) {
         return this.avoidY + this.baseY(fbH);
      }

      public void setFromScreen(float sx, float sy, float fbW, float fbH) {
         float offsetX = this.placement == null ? 0.0F : this.placement.left;
         float offsetY = this.placement == null ? 0.0F : this.placement.top;
         float tx = this.travelX(fbW);
         float ty = this.travelY(fbH);
         if (tx > 0 && this.posX.isVisible()) this.posX.setValue(100.0 * UiAnimation.clamp01((sx - offsetX) / tx));
         if (ty > 0 && this.posY.isVisible()) this.posY.setValue(100.0 * UiAnimation.clamp01((sy - offsetY) / ty));
      }

      public void setScaleFromFraction(float f) {
         DoubleValue s = this.activeScale();
         if (s != null) {
            double min = s.getMinValue();
            double max = s.getMaxValue();
            s.setValue(min + UiAnimation.clamp01(f) * (max - min));
         }
      }

      public float scaleFraction() {
         DoubleValue s = this.activeScale();
         if (s == null) {
            return 1.0F;
         }
         double min = s.getMinValue();
         double max = s.getMaxValue();
         if (max - min <= 0.0) {
            return 1.0F;
         }
         return UiAnimation.clamp01((float)((s.getValue() - min) / (max - min)));
      }
   }

   /** The draggable HUD elements, in draw order. */
   public static List<Widget> build() {
      List<Widget> list = new ArrayList<Widget>();
      ModuleManager mm = ClientManagers.moduleManager;
      if (mm == null) {
         return list;
      }
      if (mm.hud != null) {
         Widget hud = new Widget(mm.hud, "HUD", "Brand & FPS", LucideIcon.LAYOUT_GRID, mm.hud.xPos, mm.hud.yPos,
            116.0F, 24.0F, mm.hud.size);
         hud.withDynamicSize(() -> hudWidth(mm.hud), () -> hudHeight(mm.hud));
         hud.withScalePicker(() -> mm.hud.isImageLogoMode() ? mm.hud.size : mm.hud.getScaleSetting());
         list.add(hud);
      }
      list.add(new Widget(mm.arrayList, "ArrayList", "Active modules", LucideIcon.LIST,
            mm.arrayList.xPos, mm.arrayList.yPos, 104.0F, 20.0F, mm.arrayList.scale)
            .withScalePicker(() -> mm.arrayList.scale.isVisible() ? mm.arrayList.scale : mm.arrayList.fontSize)
            .withPlacement(() -> mm.arrayList.getHudPlacement(new ScaledResolution(Minecraft.getMinecraft()))));
      list.add(new Widget(mm.coordinates, "Coordinates", "XYZ position", LucideIcon.GLOBE,
            mm.coordinates.posX, mm.coordinates.posY, 96.0F, 12.0F, mm.coordinates.scale)
            .withPlacement(() -> mm.coordinates.hudPlacement));
      list.add(new Widget(mm.healthDisplay, "Health", "Health & absorption", LucideIcon.ACTIVITY,
            mm.healthDisplay.posX, mm.healthDisplay.posY, 48.0F, 16.0F, mm.healthDisplay.scale)
            .withPlacement(() -> mm.healthDisplay.hudPlacement));
      list.add(new Widget(mm.armorStatus, "ArmorStatus", "Armor & durability", LucideIcon.SHIELD,
            mm.armorStatus.posX, mm.armorStatus.posY, 52.0F, 20.0F, mm.armorStatus.scale)
            .withPlacement(() -> mm.armorStatus.hudPlacement));
      list.add(new Widget(mm.potionHUD, "PotionHUD", "Active effects", LucideIcon.ZAP,
            mm.potionHUD.xCoord, mm.potionHUD.yCoord, 142.0F, 32.0F, mm.potionHUD.scale)
            .withPlacement(() -> mm.potionHUD.hudPlacement));
      list.add(new Widget(mm.keyStrokes, "KeyStrokes", "Keys & clicks", LucideIcon.KEYBOARD,
            mm.keyStrokes.x, mm.keyStrokes.y, 58.0F, 58.0F, mm.keyStrokes.scale)
            .withPlacement(() -> new HudPlacement(mm.keyStrokes.scale.getValue() / hudScaleFactor(Minecraft.getMinecraft()),
                  0, 0, 58, 58, 58, 58)));
      add(list, mm.targetHud, "TargetHud", "Targeted player", LucideIcon.USER, mm.targetHud.xCoord, mm.targetHud.yCoord, 150.0F, 56.0F, null);
      list.add(new Widget(mm.scoreboard, "Scoreboard", "Sidebar", LucideIcon.FILE_TEXT,
            mm.scoreboard.positionX, mm.scoreboard.positionY, 120.0F, 30.0F, mm.scoreboard.scale)
            .withPlacement(() -> mm.scoreboard.hudPlacement));
      return list;
   }

   private static void add(List<Widget> list, Module module, String label, String hint, LucideIcon icon,
         DoubleValue px, DoubleValue py, float w, float h, DoubleValue scale) {
      if (module != null && px != null && py != null) {
         list.add(new Widget(module, label, hint, icon, px, py, w, h, scale));
      }
   }

   // ---------------------------------------------------------------------------------------------
   // The HUD module's real footprint, solved from its own settings
   // ---------------------------------------------------------------------------------------------

   private static final String[] HUD_IMAGE_MODES = new String[] { "Augustus", "Amogus", "Logo", "Fanart" };

   private static boolean imageMode(String mode) {
      for (String s : HUD_IMAGE_MODES) {
         if (s.equals(mode)) {
            return true;
         }
      }
      return false;
   }

   /** The GUI scale factor the module's own draw divides by (it works in framebuffer pixels). */
   private static float hudScaleFactor(Minecraft mc) {
      try {
         if (mc != null) {
            return Math.max(1, new ScaledResolution(mc).getScaleFactor());
         }
      } catch (RuntimeException ignored) {
         // fall through
      }
      return 1.0F;
   }

   // Image modes paint a 210x256 (Augustus) or 256x256 (Logo/Amogus/Fanart) quad of a larger PNG, so the
   // visible artwork sits inside that rect with transparent margins. These fractions are the measured alpha
   // bounds of each texture's drawn region, so the selection frame hugs the pixels the user actually sees.
   private static double imageArtWidthFrac(String mode) {
      if ("Augustus".equals(mode)) {
         return 0.881;
      }
      if ("Logo".equals(mode)) {
         return 0.802;
      }
      if ("Amogus".equals(mode)) {
         return 0.666;
      }
      return 1.0;
   }

   private static double imageArtHeightFrac(String mode) {
      if ("Augustus".equals(mode)) {
         return 0.818;
      }
      if ("Logo".equals(mode)) {
         return 0.880;
      }
      if ("Amogus".equals(mode)) {
         return 0.847;
      }
      return 1.0;
   }

   /** The on-screen width the HUD module actually paints for its current mode and scale. */
   private static double hudWidth(HUD hud) {
      String mode = hud.mode.getSelectedValue();
      Minecraft mc = Minecraft.getMinecraft();
      float sf = hudScaleFactor(mc);
      if (imageMode(mode)) {
         double d = hud.size.getValue();
         double n = "Augustus".equals(mode) ? 210.0 : 256.0;
         return n * d * imageArtWidthFrac(mode) / sf;
      }
      if ("Other".equals(mode)) {
         double d = hud.getScaleSetting().getValue();
         if (mc != null && mc.fontRendererObj != null) {
            // The wordmark is drawn inside an extra 1.5x matrix on top of the mode's own scale.
            double content = mc.fontRendererObj.getStringWidth("A") * 1.75 + mc.fontRendererObj.getStringWidth("ugustus");
            return content * 1.5 * d / sf;
         }
         return 120.0 * d / sf;
      }
      if ("Simple".equals(mode)) {
         String name = hud.clientName(hud.casing.getSelectedValue());
         if (FontManager.rubikBoldHud != null) {
            return (FontManager.rubikBoldHud.getStringWidth(name) + 6.0) / sf;
         }
         return 90.0 / sf;
      }
      if ("Xave".equals(mode)) {
         double d = hud.getScaleSetting().getValue();
         double w = FontManager.esp60 != null ? FontManager.esp60.getStringWidth(hud.clientName("UpperCase")) : 90.0;
         return w * d / sf;
      }
      // Basic / Ausustus
      double d = hud.getScaleSetting().getValue();
      if (mc != null && mc.fontRendererObj != null) {
         String name = Augustus.getInstance() != null ? Augustus.getInstance().getName() : "Augustus";
         String version = Augustus.getInstance() != null ? Augustus.getInstance().getVersion() : "v1.0";
         int head = mc.fontRendererObj.getStringWidth(name + " " + version);
         int clock = mc.fontRendererObj.getStringWidth(" (00:00 AM)");
         return (head + clock + 4.0) * d / sf;
      }
      return 140.0 * d / sf;
   }

   /** The on-screen height the HUD module actually paints for its current mode and scale. */
   private static double hudHeight(HUD hud) {
      String mode = hud.mode.getSelectedValue();
      Minecraft mc = Minecraft.getMinecraft();
      float sf = hudScaleFactor(mc);
      if (imageMode(mode)) {
         double d = hud.size.getValue();
         return 256.0 * d * imageArtHeightFrac(mode) / sf;
      }
      if ("Other".equals(mode)) {
         int fh = mc != null && mc.fontRendererObj != null ? mc.fontRendererObj.FONT_HEIGHT : 9;
         return (fh * 1.75 + 5.0) * 1.5 * hud.getScaleSetting().getValue() / sf;
      }
      if ("Simple".equals(mode)) {
         if (FontManager.rubikBoldHud != null) {
            return FontManager.rubikBoldHud.getStringHeight(hud.clientName(hud.casing.getSelectedValue())) * 1.12 / sf;
         }
         return 24.0 / sf;
      }
      if ("Xave".equals(mode)) {
         double d = hud.getScaleSetting().getValue();
         double fh = FontManager.esp60 != null ? FontManager.esp60.getFontHeight() : 24.0;
         return fh * d / sf;
      }
      int fh = mc != null && mc.fontRendererObj != null ? mc.fontRendererObj.FONT_HEIGHT : 9;
      return (fh + 1.0) * hud.getScaleSetting().getValue() / sf;
   }

   /** A representative icon for a module in the menu (a UI glyph, never a recreation of the element). */
   public static LucideIcon iconForModule(String moduleName) {
      String key = moduleName == null ? "" : moduleName.toLowerCase();
      if (key.equals("hud")) {
         return LucideIcon.LAYOUT_GRID;
      }
      if (key.startsWith("arraylist")) {
         return LucideIcon.LIST;
      }
      if (key.startsWith("coordinates") || key.startsWith("minimap")) {
         return LucideIcon.GLOBE;
      }
      if (key.startsWith("health")) {
         return LucideIcon.ACTIVITY;
      }
      if (key.startsWith("armor")) {
         return LucideIcon.SHIELD;
      }
      if (key.startsWith("potion")) {
         return LucideIcon.ZAP;
      }
      if (key.startsWith("keystroke")) {
         return LucideIcon.KEYBOARD;
      }
      if (key.startsWith("target")) {
         return LucideIcon.USER;
      }
      if (key.startsWith("tablist")) {
         return LucideIcon.LIST;
      }
      if (key.startsWith("scoreboard")) {
         return LucideIcon.FILE_TEXT;
      }
      if (key.startsWith("chat")) {
         return LucideIcon.USERS_GROUP;
      }
      if (key.startsWith("hotbar")) {
         return LucideIcon.BOXES;
      }
      if (key.startsWith("oldnotification")) {
         return LucideIcon.INFO_CIRCLE;
      }
      if (key.startsWith("notifications")) {
         return LucideIcon.BROADCAST;
      }
      if (key.startsWith("debug")) {
         return LucideIcon.FILE_TEXT;
      }
      if (key.startsWith("break")) {
         return LucideIcon.TOOL;
      }
      if (key.startsWith("serverpinger") || key.startsWith("ping")) {
         return LucideIcon.ACTIVITY;
      }
      if (key.startsWith("crosshair")) {
         return LucideIcon.CROSSHAIR;
      }
      if (key.startsWith("emojify") || key.startsWith("emoji")) {
         return LucideIcon.SPARKLES;
      }
      return LucideIcon.LAYOUT_GRID;
   }

   // ---------------------------------------------------------------------------------------------
   // The frame and the floating toolbar
   // ---------------------------------------------------------------------------------------------

   /**
    * Draws the editor chrome for one element and resolves its toolbar. It authors no pixels of the element
    * itself: a bare white square frame (+ a corner grip when the size can be changed) and, while hovered, a
    * vertical glass toolbar with the four per-element actions.
    */
   public static void drawFrame(Widget wg, float x, float y, float screenW, float screenH, boolean selected,
         float alpha, int mouseX, int mouseY) {
      wg.presence = UiAnimation.smooth(wg.presence, wg.isActive() ? 1.0F : 0.0F, 16.0F);
      float presence = UiAnimation.clamp01(wg.presence);
      if (presence < 0.02F) {
         wg.toolbarAnim = 0.0F;
         wg.tbW = 0.0F;
         wg.tbH = 0.0F;
         return;
      }
      alpha *= presence;
      float w = wg.width();
      float h = wg.height();
      if (w <= 1.0F || h <= 1.0F || alpha <= 0.01F) {
         wg.tbW = 0.0F;
         wg.tbH = 0.0F;
         return;
      }

      boolean overBody = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
       layoutToolbar(wg, x, y, screenW, screenH);
       boolean overToolbar = isOverToolbar(wg, x, y, screenW, screenH, mouseX, mouseY);
      boolean hovered = overBody || overToolbar;
      wg.hover = UiAnimation.smooth(wg.hover, hovered ? 1.0F : 0.0F, 16.0F);
      float hv = UiAnimation.clamp01(wg.hover);

      // Bare white measuring frame: square corners, no glow, no label, thin broken (dashed) hairline.
      float fill = (selected ? 0.05F : 0.0F) + 0.022F * hv;
      if (fill > 0.004F) {
         GlassRenderer.drawRoundedRect(x, y, w, h, 0.0F, fade(0xFFFFFFFF, fill * alpha));
      }
      float lineAlpha = selected ? 0.90F : (0.24F + 0.50F * hv);
      float thick = selected ? 0.95F : 0.6F;
      int line = fade(0xFFFFFFFF, lineAlpha * alpha);
      dashLine(x, y, x + w, y, thick, 5.0F, 4.0F, line);
      dashLine(x, y + h, x + w, y + h, thick, 5.0F, 4.0F, line);
      dashLine(x, y, x, y + h, thick, 5.0F, 4.0F, line);
      dashLine(x + w, y, x + w, y + h, thick, 5.0F, 4.0F, line);

       if ((selected || hovered) && wg.canScale()) {
          float gx = resizeGripX(wg, x);
          float gy = y + h;
          GlassRenderer.drawRoundedBox(gx - 3, gy - 3, 6, 6, 1, fade(0xFFFFFFFF, alpha),
                fade(0xFF1A122B, alpha), 1);
       }
       wg.toolbarAnim = UiAnimation.smooth(wg.toolbarAnim, hovered || selected ? 1.0F : 0.0F, 15.0F);
      wg.tbHovered = BTN_NONE;
      if (wg.toolbarAnim > 0.02F) {
         drawToolbar(wg, hv, alpha, mouseX, mouseY);
      }
   }

   /** Places the vertical toolbar just outside the element, flipping sides when it would leave the screen. */
   private static void layoutToolbar(Widget wg, float x, float y, float screenW, float screenH) {
      float w = wg.width();
      float h = wg.height();
      float btn = Math.max(13.0F, Math.min(18.0F, Math.min(w, h) * 0.34F));
      float gap = 3.5F;
      float pad = 3.5F;
      float barW = btn + pad * 2.0F;
      float barH = btn * 4.0F + gap * 3.0F + pad * 2.0F;
      float bx = x + w + 6.0F;
      if (bx + barW > screenW - 4.0F) {
         bx = x - 6.0F - barW;              // flip to the left of the element
      }
      bx = Math.max(4.0F, Math.min(screenW - barW - 4.0F, bx));
      float by = Math.min(y, y + h - barH);
      by = Math.max(4.0F, Math.min(screenH - barH - 4.0F, by));
      wg.tbX = bx;
      wg.tbY = by;
      wg.tbW = barW;
      wg.tbH = barH;
      wg.tbBtn = btn;
      wg.tbGap = gap;
      wg.tbPad = pad;
   }

   private static float buttonCy(Widget wg, int index) {
      return wg.tbY + wg.tbPad + wg.tbBtn * 0.5F + (float)index * (wg.tbBtn + wg.tbGap);
   }

   private static float buttonCx(Widget wg) {
      return wg.tbX + wg.tbW * 0.5F;
   }

   public static boolean isOverToolbar(Widget wg, float x, float y, float screenW, float screenH, int mouseX, int mouseY) {
      if (wg.tbW <= 0.0F || wg.tbH <= 0.0F) {
         layoutToolbar(wg, x, y, screenW, screenH);
      }
      return RenderUtil.isHovered(wg.tbX, wg.tbY, wg.tbW, wg.tbH, mouseX, mouseY);
   }

   /** Which toolbar button is under the cursor, or {@link #BTN_NONE}. Uses the geometry resolved on the draw. */
   public static int toolbarHit(Widget wg, int mouseX, int mouseY) {
      if (wg.tbW <= 0.0F || wg.tbBtn <= 0.0F || wg.toolbarAnim < 0.25F) {
         return BTN_NONE;
      }
      for (int i = 0; i < 4; i++) {
         float cx = buttonCx(wg);
         float cy = buttonCy(wg, i);
         float r = wg.tbBtn * 0.5F;
         float dx = (float)mouseX - cx;
         float dy = (float)mouseY - cy;
         if (dx * dx + dy * dy <= r * r) {
            return i;
         }
      }
      return BTN_NONE;
   }

   private static void drawToolbar(Widget wg, float bodyHover, float alpha, int mouseX, int mouseY) {
      float a = UiAnimation.easeOutCubic(UiAnimation.clamp01(wg.toolbarAnim)) * alpha;
      if (a <= 0.01F) {
         return;
      }
       float bx = wg.tbX;
      float by = wg.tbY;
      float bw = wg.tbW;
      float bh = wg.tbH;
      float r = Math.min(bw * 0.5F, 12.0F);
      LauncherBar.drawQuickPanelGlass(bx, by, bw, bh, r, a);

      LucideIcon[] icons = new LucideIcon[] {
         LucideIcon.EYE, LucideIcon.ROTATE_CCW, LucideIcon.CLOSE, LucideIcon.SETTINGS
      };
      for (int i = 0; i < 4; i++) {
         float cx = bx + bw * 0.5F;
         float cy = wg.tbY + wg.tbPad + wg.tbBtn * 0.5F + (float)i * (wg.tbBtn + wg.tbGap);
         float r2 = wg.tbBtn * 0.5F;
         float dx = (float)mouseX - (wg.tbX + wg.tbW * 0.5F);
         float dy = (float)mouseY - (wg.tbY + wg.tbPad + wg.tbBtn * 0.5F + (float)i * (wg.tbBtn + wg.tbGap));
         boolean hov = dx * dx + dy * dy <= r2 * r2;
         if (hov) {
            wg.tbHovered = i;
         }
         float hh = UiTheme.smoothState("hudtb." + wg.label + "." + i, hov ? 1.0F : 0.0F);
         if (hh > 0.01F) {
            GlassRenderer.drawCircle(cx, cy, r2 * 0.92F, fade(0xFFFFFFFF, 0.16F * hh * a));
         }
         icons[i].drawCentered(cx, cy, wg.tbBtn * (0.52F + 0.06F * hh),
            fade(0xFFFFFFFF, (0.82F + 0.18F * hh) * a), false);
      }
   }

    public static boolean resizeFromLeft(Widget wg) {
       return wg.placement != null && wg.placement.left < -wg.placement.width * 0.5F;
    }

    private static float resizeGripX(Widget wg, float x) {
       return resizeFromLeft(wg) ? x : x + wg.width();
    }

    public static boolean isOverResizeGrip(Widget wg, float x, float y, int mx, int my) {
      if (!wg.canScale()) {
         return false;
      }
       return Math.abs(mx - resizeGripX(wg, x)) <= 7.0F && Math.abs(my - y - wg.height()) <= 7.0F;
   }

   // ---------------------------------------------------------------------------------------------
   // Helpers
   // ---------------------------------------------------------------------------------------------

   /** Draws one straight dashed segment of the selection frame. */
   private static void dashLine(float x1, float y1, float x2, float y2, float thickness, float dash, float gap,
         int argb) {
      float dx = x2 - x1;
      float dy = y2 - y1;
      float len = (float)Math.sqrt(dx * dx + dy * dy);
      if (len <= 0.01F) {
         return;
      }
      float ux = dx / len;
      float uy = dy / len;
      boolean horizontal = Math.abs(dy) < 0.001F;
      float t = 0.0F;
      while (t < len) {
         float seg = Math.min(dash, len - t);
         float a1 = t;
         float a2 = t + seg;
         if (horizontal) {
            float sx = x1 + ux * a1;
            float ex = x1 + ux * a2;
            GlassRenderer.drawRoundedRect(Math.min(sx, ex), y1 - thickness * 0.5F, Math.abs(ex - sx), thickness, 0.0F,
               argb);
         } else {
            float sy = y1 + uy * a1;
            float ey = y1 + uy * a2;
            GlassRenderer.drawRoundedRect(x1 - thickness * 0.5F, Math.min(sy, ey), thickness, Math.abs(ey - sy), 0.0F,
               argb);
         }
         t += dash + gap;
      }
   }

   static int fade(int argb, float a) {
      return UiTheme.scaleAlpha(argb, UiAnimation.clamp01(a));
   }
}
