package net.augustus.ui.spotlight;

import net.augustus.modules.render.ClickGui;
import net.augustus.settings.DoubleValue;

/**
 * The command palette's own knobs, read from the ClickGUI's "Visuals" settings.
 *
 * <p>WHY the values live on the ClickGui module and not in a file of their own: the ClickGUI is this client's only
 * settings surface - it already owns the blur, the glass, the corner radius and the outline - and the palette is
 * one more visual of the same family. A second, invisible settings store would mean the player could tune every
 * visual of the client except this one.</p>
 *
 * <p>WHY every read resolves the module instead of caching a field: the palette draws on the render thread while
 * the player can be dragging the slider in the ClickGUI, and the module instance is rebuilt on a config reload.
 * Resolving per frame makes a change take effect on the next frame with nothing to invalidate, and every failure
 * path degrades to the authored default instead of throwing inside a render pass.</p>
 *
 * <p>WHY these knobs and no more: they are the ones a player can see. How big the sheet is, where it sits, how
 * much of the world shows through it, how hard the world behind it is blurred, how strong the cursor light is,
 * how round its corners are and how hard the whole object glows. The colours, the type scale and the row anatomy
 * are not theme tokens of their own: the palette resolves them from {@link net.augustus.ui.modern.render.UiTheme}
 * so it follows the theme in use, and only their relative weights stay authored in
 * {@link SpotlightScreen}. All of these live in the "Visuals" group of the ClickGUI, under the "Command Palette"
 * divider, which is where the rest of this client's look is configured.</p>
 */
public final class PaletteSettings {
   /**
    * Fallbacks for every palette knob, in the units of the setting that owns it.
    *
    * <p>WHY these are the owner's tuning and not the reference drawing's numbers: a fresh config, a half-written
    * file or a setting this build cannot find all have to draw the palette the owner was looking at when they
    * asked for that look to become the preset - not the one this class was first written against. The reference
    * drawing still decides the proportions (see the metrics in {@link SpotlightScreen}); what changed here is the
    * size, the placement and the four material weights, all of which now open on the tuned values.</p>
    */
   /** Size of the whole palette: 1.0 is the size the sheet was drawn at, 0.55 is the shipped compact size. */
   public static final double DEFAULT_SCALE = 0.55D;
   public static final double MIN_SCALE = 0.45D;
   public static final double MAX_SCALE = 1.10D;
   /** Vertical placement: 0 hugs the top of the screen, 0.5 centres the palette, 1 hugs the bottom. */
   public static final double DEFAULT_ANCHOR = 0.0D;
   /**
    * Tint opacity of the sheet, in percent.
    *
    * <p>WHY 60 and not near the opaque end: this number is not the panel's final opacity - it is the last of the
    * stacked translucent layers (scrim, frost, sheet, wash) - so it has to leave the frost underneath something
    * to do. Mapped as it is ({@code SpotlightScreen}'s stops), 60 lands the composite near half opacity: white
    * text keeps its contrast over the scrim, and the blurred world still reads as material through the sheet.
    * Higher stops turn the sheet into a violet slab with a blur running under it that nobody can see.</p>
    */
   public static final double DEFAULT_GLASS = 60.0D;
   /** Backdrop blur radius, in the same units as the ClickGUI's Blur Intensity (0 disables the frost). */
   public static final double DEFAULT_BLUR = 12.0D;
   /**
    * Cursor spotlight strength, in percent.
    *
    * <p>WHY 20 and not full: the spotlight is a light that follows the pointer across the sheet, and at full
    * strength it stops being a highlight and becomes the object's lighting - every row it passes washes out.
    * 20% is enough to feel the sheet answer the mouse without competing with the ring the hovered row already
    * has.</p>
    */
   public static final double DEFAULT_SPOTLIGHT = 20.0D;
   /** Sheet corner radius, in the palette's own reference pixels; 28 is the top of the range, the shipped pill. */
   public static final double DEFAULT_RADIUS = 28.0D;
   /**
    * Strength of every glow the palette carries, in percent.
    *
    * <p>WHY 50 and not 100: 100 was the palette as it was first authored - the bloom outside the silhouette, the
    * wash inside it, the halo of the marked row and the light on the pills all at full weight - and measured
    * against the shipped compact sheet it read as a lamp rather than as glass. Half of it keeps the bloom as a
    * suggestion, which is what the owner settled on. The slider still runs from 0 (a flat sheet) to 200 (twice
    * the authored lights) for anyone who wants either end.</p>
    */
   public static final double DEFAULT_GLOW = 50.0D;
   public static final double MIN_GLOW = 0.0D;
   public static final double MAX_GLOW = 200.0D;
   /**
    * Strength of every outline the palette draws, in percent.
    *
    * <p>WHY this exists next to the ClickGUI's own Outline switch: that switch is a whole-client decision, so a
    * player who wants a palette without a single rim had to flatten every other surface of the client to get it.
    * This knob is scoped to the palette, and at 0 the sheet, its field, its pills, its chips, its buttons, the
    * marker on the marked row and the rules between rows all lose their edge - the palette is then nothing but
    * its glass. 100 is the authored crystal edge, which is what a config written before the knob existed gets.</p>
    */
   public static final double DEFAULT_OUTLINE = 100.0D;
   public static final double MIN_OUTLINE = 0.0D;
   public static final double MAX_OUTLINE = 100.0D;

   private PaletteSettings() {
   }

   private static ClickGui module() {
      try {
         if (net.augustus.ClientManagers.moduleManager == null) {
            return null;
         }
         // The manager keeps a typed reference to this one module (every visual of the palette is a ClickGui
         // setting), so the palette does not have to search the module list by name and cast its result.
         return net.augustus.ClientManagers.moduleManager.clickGui;
      } catch (Throwable ignored) {
         // A palette without its settings is the reference's palette, which is the right way to fail.
         return null;
      }
   }

   private static double value(String key, double fallback) {
      try {
         ClickGui clickGui = module();
         DoubleValue setting = clickGui == null ? null : clickGui.paletteNumber(key);
         if (setting == null) {
            return fallback;
         }
         double value = setting.getValue();
         return Double.isNaN(value) ? fallback : value;
      } catch (Throwable ignored) {
         return fallback;
      }
   }

   /** Size of the whole palette as a factor over the reference drawing. */
   public static double scale() {
      return Math.max(MIN_SCALE, Math.min(MAX_SCALE, value("PaletteScale", DEFAULT_SCALE)));
   }

   /** Where the palette sits vertically: 0 top, 0.5 centred, 1 bottom. */
   public static double anchor() {
      return Math.max(0.0D, Math.min(1.0D, value("PaletteAnchor", DEFAULT_ANCHOR)));
   }

   /** Tint opacity of the sheet in 0..1; the palette multiplies its body alphas by this. */
   public static float glass() {
      return (float) Math.max(0.0D, Math.min(1.0D, value("PaletteGlass", DEFAULT_GLASS) / 100.0D));
   }

   /** Backdrop blur radius in the ClickGUI's blur units; 0 turns the frost off. */
   public static float blur() {
      return (float) Math.max(0.0D, Math.min(40.0D, value("PaletteBlur", DEFAULT_BLUR)));
   }

   /** Cursor spotlight strength in 0..1. */
   public static float spotlight() {
      return (float) Math.max(0.0D, Math.min(1.0D, value("PaletteSpotlight", DEFAULT_SPOTLIGHT) / 100.0D));
   }

   /** Sheet corner radius, in reference pixels. */
   public static float radius() {
      return (float) Math.max(0.0D, Math.min(28.0D, value("PaletteRadius", DEFAULT_RADIUS)));
   }

   /**
    * Strength of the palette's glow as a 0..2 factor over the authored lights; 1.0 is the palette as shipped.
    *
    * <p>WHY it is returned as a factor and not as an alpha: the palette multiplies the bloom, the interior wash,
    * the marked row's halo and the button glows by it, and each of those already carries its own alpha, its own
    * glow colour and its own radius. A factor keeps every one of them in proportion - the whole object gets
    * brighter or dimmer - where an alpha would only re-light the surface it was applied to.</p>
    */
   public static float glow() {
      double value = value("PaletteGlow", DEFAULT_GLOW);
      return (float) Math.max(MIN_GLOW, Math.min(MAX_GLOW, value)) / 100.0F;
   }

   /**
    * Strength of every outline the palette draws, as a 0..1 factor; 1.0 is the palette as shipped.
    *
    * <p>WHY it is a factor over the alphas rather than a thickness: a rim that keeps its 1 px weight but loses
    * its brightness stops being a line the moment it is faint enough, where a thinner rim at full brightness is
    * still a rim - and the palette's rims are already hairlines at every scale but the largest.</p>
    */
   public static float outline() {
      double value = value("PaletteOutline", DEFAULT_OUTLINE);
      return (float) Math.max(MIN_OUTLINE, Math.min(MAX_OUTLINE, value)) / 100.0F;
   }
}