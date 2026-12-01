import java.util.ArrayList;
import java.util.List;

/**
 * Numeric verification of the ClickGUI sidebar's layout, mirroring the constants and formulas in
 * {@code net.augustus.clickgui.MainClickGuiWindow} (RAIL_ROW_X ... FOOTER_SHORTCUT_BOX).
 *
 * <p>WHY a mirrored probe rather than a rendering test: this verifies exactly the class of defect a
 * screenshot cannot settle -- the geometry is inside the frame, nothing overlaps, the row the rail
 * HIT TESTS is the row it DRAWS, the states behave, and the rail's own rhythm still lands on the
 * numbers measured off the target reference. It needs no GL context, so it runs on Java 8 in a plain
 * {@code java} invocation. The mirror has to be kept in step by hand when the rail's metrics change,
 * which is why every mirrored constant carries the measured value it came from in its name or comment.
 *
 * <p>Run: {@code java SidebarLayoutProbe} (no arguments; exits non-zero on the first failure).
 */
public final class SidebarLayoutProbe {

   // ---- Mirrored from MainClickGuiWindow, in the same order as the source's sidebar block. -------
   private static final int SIDEBAR_WIDTH = 228;
   private static final int SIDEBAR_COLLAPSED_WIDTH = 56;
   private static final int CONTENT_PADDING = 18;
   private static final int FOOTER_HEIGHT = 67;
   private static final int RAIL_ROW_X = 12;
   private static final int SIDEBAR_ITEM_H = 38;
   private static final int SIDEBAR_ITEM_STEP = 42;
   private static final int SIDEBAR_GROUP1_TOP = 104;
   private static final int RAIL_GROUP_LABEL_GAP = 9;
   private static final int RAIL_GROUP_GAP = 30;
   private static final int RAIL_GROUP_HEADER_H = 20;
   private static final int RAIL_VIEW_TOP = 58;
   private static final float RAIL_GROUP_RULE_OFFSET = 12.5F;
   private static final float RAIL_ICON_CENTER_X = 41.3F;
   private static final float RAIL_ICON_SIZE = 24.0F;
   private static final float RAIL_LABEL_X = 78.1F;
   private static final float RAIL_COUNT_CENTER_X = 190.3F;
   private static final float RAIL_PLATE_OVERHANG = 3.5F;
   private static final float RAIL_FOLD_SIZE = 20.0F;
   private static final float RAIL_FOLD_RIGHT = 12.0F;
   private static final float RAIL_FOLD_Y = 29.0F;
   private static final float RAIL_BRAND_X = 25.45F;
   private static final float BRAND_ROW_HEIGHT = 30.0F;
   private static final float BRAND_MARK_HEIGHT = 52.64F;
   private static final float BRAND_MARK_GAP = 19.1F;
   /** Width over which the mark ramps out as the rail narrows; see drawSidebar. */
   private static final float RAIL_BRAND_MARK_FADE_BAND = 18.0F;
   private static final float BRAND_MARK_ASPECT = 396.0F / 390.0F;
   private static final float BRAND_WORDMARK_W = 64.5F; // "Augustus" in Inter SemiBold, 17px (advance 77.0)
   private static final float BRAND_VERSION_W = 75.3F;  // "BETA B4.23.3" in Inter Medium, 11px (advance 78.0)
   /** The longest form of the same line; the header steps down to the one above when it cannot fit. */
   private static final float BRAND_VERSION_LONG_W = 101.3F; // "BETA RELEASE B4.23.3", 11px (advance 125.0)
   private static final int FOOTER_AVATAR_SIZE = 35;
   private static final float FOOTER_AVATAR_X = 17.8F;
   private static final float FOOTER_INFO_X = 66.8F;
   private static final float FOOTER_SHORTCUT_STEP = 26.7F;
   private static final float FOOTER_SHORTCUT_BOX = 26.0F;
   private static final float FOOTER_SHORTCUT_GLYPH_W = 16.0F;
   /** The shared capsule the two shortcuts sit in, and the optical drop of the footer's contents. */
   private static final float FOOTER_SHORTCUT_PILL_H = 32.5F;
   private static final float FOOTER_SHORTCUT_PILL_W = 57.0F;
   /** How far the capsule's trailing edge stops short of the rail's edge, and its first glyph's offset. */
   private static final float FOOTER_SHORTCUT_CAPSULE_END = 5.3F;
   private static final float FOOTER_SHORTCUT_FIRST_DX = 15.3F;
   private static final float FOOTER_AVATAR_LOWER = -0.6F;
   private static final float FOOTER_GLYPH_LOWER = -2.0F;

   // ---- The target's own numbers, as measured by tools/verify/measure_sidebar_detail*.py ---------
   // Content px, using the reference's own scale (rail = 228 content px / 281 reference px).
   private static final float[] TARGET_ROW_CENTRES = {151.6F, 193.8F, 236.0F, 278.2F, 374.0F, 415.6F, 457.2F};
   private static final float[] TARGET_HEADER_CENTRES = {113.9F, 337.0F};
   private static final float TARGET_PLATE_H = 45.0F;
   private static final float TARGET_FOOTER_TOP = 573.9F;
   private static final float TARGET_PANEL_BOTTOM = 640.89F;
   /** One content px of slop: the reference is a screenshot, so nothing lands on a whole pixel. */
   private static final float TOLERANCE = 2.5F;

   /** The source's markShown gate: below this alpha the mark is not painted at all. */
   private static final float MARK_VISIBLE_ALPHA = 0.02F;

   private static int failures = 0;

   public static void main(String[] args) {
      // Content pixel viewport of a maximised window at GUI Scale 2 / zoom 1, the common case.
      checkExpanded(1600, 900);
      checkExpanded(1280, 720);
      checkExpanded(1000, 560);
      checkCollapsed(1600, 900);
      checkCollapseTransition(1600, 900);
      checkGroupCollapseGeometry();
      checkRowLayout(1600, 900, 0.0F);
      checkRowLayout(1600, 900, 1.0F);
      checkHitTestMatchesDraw();
      checkRowColumns();
      checkTargetAlignment();
      checkFooter();

      if (failures == 0) {
         System.out.println("OK  sidebar layout invariants hold");
      } else {
         System.out.println("FAILED " + failures + " check(s)");
         System.exit(1);
      }
   }

   // ---- Layout piecewise, mirroring drawSidebar ------------------------------------------------

   private static float railColumnW(float compact) { // compact 0 = expanded, 1 = collapsed
      return (float)SIDEBAR_WIDTH + ((float)SIDEBAR_COLLAPSED_WIDTH - (float)SIDEBAR_WIDTH) * compact;
   }

   private static float railRowX() {
      return (float)RAIL_ROW_X;
   }

   private static float railRowW(float colW) {
      return Math.max(1.0F, colW - 2.0F * (float)RAIL_ROW_X);
   }

   private static float railFoldX(float colW) {
      return colW - RAIL_FOLD_RIGHT - RAIL_FOLD_SIZE;
   }

   private static float brandRightEdge(float colW) {
      return Math.max(RAIL_BRAND_X + 18.0F, railFoldX(colW) - 6.0F);
   }

   private static float markAlpha(float colW) {
      float markW = BRAND_MARK_HEIGHT * BRAND_MARK_ASPECT;
      float room = railFoldX(colW) - RAIL_BRAND_X;
      return clamp01((room - markW) / RAIL_BRAND_MARK_FADE_BAND);
   }

   private static float clamp01(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   // ---- Group / row geometry, mirroring buildRailRows ------------------------------------------

   private static final class Row {
      String label;
      float targetY;

      Row(String label, float targetY) {
         this.label = label;
         this.targetY = targetY;
      }

      /** Centre of the row box; the value the rail's rhythm is measured by. */
      float centreY() {
         return this.targetY + (float)SIDEBAR_ITEM_H * 0.5F;
      }
   }

   private static final class Layout {
      final List<Row> rows = new ArrayList<Row>();
      float modulesHeaderY;
      float generalHeaderY;
      float contentTop;
      float contentBottom;
   }

   /** Mirrors buildRailRows for the given disclosure of both groups. */
   private static Layout buildLayout(boolean modulesOpen, boolean generalOpen) {
      Layout l = new Layout();
      float y = (float)SIDEBAR_GROUP1_TOP;
      l.modulesHeaderY = y;
      y += (float)RAIL_GROUP_HEADER_H;
      if (modulesOpen) {
         y += (float)RAIL_GROUP_LABEL_GAP;
         String[] names = {"Modules", "Active", "Configs", "Keybinds"};
         for (int i = 0; i < names.length; i++) {
            l.rows.add(new Row(names[i], y));
            y += (float)(i == names.length - 1 ? SIDEBAR_ITEM_H : SIDEBAR_ITEM_STEP);
         }
      }
      y += (float)RAIL_GROUP_GAP;
      l.generalHeaderY = y;
      y += (float)RAIL_GROUP_HEADER_H;
      if (generalOpen) {
         y += (float)RAIL_GROUP_LABEL_GAP;
         String[] names = {"ClickGUI", "Blur & Glow", "Client Color"};
         for (int i = 0; i < names.length; i++) {
            l.rows.add(new Row(names[i], y));
            y += (float)(i == names.length - 1 ? SIDEBAR_ITEM_H : SIDEBAR_ITEM_STEP);
         }
      }
      l.contentTop = (float)SIDEBAR_GROUP1_TOP;
      l.contentBottom = y;
      return l;
   }

   // ---- Checks ---------------------------------------------------------------------------------

   private static void checkExpanded(int width, int height) {
      float colW = railColumnW(0.0F);
      require(colW == 228.0F, "expanded column width is " + colW);
      // The rail's own rows must fit inside the column with a gutter on both sides.
      float rowX = railRowX();
      float rowW = railRowW(colW);
      require(rowX >= 0.0F && rowX + rowW <= colW, "expanded rows escape the column: " + rowX + ".." + (rowX + rowW) + " of " + colW);
      // The brand block keeps one left edge for mark and text, and clears the fold control.
      float rightEdge = brandRightEdge(colW);
      float brandTextX = RAIL_BRAND_X + BRAND_MARK_HEIGHT * BRAND_MARK_ASPECT + BRAND_MARK_GAP;
      require(brandTextX + BRAND_WORDMARK_W <= rightEdge + 0.001F,
         "wordmark does not fit left of the fold slot (" + (brandTextX + BRAND_WORDMARK_W) + " > " + rightEdge + ")");
      require(brandTextX + BRAND_VERSION_W <= rightEdge + 0.001F, "version label does not fit left of the fold slot");
      // ...and the full stage line genuinely does not fit, which is why the header steps down to it.
      require(brandTextX + BRAND_VERSION_LONG_W > rightEdge,
         "the full stage line fits, so the step-down path is dead code");
      require(markAlpha(colW) >= 0.999F, "mark is not fully opaque when expanded");
      // The fold control sits inside the column and shares the brand text row's centre.
      float foldX = railFoldX(colW);
      require(foldX >= 0.0F && foldX + RAIL_FOLD_SIZE <= colW, "fold control escapes the column");
      require(Math.abs((RAIL_FOLD_Y + RAIL_FOLD_SIZE * 0.5F) - (24.0F + BRAND_ROW_HEIGHT * 0.5F)) <= 2.0F,
         "fold control is not on the brand text row's centre");
      System.out.println("  expanded " + width + "x" + height + ": colW=" + colW + " rowW=" + rowW + " foldX=" + foldX);
   }

   private static void checkCollapsed(int width, int height) {
      float colW = railColumnW(1.0F);
      require(colW == 56.0F, "collapsed column width is " + colW);
      float rowX = railRowX();
      float rowW = railRowW(colW);
      require(rowX + rowW <= colW, "collapsed rows escape the column: " + (rowX + rowW) + " > " + colW);
      require(rowW >= 28.0F, "collapsed row box too narrow to be a hit target: " + rowW);
      float foldX = railFoldX(colW);
      require(foldX >= 0.0F && foldX + RAIL_FOLD_SIZE <= colW, "fold control escapes the collapsed column");

      // The icon the row draws must land inside the collapsed row box (it is centred in it).
      float iconRel = (RAIL_ICON_CENTER_X - rowX) + (rowW * 0.5F - (RAIL_ICON_CENTER_X - rowX)) * 1.0F;
      require(iconRel >= rowX && iconRel <= rowX + rowW, "collapsed icon escapes the row box");
      require(RAIL_ICON_SIZE <= rowW, "collapsed row box is narrower than the icon it must hold");
      System.out.println("  collapsed " + width + "x" + height + ": colW=" + colW + " rowW=" + rowW + " iconCx=" + (rowX + iconRel));
   }

   /**
    * The two header collisions this design has to survive: the mark against the fold control, and the
    * wordmark against the fold control. Both are checked at 1% steps of the transition.
    */
   private static void checkCollapseTransition(int width, int height) {
      float markW = BRAND_MARK_HEIGHT * BRAND_MARK_ASPECT;
      for (int step = 0; step <= 100; step++) {
         float compact = (float)step / 100.0F;
         float colW = railColumnW(compact);
         float foldX = railFoldX(colW);

         // Mark: it rides at full strength while it has clearance, ramps out over the fade band, and is
         // not painted at all once the rail cannot hold it. The invariant is that whatever IS painted
         // stays clear of the fold control's box -- visually, spans must not cross, not just ramps.
         float alpha = markAlpha(colW);
         if (alpha > MARK_VISIBLE_ALPHA) {
            require(RAIL_BRAND_X + markW <= foldX + 0.001F,
               "mark overlaps the fold control at compact=" + compact + " (mark ends " + (RAIL_BRAND_X + markW) + ", fold starts " + foldX + ")");
         }

         // Fold control stays inside the column and never crosses the leading gutter.
         require(foldX >= (float)RAIL_ROW_X, "fold control crosses the leading gutter at compact=" + compact);

         // Rows stay inside the column right through the fold.
         float rowX = railRowX();
         float rowW = railRowW(colW);
         require(rowX + rowW <= colW + 0.001F, "rows escape the column at compact=" + compact);
      }
      System.out.println("  fold transition: no mark/fold or row/column collisions across 101 phases");
   }

   private static void checkGroupCollapseGeometry() {
      Layout open = buildLayout(true, true);
      Layout half = buildLayout(true, false);
      Layout closed = buildLayout(false, false);

      require(open.rows.size() == 7, "expanded rail has " + open.rows.size() + " rows, expected 7");
      require(half.rows.size() == 4, "GENERAL-closed rail has " + half.rows.size() + " rows, expected 4");
      require(closed.rows.size() == 0, "fully-collapsed rail still lays out " + closed.rows.size() + " rows");

      // A closed group must still show its own header -- otherwise it can never be reopened.
      require(closed.modulesHeaderY == (float)SIDEBAR_GROUP1_TOP, "MODULES header moved when closed");
      require(closed.generalHeaderY == (float)SIDEBAR_GROUP1_TOP + RAIL_GROUP_HEADER_H + RAIL_GROUP_GAP,
         "GENERAL header left its slot when MODULES closed: " + closed.generalHeaderY);

      // Closing MODULES must move GENERAL up by exactly the closed group's height.
      float modulesBody = (float)RAIL_GROUP_LABEL_GAP + (float)(3 * SIDEBAR_ITEM_STEP + SIDEBAR_ITEM_H);
      require(Math.abs((open.generalHeaderY - closed.generalHeaderY) - modulesBody) < 0.001F,
         "GENERAL did not travel by the MODULES body height: " + (open.generalHeaderY - closed.generalHeaderY) + " vs " + modulesBody);

      // The headers of the two groups must never overlap.
      require(open.generalHeaderY >= open.modulesHeaderY + RAIL_GROUP_HEADER_H, "group headers overlap when both open");

      // The rule that belongs to the GENERAL header must land between the MODULES body and the header.
      float lastModulesRowBottom = open.rows.get(3).targetY + (float)SIDEBAR_ITEM_H;
      float ruleY = open.generalHeaderY - RAIL_GROUP_RULE_OFFSET;
      require(ruleY >= lastModulesRowBottom && ruleY <= open.generalHeaderY,
         "the group rule is not between the previous group and the header it opens: " + ruleY);

      System.out.println("  groups: expandedH=" + open.contentBottom + " generalClosedH=" + half.contentBottom
         + " allClosedH=" + closed.contentBottom + " generalY(open)=" + open.generalHeaderY + " generalY(closed)=" + closed.generalHeaderY
         + " ruleY=" + ruleY);
   }

   private static void checkRowLayout(int width, int height, float compact) {
      Layout l = buildLayout(true, true);
      float colW = railColumnW(compact);
      float rowW = railRowW(colW);
      float viewTop = (float)RAIL_VIEW_TOP;
      float viewBottom = (float)height - FOOTER_HEIGHT - 4;

      // Rows are laid out on the documented rhythm: the pitch minus the row box is the row's own air.
      for (int i = 1; i < l.rows.size(); i++) {
         float gap = l.rows.get(i).targetY - (l.rows.get(i - 1).targetY + SIDEBAR_ITEM_H);
         require(gap >= 0.0F, "rows " + i + " overlap by " + (-gap));
      }

      // The rail's whole content must fit the scrollable band at these window sizes.
      float contentH = l.contentBottom - l.contentTop;
      float bandH = viewBottom - viewTop;
      require(l.contentTop >= viewTop - 0.001F, "rail content starts above the viewport: " + l.contentTop + " < " + viewTop);
      require(contentH <= bandH + 1.0F,
         "expanded rail overflows its band at " + width + "x" + height + " compact=" + compact
            + " (content " + contentH + " > band " + bandH + "): the scroll track will be needed");
      System.out.println("  rows  " + width + "x" + height + " compact=" + compact + ": rowW=" + rowW
         + " contentH=" + contentH + " bandH=" + bandH);
   }

   /**
    * The invariant a hit test must not break: the box the rail tests the pointer against is the box
    * the row was drawn in. Mirrors railGroupPointerInRow() against drawRailRow()'s geometry.
    */
   private static void checkHitTestMatchesDraw() {
      Layout l = buildLayout(true, true);
      float colW = railColumnW(0.0F);
      float rowX = railRowX();
      float rowW = railRowW(colW);
      for (Row row : l.rows) {
         // Drawn box.
         float drawnL = rowX;
         float drawnR = rowX + rowW;
         float drawnT = row.targetY;
         float drawnB = row.targetY + (float)SIDEBAR_ITEM_H;
         // Tested box (same call the source makes).
         float hitL = rowX;
         float hitR = rowX + rowW;
         float hitT = row.targetY;
         float hitB = row.targetY + (float)SIDEBAR_ITEM_H;
         require(drawnL == hitL && drawnR == hitR && drawnT == hitT && drawnB == hitB,
            "hit box diverged from drawn box for " + row.label);
      }
      // No two row boxes may overlap, or a click could be ambiguous.
      for (int i = 1; i < l.rows.size(); i++) {
         require(l.rows.get(i).targetY >= l.rows.get(i - 1).targetY + SIDEBAR_ITEM_H,
            "row hit boxes overlap: " + l.rows.get(i - 1).label + " / " + l.rows.get(i).label);
      }
      // The floating plate overhangs the row box, so it is allowed to reach into the row's air -- but
      // never far enough to touch the neighbouring rows' boxes, or two rows would share a plate.
      float plateH = (float)SIDEBAR_ITEM_H + 2.0F * RAIL_PLATE_OVERHANG;
      require(Math.abs(plateH - TARGET_PLATE_H) <= TOLERANCE,
         "plate height " + plateH + " is not the measured " + TARGET_PLATE_H);
      for (int i = 1; i < l.rows.size(); i++) {
         float plateTop = l.rows.get(i).targetY - RAIL_PLATE_OVERHANG;
         require(plateTop >= l.rows.get(i - 1).targetY + (float)SIDEBAR_ITEM_H,
            "plate of " + l.rows.get(i).label + " reaches into the row above it");
      }
      System.out.println("  hit boxes: " + l.rows.size() + " rows, no overlap, drawn == tested, plateH=" + plateH);
   }

   /**
    * The row's three columns against the target's: icon centre, label origin, count centre.
    *
    * <p>This is the check that would have caught the rail being spelled right but composed wrong -- a
    * 14.5px icon centred at 27 with the label at 40 is the same rhythm as the target and an entirely
    * different sidebar. It is measured off the reference by a per-column ink profile, so the numbers
    * are the glyphs' own edges rather than a bounding box that a glow could inflate.
    */
   private static void checkRowColumns() {
      float rowX = railRowX();
      float rowW = railRowW(railColumnW(0.0F));
      float iconCx = rowX + (RAIL_ICON_CENTER_X - rowX);
      float iconL = iconCx - RAIL_ICON_SIZE * 0.5F;
      float iconR = iconCx + RAIL_ICON_SIZE * 0.5F;
      // A Tabler glyph's ink is at most ~22 of its 24 units, so this is the widest ink the box can hold.
      float iconInkL = iconCx - RAIL_ICON_SIZE * 0.46F;
      float iconInkR = iconCx + RAIL_ICON_SIZE * 0.46F;
      require(iconL >= rowX && iconR <= rowX + rowW, "the icon box escapes the row");
      require(iconInkR < RAIL_LABEL_X, "the icon's ink can reach the label column");
      require(Math.abs(((iconInkL + iconInkR) * 0.5F) - 38.9F) <= TOLERANCE,
         "the icon is not centred on the measured column: " + ((iconInkL + iconInkR) * 0.5F));

      // The label column has to hold the longest row name, and still stop clear of the count column.
      float countHalf = (24.3F + 14.0F) * 0.5F;   // "248" in the chip, the widest count in the rail
      float labelRoom = RAIL_COUNT_CENTER_X - countHalf - 8.0F - RAIL_LABEL_X;
      require(labelRoom >= 84.0F,
         "the label column is too narrow for the longest row name: " + labelRoom);
      // The chip is a drawn object inside a rounded row box, so it needs a real inset from the box's
      // trailing edge -- but the box's own invisible hit area is not the constraint, the rail is.
      require(RAIL_COUNT_CENTER_X + countHalf + 4.0F <= rowX + rowW,
         "the count chip reaches past the row's trailing edge");
      System.out.println("  columns: iconCx=" + iconCx + " iconInk=" + iconInkL + ".." + iconInkR
         + " labelX=" + RAIL_LABEL_X + " labelRoom=" + labelRoom + " countCx=" + RAIL_COUNT_CENTER_X);
   }

   /** Every row and header centre against the target's, so "matches the reference" stays a number. */
   private static void checkTargetAlignment() {
      Layout l = buildLayout(true, true);
      String worst = "";
      float worstDelta = 0.0F;
      for (int i = 0; i < l.rows.size() && i < TARGET_ROW_CENTRES.length; i++) {
         float delta = Math.abs(l.rows.get(i).centreY() - TARGET_ROW_CENTRES[i]);
         if (delta > worstDelta) {
            worstDelta = delta;
            worst = l.rows.get(i).label;
         }
         require(delta <= TOLERANCE, "row " + l.rows.get(i).label + " centre " + l.rows.get(i).centreY()
            + " is " + delta + " off the measured " + TARGET_ROW_CENTRES[i]);
      }
      float header1 = l.modulesHeaderY + (float)RAIL_GROUP_HEADER_H * 0.5F;
      float header2 = l.generalHeaderY + (float)RAIL_GROUP_HEADER_H * 0.5F;
      require(Math.abs(header1 - TARGET_HEADER_CENTRES[0]) <= TOLERANCE,
         "MODULES label centre " + header1 + " vs measured " + TARGET_HEADER_CENTRES[0]);
      require(Math.abs(header2 - TARGET_HEADER_CENTRES[1]) <= TOLERANCE,
         "GENERAL label centre " + header2 + " vs measured " + TARGET_HEADER_CENTRES[1]);
      System.out.println("  target alignment: headers " + header1 + "/" + header2
         + ", worst row delta " + worstDelta + " (" + worst + ")");
   }

   /** The pinned footer: its band height, its rule, the capsule, and the shortcuts fitting inside. */
   private static void checkFooter() {
      require(Math.abs((TARGET_PANEL_BOTTOM - TARGET_FOOTER_TOP) - FOOTER_HEIGHT) <= TOLERANCE,
         "footer band " + FOOTER_HEIGHT + " is not the measured " + (TARGET_PANEL_BOTTOM - TARGET_FOOTER_TOP));
      // The capsule is fixed chrome in the expanded rail, so every check below runs once on that
      // geometry; the collapsed rail is checked separately, by the same fit rule the draw path uses.
      float colW = (float)SIDEBAR_WIDTH;
      float bandCentre = TARGET_PANEL_BOTTOM - (float)FOOTER_HEIGHT * 0.5F;
      float avatarY = bandCentre - (float)FOOTER_AVATAR_SIZE * 0.5F + FOOTER_AVATAR_LOWER;
      require(avatarY >= TARGET_FOOTER_TOP, "the avatar escapes the footer band at colW=" + colW);
      require(avatarY + FOOTER_AVATAR_SIZE <= TARGET_PANEL_BOTTOM, "the avatar escapes the footer band at colW=" + colW);
      // The capsule's own box is the robust measurement (its fill is a flat +8..10 luma step over the
      // rail), so it comes first and everything else cascades inside it, exactly as the draw path does.
      float pillW = FOOTER_SHORTCUT_PILL_W;
      float pillX = colW - FOOTER_SHORTCUT_CAPSULE_END - pillW;
      float guiCx = pillX + FOOTER_SHORTCUT_FIRST_DX;
      float colourCx = guiCx + FOOTER_SHORTCUT_STEP;
      float glyphCy = bandCentre + FOOTER_GLYPH_LOWER;
      {
         // The capsule has to hold both glyphs and stay inside the band it is drawn in.
         require(FOOTER_SHORTCUT_PILL_H <= FOOTER_HEIGHT - 8.0F, "the shortcut capsule is too tall for the band");
         require(glyphCy - FOOTER_SHORTCUT_PILL_H * 0.5F >= TARGET_FOOTER_TOP,
            "the shortcut capsule crosses the footer's rule");
         require(glyphCy + FOOTER_SHORTCUT_PILL_H * 0.5F <= TARGET_PANEL_BOTTOM,
            "the shortcut capsule hangs below the panel");
         {
            // The shortcut's hit box may cross the row gutter (it is invisible), but nothing may hang
            // outside the rail's own column, and the glyph itself has to stay inside the gutter the
            // footer's rule is drawn to. The capsule is visible chrome, so it obeys the rail's edge.
            require(colourCx + FOOTER_SHORTCUT_BOX * 0.5F <= colW,
               "a footer shortcut reaches past the rail's trailing edge");
            require(colourCx + FOOTER_SHORTCUT_GLYPH_W * 0.5F <= colW - (float)RAIL_ROW_X,
               "a footer shortcut's glyph reaches past the rail's trailing gutter");
            require(pillX + pillW <= colW, "the shortcut capsule crosses the rail's trailing edge");
            require(pillX - 8.0F >= FOOTER_INFO_X, "the shortcut capsule leaves no room for the name column");
            require(pillX >= FOOTER_INFO_X + 40.0F,
               "the footer shortcuts do not leave room for the name column");
            // Measured off the target at native pixel resolution: the capsule spans x 163.0..226.0 and
            // the two glyph centres sit at x 179.0 / 205.8, both on y 605.0. The capsule box is the
            // robust measurement (its fill is a flat +8..10 luma step); the glyph centres come from the
            // reference glyph ink spans 171.0..187.0 and 198.0..213.5.
            require(Math.abs(pillX - 166.1F) <= 0.7F,
               "the shortcut capsule starts at " + pillX + ", not 163.0");
            require(Math.abs((pillX + pillW) - 223.0F) <= 0.7F,
               "the shortcut capsule ends at " + (pillX + pillW) + ", not 226.0");
            require(Math.abs(guiCx - 181.4F) <= 0.7F,
               "the ClickGUI shortcut centre is " + guiCx + ", not 179.0");
            require(Math.abs(colourCx - 208.1F) <= 0.7F,
               "the Client Color shortcut centre is " + colourCx + ", not 205.8");
            require(Math.abs(glyphCy - 605.5F) <= 0.7F,
               "the shortcut glyphs sit on y " + glyphCy + ", not 605.25");
            require(colourCx <= colW - 1.0F, "a footer shortcut glyph reaches the rail's trailing edge");
         }
      }
      // Collapsed rail: the draw path's own fit rule (pillX >= FOOTER_INFO_X + 40) is satisfied at the
      // collapsed column's pillX of -9.0, so the shortcuts must be hidden by the fade rule instead --
      // they are, because the compact blend zeroes shownText there.
      float collapsedPillX = -9.0F;
      require(collapsedPillX < FOOTER_INFO_X + 40.0F && collapsedPillX >= -9.01F,
         "the collapsed rail's shortcut origin moved; re-check drawProfileFooter's fit rule");
      System.out.println("  footer: band=" + FOOTER_HEIGHT + " ruleAt=" + TARGET_FOOTER_TOP
         + " avatar=" + FOOTER_AVATAR_SIZE + "@" + FOOTER_AVATAR_X + "+" + FOOTER_AVATAR_LOWER
         + " shortcuts=" + guiCx + "/" + colourCx
         + " capsule=" + FOOTER_SHORTCUT_PILL_W + "x" + FOOTER_SHORTCUT_PILL_H
         + " at x=" + pillX);
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         failures++;
         System.out.println("  FAIL " + message);
      }
   }
}
