package net.augustus.ui.spotlight;

import net.augustus.modules.Categorys;
import net.augustus.ui.modern.render.LucideIcon;

/**
 * One row of the spotlight palette: what it says, what it is, and which action Enter has to run.
 *
 * <p>Deliberately a plain data holder with no behaviour. The palette rebuilds the index once per opening and
 * then only re-filters that same list on every keystroke, so an entry is read far more often than it is
 * created; keeping the action in {@link SpotlightScreen} (which knows the screen stack, the previous screen
 * and the DM state) keeps this class a value, and keeps every manager-touching call in one place on the render
 * thread.</p>
 *
 * <p>The two normalised strings are computed once, in the constructor, together with the label: matching runs
 * over every entry on every keystroke, and normalising there would re-run {@code java.text.Normalizer} a
 * thousand times a second for a list that never changes.</p>
 */
public final class SpotlightEntry {
   /** Which family a row belongs to. Also the tag the row shows on its right side. */
   public enum Kind {
      MODULE("Módulo"),
      CONFIG("Config"),
      TAB("Tab"),
      USER("IRC"),
      DM("DM");

      private final String tag;

      Kind(String tag) {
         this.tag = tag;
      }

      public String getTag() {
         return this.tag;
      }
   }

   private final Kind kind;
   private final String id;
   private final String label;
   private final LucideIcon lucideIcon;
   private final String stateKey;
   private final String normalizedLabel;
   private final String normalizedKeywords;
   /** Secondary text on the right of the row: ON/OFF for a module, "Lv.3" for a user, the message of a DM. */
   private String detail;
   /**
    * The muted second line of a row: what this entry actually does.
    *
    * <p>WHY it is a field of its own and not {@link #detail}: {@code detail} is the row's <em>right-hand
    * value</em> (a module's ON/OFF, a user's level, a DM's message), and the redesigned palette shows the
    * module state as a switch on the right, i.e. the two texts have to coexist in one row. Keeping them
    * apart is also what lets a config row say "Cargar config local" while its detail stays empty.</p>
    *
    * <p>It is populated where the real data lives ({@code SpotlightIndex}: a module's own description,
    * a fixed line for the other families) and falls back to a short per-kind line in the palette, so an
    * entry built by hand - the pinned {@code dm} command - cannot end up with an empty second line.</p>
    */
   private final String description;
   /**
    * The module family of a {@code MODULE} row, {@code null} for every other family.
    *
    * <p>WHY it is carried by the entry and not looked up from the index when the pills filter: the filter runs
    * over every entry on every keystroke, and resolving the module behind each row would turn that pass into one
    * hash lookup per row. It is also what the filter pills group by, i.e. the row's own attribute, not a
    * property of the list it happens to be in.</p>
    */
   private final Categorys category;
   /** Scratch value written by the palette while ranking this frame's results; never read outside filtering. */
   private int score;
   private boolean active;

   public SpotlightEntry(Kind kind, String id, String label, String detail, LucideIcon icon, String keywords) {
      this(kind, id, label, detail, "", icon, keywords);
   }

   public SpotlightEntry(Kind kind, String id, String label, String detail, String description, LucideIcon icon, String keywords) {
      this(kind, id, label, detail, description, icon, keywords, null);
   }

   public SpotlightEntry(Kind kind, String id, String label, String detail, String description, LucideIcon icon,
      String keywords, Categorys category) {
      this.category = kind == Kind.MODULE ? category : null;
      this.kind = kind;
      this.id = id == null ? "" : id;
      this.label = label == null ? "" : label;
      this.detail = detail == null ? "" : detail;
      this.description = description == null ? "" : description;
      this.lucideIcon = icon;
      this.stateKey = "spotlight." + kind.name() + "." + this.id;
      this.normalizedLabel = SpotlightSearch.normalize(this.label);
      String extra = keywords == null ? "" : keywords;
      this.normalizedKeywords = SpotlightSearch.normalize(this.label + " " + extra + " " + kind.getTag());
   }

   public Kind getKind() {
      return this.kind;
   }

   /** Stable identity of the row: module name, config name, tab index or IRC nickname. */
   public String getId() {
      return this.id;
   }

   public String getLabel() {
      return this.label;
   }

   /** Label plus keywords, normalised: what the fuzzy matcher searches apart from the label itself. */
   public String getNormalizedKeywords() {
      return this.normalizedKeywords;
   }

   public String getNormalizedLabel() {
      return this.normalizedLabel;
   }

   /** Key of this row's hover animation; the label alone can repeat across families. */
   public String getStateKey() {
      return this.stateKey;
   }

   public LucideIcon getIcon() {
      return this.lucideIcon;
   }

   public String getDetail() {
      return this.detail;
   }

   public void setDetail(String detail) {
      this.detail = detail == null ? "" : detail;
   }

   /** The muted second line of the row ("Cargar config local", a module's own description, ...). */
   public String getDescription() {
      return this.description;
   }

   /** The module family of a module row; {@code null} for configs, tabs, users and the pinned DM command. */
   public Categorys getCategory() {
      return this.category;
   }

   /** For modules: whether the module is currently on. Unused by the other families. */
   public boolean isActive() {
      return this.active;
   }

   public void setActive(boolean active) {
      this.active = active;
   }

   public int getScore() {
      return this.score;
   }

   public void setScore(int score) {
      this.score = score;
   }
}