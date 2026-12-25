package net.augustus.ui.quickmenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.modules.Module;
import net.augustus.modules.ModuleManager;
import net.augustus.modules.render.ClickGui;
import net.augustus.render.RenderUtil;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MaskedTexture;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.render.BlurComponent;
import net.augustus.utils.render.KawaseBlurEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/**
 * The AUGUSTUS launcher: one glass capsule carrying the brand on the left and the two first actions in
 * the middle, with the settings gear as a free-standing circular button at its right end.
 *
 * <h2>Where the numbers come from</h2>
 * Every metric below is a fraction of the capsule's own height, and those fractions were measured on the
 * target render rather than guessed (work/pill/spec.py prints them straight off the image): the capsule is
 * 8.7 capsule-heights wide, the wordmark's capitals are 0.167 of it tall, the active pill is 0.8 of it
 * tall and 2.57 wide, and the gear is a 0.93-high circle sitting 0.33 capsule-heights clear of the right
 * cap. Authoring the bar this way means one unit - the capsule height - drives everything, so the pill
 * keeps its exact shape at any frame size instead of drifting into a different object as it shrinks.
 *
 * <h2>Why there is no recessed trough any more</h2>
 * An earlier revision nested the two actions inside a darker well with hairline dividers between the
 * brand, the well and the gear. The target render has none of that: CLICKGUI floats on the glass as a
 * violet pill, "+ ADD HUD" is bare type beside it, and the only separations are air. Drawing the well
 * again would fight the reference, so the space between the actions is now empty glass and the gear is
 * outside the capsule instead of inside its right cap.
 *
 * <h2>How the glass is actually glass</h2>
 * The capsule body samples the real frame through {@link KawaseBlurEngine} (the same multi-pass Kawase
 * pyramid the menus use) and then tints it violet, so the world is genuinely blurred behind the pill
 * instead of dimmed. The bloom around the violet action pill, the rim highlight and the specular skirt are
 * then drawn over that sample, which is what keeps the pill legible on a bright sky and on dark grass
 * alike - and why the pill's own glow is allowed to spill past the capsule's edges, exactly as it does in
 * the target.
 *
 * <p>The bar is drawn in staggered envelopes (shell, brand, pill, hud, gear) so the caller owns no
 * choreography: {@link #draw} takes a single 0..1 reveal value and the entrance resolves from it.
 */
public final class LauncherBar {
   public static final int HIT_NONE = -1;
   public static final int HIT_PRIMARY = 0;
   public static final int HIT_SECONDARY = 1;
   public static final int HIT_GEAR = 2;
   /** Expanded (browser) layout hits: the search field followed by the three view-mode buttons. */
   public static final int HIT_SEARCH = 3;
   public static final int HIT_MODE_BASE = 4;

   public static final int SOUND_NONE = 0;
   public static final int SOUND_HOVER = 1;
   public static final int SOUND_CLICK = 2;

   private static final String LABEL_PRIMARY = "CLICKGUI";
   private static final String LABEL_SECONDARY = "ADD HUD";
   private static final String WORDMARK = "AUGUSTUS";

   // ---------------------------------------------------------------------------------------------
   // Design metrics. 1.00 = the capsule's height, so every value is "how tall is this, in capsule
   // heights" and the ratios survive any frame size.
   //
   // These were re-measured off the target render (work/pill/spec.py) after the first cut of the bar
   // turned out visibly wrong: the earlier revision had taken the *rim* of the capsule, which is puffed
   // out by ~10 px of Kawase blur on each side, as the capsule's edge, and had then read the blurred sky
   // band behind the barbell as the capsule's interior. Both mistakes shrank the capsule on paper and left
   // two of the ratios badly oversized once they were rendered:
   //   * the active pill came out 0.84 of the capsule's height (nearly its full inner height, with no air
   //     above or below) instead of 0.36;
   //   * the wordmark and the action labels came out 0.44 of the capsule's height instead of 0.165, so the
   //     bar read as "huge text in a small box" - exactly the chunky look the target does not have.
   // Measuring the *text* first and deriving the capsule from it (the caps are a known 0.73 of their font
   // size, so they bound the capsule from the inside) gives numbers that hold up at any frame size.
   // ---------------------------------------------------------------------------------------------
   private static final float BRAND_PAD = 0.28F;       // capsule's left cap -> the brand mark
   private static final float MARK_H = 0.66F;          // A mark height inside capsule
   private static final float MARK_WORD_GAP = 0.36F;
   private static final float WORD_SIZE = 0.275F;
   private static final float WORD_WIDTH = 2.30F;      // tracked width target, letter spacing included
   private static final float PILL_GAP = 0.36F;
   private static final float PILL_H = 0.72F;          // active pill inside the capsule
   private static final float PILL_PAD_X = 0.40F;
   private static final float PILL_ICON = 0.28F;
   private static final float PILL_ICON_GAP = 0.16F;
   private static final float PILL_TEXT_WIDTH = 1.18F;
   private static final float ITEM_SIZE = 0.20F;
   private static final float HUD_GAP = 0.38F;
   private static final float HUD_ICON = 0.24F;
   private static final float HUD_ICON_GAP = 0.14F;
   private static final float HUD_TEXT_WIDTH = 1.02F;
   private static final float TAIL_PAD = 0.44F;        // last glyph -> the capsule's right cap
   private static final float GEAR_GAP = 0.28F;        // gap between capsule and circle gear button
   private static final float GEAR_D = 0.92F;          // circle gear diameter
   private static final float GEAR_ICON = 0.40F;
   private static final float HUD_HIT_PAD = 0.24F;     // invisible padding that makes the bare text clickable

   private static final float HEIGHT_FRACTION = 0.058F;
   private static final float WIDTH_FRACTION = 0.300F;
   private static final float MIN_H = 22.0F;
   private static final float MAX_H = 38.0F;

   // ---------------------------------------------------------------------------------------------
   // Expanded ("browser navbar") metrics. Same unit as above; only the tail changes, the brand and the
   // height are shared so the transition reads as the capsule opening up rather than a swap.
   // ---------------------------------------------------------------------------------------------
   private static final float EXP_WORD_GAP = 0.72F;      // wordmark -> the search field
   private static final float EXP_FIELD_H = 0.78F;
   private static final float EXP_FIELD_W = 4.60F;
   private static final float EXP_FIELD_PAD = 0.32F;
   private static final float EXP_FIELD_ICON = 0.30F;
   private static final float EXP_FIELD_ICON_GAP = 0.18F;
   private static final float EXP_FIELD_TEXT_SIZE = 0.195F;
   private static final float EXP_SEARCH_MODE_GAP = 0.50F;
   private static final float EXP_MODES_PAD = 0.06F;
   private static final float EXP_MODE_H = 0.56F;
   private static final float EXP_MODE_W = 0.74F;
   private static final float EXP_MODE_GAP = 0.04F;
   private static final float EXP_MODE_ICON = 0.28F;
   private static final float EXP_MODES_PILL_GAP = 0.72F;
   private static final float EXP_TAIL_PAD = 0.30F;
   /** How far above centre the bar rises once the browser is open ("a few good pixels, not the sky"). */
   private static final float EXPAND_LIFT_FRACTION = 0.440F;
   private static final float EXP_WIDTH_FRACTION = 0.660F;

   private static final int SHADOW_COLOR = 0x99020308;

   private final MaskedTexture brandMark = MaskedTexture.of("/assets/augustus/textures/menu/logo_mark.png");

   // Layout, in screen pixels.
   private float scale = 1.0F;
   private float pivotX;
   private float pivotY;
   private float revealScale = 1.0F;
   private float targetShiftX;
   private float shiftX;
   private float capX;
   private float capY;
   private float capW;
   private float capH;
   private float capR;
   private float markX;
   private float markY;
   private float markW;
   private float markH;
   private float wordX;
   private float wordY;
   private float wordSize;
   private float wordW;
   private float wordTrack;
   private float pillX;
   private float pillY;
   private float pillW;
   private float pillH;
   private float pillIcon;
   private float pillIconGap;
   private float pillTextSize;
   private float pillTextX;
   private float pillTextY;
   private float pillTrack;
   private float hudX;
   private float hudW;
   private float hudIcon;
   private float hudIconGap;
   private float hudTextX;
   private float hudTextY;
   private float hudTextSize;
   private float hudTrack;
   private float gearX;
   private float gearY;
   private float gearD;
   private float gearIcon;

   // Interaction state.
   private float primaryHover;
   private float primaryPress;
   private float secondaryHover;
   private float secondaryPress;
   private float gearHover;
   private float gearPress;
   private int hovered = HIT_NONE;
   private int pendingSound = SOUND_NONE;
   private float cursorLight = 0.0F;

   // Bar placement state.
   private float offsetY;
   /** While the module settings sheet is open the whole bar rises to the top edge so it stays clear. */
   private boolean topPinned;
   private float topPinAnim;
   private float lastScreenW;
   private float lastScreenH;

   // Expanded (browser navbar) state and geometry.
   private boolean expanded;
   private float expandAnim;
   private float expCapW;
   private float expCapXFinal;
   private float expFieldW;
   private float expFieldH;
   private float expFieldIcon;
   private float expSearchTextSize;
   private float expModesW;
   private float expModesH;
   private float expModeW;
   private float expModeH;
   private float expModeIcon;
   private float expSearchX;
   private float expSearchY;
   private float expModesX;
   private float expModeY;
   private int viewMode;
   private String searchText = "";
   private float searchHover;
   private final float[] modeHover = new float[3];
   private int hoveredMode = -1;

   // ---------------------------------------------------------------------------------------------
   // Layout
   // ---------------------------------------------------------------------------------------------

   /**
    * Resolves the bar's geometry for the current frame. Called every frame before {@link #draw}: the unit
    * depends on the frame size and every rectangle below is derived from live text metrics, so nothing can
    * be cached across frames without going stale on a resize.
    */
   public void layout(float screenWidth, float screenHeight) {
      this.lastScreenW = screenWidth;
      this.lastScreenH = screenHeight;

      this.pivotX = screenWidth * 0.5F;
      this.pivotY = screenHeight * 0.5F;

      this.expandAnim = UiAnimation.smooth(this.expandAnim, this.expanded ? 1.0F : 0.0F,
         this.expanded ? 13.0F : 16.0F);
      float e = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.expandAnim));

      // The unit is whatever fits both budgets, and the width budget needs the aspect *before* there is a
      // unit: probe at a fixed height, measure what the metrics produce, then solve for the real height.
      this.applyMetrics(100.0F);
      float normalAspect = this.capW / 100.0F;
      float expAspect = this.expCapW / 100.0F;
      float aspect = normalAspect + (expAspect - normalAspect) * e;
      float widthFraction = WIDTH_FRACTION + (EXP_WIDTH_FRACTION - WIDTH_FRACTION) * e;
      float byHeight = screenHeight * HEIGHT_FRACTION;
      float byWidth = screenWidth * widthFraction / Math.max(0.001F, aspect);
      float unit = Math.max(MIN_H, Math.min(MAX_H, Math.min(byHeight, byWidth)));
      // Ease the top-pin in/out so the rise to the top edge (module sheet) is as smooth as the rest.
      this.topPinAnim = UiAnimation.smooth(this.topPinAnim, this.topPinned ? 1.0F : 0.0F, 9.0F);
      float pinEase = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.topPinAnim));
      float pinLift = Math.max(0.0F, screenHeight * 0.5F - unit * 0.50F);
      // Lift the whole bar (and the menu anchored under it) much higher when the browser opens, but never
      // let the capsule leave the top edge on short screens.
      float maxExpandLift = Math.max(0.0F, screenHeight * 0.5F - unit * 0.5F - 18.0F);
      float expandLift = Math.min(screenHeight * EXPAND_LIFT_FRACTION, maxExpandLift) * e;
      this.offsetY = -pinLift * pinEase - expandLift;
      this.shiftX = UiAnimation.smooth(this.shiftX, this.targetShiftX, 10.0F);
      this.applyMetrics(unit);
      this.place();
   }

   /** Sizes every element for one capsule height. Text tracking is solved from the measured widths. */
   private void applyMetrics(float unit) {
      this.scale = unit;
      float u = unit;
      InterFontUtil wordFace = wordFace();
      InterFontUtil itemFace = itemFace();

      this.markH = MARK_H * u;
      this.markW = this.markH * this.markAspect();
      this.wordSize = WORD_SIZE * u;
      this.wordW = WORD_WIDTH * u;
      this.wordTrack = trackingFor(wordFace, WORDMARK, this.wordSize, this.wordW);

      this.pillTextSize = ITEM_SIZE * u;
      this.pillIcon = PILL_ICON * u;
      this.pillIconGap = PILL_ICON_GAP * u;
      float pillTextW = PILL_TEXT_WIDTH * u;
      this.pillTrack = trackingFor(itemFace, LABEL_PRIMARY, this.pillTextSize, pillTextW);
      this.pillW = PILL_PAD_X * 2.0F * u + this.pillIcon + this.pillIconGap + pillTextW;
      this.pillH = PILL_H * u;

      this.hudTextSize = ITEM_SIZE * u;
      this.hudIcon = HUD_ICON * u;
      this.hudIconGap = HUD_ICON_GAP * u;
      float hudTextW = HUD_TEXT_WIDTH * u;
      this.hudTrack = trackingFor(itemFace, LABEL_SECONDARY, this.hudTextSize, hudTextW);
      this.hudW = this.hudIcon + this.hudIconGap + hudTextW;

      this.capH = u;
      this.capR = u * 0.5F;
      this.capW = BRAND_PAD * u + this.markW + MARK_WORD_GAP * u + this.wordW + PILL_GAP * u + this.pillW
         + HUD_GAP * u + this.hudW + TAIL_PAD * u;

      this.gearD = GEAR_D * u;
      this.gearIcon = GEAR_ICON * u;

      // Expanded row geometry (see the EXP_* ratios). The brand, pill and gear keep their normal sizes, so
      // only the tail grows and the capsule reads as the same object opening up.
      this.expFieldH = EXP_FIELD_H * u;
      this.expFieldW = EXP_FIELD_W * u;
      this.expFieldIcon = EXP_FIELD_ICON * u;
      this.expSearchTextSize = EXP_FIELD_TEXT_SIZE * u;
      this.expModeH = EXP_MODE_H * u;
      this.expModeW = EXP_MODE_W * u;
      this.expModeIcon = EXP_MODE_ICON * u;
      this.expModesW = 2.0F * EXP_MODES_PAD * u + 3.0F * this.expModeW + 2.0F * EXP_MODE_GAP * u;
      this.expModesH = this.expModeH + 2.0F * EXP_MODES_PAD * u;
      float brandW = BRAND_PAD * u + this.markW + MARK_WORD_GAP * u + this.wordW;
      this.expCapW = brandW + EXP_WORD_GAP * u + this.expFieldW + EXP_SEARCH_MODE_GAP * u + this.expModesW
         + EXP_MODES_PILL_GAP * u + this.pillW + EXP_TAIL_PAD * u;
   }

   /** Places the elements along the capsule's own axis, then centres the capsule *and* the gear as a unit. */
   private void place() {
      float u = this.scale;
      float e = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.expandAnim));
      InterFontUtil wordFace = wordFace();
      InterFontUtil itemFace = itemFace();

      // Normal capsule (detached gear) and expanded capsule (gear inside) are both centred as a unit, so
      // interpolating the two reads as one object growing rather than two swapping.
      float normalCapW = this.capW;
      float normalAssembly = normalCapW + GEAR_GAP * u + this.gearD;
      float normalCapX = this.pivotX - normalAssembly * 0.5F + this.shiftX;
      float expAssembly = this.expCapW + GEAR_GAP * u + this.gearD;
      float expCapX = this.pivotX - expAssembly * 0.5F + this.shiftX;

      this.capX = normalCapX + (expCapX - normalCapX) * e;
      this.capY = this.pivotY + this.offsetY - this.capH * 0.5F;
      this.capW = normalCapW + (this.expCapW - normalCapW) * e;
      // The fully-expanded capsule rect, held constant through the transition so a panel anchored to the
      // bar (the HUD browser) does not resize - and therefore re-rasterise its icons - every frame.
      this.expCapXFinal = expCapX;

      // Brand (shared, so it never moves).
      float cursor = this.capX + BRAND_PAD * u;
      this.markX = cursor;
      this.markY = this.capY + (this.capH - this.markH) * 0.5F;
      cursor += this.markW + MARK_WORD_GAP * u;
      this.wordX = cursor;
      this.wordY = this.capY + (this.capH - textVisualHeight(wordFace, this.wordSize)) * 0.5F;

      // Normal tail: [+ CLICKGUI pill] [+ ADD HUD] | (gear outside).
      float normalPillX = this.wordX + this.wordW + PILL_GAP * u;
      this.hudX = normalPillX + this.pillW + HUD_GAP * u;
      this.hudTextX = this.hudX + this.hudIcon + this.hudIconGap;
      this.hudTextY = this.capY + (this.capH - textVisualHeight(itemFace, this.hudTextSize)) * 0.5F;

      // Expanded tail: [search] [view modes] [+ CLICKGUI] | (gear outside, same rule as the normal bar).
      float brandW = BRAND_PAD * u + this.markW + MARK_WORD_GAP * u + this.wordW;
      float c = expCapX + brandW + EXP_WORD_GAP * u;
      this.expSearchX = c;
      this.expSearchY = this.capY + (this.capH - this.expFieldH) * 0.5F;
      c += this.expFieldW + EXP_SEARCH_MODE_GAP * u;
      this.expModesX = c;
      this.expModeY = this.capY + (this.capH - this.expModesH) * 0.5F;
      c += this.expModesW + EXP_MODES_PILL_GAP * u;
      float expPillX = c;

      // The pill slides to its expanded slot; the gear always trails the capsule at the same gap.
      this.pillX = normalPillX + (expPillX - normalPillX) * e;
      this.pillY = this.capY + (this.capH - this.pillH) * 0.5F;
      this.pillTextX = this.pillX + PILL_PAD_X * u + this.pillIcon + this.pillIconGap;
      this.pillTextY = this.pillY + (this.pillH - textVisualHeight(itemFace, this.pillTextSize)) * 0.5F;

      this.gearX = this.capX + this.capW + GEAR_GAP * u;
      this.gearY = this.capY + (this.capH - this.gearD) * 0.5F;
   }

   private float markAspect() {
      return this.brandMark.isReady() && this.brandMark.getAspect() > 0.0F ? this.brandMark.getAspect() : 0.911F;
   }

   // ---------------------------------------------------------------------------------------------
   // Drawing
   // ---------------------------------------------------------------------------------------------

   /**
    * Draws the whole bar. {@code reveal} is the entrance envelope (0 hidden, 1 settled) and drives every
    * staggered element; {@code time} is seconds since the screen opened and drives the pill's slow pulse;
    * {@code interactive} is false while the screen is closing, so a fade-out cannot start a hover.
    */
   public void draw(float mouseX, float mouseY, float reveal, float time, boolean interactive) {
      float raw = UiAnimation.clamp01(reveal);
      if (raw <= 0.002F) {
         this.pendingSound = SOUND_NONE;
         return;
      }
      float env = UiAnimation.easeOutCubic(raw);

      float shell = seg(env, 0.0F, 0.65F);
      float brand = seg(env, 0.12F, 0.68F);
      float primary = seg(env, 0.24F, 0.78F);
      float secondary = seg(env, 0.34F, 0.88F);
      float gear = seg(env, 0.44F, 0.96F);

      this.revealScale = 0.92F + 0.08F * shell;
      this.cursorLight = UiAnimation.smooth(this.cursorLight,
         interactive && RenderUtil.isHovered(this.capX, this.capY, this.capW, this.capH, Math.round(mouseX),
            Math.round(mouseY)) ? 1.0F : 0.0F, 9.0F);

      this.updateInteraction(mouseX, mouseY, interactive, primary, secondary, gear);

      float ex = UiAnimation.easeOutCubic(UiAnimation.clamp01(this.expandAnim));
      this.drawBloom(shell, env);
      this.drawCapsule(shell, mouseX, mouseY);
      this.drawBrand(brand);
      this.drawNavbarExtras(seg(ex, 0.40F, 1.0F) * shell);
      this.drawPrimary(primary, time);
      this.drawSecondary(secondary * (1.0F - ex));
      this.drawGear(gear);
   }

   /**
    * The expanded row's extra controls: the "Search modules..." field and the three view-mode buttons.
    * Faded in by {@code env} once the capsule has opened, so they never poke out of a half-grown bar.
    */
   private void drawNavbarExtras(float env) {
      if (env <= 0.005F) {
         return;
      }
      float u = this.scale;
      int accent = UiTheme.accentColor();
      InterFontUtil face = itemFace();

      // Search field.
      float x = this.expSearchX;
      float y = this.expSearchY;
      float w = this.expFieldW;
      float h = this.expFieldH;
      float r = h * 0.5F;
      int border = this.searchHover > 0.01F
         ? UiTheme.lerpArgb(UiTheme.withAlpha(accent, 235), 0xFFFFFFFF, 0.15F * this.searchHover)
         : UiTheme.withAlpha(accent, 150);
      gradientBox(x, y, w, h, r,
         this.fadeAlpha(UiTheme.lerpArgb(0xFF0E0D16, accent, 0.04F), (0.52F + 0.14F * this.searchHover) * env),
         this.fadeAlpha(0xFF09080F, (0.58F + 0.14F * this.searchHover) * env),
         this.fadeAlpha(border, (0.55F + 0.45F * this.searchHover) * env), 1.0F, 0.10F);
      float icon = this.expFieldIcon;
      LucideIcon.SEARCH.drawCentered(this.sx(x + EXP_FIELD_PAD * u + icon * 0.5F), this.sy(y + h * 0.5F),
         this.sw(icon), this.fadeAlpha(0xFF9C9CAE, env), false);
      if (face != null) {
         boolean empty = this.searchText == null || this.searchText.isEmpty();
         String txt = empty ? "Search modules..." : this.searchText;
         int col = empty ? 0xFF75758A : 0xFFE7E7F0;
         tracked(face, txt, this.sx(x + EXP_FIELD_PAD * u + icon + EXP_FIELD_ICON_GAP * u),
            this.sy(y + (h - textVisualHeight(face, this.expSearchTextSize)) * 0.5F),
            this.sw(this.expSearchTextSize), 0.0F, this.fadeAlpha(col, env), false);
      }

      // View-mode segmented control: one trough, the active segment filled (like the sheet button groups).
      LucideIcon[] icons = { LucideIcon.LAYOUT_GRID, LucideIcon.LIST, LucideIcon.LAYOUT_COLUMNS };
      gradientBox(this.expModesX, this.expModeY, this.expModesW, this.expModesH, this.expModesH * 0.32F,
         this.fadeAlpha(0x33000000, 0.85F * env), this.fadeAlpha(0x22000000, 0.85F * env),
         this.fadeAlpha(UiTheme.withAlpha(accent, 150), 0.9F * env), 1.0F, 0.08F);
      for (int i = 0; i < icons.length; i++) {
         float bx = this.expModesX + EXP_MODES_PAD * u + (float)i * (this.expModeW + EXP_MODE_GAP * u);
         float by = this.expModeY + EXP_MODES_PAD * u;
         boolean active = this.viewMode == i;
         float hov = this.modeHover[i];
         float rr = this.expModeH * 0.32F;
         if (active) {
            gradientBox(bx, by, this.expModeW, this.expModeH, rr,
               this.fadeAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.16F), (0.92F + 0.08F * hov) * env),
               this.fadeAlpha(UiTheme.lerpArgb(accent, 0xFF0A0714, 0.22F), 0.96F * env),
               this.fadeAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.50F), 0.34F * env), 1.0F, 0.16F);
         } else if (hov > 0.01F) {
            gradientBox(bx, by, this.expModeW, this.expModeH, rr,
               this.fadeAlpha(0x1EFFFFFF, 0.6F * hov * env), this.fadeAlpha(0x0C000000, 0.5F * hov * env),
               this.fadeAlpha(0x24FFFFFF, 0.4F * hov * env), 1.0F, 0.08F);
         }
         int col = active ? 0xFFFFFFFF : UiTheme.lerpArgb(0xFF9C9CAE, 0xFFFFFFFF, hov);
         icons[i].drawCentered(this.sx(bx + this.expModeW * 0.5F), this.sy(by + this.expModeH * 0.5F),
            this.sw(this.expModeIcon), this.fadeAlpha(col, env), false);
      }
   }

   /** Screen -> design transform around the bar's centre, used by every primitive below. */
   private float sx(float designX) {
      return this.pivotX + (designX - this.pivotX) * this.revealScale;
   }

   private float sy(float designY) {
      return this.pivotY + (designY - this.pivotY) * this.revealScale;
   }

   private float sw(float designLength) {
      return designLength * this.revealScale;
   }

   private void gradientBox(float x, float y, float w, float h, float r, int top, int bottom, int border,
         float borderWidth, float topHighlight) {
      GlassRenderer.drawRoundedGradientBox(this.sx(x), this.sy(y), this.sw(w), this.sw(h), this.sw(r), top, bottom,
         border, borderWidth, topHighlight);
   }

   private void outline(float x, float y, float w, float h, float r, int border, float borderWidth) {
      GlassRenderer.drawRoundedOutline(this.sx(x), this.sy(y), this.sw(w), this.sw(h), this.sw(r), borderWidth,
         border);
   }

   private void shadow(float x, float y, float w, float h, float r, float blur, float offsetY, int argb) {
      GlassRenderer.drawSoftShadow(this.sx(x), this.sy(y), this.sw(w), this.sw(h), this.sw(r), blur, offsetY, argb);
   }

   private void glow(float x, float y, float w, float h, float r, float cx, float cy, float rx, float ry,
         float exponent, int argb) {
      GlassRenderer.drawRadialGlow(this.sx(x), this.sy(y), this.sw(w), this.sw(h), this.sw(r),
         this.sx(cx), this.sy(cy), this.sw(rx), this.sw(ry), exponent, exponent, argb);
   }

   /**
    * The ambient light around the whole bar: a wide violet haze that the capsule floats in, plus the
    * pill's own bloom, which the target lets spill well past the capsule's edges. Drawn before the capsule
    * so the glass reads as sitting *inside* the light rather than wearing it.
    */
   private void drawBloom(float shell, float env) {
      if (shell <= 0.01F) {
         return;
      }
      int accent = UiTheme.accentColor();
      float cx = this.pillX + this.pillW * 0.5F;
      float cy = this.capY + this.capH * 0.5F;
      float rx = this.pillW * 0.45F;
      float ry = this.capH * 0.55F;
      // Quad is >= 2.8x rx/ry so exp(-q^2) decays completely to 0 before hitting any edge
      glow(cx - rx * 2.8F, cy - ry * 2.8F, rx * 5.6F, ry * 5.6F, ry * 2.6F,
         cx, cy, rx, ry, 2.0F,
         UiTheme.withAlpha(accent, Math.round(78.0F * env)));
   }

   private static float barBlurRadius() {
      if (UiTheme.isSolidMode()) {
         return 0.0F;
      }
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      return cg != null && cg.barBlurIntensity != null ? Math.max(0.0F, (float)cg.barBlurIntensity.getValue()) : 6.0F;
   }

   private static float barDarkness01() {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      float v = cg != null && cg.barGlassDarkness != null ? (float)(cg.barGlassDarkness.getValue() / 100.0) : 0.35F;
      return UiAnimation.clamp01(v);
   }

   private static float barOpacity01() {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      float v = cg != null && cg.barGlassOpacity != null ? (float)(cg.barGlassOpacity.getValue() / 100.0) : 0.30F;
      return UiAnimation.clamp01(v);
   }

   private static float barRadiusScale() {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      float v = cg != null && cg.barCornerRadius != null ? (float)(cg.barCornerRadius.getValue() / 100.0) : 1.0F;
      return Math.max(0.08F, UiAnimation.clamp01(v));
   }

   /** True when the bar's glass should carry the client tint; off leaves it neutral. */
   private static boolean barTintedGlass() {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      return cg == null || cg.barTintedGlass == null || cg.barTintedGlass.getValue();
   }

   /** True when the bar draws an outline at all. */
   private static boolean barOutlineEnabled() {
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      return cg == null || cg.barOutline == null || cg.barOutline.getValue();
   }

   /** The outline colour: the raw theme accent, so the bar's rim reads as the exact ClickGUI violet. */
   private static int barOutlineColor(int accent) {
      return accent;
   }

   /** Bar capsule/gear outline strength, from the Bar Outline Opacity slider (0 when the switch is off). */
   private static float barOutline01() {
      if (!barOutlineEnabled()) {
         return 0.0F;
      }
      ClickGui cg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      float v = cg != null && cg.barOutlineOpacity != null ? (float)(cg.barOutlineOpacity.getValue() / 100.0) : 0.70F;
      return UiAnimation.clamp01(v);
   }

   /** The shared accent rim for the bar-owned surfaces (capsule and gear button), or 0 when off. */
   private static int barPanelRimArgb(float surfaceAlpha) {
      float o = barOutline01();
      if (o <= 0.005F) {
         return 0;
      }
      return UiTheme.scaleAlpha(barOutlineColor(UiTheme.accentColor()), o * UiAnimation.clamp01(surfaceAlpha));
   }

   private static int barGlassTintArgb(int accent, float darkness, float opacity) {
      int base = UiTheme.glassBaseRgb(darkness);
      int tinted = barTintedGlass() ? UiTheme.lerpArgb(base, accent, 0.14F) : base;
      return UiTheme.withAlpha(tinted, Math.round(opacity * 255.0F));
   }

   /**
    * Paints the one quick-menu glass panel. The launcher's own HUD drawer and the bar settings sheet both
    * call this, so the two surfaces can never drift apart: same tint, same outline opacity, same blur,
    * straight from the ClickGui bar settings and with zero dark outer contour.
    */
   public static void drawQuickPanelGlass(float x, float y, float w, float h, float radius, float alpha) {
      if (UiTheme.isSolidMode()) {
         int solidFill = UiTheme.scaleAlpha(UiTheme.SOLID_BG_PANEL, alpha);
         int rim = barPanelRimArgb(alpha);
         if (rim == 0) {
            rim = UiTheme.scaleAlpha(UiTheme.SOLID_BORDER, alpha);
         }
         GlassRenderer.drawRoundedBox(x, y, w, h, radius, solidFill, rim, 1.2F);
         return;
      }
      int accent = UiTheme.accentColor();
      float blurR = barBlurRadius();
      int tintArgb = barGlassTintArgb(accent, barDarkness01(), barOpacity01());
      if (KawaseBlurEngine.isAvailable() && blurR > 0.25F) {
         KawaseBlurEngine.setNextOuterShadowAlpha(0.0F);
         BlurComponent.drawLiquidGlass(
            x, y, w, h, radius, radius, radius, radius,
            blurR, 0.0F, 0,
            0.020F, UiTheme.LIQUID_DISTORT_STRENGTH,
            tintArgb, UiTheme.FROST_GRAIN_DEFAULT, UiTheme.SHEEN_STRENGTH_DEFAULT,
            UiTheme.SATURATION_BOOST_DEFAULT, alpha
         );
      } else {
         GlassRenderer.drawRoundedGradientBox(x, y, w, h, radius,
            UiTheme.scaleAlpha(tintArgb, alpha), UiTheme.scaleAlpha(tintArgb, alpha), 0,
            0.0F, 0.14F);
      }
      int rim = barPanelRimArgb(alpha);
      if (rim != 0) {
         GlassRenderer.drawRoundedOutline(x, y, w, h, radius, 1.2F, rim);
      }
   }

   private void drawCapsule(float shell, float mouseX, float mouseY) {
      if (shell <= 0.005F) {
         return;
      }
      float x = this.capX;
      float y = this.capY;
      float w = this.capW;
      float h = this.capH;
      float r = this.capR * barRadiusScale();
      int accent = UiTheme.accentColor();
      float blurR = barBlurRadius();
      float outline01 = barOutline01();
      float darkness = barDarkness01();
      float opacity = barOpacity01();
      boolean blurAvail = KawaseBlurEngine.isAvailable() && blurR > 0.25F;

      int tintArgb = barGlassTintArgb(accent, darkness, opacity);
      if (UiTheme.isSolidMode()) {
         int solidFill = UiTheme.scaleAlpha(UiTheme.SOLID_BG_PANEL, shell);
         int solidBorder = outline01 > 0.005F
            ? this.fadeAlpha(barOutlineColor(accent), outline01 * shell)
            : UiTheme.scaleAlpha(UiTheme.SOLID_BORDER, shell);
         GlassRenderer.drawRoundedBox(this.sx(x), this.sy(y), this.sw(w), this.sw(h), this.sw(r), solidFill, solidBorder, Math.max(1.0F, this.sw(1.4F)));
      } else if (blurAvail) {
         float sr = this.sw(r);
         KawaseBlurEngine.setNextOuterShadowAlpha(0.0F);
         BlurComponent.drawLiquidGlass(
            this.sx(x), this.sy(y), this.sw(w), this.sw(h),
            sr, sr, sr, sr,
            blurR, 0.0F, 0,
            0.020F,
            UiTheme.LIQUID_DISTORT_STRENGTH,
            tintArgb,
            UiTheme.FROST_GRAIN_DEFAULT,
            UiTheme.SHEEN_STRENGTH_DEFAULT,
            UiTheme.SATURATION_BOOST_DEFAULT,
            shell
         );
      } else {
         int topGlass = UiTheme.scaleAlpha(UiTheme.lerpArgb(tintArgb, UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.25F), 0.14F), shell);
         int botGlass = UiTheme.scaleAlpha(UiTheme.lerpArgb(tintArgb, 0xFF06050D, 0.16F), shell);
         gradientBox(x, y, w, h, r, topGlass, botGlass, 0, 0.0F, 0.12F);
      }

      // The rim is our own crisp accent stroke rather than the shader's whitened bevel, so its *colour*
      // (not its width) is what the Intensidad slider raises: 0 = no rim, higher = a stronger violet.
      if (outline01 > 0.005F) {
         this.outline(x, y, w, h, r, this.fadeAlpha(barOutlineColor(accent), outline01 * shell),
            Math.max(1.0F, this.sw(1.4F)));
      }

      if (this.cursorLight > 0.01F) {
         glow(x, y, w, h, r, Math.max(x + h, Math.min(x + w - h, mouseX)), mouseY, w * 0.16F, h * 0.85F, 2.2F,
            this.fadeAlpha(0xFFFFFFFF, 0.10F * this.cursorLight * shell));
      }
   }

   private void drawBrand(float env) {
      if (env <= 0.005F) {
         return;
      }
      int accent = UiTheme.accentColor();
      float drift = (1.0F - env) * 0.12F * this.scale;
      this.brandMark.draw(this.sx(this.markX), this.sy(this.markY + drift), this.sw(this.markW), this.sw(this.markH),
         accent,
         this.fadeAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.48F), env),
         this.fadeAlpha(UiTheme.lerpArgb(accent, 0xFF0A0614, 0.22F), env));

      tracked(wordFace(), WORDMARK, this.sx(this.wordX), this.sy(this.wordY + drift), this.sw(this.wordSize),
         this.wordTrack * this.revealScale, this.fadeAlpha(0xFFF5F7FF, env), true);
   }

   private void drawPrimary(float env, float time) {
      if (env <= 0.005F) {
         return;
      }
      int accent = UiTheme.accentColor();
      float lift = this.primaryPress * 0.02F * this.scale;
      float x = this.pillX;
      float y = this.pillY + lift;
      float r = this.pillH * 0.5F;
      float pulse = 0.94F + 0.06F * (float)Math.sin((double)time * 1.9D);

      float rx = this.pillW * 0.40F;
      float ry = this.pillH * 0.50F;
      glow(x + this.pillW * 0.5F - rx * 2.8F, y + this.pillH * 0.5F - ry * 2.8F, rx * 5.6F, ry * 5.6F, ry * 2.6F,
         x + this.pillW * 0.5F, y + this.pillH * 0.5F, rx, ry, 2.0F,
         this.fadeAlpha(accent, (0.38F + 0.14F * this.primaryHover) * pulse * env));

      int top = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.20F + 0.08F * this.primaryHover);
      int bottom = UiTheme.lerpArgb(accent, 0xFF090612, 0.34F);
      float pillAlpha = (0.58F + 0.14F * this.primaryHover) * env;
      gradientBox(x, y, this.pillW, this.pillH, r, this.fadeAlpha(top, pillAlpha),
         this.fadeAlpha(bottom, (0.66F + 0.14F * this.primaryHover) * env),
         this.fadeAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.62F), (0.42F + 0.16F * this.primaryHover) * env), 1.0F, 0.28F);
      glow(x, y, this.pillW, this.pillH, r, x + this.pillW * 0.50F, y + this.pillH * 0.14F,
         this.pillW * 0.42F, this.pillH * 0.34F, 2.1F,
         this.fadeAlpha(0xFFFFFFFF, (0.18F + 0.10F * this.primaryHover) * env));

      float iconSize = (this.pillIcon + this.primaryHover * 0.025F * this.scale) * this.revealScale;
      if (this.primaryHover > 0.01F) {
         float gRx = this.pillW * 0.36F;
         float gRy = this.pillH * 0.32F;
         glow(x + this.pillW * 0.5F - gRx * 2.6F, y + this.pillH * 0.5F - gRy * 2.6F, gRx * 5.2F, gRy * 5.2F, gRy * 2.4F,
            x + this.pillW * 0.5F, y + this.pillH * 0.5F, gRx, gRy, 2.0F,
            this.fadeAlpha(0xFFFFFFFF, 0.20F * this.primaryHover * env));
      }
      LucideIcon.LAYOUT_GRID.drawCentered(this.sx(this.pillX + PILL_PAD_X * this.scale + this.pillIcon * 0.5F),
         this.sy(y + this.pillH * 0.5F), iconSize, this.fadeAlpha(0xFFFFFFFF, env), false);
      tracked(itemFace(), LABEL_PRIMARY, this.sx(this.pillTextX), this.sy(this.pillTextY + lift),
         this.sw(this.pillTextSize), this.pillTrack * this.revealScale, this.fadeAlpha(0xFFFFFFFF, env), true);
   }

   private void drawSecondary(float env) {
      if (env <= 0.005F) {
         return;
      }
      float lift = this.secondaryPress * 0.8F * this.scale;
      float u = this.scale;
      float pad = HUD_HIT_PAD * u;
      if (this.secondaryHover > 0.01F) {
         gradientBox(this.hudX - pad, this.capY + (this.capH - this.pillH) * 0.5F + lift,
            this.hudW + pad * 2.0F, this.pillH, this.pillH * 0.5F,
            this.fadeAlpha(0xFFFFFFFF, 0.12F * this.secondaryHover * env),
            this.fadeAlpha(0xFFFFFFFF, 0.04F * this.secondaryHover * env),
            this.fadeAlpha(0xFFFFFFFF, 0.24F * this.secondaryHover * env), 1.0F, 0.18F);
      }
      if (this.secondaryHover > 0.01F) {
         float gRx = this.hudW * 0.44F;
         float gRy = this.pillH * 0.32F;
         glow(this.hudX + this.hudW * 0.5F - gRx * 2.6F, this.capY + this.capH * 0.5F + lift - gRy * 2.6F,
            gRx * 5.2F, gRy * 5.2F, gRy * 2.4F,
            this.hudX + this.hudW * 0.5F, this.capY + this.capH * 0.5F + lift, gRx, gRy, 2.0F,
            this.fadeAlpha(0xFFFFFFFF, 0.22F * this.secondaryHover * env));
      }
      int tint = this.fadeAlpha(0xFFFFFFFF, env);
      LucideIcon.PLUS.drawCentered(this.sx(this.hudX + this.hudIcon * 0.5F),
         this.sy(this.capY + this.capH * 0.5F + lift),
         (this.hudIcon + this.secondaryHover * 0.018F * u) * this.revealScale, tint, false);
      tracked(itemFace(), LABEL_SECONDARY, this.sx(this.hudTextX), this.sy(this.hudTextY + lift),
         this.sw(this.hudTextSize), this.hudTrack * this.revealScale, tint, true);
   }

   private void drawGear(float env) {
      if (env <= 0.005F) {
         return;
      }
      int accent = UiTheme.accentColor();
      float blurR = barBlurRadius();
      float outline01 = barOutline01();
      float darkness = barDarkness01();
      float opacity = UiAnimation.clamp01(barOpacity01() + 0.14F * this.gearHover);
      boolean blurAvail = KawaseBlurEngine.isAvailable() && blurR > 0.25F;
      float cx = this.gearX + this.gearD * 0.5F;
      float cy = this.gearY + this.gearD * 0.5F;
      float r = this.gearD * 0.5F * barRadiusScale();
      float lift = this.gearPress * 0.02F * this.scale;
      float borderAlpha = Math.min(1.0F, outline01 + 0.22F * this.gearHover);
      int tintArgb = barGlassTintArgb(accent, darkness, opacity);

      if (UiTheme.isSolidMode()) {
         int solidFill = UiTheme.scaleAlpha(UiTheme.SOLID_BG_PANEL, env);
         int solidBorder = outline01 > 0.005F
            ? this.fadeAlpha(barOutlineColor(accent), borderAlpha * env)
            : UiTheme.scaleAlpha(UiTheme.SOLID_BORDER, env);
         GlassRenderer.drawRoundedBox(this.sx(this.gearX), this.sy(this.gearY + lift), this.sw(this.gearD), this.sw(this.gearD), this.sw(r), solidFill, solidBorder, Math.max(1.0F, this.sw(1.2F)));
      } else if (blurAvail) {
         float sr = this.sw(r);
         KawaseBlurEngine.setNextOuterShadowAlpha(0.0F);
         BlurComponent.drawLiquidGlass(
            this.sx(this.gearX), this.sy(this.gearY + lift), this.sw(this.gearD), this.sw(this.gearD),
            sr, sr, sr, sr,
            blurR, 0.0F, 0,
            0.020F,
            UiTheme.LIQUID_DISTORT_STRENGTH,
            tintArgb,
            UiTheme.FROST_GRAIN_DEFAULT,
            UiTheme.SHEEN_STRENGTH_DEFAULT,
            UiTheme.SATURATION_BOOST_DEFAULT,
            env
         );
      } else {
         int topGear = UiTheme.scaleAlpha(UiTheme.lerpArgb(tintArgb, UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.28F),
            0.16F + 0.18F * this.gearHover), env);
         int botGear = UiTheme.scaleAlpha(UiTheme.lerpArgb(tintArgb, 0xFF06050D, 0.16F - 0.08F * this.gearHover), env);
         gradientBox(this.gearX, this.gearY + lift, this.gearD, this.gearD, r, topGear, botGear,
            0, 0.0F, 0.16F);
      }

      if (borderAlpha > 0.005F) {
         GlassRenderer.drawCircle(this.sx(cx), this.sy(cy + lift), this.sw(r), 0,
            this.fadeAlpha(barOutlineColor(accent), borderAlpha * env), Math.max(1.0F, this.sw(1.4F)));
      }

      LucideIcon.SETTINGS.drawCentered(this.sx(cx), this.sy(cy + lift),
         this.sw(this.gearIcon + this.gearHover * 0.02F * this.scale),
         this.fadeAlpha(UiTheme.lerpArgb(0xFFF1ECFF, 0xFFFFFFFF, this.gearHover), env), false);
   }

   // ---------------------------------------------------------------------------------------------
   // Interaction
   // ---------------------------------------------------------------------------------------------

   private void updateInteraction(float mouseX, float mouseY, boolean interactive, float primaryEnv,
         float secondaryEnv, float gearEnv) {
      int mx = Math.round(mouseX);
      int my = Math.round(mouseY);
      boolean exp = this.expandAnim > 0.5F;
      boolean overPrimary = interactive && primaryEnv > 0.85F
         && RenderUtil.isHovered(this.pillX, this.pillY, this.pillW, this.pillH, mx, my);
      boolean overSecondary = !exp && interactive && secondaryEnv > 0.85F
         && RenderUtil.isHovered(this.hudHitX(), this.pillY, this.hudHitW(), this.pillH, mx, my);
      boolean overGear = interactive && gearEnv > 0.85F && this.overGear(mx, my);
      boolean overSearch = exp && interactive
         && RenderUtil.isHovered(this.expSearchX, this.expSearchY, this.expFieldW, this.expFieldH, mx, my);
      int modeIdx = exp && interactive ? this.modeHit(mx, my) : -1;

      int target = overSearch ? HIT_SEARCH
         : (overPrimary ? HIT_PRIMARY
         : (modeIdx >= 0 ? HIT_MODE_BASE + modeIdx
         : (overSecondary ? HIT_SECONDARY : (overGear ? HIT_GEAR : HIT_NONE))));
      // Only entering a target ticks; sliding from one item to the next does too, leaving does not.
      if (target != HIT_NONE && target != this.hovered) {
         this.pendingSound = SOUND_HOVER;
      }
      this.hovered = target;

      boolean pressed = UiAnimation.isPrimaryMouseDown();
      this.primaryHover = UiTheme.smoothState("launcher.primary.h", overPrimary ? 1.0F : 0.0F);
      this.secondaryHover = UiTheme.smoothState("launcher.secondary.h", overSecondary ? 1.0F : 0.0F);
      this.gearHover = UiTheme.smoothState("launcher.gear.h", overGear ? 1.0F : 0.0F);
      this.searchHover = UiTheme.smoothState("launcher.search.h", overSearch ? 1.0F : 0.0F);
      // Owned per-button hover, decayed every frame. Using the instance fields (rather than a shared
      // named-state cache) guarantees the outline cannot outlive the pointer.
      for (int i = 0; i < 3; i++) {
         this.modeHover[i] = UiAnimation.smooth(this.modeHover[i], modeIdx == i ? 1.0F : 0.0F, 20.0F);
      }
      this.hoveredMode = modeIdx;
      this.primaryPress = UiTheme.smoothPress("launcher.primary.p", this.primaryPress, overPrimary && pressed);
      this.secondaryPress = UiTheme.smoothPress("launcher.secondary.p", this.secondaryPress, overSecondary && pressed);
      this.gearPress = UiTheme.smoothPress("launcher.gear.p", this.gearPress, overGear && pressed);
   }

   /** The view-mode button under the pointer, or -1. */
   private int modeHit(int mx, int my) {
      float u = this.scale;
      for (int i = 0; i < 3; i++) {
         float bx = this.expModesX + EXP_MODES_PAD * u + (float)i * (this.expModeW + EXP_MODE_GAP * u);
         float by = this.expModeY + EXP_MODES_PAD * u;
         if (RenderUtil.isHovered(bx, by, this.expModeW, this.expModeH, mx, my)) {
            return i;
         }
      }
      return -1;
   }

   /**
    * Returns the element under the pointer, or {@link #HIT_NONE}. The hit boxes are recomputed on every
    * layout, so they stay correct while the bar is still animating in.
    */
   public int hit(float mouseX, float mouseY) {
      int mx = Math.round(mouseX);
      int my = Math.round(mouseY);
      if (this.expandAnim > 0.5F) {
         if (RenderUtil.isHovered(this.expSearchX, this.expSearchY, this.expFieldW, this.expFieldH, mx, my)) {
            return HIT_SEARCH;
         }
         int mode = this.modeHit(mx, my);
         if (mode >= 0) {
            return HIT_MODE_BASE + mode;
         }
      }
      if (RenderUtil.isHovered(this.pillX, this.pillY, this.pillW, this.pillH, mx, my)) {
         return HIT_PRIMARY;
      }
      if (this.expandAnim <= 0.5F
         && RenderUtil.isHovered(this.hudHitX(), this.pillY, this.hudHitW(), this.pillH, mx, my)) {
         return HIT_SECONDARY;
      }
      if (this.overGear(mx, my)) {
         return HIT_GEAR;
      }
      return HIT_NONE;
   }

   /** True while the pointer is anywhere on the bar, gear included - the gear is outside the capsule. */
   public boolean isInside(float mouseX, float mouseY) {
      int mx = Math.round(mouseX);
      int my = Math.round(mouseY);
      return RenderUtil.isHovered(this.capX, this.capY, this.capW, this.capH, mx, my) || this.overGear(mx, my);
   }

   /** The gear is a circle, so its hit box is round: a square one would swallow clicks in its corners. */
   private boolean overGear(int mx, int my) {
      float cx = this.gearX + this.gearD * 0.5F;
      float cy = this.gearY + this.gearD * 0.5F;
      float r = this.gearD * 0.5F;
      float dx = mx - cx;
      float dy = my - cy;
      return dx * dx + dy * dy <= r * r;
   }

   private float hudHitX() {
      return this.hudX - HUD_HIT_PAD * this.scale;
   }

   private float hudHitW() {
      return this.hudW + HUD_HIT_PAD * this.scale * 2.0F;
   }

   /** Queues the interaction sound for a press the caller has decided to act on. */
   public void notifyPress() {
      this.pendingSound = SOUND_CLICK;
   }

   /** Reads and clears the pending interaction sound (see {@link #SOUND_HOVER} / {@link #SOUND_CLICK}). */
   public int takeSound() {
      int value = this.pendingSound;
      this.pendingSound = SOUND_NONE;
      return value;
   }

   /**
    * Requests a horizontal displacement (in screen pixels) for the whole bar, animated smoothly. The
    * bar's settings sheet uses it to shove the capsule to the left so it stays visible while its glass is
    * being tuned.
    */
   public void requestShiftX(float shift) {
      this.targetShiftX = shift;
   }

   /** Pins the bar to the top edge while a module settings sheet is open. */
   public void setPinnedTop(boolean pinned) {
      this.topPinned = pinned;
   }

   /** Switches the bar to its expanded "browser navbar" layout (brand, search, view modes, actions). */
   public void setExpanded(boolean value) {
      if (!value) {
         for (int i = 0; i < 3; i++) {
            this.modeHover[i] = 0.0F;
         }
      }
      this.expanded = value;
   }

   /** Highlights one of the three view-mode buttons (0 grid, 1 list, 2 columns). */
   public void setViewMode(int mode) {
      this.viewMode = mode < 0 ? 0 : (mode > 2 ? 2 : mode);
   }

   /** The text shown inside the expanded search field. */
   public void setSearchText(String text) {
      this.searchText = text == null ? "" : text;
   }

   public float getExpandAnim() {
      return this.expandAnim;
   }

   /** Current vertical offset of the bar from centre (negative = lifted), for the sheet's collision maths. */
   public float getOffsetY() {
      return this.offsetY;
   }

   public float getCapsuleX() {
      return this.capX;
   }

   public float getCapsuleY() {
      return this.capY;
   }

   public float getCapsuleWidth() {
      return this.capW;
   }

   /** The fully-expanded capsule's left edge and width, constant through the open/close transition. */
   public float getExpandedCapsuleX() {
      return this.expCapXFinal;
   }

   public float getExpandedCapsuleWidth() {
      return this.expCapW;
   }

   /** Total screen width of the capsule + gear assembly; the sheet uses it to keep the bar clear of it. */
   public float getAssemblyWidth() {
      return this.capW + GEAR_GAP * this.scale + this.gearD;
   }

   public float getCapsuleHeight() {
      return this.capH;
   }

   public float getPrimaryX() {
      return this.pillX;
   }

   public float getPrimaryY() {
      return this.pillY;
   }

   public float getPrimaryWidth() {
      return this.pillW;
   }

   public float getPrimaryHeight() {
      return this.pillH;
   }

   public float getGearX() {
      return this.gearX;
   }

   public float getGearY() {
      return this.gearY;
   }

   public float getGearWidth() {
      return this.gearD;
   }

   public float getGearHeight() {
      return this.gearD;
   }

   // ---------------------------------------------------------------------------------------------
   // Helpers
   // ---------------------------------------------------------------------------------------------

   /** Eased 0..1 window: 0 before {@code from}, 1 after {@code to}, smooth in between. */
   private static float seg(float t, float from, float to) {
      float local = UiAnimation.clamp01((t - from) / Math.max(0.0001F, to - from));
      return local * local * (3.0F - 2.0F * local);
   }

   private int fadeAlpha(int argb, float factor) {
      return UiTheme.scaleAlpha(argb, UiAnimation.clamp01(factor));
   }

   private static InterFontUtil wordFace() {
      InterFontUtil face = FontManager.interSemiBold != null ? FontManager.interSemiBold : FontManager.interBold;
      return face != null ? face : FontManager.body();
   }

   private static InterFontUtil itemFace() {
      InterFontUtil face = FontManager.interSemiBold != null ? FontManager.interSemiBold : FontManager.body();
      return face != null ? face : FontManager.interRegular;
   }

   private static float textVisualHeight(InterFontUtil face, float size) {
      if (face == null) {
         return size * 0.72F;
      }
      float effective = Math.max(1.0F, face.getEffectiveSize());
      return face.getFontHeight() * (size / effective);
   }

   private static float textWidth(InterFontUtil face, String text, float size) {
      if (face == null) {
         return 0.0F;
      }
      float effective = Math.max(1.0F, face.getEffectiveSize());
      return face.getStringWidth(text) * (size / effective);
   }

   /** Largest size (never below {@code 3}) at which {@code text} fits inside {@code maxWidth}. */
   private static float fitSize(InterFontUtil face, String text, float size, float maxWidth) {
      if (face == null || text == null || text.isEmpty()) {
         return size;
      }
      float width = textWidth(face, text, size);
      if (width <= maxWidth || width <= 0.001F) {
         return size;
      }
      return Math.max(3.0F, size * (maxWidth / width));
   }

   /**
    * The per-glyph tracking that makes a label occupy exactly {@code target} pixels. The target render was
    * measured letter by letter, so taking its word widths as the goal is what keeps the bar identical to it
    * instead of inheriting whatever spacing the loaded face happens to ship with.
    */
   private static float trackingFor(InterFontUtil face, String text, float size, float target) {
      if (face == null || text.isEmpty()) {
         return 0.0F;
      }
      return (target - textWidth(face, text, size)) / (float)text.length();
   }

   private static void tracked(InterFontUtil face, String text, float x, float y, float size, float track,
         int color, boolean shadow) {
      if (face == null || (color >>> 24) == 0) {
         return;
      }
      float effective = Math.max(1.0F, face.getEffectiveSize());
      float scale = size / effective;
      float cursor = x;
      for (int i = 0; i < text.length(); i++) {
         String glyph = text.substring(i, i + 1);
         face.drawStringAtSize(glyph, cursor, y, size, color, shadow);
         cursor += face.getStringWidth(glyph) * scale + track;
      }
   }
}
