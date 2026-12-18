package net.augustus.performance;

import java.util.Arrays;

/** One run on the render thread. Frame durations include vsync and the FPS limiter. */
final class FrameBenchmark {
   static final long SECOND = 1_000_000_000L;
   private static final long WARMUP = 3 * SECOND;
   private static final long DURATION = 30 * SECOND;
   private long[] frames = new long[8192];
   private int count;
   private long elapsed;
   private boolean previousActive;

   boolean warmingUp() {
      return elapsed < WARMUP;
   }

   int secondsLeft() {
      long remaining = (warmingUp() ? WARMUP : WARMUP + DURATION) - elapsed;
      return (int)((remaining + SECOND - 1) / SECOND);
   }

   boolean frame(long nanos, boolean active) {
      // Both endpoints must belong to gameplay, especially on the first frame after a menu.
      boolean sample = active && previousActive && nanos > 0;
      previousActive = active;
      if (!sample) return false;
      if (warmingUp()) {
         elapsed = Math.min(WARMUP, elapsed + nanos);
         return false;
      }
      if (count == frames.length) frames = Arrays.copyOf(frames, frames.length * 2);
      frames[count++] = nanos;
      elapsed += nanos;
      return elapsed >= WARMUP + DURATION;
   }

   double averageNanos() {
      return (elapsed - WARMUP) / (double)count;
   }

   double slowestPercentNanos() {
      Arrays.sort(frames, 0, count);
      int slowCount = (count + 99) / 100;
      long total = 0;
      for (int i = count - slowCount; i < count; i++) total += frames[i];
      return total / (double)slowCount;
   }
}
