package net.augustus.ui.spotlight;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Matching for the spotlight palette: one accent-insensitive normaliser and one scoring function.
 *
 * <p>WHY a dedicated class instead of {@code String.toLowerCase().contains(...)}: the palette exists to be
 * typed into for a second and a half, so the ranking has to express "this is the row you meant" and not just
 * "the letters appear somewhere". The scores below encode one ordering, and it is the ordering a
 * command palette needs:</p>
 *
 * <ol>
 *   <li><b>Exact</b> (1000) - the typed text <em>is</em> the row's label.</li>
 *   <li><b>Prefix</b> (900 down to 780) - the row starts with what was typed; the shorter the remaining
 *       label the better, so "ki" ranks "KillAura" above "KillEffects" only when it is genuinely shorter.</li>
 *   <li><b>Word start</b> (760 down to 400) - the query appears after a separator ("aura" in "Kill Aura"),
 *       penalised by how late the word starts, so the first word wins over the last.</li>
 *   <li><b>Subsequence</b> (at most 380, at least 40) - the letters appear in order with gaps ("kla" in
 *       "KillAura"). Penalised per skipped character and per gap group, and rewarded for contiguous runs, so
 *       a tight accidental spread cannot outrank a real prefix.</li>
 * </ol>
 *
 * <p>Everything is matched on a normalised form: {@link Normalizer} NFD followed by dropping the combining
 * marks, then {@link Locale#ROOT} lower casing. That is what makes "modulo" find "Módulo" and "Ángulo", and
 * it is why the caller must normalise the query once and reuse it rather than normalising per row.</p>
 */
public final class SpotlightSearch {
   /** Returned by {@link #score(String, String)} when the row cannot match at all. */
   public static final int NO_MATCH = Integer.MIN_VALUE;

   private static final int SCORE_EXACT = 1000;
   private static final int SCORE_PREFIX_BASE = 900;
   private static final int SCORE_WORD_BASE = 760;
   private static final int SCORE_WORD_FLOOR = 400;
   private static final int SCORE_SUBSEQUENCE_BASE = 320;
   private static final int SCORE_SUBSEQUENCE_FLOOR = 40;

   private SpotlightSearch() {
   }

   /**
    * Accent- and case-insensitive form of a label: NFD, combining marks dropped, lower cased, whitespace
    * collapsed. A {@code null} or blank input returns {@code ""} so callers never have to null-check.
    */
   public static String normalize(String text) {
      return clean(text, true);
   }

   /**
    * Single-line, control-free form of user input with its case and accents kept: what a pasted DM message has to
    * become before it goes into the field. {@link #normalize(String)} is for matching only and would lower case the
    * message the player is trying to send.
    */
   public static String sanitize(String text) {
      return clean(text, false);
   }

   private static String clean(String text, boolean fold) {
      if (text == null || text.isEmpty()) {
         return "";
      }
      String source = text;
      if (fold) {
         try {
            source = Normalizer.normalize(text, Normalizer.Form.NFD);
         } catch (Throwable ignored) {
            // A malformed sequence must never take the palette down; fall back to the raw text.
            source = text;
         }
      }
      StringBuilder out = new StringBuilder(source.length());
      boolean pendingSpace = false;
      for (int i = 0; i < source.length(); i++) {
         char c = source.charAt(i);
         if (fold) {
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                  || type == Character.ENCLOSING_MARK) {
               continue;
            }
         }
         // The palette is a single line: any whitespace (including the newlines a paste can carry) is one
         // space, and a pasted trailing newline must not eat a character slot.
         if (Character.isWhitespace(c) || c == '\n' || c == '\r' || c == '\t') {
            pendingSpace = out.length() > 0;
            continue;
         }
         if (Character.isISOControl(c)) {
            continue;
         }
         if (pendingSpace) {
            out.append(' ');
            pendingSpace = false;
         }
         out.append(fold ? Character.toLowerCase(c) : c);
      }
      return out.toString();
   }

   /**
    * Score of {@code normalizedQuery} against {@code normalizedHaystack}, or {@link #NO_MATCH}.
    *
    * <p>Both arguments must already be {@link #normalize(String) normalised}; the palette normalises the query
    * once per keystroke and every row keeps its own normalised label, so this method is the hot path and stays
    * allocation-free (it only indexes and compares).</p>
    */
   public static int score(String normalizedQuery, String normalizedHaystack) {
      if (normalizedQuery == null || normalizedQuery.isEmpty()) {
         return 0;
      }
      if (normalizedHaystack == null || normalizedHaystack.isEmpty()) {
         return NO_MATCH;
      }
      int lengthDelta = normalizedHaystack.length() - normalizedQuery.length();
      if (normalizedHaystack.equals(normalizedQuery)) {
         return SCORE_EXACT;
      }
      if (lengthDelta >= 0 && normalizedHaystack.startsWith(normalizedQuery)) {
         return SCORE_PREFIX_BASE - Math.min(120, lengthDelta);
      }
      int wordStart = firstWordStart(normalizedHaystack, normalizedQuery);
      if (wordStart >= 0) {
         return Math.max(SCORE_WORD_FLOOR, SCORE_WORD_BASE - wordStart * 4 - Math.min(120, Math.max(0, lengthDelta)));
      }
      return subSequenceScore(normalizedQuery, normalizedHaystack);
   }

   /** True when {@code normalizedHaystack} matches {@code normalizedQuery} at any tier. */
   public static boolean matches(String normalizedQuery, String normalizedHaystack) {
      return score(normalizedQuery, normalizedHaystack) != NO_MATCH;
   }

   /** Index of the first occurrence of the query that starts a word, or -1. */
   private static int firstWordStart(String haystack, String query) {
      int from = 0;
      while (from <= haystack.length() - query.length()) {
         int index = haystack.indexOf(query, from);
         if (index < 0) {
            return -1;
         }
         if (isWordBoundary(haystack, index)) {
            return index;
         }
         from = index + 1;
      }
      return -1;
   }

   private static boolean isWordBoundary(String haystack, int index) {
      if (index <= 0) {
         return true;
      }
      char previous = haystack.charAt(index - 1);
      return !Character.isLetterOrDigit(previous);
   }

   /**
    * Greedy in-order match: every query character must appear, in order. Gaps and skipped characters are
    * penalised, contiguous runs rewarded, and a match that cannot complete returns {@link #NO_MATCH}.
    */
   private static int subSequenceScore(String query, String haystack) {
      int queryIndex = 0;
      int first = -1;
      int previous = -1;
      int last = -1;
      int gapCharacters = 0;
      for (int i = 0; i < haystack.length() && queryIndex < query.length(); i++) {
         if (haystack.charAt(i) != query.charAt(queryIndex)) {
            continue;
         }
         if (first < 0) {
            first = i;
         }
         if (previous >= 0 && i > previous + 1) {
            gapCharacters += i - previous - 1;
         }
         previous = i;
         last = i;
         queryIndex++;
      }
      if (queryIndex < query.length()) {
         return NO_MATCH;
      }
      int span = last - first + 1;
      int slack = span - query.length();
      int score = SCORE_SUBSEQUENCE_BASE - gapCharacters * 5 - slack * 3 - first * 2 + (slack == 0 ? 60 : 0);
      return Math.max(SCORE_SUBSEQUENCE_FLOOR, score);
   }
}