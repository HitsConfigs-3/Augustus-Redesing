package net.augustus.ui.modern.components;

import java.util.List;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.font.TextWrapper;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

/**
 * Reusable pure transparent Liquid Glass floating tooltip with legible Inter typography,
 * crisp ambient rim borders, and smooth scale + fade entrance animation.
 */
public final class ModernTooltip {
   private static final float PAD_X = 11.0F;
   private static final float PAD_Y = 7.5F;
   private static final float LINE_GAP = 3.0F;

   private static String lastTooltipText = null;
   private static long lastDrawTimeMs = 0L;
   private static float openAnim = 0.0F;

   private ModernTooltip() {
   }

   /**
    * Applies the ClickGUI open/close envelope to one ARGB at the point of draw.
    *
    * <p>WHY it is folded in here and not passed in: this class is only ever reached through the ClickGUI's
    * own tooltip path, and the tooltip has its own entrance envelope ({@code eased}). Applying the overlay
    * envelope to the already-eased colour keeps both factors on the same value exactly once - the tooltip's
    * own alpha stays inside {@code eased}, and the overlay multiplies the finished colour. Multiplying
    * {@code eased} by the overlay separately would be a second application and would fade at the square.
    *
    * <p>The border and the text are each wrapped once, at their draw.
    */
   private static int faded(int argb) {
      // Settled overlay (everything except the ~288 ms open/close transition): skip the arithmetic.
      return ClickGuiScreen.getScreenFade() >= 0.999F ? argb : ClickGuiScreen.fadeArgb(argb);
   }

   public static void draw(CustomFontUtil preferredFont, String text, int anchorX, int anchorY, int maxWrapWidth) {
      draw(preferredFont, text, anchorX, anchorY, maxWrapWidth, 1.0F);
   }

   /** Same tooltip, optionally drawn smaller ({@code sizeScale} &lt; 1) than the ClickGUI's default. */
   public static void draw(CustomFontUtil preferredFont, String text, int anchorX, int anchorY, int maxWrapWidth,
         float sizeScale) {
      draw(preferredFont, text, anchorX, anchorY, maxWrapWidth, sizeScale, false);
   }

   /**
    * Full form: {@code sizeScale} shrinks the whole tooltip, and {@code neutral} paints a neutral dark glass
    * instead of the Client Colour tint (used by the bar sheet when Tinted glass is off).
    */
   public static void draw(CustomFontUtil preferredFont, String text, int anchorX, int anchorY, int maxWrapWidth,
         float sizeScale, boolean neutral) {
      if (text == null || text.isEmpty()) {
         return;
      }
      float s = Math.max(0.4F, Math.min(1.3F, sizeScale));

      long now = System.currentTimeMillis();
      if (!text.equals(lastTooltipText) || now - lastDrawTimeMs > 120L) {
         openAnim = 0.0F;
         lastTooltipText = text;
      }
      lastDrawTimeMs = now;
      openAnim = UiAnimation.smooth(openAnim, 1.0F, 22.0F);
      float eased = UiAnimation.easeOutCubic(openAnim);
      if (eased <= 0.01F) {
         eased = 0.02F;
      }

      CustomFontUtil font = preferredFont != null ? preferredFont : FontManager.interMedium;
      List<String> lines = TextWrapper.wrapText(text, Math.max(160, maxWrapWidth), font);
      if (lines.isEmpty()) {
         return;
      }

      float maxLineW = 0.0F;
      for (String line : lines) {
         maxLineW = Math.max(maxLineW, font.getStringWidth(line));
      }

      float lineH = font.getFontHeight();
      float boxW = maxLineW + PAD_X * 2.0F;
      float boxH = lines.size() * lineH + Math.max(0, lines.size() - 1) * LINE_GAP + PAD_Y * 2.0F;

      // GUI-space bounds (NOT Display pixels) - otherwise the flip never triggers and the tooltip runs off
      // the right edge of the scaled GUI.
      int screenW;
      int screenH;
      Minecraft mc = Minecraft.getMinecraft();
      if (mc != null) {
         ScaledResolution sr = new ScaledResolution(mc);
         screenW = Math.max(320, sr.getScaledWidth());
         screenH = Math.max(240, sr.getScaledHeight());
      } else {
         screenW = Math.max(320, Display.getWidth());
         screenH = Math.max(240, Display.getHeight());
      }
      float drawScale = s * (0.95F + 0.05F * eased);
      float viewW = boxW * drawScale;
      float viewH = boxH * drawScale;
      float gapX = 5.0F;
      float gapY = 7.0F;

      // Anchor the tooltip so its nearest edge sits `gap` from the cursor and it scales FROM that edge, so
      // the drawn box stays right next to the pointer instead of drifting away as it shrinks.
      boolean flip = anchorX + gapX + viewW > screenW - 8.0F;
      float pivotX;
      float boxX;
      if (flip) {
         pivotX = anchorX - gapX;        // the box's right edge, nearest the cursor
         boxX = pivotX - boxW;
         if (pivotX - viewW < 8.0F) {
            pivotX = 8.0F + viewW;
            boxX = pivotX - boxW;
         }
      } else {
         pivotX = anchorX + gapX;        // the box's left edge, nearest the cursor
         boxX = pivotX;
      }
      float pivotY = anchorY + gapY;
      if (pivotY + viewH > screenH - 8.0F) {
         pivotY = Math.max(8.0F, screenH - 8.0F - viewH);
      }
      float boxY = pivotY;

      GL11.glPushMatrix();
      GL11.glTranslatef(pivotX, pivotY, 0.0F);
      GL11.glScalef(drawScale, drawScale, 1.0F);
      GL11.glTranslatef(-pivotX, -pivotY, 0.0F);

      if (neutral) {
         int base = UiTheme.glassNeutralRgb(Math.min(1.0F, UiTheme.glassDarkness() + 0.08F));
         int fillTop = UiTheme.withAlpha(UiTheme.lerpArgb(base, 0xFFFFFFFF, 0.05F), Math.round(228.0F * eased));
         int fillBot = UiTheme.withAlpha(UiTheme.lerpArgb(base, 0xFF05050B, 0.28F), Math.round(240.0F * eased));
         GlassRenderer.drawSoftShadow(boxX, boxY, boxW, boxH, UiTheme.POPUP_RADIUS, 10.0F, 3.0F,
            UiTheme.glassShadowArgb(0.45F * eased));
         GlassRenderer.drawRoundedGradientBox(boxX, boxY, boxW, boxH, UiTheme.POPUP_RADIUS,
            fillTop, fillBot, UiTheme.withAlpha(UiTheme.glassBorderStrong(), Math.round(96.0F * eased)), 1.0F, 0.0F);
      } else {
         GlassRenderer.drawFloatingGlassPopup(boxX, boxY, boxW, boxH, UiTheme.POPUP_RADIUS, UiTheme.BORDER_THICKNESS,
            faded(UiTheme.glassBorderStrong()), eased);
      }

      // `eased` is this tooltip's own entrance envelope; the overlay envelope is multiplied onto the
      // finished colour here, once, so the two factors never compound.
      int textArgb = faded(UiTheme.scaleAlpha(UiTheme.textPrimary(), eased));
      float textY = boxY + PAD_Y;
      for (String line : lines) {
         font.drawString(line, (double)(boxX + PAD_X), (double)textY, textArgb);
         textY += lineH + LINE_GAP;
      }

      GL11.glPopMatrix();
   }
}
