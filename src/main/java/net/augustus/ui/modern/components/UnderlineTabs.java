package net.augustus.ui.modern.components;

import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * Web-app style underline tab strip with animated sliding accent indicator bar,
 * icon support, and clean glass hover feedback.
 */
public class UnderlineTabs {
   public static final class TabItem {
      public final String id;
      public final String label;
      public final String shortLabel;
      public final LucideIcon icon;

      public TabItem(String id, String label, String shortLabel, LucideIcon icon) {
         this.id = id;
         this.label = label;
         this.shortLabel = shortLabel;
         this.icon = icon;
      }
   }

   private final TabItem[] items;
   private final float[] hoverT;
   private final float[] segX;
   private final float[] segW;

   private float animLineX = -1.0F;
   private float animLineW = -1.0F;

   private float boundsX;
   private float boundsY;
   private float boundsW;
   private float boundsH;

   public UnderlineTabs(TabItem[] items) {
      this.items = items != null ? items : new TabItem[0];
      this.hoverT = new float[this.items.length];
      this.segX = new float[this.items.length];
      this.segW = new float[this.items.length];
   }

   public void draw(float x, float y, float width, float height, int activeIndex, int mouseX, int mouseY) {
      this.boundsX = x;
      this.boundsY = y;
      this.boundsW = width;
      this.boundsH = height;

      if (this.items.length == 0 || width <= 8.0F || height <= 8.0F) {
         return;
      }

      GlassRenderer.drawSeparator(x, y + height - 1.0F, x + width, y + height - 1.0F, 1.0F, UiTheme.glassDivider());

      float eachW = width / (float)this.items.length;
      int safeActive = Math.max(0, Math.min(this.items.length - 1, activeIndex));
      int accent = UiTheme.accentColor();
      InterFontUtil font = FontManager.uiSmall();
      FontRenderer legacy = Minecraft.getMinecraft().fontRendererObj;

      boolean showIcon = eachW >= 34.0F;
      boolean showText = eachW >= 48.0F;

      for (int i = 0; i < this.items.length; i++) {
         float sx = x + eachW * (float)i;
         this.segX[i] = sx;
         this.segW[i] = eachW;

         boolean isActive = i == safeActive;
         boolean hovered = RenderUtil.isHovered(sx, y, eachW, height, mouseX, mouseY);
         this.hoverT[i] = UiTheme.smoothState(this.hoverT[i], hovered && !isActive ? 1.0F : 0.0F);
         float hT = this.hoverT[i];

         if (hT > 0.02F) {
            int hoverBg = UiTheme.withAlpha(UiTheme.lerpArgb(0xFFFFFFFF, accent, 0.35F), Math.round(28.0F * hT));
            GlassRenderer.drawRoundedBox(sx + 2.0F, y + 1.0F, Math.max(4.0F, eachW - 4.0F), height - 4.0F, 6.0F, hoverBg, 0, 0.0F);
         }

         TabItem item = this.items[i];
         int textCol = isActive
            ? UiTheme.textPrimary()
            : UiTheme.lerpArgb(UiTheme.textMuted(), UiTheme.textPrimary(), hT * 0.90F);
         int iconCol = isActive
            ? UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F)
            : UiTheme.lerpArgb(UiTheme.textMuted(), UiTheme.textSecondary(), hT * 0.90F);

         String text = "";
         if (showText) {
            float iconReserve = showIcon && item.icon != null && item.icon.isAvailable() ? 13.0F : 0.0F;
            float maxTextW = Math.max(8.0F, eachW - 8.0F - iconReserve);
            if (font != null) {
               String candidate = font.getStringWidthFormatted(item.label) <= maxTextW ? item.label : item.shortLabel;
               text = FontManager.uiFit(font, candidate, maxTextW);
            } else {
               String candidate = legacy.getStringWidth(item.label) <= maxTextW ? item.label : item.shortLabel;
               text = legacy.trimStringToWidth(candidate, Math.round(maxTextW));
            }
         }

         boolean hasIcon = showIcon && item.icon != null && item.icon.isAvailable();
         float iconSize = showText ? 9.5F : 11.0F;
         float textW = 0.0F;
         if (!text.isEmpty()) {
            textW = font != null ? font.getStringWidthFormatted(text) : (float)legacy.getStringWidth(text);
         }
         float gap = hasIcon && !text.isEmpty() ? 4.0F : 0.0F;
         float contentW = (hasIcon ? iconSize : 0.0F) + gap + textW;
         float startX = sx + (eachW - contentW) * 0.5F;
         float midY = y + (height - 3.0F) * 0.5F;

         if (hasIcon) {
            item.icon.draw(startX, midY - iconSize * 0.5F, iconSize, iconCol, false);
         }
         if (!text.isEmpty()) {
            float tx = startX + (hasIcon ? iconSize + gap : 0.0F);
            if (font != null) {
               font.drawVerticallyCenteredString(text, (double)tx, (double)y, (double)(height - 2.0F), textCol);
            } else {
               legacy.drawStringWithShadow(text, tx, midY - 4.0F, textCol);
            }
         }
      }

      float targetX = this.segX[safeActive] + Math.min(8.0F, eachW * 0.12F);
      float targetW = Math.max(10.0F, this.segW[safeActive] - Math.min(16.0F, eachW * 0.24F));
      if (this.animLineX < 0.0F) {
         this.animLineX = targetX;
         this.animLineW = targetW;
      } else {
         this.animLineX = UiAnimation.smooth(this.animLineX, targetX, 24.0F);
         this.animLineW = UiAnimation.smooth(this.animLineW, targetW, 24.0F);
      }

      float lineY = y + height - 2.2F;
      GlassRenderer.drawSoftShadow(
         this.animLineX,
         lineY,
         this.animLineW,
         2.2F,
         1.1F,
         6.0F,
         0.0F,
         UiTheme.withAlpha(accent, 140)
      );
      GlassRenderer.drawRoundedGradientBoxHorizontal(
         this.animLineX,
         lineY,
         this.animLineW,
         2.2F,
         1.1F,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.20F),
         UiTheme.lerpArgb(accent, UiTheme.accentSoftGlow(), 0.35F),
         1.0F
      );
   }

   public int hitTest(int mouseX, int mouseY) {
      if (this.items.length == 0 || !RenderUtil.isHovered(this.boundsX, this.boundsY, this.boundsW, this.boundsH, mouseX, mouseY)) {
         return -1;
      }
      for (int i = 0; i < this.items.length; i++) {
         if ((float)mouseX >= this.segX[i] && (float)mouseX < this.segX[i] + this.segW[i]) {
            return i;
         }
      }
      return -1;
   }
}
