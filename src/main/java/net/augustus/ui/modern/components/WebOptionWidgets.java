package net.augustus.ui.modern.components;

import java.util.List;
import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.render.BlurComponent;
import net.augustus.utils.render.KawaseBlurEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * Shared HeroUI / Shadcn frosted glass component primitives used to render
 * modern web-app controls (Switches, ToggleButtons, ButtonGroups, Sliders,
 * CellSliders, NumberSteppers, Dropdowns/Comboboxes, SearchField, Breadcrumbs,
 * Collapsibles, Popovers, and Tooltips) inside the redesigned Options screen.
 */
public final class WebOptionWidgets {
   private WebOptionWidgets() {
   }

   public static float fbScaleY(int guiHeight) {
      Minecraft mc = Minecraft.getMinecraft();
      int fbH = mc != null && mc.getFramebuffer() != null ? mc.getFramebuffer().framebufferHeight : 1080;
      return (float)fbH / (float)Math.max(1, guiHeight);
   }

   public static void pushScaledVerticalScissor(float topGuiY, float bottomGuiY, int guiHeight) {
      float s = fbScaleY(guiHeight);
      GlassRenderer.pushVerticalScissor(topGuiY * s, bottomGuiY * s);
   }

   /**
    * Draws the main window shell with true transparent theme-tinted frosted blur
    * and full-window cursor-proximity glass sheen so the original screen/world shines naturally behind it.
    */
   public static void drawTranslucentThemeWindow(float x, float y, float w, float h, float radius, int mouseX, int mouseY) {
      if (w <= 2.0F || h <= 2.0F) {
         return;
      }
      GlassBackdrop.beginGlassFrame();
      GlassRenderer.drawSoftShadow(x, y, w, h, radius, 18.0F, 6.0F, UiTheme.glassShadowArgb(0.36F));

      int accent = UiTheme.accentColor();
      int base = UiTheme.glassBaseRgb(UiTheme.glassDarkness());
      int themeTint = UiTheme.lerpArgb(base, accent, 0.24F);
      float blurR = Math.max(12.0F, UiTheme.blurRadius());

      if (KawaseBlurEngine.isAvailable()) {
         BlurComponent.drawLiquidGlass(
            x,
            y,
            w,
            h,
            radius,
            radius,
            radius,
            radius,
            blurR,
            UiTheme.BORDER_THICKNESS,
            UiTheme.withAlpha(UiTheme.lerpArgb(0xFFFFFFFF, accent, 0.30F), 56),
            UiTheme.LIQUID_FRESNEL_ALPHA,
            UiTheme.LIQUID_DISTORT_STRENGTH,
            UiTheme.withAlpha(themeTint, 92),
            UiTheme.FROST_GRAIN_DEFAULT,
            UiTheme.SHEEN_STRENGTH_DEFAULT,
            1.14F,
            1.0F
         );
      } else {
         int top = UiTheme.withAlpha(themeTint, 146);
         int bot = UiTheme.withAlpha(UiTheme.lerpArgb(themeTint, 0xFF07060D, 0.28F), 162);
         GlassRenderer.drawRoundedGradientBox(
            x,
            y,
            w,
            h,
            radius,
            top,
            bot,
            UiTheme.withAlpha(UiTheme.lerpArgb(0xFFFFFFFF, accent, 0.30F), 56),
            1.0F,
            0.0F
         );
      }

      if ((float)mouseX >= x - 90.0F && (float)mouseX <= x + w + 90.0F && (float)mouseY >= y - 90.0F && (float)mouseY <= y + h + 90.0F) {
         float glowR = Math.max(w, h) * 0.36F;
         int glowCol = UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.42F), 54);
         GlassRenderer.drawRadialGlow(x, y, w, h, radius, (float)mouseX, (float)mouseY, glowR, glowR, 1.75F, 1.75F, glowCol);
      }
   }

   public static void drawBentoCard(
      float x,
      float y,
      float w,
      float h,
      float radius,
      float hoverT,
      int mouseX,
      int mouseY,
      boolean accentRing
   ) {
      if (w <= 2.0F || h <= 2.0F) {
         return;
      }
      int accent = UiTheme.accentColor();
      float hT = UiAnimation.clamp01(hoverT);
      int base = UiTheme.lerpArgb(UiTheme.glassBaseRgb(UiTheme.glassDarkness()), accent, 0.14F + hT * 0.08F);
      int top = UiTheme.withAlpha(UiTheme.shiftLuminance(base, 0.08F + hT * 0.05F), Math.round(68.0F + hT * 28.0F));
      int bot = UiTheme.withAlpha(base, Math.round(78.0F + hT * 24.0F));
      int ring = accentRing
         ? UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.32F), 155)
         : UiTheme.withAlpha(UiTheme.lerpArgb(0xFFFFFFFF, accent, hT * 0.60F), Math.round(32.0F + hT * 95.0F));

      float lx = Math.max(x + 8.0F, Math.min(x + w - 8.0F, (float)mouseX));
      float ly = Math.max(y + 6.0F, Math.min(y + h - 6.0F, (float)mouseY));
      GlassRenderer.drawMenuGlassBox(
         x,
         y,
         w,
         h,
         radius,
         top,
         bot,
         ring,
         1.0F,
         lx,
         ly,
         0.16F * hT,
         Math.max(w, h) * 0.55F,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F)
      );
   }

   public static void drawSwitch(float x, float y, float w, float h, float animT, float hoverT) {
      float t = UiAnimation.clamp01(animT);
      float hT = UiAnimation.clamp01(hoverT);
      float r = h * 0.5F;
      int accent = UiTheme.accentColor();

      // Same pill form, but the "on" state now wears the theme accent instead of plain white.
      int offTrack = UiTheme.withAlpha(UiTheme.lerpArgb(0xFF1E1B2E, accent, 0.18F + hT * 0.10F), Math.round(165.0F + hT * 25.0F));
      int onTrack = UiTheme.withAlpha(UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.20F), 235);
      int trackFill = UiTheme.lerpArgb(offTrack, onTrack, t);
      int trackBorder = UiTheme.lerpArgb(
         UiTheme.withAlpha(0xFFFFFFFF, Math.round(36.0F + hT * 40.0F)),
         UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.35F), 210),
         t
      );
      GlassRenderer.drawRoundedBox(x, y, w, h, r, trackFill, trackBorder, 1.0F);

      float knobPad = 2.2F;
      float knobSize = Math.max(4.0F, h - knobPad * 2.0F);
      float knobX = x + knobPad + (w - knobPad * 2.0F - knobSize) * t;
      float knobY = y + knobPad;
      int knobCol = UiTheme.lerpArgb(0xFFCBD5E1, 0xFF15131E, t);
      GlassRenderer.drawRoundedBox(knobX, knobY, knobSize, knobSize, knobSize * 0.5F, knobCol, 0, 0.0F);
   }

   public static void drawToggleButton(
      float x,
      float y,
      float w,
      float h,
      String label,
      boolean active,
      float hoverT,
      int mouseX,
      int mouseY
   ) {
      int accent = UiTheme.accentColor();
      float hT = UiAnimation.clamp01(hoverT);
      float r = Math.min(7.0F, h * 0.42F);
      int fillTop = active
         ? UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFF1A1028, 0.35F), 195)
         : UiTheme.withAlpha(UiTheme.lerpArgb(0xFF161326, accent, hT * 0.22F), Math.round(105.0F + hT * 45.0F));
      int fillBot = active
         ? UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFF0E0919, 0.50F), 210)
         : UiTheme.withAlpha(0xFF100D1D, Math.round(115.0F + hT * 40.0F));
      int ring = active
         ? UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.32F), 220)
         : UiTheme.withAlpha(0xFFFFFFFF, Math.round(36.0F + hT * 60.0F));
      GlassRenderer.drawMenuGlassBox(
         x, y, w, h, r, fillTop, fillBot, ring, 1.0F,
         (float)mouseX, (float)mouseY, 0.14F * hT, Math.max(w, h) * 0.5F,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F)
      );
      drawFittedCentered(label, x + 5.0F, y, w - 10.0F, h, active ? UiTheme.textPrimary() : UiTheme.textSecondary(), true);
   }

   public static void drawButtonGroup(
      float x,
      float y,
      float w,
      float h,
      String[] labels,
      int activeIndex,
      int hoverIndex
   ) {
      drawButtonGroup(x, y, w, h, labels, activeIndex, hoverIndex, 0.0F);
   }

   public static void drawButtonGroup(
      float x,
      float y,
      float w,
      float h,
      String[] labels,
      int activeIndex,
      int hoverIndex,
      float lightRowT
   ) {
      if (labels == null || labels.length == 0 || w <= 8.0F) {
         return;
      }
      float L = UiAnimation.clamp01(lightRowT);
      // A single square tray, no dividers; the active segment is a flat light plate with dark text.
      int trayFill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 12), UiTheme.withAlpha(0xFF000000, 16), L);
      int trayBorder = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 30), UiTheme.withAlpha(0xFF15131E, 52), L);
      GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F, trayFill, trayBorder, 1.0F);

      float segW = w / (float)labels.length;
      for (int i = 0; i < labels.length; i++) {
         float sx = x + segW * (float)i;
         boolean isActive = i == activeIndex;
         boolean isHovered = i == hoverIndex;
         if (isActive) {
            int actFill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFF1F2F7, 232), UiTheme.withAlpha(0xFF000000, 34), L);
            GlassRenderer.drawRoundedBox(sx, y, segW, h, 0.0F, actFill, 0, 0.0F);
         } else if (isHovered) {
            int hovFill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 26), UiTheme.withAlpha(0xFF000000, 18), L);
            GlassRenderer.drawRoundedBox(sx, y, segW, h, 0.0F, hovFill, 0, 0.0F);
         }
         int txtCol = isActive ? 0xFF15131E
            : UiTheme.lerpArgb(isHovered ? UiTheme.textPrimary() : UiTheme.textSecondary(), 0xFF292435, L);
         drawFittedCentered(labels[i], sx + 2.0F, y, Math.max(20.0F, segW - 4.0F), h, txtCol, true);
      }
   }

   /** The exact pixel width of a slider's rail (everything left of the numeric badge). Shared by the
    *  painter and the hit-tester so the knob tracks the cursor 1:1 while dragging. */
   public static float sliderTrackWidth(float w, String valueBadge) {
      InterFontUtil small = FontManager.uiSmall();
      float badgeW = valueBadge != null && !valueBadge.isEmpty()
         ? Math.max(34.0F, Math.min(w * 0.36F, (small != null ? small.getStringWidthFormatted(valueBadge) : 28.0F) + 12.0F))
         : 0.0F;
      float gap = badgeW > 0.0F ? 8.0F : 0.0F;
      return Math.max(36.0F, w - badgeW - gap);
   }

   public static void drawSlider(float x, float y, float w, float h, float progress, String valueBadge, float hoverT) {
      drawSlider(x, y, w, h, progress, valueBadge, hoverT, 0.0F);
   }

   public static void drawSlider(float x, float y, float w, float h, float progress, String valueBadge,
         float hoverT, float lightRowT) {
      float p = UiAnimation.clamp01(progress);
      float hT = UiAnimation.clamp01(hoverT);
      float L = UiAnimation.clamp01(lightRowT);
      int accent = UiTheme.accentColor();

      InterFontUtil small = FontManager.uiSmall();
      float badgeW = valueBadge != null && !valueBadge.isEmpty()
         ? Math.max(34.0F, Math.min(w * 0.36F, (small != null ? small.getStringWidthFormatted(valueBadge) : 28.0F) + 12.0F))
         : 0.0F;
      float gap = badgeW > 0.0F ? 8.0F : 0.0F;
      float trackW = Math.max(36.0F, w - badgeW - gap);
      float barH = 4.5F;
      float barY = y + (h - barH) * 0.5F;

      int railFill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFF0A0812, 165), UiTheme.withAlpha(0xFF15131E, 64), L);
      int railBorder = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 24), UiTheme.withAlpha(0xFF15131E, 92), L);
      GlassRenderer.drawRoundedBox(x, barY, trackW, barH, barH * 0.5F, railFill, railBorder, 0.75F);
      float fillW = trackW * p;
      if (fillW > 1.0F) {
         GlassRenderer.drawRoundedGradientBoxHorizontal(
            x, barY, Math.max(barH, fillW), barH, barH * 0.5F,
            UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.20F),
            UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F),
            1.0F
         );
      }

      float knobX = x + fillW;
      float knobY = barY + barH * 0.5F;
      float halo = Math.max((0.35F + hT * 0.30F) * (1.0F - L), 0.0F);
      if (halo > 0.02F) {
         GlassRenderer.drawCircle(knobX, knobY, 5.2F + hT * 1.0F, UiTheme.withAlpha(accent, Math.round((90.0F + hT * 75.0F) * halo)));
      }
      int knobRing = UiTheme.withAlpha(0xFF15131E, Math.round(85.0F * L));
      if ((knobRing >>> 24) > 0) {
         GlassRenderer.drawCircle(knobX, knobY, 3.2F, 0xFFF8FAFC, knobRing, 0.9F);
      } else {
         GlassRenderer.drawCircle(knobX, knobY, 3.2F, 0xFFF8FAFC);
      }

      if (badgeW > 0.0F) {
         float bx = x + trackW + gap;
         float bh = Math.min(h, 18.0F);
         float by = y + (h - bh) * 0.5F;
         int badgeFill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 16), UiTheme.withAlpha(0xFF000000, 14), L);
         int badgeBorder = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 30), UiTheme.withAlpha(0xFF15131E, 55), L);
         GlassRenderer.drawRoundedBox(bx, by, badgeW, bh, 0.0F, badgeFill, badgeBorder, 1.0F);
         drawFittedCentered(valueBadge, bx + 3.0F, by, badgeW - 6.0F, bh,
            UiTheme.lerpArgb(UiTheme.textPrimary(), 0xFF15131E, L), true);
      }
   }

   public static void drawCellSlider(
      float x,
      float y,
      float w,
      float h,
      String leftLabel,
      String rightValue,
      float progress,
      float hoverT
   ) {
      drawCellSlider(x, y, w, h, leftLabel, rightValue, progress, hoverT, 0.0F);
   }

   public static void drawCellSlider(
      float x,
      float y,
      float w,
      float h,
      String leftLabel,
      String rightValue,
      float progress,
      float hoverT,
      float lightRowT
   ) {
      float p = UiAnimation.clamp01(progress);
      float hT = UiAnimation.clamp01(hoverT);
      float L = UiAnimation.clamp01(lightRowT);
      int accent = UiTheme.accentColor();
      float r = Math.min(7.5F, h * 0.42F);

      int cellFill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFF0C0A16, 145), UiTheme.withAlpha(0xFF15131E, 24), L);
      int cellBorder = UiTheme.lerpArgb(
         UiTheme.withAlpha(UiTheme.lerpArgb(0xFFFFFFFF, accent, hT * 0.7F), Math.round(36.0F + hT * 90.0F)),
         UiTheme.withAlpha(0xFF15131E, Math.round(44.0F + hT * 50.0F)), L);
      GlassRenderer.drawRoundedBox(x, y, w, h, r, cellFill, cellBorder, 1.0F);

      float fillW = Math.max(0.0F, (w - 2.0F) * p);
      if (fillW > 3.0F) {
         float fillAlpha = Math.max(0.0F, 1.0F - L * 0.72F);
         GlassRenderer.drawRoundedGradientBoxHorizontal(
            x + 1.0F,
            y + 1.0F,
            fillW,
            h - 2.0F,
            Math.max(2.0F, r - 1.0F),
            UiTheme.withAlpha(accent, Math.round((92.0F + hT * 36.0F) * fillAlpha)),
            UiTheme.withAlpha(UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.35F), Math.round((135.0F + hT * 42.0F) * fillAlpha)),
            1.0F
         );
      }

      float thumbX = Math.max(x + 3.0F, Math.min(x + w - 4.0F, x + 1.0F + fillW));
      int thumbCol = UiTheme.lerpArgb(0xE6F8FAFC, 0xFF201C2A, L);
      GlassRenderer.drawRoundedBox(thumbX - 1.2F, y + 3.0F, 2.4F, h - 6.0F, 1.2F, thumbCol, 0, 0.0F);

      int txt = UiTheme.lerpArgb(UiTheme.textPrimary(), 0xFF15131E, L);
      drawFittedLeft(leftLabel, x + 8.0F, y, Math.max(20.0F, w * 0.58F - 8.0F), h, txt, true);
      drawFittedRight(rightValue, x + w * 0.56F, y, x + w - 8.0F, h, txt, true);
   }

   public static void drawNumberStepper(
      float x,
      float y,
      float w,
      float h,
      String valueText,
      boolean canDec,
      boolean canInc,
      float decHoverT,
      float incHoverT
   ) {
      drawNumberStepper(x, y, w, h, valueText, canDec, canInc, decHoverT, incHoverT, 0.0F);
   }

   public static void drawNumberStepper(
      float x,
      float y,
      float w,
      float h,
      String valueText,
      boolean canDec,
      boolean canInc,
      float decHoverT,
      float incHoverT,
      float lightRowT
   ) {
      float L = UiAnimation.clamp01(lightRowT);
      int boxFill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 12), UiTheme.withAlpha(0xFF000000, 18), L);
      int boxBorder = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 30), UiTheme.withAlpha(0xFF15131E, 52), L);
      GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F, boxFill, boxBorder, 1.0F);

      float btnW = Math.min(22.0F, w * 0.28F);

      float decH = UiAnimation.clamp01(decHoverT);
      float incH = UiAnimation.clamp01(incHoverT);
      int decFill = canDec
         ? UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, Math.round(14.0F + 34.0F * decH)),
              UiTheme.withAlpha(0xFF000000, Math.round(16.0F + 24.0F * decH)), L)
         : UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 6), UiTheme.withAlpha(0xFF000000, 8), L);
      GlassRenderer.drawRoundedBox(x, y, btnW, h, 0.0F, decFill, 0, 0.0F);
      int decText = canDec
         ? UiTheme.lerpArgb(UiTheme.textPrimary(), 0xFF15131E, L)
         : UiTheme.lerpArgb(UiTheme.textDisabled(), 0xFF7B7588, L);
      drawFittedCentered("-", x, y, btnW, h, decText, true);

      float incX = x + w - btnW;
      int incFill = canInc
         ? UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, Math.round(14.0F + 34.0F * incH)),
              UiTheme.withAlpha(0xFF000000, Math.round(16.0F + 24.0F * incH)), L)
         : UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 6), UiTheme.withAlpha(0xFF000000, 8), L);
      GlassRenderer.drawRoundedBox(incX, y, btnW, h, 0.0F, incFill, 0, 0.0F);
      int incText = canInc
         ? UiTheme.lerpArgb(UiTheme.textPrimary(), 0xFF15131E, L)
         : UiTheme.lerpArgb(UiTheme.textDisabled(), 0xFF7B7588, L);
      drawFittedCentered("+", incX, y, btnW, h, incText, true);

      float midX = x + btnW + 2.0F;
      float midW = Math.max(10.0F, incX - midX - 2.0F);
      drawFittedCentered(valueText, midX, y, midW, h, UiTheme.lerpArgb(UiTheme.textPrimary(), 0xFF15131E, L), true);
   }

   public static void drawDropdownTrigger(
      float x,
      float y,
      float w,
      float h,
      String valueText,
      boolean open,
      boolean searchable,
      float hoverT
   ) {
      drawDropdownTrigger(x, y, w, h, valueText, open, searchable, hoverT, 0.0F);
   }

   public static void drawDropdownTrigger(
      float x,
      float y,
      float w,
      float h,
      String valueText,
      boolean open,
      boolean searchable,
      float hoverT,
      float lightRowT
   ) {
      float hT = UiAnimation.clamp01(hoverT);
      float L = UiAnimation.clamp01(lightRowT);
      int fill = UiTheme.lerpArgb(
         UiTheme.withAlpha(0xFFFFFFFF, open ? 30 : Math.round(12.0F + 26.0F * hT)),
         UiTheme.withAlpha(0xFF000000, open ? 26 : Math.round(12.0F + 16.0F * hT)), L);
      int ring = UiTheme.lerpArgb(
         open ? UiTheme.withAlpha(0xFFFFFFFF, 160) : UiTheme.withAlpha(0xFFFFFFFF, Math.round(28.0F + 44.0F * hT)),
         open ? UiTheme.withAlpha(0xFF15131E, 135) : UiTheme.withAlpha(0xFF15131E, Math.round(44.0F + 36.0F * hT)), L);
      GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F, fill, ring, 1.0F);

      float leftPad = 9.0F;
      int iconCol = UiTheme.lerpArgb(UiTheme.textMuted(), 0xFF3B3545, L);
      if (searchable && LucideIcon.SEARCH.isAvailable() && w >= 66.0F) {
         LucideIcon.SEARCH.draw(x + 8.0F, y + (h - 10.0F) * 0.5F, 10.0F, iconCol, false);
         leftPad = 22.0F;
      }

      float availW = Math.max(14.0F, w - leftPad - 20.0F);
      drawFittedLeft(valueText, x + leftPad, y, availW, h, UiTheme.lerpArgb(UiTheme.textPrimary(), 0xFF15131E, L), true);

      if (LucideIcon.CHEVRON_DOWN.isAvailable()) {
         int chev = UiTheme.lerpArgb(open ? UiTheme.textPrimary() : UiTheme.textSecondary(),
            open ? 0xFF15131E : 0xFF3B3545, L);
         LucideIcon.CHEVRON_DOWN.draw(x + w - 15.0F, y + (h - 10.0F) * 0.5F, 10.0F, chev, false);
      }
   }

   public static void drawSearchField(
      float x,
      float y,
      float w,
      float h,
      String query,
      String placeholder,
      boolean focused,
      float hoverT
   ) {
      float hT = UiAnimation.clamp01(hoverT);
      int fill = UiTheme.withAlpha(0xFFFFFFFF, focused ? 34 : Math.round(12.0F + 22.0F * hT));
      int ring = UiTheme.withAlpha(0xFFFFFFFF, focused ? 170 : Math.round(28.0F + 44.0F * hT));
      GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F, fill, ring, 1.0F);

      float iconSize = 10.0F;
      if (LucideIcon.SEARCH.isAvailable()) {
         LucideIcon.SEARCH.draw(x + 9.0F, y + (h - iconSize) * 0.5F, iconSize, focused ? UiTheme.textPrimary() : UiTheme.textMuted(), false);
      }

      boolean empty = query == null || query.isEmpty();
      float rightReserve = empty ? 8.0F : 22.0F;
      float textX = x + 24.0F;
      float textW = Math.max(12.0F, x + w - rightReserve - textX);
      boolean caretOn = focused && (System.currentTimeMillis() / 500L) % 2L == 0L;
      if (empty) {
         if (caretOn) {
            drawFittedLeft("|", textX, y, 6.0F, h, UiTheme.textPrimary(), true);
         }
         drawFittedLeft(placeholder, textX + (focused ? 4.0F : 0.0F), y, Math.max(8.0F, textW - 4.0F), h, UiTheme.textMuted(), true);
      } else {
         String shown = caretOn ? query + "|" : query;
         drawFittedLeft(shown, textX, y, textW, h, UiTheme.textPrimary(), true);
      }

      if (!empty && LucideIcon.CLOSE.isAvailable()) {
         LucideIcon.CLOSE.draw(x + w - 16.0F, y + (h - 9.0F) * 0.5F, 9.0F, UiTheme.textMuted(), false);
      }
   }

   public static void drawCollapsibleHeader(
      float x,
      float y,
      float w,
      float h,
      String title,
      String badge,
      boolean expanded,
      float hoverT
   ) {
      int accent = UiTheme.accentColor();
      float hT = UiAnimation.clamp01(hoverT);
      if (hT > 0.02F) {
         GlassRenderer.drawRoundedBox(x, y, w, h, 6.0F, UiTheme.withAlpha(UiTheme.lerpArgb(0xFFFFFFFF, accent, 0.35F), Math.round(28.0F * hT)), 0, 0.0F);
      }

      LucideIcon chev = expanded ? LucideIcon.CHEVRON_DOWN : LucideIcon.CHEVRON_RIGHT;
      if (chev.isAvailable()) {
         chev.draw(x + 4.0F, y + (h - 9.0F) * 0.5F, 9.0F, expanded ? UiTheme.accentSoftGlow() : UiTheme.textMuted(), false);
      }

      float tx = x + 17.0F;
      InterFontUtil small = FontManager.uiSmall();
      float badgeW = badge != null && !badge.isEmpty() && small != null ? small.getStringWidthFormatted(badge) + 12.0F : 0.0F;
      drawFittedLeft(title, tx, y, Math.max(20.0F, w - 24.0F - badgeW), h, UiTheme.textPrimary(), true);

      if (badge != null && !badge.isEmpty()) {
         float bx = x + w - badgeW - 2.0F;
         float bh = 13.0F;
         float by = y + (h - bh) * 0.5F;
         GlassRenderer.drawRoundedBox(bx, by, badgeW, bh, 0.0F, UiTheme.withAlpha(0xFFFFFFFF, 16), UiTheme.withAlpha(0xFFFFFFFF, 30), 1.0F);
         drawFittedCentered(badge, bx + 2.0F, by, badgeW - 4.0F, bh, UiTheme.textSecondary(), true);
      }

      GlassRenderer.drawSeparator(x + 2.0F, y + h - 0.5F, x + w - 2.0F, y + h - 0.5F, 1.0F, UiTheme.glassDivider());
   }

   public static void drawButton(
      float x,
      float y,
      float w,
      float h,
      String label,
      LucideIcon icon,
      boolean primary,
      float hoverT,
      boolean enabled,
      int mouseX,
      int mouseY
   ) {
      drawButton(x, y, w, h, label, icon, primary, hoverT, enabled, mouseX, mouseY, 0.0F);
   }

   public static void drawButton(
      float x,
      float y,
      float w,
      float h,
      String label,
      LucideIcon icon,
      boolean primary,
      float hoverT,
      boolean enabled,
      int mouseX,
      int mouseY,
      float lightRowT
   ) {
      float hT = UiAnimation.clamp01(hoverT);
      float L = UiAnimation.clamp01(lightRowT);

      if (!enabled) {
         int fill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 10), UiTheme.withAlpha(0xFF000000, 10), L);
         int ring = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, 18), UiTheme.withAlpha(0xFF15131E, 34), L);
         GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F, fill, ring, 1.0F);
         drawButtonContent(x, y, w, h, label, icon, UiTheme.lerpArgb(UiTheme.textDisabled(), 0xFF787286, L));
         return;
      }

      if (primary) {
         // The reference's emphasised control: a flat light plate with dark text, like the active tab.
         int fill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFF1F2F7, 236), UiTheme.withAlpha(0xFF000000, 34), L);
         GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F, fill, 0, 0.0F);
         drawButtonContent(x, y, w, h, label, icon, 0xFF15131E);
      } else {
         int fill = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, Math.round(14.0F + 30.0F * hT)),
            UiTheme.withAlpha(0xFF000000, Math.round(14.0F + 18.0F * hT)), L);
         int ring = UiTheme.lerpArgb(UiTheme.withAlpha(0xFFFFFFFF, Math.round(30.0F + 46.0F * hT)),
            UiTheme.withAlpha(0xFF15131E, Math.round(44.0F + 36.0F * hT)), L);
         GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F, fill, ring, 1.0F);
         drawButtonContent(x, y, w, h, label, icon, UiTheme.lerpArgb(UiTheme.textPrimary(), 0xFF15131E, L));
      }
   }

   /** Centres an optional icon + fitted label inside a control box, in the given colour. */
   private static void drawButtonContent(float x, float y, float w, float h, String label, LucideIcon icon, int color) {
      InterFontUtil font = FontManager.uiSmall();
      FontRenderer legacy = Minecraft.getMinecraft().fontRendererObj;
      boolean iconOnly = label == null || label.isEmpty();
      boolean hasIcon = icon != null && icon.isAvailable() && (iconOnly || w >= 36.0F);
      float iconSize = iconOnly ? Math.min(11.0F, Math.min(w, h) * 0.54F) : 9.5F;
      float maxTextW = iconOnly ? 0.0F : Math.max(8.0F, w - (hasIcon ? 24.0F : 12.0F));
      String fit = iconOnly ? "" : (font != null ? FontManager.uiFit(font, label, maxTextW) : legacy.trimStringToWidth(label, Math.round(maxTextW)));
      float textW = fit.isEmpty() ? 0.0F : (font != null ? font.getStringWidthFormatted(fit) : (float)legacy.getStringWidth(fit));
      float gap = hasIcon && !fit.isEmpty() ? 5.0F : 0.0F;
      float totalW = (hasIcon ? iconSize : 0.0F) + gap + textW;
      float sx = x + (w - totalW) * 0.5F;

      if (hasIcon) {
         icon.draw(sx, y + (h - iconSize) * 0.5F, iconSize, color, false);
      }
      if (!fit.isEmpty()) {
         float tx = sx + (hasIcon ? iconSize + gap : 0.0F);
         if (font != null) {
            font.drawVerticallyCenteredString(fit, (double)tx, (double)y, (double)h, color);
         } else {
            legacy.drawStringWithShadow(fit, tx, y + (h - 8.0F) * 0.5F, color);
         }
      }
   }

   public static void drawGlassPopover(
      float x,
      float y,
      float w,
      float h,
      int guiHeight,
      List<String> items,
      int selectedIndex,
      int hoveredIndex,
      boolean searchable,
      String searchText,
      float scrollY
   ) {
      int accent = UiTheme.accentColor();
      GlassRenderer.drawFloatingGlassPopup(x, y, w, h, 0.0F, 1.0F, UiTheme.withAlpha(0xFFFFFFFF, 120));

      float listTop = y + 4.0F;
      if (searchable) {
         drawSearchField(x + 5.0F, y + 5.0F, w - 10.0F, 18.0F, searchText, "Filter...", true, 0.4F);
         listTop = y + 27.0F;
      }

      float listBottom = y + h - 4.0F;
      float rowH = 17.0F;
      float totalH = (float)items.size() * rowH;
      float viewH = Math.max(1.0F, listBottom - listTop);
      boolean hasScroll = totalH > viewH;
      float padX = 5.0F;
      float rowW = w - padX * 2.0F - (hasScroll ? 6.0F : 0.0F);

      pushScaledVerticalScissor(listTop, listBottom, guiHeight);
      try {
         for (int i = 0; i < items.size(); i++) {
            float ry = listTop - scrollY + (float)i * rowH;
            if (ry + rowH < listTop || ry > listBottom) {
               continue;
            }
            boolean sel = i == selectedIndex;
            boolean hov = i == hoveredIndex;
            if (sel) {
               // The current option reads as the reference's active row: a flat light plate, dark text.
               GlassRenderer.drawRoundedBox(x + padX, ry, rowW, rowH - 1.0F, 0.0F, UiTheme.withAlpha(0xFFF1F2F7, 224), 0, 0.0F);
            } else if (hov) {
               GlassRenderer.drawRoundedBox(x + padX, ry, rowW, rowH - 1.0F, 0.0F, UiTheme.withAlpha(0xFFFFFFFF, 34), 0, 0.0F);
            }
            drawFittedLeft(items.get(i), x + padX + 7.0F, ry, rowW - 22.0F, rowH - 1.0F, sel ? 0xFF15131E : UiTheme.textSecondary(), true);
            if (sel && LucideIcon.CHECK.isAvailable()) {
               LucideIcon.CHECK.draw(x + padX + rowW - 13.0F, ry + (rowH - 9.0F) * 0.5F, 8.5F, 0xFF15131E, false);
            }
         }
      } finally {
         GlassRenderer.popScissor();
      }

      if (hasScroll && viewH > 12.0F) {
         float trackX = x + w - 7.0F;
         GlassRenderer.drawRoundedBox(trackX, listTop, 3.0F, viewH, 1.5F, UiTheme.withAlpha(0xFFFFFFFF, 18), 0, 0.0F);
         float thumbH = Math.max(14.0F, viewH * Math.min(1.0F, viewH / totalH));
         float maxScroll = Math.max(1.0F, totalH - viewH);
         float thumbY = listTop + (viewH - thumbH) * Math.min(1.0F, Math.max(0.0F, scrollY / maxScroll));
         GlassRenderer.drawRoundedBox(trackX, thumbY, 3.0F, thumbH, 1.5F, UiTheme.withAlpha(0xFFE2E5EE, 205), 0, 0.0F);
      }
   }

   public static void drawFittedLeft(String text, float x, float y, float maxW, float h, int color, boolean smallFont) {
      if (text == null || maxW <= 4.0F) {
         return;
      }
      InterFontUtil font = smallFont ? FontManager.uiSmall() : FontManager.uiBody();
      if (font != null) {
         font.drawVerticallyCenteredString(FontManager.uiFit(font, text, maxW), (double)x, (double)y, (double)h, color);
      } else {
         FontRenderer legacy = Minecraft.getMinecraft().fontRendererObj;
         legacy.drawStringWithShadow(legacy.trimStringToWidth(text, Math.round(maxW)), x, y + (h - 8.0F) * 0.5F, color);
      }
   }

   public static void drawFittedRight(String text, float rightBoundLeft, float y, float rightEdge, float h, int color, boolean smallFont) {
      if (text == null) {
         return;
      }
      InterFontUtil font = smallFont ? FontManager.uiSmall() : FontManager.uiBody();
      float avail = Math.max(8.0F, rightEdge - rightBoundLeft);
      if (font != null) {
         String fit = FontManager.uiFit(font, text, avail);
         float tw = font.getStringWidthFormatted(fit);
         font.drawVerticallyCenteredString(fit, (double)(rightEdge - tw), (double)y, (double)h, color);
      } else {
         FontRenderer legacy = Minecraft.getMinecraft().fontRendererObj;
         String fit = legacy.trimStringToWidth(text, Math.round(avail));
         legacy.drawStringWithShadow(fit, rightEdge - (float)legacy.getStringWidth(fit), y + (h - 8.0F) * 0.5F, color);
      }
   }

   public static void drawFittedCentered(String text, float x, float y, float w, float h, int color, boolean smallFont) {
      if (text == null || w <= 4.0F) {
         return;
      }
      InterFontUtil font = smallFont ? FontManager.uiSmall() : FontManager.uiBody();
      if (font != null) {
         String fit = FontManager.uiFit(font, text, w);
         font.drawCenteredStringInBox(fit, (double)x, (double)y, (double)w, (double)h, color);
      } else {
         FontRenderer legacy = Minecraft.getMinecraft().fontRendererObj;
         String fit = legacy.trimStringToWidth(text, Math.round(w));
         legacy.drawStringWithShadow(fit, x + (w - (float)legacy.getStringWidth(fit)) * 0.5F, y + (h - 8.0F) * 0.5F, color);
      }
   }
}
