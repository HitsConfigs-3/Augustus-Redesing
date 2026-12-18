package net.augustus.performance;

/** Run with the production FrameBenchmark on the class path; no display required. */
public final class FrameBenchmarkProbe {
   private static void check(boolean ok, String message) {
      if (!ok) throw new AssertionError(message);
   }

   public static void main(String[] args) {
      FrameBenchmark b = new FrameBenchmark();
      b.frame(0, true);
      b.frame(FrameBenchmark.SECOND * 3, true);
      check(!b.warmingUp() && b.secondsLeft() == 30, "warm-up");
      b.frame(FrameBenchmark.SECOND * 60, false);
      b.frame(FrameBenchmark.SECOND * 60, true);
      check(b.secondsLeft() == 30, "menu and first frame after resume");
      // 1,000 frames: 990 at 29 ms and 10 at 129 ms, totalling 30 seconds.
      for (int i = 0; i < 1000; ++i) {
         boolean complete = b.frame(i % 100 == 0 ? 129000000L : 29000000L, true);
         check(complete == (i == 999), "completion at frame " + i);
      }
      check(b.averageNanos() == 30000000.0, "mean frame time");
      check(b.slowestPercentNanos() == 129000000.0, "slowest one percent");
      FrameBenchmark fast = new FrameBenchmark();
      fast.frame(0, true);
      fast.frame(3 * FrameBenchmark.SECOND, true);
      for (int i = 1; i <= 30000; i++) {
         check(fast.frame(1000000L, true) == (i == 30000), "high FPS");
      }
      check(fast.slowestPercentNanos() == 1000000.0, "large sample");
      System.out.println("PASS: warm-up, pause/resume, 30 s, 1% low, high FPS");
   }
}
