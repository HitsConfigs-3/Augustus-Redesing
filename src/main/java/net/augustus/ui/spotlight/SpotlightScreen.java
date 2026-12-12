package net.augustus.ui.spotlight;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.augustus.Augustus;
import net.augustus.config.ModuleConfigStorage;
import net.augustus.font.FontManager;
import net.augustus.irc.IrcManager;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.ui.AugustusGuiScreen;
import net.augustus.ui.config.ConfigSystemPanel;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.menu.ClientTabContainerScreen;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.utils.render.KawaseBlurEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * The floating command palette: one search field that reaches the modules, the local configs, the redesigned
 * menu's tabs and the people online on the client's IRC, plus an explicit {@code dm <nick> <message>} command.
 *
 * <h3>What it is, in the client's own terms</h3>
 * <p>A {@code GuiScreen} that is <em>not</em> part of the menu stack: it is opened over whatever is on screen
 * (the world, the ClickGUI, the redesigned menu) and, on close, it puts that same screen back, because a palette
 * that leaves the player sitting in the world after a DM would be a shortcut that costs a navigation. Only when
 * it was opened with nothing behind it (in game) does it close to {@code null}, i.e. back into the world.</p>
 *
 * <h3>Material</h3>
 * <p>The panel is a floating glass card: a Kawase blur of the frame behind it, a themed glass sheet over that, an
 * accent bloom outside the silhouette ({@link GlassRenderer#drawSoftShadow}), an interior wash clipped to the
 * panel's own corners ({@link GlassRenderer#drawRadialGlow}, never a scissored rectangle, which would leave square
 * notches outside the radius) and one crystal hairline. The frame is blurred once, at the top of
 * {@link #drawScreen(int, int, float)}, exactly the way {@code ConfigShareImportScreen} does it: invalidating the
 * Kawase cache before anything of this screen has been painted is what stops the panel from sampling its own scrim
 * from the previous frame.</p>
 *
 * <p>Everything inside it is cut from that same material. The rows - hovered, selected or neither - the filter
 * pills, the search well, the chips, the close button, the footer buttons and the "more filters" popover are all
 * one primitive, {@link GlassRenderer#drawRoundedGradientBox} in its full form: a gradient fill, a crystal rim that
 * the primitive derives <em>per edge</em> (bright along the top arc, dimmer along the bottom), the top catchlight,
 * the interior bottom glow and a highlight that follows the cursor. That is what makes a hovered row read as the
 * sheet catching the light instead of a tint painted over it, and it is why the rims and the rules between rows are
 * glass rather than flat hairlines: {@link #drawGlassRule(float, float, float, float, float)} draws the rules as a
 * single sub-pixel hairline that is brightest at its middle and fades to nothing at both ends, so a division never
 * reaches the panel's silhouette and the sheet still reads as one surface.</p>
 *
 * <h3>Theme</h3>
 * <p>Every colour is resolved from {@link UiTheme} once per frame ({@link #resolveTheme()}): the accent and its
 * deep stop, the text ramp, the crystal border (which is also what the ClickGUI's Outline switch turns off), the
 * glass base and the recessed well. The palette therefore follows the theme in use - pick a cyan accent and the
 * palette is cyan, turn the rims off and the palette has none - while the reference drawing keeps deciding the
 * proportions. The look knobs of its own are "Palette Glow", a single factor over every light the palette throws
 * (the bloom, the wash, the marked row's halo, the pill's halo, the primary button's halo), and "Palette Outline", a
 * single factor over every edge it draws (the sheet's silhouette, the field, the pills, the chips, the buttons, the
 * marked row's marker and the rules between rows). Between them the object can be made to glow harder, be flattened,
 * keep its crystal edges or lose every last one of them without touching anything else about the material.</p>
 *
 * <h3>Motion</h3>
 * <p>The palette is animated end to end, because a shortcut that appears as a still image does not feel like one.
 * It arrives from slightly above with its sections fading in the order the eye reads them ({@link #sectionFade}),
 * its rows staggering behind each other ({@link #listReveal()}); it leaves by running that entrance backwards and
 * only then hands the screen back ({@link #closeAndRestore()}, {@link #finishClose()}); the list glides between scroll
 * positions instead of stepping ({@link #scrollDraw}) under a clip; a hovered or selected row, an active pill, a
 * hovered button and an opened popover all cross-fade on the frame clock; a flipped switch pulses where it was
 * flipped; the search field flares when it is typed into; the caret breathes; and the status line fades in and out
 * instead of popping. Every one of those is derived from the frame clock rather than stored per row, so a list
 * that scrolls or refilters can never hand one module's animation to another row.</p>
 *
 * <h3>Scale</h3>
 * <p>Every metric in this file - widths, heights, paddings, radii, font sizes - is authored in the pixels of the
 * reference drawing (see {@link #REFERENCE_WIDTH}) and converted to this client's GUI pixels exactly once per
 * frame, in {@link #px(float)}, from the screen's own width. {@link #PALETTE_UI_SCALE} is the single factor that
 * makes the whole object a little smaller than the reference asks for. Nothing else in the layout is a bare
 * literal, so the palette's size is one constant, its proportions are the reference's, and it holds both at 1080p
 * and on a small window.</p>
 *
 * <h3>Filters</h3>
 * <p>The pill row is the reference's: "Todo" plus the four module families it shows plus "Favorites", each with
 * its count, and a sliders button at the end of the row for the rest of the client's families
 * ({@link #FILTER_LABELS}, {@link #FILTER_CATEGORIES}). A pill filters by module family, "Todo" filters nothing
 * and the popover's last three slots filter by family of result - configs, tabs, IRC users - so everything the
 * palette can reach is reachable by clicking, not only by typing. Favorites are stored by
 * {@link SpotlightFavorites}: a right click on a module row marks it, which is the only gesture the reference's
 * row shapes leave free.</p>
 *
 * <h3>Keys</h3>
 * <p>Typing filters, Up/Down move, Enter runs, Esc closes (or cancels a DM in progress), PageUp/PageDown page the
 * list, the wheel scrolls it, and the mouse can hover, click and flip a module's switch. <b>Tab / Shift+Tab</b>
 * cycle the filter pills. That is a deliberate choice: Left/Right are the text caret's keys in a palette that is
 * always in text-entry mode (there is no "field focus" to leave, the field <em>is</em> the screen), so stealing
 * them for a filter ring would make editing the query impossible; Tab was previously bound to "move the
 * selection down", which is redundant with Down. Up/Down keep moving the result list in every mode. Ctrl+K closes
 * the palette as well: the shortcut that opens it lives in the client's key bus, and that bus is deliberately
 * silenced for this screen (see {@link #keyTyped(char, int)}), so the combo has to be answered here too.</p>
 */
public class SpotlightScreen extends GuiScreen {
   /**
    * How much smaller than the reference drawing the palette is drawn.
    *
    * <p>WHY there is a factor at all: the reference is a 1656 x 950 drawing of a palette that covers about 87%
    * of its own frame - i.e. the size of a window, not of a shortcut. One factor over every authored metric (see
    * {@link #px(float)}) scales the whole object while keeping its proportions, and it is the single knob for
    * "how big is the palette": 1.0 is the reference's own size (89.6% of the canvas wide, which is the 1:1 match
    * asked for), 0.9 lands it at about 80% of the screen's width and height.</p>
    */
   private static final float PALETTE_UI_SCALE = 1.0F;

   /**
    * The reference drawing's own pixel width: the unit every metric below is authored in.
    *
    * <p>WHY the layout is expressed in the reference's pixels instead of GUI pixels: the reference <em>is</em>
    * the specification, so its numbers are copied here verbatim (a 1442 px panel, 58 px rows, ...) and the
    * conversion to this client's GUI pixels happens in exactly one place, {@link #px(float)}, using the screen's
    * own width. That keeps the palette the same fraction of the screen at every resolution and GUI scale - fixed
    * GUI-pixel metrics are what made the previous version a small palette on a big screen and an oversized one
    * on a small screen.</p>
    */
   private static final float REFERENCE_WIDTH = 960.0F;

   /**
    * Reference pixels to GUI pixels for the current screen, recomputed once per frame by {@link #updateScale()}.
    *
    * <p>The initial value is the ratio of the 960 x 540 GUI canvas this file was reimplemented against, so a
    * frame that somehow draws before the first {@code layout()} uses a sane number rather than zero.</p>
    */
   private float uiScale = PALETTE_UI_SCALE * (960.0F / REFERENCE_WIDTH);
   /** The scale the cached font faces were derived at; a resize or a GUI scale change invalidates them. */
   private float faceScale = -1.0F;
   /**
    * The user's own scale, read from the ClickGUI's Palette settings once per frame.
    *
    * <p>WHY it is cached instead of read per {@link #px(float)} call: that method runs several hundred times a
    * frame, and each read crosses into the ClickGui module; one resolve per frame is one read.</p>
    */
   private float userScale = PALETTE_UI_SCALE;
   private float userAnchor = 0.0F;
   /**
    * The player's glass knobs, also resolved once per frame: how opaque the sheet's tint is (0..1), how hard the
    * backdrop behind it is blurred (0..40, the ClickGUI's own blur units) and how round its corners are (reference
    * pixels). They default to the values that are shipped, so a config written before these existed draws the
    * same palette it always did.
    */
   private float userGlass = 1.0F;
   private float userBlur = 18.0F;
   private float userRadius = PANEL_RADIUS;
   /** 0..1 brightness of the cursor spotlight; the palette always carries it. */
   private float spotlightAmount = 1.0F;
   /**
    * Every light the palette throws, as a factor over the authored ones; see {@link PaletteSettings#glow()}.
    *
    * <p>WHY it scales alphas instead of being an alpha itself: the palette glows in five places - the bloom
    * outside its silhouette, the wash inside it, the halo of the marked row, the halo of the active pill and the
    * one under the primary button - and each of those already carries its own alpha, colour and radius. One
    * factor over all of them is what keeps a single object reading as one light.</p>
    */
   private float glowFactor = 1.0F;
   /**
    * Every edge the palette draws, as a factor over the authored ones; see {@link PaletteSettings#outline()}.
    *
    * <p>WHY it is folded into the rim colours instead of into their thickness: the palette's rims are already
    * hairlines - 1 px at the reference scale - so a thinner one would simply stop existing, and a slider that
    * spends its first half rounding a line away is a slider that does nothing visible. Scaling the alpha instead
    * means 0 is exactly "no outline", 100 is exactly the authored edge, and everything between is a dimmer
    * crystal rather than a different geometry.</p>
    *
    * <p>WHY it also owns the rules between rows and the divider before the filter button: a player who asked for
    * a palette without outlines is asking for a palette without lines, and a rule left behind at 0 would be the
    * one division still drawing a box around the list. The rules fade out with the rims because they are drawn
    * from the same material - see {@link #drawGlassRule}.</p>
    */
   private float outlineFactor = 1.0F;
   /**
    * The palette's materials for this frame, resolved from the theme in use by {@link #resolveTheme()}.
    *
    * <p>WHY they are fields and not the reference's literals any more: the palette has to read as the same
    * material as the rest of this client, so each role below is a {@link UiTheme} role - the accent, the text
    * ramp, the crystal border, the glass base - and the values written here are the authored fallbacks used only
    * if a role cannot be resolved (a font load or a config reload mid-frame). The reference drawing still decides
    * the proportions, which live in the constants above; it no longer decides the hues.</p>
    *
    * <p>WHY the accent is read even though the palette has a violet of its own: a palette that kept #6A30F5
    * while the client was set to a cyan preset would be the one screen that ignored the theme. It is now one
    * more surface of the family, and switching the Client Colour re-tints it on the next frame.</p>
    */
   private int paletteAccent = 0xFF6A30F5;
   private int paletteAccentDark = 0xFF471CB3;
   private int paletteBodyTop = 0xFF100E1E;
   private int paletteBodyBottom = 0xFF121125;
   private int paletteWash = 0xFF231C49;
   private int paletteBorder = 0x14FFFFFF;
   private int paletteField = 0xFF141121;
   private int paletteFieldBorder = 0xFF262138;
   private int paletteTextPrimary = 0xFFE3E1EE;
   private int paletteTextSub = 0xFF9695C5;
   private int paletteTextMuted = 0xFF84829E;
   private int paletteTextDim = 0xFF6E6D94;
   private int paletteIcon = 0xFFA9A7C0;
   private int paletteSeparator = 0x14FFFFFF;
   /** The veil of the marked row: light over the sheet with the accent behind it, never a solid plate. */
   private int paletteRowSelected = 0xFFFFFFFF;
   private int paletteRowSelectedBorder = 0xFF7A4BE0;
   private int paletteScrollbar = 0xFF6F33EC;
   private int paletteSwitchOn = 0xFF5421CE;
   private int paletteSwitchOff = 0xFF282537;
   private int paletteBtnGhost = 0xFF161423;
   private int paletteBtnGhostBorder = 0xFF212031;
   private int paletteFooterText = 0xFF8583AD;
   private int paletteFooterNumber = 0xFFB699F5;
   private int paletteChipFill = 0xFF211E33;
   private int paletteChipBorder = 0xFF1D1B2D;
   private int paletteStateChipOff = 0xFF181622;
   private int palettePillIdleBorder = 0xFF2A2440;
   /** Whether the theme's Outline switch is on; when it is off the palette draws no crystal rim at all. */
   private boolean themeOutline = true;
   /** The two switches the palette reads from its own knobs; both are on in the reference and stay on. */
   private final boolean showIcons = true;
   private final boolean showStateChips = true;

   /** The single conversion from the reference's pixel space to this palette's pixel space. */
   private float px(float referencePx) {
      return referencePx * this.uiScale;
   }

   // Panel box, in reference pixels. -----------------------------------------------------------------
   private static final float PANEL_WIDTH = 860.0F;
   private static final float PANEL_MIN_WIDTH = 620.0F;
   private static final float PANEL_SIDE_MARGIN = 50.0F;
   private static final float PANEL_TOP_MARGIN = 24.0F;
   private static final float PANEL_PAD = 21.0F;
   /** Vertical padding of the panel's inner edge: the reference leaves a thin rim top and bottom. */
   private static final float PANEL_PAD_V = 3.0F;
   /**
    * The panel's corner radius: the reference's 28 px.
    *
    * <p>WHY its own constant instead of {@link UiTheme#WINDOW_RADIUS}: the palette is a floating sheet over the
    * whole screen, not a window docked into the ClickGUI's frame, and the reference gives it a visibly rounder
    * silhouette than any of the client's windows. Every nested shape keeps that ratio, so the panel reads as one
    * object instead of a box with unrelated widgets in it.</p>
    */
   private static final float PANEL_RADIUS = 28.0F;
   /** Vertical rhythm between two stacked sections (header / field / pills / list / footer). */
   private static final float SECTION_GAP = 7.0F;
   /**
    * The gap the reference leaves between the filter row and the first result, on top of {@link #SECTION_GAP}.
    *
    * <p>WHY it is not just a bigger SECTION_GAP: the separators of the result list are measured off the reference
    * (first one at 36.7 px under the row above it), and the only spacing that differs from the rest of the stack
    * is this one - the list starts visibly lower than the pills end.</p>
    */
   private static final float LIST_TOP_GAP = 3.0F;

   // Header. ----------------------------------------------------------------------------------------
   private static final float HEADER_HEIGHT = 46.0F;
   /** The puzzle glyph of the header, drawn bare: the reference has no tile behind it. */
   private static final float HEADER_GLYPH = 27.0F;
   private static final float CLOSE_SIZE = 22.0F;
   private static final float CLOSE_RADIUS = 7.0F;

   // Search field. ----------------------------------------------------------------------------------
   private static final float INPUT_HEIGHT = 30.0F;
   private static final float INPUT_RADIUS = 8.5F;
   /** Where the magnifier centres and where the text starts, measured from the well's left edge. */
   private static final float INPUT_ICON_COLUMN = 30.0F;
   private static final float INPUT_ICON_SIZE = 13.5F;
   private static final float CHIP_HEIGHT = 17.0F;
   private static final float CHIP_PAD_X = 8.0F;

   // Filter pills and the ghost button that opens the rest of the filters. ---------------------------
   private static final float PILL_HEIGHT = 26.0F;
   private static final float PILL_GAP = 5.0F;
   /** Wider than the reference's measured 13/15.7: every count in this client is 2-3 digits, where the
    * reference's are one, so the pills would otherwise read tighter than the drawing they copy. */
   private static final float PILL_PAD_X = 12.0F;
   private static final float PILL_ICON_SIZE = 13.5F;
   private static final float PILL_ICON_GAP = 8.0F;
   private static final float PILL_COUNT_GAP = 10.0F;
   private static final float FILTER_BUTTON_SIZE = 26.0F;
   private static final float FILTER_BUTTON_RADIUS = 8.0F;
   /** Gap between the last pill and the divider, and between the divider and the button. */
   private static final float FILTER_DIVIDER_GAP = 12.0F;
   /** The "more filters" popover that button opens. */
   private static final float POPOVER_WIDTH = 190.0F;
   private static final float POPOVER_ROW_HEIGHT = 24.0F;
   private static final float POPOVER_PAD = 5.0F;
   private static final float POPOVER_RADIUS = 11.0F;
   private static final float POPOVER_ICON_COLUMN = 22.0F;
   private static final float POPOVER_ICON_SIZE = 14.0F;

   // Result rows. -----------------------------------------------------------------------------------
   private static final float ROW_HEIGHT = 33.0F;
   private static final float ROW_RADIUS = 9.0F;
   /** Where a row's glyph centres, and where its text block starts, measured from the row's left edge. */
   private static final float ROW_ICON_CENTER = 27.0F;
   private static final float ROW_TEXT_COLUMN = 51.0F;
   /** The reference indents a row's hairline 24 px: less than the text column, so it reads as a list rule. */
   private static final float ROW_SEPARATOR_INSET = 24.0F;
   /**
    * Weight of every rule in the palette, in pixels.
    *
    * <p>WHY sub-pixel and not 1: at the scale this palette is usually drawn at, one pixel of line between two
    * 22 px rows is a visible piece of furniture, and the player asked for the dividers to be thinner. A 0.75 px
    * line is still drawn by the same SDF primitive as everything else in here, which anti-aliases its sub-pixel
    * coverage, so it lands as a fine crisp hairline instead of either a seam or a gap.</p>
    */
   private static final float RULE_THICKNESS = 0.75F;
   /**
    * Alpha of a rule at its centre; the ends fade to nothing from there.
    *
    * <p>WHY it is higher than the 22 the old lit line carried: the fade spends half of that number on the way to
    * each end, so a peak of 22 would leave the average rule at two thirds of its old weight and the list would
    * lose its rows altogether. 32 at the centre, fading outwards, is a rule the eye still finds and the eye no
    * longer trips over.</p>
    */
   private static final float RULE_PEAK_ALPHA = 32.0F;
   private static final float ROW_ICON_SIZE = 17.0F;
   /** Bigger than the reference's 14: the list's scrollbar rides beside it, and a switch that reaches further
    * left leaves the thumb a band of its own instead of sharing the row's right edge. */
   private static final float ROW_RIGHT_PAD = 22.0F;
   /** The accent rail of the selected row: a rounded bar inset from its left edge. */
   private static final float ROW_RAIL_WIDTH = 3.0F;
   private static final float ROW_RAIL_INSET = 5.0F;
   private static final float SWITCH_WIDTH = 34.0F;
   private static final float SWITCH_HEIGHT = 19.0F;
   private static final float SWITCH_KNOB_PAD = 3.0F;
   /** The ON/OFF word's chip, left of the switch. */
   private static final float STATE_CHIP_HEIGHT = 13.0F;
   private static final float STATE_CHIP_GAP = 8.0F;
   /**
    * The list's own scrollbar. It is held off the rows' right-hand controls by a couple of reference pixels, so
    * the thumb never touches a switch's outline, and its own band sits fully inside the panel.
    */
   private static final float SCROLLBAR_WIDTH = 5.0F;
   private static final float SCROLLBAR_RIGHT_PAD = 5.0F;
   /**
    * The lane the scrollbar lives in, reserved on the right of every row.
    *
    * <p>WHY the rows stop short instead of the bar pushing further out: the previous version drew the rows across
    * the panel's full inner width and the bar on their last few pixels, so the thumb sat on the switches' own edge
    * and read as part of the row. Reserving a lane means the row plate, the ON/OFF chip, the switch and the
    * hairline all end before the bar begins, and the clearance survives any Palette Size.
    */
   private static final float ROW_RIGHT_GUTTER = 18.0F;

   // Footer: one line of counts on the left, two buttons on the right. ------------------------------
   private static final float FOOTER_HEIGHT = 34.0F;
   private static final float FOOTER_BUTTON_HEIGHT = 26.0F;
   private static final float FOOTER_BUTTON_RADIUS = 13.0F;
   private static final float FOOTER_BUTTON_PAD_X = 12.0F;
   private static final float FOOTER_BUTTON_ICON_SIZE = 13.0F;
   private static final float FOOTER_BUTTON_GAP = 8.0F;
   private static final float FOOTER_ICON_TEXT_GAP = 7.0F;

   private static final float DM_BODY_HEIGHT = 30.0F;
   /** Height reserved for the "nothing found / start typing" line when the list is empty. */
   private static final float EMPTY_HEIGHT = 46.0F;
   private static final float MIN_LIST_LINE_GAP = 2.0F;

   // Typography, in reference pixels. --------------------------------------------------------------
   private static final float FONT_TITLE = 16.5F;
   private static final float FONT_SUBTITLE = 10.5F;
   private static final float FONT_INPUT = 12.0F;
   private static final float FONT_LABEL = 15.0F;
   private static final float FONT_DESC = 10.0F;
   private static final float FONT_PILL = 10.5F;
   private static final float FONT_CAPTION = 11.0F;
   /** The ON/OFF word inside its capsule, one step smaller than the caption it sits next to. */
   private static final float FONT_STATE = 9.5F;

   // ---------------------------------------------------------------------------------------------
   // How much of the client the palette lists at once.
   //
   // WHY nine and not the reference's twelve: a palette is a shortcut, not a page. At twelve rows the sheet
   // covered more than half of a 1080p frame and read as a window the player had to navigate, which is the
   // opposite of what a Ctrl+K palette is for; the list scrolls, the wheel is one notch away, and the counts in
   // the pills and the footer still report the whole client. The chrome above and below the list is authored
   // tight for the same reason (see the block metrics further down).
   // ---------------------------------------------------------------------------------------------
   private static final int MAX_VISIBLE_ROWS = 9;
   /** Even on a short scaled screen three rows are worth opening the palette for. */
   private static final int MIN_VISIBLE_ROWS = 3;
   /** Ceiling on the rows the palette holds at once: the whole client fits well inside it. */
   private static final int MAX_RESULTS = 256;
   private static final int MAX_INPUT_LENGTH = 160;
   private static final String PLACEHOLDER = "Buscar módulos, configs, tabs, usuarios de IRC...";
   private static final String HEADER_TITLE = "Módulos";
   private static final String HEADER_SUBTITLE = "Gestiona los módulos de tu cliente";
   private static final String SHORTCUT_CHIP = "Ctrl + K";
   private static final String FOOTER_REFRESH = "Recargar";
   private static final String FOOTER_APPLY = "Aplicar";
   private static final long STATUS_DURATION_MS = 4_000L;
   private static final String DM_PREFIX = "dm ";

   /**
    * The filter slots, in the order the reference draws them.
    *
    * <p>The first {@link #PILL_SLOTS} are the pills of the filter row (the reference's own six); everything from
    * there on is reachable through the sliders button at the end of that row, which is what keeps the palette
    * sincere: the client has nine module families and four result families, and hiding the ones the reference
    * did not happen to show would have made them search-only.</p>
    *
    * <p>A slot filters by exactly one of three things, and the three arrays below are parallel to
    * {@link #FILTER_LABELS}: a module family ({@link #FILTER_CATEGORIES}), the favorites store
    * ({@link #SLOT_FAVORITES}, no category and no kind) or one of the other families of results
    * ({@link #FILTER_KINDS}). Slot 0 is "all of it", i.e. no filter at all.</p>
    */
   private static final int SLOT_ALL = 0;
   private static final int SLOT_FAVORITES = 5;
   /** The three slots that filter by family of result rather than by module family. */
   private static final int SLOT_CONFIGS = 11;
   private static final int SLOT_TABS = 12;
   private static final int SLOT_USERS = 13;
   private static final int PILL_SLOTS = 6;
   private static final int FILTER_SLOTS = 14;
   private static final String[] FILTER_LABELS = {
      "Todo", "Combat", "Visuals", "Movement", "Misc", "Favorites",
      "Legit", "Latency", "Player", "World", "Fun", "Configs", "Tabs", "IRC"
   };
   private static final LucideIcon[] FILTER_ICONS = {
      LucideIcon.EYE, LucideIcon.SHIELD, LucideIcon.SPARKLES, LucideIcon.TOOL, LucideIcon.BOX, LucideIcon.STAR,
      LucideIcon.CROSSHAIR, LucideIcon.ACTIVITY, LucideIcon.USER, LucideIcon.GLOBE, LucideIcon.SPARKLES,
      LucideIcon.FILE_TEXT, LucideIcon.COMPACT_LIST, LucideIcon.USERS_GROUP
   };
   private static final Categorys[] FILTER_CATEGORIES = {
      null, Categorys.COMBAT, Categorys.RENDER, Categorys.MOVEMENT, Categorys.MISC, null,
      Categorys.LEGIT, Categorys.LATENCY, Categorys.PLAYER, Categorys.WORLD, Categorys.FUN, null, null, null
   };
   private static final SpotlightEntry.Kind[] FILTER_KINDS = {
      null, null, null, null, null, null, null, null, null, null, null,
      SpotlightEntry.Kind.CONFIG, SpotlightEntry.Kind.TAB, SpotlightEntry.Kind.USER
   };

   private static final Comparator<SpotlightEntry> RANKING = new Comparator<SpotlightEntry>() {
      @Override
      public int compare(SpotlightEntry a, SpotlightEntry b) {
         int byScore = Integer.compare(b.getScore(), a.getScore());
         if (byScore != 0) {
            return byScore;
         }
         int byKind = a.getKind().ordinal() - b.getKind().ordinal();
         if (byKind != 0) {
            return byKind;
         }
         return a.getLabel().compareToIgnoreCase(b.getLabel());
      }
   };

   // ---------------------------------------------------------------------------------------------
   // Typography
   //
   // WHY they are derived once and cached in static fields: InterFontUtil.deriveSize() builds a new SDF-backed
   // face (and re-loads an AWT font per instance), which is far too expensive to run per frame, and the sizes
   // depend on nothing but PALETTE_UI_SCALE. They are resolved lazily rather than in a static initialiser
   // because FontManager.initFonts() has not necessarily run when this class is first loaded: a static final
   // would capture null forever, a null-checked cache simply resolves on the first frame that can.
   // ---------------------------------------------------------------------------------------------
   private static InterFontUtil faceTitle;
   private static InterFontUtil faceSubtitle;
   private static InterFontUtil faceInput;
   private static InterFontUtil faceLabel;
   private static InterFontUtil faceDesc;
   private static InterFontUtil facePill;
   private static InterFontUtil faceCaption;
   private static InterFontUtil faceState;

   private void ensureFaces() {
      if (FontManager.interSemiBold == null) {
         // Nothing can be derived before the font manager has loaded; the next frame tries again.
         return;
      }
      // One set of faces per scale: the layout is proportional to the screen (see PALETTE_UI_SCALE), so a
      // resize, a GUI scale change or a fullscreen toggle invalidates every derived size at once. Deriving is
      // far too expensive to run per frame, hence the cache, and cheap enough to run on the frames where the
      // canvas actually changed.
      float scale = this.uiScale;
      if (Math.abs(scale - this.faceScale) < 0.0005F) {
         return;
      }
      faceLabel = FontManager.interSemiBold.deriveSize(px(FONT_LABEL));
      facePill = FontManager.interSemiBold.deriveSize(px(FONT_PILL));
      faceCaption = FontManager.interSemiBold.deriveSize(px(FONT_CAPTION));
      faceState = FontManager.interSemiBold.deriveSize(px(FONT_STATE));
      // A missing base weight (a partial font load, a future atlas change) degrades that one line of text to the
      // label face instead of leaving a null behind, so no caller needs a null check to stay readable.
      faceTitle = FontManager.interSemiBoldLarge != null
         ? FontManager.interSemiBoldLarge.deriveSize(px(FONT_TITLE)) : faceLabel;
      faceSubtitle = FontManager.interRegular != null
         ? FontManager.interRegular.deriveSize(px(FONT_SUBTITLE)) : faceLabel;
      faceDesc = FontManager.interRegular != null
         ? FontManager.interRegular.deriveSize(px(FONT_DESC)) : faceLabel;
      faceInput = FontManager.interMedium != null
         ? FontManager.interMedium.deriveSize(px(FONT_INPUT)) : faceLabel;
      this.faceScale = scale;
   }

   /**
    * Recomputes {@link #uiScale} from the screen the palette is currently on, and picks up the player's own
    * palette settings from the ClickGUI.
    *
    * <p>WHY the width and not the height decides the scale: the reference's own aspect (1656 x 950) is close to
    * 16:9 but not equal to it, and a palette whose type size followed the height would grow on a tall window
    * where the reference would have stayed the same width. Width is what the panel's own width is derived from,
    * so one factor keeps the panel and its contents in proportion on every aspect.</p>
    *
    * <p>WHY the ClickGUI's settings are read here and not in {@link #layout()}: this is the one place that runs
    * before anything is measured or drawn, so a slider the player is dragging is honoured by the same frame's
    * metrics and by its draw - there is no frame where the panel is drawn to a size it has already stopped
    * being.</p>
    */
   private void updateScale() {
      float screenWidth = this.width > 0 ? (float) this.width : 960.0F;
      // The player's knobs: how big the palette is, where it sits, and the five that make a sheet read as glass -
      // its tint opacity, the blur of what is behind it, the cursor light, the corner radius and how hard it
      // glows. Read, not cached across frames: dragging the slider in the ClickGUI has to change the next
      // frame's palette.
      this.userScale = (float)PaletteSettings.scale() * PALETTE_UI_SCALE;
      this.userAnchor = (float)PaletteSettings.anchor();
      this.userGlass = PaletteSettings.glass();
      this.userBlur = PaletteSettings.blur();
      this.spotlightAmount = PaletteSettings.spotlight();
      this.userRadius = PaletteSettings.radius();
      this.glowFactor = PaletteSettings.glow();
      this.outlineFactor = PaletteSettings.outline();
      this.uiScale = this.userScale * (screenWidth / REFERENCE_WIDTH);
      this.resolveTheme();
   }

   /**
    * Resolves every material of the palette from the theme in use, once per frame.
    *
    * <p>WHY the palette follows the theme at all: it is a screen of this client, and the client's accent, its
    * text ramp and its crystal border are the three things a player changes when they want the UI to be theirs.
    * A palette pinned to its reference violet would be the one surface that ignored that - and it would look like
    * a different client pasted over the game. Everything below is therefore a {@link UiTheme} role; what the
    * reference still decides is proportion (see the metrics block), not hue.</p>
    *
    * <p>WHY every role is re-derived instead of being cached on first use: the accent, the glass darkness, the
    * glass opacity and the Outline switch can all be dragged in the ClickGUI while the palette is open. One pass
    * of a dozen cheap reads per frame is what makes those changes land on the frame after the drag.</p>
    */
   private void resolveTheme() {
      this.paletteAccent = UiTheme.accentColor();
      this.paletteAccentDark = UiTheme.accentDeep();
      int accentLift = UiTheme.lerpArgb(this.paletteAccent, 0xFFFFFFFF, 0.30F);

      // The sheet is the same dark glass the redesigned menu's cards are cut from, pulled a step towards the
      // accent: that is what keeps the palette violet on a violet theme and cyan on a cyan one, without pinning a
      // hue of its own.
      this.paletteBodyTop = UiTheme.lerpArgb(UiTheme.menuGlassRgb(0.062F), this.paletteAccent, 0.07F);
      this.paletteBodyBottom = UiTheme.lerpArgb(UiTheme.menuGlassRgb(0.044F), this.paletteAccent, 0.045F);
      this.paletteWash = UiTheme.lerpArgb(this.paletteAccent, this.paletteBodyBottom, 0.42F);

      // One hairline, and it is the theme's: a crystal edge is a translucent white lifted towards the accent, so
      // the switch that turns rims off in the ClickGUI turns this one off too. The palette keeps a token edge
      // faint enough to still be a silhouette, which is exactly what "no rims" means everywhere else in here.
      int themeBorder = UiTheme.glassBorderColor();
      this.themeOutline = themeBorder != 0;
      this.paletteBorder = this.themeOutline ? themeBorder : 0x0AFFFFFF;
      this.palettePillIdleBorder = UiTheme.lerpArgb(
         this.themeOutline ? themeBorder : 0x16FFFFFF, this.paletteAccent, 0.16F);
      // The rules between rows are light, not dark: on a glass sheet a dark 1 px line reads as a seam between two
      // panes, where a lit one is the crystal edge the rest of the client separates list items with.
      this.paletteSeparator = 0x18FFFFFF;

      // The recessed search well: the deepest glass the theme has, because it is the one control you type into.
      this.paletteField = UiTheme.lerpArgb(
         UiTheme.glassBaseRgb(Math.min(1.0F, UiTheme.glassDarkness() + 0.14F)), 0xFF000000, 0.20F);
      this.paletteFieldBorder = UiTheme.lerpArgb(this.palettePillIdleBorder, this.paletteAccent, 0.40F);

      // Text is the theme's own ramp, so a player who set a warmer text colour gets it in the palette too.
      this.paletteTextPrimary = UiTheme.primaryTextColor();
      this.paletteTextSub = UiTheme.secondaryTextColor();
      this.paletteTextMuted = UiTheme.mutedTextColor();
      this.paletteTextDim = UiTheme.lerpArgb(this.paletteTextMuted, this.paletteBodyTop, 0.30F);
      this.paletteIcon = UiTheme.lerpArgb(this.paletteTextSub, 0xFFFFFFFF, 0.12F);
      this.paletteFooterText = this.paletteTextMuted;
      this.paletteFooterNumber = UiTheme.lerpArgb(this.paletteAccent, 0xFFFFFFFF, 0.55F);

      // The marked row: a lit veil with the accent behind it, never a solid plate. The hue is the theme's, and the
      // drawing code below mixes it towards white as it lifts, which is what makes the row read as glass.
      this.paletteRowSelected = UiTheme.lerpArgb(0xFFFFFFFF, this.paletteAccent, 0.34F);
      this.paletteRowSelectedBorder = accentLift;
      this.paletteScrollbar = UiTheme.lerpArgb(this.paletteAccent, 0xFFFFFFFF, 0.12F);
      this.paletteSwitchOn = UiTheme.lerpArgb(this.paletteAccent, this.paletteAccentDark, 0.45F);
      this.paletteSwitchOff = UiTheme.lerpArgb(
         UiTheme.glassBaseRgb(Math.min(1.0F, UiTheme.glassDarkness())), 0xFFFFFFFF, 0.10F);
      this.paletteBtnGhost = UiTheme.lerpArgb(this.paletteBodyTop, 0xFFFFFFFF, 0.05F);
      this.paletteBtnGhostBorder = this.palettePillIdleBorder;
      this.paletteChipFill = UiTheme.lerpArgb(this.paletteBodyTop, 0xFFFFFFFF, 0.07F);
      this.paletteChipBorder = this.palettePillIdleBorder;
      this.paletteStateChipOff = UiTheme.lerpArgb(this.paletteBodyBottom, 0xFFFFFFFF, 0.04F);
   }

   /** The panel's corner radius, in this frame's pixels. */
   private float panelRadius() {
      return px(this.userRadius);
   }

   /** True while the cursor spotlight is on and bright enough to be worth a draw call. */
   private float spotlightAlpha(float alpha, float gain) {
      return this.spotlightAmount * gain * alpha;
   }

   /**
    * The colour a rim is drawn at: the rim's own colour with its alpha scaled by the "Palette Outline" knob.
    *
    * <p>WHY every rim goes through one method: the palette has fourteen surfaces that carry an edge - the sheet,
    * the close button, the field well, the shortcut chip, the pills in both states, the filter button, the
    * popover and its rows, the result rows, the switch tracks, the footer buttons and the state chips - and they
    * are drawn by three different primitive overloads. Asking each call site to remember the knob is how one of
    * them ends up still outlined at 0, so the knob is applied in the single place they all pass through.</p>
    *
    * <p>WHY the reference value short-circuits: at 100% the method returns its argument untouched, so the shipped
    * palette draws byte-identical colours to the one that had no knob at all.</p>
    */
   private int rim(int argb) {
      if (this.outlineFactor >= 0.995F) {
         return argb;
      }
      return UiTheme.scaleAlpha(argb, this.outlineFactor);
   }

   /**
    * The horizontal room a pill spends on its glyph, zero when the player turned icons off.
    *
    * <p>WHY the layout asks instead of the draw: the pills are laid out from their text widths, so hiding the
    * glyph without removing its column would leave a gap where the icon used to be - the exact "a column is
    * missing" look a hidden element must not have.</p>
    */
   private float pillIconBlock() {
      return this.showIcons ? px(PILL_ICON_SIZE) : 0.0F;
   }

   /** The screen the palette was opened over; restored on close. {@code null} when there was none. */
   private final GuiScreen previousScreen;
   private final SpotlightIndex index = new SpotlightIndex();
   private final List<SpotlightEntry> results = new ArrayList<SpotlightEntry>();
   /** Per-slot counts of the whole index, independent of the query. Slot 0 holds the total. */
   private final int[] filterCounts = new int[FILTER_SLOTS];
   /** Pill geometry for every slot, computed in {@link #layout()} and reused by the click handler. */
   private final float[] pillX = new float[FILTER_SLOTS];
   private final float[] pillWidth = new float[FILTER_SLOTS];
   /** Geometry of the ghost "more filters" button and of the popover behind it, computed in {@link #layout()}. */
   private float filterButtonX;
   private float filterButtonY;
   private float popoverX;
   private float popoverY;
   private float popoverWidth;
   private float popoverHeight;
   private boolean popoverOpen;
   /** Geometry of the footer's two buttons, computed in {@link #layout()}. */
   private float footerButtonY;
   private float refreshButtonX;
   private float refreshButtonWidth;
   private float applyButtonX;
   private float applyButtonWidth;
   /** Geometry of the list's scrollbar, shared by the draw and by nothing else. */
   private float scrollTrackX;
   private float scrollThumbY;
   private float scrollThumbHeight;

   private String buffer = "";
   private int caret;
   /** Non-null while the palette is composing a direct message to that nickname. */
   private String dmTarget;
   /** Index into {@link #FILTER_LABELS}; 0 means "every family". */
   private int filterIndex;
   /** How many modules of the whole client are on, for the footer's "N activos". */
   private int activeModules;
   /** How many modules the index holds, for the footer's "N módulos en total". */
   private int totalModules;
   private int selectedIndex;
   /** Logical (integer) scroll position, i.e. the first visible row: what the keys and the hit test move. */
   private int scrollOffset;
   /**
    * Where the list is actually drawn, in rows, as a float.
    *
    * <p>WHY the drawn position is not the logical one: a wheel notch lands on whole rows, and drawing at that
    * integer makes the list jump. This value follows {@link #scrollOffset} with the frame clock (see
    * {@link UiAnimation#smooth(float, float, float)}), so a notch glides over ~120 ms while the selection, the
    * wheel clamp and the hit test keep talking in whole rows. Nothing else reads it, and it is clamped to the same
    * range as the logical position, so it can never run past either end of the list.</p>
    */
   private float scrollDraw;
   private int rowCapacity = MAX_VISIBLE_ROWS;
   private int hoveredRow = -1;
   private int lastMouseX = -1;
   private int lastMouseY = -1;
   private float openAmount;
   /**
    * 1 while the palette is open, animated down to 0 while it is closing; the screen is only given back when it
    * reaches the bottom (see {@link #finishClose()}).
    *
    * <p>WHY the screen is not swapped on the same frame as the close: {@code Minecraft#displayGuiScreen} replaces
    * the current screen immediately, so an exit animation on a screen that is already gone has nothing to draw.
    * The palette therefore stays current, plays its reverse entrance (fade, lift, and its sections folding back in
    * the reverse order they appeared), and only then restores the screen it was opened over - which is what makes
    * Esc and Ctrl+K feel like the palette withdrew instead of blinking out.</p>
    */
   private float closeAmount = 1.0F;
   private boolean closing;
   /** Frame-clock value of the last keystroke, so the field can flash its accent ring while the player types. */
   private long lastKeystrokeNanos;
   /** Frame-clock value of the moment the current results were revealed, for the list's staggered entrance. */
   private long listRevealNanos;
   private String statusMessage;
   private long statusUntilMs;
   /** Frame-clock value of the last module toggle, so the row's switch can pulse where the click happened. */
   private long lastToggleNanos = -1000000000L;
   private String lastToggleKey;
   /** Frame-clock value of the last scroll, so the scrollbar can show itself while the list is moving. */
   private long lastScrollNanos;
   /**
    * False until the first frame has been drawn.
    *
    * <p>WHY: the click that opens the palette is not fully consumed by the opener. {@code Minecraft#runTick}
    * posts the key event to the client bus (which opens this screen) and then, further down the same iteration,
    * calls {@code currentScreen.handleKeyboardInput()} - now this screen - with the very same Ctrl+K. Without
    * this flag the open and the "Ctrl+K closes" branch below would run inside one tick and the palette would
    * flash for a frame at most. No real key press can precede the first drawn frame, so dropping input until
    * then is exact rather than a timing guess.</p>
    */
   private boolean inputArmed;

   // Layout, recomputed every frame and reused by the input handlers.
   private float panelX;
   private float panelY;
   private float panelWidth;
   private float panelHeight;
   private float headerY;
   private float closeX;
   private float closeY;
   private float inputX;
   private float inputY;
   private float inputWidth;
   private float pillsY;
   private float listX;
   private float listY;
   private float listWidth;
   private float listHeight;
   private float footerY;

   public SpotlightScreen() {
      this(currentScreenOrNull());
   }

   public SpotlightScreen(GuiScreen previous) {
      super();
      // A palette opened over a palette would restore itself forever; that is the one previous screen that is
      // never remembered.
      this.previousScreen = previous instanceof SpotlightScreen ? null : previous;
   }

   private static GuiScreen currentScreenOrNull() {
      Minecraft mc = Minecraft.getMinecraft();
      return mc == null ? null : mc.currentScreen;
   }

   // ---------------------------------------------------------------------------------------------
   // Entry points used by the shortcut
   // ---------------------------------------------------------------------------------------------

   /** Opens the palette over whatever is on screen, or closes it if it is already open. */
   public static void toggle() {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null) {
         return;
      }
      if (mc.currentScreen instanceof SpotlightScreen) {
         ((SpotlightScreen) mc.currentScreen).closeAndRestore();
      } else {
         mc.displayGuiScreen(new SpotlightScreen(mc.currentScreen));
      }
   }

   /** True while the palette is the screen on top. */
   public static boolean isOpen() {
      Minecraft mc = Minecraft.getMinecraft();
      return mc != null && mc.currentScreen instanceof SpotlightScreen;
   }

   // ---------------------------------------------------------------------------------------------
   // Screen lifecycle
   // ---------------------------------------------------------------------------------------------

   @Override
   public void initGui() {
      super.initGui();
      // Typing in the palette must not also drive the client's module hotkeys: the same escape hatch the
      // ClickGUI and the tabbed menu take.
      NO_TOGGLE_SCREENS.add(this);
      Keyboard.enableRepeatEvents(true);
      ensureFaces();
      this.index.rebuild();
      this.refreshResults();
      this.layout();
   }

   @Override
   public void onGuiClosed() {
      NO_TOGGLE_SCREENS.remove(this);
      Keyboard.enableRepeatEvents(false);
      super.onGuiClosed();
   }

   /** A palette is an overlay, not a pause menu: the game keeps running behind it. */
   @Override
   public boolean doesGuiPauseGame() {
      return false;
   }

   /**
    * Asks the palette to leave: it plays its exit and hands the screen back when that has finished.
    *
    * <p>WHY this does not swap the screen itself any more: {@code displayGuiScreen} replaces the current screen
    * on the spot, so a screen that closed "with an animation" would simply never be drawn again. The palette
    * therefore stays on top, fades and lifts, and only then restores what it was opened over - the same order the
    * eye expects from a sheet that withdrew. Calling this twice (a key and a click in one tick) is a no-op because
    * the second call finds {@link #closing} already set.</p>
    */
   public void closeAndRestore() {
      if (this.closing) {
         return;
      }
      this.closing = true;
      // The exit is deliberately unhurried (the clock walking closeAmount down in drawScreen is what times it, and
      // it runs at 12 rather than the entrance's 16): it has to be felt without being waited for, and the reverse
      // entrance the player sees is what has to be legible. The reverse entrance starts from wherever the arrival
      // had got to, so closing during the entrance is smooth rather than a flash to full opacity followed by a
      // fade.
      this.closeAmount = Math.min(this.closeAmount, Math.max(0.35F, this.openAmount));
   }

   /** Restores the screen the palette was opened over. Runs once, when the exit animation has reached the end. */
   private void finishClose() {
      if (!this.closing) {
         return;
      }
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null) {
         return;
      }
      // Guard against a close that is being finished after something else already moved the player on (a config
      // loaded from the palette, a tab opened from it): only a palette that is still on top gets to choose the
      // next screen.
      if (mc.currentScreen != this) {
         return;
      }
      GuiScreen previous = this.previousScreen;
      if (previous != null && previous != this) {
         mc.displayGuiScreen(previous);
      } else {
         mc.displayGuiScreen((GuiScreen) null);
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Index and filtering
   // ---------------------------------------------------------------------------------------------

   /**
    * Refilters the index into {@link #results} for the current input <em>and</em> the current filter pill.
    * Called on every text change, on every filter change and on every DM-mode transition; the index itself is
    * only rebuilt in {@code initGui} or after an action changed the client's state.
    */
   private void refreshResults() {
      this.results.clear();
      this.hoveredRow = -1;
      this.recount();
      if (this.dmTarget != null) {
         // Composing a DM: the panel shrinks to the field plus one hint line, nothing to search.
         this.selectedIndex = 0;
         this.scrollOffset = 0;
         this.layout();
         return;
      }

      SpotlightEntry command = this.buildDmCommandEntry();
      String query = SpotlightSearch.normalize(this.buffer);
      List<SpotlightEntry> matches = new ArrayList<SpotlightEntry>();

      for (SpotlightEntry entry : this.index.entries()) {
         // The filter is applied before matching, so the counters and the list always agree on what the user is
         // looking at. Doing it after the scoring would rank rows the palette is about to hide.
         if (!matchesSlot(this.filterIndex, entry)) {
            continue;
         }
         if (query.isEmpty()) {
            matches.add(entry);
            continue;
         }
         int onLabel = SpotlightSearch.score(query, entry.getNormalizedLabel());
         int onKeywords = SpotlightSearch.score(query, entry.getNormalizedKeywords());
         int best = onLabel;
         if (onKeywords != SpotlightSearch.NO_MATCH) {
            // A hit that only exists in the keywords ranks below the same hit on the label itself.
            best = Math.max(best, onKeywords - 40);
         }
         if (best != SpotlightSearch.NO_MATCH) {
            entry.setScore(best);
            matches.add(entry);
         }
      }
      if (!query.isEmpty()) {
         Collections.sort(matches, RANKING);
      }

      if (command != null) {
         // Pinned above the filter, deliberately: "dm <nick> <texto>" is an instruction the user is halfway
         // through writing, not a match. Hiding it because the active pill says "Configs" would break the
         // command that is in the field at that very moment.
         this.results.add(command);
      }
      this.results.addAll(matches);
      if (this.results.size() > MAX_RESULTS) {
         this.results.subList(MAX_RESULTS, this.results.size()).clear();
      }
      // The list that is about to be drawn starts arriving now: the rows read this timestamp to stagger
      // themselves in (see listReveal), which is what makes typing feel like a list reacting rather than the
      // whole palette repainting on every keystroke.
      this.listRevealNanos = System.nanoTime();
      this.selectedIndex = this.results.isEmpty() ? 0 : Math.min(this.selectedIndex, this.results.size() - 1);
      this.scrollOffset = 0;
      this.layout();
   }

   /**
    * Counts the families and the toggled modules of the whole index.
    *
    * <p>WHY it is recomputed with the results instead of per frame: the pills and the footer read these five
    * numbers every frame, and walking the index there would be a full pass over every module for a value that
    * only changes when the palette filters or when a module is toggled - both of which already go through
    * {@link #refreshResults()}.</p>
    */
   private void recount() {
      for (int i = 0; i < FILTER_SLOTS; i++) {
         this.filterCounts[i] = 0;
      }
      int active = 0;
      int modules = 0;
      for (SpotlightEntry entry : this.index.entries()) {
         // Slot 0 is the inventory: every row the palette can reach, whatever family it belongs to. Every other
         // slot asks the very same question the filter asks, which is what makes a pill's number and the list it
         // opens agree without a second definition of "belongs here" that could drift.
         this.filterCounts[SLOT_ALL]++;
         for (int slot = 1; slot < FILTER_SLOTS; slot++) {
            if (matchesSlot(slot, entry)) {
               this.filterCounts[slot]++;
            }
         }
         if (entry.getKind() == SpotlightEntry.Kind.MODULE) {
            modules++;
            if (entry.isActive()) {
               active++;
            }
         }
      }
      this.activeModules = active;
      this.totalModules = modules;
   }

   /**
    * Whether an entry belongs to a filter slot.
    *
    * <p>A slot is one of three things, in the order they are tested: "everything" (slot 0), the favorites store,
    * a module family, or one of the other result families. A module is never in a family slot of a config and a
    * config is never in a module family's slot, so a config can only appear under "Todo" and under "Configs" -
    * which is what the reference's pill row says when the query is empty.</p>
    */
   private static boolean matchesSlot(int slot, SpotlightEntry entry) {
      if (slot <= SLOT_ALL || slot >= FILTER_SLOTS) {
         return true;
      }
      if (slot == SLOT_FAVORITES) {
         return entry.getKind() == SpotlightEntry.Kind.MODULE && SpotlightFavorites.isFavorite(entry.getId());
      }
      Categorys category = FILTER_CATEGORIES[slot];
      if (category != null) {
         return entry.getKind() == SpotlightEntry.Kind.MODULE && entry.getCategory() == category;
      }
      SpotlightEntry.Kind kind = FILTER_KINDS[slot];
      return kind != null && entry.getKind() == kind;
   }

   /**
    * The explicit {@code dm <nick> <message>} command typed straight into the field.
    *
    * <p>It is built from the raw buffer (not from the index) and pinned to the top of the results, because it is
    * not a match: it is an instruction the user is halfway through writing, and once it is complete Enter has to
    * send it rather than pick whatever row happened to score highest.</p>
    */
   private SpotlightEntry buildDmCommandEntry() {
      String text = this.buffer.trim();
      if (text.length() <= DM_PREFIX.length() || !text.regionMatches(true, 0, DM_PREFIX, 0, DM_PREFIX.length())) {
         return null;
      }
      String rest = text.substring(DM_PREFIX.length()).trim();
      int split = rest.indexOf(' ');
      if (split <= 0) {
         return null;
      }
      String nick = rest.substring(0, split).trim();
      String message = rest.substring(split + 1).trim();
      if (nick.isEmpty() || message.isEmpty()) {
         return null;
      }
      return new SpotlightEntry(
         SpotlightEntry.Kind.DM,
         nick,
         nick,
         message,
         "Enviar un mensaje privado ahora",
         LucideIcon.USERS_GROUP,
         nick + " dm mensaje privado enviar"
      );
   }

   /** Moves the filter pill, keeping the selection at the top of the new list. */
   private void setFilter(int slot) {
      int next = Math.max(0, Math.min(FILTER_SLOTS - 1, slot));
      if (next == this.filterIndex) {
         return;
      }
      this.filterIndex = next;
      this.selectedIndex = 0;
      this.scrollOffset = 0;
      this.refreshResults();
   }

   // ---------------------------------------------------------------------------------------------
   // Layout
   // ---------------------------------------------------------------------------------------------

   private void layout() {
      float screenWidth = this.width <= 0 ? 960.0F : (float) this.width;
      float screenHeight = this.height <= 0 ? 540.0F : (float) this.height;

      // The panel is the reference's width, shrunk by the palette's own scale and by the player's panel-only
      // multiplier, and never wider than the screen minus its side margins; the second clamp only bites on a
      // canvas narrower than the reference's.
      float panelWidthReference = PANEL_WIDTH;
      this.panelWidth = Math.min(px(panelWidthReference), screenWidth - px(PANEL_SIDE_MARGIN));
      this.panelWidth = Math.max(Math.min(px(PANEL_MIN_WIDTH), screenWidth - px(16.0F)), this.panelWidth);

      // The section stack is walked once: every block below contributes its own height, so adding or removing
      // a section (the pills vanish in DM mode) cannot leave the panel's height disagreeing with its contents.
      float headerBlock = px(HEADER_HEIGHT) + px(SECTION_GAP);
      float inputBlock = px(INPUT_HEIGHT) + px(SECTION_GAP);
      float pillsBlock = this.dmTarget == null ? px(PILL_HEIGHT) + px(SECTION_GAP) : 0.0F;
      float footerBlock = px(SECTION_GAP) + px(FOOTER_HEIGHT);
      float chrome = px(PANEL_PAD_V) * 2.0F + headerBlock + inputBlock + pillsBlock + footerBlock
         + (this.dmTarget == null ? px(LIST_TOP_GAP) : 0.0F);

      int capacity = (int)((screenHeight - px(PANEL_TOP_MARGIN) * 2.0F - chrome) / px(ROW_HEIGHT));
      capacity = Math.max(MIN_VISIBLE_ROWS, Math.min(MAX_VISIBLE_ROWS, capacity));

      int rows = this.results.isEmpty() || this.dmTarget != null
         ? 0
         : Math.min(this.results.size(), capacity);
      float listBlock = this.dmTarget != null
         ? px(DM_BODY_HEIGHT)
         : (rows > 0 ? (float) rows * px(ROW_HEIGHT) : px(EMPTY_HEIGHT));

      this.panelHeight = chrome + listBlock;
      this.panelX = Math.round((screenWidth - this.panelWidth) * 0.5F);
      // The player's own vertical anchor (0 top, 0.5 centred, 1 bottom). The default sits above the optical
      // centre, the way a launcher does: the eye reads the field first, not the middle. The clamp to the
      // screen is what keeps a bottom anchor from pushing the footer off the canvas.
      float preferredY = Math.round((screenHeight - this.panelHeight) * this.userAnchor);
      float maxY = screenHeight - this.panelHeight - px(PANEL_TOP_MARGIN);
      // The entrance and exit slide the whole sheet, and the layout is where that offset lives on purpose: the
      // hit tests read the same panelY, so a click during the 150 ms the palette takes to arrive lands where the
      // pixels are instead of where the settled panel would be.
      this.panelY = Math.max(px(4.0F), Math.min(preferredY, maxY)) + entranceOffset();

      float y = this.panelY + px(PANEL_PAD_V);
      this.headerY = y;
      y += headerBlock;

      this.inputX = this.panelX + px(PANEL_PAD);
      this.inputY = y;
      this.inputWidth = this.panelWidth - px(PANEL_PAD) * 2.0F;
      y += inputBlock;

      this.pillsY = y;
      y += pillsBlock;
      if (this.dmTarget == null) {
         // Only the search-plus-list palette gets the extra breathing room the reference puts under its pills;
         // the DM composer is one field and one hint line, where the same gap would read as a hole.
         y += px(LIST_TOP_GAP);
      }

      this.listX = this.inputX;
      this.listY = y;
      this.listWidth = this.inputWidth;
      this.listHeight = listBlock;
      y += listBlock;

      this.footerY = y + px(SECTION_GAP);

      this.closeX = this.panelX + this.panelWidth - px(PANEL_PAD) - px(CLOSE_SIZE);
      this.closeY = this.headerY + (px(HEADER_HEIGHT) - px(CLOSE_SIZE)) * 0.5F;

      this.rowCapacity = this.dmTarget != null || this.results.isEmpty() ? 0 : capacity;
      int maxScroll = Math.max(0, this.results.size() - this.rowCapacity);
      this.scrollOffset = Math.max(0, Math.min(this.scrollOffset, maxScroll));
      // The drawn scroll position is clamped to the same window as the logical one, and snapped when the list is
      // too short to scroll at all, so a filter change can never leave the list drawn between two rows.
      this.scrollDraw = maxScroll <= 0
         ? 0.0F
         : Math.max(0.0F, Math.min((float) maxScroll, this.scrollDraw));

      this.layoutFooter();
      if (this.dmTarget == null) {
         this.layoutPills();
      }
   }

   /**
    * Places the filter pills left to right, each as wide as its icon, its label and its count, and then the ghost
    * button that opens the rest of the filters, right-aligned to the panel's own padding.
    *
    * <p>Measuring here (rather than in the draw, and then guessing again in the click handler) is what keeps the
    * hit test and the pixels in one place: {@code mouseClicked} calls {@link #layout()} first and then reads the
    * rectangles this method just measured. Six short labels per layout is the whole cost.</p>
    */
   private void layoutPills() {
      InterFontUtil face = facePill;
      InterFontUtil countFace = faceCaption;
      float x = this.inputX;
      // The ghost button and its divider are placed first, from the right: the pills then have a hard limit to
      // fit into, which is the number that decides whether one of them has to be dropped.
      this.filterButtonX = this.inputX + this.inputWidth - px(FILTER_BUTTON_SIZE);
      this.filterButtonY = this.pillsY + (px(PILL_HEIGHT) - px(FILTER_BUTTON_SIZE)) * 0.5F;
      float dividerX = this.filterButtonX - px(FILTER_DIVIDER_GAP);
      float limit = dividerX - px(FILTER_DIVIDER_GAP);

      for (int i = 0; i < FILTER_SLOTS; i++) {
         this.pillX[i] = x;
         this.pillWidth[i] = 0.0F;
         if (i >= PILL_SLOTS || face == null || countFace == null) {
            continue;
         }
         float width = px(PILL_PAD_X) * 2.0F + this.pillIconBlock() + px(PILL_ICON_GAP)
            + face.getStringWidth(FILTER_LABELS[i]) + px(PILL_COUNT_GAP)
            + countFace.getStringWidth(Integer.toString(this.filterCounts[i]));
         // A pill that would run into the divider is dropped rather than drawn outside the panel: the six
         // reference labels plus their counts fit the palette's minimum width, but a translated or longer label
         // must never paint over the button at the end of the row.
         if (x + width > limit) {
            this.pillWidth[i] = 0.0F;
            continue;
         }
         this.pillWidth[i] = width;
         x += width + px(PILL_GAP);
      }

      // The popover hangs from the button that opens it, aligned to the panel's right padding so it cannot
      // leave the panel, and its height is exactly the rows it has to show - no empty space under the last one.
      int extraSlots = FILTER_SLOTS - PILL_SLOTS;
      this.popoverWidth = px(POPOVER_WIDTH);
      this.popoverHeight = px(POPOVER_PAD) * 2.0F + (float) extraSlots * px(POPOVER_ROW_HEIGHT);
      this.popoverX = Math.max(this.panelX + px(PANEL_PAD), this.filterButtonX + px(FILTER_BUTTON_SIZE) - this.popoverWidth);
      this.popoverY = this.filterButtonY + px(PILL_HEIGHT) + px(8.0F);
   }

   /**
    * Measures the footer's two buttons from the right, in the order the reference draws them: "Aplicar" hugs the
    * panel's padding and "Recargar" sits to its left.
    *
    * <p>Both widths come from their own text, so a translated label widens its button instead of being clipped,
    * and the counts on the left always know where they have to stop.</p>
    */
   private void layoutFooter() {
      InterFontUtil face = faceCaption;
      this.footerButtonY = this.footerY + (px(FOOTER_HEIGHT) - px(FOOTER_BUTTON_HEIGHT)) * 0.5F;
      if (face == null) {
         this.applyButtonWidth = 0.0F;
         this.refreshButtonWidth = 0.0F;
         this.applyButtonX = this.panelX + this.panelWidth - px(PANEL_PAD);
         this.refreshButtonX = this.applyButtonX;
         return;
      }
      float inset = px(FOOTER_BUTTON_PAD_X) * 2.0F + px(FOOTER_BUTTON_ICON_SIZE) + px(FOOTER_ICON_TEXT_GAP);
      this.applyButtonWidth = inset + face.getStringWidth(FOOTER_APPLY);
      this.refreshButtonWidth = inset + face.getStringWidth(FOOTER_REFRESH);
      float right = this.panelX + this.panelWidth - px(PANEL_PAD);
      this.applyButtonX = right - this.applyButtonWidth;
      this.refreshButtonX = this.applyButtonX - px(FOOTER_BUTTON_GAP) - this.refreshButtonWidth;
   }

   /**
    * The top edge of a result row, in this frame's pixels, from the <em>drawn</em> scroll position.
    *
    * <p>WHY not from {@link #scrollOffset}: the list glides to a new scroll position over a few frames, and a row
    * drawn from the integer would land where the list is about to be rather than where it is. The rows are clipped
    * to the list's own rectangle while they are drawn (see {@link #drawRows}), so a fractional position shows a
    * partly scrolled row at the top and bottom edges instead of bleeding into the pills above.
    */
   private float rowTop(int resultIndex) {
      return this.listY + ((float) resultIndex - this.scrollDraw) * px(ROW_HEIGHT);
   }

   private int rowAt(float mouseX, float mouseY) {
      if (this.results.isEmpty() || this.rowCapacity <= 0) {
         return -1;
      }
      if (mouseX < this.listX || mouseX > this.listX + this.listWidth) {
         return -1;
      }
      if (mouseY < this.listY || mouseY > this.listY + this.listHeight) {
         return -1;
      }
      // The hit test reads the same fractional position the rows were drawn at, so the row under the pointer is
      // the row the player is looking at even mid-glide; the slot is the band of the list, not the pixel row.
      int slot = (int) Math.floor((mouseY - this.listY) / px(ROW_HEIGHT));
      int index = (int) Math.floor((double) this.scrollDraw) + slot;
      return index >= 0 && index < this.results.size() ? index : -1;
   }

   /** Index of the filter pill under the pointer, or -1. */
   private int pillAt(float mouseX, float mouseY) {
      if (this.dmTarget != null || this.pillWidth[0] <= 0.0F || this.popoverOpen) {
         return -1;
      }
      if (mouseY < this.pillsY || mouseY > this.pillsY + px(PILL_HEIGHT)) {
         return -1;
      }
      for (int i = 0; i < PILL_SLOTS; i++) {
         if (this.pillWidth[i] <= 0.0F) {
            continue;
         }
         if (mouseX >= this.pillX[i] && mouseX <= this.pillX[i] + this.pillWidth[i]) {
            return i;
         }
      }
      return -1;
   }

   /** Whether the pointer is over the ghost sliders button at the end of the pill row. */
   private boolean overFilterButton(float mouseX, float mouseY) {
      return this.dmTarget == null
         && mouseX >= this.filterButtonX && mouseX <= this.filterButtonX + px(FILTER_BUTTON_SIZE)
         && mouseY >= this.filterButtonY && mouseY <= this.filterButtonY + px(FILTER_BUTTON_SIZE);
   }

   private boolean overPopover(float mouseX, float mouseY) {
      return this.popoverOpen
         && mouseX >= this.popoverX && mouseX <= this.popoverX + this.popoverWidth
         && mouseY >= this.popoverY && mouseY <= this.popoverY + this.popoverHeight;
   }

   /** The filter slot listed at the pointer inside the popover, or -1. */
   private int popoverSlotAt(float mouseX, float mouseY) {
      if (!this.overPopover(mouseX, mouseY)) {
         return -1;
      }
      float top = this.popoverY + px(POPOVER_PAD);
      int row = (int) ((mouseY - top) / px(POPOVER_ROW_HEIGHT));
      if (row < 0) {
         return -1;
      }
      int slot = PILL_SLOTS + row;
      return slot < FILTER_SLOTS ? slot : -1;
   }

   private boolean overClose(float mouseX, float mouseY) {
      return mouseX >= this.closeX && mouseX <= this.closeX + px(CLOSE_SIZE)
         && mouseY >= this.closeY && mouseY <= this.closeY + px(CLOSE_SIZE);
   }

   private boolean overPanel(float mouseX, float mouseY) {
      return mouseX >= this.panelX && mouseX <= this.panelX + this.panelWidth
         && mouseY >= this.panelY && mouseY <= this.panelY + this.panelHeight;
   }

   /** Left edge of a row's switch: right-aligned inside the row's own padding. */
   private float switchX(float rowX, float rowW) {
      return rowX + rowW - px(ROW_RIGHT_PAD) - px(SWITCH_WIDTH);
   }

   /**
    * Whether the pointer is over the module switch of the row drawn at {@code rowY}.
    *
    * <p>WHY this exists as its own test: the switch must consume its own click. Falling through to
    * {@link #runSelection()} would toggle the module <em>and</em> then act on the row a second time, and in the
    * palette the switch is the row's action anyway, so a single toggle per click is both the correct and the
    * least surprising outcome.</p>
    */
   private boolean overSwitch(SpotlightEntry entry, float rowY, float mouseX, float mouseY) {
      if (entry.getKind() != SpotlightEntry.Kind.MODULE) {
         return false;
      }
      float x = this.switchX(this.listX, this.listWidth);
      float y = rowY + (px(ROW_HEIGHT) - px(SWITCH_HEIGHT)) * 0.5F;
      // 2 px of slack so a switch that starts animating under the pointer does not flicker out from under it.
      return mouseX >= x - px(2.0F) && mouseX <= x + px(SWITCH_WIDTH) + px(2.0F)
         && mouseY >= y - px(2.0F) && mouseY <= y + px(SWITCH_HEIGHT) + px(2.0F);
   }

   // ---------------------------------------------------------------------------------------------
   // Rendering
   // ---------------------------------------------------------------------------------------------

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      // The one clock per frame this screen needs; it is not an AugustusGuiScreen, so nothing else advances it.
      UiAnimation.beginFrame();
      net.augustus.ui.icons.IconManager.beginFrame();
      // The palette blurs the frame behind it, so the cached capture must never be a leftover from an earlier
      // draw in the same frame id. Same one-line contract as ConfigShareImportScreen, the modal glass screen
      // that already works in this client; GlassBackdrop.beginGlassFrame would also invalidate, one call
      // later inside the panel draw - doing it here keeps the ordering explicit and costs one store.
      //
      // Consequence worth knowing: the scrim below is painted before the capture, so the glass samples
      // "world + scrim", which is what makes the strip under the panel darker than the panel. That is the
      // reference's read; moving the scrim after the panel draw is the knob if it ever needs to be lighter.
      KawaseBlurEngine.invalidateFrame();
      // The palette's metrics are proportional to the screen (see PALETTE_UI_SCALE), so the scale is resolved
      // before anything is measured or derived, once per frame.
      this.updateScale();
      this.ensureFaces();
      // The list's glide towards its logical scroll position: one exponential towards the integer the keys and
      // the wheel move, clamped by layout(). Stepping it here rather than inside the row loop is what makes the
      // speed independent of how many rows happen to be visible.
      this.scrollDraw = UiAnimation.smooth(this.scrollDraw, (float) this.scrollOffset, 20.0F);

      // The entrance and the exit are one envelope: 0 is "not there", 1 is "settled". openAmount runs up when the
      // screen appears, closeAmount runs down when it is asked to leave, and everything below fades with their
      // product - which is why a palette closed mid-arrival fades out from wherever it had got to instead of
      // snapping to full opacity first.
      if (this.closing) {
         // The exit runs slower than the entrance on purpose. Closing the palette hands the screen back to the
         // game, and the world is what the player is looking at while it leaves: at the previous speed the whole
         // departure lasted about 160 ms, which is under the threshold where the eye reads a movement as one and
         // instead reads the palette as having been switched off. 12 is roughly 330 ms to the finish line - long
         // enough to see the sheet lift and fade, short enough that Ctrl+K twice feels immediate.
         this.closeAmount = UiAnimation.smooth(this.closeAmount, 0.0F, 12.0F);
      } else {
         this.openAmount = UiAnimation.smooth(this.openAmount, 1.0F, 16.0F);
      }
      float alpha = UiAnimation.easeOutCubic(this.openAmount) * UiAnimation.easeInOutCubic(this.closeAmount);
      if (alpha <= 0.004F) {
         alpha = 0.004F;
      }
      this.layout();
      this.hoveredRow = this.closing ? -1 : this.rowAt(mouseX, mouseY);
      // Hover selects, but only while the pointer is actually moving: a stationary cursor must not keep
      // overwriting the row the arrow keys just moved to, which is the classic hover/keyboard tug of war.
      if ((mouseX != this.lastMouseX || mouseY != this.lastMouseY) && this.hoveredRow >= 0) {
         this.selectedIndex = this.hoveredRow;
      }
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      if (!this.closing) {
         this.inputArmed = true;
      }
      this.drawBackdrop(alpha);
      this.drawPanel(mouseX, mouseY, alpha);
      super.drawScreen(mouseX, mouseY, partialTicks);
      // The animation finishes last, once the frame it belongs to has actually been drawn: the screen is handed
      // back only when the exit has reached the end, so the reverse entrance is visible instead of theoretical.
      if (this.closing && this.closeAmount <= 0.02F) {
         this.finishClose();
      }
   }

   /**
    * The entrance/exit slide of the whole sheet, in this frame's pixels: it arrives from slightly above and leaves
    * the same way, so the palette reads as being dropped over the game and picked back up.
    *
    * <p>WHY it comes from above even when the palette is anchored to the bottom: the field is at the top of the
    * sheet and is what the eye follows; a sheet that grew upwards from its bottom edge would drag the field away
    * from the pointer that just pressed Ctrl+K. Twelve reference pixels over a 150 ms ease is enough to read as
    * motion and short enough that nothing is ever clicked mid-flight.</p>
    */
   private float entranceOffset() {
      float arrive = 1.0F - UiAnimation.easeOutQuint(this.openAmount);
      float leave = 1.0F - UiAnimation.easeInOutCubic(this.closeAmount);
      return -px(12.0F) * Math.max(arrive, leave);
   }

   /**
    * How much of a section has faded in yet, 0..1, from the palette's own entrance and a per-section delay.
    *
    * <p>WHY sections are staggered instead of fading in together: the sheet is one object, and an object that
    * appears all at once reads as a screenshot. Header, field, pills, list and footer arrive in the order the eye
    * would read them, each one over the same short window, which is what makes the entrance legible rather than
    * merely present. The delay is a fraction of the entrance, so the whole thing still lands well inside 200 ms.
    */
   private float sectionFade(float delay) {
      float span = Math.max(0.05F, 1.0F - delay);
      float t = UiAnimation.clamp01((this.openAmount - delay) / span);
      return UiAnimation.easeOutCubic(t) * UiAnimation.easeInOutCubic(this.closeAmount);
   }

   /** Raw 0..1 arrival progress of the current result list; each row offsets and eases it for itself. */
   private float listReveal() {
      if (this.listRevealNanos == 0L) {
         return 1.0F;
      }
      float seconds = (System.nanoTime() - this.listRevealNanos) / 1.0E9F;
      return UiAnimation.clamp01(seconds / 0.22F);
   }

   /**
    * The screen behind the palette: the menu's own baked backdrop when there is no world (so the palette over the
    * main menu still reads as the redesigned client) and the live world plus the existing scrim gradient in game.
    * Nothing here samples a framebuffer.
    *
    * <p>WHY the scrim takes the animation envelope: the backdrop used to be drawn at full strength from the first
    * frame of the entrance to the last frame of the exit, so the world darkened instantly on Ctrl+K and popped
    * back to full brightness on the frame {@link #finishClose()} handed the screen back. Measured against the
    * sheet, which fades over a third of a second, that read as the palette appearing over a screen that had
    * already changed and the world being switched back on rather than revealed. The envelope is the same number
    * the sheet itself fades on, so the scrim, the sheet and the movement are one gesture in both directions.</p>
    */
   private void drawBackdrop(float envelope) {
      if (this.mc == null) {
         return;
      }
      if (this.mc.theWorld == null && MenuScreenSkin.isBackdropAvailable()) {
         MenuScreenSkin.drawBackdrop((float) this.width, (float) this.height);
      }
      this.drawGradientRect(
         0,
         0,
         this.width,
         this.height,
         UiTheme.withAlpha(UiTheme.menuScrimTopArgb(), Math.round(0x50 * envelope)),
         UiTheme.withAlpha(UiTheme.menuScrimBottomArgb(), Math.round(0x90 * envelope))
      );
   }

   private void drawPanel(int mouseX, int mouseY, float alpha) {
      int accent = this.paletteAccent;
      float radius = this.panelRadius();

      // 1) The bloom outside the silhouette. The popup recipe lays down a neutral drop shadow, and the reference's
      //    panel sits on a violet one; both are wanted, so both are drawn - this is the accent halo, the one below
      //    is its contact shadow. Its alpha is the player's "Palette Glow" (one factor over every light the
      //    palette throws), and its reach grows with it too, so the knob reads as "how much does this sheet light
      //    up the frame" rather than as a tint change: at 0 the palette is a clean-edged sheet, at 200 it spills.
      float glowReach = 0.72F + 0.28F * Math.min(2.0F, this.glowFactor);
      GlassRenderer.drawSoftShadow(
         this.panelX,
         this.panelY,
         this.panelWidth,
         this.panelHeight,
         radius,
         px(34.0F) * glowReach,
         px(12.0F),
         UiTheme.withAlpha(this.paletteAccentDark, Math.round(120.0F * alpha * this.glowFactor))
      );

      // 2) THE FROST. The palette captures its own backdrop instead of borrowing the ClickGUI's popup glass, for
      //    three reasons that all show on screen:
      //      - the popup path only blurs when the ClickGUI's own "Blur Menus" is on, and the body painted over it
      //        was 88% opaque, so the frame this palette was judged on was a flat violet slab: whatever blur
      //        existed underneath had nothing left of it to see;
      //      - the radius is the palette's own ("Palette Blur"), so an 18 px frost is not tied to the 12 px the
      //        windows happen to use;
      //      - drawScreen invalidates the capture at the top of the frame and this is the frame's first glass
      //        surface, so the blurred image it samples is "world + scrim" and nothing rebuilds the pyramid
      //        half-way through the palette's own draw.
      //    It is a silent no-op when the driver cannot run Kawase blur or the slider is at 0; the tint below is
      //    tuned to stay readable on its own, so the palette never depends on a GPU feature.
      if (this.userBlur > 0.05F && alpha > 0.30F) {
         KawaseBlurEngine.drawRoundedBlur(
            this.panelX,
            this.panelY,
            this.panelWidth,
            this.panelHeight,
            radius,
            this.userBlur
         );
      }

      // 3) The violet sheet over the frost. This is the panel's *own* primitive rather than a fill over the
      //    popup, because the primitive is the only one that carries the cursor spotlight: its shader evaluates a
      //    light centred on the mouse inside the same SDF pass that draws the fill, so the highlight follows the
      //    pointer across the whole sheet, clipped by its corners, with no second texture and no scissor.
      //    Its opacity is the player's "Palette Glass Opacity", mapped so that the whole slider stays useful:
      //    0 is clear glass (16% tint - still enough to hold white text) and 100 is the reference's near-opaque
      //    sheet (62%). The two stops are the reference's measured body colours authored a step lighter, because
      //    they land over a blurred backdrop instead of being the final pixels.
      //
      //    WHY the default lands near the middle of that range and not near the top: this sheet is the LAST of
      //    three stacked translucent layers (scrim, frost, sheet) plus the wash below, so the alpha the eye sees
      //    is the composite, not this number. Measured on a sky-above-grass frame, the old 0.18 + 0.60 * ~74%
      //    mapping left the panel transmitting only ~18% of the backdrop's luminance swing between the two
      //    halves - a flat violet slab with a blur under it that no one could see, which is exactly how the
      //    player read it. The stops below hold the composite near 50% at the default, so the frost reads as
      //    material while white text keeps its contrast over a scrim-darkened world.
      float sheet = 0.16F + 0.46F * this.userGlass;
      float lightAlpha = this.spotlightAlpha(alpha, 0.85F);
      GlassRenderer.drawMenuGlassBox(
         this.panelX,
         this.panelY,
         this.panelWidth,
         this.panelHeight,
         radius,
         UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteBodyTop, 0xFFFFFFFF, 0.04F),
            Math.round(255.0F * sheet * alpha)),
         UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteBodyBottom, 0xFFFFFFFF, 0.09F),
            Math.round(255.0F * sheet * 0.90F * alpha)),
         0,
         0.0F,
         mouseX,
         mouseY,
         lightAlpha,
         Math.max(px(90.0F), this.panelWidth * 0.34F),
         UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteAccent, 0xFFFFFFFF, 0.55F), Math.round(0x8C * alpha))
      );

      // 4) The interior violet wash. drawRadialGlow evaluates the Gaussian *and* the rounded coverage in one
      //    pass, so the wash dies inside the panel's corners instead of needing a scissored rectangle (whose
      //    square notch outside the radius would be visible on a translucent panel). The reference's right-hand
      //    margin is #231C49 and its left-hand one #121125, i.e. a violet sheet over the body - but it is now a
      //    wash *inside* the glass, so its own alpha is small: a full-strength violet layer over an already
      //    tinted frost is what made the old panel opaque. It follows "Palette Glass Opacity" in the same
      //    direction as the sheet, and for the same reason - it is one of the layers that compose into the
      //    opacity the player actually sees, so a wash pinned at full strength would put a floor under the
      //    panel's transparency and make the bottom of the slider dead.
      GlassRenderer.drawRadialGlow(
         this.panelX,
         this.panelY,
         this.panelWidth,
         this.panelHeight,
         radius,
         this.panelX + this.panelWidth * 0.62F,
         this.panelY + px(10.0F),
         this.panelWidth * 0.55F,
         this.panelHeight * 0.40F,
         2.0F,
         2.6F,
         UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteWash, this.paletteBodyBottom, 0.35F),
            Math.round(255.0F * (0.04F + 0.16F * this.userGlass) * alpha * this.glowFactor))
      );

      // 5) One hairline, and it is the theme's: a translucent crystal edge lifted towards the accent. It is a
      //    scaled colour rather than an alpha-stamped one on purpose - the theme publishes this border with its
      //    own low alpha, and stamping a new alpha over it would turn a glass rim into an opaque white box. When
      //    the ClickGUI's Outline switch is off, resolveTheme() hands back a token edge faint enough to still be
      //    the silhouette, and nothing brighter is drawn.
      GlassRenderer.drawRoundedOutline(
         this.panelX,
         this.panelY,
         this.panelWidth,
         this.panelHeight,
         radius,
         UiTheme.BORDER_THICKNESS,
         this.rim(UiTheme.scaleAlpha(this.paletteBorder, alpha))
      );

      // The sections arrive in the order the eye reads them; each one takes its own slice of the entrance (see
      // sectionFade). Rendering them with a per-section alpha is what turns the palette's appearance into motion
      // without moving any hit-testable rectangle.
      float headerAlpha = this.sectionFade(0.00F) * alpha;
      float inputAlpha = this.sectionFade(0.10F) * alpha;
      float pillsAlpha = this.sectionFade(0.20F) * alpha;
      float listAlpha = this.sectionFade(0.30F) * alpha;
      float footerAlpha = this.sectionFade(0.44F) * alpha;

      this.drawHeader(mouseX, mouseY, headerAlpha, accent);
      this.drawInputRow(mouseX, mouseY, inputAlpha, accent);
      if (this.dmTarget != null) {
         this.drawDmBody(listAlpha);
      } else {
         this.drawPills(mouseX, mouseY, pillsAlpha, accent);
         this.drawRows(mouseX, mouseY, listAlpha, accent);
         this.drawScrollBar(listAlpha, accent);
         // Last, and above the list it covers: the popover is an overlay on the results, not a section of them.
         this.drawFilterPopover(mouseX, mouseY, alpha, accent);
      }
      this.drawFooter(mouseX, mouseY, footerAlpha, accent);
   }

   /**
    * The header: the accent's one saturated mark (the puzzle glyph), the title, the muted subtitle and the close
    * button.
    *
    * <p>WHY there is no hairline under it: the reference separates the header from the field by space, not by a
    * line, and the panel is translucent - a full-width rule across it would read as a second surface rather than
    * as a division. The list is where the reference <em>does</em> rule, one hairline per row, so the only lines
    * in the panel are the ones that separate things that are actually lists.</p>
    */
   private void drawHeader(int mouseX, int mouseY, float alpha, int accent) {
      float glyphX = this.panelX + px(PANEL_PAD);
      float glyphSize = px(HEADER_GLYPH);
      float centerY = this.headerY + px(HEADER_HEIGHT) * 0.5F;

      LucideIcon icon = LucideIcon.PUZZLE;
      if (icon.isAvailable()) {
         icon.drawCentered(glyphX + glyphSize * 0.5F, centerY, glyphSize,
            UiTheme.withAlpha(this.paletteAccent, Math.round(255.0F * alpha)), false);
      }

      float textX = glyphX + glyphSize + px(16.0F);
      float textRight = this.closeX - px(18.0F);
      float textWidth = Math.max(px(60.0F), textRight - textX);
      InterFontUtil title = faceTitle;
      InterFontUtil subtitle = faceSubtitle;
      if (title != null && subtitle != null) {
         // Two lines centred as one block: the block's height, not the title's, is what the glyph centres on.
         float gap = px(3.0F);
         float blockHeight = title.getFontHeight() + gap + subtitle.getFontHeight();
         float top = this.headerY + (px(HEADER_HEIGHT) - blockHeight) * 0.5F;
         String fittedTitle = ClientMenuTab.menuFit(title, HEADER_TITLE, textWidth);
         title.drawString(fittedTitle, (double) textX, (double) top,
            UiTheme.withAlpha(this.paletteTextPrimary, Math.round(255.0F * alpha)));
         String fittedSub = ClientMenuTab.menuFit(subtitle, HEADER_SUBTITLE, textWidth);
         subtitle.drawString(fittedSub, (double) textX, (double) (top + title.getFontHeight() + gap),
            UiTheme.withAlpha(this.paletteTextSub, Math.round(220.0F * alpha)));
      }

      this.drawCloseButton(mouseX, mouseY, alpha, accent);
   }

   /** The square close button at the header's right: ghost at rest, accent ring and brighter glyph on hover. */
   private void drawCloseButton(int mouseX, int mouseY, float alpha, int accent) {
      float hoverT = UiTheme.smoothState("spotlight.close", this.overClose(mouseX, mouseY) ? 1.0F : 0.0F);
      float size = px(CLOSE_SIZE);
      float radius = px(CLOSE_RADIUS);
      // The same glass primitive as the pills and the rows, so the button that ends the palette is made of the
      // material the palette is made of: a lit rim that leans accent on hover, a touch of interior light and the
      // cursor's own highlight passing over it.
      GlassRenderer.drawMenuGlassBox(this.closeX, this.closeY, size, size, radius,
         UiTheme.withAlpha(0xFFFFFFFF, Math.round((5.0F + 12.0F * hoverT) * alpha)),
         UiTheme.withAlpha(0xFFFFFFFF, Math.round((2.0F + 7.0F * hoverT) * alpha)),
         this.rim(UiTheme.scaleAlpha(UiTheme.lerpArgb(this.palettePillIdleBorder, accent, hoverT * 0.85F), alpha)),
         UiTheme.BORDER_THICKNESS,
         mouseX,
         mouseY,
         this.spotlightAlpha(alpha, 0.30F + 0.40F * hoverT),
         size * 1.5F,
         UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F), Math.round(0x5A * alpha)));
      LucideIcon close = LucideIcon.CLOSE;
      if (close.isAvailable()) {
         int glyph = UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteTextSub, 0xFFFFFFFF, hoverT),
            Math.round(235.0F * alpha));
         close.drawCentered(this.closeX + size * 0.5F, this.closeY + size * 0.5F, px(12.0F), glyph, false);
      }
   }

   /**
    * The search field: a recessed well (the one control in the panel that is an inset rather than a surface),
    * the magnifier, the existing placeholder, the {@code Ctrl + K} chip and this screen's own caret.
    *
    * <p>The caret is kept rather than replaced by {@code ModernTextInput} because the palette's field is driven
    * by {@code (buffer, caret)} so that a DM can be sent straight from it; wrapping a {@code TextFieldComponent}
    * would put a second copy of the same state on screen and give the DM a different cursor model than the
    * search.</p>
    */
   private void drawInputRow(int mouseX, int mouseY, float alpha, int accent) {
      float hoverT = UiTheme.smoothState("spotlight.input", this.overInput(mouseX, mouseY) ? 1.0F : 0.0F);
      // The field answers the keyboard, not only the pointer: every keystroke throws a short accent flare along its
      // rim and its interior light, so typing feels like it lands somewhere. It decays from 1 to 0 on the frame
      // clock (see typingFlare) and is deliberately small - a text field that flashes is a field you stop trusting.
      float typing = this.typingFlare();
      // The field is the one inset control of the panel: a well with a crystal hairline and an accent ring that is
      // permanently on - the palette always types into its field, so a focus state that could fade would be a lie -
      // which brightens while the pointer is over it or while the player is typing. It takes the same cursor
      // spotlight as the sheet, so the light does not stop at the well's own edge.
      //
      // WHY the well also follows "Palette Glass Opacity": it is the one control that must stay opaque enough to
      // hold typed text, so its stops sit above the sheet's at every value - but a well pinned at a fixed alpha
      // would be the single opaque rectangle left in a panel the player just made more glassy, and the search
      // field is the widest surface in the header.
      float focus = Math.max(hoverT, typing * 0.85F);
      GlassRenderer.drawMenuGlassBox(this.inputX, this.inputY, this.inputWidth, px(INPUT_HEIGHT), px(INPUT_RADIUS),
         UiTheme.withAlpha(this.paletteField, Math.round(255.0F * (0.50F + 0.32F * this.userGlass) * alpha)),
         UiTheme.withAlpha(this.paletteField, Math.round(255.0F * (0.42F + 0.32F * this.userGlass) * alpha)),
         this.rim(UiTheme.scaleAlpha(
            UiTheme.lerpArgb(this.paletteFieldBorder, this.paletteRowSelectedBorder, 0.35F + 0.65F * focus), alpha)),
         UiTheme.BORDER_THICKNESS,
         mouseX,
         mouseY,
         this.spotlightAlpha(alpha, 0.25F + 0.35F * hoverT) * (1.0F + 0.8F * typing),
         px(120.0F),
         UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.35F), Math.round((0x48 + 0x30 * focus) * alpha)));

      LucideIcon search = LucideIcon.SEARCH;
      if (search.isAvailable()) {
         search.drawCentered(this.inputX + px(INPUT_ICON_COLUMN) * 0.5F, this.inputY + px(INPUT_HEIGHT) * 0.5F,
            px(INPUT_ICON_SIZE), UiTheme.withAlpha(this.paletteIcon, Math.round(238.0F * alpha)), false);
      }

      InterFontUtil face = faceInput;
      if (face == null) {
         return;
      }

      // The right-hand chip: the shortcut that closes the palette while searching, the DM target while
      // composing. One slot, two truths, because the field can only mean one of them at a time.
      float chipRight = this.inputX + this.inputWidth - px(16.0F);
      float chipCenterY = this.inputY + px(INPUT_HEIGHT) * 0.5F;
      String chipText = this.dmTarget == null ? SHORTCUT_CHIP : "DM · " + this.dmTarget;
      if (faceCaption != null) {
         // A nickname can be long, and the chip is the field's right-hand edge: it is fitted so a long nick
         // eats its own label instead of walking over the query's last characters.
         chipText = ClientMenuTab.menuFit(faceCaption, chipText, px(200.0F));
      }
      float chipWidth = this.drawChip(faceCaption, chipText, chipRight, chipCenterY, px(CHIP_HEIGHT), alpha,
         this.dmTarget == null ? this.paletteChipFill : UiTheme.withAlpha(accent, Math.round(0x60 * alpha)),
         this.dmTarget == null ? this.paletteChipBorder : UiTheme.withAlpha(accent, Math.round(0xAA * alpha)),
         this.dmTarget == null ? UiTheme.withAlpha(this.paletteTextDim, Math.round(240.0F * alpha)) : 0xFFFFFFFF,
         mouseX, mouseY);

      float textX = this.inputX + px(INPUT_ICON_COLUMN);
      float maxWidth = Math.max(px(24.0F), chipRight - chipWidth - px(14.0F) - textX);
      float textY = this.inputY + (px(INPUT_HEIGHT) - face.getFontHeight()) * 0.5F;

      // One scrolling measurement per frame, shared by the glyphs and the caret.
      //
      // WHY it is hoisted: the previous version ran this same substring-width loop twice (once to pick the
      // visible window, once to place the caret). Measuring a tail of up to 160 characters twice per frame is
      // the kind of quadratic-in-length work that stalls a text field on a slow SDF atlas, and both call sites
      // want the identical answer.
      int from = 0;
      boolean clipped = !this.buffer.isEmpty() && face.getStringWidth(this.buffer) > maxWidth;
      if (clipped) {
         while (from < this.caret && face.getStringWidth(this.buffer.substring(from)) > maxWidth) {
            from++;
         }
      }

      if (this.buffer.isEmpty()) {
         String hint = this.dmTarget != null ? "Escribe el mensaje y pulsa Enter..." : PLACEHOLDER;
         String fitted = ClientMenuTab.menuFit(face, hint, maxWidth);
         face.drawString(fitted, (double) textX, (double) textY,
            UiTheme.withAlpha(this.paletteTextDim, Math.round(242.0F * alpha)));
      } else {
         face.drawString(this.buffer.substring(from), (double) textX, (double) textY,
            UiTheme.withAlpha(this.paletteTextPrimary, Math.round(252.0F * alpha)));
      }

      // The caret breathes instead of blinking: a square-wave blink is the one thing in a glass field that looks
      // like a system control, so the alpha follows a smooth sine (period 1.06 s, never fully dark) and it carries
      // a short accent bloom, scaled by the same glow knob as every other light in the palette.
      int caretIndex = Math.min(this.caret, this.buffer.length());
      float caretX = textX + face.getStringWidth(this.buffer.substring(from, caretIndex));
      float phase = (float) ((System.nanoTime() / 1.0E9F) * 1.85F);
      float breathe = 0.62F + 0.38F * (0.5F + 0.5F * (float) Math.sin(phase));
      int caretColor = UiTheme.scaleAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.55F), alpha * breathe);
      if (this.glowFactor > 0.05F) {
         GlassRenderer.drawSoftShadow(caretX - px(3.0F), textY - 1.0F, px(7.5F), face.getFontHeight() + 2.0F,
            px(3.0F), px(6.0F), 0.0F,
            UiTheme.scaleAlpha(accent, alpha * 0.55F * Math.min(1.0F, this.glowFactor)));
      }
      GlassRenderer.drawRoundedRect(caretX, textY - 1.0F, px(1.5F), face.getFontHeight() + 2.0F, px(0.75F),
         caretColor);
   }

   /**
    * How strongly the search field is still flashing from the last keystroke, 1 at the stroke and 0 a fifth of a
    * second later.
    *
    * <p>WHY a clock instead of a stored flag: nothing has to be reset on the frames where no key arrives, and a
    * field that is closed and reopened mid-flare cannot keep a stale glow - the value is derived from the wall
    * clock each frame.</p>
    */
   private float typingFlare() {
      if (this.lastKeystrokeNanos <= 0L) {
         return 0.0F;
      }
      float seconds = (System.nanoTime() - this.lastKeystrokeNanos) / 1.0E9F;
      return UiAnimation.clamp01(1.0F - seconds / 0.20F);
   }

   private boolean overInput(float mouseX, float mouseY) {
      return mouseX >= this.inputX && mouseX <= this.inputX + this.inputWidth
         && mouseY >= this.inputY && mouseY <= this.inputY + px(INPUT_HEIGHT);
   }

   /**
    * The filter pills: the active one is the only saturated fill in the body, the others are ghosts with a 1 px
    * border.
    *
    * <p>WHY the counts come from the whole index and not from the current results: the pill is a category
    * overview ("there are 6 combat modules"), and a count that collapsed to whatever the query currently matches
    * would make the pills useless as a way to decide what to filter by. The footer, one line below, is what
    * reports the live result count.</p>
    */
   private void drawPills(int mouseX, int mouseY, float alpha, int accent) {
      InterFontUtil face = facePill;
      InterFontUtil countFace = faceCaption;
      if (face == null || countFace == null) {
         return;
      }
      float centerY = this.pillsY + px(PILL_HEIGHT) * 0.5F;
      float radius = px(PILL_HEIGHT) * 0.5F;
      int hoveredPill = this.pillAt(mouseX, mouseY);
      for (int i = 0; i < PILL_SLOTS; i++) {
         if (this.pillWidth[i] <= 0.0F) {
            continue;
         }
         boolean active = i == this.filterIndex;
         float x = this.pillX[i];
         float width = this.pillWidth[i];
         float hoverT = UiTheme.smoothState("spotlight.pill." + i, hoveredPill == i ? 1.0F : 0.0F);
         // The pill's "on" state is animated, not switched: switching filters used to swap one saturated plate for
         // another in a single frame, which read as a repaint rather than as a choice. The accent fill now fades in
         // over ~120 ms on top of the same glass the idle pills are made of, so moving between filters looks like
         // the light travelling along the row.
         float activeT = UiTheme.smoothState("spotlight.pill.active." + i, active ? 1.0F : 0.0F);
         // Idle glass first, always: it is the material under the accent, and it is also what a pill falls back to
         // while it is fading out.
         GlassRenderer.drawRoundedGradientBox(
            x,
            this.pillsY,
            width,
            px(PILL_HEIGHT),
            radius,
            radius,
            radius,
            radius,
            UiTheme.withAlpha(0xFFFFFFFF, Math.round((5.0F + 8.0F * hoverT + 6.0F * activeT) * alpha)),
            UiTheme.withAlpha(0xFFFFFFFF, Math.round((2.0F + 5.0F * hoverT + 3.0F * activeT) * alpha)),
            this.rim(UiTheme.scaleAlpha(UiTheme.lerpArgb(this.palettePillIdleBorder, accent,
               Math.max(hoverT * 0.65F, activeT)), alpha)),
            UiTheme.BORDER_THICKNESS,
            UiTheme.glassTopHighlightAlpha(Math.max(hoverT, activeT * 0.6F)) * alpha,
            UiTheme.glassInnerGlowAlpha(Math.max(hoverT, activeT * 0.6F)) * alpha,
            mouseX,
            mouseY,
            this.spotlightAlpha(alpha, 0.40F + 0.45F * hoverT),
            Math.max(px(48.0F), width * 0.9F),
            UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), Math.round(0x74 * alpha))
         );
         if (activeT > 0.02F) {
            // The accent plate rides on top of that glass, and it keeps the glass's own crystal rim so the fill
            // never loses the lit top edge the rest of the palette has.
            GlassRenderer.drawSoftShadow(x, this.pillsY, width, px(PILL_HEIGHT), radius, px(12.0F), px(2.0F),
               UiTheme.withAlpha(accent, Math.round(112.0F * alpha * activeT * this.glowFactor)));
            GlassRenderer.drawRoundedGradientBox(
               x,
               this.pillsY,
               width,
               px(PILL_HEIGHT),
               radius,
               radius,
               radius,
               radius,
               UiTheme.withAlpha(this.paletteAccent, Math.round(0xF6 * alpha * activeT)),
               UiTheme.withAlpha(this.paletteAccentDark, Math.round(0xF6 * alpha * activeT)),
               this.rim(UiTheme.withAlpha(0xFFFFFFFF, Math.round(52.0F * alpha * activeT))),
               UiTheme.BORDER_THICKNESS,
               UiTheme.glassTopHighlightAlpha(0.55F) * alpha * activeT,
               UiTheme.glassInnerGlowAlpha(0.45F) * alpha * activeT,
               mouseX,
               mouseY,
               this.spotlightAlpha(alpha, 0.5F * activeT * this.glowFactor),
               Math.max(px(48.0F), width * 0.9F),
               UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), Math.round(0x8C * alpha * activeT))
            );
         }

         int iconColor = UiTheme.withAlpha(
            UiTheme.lerpArgb(UiTheme.lerpArgb(this.paletteIcon, 0xFFFFFFFF, hoverT), 0xFFFFFFFF, activeT),
            Math.round((235.0F + 5.0F * activeT) * alpha));
         LucideIcon icon = FILTER_ICONS[i];
         if (this.showIcons && icon.isAvailable()) {
            icon.drawCentered(x + px(PILL_PAD_X) + px(PILL_ICON_SIZE) * 0.5F, centerY, px(PILL_ICON_SIZE),
               iconColor, false);
         }

         int labelColor = UiTheme.withAlpha(
            UiTheme.lerpArgb(UiTheme.lerpArgb(this.paletteTextSub, 0xFFFFFFFF, 0.55F * hoverT), 0xFFFFFFFF, activeT),
            Math.round((235.0F + 11.0F * activeT) * alpha));
         float labelX = x + px(PILL_PAD_X) + this.pillIconBlock() + px(PILL_ICON_GAP);
         face.drawString(FILTER_LABELS[i], (double) labelX, (double) (centerY - face.getFontHeight() * 0.5F), labelColor);
         String count = Integer.toString(this.filterCounts[i]);
         int countColor = UiTheme.withAlpha(this.paletteTextDim, Math.round((220.0F + 15.0F * activeT) * alpha));
         float countX = labelX + face.getStringWidth(FILTER_LABELS[i]) + px(PILL_COUNT_GAP);
         countFace.drawString(count, (double) countX, (double) (centerY - countFace.getFontHeight() * 0.5F), countColor);
      }

      this.drawFilterButton(mouseX, mouseY, alpha, accent);
   }

   /**
    * The ghost button at the end of the pill row and the hairline that sets it apart from the pills.
    *
    * <p>WHY it exists at all: the reference shows one, and the client needs it - its nine module families and three
    * other result families do not fit a six pill row, and a filter that can only be reached by typing is not a
    * filter. It carries the accent while the active filter is one of the ones it holds, so the row never hides
    * which filter is applied.</p>
    */
   private void drawFilterButton(int mouseX, int mouseY, float alpha, int accent) {
      float size = px(FILTER_BUTTON_SIZE);
      float dividerX = this.filterButtonX - px(FILTER_DIVIDER_GAP);
      float dividerTop = this.pillsY + px(PILL_HEIGHT) * 0.16F;
      float dividerBottom = this.pillsY + px(PILL_HEIGHT) * 0.84F;
      // A glass rule, vertically: a lit hairline with a dark counter-line one pixel to its right, which is what
      // gives a crystal edge its depth. Never an alpha-stamped theme colour - the theme's border carries its own
      // (low) alpha, and stamping 0xFF over it would draw a solid white bar between two pills.
      this.drawGlassRule(dividerX, dividerTop, dividerX, dividerBottom, alpha);

      float hoverT = UiTheme.smoothState("spotlight.filters", this.overFilterButton(mouseX, mouseY) ? 1.0F : 0.0F);
      boolean active = this.filterIndex >= PILL_SLOTS;
      float lift = Math.max(hoverT, active || this.popoverOpen ? 1.0F : 0.0F);
      GlassRenderer.drawMenuGlassBox(this.filterButtonX, this.filterButtonY, size, size, px(FILTER_BUTTON_RADIUS),
         UiTheme.withAlpha(0xFFFFFFFF, Math.round((5.0F + 8.0F * hoverT) * alpha)),
         UiTheme.withAlpha(0xFFFFFFFF, Math.round((2.0F + 5.0F * hoverT) * alpha)),
         this.rim(UiTheme.scaleAlpha(UiTheme.lerpArgb(this.palettePillIdleBorder, accent, lift), alpha)),
         UiTheme.BORDER_THICKNESS,
         mouseX,
         mouseY,
         this.spotlightAlpha(alpha, 0.35F + 0.45F * lift),
         size * 1.6F,
         UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), Math.round(0x74 * alpha)));
      LucideIcon icon = LucideIcon.SLIDERS_HORIZONTAL;
      if (icon.isAvailable()) {
         icon.drawCentered(this.filterButtonX + size * 0.5F, this.filterButtonY + size * 0.5F, px(13.5F),
            UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteIcon, 0xFFFFFFFF, 0.5F * lift), Math.round(235.0F * alpha)),
            false);
      }
   }

   /**
    * One glass rule: a single sub-pixel hairline, brightest in its middle and faded to nothing at both ends.
    *
    * <p>WHY it is one line and no longer two: the rule used to be a lit hairline with a dark counter-line one
    * pixel beside it - the classic crystal-edge trick - which is the right way to draw a <em>rim</em>, where the
    * two lines together describe an edge, and the wrong way to draw a division inside a list. Against a 22 px row
    * that was two designed pixels of furniture between every pair of rows, and with nine rows on screen it read as
    * a ladder. One line at sub-pixel weight is the honest answer to "make the dividers thinner": it is thinner
    * than any 1 px line at any palette scale, and the SDF primitive covers it partially, so it lands as a crisp
    * fine line rather than as a smudge.</p>
    *
    * <p>WHY the ends fade: a full-width rule on a translucent sheet is a hard stop at both edges of the panel,
    * which reads as a seam between two panes rather than as a division between two rows. Fading the line from its
    * middle outwards lets it dissolve into the glass before it can reach the panel's silhouette, so the palette
    * still reads as one sheet with a list on it instead of a stack of rows inside a frame. It takes two mirrored
    * gradient halves rather than one gradient, because a single gradient can only fade in one direction.</p>
    *
    * <p>WHY it is one method for both call sites: the vertical divider before the "more filters" button and the
    * rule under every row both hand it two points, and both want the same weight, the same fade and the same
    * response to the "Palette Outline" knob.</p>
    */
   private void drawGlassRule(float x1, float y1, float x2, float y2, float alpha) {
      // The Palette Outline knob owns this line together with the rest of the palette's edges: a player who asks
      // for a palette without outlines is asking for a palette without rules.
      float strength = alpha * this.outlineFactor;
      if (strength <= 0.004F) {
         return;
      }

      int center = UiTheme.withAlpha(0xFFFFFFFF, Math.round(RULE_PEAK_ALPHA * strength));
      int nothing = UiTheme.withAlpha(0xFFFFFFFF, 0);
      float thickness = RULE_THICKNESS;
      float radius = thickness * 0.5F;
      if (Math.abs(x2 - x1) >= Math.abs(y2 - y1)) {
         float left = Math.min(x1, x2);
         float right = Math.max(x1, x2);
         float middle = left + (right - left) * 0.5F;
         float top = y1 - thickness * 0.5F;
         GlassRenderer.drawRoundedGradientBoxHorizontal(left, top, middle - left, thickness, radius,
            nothing, center, 1.0F);
         GlassRenderer.drawRoundedGradientBoxHorizontal(middle, top, right - middle, thickness, radius,
            center, nothing, 1.0F);
      } else {
         float top = Math.min(y1, y2);
         float bottom = Math.max(y1, y2);
         float middle = top + (bottom - top) * 0.5F;
         float left = x1 - thickness * 0.5F;
         GlassRenderer.drawRoundedGradientBox(left, top, thickness, middle - top, radius, nothing, center,
            0, 0.0F, 0.0F);
         GlassRenderer.drawRoundedGradientBox(left, middle, thickness, bottom - middle, radius, center, nothing,
            0, 0.0F, 0.0F);
      }
   }

   /**
    * The popover with the filters that are not pills, drawn above the list it covers.
    *
    * <p>WHY it is opaque where the panel is translucent: it floats over rows of text, and any transparency there
    * would put two texts on top of each other. It keeps the panel's palette and radius so it still reads as part
    * of the same object.</p>
    */
   private void drawFilterPopover(int mouseX, int mouseY, float alpha, int accent) {
      // The popover has its own envelope: it drops out of the button that opened it over ~130 ms and folds back
      // into it on close, which is the difference between "a menu appeared somewhere" and "this button opened
      // this menu". Once the fold-back has finished there is nothing left to draw, so a closed popover costs
      // nothing at all.
      float open = UiTheme.smoothState("spotlight.popover", this.popoverOpen ? 1.0F : 0.0F);
      if (open <= 0.015F) {
         return;
      }
      float t = UiAnimation.easeOutQuint(open);
      float popAlpha = alpha * t;
      // It hangs from its anchor: the last 10 % of the way down is the arrival, so the sheet reads as leaving the
      // button's edge rather than growing out of its own centre.
      float yOffset = -px(8.0F) * (1.0F - t);
      float radius = px(POPOVER_RADIUS);
      GlassRenderer.drawSoftShadow(this.popoverX, this.popoverY + yOffset, this.popoverWidth, this.popoverHeight,
         radius, px(22.0F) * (0.7F + 0.3F * t), px(6.0F),
         UiTheme.withAlpha(0x000000, Math.round(150.0F * popAlpha)));
      // Still the most opaque surface of the palette - it floats over rows of text, and two texts on top of each
      // other is the one thing glass may never cost - but it is now cut from the theme's glass and carries the
      // same lit rim, catchlight and interior glow as everything else, so it is a sheet of the same material seen
      // closer, not a flat panel.
      GlassRenderer.drawRoundedGradientBox(
         this.popoverX,
         this.popoverY + yOffset,
         this.popoverWidth,
         this.popoverHeight,
         radius,
         radius,
         radius,
         radius,
         UiTheme.withAlpha(this.paletteBodyTop, Math.round(0xE8 * popAlpha)),
         UiTheme.withAlpha(this.paletteBodyBottom, Math.round(0xF0 * popAlpha)),
         this.rim(UiTheme.scaleAlpha(this.palettePillIdleBorder, popAlpha)),
         UiTheme.BORDER_THICKNESS,
         UiTheme.glassTopHighlightAlpha(0.35F) * popAlpha,
         UiTheme.glassInnerGlowAlpha(0.35F) * popAlpha,
         mouseX,
         mouseY,
         this.spotlightAlpha(popAlpha, 0.55F * t),
         this.popoverWidth * 0.7F,
         UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), Math.round(0x7A * popAlpha))
      );

      InterFontUtil face = facePill;
      InterFontUtil countFace = faceCaption;
      if (face == null || countFace == null) {
         return;
      }
      int hoveredSlot = this.popoverSlotAt(mouseX, mouseY);
      float rowX = this.popoverX + px(POPOVER_PAD);
      float rowWidth = this.popoverWidth - px(POPOVER_PAD) * 2.0F;
      for (int slot = PILL_SLOTS; slot < FILTER_SLOTS; slot++) {
         float rowY = this.popoverY + yOffset + px(POPOVER_PAD)
            + (float) (slot - PILL_SLOTS) * px(POPOVER_ROW_HEIGHT);
         boolean active = slot == this.filterIndex;
         // The rows cascade in behind the sheet: each one starts a little later than the one above it, so the
         // menu unrolls instead of appearing as a block of text.
         float rowIn = UiAnimation.easeOutCubic(
            UiAnimation.clamp01((open - 0.10F - (slot - PILL_SLOTS) * 0.045F) / 0.55F));
         float rowAlpha = alpha * rowIn;
         float rowT = UiTheme.smoothState("spotlight.filterRow." + slot,
            hoveredSlot == slot || active ? 1.0F : 0.0F);
         if (rowT > 0.02F) {
            // A glass highlight, not a flat rect: lit on top, settling towards the bottom, so a hovered row inside
            // the popover answers the pointer the same way a hovered row in the list does.
            GlassRenderer.drawRoundedGradientBox(
               rowX,
               rowY,
               rowWidth,
               px(POPOVER_ROW_HEIGHT),
               radius * 0.55F,
               radius * 0.55F,
               radius * 0.55F,
               radius * 0.55F,
               UiTheme.withAlpha(active ? this.paletteRowSelected : 0xFFFFFFFF,
                  Math.round((active ? 40.0F : 16.0F) * rowAlpha * rowT)),
               UiTheme.withAlpha(active ? this.paletteRowSelected : 0xFFFFFFFF,
                  Math.round((active ? 26.0F : 8.0F) * rowAlpha * rowT)),
               active ? this.rim(
                  UiTheme.scaleAlpha(UiTheme.lerpArgb(this.palettePillIdleBorder, accent, 0.8F), rowAlpha * rowT))
                  : 0,
               UiTheme.BORDER_THICKNESS,
               UiTheme.glassTopHighlightAlpha(rowT * 0.5F) * rowAlpha,
               UiTheme.glassInnerGlowAlpha(rowT * 0.5F) * rowAlpha,
               mouseX,
               mouseY,
               this.spotlightAlpha(rowAlpha, 0.30F * rowT),
               rowWidth * 0.6F,
               UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), Math.round(0x50 * rowAlpha))
            );
            GlassRenderer.drawRoundedRect(rowX, rowY, rowWidth, px(POPOVER_ROW_HEIGHT), radius * 0.55F,
               UiTheme.withAlpha(active ? accent : 0xFFFFFFFF,
                  Math.round((active ? 26.0F : 10.0F) * rowAlpha * rowT)));
         }
         float centerY = rowY + px(POPOVER_ROW_HEIGHT) * 0.5F;
         LucideIcon icon = FILTER_ICONS[slot];
         if (icon.isAvailable()) {
            icon.drawCentered(this.popoverX + px(POPOVER_ICON_COLUMN), centerY, px(POPOVER_ICON_SIZE),
               UiTheme.withAlpha(active ? UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.35F) : this.paletteIcon,
                  Math.round(238.0F * rowAlpha)), false);
         }
         face.drawString(FILTER_LABELS[slot], (double) (this.popoverX + px(POPOVER_ICON_COLUMN) + px(22.0F)),
            (double) (centerY - face.getFontHeight() * 0.5F),
            UiTheme.withAlpha(active ? 0xFFFFFFFF : this.paletteTextSub, Math.round(238.0F * rowAlpha)));
         String count = Integer.toString(this.filterCounts[slot]);
         float countX = this.popoverX + this.popoverWidth - px(POPOVER_PAD) - px(14.0F)
            - countFace.getStringWidth(count);
         countFace.drawString(count, (double) countX, (double) (centerY - countFace.getFontHeight() * 0.5F),
            UiTheme.withAlpha(this.paletteTextDim, Math.round(230.0F * rowAlpha)));
      }
   }

   /**
    * Draws the result list, clipped to its own rectangle.
    *
    * <p>WHY the clip: the list is drawn at a fractional scroll position while it glides (see {@link #scrollDraw}),
    * so the top row is usually partly above the list and the bottom one partly below. The rows tile the list
    * exactly, which is why nothing was clipped while the offset was an integer; with a glide the edge rows have to
    * be cut at the list's bounds or the one above bleeds into the pill row. The clip is the same
    * {@code AugustusGuiScreen} scissor helper the rest of the client's lists use, in GUI pixels.
    *
    * <p>WHY the loop starts one row above the logical position and runs one row past the visible capacity: those
    * are the two partly visible rows. Both are inside the clip, so the extra work is two rows of text, and without
    * them the list would show a sliver of background at its top edge while it moves.
    */
   private void drawRows(int mouseX, int mouseY, float alpha, int accent) {
      if (this.results.isEmpty()) {
         this.drawEmptyState(alpha);
         return;
      }
      int left = Math.round(this.listX) - Math.round(px(2.0F));
      int right = Math.round(this.listX + this.listWidth) + Math.round(px(2.0F));
      int top = Math.round(this.listY);
      int bottom = Math.round(this.listY + this.listHeight);
      AugustusGuiScreen.enableScissor(left, top, right, bottom);
      try {
         int first = Math.max(0, (int) Math.floor((double) this.scrollDraw));
         int last = Math.min(this.results.size() - 1, first + this.rowCapacity);
         for (int i = first; i <= last; i++) {
            this.drawRow(this.results.get(i), i, mouseX, mouseY, alpha, accent);
         }
      } finally {
         AugustusGuiScreen.disableScissor();
      }
   }

   /**
    * One result row: a strip of the sheet that lifts to glass under the pointer and to a marked glass under the
    * selection, with the list's rule along its bottom edge.
    *
    * <p>WHY the hovered row is a glass box and not a tint: a list of twelve rows is mostly empty sheet, and a flat
    * tint on one of them reads as a rectangle painted over the panel. The primitive below is the same one the
    * palette's panel, its pills and its buttons use - a gradient fill, a crystal rim derived from the accent
    * (bright top arc, dimmer bottom), the interior glow of the material and a highlight that follows the cursor -
    * so a hovered row is the panel's own material catching the light, which is what "the hover is glass too" means
    * once it is actually drawn.
    *
    * <p>WHY the reveal offsets only the <em>content</em>: the row's rectangle is the hit-testable thing and must
    * stay where it is; the glyph, the text and the switch slide in from a few pixels to the right of where they
    * settle. That is the stagger of the entrance (see {@link #listReveal()}) without ever moving a click target.
    */
   private void drawRow(SpotlightEntry entry, int resultIndex, int mouseX, int mouseY, float alpha, int accent) {
      float rowX = this.listX;
      float rowY = this.rowTop(resultIndex);
      // Every row stops one scrollbar lane short of the list's right edge, so the bar never lands on a row's
      // outline, its switch or its hairline (see ROW_RIGHT_GUTTER).
      float rowW = this.listWidth - px(ROW_RIGHT_GUTTER);
      float rowH = px(ROW_HEIGHT);
      float radius = px(ROW_RADIUS);
      boolean selected = resultIndex == this.selectedIndex;
      boolean hovered = resultIndex == this.hoveredRow;
      // The stagger: rows arrive one after another, each over the same short window. `reveal` is this row's own
      // 0..1, and it multiplies the row's whole alpha below, so a row fades and slides in rather than popping.
      int firstVisible = Math.max(0, (int) Math.floor((double) this.scrollDraw));
      float stagger = Math.min(0.5F, Math.max(0, resultIndex - firstVisible) * 0.055F);
      float reveal = UiAnimation.easeOutQuint(
         UiAnimation.clamp01((this.listReveal() - stagger) / Math.max(0.05F, 1.0F - stagger)));
      float rowAlpha = alpha * reveal;
      if (rowAlpha <= 0.004F) {
         return;
      }
      // Selection and hover are both animated, and keyed on the entry rather than on the row index: the list
      // scrolls, and a state keyed by position would hand one module's animation to whatever row landed there.
      float hoverT = UiTheme.smoothState(entry.getStateKey(), hovered ? 1.0F : 0.0F);
      float selT = UiTheme.smoothState(entry.getStateKey() + ".selected", selected ? 1.0F : 0.0F);
      float hot = Math.max(selT, hoverT * 0.62F);
      float slide = (1.0F - reveal) * px(9.0F);

      if (selT > 0.02F) {
         // The marked row's bloom: a row that carries the accent reads as lit only if its light spills, and the
         // primitive's interior glow cannot leave the silhouette. Offset 0 so the halo is symmetric, i.e. an aura
         // rather than a shadow. Scaled by the player's Palette Glow, like every other light in here.
         GlassRenderer.drawSoftShadow(rowX, rowY, rowW, rowH, radius, px(14.0F) * (0.7F + 0.3F * this.glowFactor),
            0.0F, UiTheme.withAlpha(this.paletteRowSelectedBorder,
               Math.round(74.0F * rowAlpha * selT * this.glowFactor)));
      }
      if (hot > 0.02F) {
         // One call draws the whole row surface: the veil (white on hover, the accent's own lifted veil when
         // marked), the crystal rim - which the primitive derives per edge, so the top arc is brighter than the
         // bottom - the top catchlight, the interior bottom glow and the cursor's highlight travelling across it.
         int veil = UiTheme.lerpArgb(0xFFFFFFFF, this.paletteRowSelected, UiAnimation.clamp01(selT));
         int fillTop = UiTheme.withAlpha(veil, Math.round((5.0F + 12.0F * hoverT + 30.0F * selT) * rowAlpha));
         int fillBottom = UiTheme.withAlpha(veil, Math.round((2.0F + 6.0F * hoverT + 15.0F * selT) * rowAlpha));
         int rim = this.rim(UiTheme.scaleAlpha(
            UiTheme.lerpArgb(
               UiTheme.lerpArgb(this.palettePillIdleBorder, accent, hoverT * 0.55F),
               this.paletteRowSelectedBorder,
               selT),
            rowAlpha));
         GlassRenderer.drawRoundedGradientBox(
            rowX,
            rowY,
            rowW,
            rowH,
            radius,
            radius,
            radius,
            radius,
            fillTop,
            fillBottom,
            rim,
            UiTheme.BORDER_THICKNESS,
            UiTheme.glassTopHighlightAlpha(hot) * rowAlpha,
            UiTheme.glassInnerGlowAlpha(hot) * rowAlpha,
            mouseX,
            mouseY,
            this.spotlightAlpha(rowAlpha, 0.55F * hot),
            Math.max(px(70.0F), rowH * 3.4F),
            UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.62F), Math.round(0x66 * rowAlpha))
         );
      }
      if (selT > 0.02F) {
         // The accent rail the reference puts inside the left edge of the marked row: a rounded bar, inset from
         // the row's own border so it reads as a mark on the row rather than as its edge. It grows out of the
         // row's middle as the selection arrives instead of appearing full length.
         float railH = rowH * 0.68F * UiAnimation.easeOutCubic(selT);
         GlassRenderer.drawRoundedRect(rowX + px(ROW_RAIL_INSET), rowY + (rowH - railH) * 0.5F, px(ROW_RAIL_WIDTH),
            railH, px(ROW_RAIL_WIDTH) * 0.5F,
            UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.18F), Math.round(238.0F * rowAlpha * selT)));
      }

      float centerY = rowY + rowH * 0.5F;
      LucideIcon icon = entry.getIcon();
      if (this.showIcons && icon != null && icon.isAvailable()) {
         int iconColor = UiTheme.withAlpha(
            UiTheme.lerpArgb(this.paletteIcon, UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.42F), UiAnimation.clamp01(hot)),
            Math.round((238.0F + 12.0F * hot) * rowAlpha));
         icon.drawCentered(rowX + px(ROW_ICON_CENTER) + slide, centerY, px(ROW_ICON_SIZE), iconColor, false);
      }

      // The right-hand control decides how much room the text block gets, so it is measured first.
      float textRight = rowX + rowW - px(ROW_RIGHT_PAD);
      if (entry.getKind() == SpotlightEntry.Kind.MODULE) {
         textRight = this.drawModuleSwitch(entry, rowX, rowY, rowW, mouseX, mouseY, rowAlpha, accent, hot)
            - slide;
      } else {
         LucideIcon chevron = LucideIcon.CHEVRON_RIGHT;
         if (chevron.isAvailable()) {
            int chevronColor = UiTheme.withAlpha(
               UiTheme.lerpArgb(this.paletteTextDim, UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.30F),
                  UiAnimation.clamp01(hot * 1.4F)),
               Math.round((220.0F + 20.0F * hot) * rowAlpha));
            // The chevron leans into the row while it is hot: a couple of pixels of travel is the whole gesture.
            chevron.drawCentered(rowX + rowW - px(ROW_RIGHT_PAD) - px(8.0F) - slide + px(2.0F) * hot, centerY,
               px(18.0F), chevronColor, false);
         }
         textRight = rowX + rowW - px(ROW_RIGHT_PAD) - px(24.0F) - slide;
      }

      InterFontUtil labelFace = faceLabel;
      InterFontUtil descFace = faceDesc;
      if (labelFace == null || descFace == null) {
         return;
      }
      float textX = rowX + px(ROW_TEXT_COLUMN) + slide;
      float maxWidth = Math.max(px(40.0F), textRight - textX);
      String description = this.descriptionOf(entry);
      float gap = px(2.5F);
      float blockHeight = labelFace.getFontHeight() + gap + descFace.getFontHeight();
      float top = rowY + (rowH - blockHeight) * 0.5F;

      labelFace.drawString(
         ClientMenuTab.menuFit(labelFace, entry.getLabel(), maxWidth),
         (double) textX,
         (double) top,
         UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteTextPrimary, 0xFFFFFFFF, 0.45F * hot),
            Math.round((240.0F + 15.0F * hot) * rowAlpha))
      );
      descFace.drawString(
         ClientMenuTab.menuFit(descFace, description, maxWidth),
         (double) textX,
         (double) (top + labelFace.getFontHeight() + gap),
         UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteTextMuted, this.paletteTextSub, hot),
            Math.round((215.0F + 20.0F * hot) * rowAlpha))
      );

      // The rule between two rows: a glass hairline, never around a row that is marked or hovered - those carry
      // their own crystal rim, and drawing both would box the row in two edges of different weight.
      int next = resultIndex + 1;
      if (next < this.results.size() && selT < 0.06F && next != this.selectedIndex) {
         // On the row's own bottom edge, not one pixel below it: the rows tile the list, so a rule drawn past the
         // edge would fall on the next row's fill and read as a two-pixel line.
         float lineY = rowY + rowH - 1.0F;
         this.drawGlassRule(rowX + px(ROW_SEPARATOR_INSET), lineY, rowX + rowW, lineY, rowAlpha * (1.0F - selT));
      }
   }
   /**
    * The second line of a row: the entry's own description when the index could provide one, a short line per
    * family otherwise. A row with an empty second line reads as a layout bug, so the fallback is total.
    */
   private String descriptionOf(SpotlightEntry entry) {
      String description = entry.getDescription();
      if (description != null && !description.isEmpty()) {
         return description;
      }
      switch (entry.getKind()) {
         case MODULE:
            return "Módulo del cliente";
         case CONFIG:
            return "Cargar config local";
         case TAB:
            return "Abrir esta pestaña del menú";
         case USER:
            return "Escribir un mensaje privado por IRC";
         case DM:
            return "Enviar un mensaje privado ahora";
         default:
            return "";
      }
   }

   /**
    * The module row's ON/OFF switch: a pill track, a white knob, and the state word in a chip beside it.
    *
    * <p>Drawn here rather than through {@code ModernToggleSwitch} on purpose: that component owns its animation
    * state per instance, and a palette that scrolls would hand one instance a different module's row from one
    * frame to the next, so the knob would animate from the previous occupant's side. Keying the transition on
    * the entry's own state key (the mechanism this file already uses for hover) keeps every row's knob honest
    * and holds no state that outlives the list.</p>
    *
    * @return the x the row's text block must stop before, so the state chip never collides with the name
    */
   private float drawModuleSwitch(
      SpotlightEntry entry,
      float rowX,
      float rowY,
      float rowW,
      int mouseX,
      int mouseY,
      float alpha,
      int accent,
      float rowHeat
   ) {
      float width = px(SWITCH_WIDTH);
      float height = px(SWITCH_HEIGHT);
      float x = this.switchX(rowX, rowW);
      float y = rowY + (px(ROW_HEIGHT) - height) * 0.5F;
      float radius = height * 0.5F;
      boolean on = entry.isActive();
      float stateT = UiTheme.smoothState(entry.getStateKey() + ".switch", on ? 1.0F : 0.0F);
      float hoverT = UiTheme.smoothState(entry.getStateKey() + ".switchHover",
         this.overSwitch(entry, rowY, mouseX, mouseY) ? 1.0F : 0.0F);
      // The pulse of a module that was just flipped: the knob overshoots its stop, the track throws a ring of
      // accent light and the ON/OFF word brightens, all decaying over ~450 ms. It is keyed on the entry (see
      // switchPulse), so a toggle that happens while the list is scrolling lands on the module that was toggled
      // and not on whatever row is now at that index.
      float pulse = this.switchPulse(entry);
      if (pulse > 0.01F) {
         GlassRenderer.drawSoftShadow(x - px(3.0F), y - px(3.0F), width + px(6.0F), height + px(6.0F), radius,
            px(9.0F) * pulse, 0.0F,
            UiTheme.withAlpha(accent, Math.round(120.0F * alpha * pulse * Math.max(0.4F, this.glowFactor))));
      }

      int trackFill = UiTheme.withAlpha(UiTheme.lerpArgb(paletteSwitchOff, paletteSwitchOn, stateT),
         Math.round(0xF4 * alpha));
      int trackBorder = this.rim(UiTheme.scaleAlpha(
         UiTheme.lerpArgb(palettePillIdleBorder, accent, Math.max(stateT, Math.max(hoverT * 0.5F, pulse))), alpha));
      GlassRenderer.drawRoundedGradientBox(x, y, width, height, radius, radius, radius, radius,
         trackFill, UiTheme.scaleAlpha(trackFill, 0.88F), trackBorder, UiTheme.BORDER_THICKNESS,
         UiTheme.glassTopHighlightAlpha(0.2F + 0.4F * stateT) * alpha,
         UiTheme.glassInnerGlowAlpha(0.15F + 0.3F * stateT) * alpha,
         mouseX, mouseY,
         this.spotlightAlpha(alpha, 0.25F + 0.35F * Math.max(hoverT, rowHeat * 0.5F)),
         width * 0.9F,
         UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), Math.round(0x50 * alpha)));

      float pad = px(SWITCH_KNOB_PAD);
      float knob = height - pad * 2.0F;
      float eased = UiAnimation.easeOutCubic(stateT);
      float travel = width - pad * 2.0F - knob;
      // The knob over-centres for a moment after a flip and settles back: 12 % of its own size, on the same
      // pulse, which is the whole difference between a switch that was flipped and a switch that redrew.
      float knobSize = knob * (1.0F + 0.12F * UiAnimation.easeOutCubic(pulse));
      float knobX = x + pad + travel * eased - (knobSize - knob) * 0.5F;
      float knobY = y + pad - (knobSize - knob) * 0.5F;
      GlassRenderer.drawSoftShadow(knobX, knobY, knobSize, knobSize, knobSize * 0.5F, px(5.0F), px(0.8F),
         UiTheme.withAlpha(0x000000, Math.round(110.0F * alpha)));
      GlassRenderer.drawRoundedBox(knobX, knobY, knobSize, knobSize, knobSize * 0.5F,
         UiTheme.withAlpha(0xFFFFFFFF, Math.round((232.0F + 23.0F * stateT) * alpha)),
         UiTheme.withAlpha(UiTheme.lerpArgb(0x000000, accent, pulse * 0.5F), Math.round(40.0F * alpha)),
         px(1.0F));

      // The state word in its own chip, left of the track: the reference labels the switch, and a bare pill in
      // a tall row leaves the player guessing which side means on. The player can drop the word; the track keeps
      // its own colour and knob position either way, so the state stays readable.
      String state = on ? "ON" : "OFF";
      if (!this.showStateChips) {
         return x - px(16.0F);
      }
      float chipWidth = this.drawChip(faceState, state, x - px(STATE_CHIP_GAP), y + height * 0.5F,
         px(STATE_CHIP_HEIGHT), alpha,
         on ? UiTheme.withAlpha(accent, Math.round((0x3C + 0x30 * pulse) * alpha))
            : UiTheme.withAlpha(paletteStateChipOff, Math.round(0xF0 * alpha)),
         on ? UiTheme.scaleAlpha(accent, alpha * (0.55F + 0.45F * pulse)) : 0,
         on ? UiTheme.withAlpha(0xFFC9B5FF, Math.round(250.0F * alpha))
            : UiTheme.withAlpha(paletteTextDim, Math.round(240.0F * alpha)),
         mouseX, mouseY);
      return x - px(STATE_CHIP_GAP) - chipWidth - px(16.0F);
   }

   /**
    * How strongly a module row is still pulsing from its last flip, 1 at the moment of the flip and 0 after 450 ms.
    *
    * <p>WHY this is a clock and a key rather than a per-entry field: {@link SpotlightEntry} is a plain data holder
    * that the palette rebuilds and reorders freely, so storing an animation timer on it would either be lost on the
    * next refilter or travel with a module it no longer describes. One timestamp plus the state key of the entry
    * that was flipped is enough to light exactly the row that changed, wherever it is drawn.</p>
    */
   private float switchPulse(SpotlightEntry entry) {
      if (this.lastToggleKey == null || entry == null || !this.lastToggleKey.equals(entry.getStateKey())) {
         return 0.0F;
      }
      float seconds = (System.nanoTime() - this.lastToggleNanos) / 1.0E9F;
      return UiAnimation.clamp01(1.0F - seconds / 0.45F);
   }

   private void drawEmptyState(float alpha) {
      InterFontUtil face = faceSubtitle;
      if (face == null) {
         return;
      }
      String text;
      if (!this.buffer.trim().isEmpty()) {
         text = "Sin resultados para «" + this.buffer.trim() + "»";
      } else if (this.filterIndex == SLOT_FAVORITES) {
         // The favorites store starts empty on a fresh client, so the empty state is where the feature explains
         // itself: there is no star column in the reference's row to hover for a tooltip.
         text = "Nada en Favoritos · clic derecho en un módulo lo marca";
      } else if (this.filterIndex != SLOT_ALL) {
         text = "Nada en " + FILTER_LABELS[this.filterIndex] + " · Tab cambia de filtro";
      } else {
         text = this.busyHint();
      }
      String fitted = ClientMenuTab.menuFit(face, text, this.listWidth - px(48.0F));
      // The empty state arrives with the list it replaces: it fades up from a couple of pixels lower, on the same
      // reveal clock, so "nothing found" is a state the palette enters rather than a string that gets swapped in.
      float reveal = UiAnimation.easeOutQuint(this.listReveal());
      if (reveal <= 0.01F) {
         return;
      }
      float x = this.listX + (this.listWidth - face.getStringWidth(fitted)) * 0.5F;
      float y = this.listY + (this.listHeight - face.getFontHeight()) * 0.5F + (1.0F - reveal) * px(4.0F);
      face.drawString(fitted, (double) x, (double) y,
         UiTheme.withAlpha(this.paletteTextMuted, Math.round(240.0F * alpha * reveal)));
   }

   /** What an empty palette says about itself, drawn in place of a result list. */
   private String busyHint() {
      if (this.filterCounts[SLOT_ALL] == 0) {
         return "El cliente aún no ha cargado módulos";
      }
      StringBuilder hint = new StringBuilder("Empieza a escribir");
      if (this.totalModules > 0) {
         hint.append(" · módulos");
      }
      if (this.filterCounts[SLOT_CONFIGS] > 0) {
         hint.append(" · configs");
      }
      if (this.filterCounts[SLOT_TABS] > 0) {
         hint.append(" · tabs");
      }
      if (this.filterCounts[SLOT_USERS] > 0) {
         hint.append(" · usuarios IRC");
      }
      hint.append(" · dm <nick> <mensaje>");
      return hint.toString();
   }

   private void drawDmBody(float alpha) {
      InterFontUtil face = faceSubtitle;
      if (face == null) {
         return;
      }
      String target = this.dmTarget == null ? "" : this.dmTarget;
      String line = "Mensaje privado a " + target;
      String fitted = ClientMenuTab.menuFit(face, line, this.listWidth - px(24.0F));
      face.drawString(fitted, (double) this.listX, (double) (this.listY + px(2.0F)),
         UiTheme.withAlpha(this.paletteTextSub, Math.round(240.0F * alpha)));

      InterFontUtil hint = faceCaption;
      if (hint != null) {
         String sub = "Enter lo envía por IRC · Esc vuelve a la búsqueda";
         String fittedSub = ClientMenuTab.menuFit(hint, sub, this.listWidth - px(24.0F));
         hint.drawString(fittedSub, (double) this.listX,
            (double) (this.listY + px(4.0F) + face.getFontHeight()),
            UiTheme.scaleAlpha(UiTheme.menuTextDimArgb(), alpha));
      }
      // No plate around the two lines: an empty well would read as a list with nothing in it. The accent is
      // carried by the DM chip in the field above, which is where the eye already is.
   }

   /**
    * The list's own scrollbar: a violet thumb on a rounded track, only when there is something to scroll.
    *
    * <p>WHY the thumb rides the drawn scroll position and not the logical one: the list glides (see
    * {@link #scrollDraw}), and a bar that jumps a whole row at a time while the rows are mid-glide reads as two
    * lists moving at different speeds. It also fades up while the pointer is near the list or a scroll just
    * happened, and sinks to a quiet resting alpha otherwise, so the rail is there when it is needed and out of
    * the way when it is not.</p>
    */
   private void drawScrollBar(float alpha, int accent) {
      int total = this.results.size();
      if (this.rowCapacity <= 0 || total <= this.rowCapacity) {
         return;
      }
      float width = px(SCROLLBAR_WIDTH);
      float radius = width * 0.5F;
      this.scrollTrackX = this.listX + this.listWidth - px(SCROLLBAR_RIGHT_PAD) - width;
      this.scrollThumbHeight = Math.max(px(28.0F), this.listHeight * (float) this.rowCapacity / (float) total);
      int maxScroll = total - this.rowCapacity;
      float travel = this.listHeight - this.scrollThumbHeight;
      float fraction = maxScroll <= 0 ? 0.0F : this.scrollDraw / (float) maxScroll;
      this.scrollThumbY = this.listY + travel * UiAnimation.clamp01(fraction);
      // Scrolling is activity: the rail brightens for a moment after a notch or a page, then settles. `attention`
      // is 1 while the pointer is over the list and decays from 1 after a scroll, so the bar is legible exactly
      // when the player is looking at it.
      float attention = Math.max(UiTheme.smoothState("spotlight.scrollHover",
         this.overList(this.lastMouseX, this.lastMouseY) ? 1.0F : 0.0F), this.scrollActivity());
      this.scrollThumbHeight = this.scrollThumbHeight * (0.94F + 0.06F * attention);
      GlassRenderer.drawRoundedRect(this.scrollTrackX, this.listY, width, this.listHeight, radius,
         UiTheme.withAlpha(this.paletteSeparator, Math.round((0x2E + 0x24 * attention) * alpha)));
      GlassRenderer.drawSoftShadow(this.scrollTrackX, this.scrollThumbY, width, this.scrollThumbHeight, radius,
         px(6.0F) * (0.6F + 0.4F * attention), 0.0F,
         UiTheme.withAlpha(this.paletteScrollbar, Math.round(120.0F * alpha * (0.5F + 0.5F * attention))));
      GlassRenderer.drawRoundedRect(this.scrollTrackX, this.scrollThumbY, width, this.scrollThumbHeight, radius,
         UiTheme.withAlpha(this.paletteScrollbar, Math.round((0x96 + 0x5A * attention) * alpha)));
   }

   /** True while the pointer is inside the result list's rectangle. */
   private boolean overList(float mouseX, float mouseY) {
      return mouseX >= this.listX && mouseX <= this.listX + this.listWidth
         && mouseY >= this.listY && mouseY <= this.listY + this.listHeight;
   }

   /** 1 right after the list scrolled, decaying to 0 over ~700 ms: how much the scrollbar should show itself. */
   private float scrollActivity() {
      if (this.lastScrollNanos <= 0L) {
         return 0.0F;
      }
      float seconds = (System.nanoTime() - this.lastScrollNanos) / 1.0E9F;
      return UiAnimation.clamp01(1.0F - seconds / 0.70F);
   }

   /**
    * The footer: the panel's own inventory on the left (how many modules the client has, how many are on) and the
    * reference's two buttons on the right - "Recargar" rebuilds the index, "Aplicar" runs the selected row.
    *
    * <p>A transient status - "Activado KillAura", "No se pudo enviar..." - is drawn as a second line under the
    * counts instead of replacing them: the counts are the palette's only live read of the client, and a status
    * that evicted them for four seconds would leave the footer with nothing to say about the list.</p>
    */
   private void drawFooter(int mouseX, int mouseY, float alpha, int accent) {
      // The buttons first: they own the right end of the footer, and the counts have to fit left of them.
      this.drawFooterButton(this.applyButtonX, this.applyButtonWidth, FOOTER_APPLY, LucideIcon.CHECK, true,
         this.overApplyButton(mouseX, mouseY), alpha, accent, mouseX, mouseY);
      this.drawFooterButton(this.refreshButtonX, this.refreshButtonWidth, FOOTER_REFRESH, LucideIcon.REFRESH_CW,
         false, this.overRefreshButton(mouseX, mouseY), alpha, accent, mouseX, mouseY);

      InterFontUtil face = faceCaption;
      if (face == null) {
         return;
      }

      boolean hasStatus = this.statusMessage != null && !this.statusMessage.isEmpty()
         && System.currentTimeMillis() < this.statusUntilMs;
      // The status line does not just appear: it slides up a couple of pixels and fades in, and it fades back out
      // in its last 400 ms instead of vanishing. A line of feedback that pops in and out is the one thing in this
      // footer the eye catches on every module flip, so it is the one that most needed a curve.
      float statusT = UiTheme.smoothStateAt("spotlight.status", hasStatus ? 1.0F : 0.0F, 18.0F);
      if (hasStatus) {
         long left = this.statusUntilMs - System.currentTimeMillis();
         statusT *= UiAnimation.clamp01((float) left / 420.0F);
      }
      float lineHeight = face.getFontHeight();
      float blockHeight = face.getFontHeight() * (1.0F + statusT) + px(MIN_LIST_LINE_GAP) * statusT;
      float top = this.footerY + (px(FOOTER_HEIGHT) - blockHeight) * 0.5F;

      float hintsLeft = this.refreshButtonX - px(18.0F);
      float x = this.panelX + px(PANEL_PAD);
      LucideIcon info = LucideIcon.INFO_CIRCLE;
      if (info.isAvailable()) {
         info.drawCentered(x + px(6.0F), top + lineHeight * 0.5F, px(18.0F),
            UiTheme.withAlpha(paletteTextDim, Math.round(225.0F * alpha)), false);
      }
      x += px(22.0F);

      int accentNumber = UiTheme.withAlpha(paletteFooterNumber, Math.round(245.0F * alpha));
      int mutedLabel = UiTheme.withAlpha(paletteFooterText, Math.round(235.0F * alpha));
      // While composing a DM there is no module list to count, so the left slot reports the one thing that exists
      // at that moment: the message in the field.
      String totalText;
      String totalLabel;
      if (this.dmTarget != null) {
         totalText = "1";
         totalLabel = " mensaje";
      } else {
         totalText = Integer.toString(this.totalModules);
         totalLabel = this.totalModules == 1 ? " módulo en total" : " módulos en total";
      }
      String dot = "  ·  ";
      String activeText = Integer.toString(this.activeModules);
      String activeLabel = this.activeModules == 1 ? " activo" : " activos";

      face.drawString(totalText, (double) x, (double) top, accentNumber);
      x += face.getStringWidth(totalText);
      face.drawString(totalLabel, (double) x, (double) top, mutedLabel);
      x += face.getStringWidth(totalLabel);
      face.drawString(dot, (double) x, (double) top, mutedLabel);
      x += face.getStringWidth(dot);
      face.drawString(activeText, (double) x, (double) top, accentNumber);
      x += face.getStringWidth(activeText);
      // The trailing word is the only part that may be clipped: at the palette's minimum width the two buttons
      // plus three counts can just about meet, and the number is the part worth keeping.
      float remaining = hintsLeft - x - px(8.0F);
      if (remaining > px(20.0F)) {
         face.drawString(ClientMenuTab.menuFit(face, activeLabel, remaining), (double) x, (double) top, mutedLabel);
      }

      if (statusT > 0.01F) {
         // Fitted to the room left of the buttons, not to the whole panel: the status shares the footer with them
         // and must not run underneath them.
         float statusWidth = Math.max(px(60.0F), hintsLeft - (this.panelX + px(PANEL_PAD)) - px(8.0F));
         String statusText = ClientMenuTab.menuFit(face, this.statusMessage == null ? "" : this.statusMessage,
            statusWidth);
         face.drawString(statusText, (double) (this.panelX + px(PANEL_PAD)),
            (double) (top + lineHeight + px(MIN_LIST_LINE_GAP) + (1.0F - statusT) * px(3.0F)),
            UiTheme.withAlpha(this.paletteTextSub, Math.round(225.0F * alpha * statusT)));
      }
   }

   /**
    * One of the footer's two buttons: an icon and a label, filled for the primary action and ghosted for the other.
    *
    * <p>WHY the widths come from {@link #layoutFooter()} and not from here: the hit test needs the same rectangle
    * the pixels were drawn into, and a label measured twice is a label that can disagree with itself.</p>
    */
   private void drawFooterButton(float x, float width, String label, LucideIcon icon, boolean primary, boolean hovered,
      float alpha, int accent, int mouseX, int mouseY) {
      InterFontUtil face = faceCaption;
      if (face == null || width <= 0.0F) {
         return;
      }
      float height = px(FOOTER_BUTTON_HEIGHT);
      float y = this.footerButtonY;
      float radius = px(FOOTER_BUTTON_RADIUS);
      float hoverT = UiTheme.smoothState("spotlight.footer." + label, hovered ? 1.0F : 0.0F);
      if (primary) {
         GlassRenderer.drawSoftShadow(x, y, width, height, radius, px(16.0F) * (0.7F + 0.3F * this.glowFactor),
            px(2.0F), UiTheme.withAlpha(accent, Math.round(104.0F * alpha * this.glowFactor)));
         GlassRenderer.drawRoundedGradientBox(
            x,
            y,
            width,
            height,
            radius,
            radius,
            radius,
            radius,
            UiTheme.withAlpha(accent, Math.round((0xF2 + 6.0F * hoverT) * alpha)),
            UiTheme.withAlpha(this.paletteAccentDark, Math.round((0xF2 + 6.0F * hoverT) * alpha)),
            this.rim(UiTheme.withAlpha(0xFFFFFFFF, Math.round((46.0F + 22.0F * hoverT) * alpha))),
            UiTheme.BORDER_THICKNESS,
            UiTheme.glassTopHighlightAlpha(0.5F + 0.3F * hoverT) * alpha,
            UiTheme.glassInnerGlowAlpha(0.4F + 0.3F * hoverT) * alpha,
            mouseX,
            mouseY,
            this.spotlightAlpha(alpha, 0.35F + 0.4F * hoverT),
            Math.max(px(56.0F), height * 2.2F),
            UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.55F), Math.round(0x6E * alpha))
         );
      } else {
         GlassRenderer.drawMenuGlassBox(x, y, width, height, radius,
            UiTheme.withAlpha(this.paletteBtnGhost, Math.round(0xF2 * alpha)),
            UiTheme.withAlpha(this.paletteBtnGhost, Math.round(0xE2 * alpha)),
            this.rim(UiTheme.scaleAlpha(UiTheme.lerpArgb(this.paletteBtnGhostBorder, this.paletteRowSelectedBorder,
               hoverT * 0.7F), alpha)),
            UiTheme.BORDER_THICKNESS,
            mouseX,
            mouseY,
            this.spotlightAlpha(alpha, 0.30F + 0.45F * hoverT),
            Math.max(px(56.0F), height * 2.2F),
            UiTheme.withAlpha(UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F), Math.round(0x6E * alpha)));
      }
      float centerY = y + height * 0.5F;
      float iconCx = x + px(FOOTER_BUTTON_PAD_X) + px(FOOTER_BUTTON_ICON_SIZE) * 0.5F;
      int glyphColor = primary
         ? UiTheme.withAlpha(0xFFFFFFFF, Math.round(250.0F * alpha))
         : UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteTextSub, 0xFFFFFFFF, hoverT), Math.round(240.0F * alpha));
      if (icon != null && icon.isAvailable()) {
         icon.drawCentered(iconCx, centerY, px(FOOTER_BUTTON_ICON_SIZE), glyphColor, false);
      }
      float textX = iconCx + px(FOOTER_BUTTON_ICON_SIZE) * 0.5F + px(FOOTER_ICON_TEXT_GAP);
      face.drawString(label, (double) textX, (double) (centerY - face.getFontHeight() * 0.5F), glyphColor);
   }

   private boolean overRefreshButton(float mouseX, float mouseY) {
      return this.dmTarget == null
         && mouseX >= this.refreshButtonX && mouseX <= this.refreshButtonX + this.refreshButtonWidth
         && mouseY >= this.footerButtonY && mouseY <= this.footerButtonY + px(FOOTER_BUTTON_HEIGHT);
   }

   private boolean overApplyButton(float mouseX, float mouseY) {
      return mouseX >= this.applyButtonX && mouseX <= this.applyButtonX + this.applyButtonWidth
         && mouseY >= this.footerButtonY && mouseY <= this.footerButtonY + px(FOOTER_BUTTON_HEIGHT);
   }

   /**
    * A small capsule with text in it: the ON/OFF state, the DM target and the {@code Ctrl + K} shortcut are the
    * same shape at three widths, so they are one primitive with parameters rather than three near-identical draw
    * routines.
    *
    * <p>WHY it is a glass surface and not a flat pill: a chip that sits inside the palette's field or beside a row
    * has its own edge, and an opaque edge inside a translucent sheet is the detail that makes a glass panel read as
    * a screenshot with boxes painted on it. The capsule therefore takes the same crystal rim as everything else -
    * a bright top arc and a dimmer bottom one - which is what the primitive's border derivation gives.
    *
    * @param rightX right edge to align to
    * @param height capsule height in GUI pixels
    * @return the chip's width, so the caller can stack a second one beside it
    */
   private float drawChip(InterFontUtil face, String text, float rightX, float centerY, float height, float alpha,
      int fillArgb, int borderArgb, int textArgb, float mouseX, float mouseY) {
      if (face == null || text == null || text.isEmpty()) {
         return 0.0F;
      }
      float width = face.getStringWidth(text) + px(CHIP_PAD_X) * 2.0F;
      float x = rightX - width;
      float y = centerY - height * 0.5F;
      float radius = height * 0.5F;
      // One primitive for fill + glass rim + top catchlight; the two ARGBs the callers pass are still honoured as
      // "the surface" - they are what makes the DM chip read as accent and the shortcut chip as neutral glass.
      GlassRenderer.drawRoundedGradientBox(
         x,
         y,
         width,
         height,
         radius,
         radius,
         radius,
         radius,
         fillArgb,
         UiTheme.scaleAlpha(fillArgb, 0.88F),
         this.rim(borderArgb),
         UiTheme.BORDER_THICKNESS,
         UiTheme.glassTopHighlightAlpha(0.18F) * alpha,
         UiTheme.glassInnerGlowAlpha(0.12F) * alpha,
         mouseX,
         mouseY,
         this.spotlightAlpha(alpha, 0.22F),
         Math.max(px(28.0F), height * 2.0F),
         UiTheme.withAlpha(UiTheme.lerpArgb(this.paletteAccent, 0xFFFFFFFF, 0.5F), Math.round(0x40 * alpha))
      );
      face.drawCenteredStringInBox(text, (double) x, (double) y, (double) width, (double) height, textArgb);
      return width;
   }

   // ---------------------------------------------------------------------------------------------
   // Input: keyboard
   // ---------------------------------------------------------------------------------------------

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (!this.inputArmed || this.closing) {
         // The combo that opened this screen is still being dispatched down the same game tick (see inputArmed),
         // and a palette that is already leaving does not accept a second close or a keystroke aimed at the list
         // it is fading out of.
         return;
      }
      // The mirror of the shortcut that opened the palette: Ctrl+K closes it.
      //
      // WHY this exists at all when the client already owns the Ctrl+K listener: a GuiScreen receives its keys
      // through GuiScreen.handleKeyboardInput, which routes them to ToggleUtil's key bus only when the screen is
      // NOT in NO_TOGGLE_SCREENS - and this screen has to be in that set, or typing "killaura" would toggle half
      // the client. So the bus never sees this combo while the palette is up, and without this branch Ctrl+K
      // would open the palette but only Esc and a click could close it. The guard on "still the current screen"
      // makes a double delivery (bus plus screen) a no-op instead of a second close.
      if (keyCode == Keyboard.KEY_K && GuiScreen.isCtrlKeyDown()) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc != null && mc.currentScreen == this) {
            this.closeAndRestore();
         }
         return;
      }
      switch (keyCode) {
         case 1:
            // Esc: close the popover first, leave the DM composer second, close the palette third.
            if (this.popoverOpen) {
               this.popoverOpen = false;
            } else if (this.dmTarget != null) {
               this.exitDmMode();
            } else {
               this.closeAndRestore();
            }
            return;
         case 28:
         case 156:
            this.runSelection();
            return;
         case 200:
            this.moveSelection(-1);
            return;
         case 208:
            this.moveSelection(1);
            return;
         case 201:
            this.moveSelection(-Math.max(1, this.rowCapacity));
            return;
         case 209:
            this.moveSelection(Math.max(1, this.rowCapacity));
            return;
         case 15:
            // Tab cycles the visible filter pills (Shift+Tab backwards). See the class javadoc for why Tab and not
            // the left/right arrows, which belong to the text caret in a field that is always focused. It cycles
            // the pills and not every slot: the slots behind the sliders button are reached by clicking it, and
            // stepping the keyboard into a control that is not on screen would be a selection nobody can see.
            if (this.dmTarget == null) {
               int step = GuiScreen.isShiftKeyDown() ? -1 : 1;
               int next = this.filterIndex >= PILL_SLOTS
                  ? SLOT_ALL
                  : (this.filterIndex + step + PILL_SLOTS) % PILL_SLOTS;
               this.setFilter(next);
            }
            return;
         case 203:
            if (this.caret > 0) {
               this.caret--;
            }
            return;
         case 205:
            if (this.caret < this.buffer.length()) {
               this.caret++;
            }
            return;
         case 199:
            this.caret = 0;
            return;
         case 207:
            this.caret = this.buffer.length();
            return;
         case 14:
            this.backspace();
            return;
         case 211:
            this.deleteForward();
            return;
         default:
            break;
      }
      if (GuiScreen.isKeyComboCtrlV(keyCode)) {
         this.pasteFromClipboard();
         return;
      }
      if (typedChar >= 32 && typedChar != 127 && typedChar != 167) {
         this.insertChar(typedChar);
      }
   }

   private void moveSelection(int delta) {
      if (this.results.isEmpty()) {
         return;
      }
      this.selectedIndex = Math.max(0, Math.min(this.results.size() - 1, this.selectedIndex + delta));
      this.ensureSelectionVisible();
   }

   private void ensureSelectionVisible() {
      if (this.rowCapacity <= 0) {
         return;
      }
      int before = this.scrollOffset;
      if (this.selectedIndex < this.scrollOffset) {
         this.scrollOffset = this.selectedIndex;
      } else if (this.selectedIndex >= this.scrollOffset + this.rowCapacity) {
         this.scrollOffset = this.selectedIndex - this.rowCapacity + 1;
      }
      int maxScroll = Math.max(0, this.results.size() - this.rowCapacity);
      this.scrollOffset = Math.max(0, Math.min(this.scrollOffset, maxScroll));
      if (this.scrollOffset != before) {
         this.lastScrollNanos = System.nanoTime();
      }
   }

   private void scrollBy(int rows) {
      if (this.results.size() <= this.rowCapacity) {
         return;
      }
      int maxScroll = this.results.size() - this.rowCapacity;
      int next = Math.max(0, Math.min(maxScroll, this.scrollOffset + rows));
      if (next == this.scrollOffset) {
         return;
      }
      this.scrollOffset = next;
      // The scrollbar shows itself while the list moves (see drawScrollBar), which is how the rail is legible
      // exactly when the player is looking for it and quiet the rest of the time.
      this.lastScrollNanos = System.nanoTime();
   }

   private void insertChar(char typedChar) {
      if (this.buffer.length() >= MAX_INPUT_LENGTH) {
         return;
      }
      int at = Math.min(this.caret, this.buffer.length());
      this.buffer = this.buffer.substring(0, at) + typedChar + this.buffer.substring(at);
      this.caret = at + 1;
      this.onTextChanged();
   }

   private void backspace() {
      if (this.caret <= 0) {
         if (this.dmTarget != null && this.buffer.isEmpty()) {
            this.exitDmMode();
         }
         return;
      }
      int at = Math.min(this.caret, this.buffer.length());
      this.buffer = this.buffer.substring(0, at - 1) + this.buffer.substring(at);
      this.caret = at - 1;
      this.onTextChanged();
   }

   private void deleteForward() {
      int at = Math.min(this.caret, this.buffer.length());
      if (at >= this.buffer.length()) {
         return;
      }
      this.buffer = this.buffer.substring(0, at) + this.buffer.substring(at + 1);
      this.onTextChanged();
   }

   private void pasteFromClipboard() {
      String clip;
      try {
         clip = GuiScreen.getClipboardString();
      } catch (Throwable ignored) {
         return;
      }
      if (clip == null || clip.isEmpty()) {
         return;
      }
      // Case and accents survive the paste: this same buffer is what a DM sends. Matching normalises its
      // own copy, so a pasted nickname or message does not have to be typed in lower case.
      String cleaned = SpotlightSearch.sanitize(clip);
      if (cleaned.isEmpty()) {
         return;
      }
      int room = MAX_INPUT_LENGTH - this.buffer.length();
      if (room <= 0) {
         return;
      }
      if (cleaned.length() > room) {
         cleaned = cleaned.substring(0, room);
      }
      int at = Math.min(this.caret, this.buffer.length());
      this.buffer = this.buffer.substring(0, at) + cleaned + this.buffer.substring(at);
      this.caret = at + cleaned.length();
      this.onTextChanged();
   }

   private void onTextChanged() {
      this.selectedIndex = 0;
      this.scrollOffset = 0;
      // The field's rim flares for a fifth of a second after every edit (see typingFlare): one timestamp here
      // covers typing, backspace, delete and paste, because every one of them lands in this method.
      this.lastKeystrokeNanos = System.nanoTime();
      this.refreshResults();
   }

   // ---------------------------------------------------------------------------------------------
   // Input: mouse
   // ---------------------------------------------------------------------------------------------

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      if (this.closing) {
         // The palette is already on its way out; a second click must not re-run an action on a list that is being
         // faded away.
         return;
      }
      this.layout();
      float x = (float) mouseX;
      float y = (float) mouseY;
      // A right click marks the module under the pointer as a favorite, which is what the Favorites pill lists.
      // It is deliberately not a left click on a star: the row's left click already means "run this", and the
      // reference's rows have no star column to put a third target in.
      if (mouseButton == 1) {
         int favoriteRow = this.rowAt(x, y);
         if (favoriteRow >= 0 && favoriteRow < this.results.size()) {
            this.toggleFavorite(this.results.get(favoriteRow));
         }
         return;
      }
      if (mouseButton != 0) {
         return;
      }
      if (!this.overPanel(x, y)) {
         this.closeAndRestore();
         return;
      }
      if (this.overClose(x, y)) {
         this.closeAndRestore();
         return;
      }
      if (this.overFilterButton(x, y)) {
         this.popoverOpen = !this.popoverOpen;
         return;
      }
      if (this.popoverOpen) {
         int slot = this.popoverSlotAt(x, y);
         if (slot >= 0) {
            this.setFilter(slot);
            this.popoverOpen = false;
            return;
         }
         if (this.overPopover(x, y)) {
            // The popover's own padding and the hairline between two rows: it swallows the click instead of
            // letting it reach the row underneath, which is what a floating surface is expected to do.
            return;
         }
         // Anywhere else the click dismisses the popover and then still means what it was aimed at.
         this.popoverOpen = false;
      }
      if (this.overApplyButton(x, y)) {
         this.runSelection();
         return;
      }
      if (this.overRefreshButton(x, y)) {
         this.refreshIndex();
         return;
      }
      int pill = this.pillAt(x, y);
      if (pill >= 0) {
         this.setFilter(pill);
         return;
      }
      int row = this.rowAt(x, y);
      if (row >= 0 && row < this.results.size()) {
         SpotlightEntry entry = this.results.get(row);
         this.selectedIndex = row;
         if (this.overSwitch(entry, this.rowTop(row), x, y)) {
            // The switch consumes its own click: toggling the module is the row's action for a module, so the
            // event must not also reach runSelection() and toggle it twice.
            this.toggleModule(entry);
            return;
         }
         this.runSelection();
      }
   }

   @Override
   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      if (this.closing) {
         Mouse.getEventDWheel();
         return;
      }
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         this.scrollBy(wheel > 0 ? -1 : 1);
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Actions -- all of them run on the render thread, from keyTyped/mouseClicked
   // ---------------------------------------------------------------------------------------------

   private void runSelection() {
      if (this.dmTarget != null) {
         this.sendDm(this.dmTarget, this.buffer);
         return;
      }
      if (this.results.isEmpty() || this.selectedIndex < 0 || this.selectedIndex >= this.results.size()) {
         return;
      }
      SpotlightEntry entry = this.results.get(this.selectedIndex);
      switch (entry.getKind()) {
         case MODULE:
            this.toggleModule(entry);
            break;
         case CONFIG:
            this.loadConfig(entry);
            break;
         case TAB:
            this.openTab(entry);
            break;
         case USER:
            this.enterDmMode(entry.getId());
            break;
         case DM:
            this.sendDm(entry.getId(), entry.getDetail());
            break;
         default:
            break;
      }
   }

   /**
    * Flips a module and stays open, so a handful of toggles can be done in one visit; the row's switch updates in
    * place, which is the feedback that the action happened.
    */
   private void toggleModule(SpotlightEntry entry) {
      Module module = this.index.module(entry.getId());
      if (module == null) {
         this.setStatus("Ese módulo ya no está disponible");
         this.index.rebuild();
         this.refreshResults();
         return;
      }
      boolean next = !module.isToggled();
      module.setToggled(next, true);
      entry.setActive(next);
      entry.setDetail(next ? "ON" : "OFF");
      // The row that was flipped pulses where it was flipped: the timestamp is what drawModuleSwitch reads (see
      // switchPulse), so the feedback is local to this module even if the list scrolls immediately afterwards.
      this.lastToggleKey = entry.getStateKey();
      this.lastToggleNanos = System.nanoTime();
      this.setStatus((next ? "Activado " : "Desactivado ") + entry.getLabel());
      // The footer's "N activos" is read off the index, so the count has to be recounted on a toggle; the
      // filtered list itself has not changed, which is why this does not go through refreshResults().
      this.recount();
   }

   /**
    * Rebuilds the index from the live client state and re-applies the current query and filter.
    *
    * <p>This is what the footer's "Recargar" button does. The index is already rebuilt when the palette opens, but
    * a client's state moves while it is up - a module toggled from a hotkey, a config saved from another screen,
    * a nickname joining IRC - and a palette whose counts disagree with the client it sits on is a palette the
    * player stops trusting. It costs one directory listing and one list copy, on the render thread.</p>
    */
   private void refreshIndex() {
      this.index.rebuild();
      this.refreshResults();
      this.setStatus("Índice recargado · " + this.totalModules + " módulos");
   }

   /**
    * Marks or unmarks a module as favorite, which is what the Favorites pill lists.
    *
    * <p>The store is written through immediately ({@link SpotlightFavorites#toggle(String)}) and the counts are
    * recomputed, because the pill's number and - when Favorites is the active filter - the list itself both come
    * from it.</p>
    */
   private void toggleFavorite(SpotlightEntry entry) {
      if (entry == null || entry.getKind() != SpotlightEntry.Kind.MODULE) {
         return;
      }
      boolean favorite = SpotlightFavorites.toggle(entry.getId());
      this.setStatus((favorite ? "Añadido a Favoritos: " : "Quitado de Favoritos: ") + entry.getLabel());
      this.refreshResults();
   }

   /** Loads a local config exactly the way the config panel does, then hands the screen back. */
   private void loadConfig(SpotlightEntry entry) {
      Augustus augustus = Augustus.getInstance();
      if (augustus == null || augustus.getConfigManager() == null) {
         this.setStatus("El sistema de configs no está listo");
         return;
      }
      String name = entry.getId();
      try {
         augustus.getConfigManager().snapshotAll();
         ModuleConfigStorage storage = augustus.getConfigManager().moduleConfigStorage;
         if (storage == null) {
            this.setStatus("El sistema de configs no está listo");
            return;
         }
         storage.loadConfig(name, "configs");
         this.notifyConfig("Config cargada: " + name, NotificationLevel.INFO);
      } catch (Throwable t) {
         this.notifyConfig("No se pudo cargar la config: " + name, NotificationLevel.ERROR);
         this.setStatus("No se pudo cargar " + name);
         return;
      }
      this.index.rebuild();
      this.closeAndRestore();
   }

   /**
    * One line of feedback through the config system's own notification channel, so a config loaded from the
    * palette reports itself exactly like one loaded from the panel - and never takes the screen down with it.
    */
   private void notifyConfig(String message, NotificationLevel level) {
      try {
         ConfigSystemPanel.notifyConfigStatus(message, level);
      } catch (Throwable ignored) {
         // The palette's own footer already said it; a notification backend that is not up yet is not fatal.
      }
   }

   /** Opens one of the redesigned menu's pages straight to the requested tab. */
   private void openTab(SpotlightEntry entry) {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null) {
         return;
      }
      int tabIndex;
      try {
         tabIndex = Integer.parseInt(entry.getId());
      } catch (NumberFormatException e) {
         tabIndex = 0;
      }
      // The palette itself is never the tab screen's parent: going "back" from the menu has to return to whatever
      // the palette was opened over, not to a palette with an empty field.
      mc.displayGuiScreen(new ClientTabContainerScreen(this.previousScreen, tabIndex));
   }

   private void enterDmMode(String nick) {
      if (nick == null || nick.isEmpty()) {
         return;
      }
      this.dmTarget = nick;
      this.buffer = "";
      this.caret = 0;
      this.selectedIndex = 0;
      this.scrollOffset = 0;
      this.refreshResults();
      this.setStatus("Escribe el mensaje para " + nick + " y pulsa Enter");
   }

   private void exitDmMode() {
      this.dmTarget = null;
      this.buffer = "";
      this.caret = 0;
      this.selectedIndex = 0;
      this.scrollOffset = 0;
      this.refreshResults();
   }

   /** Sends a DM through the client's IRC service; the palette only closes once the message was accepted. */
   private void sendDm(String target, String message) {
      String nick = target == null ? "" : target.trim();
      String text = message == null ? "" : message.trim();
      if (nick.isEmpty()) {
         this.setStatus("Falta el nick del destinatario");
         return;
      }
      if (text.isEmpty()) {
         this.setStatus("El mensaje está vacío");
         return;
      }
      boolean sent;
      try {
         sent = IrcManager.getInstance().sendPrivateChat(nick, text);
      } catch (Throwable t) {
         sent = false;
      }
      if (sent) {
         this.dmTarget = null;
         this.buffer = "";
         this.closeAndRestore();
      } else {
         this.setStatus("No se pudo enviar a " + nick + " (IRC desactivado o usuario desconectado)");
      }
   }

   private void setStatus(String message) {
      this.statusMessage = message;
      this.statusUntilMs = System.currentTimeMillis() + STATUS_DURATION_MS;
   }
}
