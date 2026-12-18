package net.augustus.performance;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import net.minecraft.client.settings.GameSettings;

/** Only the five settings managed by the presets belong in the user's backup. */
final class VideoProfile {
   static final VideoProfile[] PRESETS = {
      new VideoProfile(4, false, 2, false, 0),
      new VideoProfile(8, false, 1, true, 1),
      new VideoProfile(12, true, 0, true, 2)
   };
   private final int distance;
   private final boolean fancy;
   private final int particles;
   private final boolean shadows;
   private final int occlusion;

   private VideoProfile(int distance, boolean fancy, int particles, boolean shadows, int occlusion) {
      this.distance = distance;
      this.fancy = fancy;
      this.particles = particles;
      this.shadows = shadows;
      this.occlusion = occlusion;
   }

   VideoProfile(GameSettings gs) {
      this(gs.renderDistanceChunks, gs.fancyGraphics, gs.particleSetting, gs.entityShadows, gs.ambientOcclusion);
   }

   boolean matches(GameSettings gs) {
      return distance == gs.renderDistanceChunks && fancy == gs.fancyGraphics && particles == gs.particleSetting
         && shadows == gs.entityShadows && occlusion == gs.ambientOcclusion;
   }

   void apply(GameSettings gs) {
      if (matches(gs)) return;
      gs.fancyGraphics = fancy;
      gs.particleSetting = particles;
      gs.entityShadows = shadows;
      gs.ambientOcclusion = occlusion;
      gs.setOptionFloatValue(GameSettings.Options.RENDER_DISTANCE, distance);
      gs.updateRenderClouds();
      gs.mc.renderGlobal.loadRenderers();
      gs.saveOptions();
   }

   void save(Path path) throws IOException {
      Properties data = new Properties();
      data.setProperty("distance", Integer.toString(distance));
      data.setProperty("fancy", Boolean.toString(fancy));
      data.setProperty("particles", Integer.toString(particles));
      data.setProperty("shadows", Boolean.toString(shadows));
      data.setProperty("occlusion", Integer.toString(occlusion));
      Files.createDirectories(path.getParent());
      Path tmp = Files.createTempFile(path.getParent(), "video-", ".tmp");
      try {
         try (OutputStream out = Files.newOutputStream(tmp)) {
            data.store(out, "Augustus custom video settings");
         }
         Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } finally {
         Files.deleteIfExists(tmp);
      }
   }

   static VideoProfile load(Path path) throws IOException {
      Properties data = new Properties();
      try (InputStream in = Files.newInputStream(path)) {
         data.load(in);
      }
      int distance = Integer.parseInt(data.getProperty("distance"));
      int particles = Integer.parseInt(data.getProperty("particles"));
      int occlusion = Integer.parseInt(data.getProperty("occlusion"));
      if (distance < 2 || distance > GameSettings.Options.RENDER_DISTANCE.getValueMax()
            || particles < 0 || particles > 2 || occlusion < 0 || occlusion > 2) {
         throw new IOException("Invalid custom video settings");
      }
      return new VideoProfile(distance, readFlag(data, "fancy"), particles, readFlag(data, "shadows"), occlusion);
   }

   private static boolean readFlag(Properties data, String key) throws IOException {
      String value = data.getProperty(key);
      if ("true".equals(value)) return true;
      if ("false".equals(value)) return false;
      throw new IOException("Invalid video setting: " + key);
   }
}
