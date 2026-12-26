package net.augustus.ui.modern.render;

import net.augustus.ClientManagers;
import net.augustus.modules.render.ClickGui;

/**
 * Palette and material tokens of the Liquid Glass ClickGUI style, taken from the Liquid Visual UI
 * reference: four variants (Dark, Light, Liquid Glass and Tinted Glass) and the glass tints, text,
 * outline, radius and surface opacities each one uses.
 *
 * <p>The existing ClickGui window keeps its full layout, sidebar, logo, tabs and widgets; when the
 * ClickGui module's Style is "Liquid Glass", {@link UiTheme} reads the values below instead of its
 * Modern tokens while the window is being painted (see {@code UiTheme.setLiquidScope}). Every other
 * screen keeps the Modern tokens untouched.</p>
 */
public final class LiquidGlassPalette {
   public static final String DARK = "Dark";
   public static final String LIGHT = "Light";
   public static final String GLASS = "Liquid Glass";
   public static final String TINTED = "Tinted Glass";

   public String name;
   public boolean light;
   public boolean glass;

   /** Radii in content pixels. */
   public float windowRadius;
   public float cardRadius;
   public float controlRadius;
   public float pillRadius;
   public float popupRadius;

   /** Opaque RGB anchors (alpha byte is ignored by the consumers). */
   public int windowRgb;
   public int surfaceRgb;
   public int sidebarRgb;
   public int popupRgb;

   /** ARGB tokens. */
   public int text;
   public int textDim;
   public int textMuted;
   public int textDisabled;
   public int outline;
   public int outlineStrong;
   public int divider;

   /** Window shader tint mix and coverage of every glass level. */
   public float tintMix;
   /** Window tint coverage used when no sampled backdrop is available (blur off/unavailable). */
   public float windowNoBlurCoverage;
   public float sidebarCoverage;
   public float heroCoverage;
   public float cardCoverage;
   public float wellCoverage;
   public float controlCoverage;
   public float raisedCoverage;
   public float deepCoverage;
   public float disabledCoverage;
   public float popupAlpha;

   /** Backdrop scrim gradient (top -> bottom) drawn over the world behind the window. */
   public int backdropTop;
   public int backdropBottom;

   /** Material constants fed to the liquid glass shader in this style. */
   public float fresnelAlpha;
   public float distortStrength;
   public float frostGrain;
   public float sheenStrength;
   public float saturationBoost;
   public float borderWidth;

   private static LiquidGlassPalette cached;
   private static String cachedName;
   private static int cachedAccent = Integer.MIN_VALUE;

   private LiquidGlassPalette() {
   }

   /** Palette for the currently selected Liquid Theme and accent colour (rebuilt when either changes). */
   public static LiquidGlassPalette active() {
      ClickGui cfg = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      String themeName = cfg != null ? cfg.getLiquidThemeName() : GLASS;
      int accent = (UiTheme.accentColor() | 0xFF000000) & 0x00FFFFFF;
      if (cached != null && themeName.equals(cachedName) && accent == cachedAccent) {
         return cached;
      }
      LiquidGlassPalette p = build(themeName, accent);
      cached = p;
      cachedName = themeName;
      cachedAccent = accent;
      return p;
   }

   public static LiquidGlassPalette build(String styleName, int accentRgb) {
      String style = normalize(styleName);
      LiquidGlassPalette p = new LiquidGlassPalette();
      p.name = style;
      int accent = accentRgb | 0xFF000000;

      // Material defaults: slightly stronger refraction / sheen than the Modern tokens so every
      // Liquid variant reads as the reference glass.
      p.fresnelAlpha = 0.085F;
      p.distortStrength = 0.0034F;
      p.frostGrain = 0.010F;
      p.sheenStrength = 0.070F;
      p.saturationBoost = 1.12F;
      p.borderWidth = 1.25F;

      if (DARK.equals(style)) {
         p.light = false;
         p.glass = false;
         p.windowRadius = 18.0F;
         p.cardRadius = 12.0F;
         p.controlRadius = 9.0F;
         p.pillRadius = 9.0F;
         p.popupRadius = 14.0F;

         p.windowRgb = 0x0E1016;
         p.surfaceRgb = 0xFFFFFF;
         p.sidebarRgb = 0x05060A;
         p.popupRgb = 0x181B24;
         p.text = 0xFFF1F3F8;
         p.textDim = 0xFF9AA3B5;
         p.textMuted = 0xFF5D6473;
         p.textDisabled = 0xFF454C59;
         p.outline = 0x1CFFFFFF;
         p.outlineStrong = 0x45FFFFFF;
         p.divider = 0x14FFFFFF;

         p.tintMix = 0.95F;
         p.windowNoBlurCoverage = 0.96F;
         p.sidebarCoverage = 0.34F;
         p.heroCoverage = 0.065F;
         p.cardCoverage = 0.050F;
         p.wellCoverage = 0.120F;
         p.controlCoverage = 0.070F;
         p.raisedCoverage = 0.050F;
         p.deepCoverage = 0.150F;
         p.disabledCoverage = 0.030F;
         p.popupAlpha = 0.95F;
         p.backdropTop = 0x73000000;
         p.backdropBottom = 0xB0000000;
      } else if (LIGHT.equals(style)) {
         p.light = true;
         p.glass = false;
         p.windowRadius = 18.0F;
         p.cardRadius = 12.0F;
         p.controlRadius = 9.0F;
         p.pillRadius = 9.0F;
         p.popupRadius = 14.0F;

         p.windowRgb = 0xF3F5F9;
         p.surfaceRgb = 0x10131A;
         p.sidebarRgb = 0x1B2233;
         p.popupRgb = 0xFFFFFF;
         p.text = 0xFF1A1D25;
         p.textDim = 0xFF596173;
         p.textMuted = 0xFF939AA8;
         p.textDisabled = 0xFFA7AEBB;
         p.outline = 0x1C000000;
         p.outlineStrong = 0x38000000;
         p.divider = 0x16000000;

         p.tintMix = 0.955F;
         p.windowNoBlurCoverage = 0.965F;
         p.sidebarCoverage = 0.059F;
         p.heroCoverage = 0.055F;
         p.cardCoverage = 0.043F;
         p.wellCoverage = 0.085F;
         p.controlCoverage = 0.060F;
         p.raisedCoverage = 0.045F;
         p.deepCoverage = 0.110F;
         p.disabledCoverage = 0.030F;
         p.popupAlpha = 0.965F;
         p.backdropTop = 0x40000000;
         p.backdropBottom = 0x73000000;
      } else if (TINTED.equals(style)) {
         int rim = brighten(accent, 0.55F);
         p.light = false;
         p.glass = true;
         p.windowRadius = 28.0F;
         p.cardRadius = 15.0F;
         p.controlRadius = 11.0F;
         p.pillRadius = 11.0F;
         p.popupRadius = 16.0F;

         p.windowRgb = lerpRgb(0x0C0F16, accent, 0.42F);
         p.surfaceRgb = brighten(accent, 0.65F);
         p.sidebarRgb = brighten(accent, 0.50F);
         p.popupRgb = lerpRgb(0x161920, accent, 0.22F);
         p.text = 0xFFFFFFFF;
         p.textDim = lerp(0xFFE1E6EF, rim, 0.20F) | 0xFF000000;
         p.textMuted = lerp(0xFFAAB2C2, rim, 0.30F) | 0xFF000000;
         p.textDisabled = lerp(0xFF8A93A6, p.windowRgb, 0.25F) | 0xFF000000;
         p.outline = (Math.round(0.30F * 255.0F) << 24) | (rim & 0x00FFFFFF);
         p.outlineStrong = (Math.round(0.58F * 255.0F) << 24) | (rim & 0x00FFFFFF);
         p.divider = (Math.round(0.22F * 255.0F) << 24) | (rim & 0x00FFFFFF);

         p.tintMix = 0.54F;
         p.windowNoBlurCoverage = 0.60F;
         p.sidebarCoverage = 0.070F;
         p.heroCoverage = 0.095F;
         p.cardCoverage = 0.080F;
         p.wellCoverage = 0.140F;
         p.controlCoverage = 0.080F;
         p.raisedCoverage = 0.060F;
         p.deepCoverage = 0.170F;
         p.disabledCoverage = 0.040F;
         p.popupAlpha = 0.92F;
         p.backdropTop = 0x1F000000;
         p.backdropBottom = 0x5C000000;
      } else {
         p.light = false;
         p.glass = true;
         p.windowRadius = 28.0F;
         p.cardRadius = 15.0F;
         p.controlRadius = 11.0F;
         p.pillRadius = 11.0F;
         p.popupRadius = 16.0F;

         p.windowRgb = 0x0C0F16;
         p.surfaceRgb = 0xFFFFFF;
         p.sidebarRgb = 0xFFFFFF;
         p.popupRgb = 0x1A1E28;
         p.text = 0xFFFFFFFF;
         p.textDim = 0xFFE1E6EF;
         p.textMuted = 0xFFB0B8C6;
         p.textDisabled = 0x99B0B8C6;
         p.outline = 0x33FFFFFF;
         p.outlineStrong = 0x6BFFFFFF;
         p.divider = 0x26FFFFFF;

         p.tintMix = 0.44F;
         p.windowNoBlurCoverage = 0.56F;
         p.sidebarCoverage = 0.051F;
         p.heroCoverage = 0.085F;
         p.cardCoverage = 0.070F;
         p.wellCoverage = 0.130F;
         p.controlCoverage = 0.075F;
         p.raisedCoverage = 0.055F;
         p.deepCoverage = 0.160F;
         p.disabledCoverage = 0.035F;
         p.popupAlpha = 0.90F;
         p.backdropTop = 0x14000000;
         p.backdropBottom = 0x47000000;
      }
      return p;
   }

   public static String normalize(String styleName) {
      if (LIGHT.equalsIgnoreCase(styleName)) {
         return LIGHT;
      }
      if (TINTED.equalsIgnoreCase(styleName)) {
         return TINTED;
      }
      if (DARK.equalsIgnoreCase(styleName)) {
         return DARK;
      }
      return GLASS;
   }

   /** Base fill colour of a UiTheme glass level under this palette (hover/active added by UiTheme). */
   public int levelRgb(int level) {
      switch (level) {
         case UiTheme.LEVEL_WINDOW:
         case UiTheme.LEVEL_POPUP:
            return 0xFF000000 | this.windowRgb;
         case UiTheme.LEVEL_SIDEBAR:
            return 0xFF000000 | this.sidebarRgb;
         default:
            return 0xFF000000 | this.surfaceRgb;
      }
   }

   /** Fill coverage of a UiTheme glass level under this palette. */
   public float levelCoverage(int level) {
      switch (level) {
         case UiTheme.LEVEL_WINDOW:
            return 1.0F;
         case UiTheme.LEVEL_SIDEBAR:
            return this.sidebarCoverage;
         case UiTheme.LEVEL_HERO:
            return this.heroCoverage;
         case UiTheme.LEVEL_CARD:
            return this.cardCoverage;
         case UiTheme.LEVEL_WELL:
            return this.wellCoverage;
         case UiTheme.LEVEL_CONTROL:
            return this.controlCoverage;
         case UiTheme.LEVEL_CONTROL_RAISED:
            return this.raisedCoverage;
         case UiTheme.LEVEL_WELL_DEEP:
            return this.deepCoverage;
         case UiTheme.LEVEL_DISABLED:
            return this.disabledCoverage;
         case UiTheme.LEVEL_POPUP:
            return 1.0F;
         default:
            return this.cardCoverage;
      }
   }

   /** Opaque RGB (alpha byte 0) of a colour. */
   private static int rgb(int argb) {
      return argb & 0x00FFFFFF;
   }

   private static int lerpRgb(int rgbA, int rgbB, float t) {
      int a = rgb(rgbA);
      int b = rgb(rgbB);
      return lerp(0xFF000000 | a, 0xFF000000 | b, t) & 0x00FFFFFF;
   }

   private static int lerp(int from, int to, float t) {
      float k = Math.max(0.0F, Math.min(1.0F, t));
      int a = (int)((float)(from >>> 24) + (float)((to >>> 24) - (from >>> 24)) * k + 0.5F);
      int r = (int)((float)((from >> 16) & 255) + (float)(((to >> 16) & 255) - ((from >> 16) & 255)) * k + 0.5F);
      int g = (int)((float)((from >> 8) & 255) + (float)(((to >> 8) & 255) - ((from >> 8) & 255)) * k + 0.5F);
      int b = (int)((float)(from & 255) + (float)((to & 255) - (from & 255)) * k + 0.5F);
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static int brighten(int color, float amount) {
      return lerp(color, color | 0x00FFFFFF, amount) | 0xFF000000;
   }
}
