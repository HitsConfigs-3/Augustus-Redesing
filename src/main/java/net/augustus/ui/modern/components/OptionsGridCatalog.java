package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.settings.GameSettings;
import net.optifine.Lang;

/**
 * Organizes all Video Settings views into {@link SectionSpec} collapsible groups
 * and supports cross-tab search across every Minecraft &amp; OptiFine option.
 */
public final class OptionsGridCatalog {
   public static final int TAB_GENERAL = 0;
   public static final int TAB_QUALITY = 1;
   public static final int TAB_DETAILS = 2;
   public static final int TAB_PERFORMANCE = 3;
   public static final int TAB_ANIMATIONS = 4;
   public static final int TAB_OTHER = 5;
   public static final int TAB_SHADERS = 6;

   public static final class SectionSpec {
      public final String id;
      public final String title;
      public final GameSettings.Options[] options;

      public SectionSpec(String id, String title, GameSettings.Options[] options) {
         this.id = id;
         this.title = title;
         this.options = options;
      }
   }

   private static final SectionSpec[] GENERAL_SECTIONS = new SectionSpec[]{
      new SectionSpec(
         "gen_core",
         "Core Display & Frame",
         new GameSettings.Options[]{
            GameSettings.Options.GRAPHICS,
            GameSettings.Options.RENDER_DISTANCE,
            GameSettings.Options.FOV,
            GameSettings.Options.USE_FULLSCREEN,
            GameSettings.Options.FRAMERATE_LIMIT,
            GameSettings.Options.GUI_SCALE,
            GameSettings.Options.USE_VBO,
            GameSettings.Options.VIEW_BOBBING
         }
      ),
      new SectionSpec(
         "gen_light",
         "Lighting & Camera",
         new GameSettings.Options[]{
            GameSettings.Options.AMBIENT_OCCLUSION,
            GameSettings.Options.AO_LEVEL,
            GameSettings.Options.GAMMA,
            GameSettings.Options.BLOCK_ALTERNATIVES,
            GameSettings.Options.DYNAMIC_LIGHTS,
            GameSettings.Options.DYNAMIC_FOV
         }
      )
   };

   private static final SectionSpec[] QUALITY_SECTIONS = new SectionSpec[]{
      new SectionSpec(
         "qual_filter",
         "Textures & Sampling",
         new GameSettings.Options[]{
            GameSettings.Options.MIPMAP_LEVELS,
            GameSettings.Options.MIPMAP_TYPE,
            GameSettings.Options.AF_LEVEL,
            GameSettings.Options.AA_LEVEL,
            GameSettings.Options.CONNECTED_TEXTURES,
            GameSettings.Options.NATURAL_TEXTURES,
            GameSettings.Options.EMISSIVE_TEXTURES
         }
      ),
      new SectionSpec(
         "qual_enh",
         "Visual Enhancements",
         new GameSettings.Options[]{
            GameSettings.Options.CLEAR_WATER,
            GameSettings.Options.RANDOM_ENTITIES,
            GameSettings.Options.BETTER_GRASS,
            GameSettings.Options.BETTER_SNOW,
            GameSettings.Options.CUSTOM_FONTS,
            GameSettings.Options.CUSTOM_COLORS,
            GameSettings.Options.CUSTOM_SKY,
            GameSettings.Options.CUSTOM_ITEMS,
            GameSettings.Options.CUSTOM_ENTITY_MODELS,
            GameSettings.Options.CUSTOM_GUIS
         }
      )
   };

   private static final SectionSpec[] DETAIL_SECTIONS = new SectionSpec[]{
      new SectionSpec(
         "det_sky",
         "Atmosphere & Sky",
         new GameSettings.Options[]{
            GameSettings.Options.CLOUDS,
            GameSettings.Options.CLOUD_HEIGHT,
            GameSettings.Options.SKY,
            GameSettings.Options.STARS,
            GameSettings.Options.SUN_MOON,
            GameSettings.Options.RAIN,
            GameSettings.Options.FOG_FANCY,
            GameSettings.Options.FOG_START
         }
      ),
      new SectionSpec(
         "det_world",
         "World & Entities",
         new GameSettings.Options[]{
            GameSettings.Options.TREES,
            GameSettings.Options.TRANSLUCENT_BLOCKS,
            GameSettings.Options.DROPPED_ITEMS,
            GameSettings.Options.VIGNETTE,
            GameSettings.Options.ENTITY_SHADOWS,
            GameSettings.Options.HELD_ITEM_TOOLTIPS,
            GameSettings.Options.SHOW_CAPES,
            GameSettings.Options.ALTERNATE_BLOCKS,
            GameSettings.Options.SWAMP_COLORS,
            GameSettings.Options.SMOOTH_BIOMES
         }
      )
   };

   private static final SectionSpec[] PERFORMANCE_SECTIONS = new SectionSpec[]{
      new SectionSpec(
         "perf_engine",
         "Engine & Math",
         new GameSettings.Options[]{
            GameSettings.Options.SMOOTH_FPS,
            GameSettings.Options.SMOOTH_WORLD,
            GameSettings.Options.FAST_RENDER,
            GameSettings.Options.FAST_MATH,
            GameSettings.Options.SMART_ANIMATIONS
         }
      ),
      new SectionSpec(
         "perf_chunks",
         "Chunk Updates & Regions",
         new GameSettings.Options[]{
            GameSettings.Options.CHUNK_UPDATES,
            GameSettings.Options.CHUNK_UPDATES_DYNAMIC,
            GameSettings.Options.RENDER_REGIONS,
            GameSettings.Options.LAZY_CHUNK_LOADING
         }
      )
   };

   private static final SectionSpec[] ANIMATION_SECTIONS = new SectionSpec[]{
      new SectionSpec(
         "anim_blocks",
         "Blocks & Fluids",
         new GameSettings.Options[]{
            GameSettings.Options.ANIMATED_WATER,
            GameSettings.Options.ANIMATED_LAVA,
            GameSettings.Options.ANIMATED_FIRE,
            GameSettings.Options.ANIMATED_PORTAL,
            GameSettings.Options.ANIMATED_REDSTONE,
            GameSettings.Options.ANIMATED_TERRAIN,
            GameSettings.Options.ANIMATED_TEXTURES
         }
      ),
      new SectionSpec(
         "anim_particles",
         "Particles & Effects",
         new GameSettings.Options[]{
            GameSettings.Options.PARTICLES,
            GameSettings.Options.ANIMATED_EXPLOSION,
            GameSettings.Options.ANIMATED_FLAME,
            GameSettings.Options.ANIMATED_SMOKE,
            GameSettings.Options.VOID_PARTICLES,
            GameSettings.Options.WATER_PARTICLES,
            GameSettings.Options.RAIN_SPLASH,
            GameSettings.Options.PORTAL_PARTICLES,
            GameSettings.Options.POTION_PARTICLES,
            GameSettings.Options.DRIPPING_WATER_LAVA,
            GameSettings.Options.FIREWORK_PARTICLES
         }
      )
   };

   private static final SectionSpec[] OTHER_SECTIONS = new SectionSpec[]{
      new SectionSpec(
         "oth_hud",
         "HUD & Diagnostics",
         new GameSettings.Options[]{
            GameSettings.Options.SHOW_FPS,
            GameSettings.Options.LAGOMETER,
            GameSettings.Options.PROFILER,
            GameSettings.Options.ADVANCED_TOOLTIPS,
            GameSettings.Options.SCREENSHOT_SIZE,
            GameSettings.Options.AUTOSAVE_TICKS
         }
      ),
      new SectionSpec(
         "oth_sys",
         "Display & System",
         new GameSettings.Options[]{
            GameSettings.Options.WEATHER,
            GameSettings.Options.TIME,
            GameSettings.Options.ANAGLYPH,
            GameSettings.Options.SHOW_GL_ERRORS
         }
      )
   };

   private OptionsGridCatalog() {
   }

   public static SectionSpec[] sectionsForTab(int tab) {
      switch (tab) {
         case TAB_QUALITY:
            return QUALITY_SECTIONS;
         case TAB_DETAILS:
            return DETAIL_SECTIONS;
         case TAB_PERFORMANCE:
            return PERFORMANCE_SECTIONS;
         case TAB_ANIMATIONS:
            return ANIMATION_SECTIONS;
         case TAB_OTHER:
            return OTHER_SECTIONS;
         case TAB_GENERAL:
         default:
            return GENERAL_SECTIONS;
      }
   }

   public static List<GameSettings.Options> searchAll(GameSettings gs, String query) {
      List<GameSettings.Options> matches = new ArrayList<>();
      if (query == null || query.trim().isEmpty()) {
         return matches;
      }
      String needle = query.trim().toLowerCase();
      int[] tabs = new int[]{TAB_GENERAL, TAB_QUALITY, TAB_DETAILS, TAB_PERFORMANCE, TAB_ANIMATIONS, TAB_OTHER};
      for (int t : tabs) {
         SectionSpec[] secs = sectionsForTab(t);
         for (SectionSpec sec : secs) {
            for (GameSettings.Options opt : sec.options) {
               if (opt == null || matches.contains(opt)) {
                  continue;
               }
               String label = VideoOptionAdapter.getLabel(gs, opt).toLowerCase();
               String val = VideoOptionAdapter.getValueText(gs, opt).toLowerCase();
               String key = opt.name().toLowerCase();
               if (label.contains(needle) || val.contains(needle) || key.contains(needle)) {
                  matches.add(opt);
               }
            }
         }
      }
      return matches;
   }

   public static String tabDisplayName(int tab) {
      switch (tab) {
         case TAB_QUALITY:
            return clean(Lang.get("of.options.quality"), "Quality");
         case TAB_DETAILS:
            return clean(Lang.get("of.options.details"), "Details");
         case TAB_PERFORMANCE:
            return clean(Lang.get("of.options.performance"), "Performance");
         case TAB_ANIMATIONS:
            return clean(Lang.get("of.options.animations"), "Animations");
         case TAB_OTHER:
            return clean(Lang.get("of.options.other"), "Other");
         case TAB_SHADERS:
            return clean(Lang.get("of.options.shaders"), "Shaders");
         case TAB_GENERAL:
         default:
            return Lang.get("options.video.general", "General");
      }
   }

   private static String clean(String s, String fallback) {
      if (s == null || s.trim().isEmpty()) {
         return fallback;
      }
      return s.endsWith("...") ? s.substring(0, s.length() - 3) : s;
   }
}
