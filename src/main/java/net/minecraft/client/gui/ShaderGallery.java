package net.minecraft.client.gui;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.optifine.shaders.Shaders;

/** Inspect pack artwork and shader stages off the render thread, without loading a shader to preview it. */
final class ShaderGallery {
   static final class Cover {
      BufferedImage pixels;
      int stages;
      boolean compatible;
      ResourceLocation texture;
   }

   private final Map<String, CompletableFuture<Cover>> cache = new HashMap<>();

   Cover get(String name) {
      CompletableFuture<Cover> job = cache.computeIfAbsent(name, key -> CompletableFuture.supplyAsync(() -> read(key)));
      Cover cover = job.getNow(null);
      if (cover != null && cover.pixels != null) {
         cover.texture = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("shader_cover", new DynamicTexture(cover.pixels));
         cover.pixels = null;
      }
      return cover;
   }

   void clear() {
      for (CompletableFuture<Cover> job : cache.values()) {
         Cover cover = job.getNow(null);
         if (cover != null && cover.texture != null) Minecraft.getMinecraft().getTextureManager().deleteTexture(cover.texture);
      }
      cache.clear();
   }

   private static Cover read(String name) {
      Cover out = new Cover();
      if (name.equals("OFF") || name.equals("(internal)")) {
         out.compatible = true;
         return out;
      }
      File pack = new File(Shaders.shaderPacksDir, name);
      try {
         if (pack.isDirectory()) {
            try (Stream<java.nio.file.Path> paths = Files.walk(pack.toPath().resolve("shaders"), 3)) {
               out.stages = (int)paths.filter(p -> fragment(p.toString())).count();
            }
            File image = new File(pack, "pack.png");
            if (image.isFile() && image.length() < 4194304L) out.pixels = image(Files.newInputStream(image.toPath()));
         } else {
            try (ZipFile zip = new ZipFile(pack)) {
               out.stages = (int)zip.stream().filter(entry -> entry.getName().contains("shaders/") && fragment(entry.getName())).count();
               ZipEntry image = zip.getEntry("pack.png");
               if (image != null && image.getSize() > 0 && image.getSize() < 4194304L) out.pixels = image(zip.getInputStream(image));
            }
         }
      } catch (IOException | RuntimeException ignored) {
         // An unreadable cover must not prevent selecting the pack.
      }
      out.compatible = out.stages > 0;
      return out;
   }

   private static boolean fragment(String name) {
      return name.toLowerCase(Locale.ROOT).endsWith(".fsh");
   }

   private static BufferedImage image(InputStream input) throws IOException {
      try (InputStream source = input; ImageInputStream stream = ImageIO.createImageInputStream(source)) {
         ImageReader reader = ImageIO.getImageReadersByFormatName("png").next();
         try {
            reader.setInput(stream);
            return reader.getWidth(0) <= 1024 && reader.getHeight(0) <= 1024 ? reader.read(0) : null;
         } finally {
            reader.dispose();
         }
      }
   }
}
