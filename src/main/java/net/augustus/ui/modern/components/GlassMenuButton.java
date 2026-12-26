package net.augustus.ui.modern.components;

import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.ui.TabbedMenuScreen;
import net.augustus.ui.menu.MenuBackdrop;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

/**
 * Sleek Augustus-styled frosted glass button for client menu tabs, supporting Tabler icons,
 * trailing chevrons, semantic variants, smaller crisp Inter typography, and cursor-tracking hover glow.
 */
public class GlassMenuButton extends GuiButton {
   public enum Variant {
      DEFAULT,
      PRIMARY,
      DANGER,
      TOGGLE
   }

   private static InterFontUtil cachedButtonFont;
   private static final int FROST_ARC_STEPS = 6;

   private LucideIcon leftIcon;
   private LucideIcon rightIcon;
   private Variant variant = Variant.DEFAULT;
   private Boolean toggleState;
   private boolean iconOnly;
   private float hoverAnim;
   private float pressAnim;

   public GlassMenuButton(int id, int x, int y, int width, int height, String label) {
      super(id, x, y, width, height, label);
   }

   public GlassMenuButton withIcon(LucideIcon icon) {
      this.leftIcon = icon;
      return this;
   }

   public GlassMenuButton withTrailingIcon(LucideIcon icon) {
      this.rightIcon = icon;
      return this;
   }

   public GlassMenuButton withVariant(Variant variant) {
      this.variant = variant != null ? variant : Variant.DEFAULT;
      return this;
   }

   public GlassMenuButton withToggleState(boolean enabled) {
      this.variant = Variant.TOGGLE;
      this.toggleState = Boolean.valueOf(enabled);
      return this;
   }

   public GlassMenuButton withIconOnly(boolean iconOnly) {
      this.iconOnly = iconOnly;
      return this;
   }

   public void setToggleState(boolean enabled) {
      this.toggleState = Boolean.valueOf(enabled);
   }

   private static InterFontUtil buttonFont() {
      if (cachedButtonFont == null && FontManager.interMedium != null) {
         cachedButtonFont = FontManager.interMedium.deriveSize(10.5F);
      }
      return cachedButtonFont != null ? cachedButtonFont : FontManager.body();
   }

   @Override
   public void drawButton(Minecraft mc, int mouseX, int mouseY) {
      if (!this.visible) {
         return;
      }
      this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
         && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
      this.hoverAnim = UiTheme.smoothState(this.hoverAnim, this.enabled && this.hovered ? 1.0F : 0.0F);
      this.pressAnim = UiTheme.smoothPress(this.pressAnim, this.enabled && this.hovered && UiAnimation.isPrimaryMouseDown());

      float x = (float)this.xPosition;
      float y = (float)this.yPosition;
      float w = (float)this.width;
      float h = (float)this.height;
      float r = ClientManagers.moduleManager != null
         && ClientManagers.moduleManager.clientSettings != null
         && !ClientManagers.moduleManager.clientSettings.roundedButtons.getValue()
            ? 0.0F
            : 4.0F;

      boolean options = mc.currentScreen instanceof TabbedMenuScreen
            || mc.currentScreen instanceof net.minecraft.client.gui.GuiScreenAddServer
            || mc.currentScreen instanceof net.minecraft.client.gui.GuiCreateWorld
            || mc.currentScreen instanceof net.minecraft.client.gui.GuiRenameWorld
            || mc.currentScreen instanceof net.minecraft.client.gui.GuiMultiplayer
            || mc.currentScreen instanceof net.minecraft.client.gui.GuiSelectWorld;
      int accent = UiTheme.accentColor();
      int fill;
      int border;
      int text;
      if (options && !this.enabled) {
         fill = 0x48120F1E;
         border = 0x30FFFFFF;
         text = 0xFFBFC2CD;
      } else if (options && this.variant == Variant.PRIMARY) {
         fill = UiTheme.withAlpha(0xFFF5F5FA, Math.round(226.0F + 29.0F * this.hoverAnim));
         border = 0;
         text = 0xFF191822;
      } else if (!this.enabled) {
         fill = UiTheme.withAlpha(0xFFFFFFFF, 6);
         border = UiTheme.withAlpha(0xFFFFFFFF, 18);
         text = UiTheme.textDisabled();
      } else if (this.variant == Variant.PRIMARY) {
         fill = UiTheme.withAlpha(accent, Math.round(24.0F + 22.0F * this.hoverAnim));
         border = UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F), Math.round(165.0F + 60.0F * this.hoverAnim));
         text = 0xFFF8FAFC;
      } else if (this.variant == Variant.DANGER) {
         fill = UiTheme.withAlpha(UiTheme.DANGER_ACCENT, Math.round(12.0F + 16.0F * this.hoverAnim));
         border = UiTheme.withAlpha(UiTheme.DANGER_ACCENT, Math.round(140.0F + 70.0F * this.hoverAnim));
         text = 0xFFFCA5A5;
      } else {
         fill = UiTheme.withAlpha(0xFF2A1B40, Math.round(120.0F + 50.0F * this.hoverAnim));
         border = UiTheme.withAlpha(0xFFFFFFFF, Math.round(55.0F + 30.0F * this.hoverAnim));
         text = UiTheme.textPrimary();
      }
      if (this.pressAnim > 0.01F) {
         fill = UiTheme.scaleAlpha(fill, 1.0F - 0.12F * this.pressAnim);
      }
      GlassRenderer.drawRoundedBox(x, y, w, h, r, fill, border, 1.0F);

      this.mouseDragged(mc, mouseX, mouseY);

      float pressOffsetY = this.enabled ? this.pressAnim * 0.35F : 0.0F;
      int fg = text;
      int iconColor = text;

      float iconSize = Math.min(11.5F, h * 0.48F);

      if (this.iconOnly && this.leftIcon != null && this.leftIcon.isAvailable()) {
         this.leftIcon.drawCentered(x + w * 0.5F, y + h * 0.5F + pressOffsetY, iconSize, fg, false);
         return;
      }

      InterFontUtil font = buttonFont();
      String label = this.displayString == null ? "" : this.displayString;
      if (font == null) {
         drawCenteredString(mc.fontRendererObj, label, this.xPosition + this.width / 2, this.yPosition + (this.height - 8) / 2, fg);
         return;
      }

      boolean hasLeft = this.leftIcon != null && this.leftIcon.isAvailable();
      boolean hasRight = this.rightIcon != null && this.rightIcon.isAvailable();
      boolean hasDot = this.variant == Variant.TOGGLE && this.toggleState != null && !hasRight;
      float rightReserve = hasRight ? iconSize + 8.0F : (hasDot ? 12.0F : 0.0F);
      float padX = Math.max(8.0F, h * 0.35F);
      float iconGap = 5.5F;
      float textW = font.getStringWidthFormatted(label);
      float groupW = textW + (hasLeft ? iconSize + iconGap : 0.0F);
      float availW = Math.max(20.0F, w - padX * 2.0F - rightReserve);

      float scale = groupW > availW ? Math.max(0.75F, availW / groupW) : 1.0F;
      float contentW = groupW * scale;
      float centerAreaW = w - rightReserve;
      float startX = x + (hasRight || hasDot ? Math.max(padX, (centerAreaW - contentW) * 0.5F) : (w - contentW) * 0.5F);
      float centerY = y + h * 0.5F + pressOffsetY;

      if (hasLeft) {
         float drawIconSize = iconSize * scale;
         this.leftIcon.drawCentered(startX + drawIconSize * 0.5F, centerY, drawIconSize, iconColor, false);
         startX += drawIconSize + iconGap * scale;
      }

      float textY = y + (h - font.getFontHeight() * scale) * 0.5F + pressOffsetY;
      if (scale < 0.995F) {
         font.drawStringAtSize(
            InterFontUtil.stripFormatting(label),
            startX,
            textY,
            font.getEffectiveSize() * scale,
            fg,
            true
         );
      } else {
         font.drawStringFormatted(label, (double)startX, (double)textY, fg, !options);
      }

      if (hasRight) {
         float chevSize = Math.min(10.0F, h * 0.42F);
         this.rightIcon.drawCentered(x + w - 9.0F, centerY, chevSize, UiTheme.scaleAlpha(UiTheme.accentSoftGlow(), 0.85F + 0.15F * this.hoverAnim), false);
      } else if (hasDot) {
         int dotColor = this.toggleState.booleanValue() ? 0xFF4ADE80 : 0xFFF87171;
         GlassRenderer.drawCircle(x + w - 9.5F, centerY, 2.5F, dotColor);
      }
   }

   private static void drawBackdropFrost(float x, float y, float width, float height, float radius) {
      if (net.augustus.Augustus.getInstance() == null
         || net.augustus.Augustus.getInstance().getBackgroundShaderManager() == null
         || !net.augustus.Augustus.getInstance().getBackgroundShaderManager().isAnimatedSceneActive()) {
         return;
      }
      MenuBackdrop backdrop = TabbedMenuScreen.backdrop();
      if (backdrop == null || !backdrop.isAvailable() || width < 2.0F || height < 2.0F) {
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
         backdrop.drawFrost(fx, fy, fw, fh, 1.0F);
         return;
      }
      backdrop.drawFrost(fx, fy + r, fw, fh - r * 2.0F, 1.0F);
      for (int i = 0; i < FROST_ARC_STEPS; i++) {
         float outer = r * (float)i / (float)FROST_ARC_STEPS;
         float inner = r * (float)(i + 1) / (float)FROST_ARC_STEPS;
         float d = Math.max(0.0F, Math.min(r, outer));
         float k = r - d;
         float step = r - (float)Math.sqrt((double)Math.max(0.0F, r * r - k * k));
         float rowW = fw - step * 2.0F;
         if (rowW <= 0.0F) {
            continue;
         }
         backdrop.drawFrost(fx + step, fy + outer, rowW, inner - outer, 1.0F);
         backdrop.drawFrost(fx + step, fy + fh - inner, rowW, inner - outer, 1.0F);
      }
   }
}
