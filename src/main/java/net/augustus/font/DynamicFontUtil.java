package net.augustus.font;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.awt.Font;
import java.io.File;

/**
 * A font that can be re-rendered at any point size, built on demand.
 *
 * <p>WHY on demand: this class used to pre-render every size from 16 to 79 for every instance at
 * construction (sixteen instances in {@link FontManager#initFonts()}), which is about a thousand
 * {@code UnicodeFontRenderer}s, each of them adding glyphs 0-8303 and rasterising its own glyph pages. It
 * cost several hundred megabytes of heap, produced the largest GC pauses of the whole session in the first
 * seconds of startup, and - worse - it ran inside a {@code CompletableFuture} on the common pool, so those
 * glyph pages were being uploaded from a thread that does not own the GL context. A size is now built the
 * first time something asks for it, on the render thread, and then cached here.</p>
 */
public class DynamicFontUtil extends CustomFontUtil {
   private File fontFile;
   private String resourcePath;
   private final Int2ObjectMap sizedFontCache;
   private int currentFontSize;

   public DynamicFontUtil(String str, String str2, int n) {
       super(str, FontManager.loadFontResource(str2, n));
      this.sizedFontCache = new Int2ObjectOpenHashMap();
      this.currentFontSize = this.awtFont.getSize();
      this.resourcePath = str2;
   }

   public DynamicFontUtil(String str, File file, int n, int n2) {
       super(str, FontManager.loadFontFile(file, n), n2);
      this.sizedFontCache = new Int2ObjectOpenHashMap();
      this.currentFontSize = this.awtFont.getSize();
      this.fontFile = file;
   }

   // Independent instance of the same font, so another module can size it without resizing this one.
   public DynamicFontUtil copy(int size) {
      if (this.fontFile != null) {
         return new DynamicFontUtil(this.getFontName(), this.fontFile, size, this.scaleOverride);
      }

      return this.scaleOverride == Integer.MAX_VALUE
         ? new DynamicFontUtil(this.getFontName(), this.resourcePath, size)
         : new DynamicFontUtil(this.getFontName(), this.resourcePath, size, this.scaleOverride);
   }

   public DynamicFontUtil(String str, String str2, int n, int n2) {
       super(str, FontManager.loadFontResource(str2, n), n2);
      this.sizedFontCache = new Int2ObjectOpenHashMap();
      this.currentFontSize = this.awtFont.getSize();
      this.resourcePath = str2;
   }

   /** Renders {@code fontSize} if it has not been built yet, and keeps it for the next time. */
   public void setFontSize(int fontSize) {
      if (fontSize != this.currentFontSize) {
         UnicodeFontRenderer unicodeFontRenderer2 = (UnicodeFontRenderer)this.sizedFontCache.get(fontSize);
         if (unicodeFontRenderer2 != null) {
            this.unicodeFontRenderer = unicodeFontRenderer2;
         } else {
            Font font;
            if (this.fontFile != null) {
               font = FontManager.loadFontFile(this.fontFile, fontSize);
            } else {
               font = FontManager.loadFontResource(this.resourcePath, fontSize);
            }

            if (this.scaleOverride == Integer.MAX_VALUE) {
               this.unicodeFontRenderer = new UnicodeFontRenderer(font);
            } else {
               this.unicodeFontRenderer = new UnicodeFontRenderer(font, (float)this.scaleOverride);
            }
            this.sizedFontCache.put(fontSize, this.unicodeFontRenderer);
         }

         this.awtFont = this.unicodeFontRenderer.getAwtFont();
         String str = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqurstuvwxyz1234567890";
         this.fontHeight = (float)this.unicodeFontRenderer.getStringHeight(str);
         this.currentFontSize = this.awtFont.getSize();
      }
   }

}