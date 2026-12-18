package net.augustus.performance;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import org.lwjgl.opengl.Display;

public final class PerformanceManager {
   public static final int CUSTOM = 3;
   private final Path backup;
   private VideoProfile custom;
   private boolean loaded;
   private FrameBenchmark run;
   private Object world;
   private VideoProfile startSettings;
   private int startProfile;
   private int frameLimit;
   private boolean vsync;
   private Result latest;
   private Result previous;
   private String overlay;
   private long overlayUntil;
   private int countdown;

   public PerformanceManager(File gameDir) {
      backup = gameDir.toPath().resolve("augustus/settings/custom-video.properties");
   }

   public int profile(GameSettings gs) {
      if (!loaded) {
         loaded = true;
         if (Files.exists(backup)) {
            try {
               custom = VideoProfile.load(backup);
            } catch (IOException | IllegalArgumentException e) {
               System.err.println("Cannot read video profile: " + e);
            }
         }
      }
      if (custom != null) {
         for (int i = 0; i < VideoProfile.PRESETS.length; i++) {
            if (VideoProfile.PRESETS[i].matches(gs)) return i;
         }
      }
      return CUSTOM;
   }

   public boolean canRestore() {
      return custom != null;
   }

   public boolean select(GameSettings gs, int index) {
      int current = profile(gs);
      VideoProfile target;
      try {
         if (index == CUSTOM) {
            if (custom == null) return Files.notExists(backup);
            target = custom;
         } else {
            if (current == index) return true;
            if (custom == null) {
               // Never overwrite a backup that could not be read.
               if (!Files.notExists(backup)) return false;
               VideoProfile original = new VideoProfile(gs);
               original.save(backup);
               custom = original;
            }
            target = VideoProfile.PRESETS[index];
         }
         cancel();
         target.apply(gs);
         if (index == CUSTOM) {
            Files.deleteIfExists(backup);
            custom = null;
         }
         return true;
      } catch (IOException | SecurityException e) {
         System.err.println("Cannot update video profile: " + e);
         return false;
      }
   }

   public boolean running() { return run != null; }
   public Result latest() { return latest; }
   public Result previous() { return previous; }

   public void start(Minecraft mc) {
      if (mc.theWorld == null || mc.thePlayer == null || running()) return;
      world = mc.theWorld;
      startProfile = profile(mc.gameSettings);
      startSettings = new VideoProfile(mc.gameSettings);
      frameLimit = mc.gameSettings.limitFramerate;
      vsync = mc.gameSettings.enableVsync;
      run = new FrameBenchmark();
      countdown = -1;
      overlay = null;
   }

   public void cancel() {
      run = null;
      world = null;
      startSettings = null;
      overlay = null;
   }

   public void onFrame(Minecraft mc, long nanos) {
      if (run == null) return;
      if (world != mc.theWorld || mc.thePlayer == null) {
         cancel();
         return;
      }
      if (!startSettings.matches(mc.gameSettings) || frameLimit != mc.gameSettings.limitFramerate
            || vsync != mc.gameSettings.enableVsync) {
         finish(text("changed"));
         return;
      }
      boolean active = mc.currentScreen == null && !mc.isGamePaused && mc.inGameHasFocus && Display.isActive();
      if (run.frame(nanos, active)) {
         previous = latest;
         latest = new Result(startProfile, run);
         finish(latest.summary);
      } else if (countdown != run.secondsLeft()) {
         countdown = run.secondsLeft();
         overlay = text(run.warmingUp() ? "warmup" : "benchmark") + "  " + countdown + " s";
      }
   }

   private static String text(String key) {
      return I18n.format("augustus.settings.perf." + key, new Object[0]);
   }

   private void finish(String message) {
      cancel();
      overlay = message;
      overlayUntil = System.nanoTime() + 6 * FrameBenchmark.SECOND;
   }

   public String overlay() {
      if (run == null && overlay != null && System.nanoTime() >= overlayUntil) overlay = null;
      return overlay;
   }

   public static final class Result {
      public final int profile;
      public final String summary;

      private Result(int profile, FrameBenchmark sample) {
         this.profile = profile;
         double mean = sample.averageNanos();
         summary = String.format(Locale.ROOT, "%.1f FPS  ·  1%% low: %.1f  ·  %.2f ms",
            FrameBenchmark.SECOND / mean, FrameBenchmark.SECOND / sample.slowestPercentNanos(), mean / 1e6);
      }
   }
}
