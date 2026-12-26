package net.augustus.ui.modern.components;

import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * Glassmorphic segmented control tray with an animated sliding active pill,
 * optional Tabler icons, and responsive label condensation for narrow viewports.
 */
public class SegmentedTabs {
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
   private float animPillX = -1.0F;
   private float animPillW = -1.0F;

   private float boundsX;
   private float boundsY;
   private float boundsW;
   private float boundsH;

   public SegmentedTabs(TabItem[] items) {
      this.items = items != null ? items : new TabItem[0];
      this.hoverT = new float[this.items.length];
   }

   public void draw(float x, float y, float width, float height, int activeIndex, int mouseX, int mouseY) {
      this.boundsX = x;
      this.boundsY = y;
      this.boundsW = width;
      this.boundsH = height;

      if (this.items.length == 0 || width <= 8.0F || height <= 8.0F) {
         return;
      }

      int accent = UiTheme.accentColor();
      float trayRadius = Math.min(9.0F, height * 0.36F);
      MenuScreenSkin.drawWellSurface(x, y, width, height, trayRadius, 0.0F, 0.0F, (float)mouseX, (float)mouseY, accent);

      float pad = 3.0F;
      float innerW = Math.max(8.0F, width - pad * 2.0F);
      float segW = innerW / (float)this.items.length;
      float segH = Math.max(8.0F, height - pad * 2.0F);
      float segY = y + pad;
      float pillRadius = Math.max(4.0F, trayRadius - 2.0F);

      int safeActive = Math.max(0, Math.min(this.items.length - 1, activeIndex));
      float targetX = x + pad + segW * (float)safeActive;
      float targetW = segW;
      if (this.animPillX < 0.0F) {
         this.animPillX = targetX;
         this.animPillW = targetW;
      } else {
         this.animPillX = UiAnimation.smooth(this.animPillX, targetX, 24.0F);
         this.animPillW = UiAnimation.smooth(this.animPillW, targetW, 24.0F);
      }

      for (int i = 0; i < this.items.length; i++) {
         float sx = x + pad + segW * (float)i;
         boolean hovered = RenderUtil.isHovered(sx, segY, segW, segH, mouseX, mouseY);
         this.hoverT[i] = UiTheme.smoothState(this.hoverT[i], hovered && i != safeActive ? 1.0F : 0.0F);
         if (this.hoverT[i] > 0.02F) {
            int hoverFill = UiTheme.withAlpha(UiTheme.lerpArgb(MenuScreenSkin.fillTop(), accent, 0.22F), Math.round(92.0F * this.hoverT[i]));
            GlassRenderer.drawRoundedBox(sx + 1.0F, segY, Math.max(2.0F, segW - 2.0F), segH, pillRadius, hoverFill, 0, 0.0F);
         }
      }

      drawActiveSegmentPill(this.animPillX, segY, this.animPillW, segH, pillRadius, mouseX, mouseY, accent);

      boolean showIcon = segW >= 30.0F;
      boolean showText = segW >= 44.0F;
      InterFontUtil font = FontManager.uiSmall();
      FontRenderer legacy = Minecraft.getMinecraft().fontRendererObj;

      for (int i = 0; i < this.items.length; i++) {
         TabItem item = this.items[i];
         float sx = x + pad + segW * (float)i;
         boolean isActive = i == safeActive;
         float hT = this.hoverT[i];
         int textColor = isActive
            ? UiTheme.textPrimary()
            : UiTheme.lerpArgb(UiTheme.textMuted(), UiTheme.textPrimary(), hT * 0.85F);
         int iconColor = isActive
            ? UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.55F)
            : UiTheme.lerpArgb(UiTheme.textMuted(), UiTheme.textSecondary(), hT * 0.85F);

         String text = "";
         if (showText) {
            float iconReserve = showIcon && item.icon != null && item.icon.isAvailable() ? 13.0F : 0.0F;
            float maxTextW = Math.max(8.0F, segW - 10.0F - iconReserve);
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
         float startX = sx + (segW - contentW) * 0.5F;

         if (hasIcon) {
            item.icon.draw(startX, segY + (segH - iconSize) * 0.5F, iconSize, iconColor, false);
         }
         if (!text.isEmpty()) {
            float tx = startX + (hasIcon ? iconSize + gap : 0.0F);
            if (font != null) {
               font.drawVerticallyCenteredString(text, (double)tx, (double)segY, (double)segH, textColor);
            } else {
               legacy.drawStringWithShadow(text, tx, segY + (segH - 8.0F) * 0.5F, textColor);
            }
         }
      }
   }

   private static void drawActiveSegmentPill(
      float x,
      float y,
      float w,
      float h,
      float r,
      int mouseX,
      int mouseY,
      int accent
   ) {
      if (w <= 4.0F || h <= 4.0F) {
         return;
      }
      GlassRenderer.drawGlassMaterialPane(x, y, w, h, r, UiTheme.LEVEL_CONTROL_RAISED, 0.0F, 0.0F);
      int top = UiTheme.withAlpha(UiTheme.lerpArgb(MenuScreenSkin.fillTop(), accent, 0.28F), 215);
      int bottom = UiTheme.withAlpha(UiTheme.lerpArgb(MenuScreenSkin.fillBottom(), accent, 0.16F), 220);
      int border = UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.25F), 175);
      float lightX = Math.max(x + w * 0.15F, Math.min(x + w * 0.85F, (float)mouseX));
      float lightY = Math.max(y + h * 0.25F, Math.min(y + h * 0.75F, (float)mouseY));
      GlassRenderer.drawMenuGlassBox(
         x,
         y,
         w,
         h,
         r,
         top,
         bottom,
         border,
         1.0F,
         lightX,
         lightY,
         0.16F,
         Math.max(w, h) * 0.55F,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.48F)
      );
   }

   public int hitTest(int mouseX, int mouseY) {
      if (this.items.length == 0 || this.boundsW <= 8.0F || this.boundsH <= 8.0F) {
         return -1;
      }
      float pad = 3.0F;
      float segY = this.boundsY + pad;
      float segH = Math.max(8.0F, this.boundsH - pad * 2.0F);
      if ((float)mouseY < segY || (float)mouseY > segY + segH) {
         return -1;
      }
      float innerW = Math.max(8.0F, this.boundsW - pad * 2.0F);
      float segW = innerW / (float)this.items.length;
      for (int i = 0; i < this.items.length; i++) {
         float sx = this.boundsX + pad + segW * (float)i;
         if ((float)mouseX >= sx && (float)mouseX < sx + segW) {
            return i;
         }
      }
      return -1;
   }
}
