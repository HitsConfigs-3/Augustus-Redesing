package net.augustus.modules.render;

import java.awt.Color;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BlurShadowSettings;
import net.augustus.font.CustomFontUtil;
import net.augustus.ClientManagers;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.SettingNameManager;
import net.augustus.events.listeners.DownloadTerrainListener;
import net.augustus.config.ConfigManager;
import net.augustus.Augustus;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.clickgui.HudEditorScreen;
import net.augustus.config.VisualsConfigFile;
import net.augustus.settings.SettingChangeListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.settings.SettingDescriptionManager;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.StringValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.render.KawaseBlurEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;

public class ClickGui extends Module implements DownloadTerrainListener, TickListener {
   /**
    * Shipped corner radius. 19 is the value the shell was re-fitted to: it reads clearly rounder than the
    * previous 15 without the rail's 26-high rows or the header's 35.6-high wells starting to look clipped,
    * and it is also the denominator of the radius bias nested surfaces use, so at this value every nested
    * radius is exactly the UiTheme token.
    */
   public static final float DEFAULT_CORNER_RADIUS = 19.0F;
   /** Shipped sidebar shadow inset: 5 content px is the smallest gap that still reads as the window's glass. */
   public static final float DEFAULT_SIDEBAR_SHADOW_INSET = 5.0F;
   /**
    * The percent at which the rail is drawn exactly as it was authored: the identity of the content scale, and the
    * divisor {@link #getSidebarContentScale()} turns the setting into a factor with.
    *
    * <p>WHY this is not {@link #DEFAULT_SIDEBAR_CONTENT_SCALE}: the two used to be one number, which was only
    * correct while the shipped value happened to be the neutral one. They are different questions - "what does
    * 1.0 mean" is a fact about the rail's own measurements, "what does a fresh config start at" is a taste call -
    * and folding them together means changing the preset silently rescales every authored constant in
    * {@code MainClickGuiWindow} by the same amount.</p>
    */
   public static final float SIDEBAR_CONTENT_SCALE_NEUTRAL = 100.0F;
   /** Shipped sidebar content scale in percent; 90 is the owner's tuned size (see {@link #sidebarContentScale}). */
   public static final float DEFAULT_SIDEBAR_CONTENT_SCALE = 90.0F;
   /**
    * Range of the sidebar content scale, in percent.
    *
    * <p>WHY the floor is this high and the ceiling this low: the rail is a fixed-width column, so its content
    * can only grow until the longest label runs into the count on the right, and only shrink until the icons
    * stop reading as glyphs. 70 to 135 is the bracket that stays legible at every label the rail can carry;
    * anything wider is a job for the window's own GuiScale.</p>
    */
   public static final float MIN_SIDEBAR_CONTENT_SCALE = 70.0F;
   public static final float MAX_SIDEBAR_CONTENT_SCALE = 135.0F;
   public final SettingGroup generalGroup;
   public final StringValue style;
   /** Own tab for the Liquid Glass style options; kept apart from the existing General/Visuals/Colors options. */
   public final SettingGroup liquidGroup;
   /** Visual variant used only while {@link #style} is set to "Liquid Glass". Persisted in visuals.json. */
   public final StringValue liquidTheme;
   public final StringValue guiScale;
   public final StringValue sorting;
   public final StringValue language;
   public final BooleanValue openInInventory;
   public final DoubleValue dynamicKeyTime;
   public final SettingGroup visualsGroup;
   /**
    * The three labelled dividers inside "Visuals": each one is a nested {@link SettingGroup}, so it renders as a
    * section divider that folds its own rows and indents them under that label.
    */
   public final SettingGroup clickGuiSection;
   public final SettingGroup paletteSection;
   public final SettingGroup sidebarSection;
   public final SettingGroup barSection;
   public final BlurShadowSettings clickGui;
   public final BooleanValue blurWindows;
   public final BooleanValue blurPanels;
   public final BooleanValue blurMenus;
   public final BooleanValue blurOptions;
   public final DoubleValue blurIntensity;
   public final DoubleValue glassDarkness;
   public final DoubleValue glassOpacity;
   /** Opacity of the sidebar tint inside the ClickGUI window; 0 blends it into the window glass. */
   public final DoubleValue sidebarOpacity;
   /**
    * Corner radius of the whole ClickGUI shell, in content pixels.
    *
    * <p>WHY this is a setting at all: the shell, the rail tint, the settings hero card and every nested
    * control used to run on hard-coded radii (15 for the shell, the UiTheme tokens for the rest), so the
    * only way to make the window read softer or squarer was a recompile. One slider now drives the shell
    * through {@code MainClickGuiWindow.cornerRadius} and, through {@link net.augustus.ui.modern.render.UiTheme#setRadiusBias(float)},
    * the nested surfaces as well, so the window always keeps a consistent corner hierarchy.</p>
    */
   public final DoubleValue cornerRadius;
   /**
    * How far the sidebar shadow is held off the window's left/top/bottom edges, in content pixels.
    *
    * <p>WHY it is separate from the corner radius: the rail tint is a scrim, and at 0 it runs into the
    * window's own silhouette and reads as the window edge being darker on one side. A visible strip of the
    * window's glass around it is what turns it into a surface sitting <em>inside</em> the window, and how
    * wide that strip should be is a taste call, not a consequence of how round the window is.</p>
    */
   public final DoubleValue sidebarShadowInset;
   /**
    * Size of everything the sidebar <em>says</em>, in percent: its icons, its row labels, its group headers, its
    * counts, the height of a row and the plate that lights up under the cursor. 100 is the authored size.
    *
    * <p>WHY this is not the window's {@link #guiScale}: GuiScale resizes the whole window - the module grid, the
    * settings cards and the rail together - so a player who needed bigger rail labels had to make every surface
    * of the client bigger with them. This one moves the rail's content without touching the rail's own geometry,
    * which is what makes the sidebar readable on its own terms, and why it is the only scale that may be applied
    * to the rail's interior.</p>
    */
   public final DoubleValue sidebarContentScale;
   /**
    * Whether the sidebar is drawn as its own liquid-glass pane instead of a flat tint over the window.
    *
    * <p>WHY a switch and not just a lower Sidebar Opacity: the rail tint is a scrim painted on the window's
    * glass, so lowering its opacity only makes the sidebar <em>lighter</em> - it still reads as a dark slab,
    * because the window behind it is dark too. Turning this on gives the sidebar its own blurred pane with a
    * brighter edge and an ambient glow around it, which is what makes it read as a separate surface floating
    * on the window instead of a painted stripe.</p>
    */
   public final BooleanValue sidebarGlass;
   /** Ambient glow radius of the sidebar's own pane, in content pixels (0 disables the halo). */
   public final DoubleValue sidebarGlow;
   public final BooleanValue outline;
   public final DoubleValue alpha;
   /**
    * The command palette's own knobs, kept in the same "Visuals" group as the shell's radius because the
    * palette is one more surface of this window's family, not a separate application.
    *
    * <p>WHY they are private behind a key lookup while every other visual here is a public field:
    * {@code net.augustus.ui.spotlight.PaletteSettings} is a separate package that must not grow a
    * compile-time dependency on this class's field layout, so it asks for a setting by a stable string key
    * through {@link #paletteNumber(String)}. A key renamed here then reads as "unknown" and the palette draws
    * its own reference default, which is the correct way to fail inside a render pass.</p>
    */
   private final DoubleValue paletteScale;
   private final DoubleValue paletteAnchor;
   /** Tint opacity of the palette's glass, in percent: the one knob that decides how much world shows through. */
   private final DoubleValue paletteGlass;
   /** Blur radius of the palette's own backdrop capture, in the same units as Blur Intensity. */
   private final DoubleValue paletteBlur;
   /** Strength of the cursor spotlight that travels across the palette. */
   private final DoubleValue paletteSpotlight;
   /** Corner radius of the palette sheet, in reference pixels. */
   private final DoubleValue paletteRadius;
   /**
    * Strength of every glow the palette carries, in percent: the bloom outside its silhouette, the interior
    * violet wash, the halo of the marked row and the light on its pills and buttons.
    *
    * <p>WHY it is one knob and not a row radius: the palette's glow is a single read - "how much does this
    * sheet light up the frame around it" - and it is spread over five primitives that all take an alpha.
    * Scaling all five from one number is what keeps them agreeing; a separate radius would let the bloom
    * grow while the wash under it stayed put, which reads as two different glows in one object.</p>
    */
   private final DoubleValue paletteGlow;
   /**
    * How much of every outline the palette draws, in percent: its silhouette, the marker on the marked row,
    * the field well, the pills, the chips, the ghost buttons and the rules between rows.
    *
    * <p>WHY a knob of its own next to {@link #outline}: the window's Outline switch is a whole-client decision
    * - it is what "no quiero bordes" means on the ClickGUI itself - and turning it off to quiet the palette also
    * flattens every other surface of the client. This one is scoped to the palette, so a player can keep the
    * window's crystal rims and still ask for a palette with nothing but its glass. It scales the alpha of the
    * rims rather than their thickness, because a palette of hair-thin but bright borders still reads as outlined.</p>
    */
   private final DoubleValue paletteOutline;
   public final DoubleValue barBlurIntensity;
   public final DoubleValue barGlassDarkness;
   public final DoubleValue barGlassOpacity;
   public final DoubleValue barCornerRadius;
   public final DoubleValue barOutlineOpacity;
   public final BooleanValue barTintedGlass;
   public final BooleanValue barOutline;
   /** Blurs the world behind the RSHIFT menu (HUDs stay above the blur). */
   public final BooleanValue menuBackdropBlur;
   public final DoubleValue menuBackdropBlurIntensity;
   public final SettingGroup visibilityGroup;
   public final StringValue descriptions;
   public final StringValue settingNames;
   public final BooleanValue moduleDescriptions;
   public final BooleanValue settingDescriptions;
   public final SettingGroup colors;
   public final ColorSetting backgroundColor;
   public final ColorSetting outlineColor;
   public final ColorSetting headerColor;
   public final ColorSetting textColor;
   public final ColorSetting hoverTextColor;
   public final ColorSetting enabledColor;
   public final ColorSetting disabledColor;

   public ClickGui() {
       super("ClickGui", "KlickbareGrafischeBenutzeroberfläche", new Color(124, 58, 237), Categorys.RENDER);
      this.generalGroup = new SettingGroup(this, "General", true);
      this.style = (StringValue)new StringValue(this, "Style", "Modern", new String[]{"Modern", "Solid", "Liquid Glass"}, this.generalGroup)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.style.setDescription("Selects the ClickGui look: Modern is the Redesing glass interface, Solid uses fast opaque solid surfaces, Liquid Glass reskins this same window with the refracted Liquid Glass material and theme.");
      this.guiScale = (StringValue)new StringValue(this, "GuiScale", "Large", new String[]{"Small", "Normal", "Large"}, this.generalGroup)
         .withDisplayName("GUI Scale")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.guiScale.setDescription("Adjusts ClickGUI scale cleanly with vector graphics and sharp SDF text (Small 0.85x, Normal 1.0x, Large 1.25x).");

      StringValue setting = new StringValue(this, "Sorting", "Alphabet", new String[]{"Random", "Length", "Alphabet"}, this.generalGroup);
      setting.setDescription("Determines how modules are sorted inside categories and lists.");
      SettingChangeListener listener = () -> {
         this.sortCategoryModules();
         VisualsConfigFile.saveNow();
      };
      this.sorting = (StringValue)setting.withChangeListener(listener);

      StringValue languageSetting = new StringValue(this, "Language", "English", new String[]{"English", "German", "Russian"}, this.generalGroup);
      languageSetting.setDescription("Selects the ClickGUI and settings language: English, German or Russian.");
      listener = () -> {
         this.applyModuleNames();
         this.reloadSettingNames();
         VisualsConfigFile.saveNow();
      };
      this.language = (StringValue)languageSetting.withChangeListener(listener);

      this.openInInventory = (BooleanValue)new BooleanValue(this, "OpenInInventory", true, this.generalGroup)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.openInInventory.setDescription("Allows opening and interacting with the ClickGUI while containers are open.");

      this.dynamicKeyTime = (DoubleValue)new DoubleValue(this, "DynamicKeyTime", 500.0, 0.0, 2000.0, 0, this.generalGroup)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.dynamicKeyTime.setDescription("Hold duration in milliseconds before key-hold binds automatically toggle off.");

      this.visualsGroup = new SettingGroup(this, "Visuals", true);
      // One visual family, three surfaces. Until now every look knob of every surface sat in one flat list, so
      // "Blur Intensity" (the windows), "Palette Size" (the command palette) and "Sidebar Opacity" (the rail)
      // were neighbours and there was no way to tell which one a row belonged to. A nested SettingGroup renders
      // as a labelled, foldable divider (see ModernSettingsPanel.drawCollapsibleSectionHeader) and indents its
      // rows, so the section IS the divider: no extra setting type, no per-module special case.
      this.clickGuiSection = new SettingGroup(this, "Clickgui", true, this.visualsGroup);
      this.paletteSection = new SettingGroup(this, "Command Palette", true, this.visualsGroup);
      this.sidebarSection = new SettingGroup(this, "Sidebar", true, this.visualsGroup);
      this.barSection = new SettingGroup(this, "RSHIFT Bar", true, this.visualsGroup);
      this.clickGui = new BlurShadowSettings(this, "ClickGui", this.clickGuiSection).withCustomShadowColor(Color.black);
      this.blurWindows = (BooleanValue)new BooleanValue(this, "BlurWindows", true, this.clickGuiSection)
         .withVisibility(this.clickGui::isBlurSettingEnabled)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.blurWindows.setDescription("Enables real-time frosted glass Kawase blur behind main ClickGUI windows.");
      this.blurPanels = (BooleanValue)new BooleanValue(this, "BlurPanels", true, this.clickGuiSection)
         .withVisibility(this.clickGui::isBlurSettingEnabled)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.blurPanels.setDescription("Enables blurred backing behind nested panels and settings panes.");
      this.blurMenus = (BooleanValue)new BooleanValue(this, "BlurMenus", true, this.clickGuiSection)
         .withVisibility(this.clickGui::isBlurSettingEnabled)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.blurMenus.setDescription("Enables frosted blur on dropdown menus and context popups.");
      this.blurOptions = (BooleanValue)new BooleanValue(this, "BlurOptions", true, this.clickGuiSection)
         .withVisibility(this.clickGui::isBlurSettingEnabled)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.blurOptions.setDescription("Blurs background behind floating color picker and option overlays.");
      this.blurIntensity = (DoubleValue)new DoubleValue(this, "BlurIntensity", 12.0, 0.0, 30.0, 1, this.clickGuiSection)
         .withDisplayName("Blur Intensity")
         .withVisibility(this.clickGui::isBlurSettingEnabled)
         .withChangeListener(this::onBlurIntensityChanged);
      this.blurIntensity.setDescription("Adjusts real-time Kawase blur radius on glass windows and popups (0 disables blur).");
      this.glassDarkness = (DoubleValue)new DoubleValue(this, "GlassDarkness", 100.0, 0.0, 100.0, 0, this.clickGuiSection)
         .withDisplayName("Glass Darkness")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.glassDarkness.setDescription("Controls frosted glass shading from light crystal (0) to deep indigo obsidian (100).");
      this.glassOpacity = (DoubleValue)new DoubleValue(this, "GlassOpacity", 100.0, 0.0, 100.0, 0, this.clickGuiSection)
         .withDisplayName("Glass Opacity")
         .withChangeListener(this::onGlassOpacityChanged);
      this.glassOpacity.setDescription("Controls frosted tint opacity in real time (0 keeps pure transparent liquid glass).");
      this.cornerRadius = (DoubleValue)new DoubleValue(this, "CornerRadius", (double)DEFAULT_CORNER_RADIUS, 0.0, 28.0, 0, this.clickGuiSection)
         .withDisplayName("Corner Radius")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.cornerRadius.setDescription("Corner radius of the ClickGUI window; cards, controls, pills and popups inside it scale with the same value.");
      this.outline = (BooleanValue)new BooleanValue(this, "Outline", true, this.clickGuiSection)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.outline.setDescription("Renders subtle crystal border highlights around windows, cards, and interactive controls.");
      this.alpha = (DoubleValue)new DoubleValue(this, "Alpha", 224.0, 0.0, 255.0, 0, this.clickGuiSection)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.alpha.setDescription("Base window opacity level for legacy background compositing.");

      // The sidebar is an internal region of the ClickGUI window, not a separate slab, so its tint
      // has to be controllable independently of the window glass without becoming its own surface.
      // 0 blends the sidebar fully into the window; 100 applies the strongest sidebar tint.
      this.sidebarOpacity = (DoubleValue)new DoubleValue(this, "SidebarOpacity", 100.0, 0.0, 100.0, 0, this.sidebarSection)
         .withDisplayName("Sidebar Opacity")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.sidebarOpacity.setDescription("Opacity of the sidebar tint inside the ClickGUI window (0 blends it into the window glass).");
      this.sidebarGlass = (BooleanValue)new BooleanValue(this, "SidebarGlass", true, this.sidebarSection)
         .withDisplayName("Liquid Glass Sidebar")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.sidebarGlass.setDescription("Draws the sidebar as its own lighter frosted pane with a glowing edge instead of a dark tint over the window.");
      this.sidebarGlow = (DoubleValue)new DoubleValue(this, "SidebarGlow", 26.0, 0.0, 48.0, 0, this.sidebarSection)
         .withDisplayName("Sidebar Outer Glow")
         .withVisibility(this.sidebarGlass::getValue)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.sidebarGlow.setDescription("Ambient glow spilling out of the sidebar's pane: the halo that separates it from the window behind it.");
      this.sidebarShadowInset = (DoubleValue)new DoubleValue(this, "SidebarShadowInset", (double)DEFAULT_SIDEBAR_SHADOW_INSET, 0.0, 16.0, 0, this.sidebarSection)
         .withDisplayName("Sidebar Shadow Inset")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.sidebarShadowInset.setDescription("Holds the sidebar shadow off the window's left, top and bottom edges (0 glues it back to the frame).");
      // The one scale that moves the rail's content and nothing else: its icons, its labels, its group headers,
      // its counts and the height of its rows. The rail's own plate, width and position are untouched, so this
      // is "make the sidebar's text bigger" without making the window bigger with it.
      this.sidebarContentScale = (DoubleValue)new DoubleValue(
            this,
            "SidebarContentScale",
            (double)DEFAULT_SIDEBAR_CONTENT_SCALE,
            (double)MIN_SIDEBAR_CONTENT_SCALE,
            (double)MAX_SIDEBAR_CONTENT_SCALE,
            0,
            this.sidebarSection
         )
         .withDisplayName("Sidebar Content Size")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.sidebarContentScale.setDescription("Size of the sidebar's own contents only: its icons, labels, counts, group headers and row height. The window and the module grid are unaffected.");

      // Command palette (ctrl+k). Its setting names are a contract: net.augustus.ui.spotlight.PaletteSettings
      // looks each one up by the literal key below, so a renamed key silently reverts the palette to its
      // authored reference look instead of failing loudly. Change one here only together with that file.
      this.paletteScale = (DoubleValue)new DoubleValue(this, "PaletteScale", 0.55, 0.45, 1.10, 2, this.paletteSection)
         .withDisplayName("Palette Size")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteScale.setDescription("Overall size of the command palette; 1.0 is the size it was authored at (0.45 to 1.10).");
      this.paletteAnchor = (DoubleValue)new DoubleValue(this, "PaletteAnchor", 0.0, 0.0, 1.0, 2, this.paletteSection)
         .withDisplayName("Palette Anchor")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteAnchor.setDescription("Vertical placement of the palette: 0 hugs the top of the screen, 0.5 centres it, 1 hugs the bottom.");
      // The four knobs the palette could not be tuned through before: its glass, the strength of the blur
      // behind it, the cursor spotlight and the corner radius. They all ride the same capture the rest of the
      // client uses, so the palette never becomes a second, incompatible glass material.
      //
      // The shipped values below are the owner's own tuning, lifted out of their config and made the preset: a
      // fresh install has to open on the palette they were looking at when they asked for it. That is why the
      // size is 0.55 with the anchor at 0 (a compact sheet settled at the top) and the radius at the top of its
      // range - those are measurements of the look they chose, not of the reference drawing.
      this.paletteGlass = (DoubleValue)new DoubleValue(this, "PaletteGlass", 60.0, 0.0, 100.0, 0, this.paletteSection)
         .withDisplayName("Palette Glass Opacity")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteGlass.setDescription("Tint opacity of the palette sheet: lower values let the blurred world show through (0 is nearly clear glass).");
      this.paletteBlur = (DoubleValue)new DoubleValue(this, "PaletteBlur", 12.0, 0.0, 40.0, 1, this.paletteSection)
         .withDisplayName("Palette Blur")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteBlur.setDescription("Blur radius of the backdrop behind the palette (0 removes the frost and leaves a plain translucent sheet).");
      this.paletteSpotlight = (DoubleValue)new DoubleValue(this, "PaletteSpotlight", 20.0, 0.0, 100.0, 0, this.paletteSection)
         .withDisplayName("Palette Spotlight")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteSpotlight.setDescription("Strength of the light that follows the cursor across the palette sheet and its rows.");
      this.paletteRadius = (DoubleValue)new DoubleValue(this, "PaletteRadius", 28.0, 0.0, 28.0, 0, this.paletteSection)
         .withDisplayName("Palette Radius")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteRadius.setDescription("Corner radius of the palette sheet; rows, field and popover round with it.");
      // The one knob the palette's lights are tuned by. Everything the palette glows - the bloom outside its
      // silhouette, the wash inside it, the halo of the marked row, the light the pills and the primary button
      // throw - is scaled from this single number in net.augustus.ui.spotlight.SpotlightScreen, so "menos glow"
      // is one slider instead of five surfaces that have to be lowered one at a time.
      this.paletteGlow = (DoubleValue)new DoubleValue(this, "PaletteGlow", 50.0, 0.0, 200.0, 0, this.paletteSection)
         .withDisplayName("Palette Glow")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteGlow.setDescription("Strength of the palette's glow: the halo around it, the wash inside it and the light its marked row and buttons throw (0 is a flat sheet).");
      // The palette's own outline strength. It is deliberately not the window's Outline switch: that one is a
      // whole-client decision, and a player who wants a borderless palette does not necessarily want a
      // borderless ClickGUI. 0 removes every rim the palette draws, 100 is the authored crystal edge.
      this.paletteOutline = (DoubleValue)new DoubleValue(this, "PaletteOutline", 100.0, 0.0, 100.0, 0, this.paletteSection)
         .withDisplayName("Palette Outline")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.paletteOutline.setDescription("Strength of every outline the palette draws: its silhouette, the search field, the pills, the chips, the buttons, the marker on the marked row and the rules between rows (0 removes them all).");

      // The sheet previews the bar live, so these listeners save through saveNowFromBar, which is deferred
      // while the sheet is open; Aplicar flushes them.
      this.barBlurIntensity = (DoubleValue)new DoubleValue(this, "BarBlurIntensity", 12.0, 0.0, 30.0, 1, this.barSection)
         .withDisplayName("Bar Blur Intensity")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.barBlurIntensity.setDescription("Blur radius used only by the RSHIFT floating launcher bar and its settings button.");
      this.barGlassDarkness = (DoubleValue)new DoubleValue(this, "BarGlassDarkness", 100.0, 0.0, 100.0, 0, this.barSection)
         .withDisplayName("Bar Glass Darkness")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.barGlassDarkness.setDescription("Glass darkness tint used only by the RSHIFT floating launcher bar.");
      this.barGlassOpacity = (DoubleValue)new DoubleValue(this, "BarGlassOpacity", 50.0, 0.0, 100.0, 0, this.barSection)
         .withDisplayName("Bar Glass Opacity")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.barGlassOpacity.setDescription("Glass tint opacity used only by the RSHIFT floating launcher bar (lower is clearer glass).");
      this.barCornerRadius = (DoubleValue)new DoubleValue(this, "BarCornerRadius", 100.0, 0.0, 100.0, 0, this.barSection)
         .withDisplayName("Bar Corner Radius")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.barCornerRadius.setDescription("Corner roundness percentage used only by the RSHIFT floating launcher bar (100 = full capsule pill).");
      this.barOutlineOpacity = (DoubleValue)new DoubleValue(this, "BarOutlineOpacity", 50.0, 0.0, 100.0, 0, this.barSection)
         .withDisplayName("Bar Outline Opacity")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.barOutlineOpacity.setDescription("Outline and glass edge rim opacity used only by the RSHIFT floating launcher bar (0 removes the outline).");
      this.barTintedGlass = (BooleanValue)new BooleanValue(this, "BarTintedGlass", false, this.barSection)
         .withDisplayName("Bar Tinted Glass")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.barTintedGlass.setDescription("Tints the RSHIFT launcher bar's glass with the client colour. Turn it off to leave the glass neutral.");
      this.barOutline = (BooleanValue)new BooleanValue(this, "BarOutline", true, this.barSection)
         .withDisplayName("Bar Outline")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.barOutline.setDescription("Draws the RSHIFT launcher bar's outline in the theme colour. Its intensity is the Bar Outline Opacity slider.");

      this.menuBackdropBlur = (BooleanValue)new BooleanValue(this, "MenuBackdropBlur", true, this.barSection)
         .withDisplayName("Blur Background")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.menuBackdropBlur.setDescription("Blurs the world behind the RSHIFT menu. HUDs and the menu itself stay crisp above the blur.");
      DoubleValue bgBlurIntensity = (DoubleValue)new DoubleValue(this, "MenuBackdropBlurIntensity", 10.0, 0.0, 30.0, 1, this.barSection)
         .withDisplayName("Background Blur Intensity")
         .withChangeListener(VisualsConfigFile::saveNowFromBar);
      this.menuBackdropBlurIntensity = bgBlurIntensity.visibleWhen(() -> this.menuBackdropBlur.getValue());
      this.menuBackdropBlurIntensity.setDescription("Strength of the world blur behind the RSHIFT menu.");

      this.visibilityGroup = new SettingGroup(this, "Visibility", true);
      this.moduleDescriptions = (BooleanValue)new BooleanValue(this, "ModuleDescriptions", false, this.visibilityGroup)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.moduleDescriptions.setDescription("Shows concise two-line descriptions on module rows, lists, and headers.");
      this.settingDescriptions = (BooleanValue)new BooleanValue(this, "SettingDescriptions", false, this.visibilityGroup)
         .withChangeListener(VisualsConfigFile::saveNow);
      this.settingDescriptions.setDescription("Shows helpful explanation text beneath setting titles inside cards.");
      StringValue setting2 = new StringValue(this, "Descriptions", "Default", new String[]{"Default"}, this.visibilityGroup);
      setting2.setDescription("Selects which localized description pack is loaded for module and setting help.");
      listener = () -> {
         this.reloadSettingDescriptionsAsync();
         VisualsConfigFile.saveNow();
      };
      this.descriptions = (StringValue)setting2.withChangeListener(listener);
      StringValue setting3 = new StringValue(this, "SettingNames", "English_Default", new String[]{"English_Default", "English_New"}, this.visibilityGroup);
      setting3.setDescription("Chooses the display naming convention used across module settings.");
      listener = () -> {
         this.reloadSettingNames();
         VisualsConfigFile.saveNow();
      };
      this.settingNames = (StringValue)setting3.withChangeListener(listener).withVisibility(() -> !this.isRussian());

      this.colors = new SettingGroup(this, "Colors", true);
      Color color2 = new Color(14, 16, 26, 224);
      SettingGroup colors2 = this.colors;
      Color color3 = color2;
      String str2 = "BackgroundColor";
      this.backgroundColor = new ColorSetting(this, str2, color3, colors2);
      this.backgroundColor.setDescription("Customizes primary dark glass tint when overrides are active.");
      color2 = new Color(40, 39, 55);
      colors2 = this.colors;
      color3 = color2;
      str2 = "OutlineColor";
      this.outlineColor = (ColorSetting)new ColorSetting(this, str2, color3, colors2).withVisibility(() -> this.isClassicStyle());
      this.outlineColor.setDescription("Sets the classic border colour around panels and controls when Style is Classic.");
      color2 = new Color(34, 34, 48);
      colors2 = this.colors;
      color3 = color2;
      str2 = "HeaderColor";
      this.headerColor = new ColorSetting(this, str2, color3, colors2);
      this.headerColor.setDescription("Custom header bar highlight color for ClickGUI panels.");
      color2 = new Color(226, 232, 240);
      colors2 = this.colors;
      color3 = color2;
      str2 = "TextColor";
      this.textColor = new ColorSetting(this, str2, color3, colors2);
      this.textColor.setDescription("Customizes primary and secondary UI label typography color.");
      color2 = new Color(124, 58, 237);
      colors2 = this.colors;
      color3 = color2;
      str2 = "TextColorHover";
      this.hoverTextColor = new ColorSetting(this, str2, color3, colors2).withClientColorDefault(true).withDefaultClientColorAlpha((short)255);
      this.hoverTextColor.setDescription("Primary violet accent highlight linked to Client Color unless customized.");
      color2 = new Color(34, 197, 94);
      colors2 = this.colors;
      color3 = color2;
      str2 = "TrueColor";
      this.enabledColor = new ColorSetting(this, str2, color3, colors2);
      this.enabledColor.setDescription("Status color used to indicate enabled modules and active badges.");
      color2 = new Color(239, 68, 68);
      colors2 = this.colors;
      color3 = color2;
      str2 = "FalseColor";
      this.disabledColor = new ColorSetting(this, str2, color3, colors2);
      this.disabledColor.setDescription("Status color used for disabled warnings and keybind conflict alerts.");

      // Liquid Glass lives in its own tab so the existing General / Visuals / Visibility / Colors option
      // lists stay exactly as they were; only the material and this theme picker change with the style.
      this.liquidGroup = new SettingGroup(this, "Liquid Glass", true);
      this.liquidTheme = (StringValue)new StringValue(this, "LiquidTheme", "Liquid Glass", new String[]{"Dark", "Light", "Liquid Glass", "Tinted Glass"}, this.liquidGroup)
         .withDisplayName("Liquid Theme")
         .withChangeListener(VisualsConfigFile::saveNow);
      this.liquidTheme.setDescription("Color variant of the Liquid Glass style: Dark, Light, Liquid Glass or Tinted Glass (folds the client accent color into the glass).");
      this.setKeyCode((byte)54);
      this.setToggleSoundEnabled(false);
   }

   public boolean isSolidStyle() {
      String val = this.style.getSelectedValue();
      return "Solid".equals(val) || "Classic".equals(val);
   }

   public boolean isClassicStyle() {
      return this.isSolidStyle();
   }

   /** True when the ClickGUI window should be painted with the Liquid Glass material and theme. */
   public boolean isLiquidGlassStyle() {
      return "Liquid Glass".equals(this.style.getSelectedValue());
   }

   /** Selected Liquid Glass variant name (Dark / Light / Liquid Glass / Tinted Glass). */
   public String getLiquidThemeName() {
      String value = this.liquidTheme != null ? this.liquidTheme.getSelectedValue() : null;
      return value != null ? value : "Liquid Glass";
   }

   public float getTargetGuiScaleFactor() {
      if (this.guiScale != null) {
         String sel = this.guiScale.getSelectedValue();
         if ("Small".equals(sel)) {
            return 0.85F;
         }
         if ("Large".equals(sel)) {
            return 1.25F;
         }
      }
      return 1.0F;
   }

   @Override
   public void onEnable() {
      if (mc.currentScreen instanceof GuiContainer && !this.openInInventory.getValue()) {
         this.toggle();
      } else {
         Augustus.getInstance().getConfigManager().snapshotAll();
         if (mc.thePlayer != null && mc.theWorld != null) {
            if (mc.currentScreen != null) {
               mc.thePlayer.closeScreen();
            }

            mc.displayGuiScreen(Augustus.getInstance().getClickGui());
         }
      }
   }

   @Override
   public void onDisable() {
      Augustus.getInstance().getConfigManager().saveAllAsync();
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription(8);
      this.toggleEventSubscription(40);
   }

   @Override
   public void onTick() {
      if (!(mc.currentScreen instanceof ClickGuiScreen) && !(mc.currentScreen instanceof HudEditorScreen) && this.isToggled()) {
         this.toggle();
      }
   }

   @Override
   public void onDownloadTerrain() {
      this.applyModuleNames();
   }

   public boolean isGerman() {
      return this.language.getSelectedValue().equals("German");
   }

   public boolean isRussian() {
      return this.language.getSelectedValue().equals("Russian");
   }

   private void applyModuleNames() {
      boolean german = this.isGerman();

      for (Module module : (Iterable<Module>)(ClientManagers.moduleManager.getModules())) {
         module.setName(german ? module.getGermanName() : module.getName());
      }
   }

   private void sortCategoryModules() {
      switch (this.sorting.getSelectedValue()) {
         case "Random":
            for (Categorys categorys2 : Categorys.values()) {
               if (!categorys2.hidden) {
                  categorys2.getModules().clear();
                  categorys2.getModules().addAll(categorys2.getDisplayModules());
               }
            }
            break;
         case "Alphabet":
            for (Categorys categorys3 : Categorys.values()) {
               if (!categorys3.hidden) {
                  categorys3.getModules().sort(Comparator.comparing(Module::getModuleName));
               }
            }
            break;
         case "Length":
            for (Categorys categorys4 : Categorys.values()) {
               if (!categorys4.hidden) {
                  categorys4.getModules().sort(Comparator.comparingDouble(obj -> getModuleNameLengthSortKey((Module)obj)));
               }
            }
      }
   }

   private static double getModuleNameLengthSortKey(Module module) {
      CustomFontUtil moduleFont = Augustus.getInstance().getClickGui().getMainWindow().getModuleFont();
      String str = module.getModuleName();
      return (double)(1000.0F - moduleFont.getStringWidth(str));
   }

   private void reloadSettingNames() {
      Augustus.getInstance().getSettingNameManager().requestReload();
   }

   private void reloadSettingDescriptionsAsync() {
      CompletableFuture.runAsync(() -> this.reloadSettingDescriptions());
   }

   private void reloadSettingDescriptions() {
      Augustus.getInstance().getSettingDescriptionManager().loadDescriptions(this.descriptions.getSelectedValue());
   }

   public boolean isClickGuiBlurEnabled() {
      if (this.isSolidStyle()) {
         return false;
      }
      return this.clickGui.isBlurSettingEnabled()
         && (ClientManagers.moduleManager.blur.isToggled() || ClientManagers.moduleManager.blur.inScreens.getValue())
         && KawaseBlurEngine.isAvailable();
   }

   public boolean isWindowBlurActive() {
      return this.isClickGuiBlurEnabled() && this.blurWindows.getValue();
   }

   public boolean isPanelBlurActive() {
      return this.isClickGuiBlurEnabled() && this.blurPanels.getValue();
   }

   public boolean isMenuBlurActive() {
      return this.isClickGuiBlurEnabled() && this.blurMenus.getValue();
   }

   public boolean isOptionBlurActive() {
      return this.isClickGuiBlurEnabled() && this.blurOptions.getValue();
   }

   private void onBlurIntensityChanged() {
      if (ClientManagers.moduleManager != null && ClientManagers.moduleManager.customClientColor != null) {
         ClientManagers.moduleManager.customClientColor.syncBlurFromClickGui(this.blurIntensity.getValue());
      }
      VisualsConfigFile.saveNow();
   }

   /**
    * Keeps the Client Color page's Opacity slider on the same value as this one.
    *
    * <p>This setting stays the single source of truth because {@code UiTheme.glassOpacity()} reads it on
    * every frame; the Client Color module only mirrors it for display and for its own slider.</p>
    */
   private void onGlassOpacityChanged() {
      if (ClientManagers.moduleManager != null && ClientManagers.moduleManager.customClientColor != null) {
         ClientManagers.moduleManager.customClientColor.syncOpacityFromClickGui();
      }
      VisualsConfigFile.saveNow();
   }

   public float getBlurRadius() {
      return Math.max(0.0F, (float)this.blurIntensity.getValue());
   }

   public float getBlurIntensity() {
      return this.getBlurRadius();
   }

   public float getGlassDarkness() {
      return Math.max(0.0F, Math.min(1.0F, (float)(this.glassDarkness.getValue() / 100.0)));
   }

   public float getGlassOpacity() {
      return Math.max(0.0F, Math.min(1.0F, (float)(this.glassOpacity.getValue() / 100.0)));
   }

   public float getSidebarOpacity() {
      return Math.max(0.0F, Math.min(1.0F, (float)(this.sidebarOpacity.getValue() / 100.0)));
   }

   /** Shell corner radius in content pixels (see {@link #cornerRadius}). */
   public float getCornerRadius() {
      return Math.max(0.0F, Math.min(28.0F, (float)this.cornerRadius.getValue()));
   }

   /** Sidebar shadow inset in content pixels (see {@link #sidebarShadowInset}). */
   public float getSidebarShadowInset() {
      return Math.max(0.0F, Math.min(16.0F, (float)this.sidebarShadowInset.getValue()));
   }

   /**
    * Corner-radius scale the nested UiTheme tokens should use for this setting value.
    *
    * <p>Centred on {@link #DEFAULT_CORNER_RADIUS}: 1.0 returns the tokens exactly as authored, 0 squares the
    * whole interior off together with the shell, and the top of the slider lands near 1.5, which is as far
    * as a card or a 26px control can round before it stops reading as a rounded rectangle.</p>
    */
   public float getRadiusBias() {
      return this.getCornerRadius() / DEFAULT_CORNER_RADIUS;
   }

   /**
    * The command palette's numeric settings, looked up by key, or {@code null} for a key this module does not know.
    *
    * <p>WHY a key lookup instead of getters: this is the entire surface {@code net.augustus.ui.spotlight
    * .PaletteSettings} sees, so the palette's package never depends on this class's fields and a setting can be
    * added here without touching the consumer's imports. WHY the unknown key answers {@code null} instead of
    * throwing: the palette draws on the render thread, and the authored reference numbers are the right fallback
    * for a config that predates a setting.</p>
    */
   public DoubleValue paletteNumber(String key) {
      if ("PaletteScale".equals(key)) {
         return this.paletteScale;
      } else if ("PaletteAnchor".equals(key)) {
         return this.paletteAnchor;
      } else if ("PaletteGlass".equals(key)) {
         return this.paletteGlass;
      } else if ("PaletteBlur".equals(key)) {
         return this.paletteBlur;
      } else if ("PaletteSpotlight".equals(key)) {
         return this.paletteSpotlight;
      } else if ("PaletteRadius".equals(key)) {
         return this.paletteRadius;
      } else if ("PaletteGlow".equals(key)) {
         return this.paletteGlow;
      } else if ("PaletteOutline".equals(key)) {
         return this.paletteOutline;
      } else {
         return null;
      }
   }

   /** Whether the sidebar draws its own frosted pane instead of a flat tint over the window's glass. */
   public boolean isSidebarGlassEnabled() {
      return !this.isSolidStyle() && this.sidebarGlass.getValue();
   }

   /** Ambient glow radius around the sidebar's pane, in content pixels; 0 when the sidebar is a flat tint. */
   public float getSidebarGlow() {
      if (!this.isSidebarGlassEnabled()) {
         return 0.0F;
      }
      return Math.max(0.0F, Math.min(48.0F, (float)this.sidebarGlow.getValue()));
   }

   /**
    * Size factor the sidebar's content is drawn at (see {@link #sidebarContentScale}).
    *
    * <p>WHY the rail asks for a factor and not for pixels: every constant in {@code MainClickGuiWindow} is
    * authored at the shipped size, so the rail can multiply its own icon sizes, font sizes and row metrics by
    * this one number and stay correct at any value - including the reference, where the factor is exactly 1.0
    * and the arithmetic is a no-op rather than a second code path.</p>
    */
   public float getSidebarContentScale() {
      return Math.max(MIN_SIDEBAR_CONTENT_SCALE, Math.min(MAX_SIDEBAR_CONTENT_SCALE, (float)this.sidebarContentScale.getValue()))
         / SIDEBAR_CONTENT_SCALE_NEUTRAL;
   }

}
