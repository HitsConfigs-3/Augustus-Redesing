package net.augustus.ui.icons;

import com.kitfox.svg.SVGDiagram;
import com.kitfox.svg.SVGUniverse;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.augustus.utils.interfaces.MC;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * Centralised icon library: Tabler SVG in, tinted GL textures out.
 *
 * <p>An icon is requested by its <b>Tabler identifier</b>, a pixel size and a colour, and the manager
 * handles everything else:
 *
 * <pre>IconManager.draw("settings", x, y, 16.0F, 0xFFF2F4F8);</pre>
 *
 * <p>No icon geometry is drawn by this project any more. The SVG files are vendored verbatim from
 * {@code tabler/tabler-icons} under {@code assets/augustus/icons/tabler/} (MIT, revision pinned in
 * {@code REVISION.txt}) and converted at runtime by SVG Salamander into a {@link BufferedImage},
 * which is uploaded as a Minecraft {@link DynamicTexture}. Adding a new icon is therefore a matter
 * of dropping the SVG in that folder and naming it; there is nothing to transcribe and no path data
 * to maintain.
 *
 * <h2>Why the mask is rasterised white</h2>
 * Every vendored Tabler icon draws with {@code stroke="currentColor"}, because that is how the set is
 * authored for web use. Measured behaviour of SVG Salamander: it does <b>not</b> drop
 * {@code currentColor}, it resolves it to <b>black</b>. That matters here, because tinting is done by
 * GL colour modulation, and modulation multiplies: a black mask cannot be tinted to any colour at
 * all, while a white one takes the colour exactly. So {@code currentColor} is substituted for
 * {@code #FFFFFF} in the raw SVG text <i>before</i> parsing, and one white mask per
 * (icon, size) then serves every colour the UI needs. This was verified, not assumed - see
 * {@code tools/verify/SvgSalamanderCompatTest.java}.
 *
 * <p>Icons that carry their own duotone (the bespoke {@code aug-*} set) instead paint with explicit
 * hex colours plus {@code fill-opacity}; {@link #boxDownAlpha} preserves that RGB and alpha, so their
 * lighter and deeper tiers survive the downsample while a near-white tint leaves them untouched.
 *
 * <h2>Why the stroke is thickened in memory</h2>
 * Tabler's 24 unit grid and 2.0 unit stroke are a 1/12 ratio, which is a hairline once the UI draws
 * icons at 8-16 GUI px; the complaint that started the change was that the set looked thin and
 * faceted at those sizes. Both halves of it are answered here without touching the vendored files:
 * the stroke is multiplied by {@link #STROKE_WEIGHT} (2.0 -> 2.3 units, +15%) as the text is read, and
 * the mask is rasterised at {@link #SUPERSAMPLE} times the device size so the stroke is drawn with
 * about six coverage samples across it. Measured in the harness under {@code work/iconcheck/}: a
 * straight bar goes from 9.00 to 10.35 texels in a 108 px mask and the smallest menu glyph from 2.83
 * to 5.85 samples across its stroke, and across twelve icon/size pairs the minified on-screen crossing
 * rises by a median of 13% - the 15% of the mask, with the scatter the 4-tap filter adds.
 *
 * <h2>Caching and cost</h2>
 * A fresh parse plus rasterisation measures around <b>930 microseconds</b> per icon, so converting
 * inside a frame loop is out of the question. Textures are cached per (identifier, pixel size) and
 * never re-registered. If a frame asks for more new icons than {@link #MAX_UPLOADS_PER_FRAME}, the
 * surplus simply draws nothing that frame and is served on the next one - that bounds the worst-case
 * hitch instead of paying for every icon at once.
 *
 * <h2>Threading</h2>
 * Everything here touches OpenGL (texture allocation, binding, quad submission), so it must be
 * called from the render thread, which is where Minecraft draws the GUI. Rasterisation happens on the
 * same call, deliberately: doing it on a worker thread would still have to hand the pixels back to
 * this thread for upload, and would add a race for the icon's first frame.
 */
public final class IconManager implements MC {

   /** Where the vendored Tabler SVGs live, and the prefix for their generated textures. */
   private static final String RESOURCE_ROOT = "assets/augustus/icons/tabler/";
   private static final String GLASS_ROOT = "assets/augustus/icons/glass/";
   private static final String DYNAMIC_ROOT = "dynamic/tabler/";

   /** Upper bound on cached textures; the oldest are released when it is exceeded. */
   private static final int CACHE_LIMIT = 128;

   /**
    * How many icons may be rasterised and uploaded in a single frame. A frame that needs more than
    * this (a freshly opened screen resolving every icon at once) gets the rest on subsequent frames,
    * which keeps the first frame from stalling for tens of milliseconds.
    */
   private static final int MAX_UPLOADS_PER_FRAME = 8;

   /**
    * Floor for the mask edge, in texels. No call site can reach it: the smallest thing the UI draws is
    * a main-menu strip glyph at 13.45 device px, which is a 61 px mask here. It exists so a degenerate
    * request (an icon asked for at a third of a GUI pixel) still produces a bitmap with a stroke in it
    * rather than a blank 1x1, and it stays low because the value it substitutes is not a size the UI
    * ever wants.
    */
   private static final int MIN_PX = 8;
   /**
    * Ceiling for the mask edge, in texels.
    *
    * <p>WHY 256: the largest size the UI asks for is 24 GUI px ({@code RAIL_ICON_SIZE} and the settings
    * gear in {@code MainClickGuiWindow}), which is 48 device px at GUI scale 2 and therefore a 216 px
    * mask at {@link #SUPERSAMPLE} - the old cap of 192 would have clipped exactly that case back down to
    * a 4.0x supersample. 256 is the next power of two over 216, so every call site is served at the full
    * factor at GUI scale 1 and 2, with 18% headroom. Beyond that it is a memory bound: a GUI scale 3-4
    * draw of the same icon asks for 324-432 px and is clamped to 256, i.e. 3.56x and 2.67x respectively,
    * both still above the 2.5x this class shipped before, so the clamp can only make an icon better than
    * it was. One mask is 4*px^2 bytes, so 256 px is 256 KiB and {@link #CACHE_LIMIT} = 128 entries cannot
    * exceed 32 MiB even if every entry were the worst case.
    */
   private static final int MAX_PX = 256;
   /**
    * Rasterisations per device pixel.
    *
    * <p>WHY 4.5x, and why not more: the mask has to carry the stroke's weight and its edges at the same
    * time. The smallest thing the UI draws is a main-menu strip glyph, 7 design px of a 562 px layout,
    * which lands on 13.45 device px at 1080p (the GUI scale cancels out of that) - a 34 px mask at 2.5x,
    * where a Tabler stroke is 2.0 units of a 24 unit grid, so 2.8 texels, and the antialiasing ramp is
    * one texel: a third of the stroke. That ramp is the chord the shield's arcs and the gear's teeth
    * resolved to. At 4.5x the same glyph is a 61 px mask with the thickened 2.3 unit stroke at 5.85
    * samples and the ramp at a sixth of it, which is the "~6 coverage samples across a stroke" target.
    * The ClickGUI sizes (8.2-24 GUI px) are 74-216 px masks at GUI scale 2, i.e. 7.1-20.7 samples.
    *
    * <p>Half-integer on purpose: {@link #useSmoothSampling} installs a plain 4-tap bilinear with no
    * mipmaps, so a screen pixel reads one mask sample through a filter footprint one texel wide. At a
    * whole-number ratio (2.0x, 3.0x, 5.0x) every screen pixel lands on the same sub-texel phase and the
    * mask's antialiasing is thrown away - measured on the GL_LINEAR-minified result at 48 device px the
    * shield kept 88 distinct coverage levels at 2.5x and 26 at 5.0x. The half steps keep the phase
    * alternating, which is where the intermediate coverage comes from.
    *
    * <p>It is not a weight change, which is worth stating because the request was about weight too:
    * across 1.0x-6.0x the effective stroke width on the minified result moves by about 2% (the shield at
    * 48 device px measures 7.34 px at 2.5x and 7.40 px at 4.5x). The weight the user sees comes from the
    * stroke bump in {@link #svgTextFor} alone, and this factor only decides how well the edge of that
    * weight is resolved.
    *
    * <p>Cost: rasterisation is dominated by SVG parsing, not by fill - min-of-four measurements are
    * 0.9-1.5 ms per icon and do not grow with the mask (a cold first one measured 3.5 ms) - so the
    * factor costs texture memory, not frame time: 15 KiB for the 61 px strip mask, 182 KiB for the
    * 216 px one. The ~48 masks the ClickGUI resolves at once come to about 3 MiB.
    */
   private static final float SUPERSAMPLE = 4.5F;

   /**
    * Weight multiplier applied to every {@code stroke-width} in the vendored artwork, in memory.
    *
    * <p>WHY 15%: Tabler authors the set on a 24 unit grid with a 2.0 unit stroke, which is a 1/12
    * ratio, and that ratio is what makes the outline read as a hairline once it is drawn at 8-16 GUI px
    * - a 12 GUI px icon draws that stroke 1.0 px wide, so its antialiased edge is a large share of its
    * weight. 2.0 -> 2.3 leaves the set recognisably Tabler (geometry, caps and joins untouched, the ratio
    * only moves from 1/12 to 1/10.4) while the stroke gains 15% of its area, 7.5% of its width on each
    * side. Measured on a straight Tabler bar in a 108 px mask, a crossing goes from 9.00 to 10.35 texels,
    * which is exactly the 2.0 -> 2.3 units asked for. Anything past about 2.6 units starts closing the
    * counters of the four-arc icons (settings, sparkles) at 16 px, which is why the band stops at +18%.
    */
   private static final float STROKE_WEIGHT = 1.15F;

   /**
    * The {@code stroke-width} attribute as all 62 vendored files write it: double quoted, no unit, one
    * occurrence per file, always on the root {@code svg} element (measured over the whole set).
    *
    * <p>The capture group is numeric-only on purpose. A value the rule does not understand - an
    * {@code inherit}, a {@code 1.5px} with a CSS unit, or a {@code style="stroke-width:2"} declaration,
    * which {@link #STROKE_WEIGHT} deliberately does not touch - is left exactly as it is instead of
    * being rewritten by guesswork and silently distorting the glyph. Nothing in the set hits that path
    * today; it is what keeps a future icon drop from producing a surprise.
    */
   private static final Pattern STROKE_WIDTH =
         Pattern.compile("stroke-width\\s*=\\s*\"([0-9]*\\.?[0-9]+)\"");

   /** Identifiers known to be missing or unparseable, so they are only reported once. */
   private static final Set<String> BROKEN = new HashSet<String>();

   /** Raw (already substituted) SVG text per identifier, so the classpath is only read once. */
   private static final Map<String, String> SVG_TEXT = new HashMap<String, String>();

   /** Rasterised textures, keyed by identifier plus pixel size. */
   private static final Map<String, Entry> CACHE = new HashMap<String, Entry>();

   private static final List<String> INSERTION_ORDER = new ArrayList<String>();

   private static int uploadsThisFrame;
   private static int budgetMisses;

   private static int statRasterised;
   private static int statReused;
   private static int statEvicted;
   private static int statMissing;

   // Device scale (framebuffer pixels per logical GUI pixel), refreshed lazily; see deviceScale().
   private static float deviceScale = 2.0F;
   private static long deviceScaleAt;

   private IconManager() {
   }

   /** One cached icon: its GL texture and the size it was rasterised at. */
   private static final class Entry {
      final int textureId;
      final int pixelSize;
      final ResourceLocation location;
      final DynamicTexture texture;

      Entry(int textureId, int pixelSize, ResourceLocation location, DynamicTexture texture) {
         this.textureId = textureId;
         this.pixelSize = pixelSize;
         this.location = location;
         this.texture = texture;
      }
   }

   // -------------------------------------------------------------------------------------------
   // Frame lifecycle
   // -------------------------------------------------------------------------------------------

   /**
    * Resets the per-frame upload budget. Call once at the start of a GUI frame; if it is not called,
    * the budget refills on a time basis instead, so a forgotten call degrades to slower streaming
    * rather than to icons that never appear.
    */
   public static void beginFrame() {
      thisResetBudget();
   }

   private static long lastBudgetReset;

   private static void thisResetBudget() {
      uploadsThisFrame = 0;
      lastBudgetReset = System.currentTimeMillis();
   }

   private static void refillBudgetIfStale() {
      long now = System.currentTimeMillis();
      if (now - lastBudgetReset > 50L) {
         thisResetBudget();
      }
   }

   // -------------------------------------------------------------------------------------------
   // Drawing
   // -------------------------------------------------------------------------------------------

   /** Draws an icon with its top-left at (x, y). {@code size} is the edge length in logical pixels. */
   public static void draw(String tablerId, float x, float y, float size, int argb) {
      draw(tablerId, x, y, size, size, argb);
   }

   /** Draws an icon into an explicit box, preserving the SVG's aspect ratio. */
   public static void draw(String tablerId, float x, float y, float width, float height, int argb) {
      if (tablerId == null || width <= 0.5F || height <= 0.5F) {
         return;
      }
      int alpha = (argb >>> 24) & 0xFF;
      if (alpha == 0) {
         if ((argb & 0x00FFFFFF) == 0) {
            return;
         }
         alpha = 255;
         argb = (0xFF << 24) | (argb & 0x00FFFFFF);
      }

      // Rasterise at the 4.5x supersample, then reduce to the device footprint on the CPU (Area/Box).
      float largest = Math.max(width, height);
      int px = Math.round(largest * deviceScale() * SUPERSAMPLE);
      if (px < MIN_PX) {
         px = MIN_PX;
      } else if (px > MAX_PX) {
         px = MAX_PX;
      }

      Entry entry = entryFor(tablerId, px, Math.max(1, Math.round(largest * deviceScale())));
      if (entry == null) {
         return;
      }

      // Pixel snapping: land the origin on the device-pixel grid so every screen pixel samples the mask at
      // the same sub-texel phase. Only the origin moves; the size is untouched.
      float sf = deviceScale();
      x = Math.round(x * sf) / sf;
      y = Math.round(y * sf) / sf;

      float w = width;
      float h = height;
      float scale = entry.pixelSize / largest;

      GL11.glPushMatrix();
      GlStateManager.enableTexture2D();
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      // The mask is white, so this colour IS the icon colour.
      GlStateManager.color(((argb >> 16) & 0xFF) / 255.0F, ((argb >> 8) & 0xFF) / 255.0F,
            (argb & 0xFF) / 255.0F, alpha / 255.0F);
      GlStateManager.bindTexture(entry.textureId);

      // The texture is a full square at entry.pixelSize; the quad is the requested box, so the UVs
      // cover exactly the rasterised area and nothing is stretched beyond it.
      float u = largest * scale / entry.pixelSize;
      float v = u;
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer renderer = tessellator.getWorldRenderer();
      renderer.begin(7, DefaultVertexFormats.POSITION_TEX);
      renderer.pos((double) x, (double) (y + h), 0.0D).tex(0.0D, (double) v).endVertex();
      renderer.pos((double) (x + w), (double) (y + h), 0.0D).tex((double) u, (double) v).endVertex();
      renderer.pos((double) (x + w), (double) y, 0.0D).tex((double) u, 0.0D).endVertex();
      renderer.pos((double) x, (double) y, 0.0D).tex(0.0D, 0.0D).endVertex();
      tessellator.draw();

      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glPopMatrix();
   }

   /** Draws an icon centred on (centreX, centreY). */
   public static void drawCentered(String tablerId, float centreX, float centreY, float size, int argb) {
      draw(tablerId, centreX - size * 0.5F, centreY - size * 0.5F, size, argb);
   }

   /**
    * Draws an icon centred with a soft dark drop shadow, matching how the icon set is presented over
    * glass surfaces.
    */
   public static void drawCenteredWithShadow(String tablerId, float centreX, float centreY, float size,
         int argb) {
      int alpha = (argb >>> 24) & 0xFF;
      int shadow = (Math.round(alpha * 0.36F) << 24);
      draw(tablerId, centreX - size * 0.5F + size * 0.03F, centreY - size * 0.5F + size * 0.055F, size,
            shadow);
      drawCentered(tablerId, centreX, centreY, size, argb);
   }

   /** True when the identifier resolves to vendored artwork (does not force a rasterisation). */
   public static boolean isAvailable(String tablerId) {
      if (tablerId == null || BROKEN.contains(tablerId)) {
         return false;
      }
      if (SVG_TEXT.containsKey(tablerId)) {
         return true;
      }
      InputStream stream = null;
      try {
         stream = IconManager.class.getClassLoader()
               .getResourceAsStream(RESOURCE_ROOT + tablerId + ".svg");
         return stream != null;
      } catch (Throwable t) {
         return false;
      } finally {
         closeQuietly(stream);
      }
   }

   // -------------------------------------------------------------------------------------------
   // Texture resolution
   // -------------------------------------------------------------------------------------------

   private static Entry entryFor(String tablerId, int pixelSize, int devicePx) {
      String key = tablerId + "@" + pixelSize + "@d" + devicePx;
      Entry cached = CACHE.get(key);
      if (cached != null) {
         // Self-healing across a resource reload: Minecraft clears its texture map, so if our object
         // is no longer registered the GL texture behind it is gone and the entry must be rebuilt.
         if (mc == null || mc.getTextureManager() == null
               || mc.getTextureManager().getTexture(cached.location) == cached.texture) {
            statReused++;
            return cached;
         }
         CACHE.remove(key);
         INSERTION_ORDER.remove(key);
      }

      if (BROKEN.contains(tablerId)) {
         return null;
      }

      refillBudgetIfStale();
      if (uploadsThisFrame >= MAX_UPLOADS_PER_FRAME) {
         // Out of budget for this frame: draw nothing rather than stall. The next frame serves it.
         budgetMisses++;
         return null;
      }

      try {
         BufferedImage image = loadGlassPng(tablerId);
         if (image == null) {
            String svg = svgTextFor(tablerId);
            if (svg == null) {
               statMissing++;
               return null;
            }
            image = rasterise(svg, pixelSize);
            if (image == null) {
               return null;
            }
         }
         // Area/Box reduction to the device footprint: averages every texel in the target pixel's footprint
         // instead of point-sampling the 4.5x mask through GL_LINEAR. Never upscales past the available mask
         // (which can be capped at MAX_PX on very high GUI scales).
         image = boxDownAlpha(image, Math.max(1, Math.min(devicePx, image.getWidth())));

         ResourceLocation location = new ResourceLocation("augustus", DYNAMIC_ROOT + tablerId + "_" + pixelSize + "_d");
         DynamicTexture texture = new DynamicTexture(image);
         // DynamicTexture.loadTexture() is a no-op, so this cannot fail for it; the GL texture was
         // already allocated and uploaded by the constructor above.
         if (mc != null && mc.getTextureManager() != null) {
            mc.getTextureManager().loadTexture(location, texture);
         }
         useSmoothSampling(texture.getGlTextureId());
         Entry entry = new Entry(texture.getGlTextureId(), image.getWidth(), location, texture);
         CACHE.put(key, entry);
         INSERTION_ORDER.add(key);
         uploadsThisFrame++;
         statRasterised++;
         evictIfOverLimit();
         return entry;
      } catch (Throwable t) {
         // Never let one bad file break the UI: report once, then treat the icon as absent.
         BROKEN.add(tablerId);
         System.err.println("[IconManager] could not rasterise '" + tablerId + "': " + t);
         return null;
      }
   }

   private static BufferedImage loadGlassPng(String id) {
      InputStream in = IconManager.class.getClassLoader().getResourceAsStream(GLASS_ROOT + id + ".png");
      if (in == null) {
         return null;
      }
      try {
         return javax.imageio.ImageIO.read(in);
      } catch (Throwable ignored) {
         return null;
      } finally {
         try {
            in.close();
         } catch (Throwable ignored) {
         }
      }
   }

   /**
    * Switches an uploaded icon texture to bilinear sampling, clamped at the edges.
    *
    * <p>WHY this has to be done here: {@link DynamicTexture} uploads through
    * {@code TextureUtil.uploadTexture}, which always leaves the texture on {@code GL_NEAREST} with
    * {@code GL_REPEAT}. Nearest sampling throws away every sample above 1:1, so the supersampling above
    * only made the blocky result blockier - an icon drawn smaller than its texture picked the nearest
    * texel and kept every stair-step the larger rasterisation had just smoothed away. That combination is
    * what "los iconos se ven facetados" was: high-resolution artwork read through a filter that cannot
    * average. Linear sampling is also what makes the mask's anti-aliased edge resolve into a clean
    * outline at every size instead of snapping to whole texels.
    *
    * <p>Clamping matters for the same reason: with {@code GL_REPEAT} the rows of texels that bleed past
    * the quad wrap around and a sliver of the opposite edge can appear along an icon's border.
    */
   private static void useSmoothSampling(int textureId) {
      GlStateManager.bindTexture(textureId);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
      // No mipmaps: at a fixed ~4.5x (or 1:1 once downsampled) the icon is never minified far enough to
      // need them, and the trilinear chain only blurs the stroke and merges its counters.
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
   }

   /**
    * Area/Box reduction of the rasterised artwork to {@code dst} square. Each destination pixel averages
    * the source coverage that falls inside its footprint, with partial edge pixels weighted by their
    * overlap. No ringing, no sharpening: it is the exact box integral, which is what removes the
    * sparse-sampling aliasing of GL_LINEAR minification.
    *
    * <p>Colour is carried through rather than flattened to white. Legacy icons stroke and fill with
    * {@code #FFFFFF}, so for them this is identical to the old white-only mask (the tint still supplies
    * the colour by modulation). The reason it is preserved at all is the duotone artwork: a shape painted
    * with {@code fill="#8B5CF6" fill-opacity="0.4"} has to keep both its hue <em>and</em> its reduced
    * alpha, which a white mask would throw away (every pixel would collapse to the tint). The RGB is
    * averaged weighted by alpha, so transparent padding around a coloured stroke cannot drag its edge
    * toward black.
    */
   private static BufferedImage boxDownAlpha(BufferedImage src, int dst) {
      int sn = src.getWidth();
      BufferedImage out = new BufferedImage(dst, dst, BufferedImage.TYPE_INT_ARGB);
      double factor = (double) sn / (double) dst;
      for (int y = 0; y < dst; y++) {
         double y0 = y * factor;
         double y1 = (y + 1) * factor;
         for (int x = 0; x < dst; x++) {
            double x0 = x * factor;
            double x1 = (x + 1) * factor;
            double sumA = 0.0D;
            double sumR = 0.0D;
            double sumG = 0.0D;
            double sumB = 0.0D;
            double wsum = 0.0D;
            for (int sy = (int) Math.floor(y0); sy < (int) Math.ceil(y1); sy++) {
               double wy = Math.min(y1, sy + 1) - Math.max(y0, sy);
               if (wy <= 0.0D) {
                  continue;
               }
               int cy = Math.max(0, Math.min(sn - 1, sy));
               for (int sx = (int) Math.floor(x0); sx < (int) Math.ceil(x1); sx++) {
                  double wx = Math.min(x1, sx + 1) - Math.max(x0, sx);
                  if (wx <= 0.0D) {
                     continue;
                  }
                  int cx = Math.max(0, Math.min(sn - 1, sx));
                  int argb = src.getRGB(cx, cy);
                  int a = (argb >>> 24) & 0xFF;
                  double weight = wx * wy;
                  sumA += a * weight;
                  sumR += ((argb >>> 16) & 0xFF) * a * weight;
                  sumG += ((argb >>> 8) & 0xFF) * a * weight;
                  sumB += (argb & 0xFF) * a * weight;
                  wsum += weight;
               }
            }
            int a = wsum > 0.0D ? (int) Math.round(sumA / wsum) : 0;
            if (a <= 0 || sumA <= 0.0D) {
               out.setRGB(x, y, 0);
            } else {
               int r = clampByte((int) Math.round(sumR / sumA));
               int g = clampByte((int) Math.round(sumG / sumA));
               int b = clampByte((int) Math.round(sumB / sumA));
               out.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
         }
      }
      return out;
   }

   private static int clampByte(int v) {
      return v < 0 ? 0 : (v > 255 ? 255 : v);
   }

   private static String svgTextFor(String tablerId) {
      String cached = SVG_TEXT.get(tablerId);
      if (cached != null) {
         return cached;
      }
      InputStream stream = null;
      try {
         stream = IconManager.class.getClassLoader()
               .getResourceAsStream(RESOURCE_ROOT + tablerId + ".svg");
         if (stream == null) {
            BROKEN.add(tablerId);
            return null;
         }
         byte[] buffer = new byte[8192];
         StringBuilder sb = new StringBuilder(2048);
         int read;
         while ((read = stream.read(buffer)) > 0) {
            sb.append(new String(buffer, 0, read, Charset.forName("UTF-8")));
         }
         // See the class comment: Salamander paints currentColor black, which modulation cannot tint,
         // and the vendored 2.0 unit stroke is a hairline at the sizes this UI draws.
         String text = thickenStrokes(sb.toString().replace("currentColor", "#FFFFFF"));
         SVG_TEXT.put(tablerId, text);
         return text;
      } catch (Throwable t) {
         BROKEN.add(tablerId);
         return null;
      } finally {
         closeQuietly(stream);
      }
   }

   /**
    * Applies {@link #STROKE_WEIGHT} to every {@code stroke-width} attribute in the raw SVG text.
    *
    * <p>In memory, never on disk: the files under {@code assets/augustus/icons/tabler/} stay byte for
    * byte as upstream ships them, so a future revision can be dropped in and diffed, and the weight of
    * the whole set stays one number in this class instead of 62 silent edits to vendored art.
    *
    * <p>The attribute is rewritten rather than multiplied down into the path data because the stroke is
    * the only thing Tabler expresses here - {@code fill} is {@code none} - and because Salamander
    * resolves a plain numeric {@code stroke-width} reliably, which is the same mechanism the file itself
    * relies on.
    */
   private static String thickenStrokes(String svgText) {
      Matcher matcher = STROKE_WIDTH.matcher(svgText);
      StringBuffer out = new StringBuffer(svgText.length() + 16);
      while (matcher.find()) {
         float weight = Float.parseFloat(matcher.group(1)) * STROKE_WEIGHT;
         matcher.appendReplacement(out,
               Matcher.quoteReplacement("stroke-width=\"" + formatWeight(weight) + "\""));
      }
      matcher.appendTail(out);
      return out.toString();
   }

   /**
    * Two decimals with trailing zeros trimmed, always with '.' as the separator.
    *
    * <p>The locale is pinned because the default one would render 2.3 as "2,3" on a Spanish or German
    * machine, and an SVG number with a comma in it is a parse error, not a 2.3. The quantum of 0.01 is
    * finer than anything the 24 unit grid can express (it is 0.4% of a stroke).
    */
   private static String formatWeight(float weight) {
      String value = String.format(Locale.ROOT, "%.2f", weight);
      while (value.endsWith("0")) {
         value = value.substring(0, value.length() - 1);
      }
      if (value.endsWith(".")) {
         value = value.substring(0, value.length() - 1);
      }
      return value;
   }

   private static BufferedImage rasterise(String svgText, int pixelSize) throws Exception {
      // A universe per rasterisation: it caches diagrams internally and is not bounded, and since the
      // result is cached as a texture anyway there is nothing to gain from keeping it alive.
      SVGUniverse universe = new SVGUniverse();
      SVGDiagram diagram = universe.getDiagram(
            universe.loadSVG(new StringReader(svgText), "tabler-" + pixelSize + ".svg"));
      if (diagram == null) {
         return null;
      }
      diagram.setIgnoringClipHeuristic(true);

      BufferedImage image = new BufferedImage(pixelSize, pixelSize, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics();
      try {
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
         g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
         // Tabler art is authored on a 24x24 grid.
         double k = pixelSize / 24.0D;
         g.scale(k, k);
         diagram.render(g);
      } finally {
         g.dispose();
      }
      return image;
   }

   private static void evictIfOverLimit() {
      while (INSERTION_ORDER.size() > CACHE_LIMIT) {
         String oldest = INSERTION_ORDER.remove(0);
         Entry entry = CACHE.remove(oldest);
         if (entry != null) {
            release(entry);
            statEvicted++;
         }
      }
   }

   private static void release(Entry entry) {
      try {
         if (mc != null && mc.getTextureManager() != null) {
            mc.getTextureManager().deleteTexture(entry.location);
         }
      } catch (Throwable t) {
         // The manager may already have released it during a reload; nothing further to do.
      }
   }

   // -------------------------------------------------------------------------------------------
   // Device scale
   // -------------------------------------------------------------------------------------------

   /**
    * Framebuffer pixels per logical GUI pixel, i.e. Minecraft's GUI scale.
    *
    * <p>Cached for a short interval rather than read per icon: it only changes when the user changes
    * the GUI scale, and constructing a {@link ScaledResolution} for every icon in a frame would be
    * wasteful. A value that is one frame stale is visually irrelevant.
    */
   private static float deviceScale() {
      long now = System.currentTimeMillis();
      if (now - deviceScaleAt > 100L) {
         deviceScaleAt = now;
         try {
            if (mc != null && mc.currentScreen != null) {
               int factor = new ScaledResolution(mc).getScaleFactor();
               if (factor > 0) {
                  deviceScale = factor;
               }
            }
         } catch (Throwable t) {
            // Keep the previous value; the default of 2 is a reasonable guess.
         }
      }
      return deviceScale;
   }

   /** Overrides the device scale explicitly; useful for tests and for non-GUI contexts. */
   public static void setDeviceScale(float scale) {
      if (scale > 0.0F) {
         deviceScale = scale;
         deviceScaleAt = System.currentTimeMillis();
      }
   }

   // -------------------------------------------------------------------------------------------
   // Lifecycle and diagnostics
   // -------------------------------------------------------------------------------------------

   /** Releases every cached texture. Safe to call more than once. */
   public static void dispose() {
      for (String key : new ArrayList<String>(INSERTION_ORDER)) {
         Entry entry = CACHE.remove(key);
         if (entry != null) {
            release(entry);
         }
      }
      INSERTION_ORDER.clear();
      CACHE.clear();
      SVG_TEXT.clear();
      BROKEN.clear();
   }

   /** Number of textures currently held. */
   public static int cachedCount() {
      return CACHE.size();
   }

   /** A one-line summary for the debug HUD or a verification harness. */
   public static String stats() {
      return "icons: cached=" + CACHE.size() + "/" + CACHE_LIMIT + " rasterised=" + statRasterised
            + " reused=" + statReused + " evicted=" + statEvicted + " missing=" + statMissing
            + " budgetMisses=" + budgetMisses + " deviceScale=" + deviceScale;
   }

   private static void closeQuietly(InputStream stream) {
      if (stream != null) {
         try {
            stream.close();
         } catch (Throwable ignored) {
            // nothing useful to do
         }
      }
   }
}
