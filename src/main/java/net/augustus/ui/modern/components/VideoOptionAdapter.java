package net.augustus.ui.modern.components;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.optifine.Lang;
import net.optifine.config.Config;

/**
 * Maps every Minecraft &amp; OptiFine {@link GameSettings.Options} setting to its most
 * natural web-app control ({@link ControlKind#SWITCH}, {@link ControlKind#BUTTON_GROUP},
 * {@link ControlKind#TOGGLE_BUTTON}, {@link ControlKind#DROPDOWN},
 * {@link ControlKind#COMBOBOX}, {@link ControlKind#NUMBER_STEPPER},
 * {@link ControlKind#SLIDER}, {@link ControlKind#CELL_SLIDER}) and provides direct
 * single-step read/write access against {@link GameSettings}.
 */
public final class VideoOptionAdapter {
   public enum ControlKind {
      SWITCH,
      TOGGLE_BUTTON,
      BUTTON_GROUP,
      DROPDOWN,
      COMBOBOX,
      NUMBER_STEPPER,
      SLIDER,
      SLIDER_STEPPER,
      CELL_SLIDER
   }

   private static final int[] CLOUDS_VALUES = new int[]{0, 1, 2, 3};
   private static final int[] TREES_VALUES = new int[]{0, 1, 4, 2};
   private static final int[] RAIN_VALUES = new int[]{0, 1, 2, 3};
   private static final int[] DEFAULT_FAST_FANCY_VALUES = new int[]{0, 1, 2};
   private static final int[] OFF_FAST_FANCY_VALUES = new int[]{3, 1, 2};
   private static final int[] TIME_VALUES = new int[]{0, 1, 2};
   private static final int[] AUTOSAVE_VALUES = new int[]{900, 1800, 3600, 7200, 14400, 28800};
   private static final int[] SCREENSHOT_VALUES = new int[]{1, 2, 3, 4};
   private static final int[] ANIM_WATER_LAVA_VALUES = new int[]{0, 1, 2};
   private static final float[] FOG_START_VALUES = new float[]{0.2F, 0.4F, 0.6F, 0.8F};
   private static final int[] AF_VALUES = new int[]{1, 2, 4, 8, 16};
   private static final int[] AA_VALUES = new int[]{0, 2, 4, 6, 8, 12, 16};

   private VideoOptionAdapter() {
   }

   public static ControlKind controlKindFor(GameSettings.Options opt) {
      if (opt == null) {
         return ControlKind.TOGGLE_BUTTON;
      }
      switch (opt) {
         case GAMMA:
         case AO_LEVEL:
         case SENSITIVITY:
         case CHAT_SCALE:
         case CHAT_OPACITY:
         case CHAT_WIDTH:
         case CHAT_HEIGHT_FOCUSED:
         case CHAT_HEIGHT_UNFOCUSED:
            return ControlKind.SLIDER_STEPPER;
         case FOV:
         case FRAMERATE_LIMIT:
         case CLOUD_HEIGHT:
            return ControlKind.SLIDER;
         case RENDER_DISTANCE:
         case MIPMAP_LEVELS:
         case CHUNK_UPDATES:
         case SCREENSHOT_SIZE:
            return ControlKind.NUMBER_STEPPER;
         case FULLSCREEN_MODE:
            return ControlKind.COMBOBOX;
         case CLOUDS:
         case TREES:
         case RAIN:
         case AA_LEVEL:
         case AF_LEVEL:
         case AUTOSAVE_TICKS:
         case FOG_START:
         case MIPMAP_TYPE:
         case ANIMATED_WATER:
         case ANIMATED_LAVA:
            return ControlKind.DROPDOWN;
         case GRAPHICS:
         case AMBIENT_OCCLUSION:
         case GUI_SCALE:
         case PARTICLES:
         case FOG_FANCY:
         case TRANSLUCENT_BLOCKS:
         case DROPPED_ITEMS:
         case VIGNETTE:
         case BETTER_GRASS:
         case CONNECTED_TEXTURES:
         case DYNAMIC_LIGHTS:
         case TIME:
         case CHAT_VISIBILITY:
            return ControlKind.BUTTON_GROUP;
         default:
            return ControlKind.SWITCH;
      }
   }

   public static String getLabel(GameSettings gs, GameSettings.Options opt) {
      String raw = gs.getKeyBinding(opt);
      int colon = raw.indexOf(": ");
      if (colon > 0) {
         return raw.substring(0, colon);
      }
      return I18n.format(opt.getEnumString(), new Object[0]);
   }

   public static String getValueText(GameSettings gs, GameSettings.Options opt) {
      String raw = gs.getKeyBinding(opt);
      int colon = raw.indexOf(": ");
      if (colon >= 0 && colon + 2 <= raw.length()) {
         return raw.substring(colon + 2);
      }
      return raw;
   }

   public static boolean isBooleanOn(GameSettings gs, GameSettings.Options opt) {
      switch (opt) {
         case INVERT_MOUSE:
            return gs.invertMouse;
         case TOUCHSCREEN:
            return gs.touchscreen;
         case FORCE_UNICODE_FONT:
            return gs.forceUnicodeFont;
         case CHAT_COLOR:
            return gs.chatColours;
         case CHAT_LINKS:
            return gs.chatLinks;
         case CHAT_LINKS_PROMPT:
            return gs.chatLinksPrompt;
         case REDUCED_DEBUG_INFO:
            return gs.reducedDebugInfo;
         case VIEW_BOBBING:
            return gs.viewBobbing;
         case USE_VBO:
            return gs.useVbo;
         case BLOCK_ALTERNATIVES:
            return gs.allowBlockAlternatives;
         case USE_FULLSCREEN:
            return gs.fullScreen;
         case ANAGLYPH:
            return gs.anaglyph;
         case ENTITY_SHADOWS:
            return gs.entityShadows;
         case HELD_ITEM_TOOLTIPS:
            return gs.heldItemTooltips;
         case ADVANCED_TOOLTIPS:
            return gs.advancedItemTooltips;
         case CLEAR_WATER:
            return gs.ofClearWater;
         case RANDOM_ENTITIES:
            return gs.ofRandomEntities;
         case BETTER_SNOW:
            return gs.ofBetterSnow;
         case CUSTOM_FONTS:
            return gs.ofCustomFonts;
         case CUSTOM_COLORS:
            return gs.ofCustomColors;
         case NATURAL_TEXTURES:
            return gs.ofNaturalTextures;
         case CUSTOM_SKY:
            return gs.ofCustomSky;
         case CUSTOM_ITEMS:
            return gs.ofCustomItems;
         case CUSTOM_ENTITY_MODELS:
            return gs.ofCustomEntityModels;
         case CUSTOM_GUIS:
            return gs.ofCustomGuis;
         case EMISSIVE_TEXTURES:
            return gs.ofEmissiveTextures;
         case SKY:
            return gs.ofSky;
         case STARS:
            return gs.ofStars;
         case SUN_MOON:
            return gs.ofSunMoon;
         case SHOW_CAPES:
            return gs.ofShowCapes;
         case ALTERNATE_BLOCKS:
            return gs.ofAlternateBlocks;
         case SWAMP_COLORS:
            return gs.ofSwampColors;
         case SMOOTH_BIOMES:
            return gs.ofSmoothBiomes;
         case SMOOTH_FPS:
            return gs.ofSmoothFps;
         case SMOOTH_WORLD:
            return gs.ofSmoothWorld;
         case FAST_RENDER:
            return gs.ofFastRender;
         case FAST_MATH:
            return gs.ofFastMath;
         case CHUNK_UPDATES_DYNAMIC:
            return gs.ofChunkUpdatesDynamic;
         case RENDER_REGIONS:
            return gs.ofRenderRegions;
         case LAZY_CHUNK_LOADING:
            return gs.ofLazyChunkLoading;
         case SMART_ANIMATIONS:
            return gs.ofSmartAnimations;
         case ANIMATED_FIRE:
            return gs.ofAnimatedFire;
         case ANIMATED_PORTAL:
            return gs.ofAnimatedPortal;
         case ANIMATED_REDSTONE:
            return gs.ofAnimatedRedstone;
         case ANIMATED_EXPLOSION:
            return gs.ofAnimatedExplosion;
         case ANIMATED_FLAME:
            return gs.ofAnimatedFlame;
         case ANIMATED_SMOKE:
            return gs.ofAnimatedSmoke;
         case VOID_PARTICLES:
            return gs.ofVoidParticles;
         case WATER_PARTICLES:
            return gs.ofWaterParticles;
         case RAIN_SPLASH:
            return gs.ofRainSplash;
         case PORTAL_PARTICLES:
            return gs.ofPortalParticles;
         case POTION_PARTICLES:
            return gs.ofPotionParticles;
         case DRIPPING_WATER_LAVA:
            return gs.ofDrippingWaterLava;
         case ANIMATED_TERRAIN:
            return gs.ofAnimatedTerrain;
         case ANIMATED_TEXTURES:
            return gs.ofAnimatedTextures;
         case FIREWORK_PARTICLES:
            return gs.ofFireworkParticles;
         case LAGOMETER:
            return gs.ofLagometer;
         case PROFILER:
            return gs.ofProfiler;
         case SHOW_FPS:
            return gs.ofShowFps;
         case WEATHER:
            return gs.ofWeather;
         case SHOW_GL_ERRORS:
            return gs.ofShowGlErrors;
         case DYNAMIC_FOV:
            return gs.ofDynamicFov;
         default:
            return gs.getOptionOrdinalValue(opt);
      }
   }

   public static String[] getChoices(GameSettings.Options opt) {
      switch (opt) {
         case GRAPHICS:
            return new String[]{I18n.format("options.graphics.fast", new Object[0]), I18n.format("options.graphics.fancy", new Object[0])};
         case AMBIENT_OCCLUSION:
            return new String[]{I18n.format("options.ao.off", new Object[0]), I18n.format("options.ao.min", new Object[0]), I18n.format("options.ao.max", new Object[0])};
         case GUI_SCALE:
            return new String[]{
               I18n.format("options.guiScale.auto", new Object[0]),
               I18n.format("options.guiScale.small", new Object[0]),
               I18n.format("options.guiScale.normal", new Object[0]),
               I18n.format("options.guiScale.large", new Object[0])
            };
         case PARTICLES:
            return new String[]{
               I18n.format("options.particles.all", new Object[0]),
               I18n.format("options.particles.decreased", new Object[0]),
               I18n.format("options.particles.minimal", new Object[0])
            };
         case FOG_FANCY:
            return new String[]{Lang.getFast(), Lang.getFancy(), Lang.getOff()};
         case TRANSLUCENT_BLOCKS:
         case DROPPED_ITEMS:
         case VIGNETTE:
            return new String[]{Lang.getDefault(), Lang.getFast(), Lang.getFancy()};
         case BETTER_GRASS:
         case CONNECTED_TEXTURES:
         case DYNAMIC_LIGHTS:
            return new String[]{Lang.getOff(), Lang.getFast(), Lang.getFancy()};
         case TIME:
            return new String[]{Lang.getDefault(), Lang.get("of.options.time.dayOnly"), Lang.get("of.options.time.nightOnly")};
         case CHAT_VISIBILITY:
            return new String[]{
               I18n.format("options.chat.visibility.full", new Object[0]),
               I18n.format("options.chat.visibility.system", new Object[0]),
               I18n.format("options.chat.visibility.hidden", new Object[0])
            };
         case CLOUDS:
            return new String[]{Lang.getDefault(), Lang.getFast(), Lang.getFancy(), Lang.getOff()};
         case TREES:
            return new String[]{Lang.getDefault(), Lang.getFast(), Lang.get("of.options.trees.smart", "Smart"), Lang.getFancy()};
         case RAIN:
            return new String[]{Lang.getDefault(), Lang.getFast(), Lang.getFancy(), Lang.getOff()};
         case MIPMAP_TYPE:
            return new String[]{
               Lang.get("of.options.mipmap.nearest"),
               Lang.get("of.options.mipmap.linear"),
               Lang.get("of.options.mipmap.bilinear"),
               Lang.get("of.options.mipmap.trilinear")
            };
         case AUTOSAVE_TICKS:
            return new String[]{
               Lang.get("of.options.save.45s"),
               Lang.get("of.options.save.90s"),
               Lang.get("of.options.save.3min"),
               Lang.get("of.options.save.6min"),
               Lang.get("of.options.save.12min"),
               Lang.get("of.options.save.24min")
            };
         case FOG_START:
            return new String[]{"0.2", "0.4", "0.6", "0.8"};
         case AF_LEVEL:
            return new String[]{Lang.getOff(), "2", "4", "8", "16"};
         case AA_LEVEL:
            return new String[]{Lang.getOff(), "2", "4", "6", "8", "12", "16"};
         case ANIMATED_WATER:
         case ANIMATED_LAVA:
            return new String[]{Lang.getOn(), Lang.get("of.options.animation.dynamic"), Lang.getOff()};
         case FULLSCREEN_MODE:
            String[] modes = Config.getFullscreenModes();
            String[] out = new String[modes.length + 1];
            out[0] = Lang.getDefault();
            System.arraycopy(modes, 0, out, 1, modes.length);
            return out;
         default:
            return new String[0];
      }
   }

   public static int getChoiceIndex(GameSettings gs, GameSettings.Options opt) {
      switch (opt) {
         case GRAPHICS:
            return gs.fancyGraphics ? 1 : 0;
         case AMBIENT_OCCLUSION:
            return Math.max(0, Math.min(2, gs.ambientOcclusion));
         case GUI_SCALE:
            return Math.max(0, Math.min(3, gs.guiScale));
         case PARTICLES:
            return Math.max(0, Math.min(2, gs.particleSetting));
         case FOG_FANCY:
            return indexOfInt(gs.ofFogType, new int[]{1, 2, 3});
         case TRANSLUCENT_BLOCKS:
            return indexOfInt(gs.ofTranslucentBlocks, DEFAULT_FAST_FANCY_VALUES);
         case DROPPED_ITEMS:
            return indexOfInt(gs.ofDroppedItems, DEFAULT_FAST_FANCY_VALUES);
         case VIGNETTE:
            return indexOfInt(gs.ofVignette, DEFAULT_FAST_FANCY_VALUES);
         case BETTER_GRASS:
            return indexOfInt(gs.ofBetterGrass, OFF_FAST_FANCY_VALUES);
         case CONNECTED_TEXTURES:
            return indexOfInt(gs.ofConnectedTextures, OFF_FAST_FANCY_VALUES);
         case DYNAMIC_LIGHTS:
            return indexOfInt(gs.ofDynamicLights, OFF_FAST_FANCY_VALUES);
         case TIME:
            return indexOfInt(gs.ofTime, TIME_VALUES);
         case CHAT_VISIBILITY:
            return gs.chatVisibility != null ? Math.max(0, Math.min(2, gs.chatVisibility.getChatVisibility())) : 0;
         case CLOUDS:
            return indexOfInt(gs.ofClouds, CLOUDS_VALUES);
         case TREES:
            return indexOfInt(gs.ofTrees, TREES_VALUES);
         case RAIN:
            return indexOfInt(gs.ofRain, RAIN_VALUES);
         case MIPMAP_TYPE:
            return Math.max(0, Math.min(3, gs.ofMipmapType));
         case AUTOSAVE_TICKS:
            return indexOfInt(gs.ofAutoSaveTicks, AUTOSAVE_VALUES);
         case FOG_START:
            return indexOfFloat(gs.ofFogStart, FOG_START_VALUES);
         case AF_LEVEL:
            return indexOfInt(gs.ofAfLevel, AF_VALUES);
         case AA_LEVEL:
            return indexOfInt(gs.ofAaLevel, AA_VALUES);
         case ANIMATED_WATER:
            return indexOfInt(gs.ofAnimatedWater, ANIM_WATER_LAVA_VALUES);
         case ANIMATED_LAVA:
            return indexOfInt(gs.ofAnimatedLava, ANIM_WATER_LAVA_VALUES);
         case FULLSCREEN_MODE:
            if ("Default".equals(gs.ofFullscreenMode)) {
               return 0;
            }
            List<String> list = Arrays.asList(Config.getFullscreenModes());
            int idx = list.indexOf(gs.ofFullscreenMode);
            return idx < 0 ? 0 : idx + 1;
         default:
            return 0;
      }
   }

   public static void selectChoiceIndex(GameSettings gs, GameSettings.Options opt, int targetIndex) {
      String[] choices = getChoices(opt);
      if (choices.length == 0 || targetIndex < 0 || targetIndex >= choices.length) {
         return;
      }
      int prevIndex = (targetIndex - 1 + choices.length) % choices.length;
      switch (opt) {
         case GRAPHICS:
            if ((gs.fancyGraphics ? 1 : 0) != targetIndex) {
               gs.setOptionValue(opt, 1);
            }
            return;
         case AMBIENT_OCCLUSION:
            gs.setOptionValue(opt, (targetIndex - gs.ambientOcclusion + 3) % 3);
            return;
         case GUI_SCALE:
            gs.setOptionValue(opt, (targetIndex - gs.guiScale + 4) % 4);
            return;
         case PARTICLES:
            gs.setOptionValue(opt, (targetIndex - gs.particleSetting + 3) % 3);
            return;
         case CHAT_VISIBILITY:
            int curVis = gs.chatVisibility != null ? gs.chatVisibility.getChatVisibility() : 0;
            gs.setOptionValue(opt, (targetIndex - curVis + 3) % 3);
            gs.saveOptions();
            return;
         case MIPMAP_TYPE:
            gs.setOptionFloatValue(opt, (float)targetIndex);
            gs.saveOptions();
            return;
         case AF_LEVEL:
            gs.setOptionFloatValue(opt, (float)AF_VALUES[targetIndex]);
            gs.saveOptions();
            return;
         case AA_LEVEL:
            gs.setOptionFloatValue(opt, (float)AA_VALUES[targetIndex]);
            gs.saveOptions();
            return;
         case FULLSCREEN_MODE:
            gs.setOptionFloatValue(opt, (float)targetIndex);
            gs.saveOptions();
            return;
         case FOG_FANCY:
            gs.ofFogType = new int[]{1, 2, 3}[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case TRANSLUCENT_BLOCKS:
            gs.ofTranslucentBlocks = DEFAULT_FAST_FANCY_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case DROPPED_ITEMS:
            gs.ofDroppedItems = DEFAULT_FAST_FANCY_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case VIGNETTE:
            gs.ofVignette = DEFAULT_FAST_FANCY_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case BETTER_GRASS:
            gs.ofBetterGrass = OFF_FAST_FANCY_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case CONNECTED_TEXTURES:
            gs.ofConnectedTextures = OFF_FAST_FANCY_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case DYNAMIC_LIGHTS:
            gs.ofDynamicLights = OFF_FAST_FANCY_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case TIME:
            gs.ofTime = TIME_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case CLOUDS:
            gs.ofClouds = CLOUDS_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case TREES:
            gs.ofTrees = TREES_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case RAIN:
            gs.ofRain = RAIN_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case AUTOSAVE_TICKS:
            gs.ofAutoSaveTicks = AUTOSAVE_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case FOG_START:
            gs.ofFogStart = FOG_START_VALUES[prevIndex];
            gs.setOptionValue(opt, 1);
            return;
         case ANIMATED_WATER:
            gs.ofAnimatedWater = ANIM_WATER_LAVA_VALUES[targetIndex];
            gs.saveOptions();
            return;
         case ANIMATED_LAVA:
            gs.ofAnimatedLava = ANIM_WATER_LAVA_VALUES[targetIndex];
            gs.saveOptions();
            return;
         default:
            gs.setOptionValue(opt, 1);
      }
   }

   public static void stepNumber(GameSettings gs, GameSettings.Options opt, int delta) {
      if (opt == GameSettings.Options.RENDER_DISTANCE || opt == GameSettings.Options.MIPMAP_LEVELS || opt == GameSettings.Options.FOV) {
         float cur = gs.getOptionFloatValue(opt);
         float step = opt == GameSettings.Options.FOV ? (delta > 0 ? 5.0F : -5.0F) : (delta > 0 ? 1.0F : -1.0F);
         float min = GameSettings.Options.getOptionValueMin(opt);
         float max = GameSettings.Options.getOptionValueMax(opt);
         float next = Math.max(min, Math.min(max, cur + step));
         gs.setOptionFloatValue(opt, next);
         gs.saveOptions();
      } else if (opt == GameSettings.Options.GAMMA
         || opt == GameSettings.Options.AO_LEVEL
         || opt == GameSettings.Options.SENSITIVITY
         || opt == GameSettings.Options.CHAT_SCALE
         || opt == GameSettings.Options.CHAT_OPACITY
         || opt == GameSettings.Options.CHAT_WIDTH
         || opt == GameSettings.Options.CHAT_HEIGHT_FOCUSED
         || opt == GameSettings.Options.CHAT_HEIGHT_UNFOCUSED) {
         float cur = gs.getOptionFloatValue(opt);
         float step = delta > 0 ? 0.05F : -0.05F;
         float min = GameSettings.Options.getOptionValueMin(opt);
         float max = GameSettings.Options.getOptionValueMax(opt);
         float next = Math.max(min, Math.min(max, Math.round((cur + step) * 20.0F) / 20.0F));
         gs.setOptionFloatValue(opt, next);
         gs.saveOptions();
      } else if (opt == GameSettings.Options.CHUNK_UPDATES) {
         int next = Math.max(1, Math.min(5, gs.ofChunkUpdates + delta));
         gs.ofChunkUpdates = next;
         gs.saveOptions();
      } else if (opt == GameSettings.Options.SCREENSHOT_SIZE) {
         int next = Math.max(1, Math.min(4, gs.ofScreenshotSize + delta));
         gs.ofScreenshotSize = next;
         gs.saveOptions();
      }
   }

   public static boolean canStepDec(GameSettings gs, GameSettings.Options opt) {
      if (opt == GameSettings.Options.CHUNK_UPDATES) {
         return gs.ofChunkUpdates > 1;
      }
      if (opt == GameSettings.Options.SCREENSHOT_SIZE) {
         return gs.ofScreenshotSize > 1;
      }
      return gs.getOptionFloatValue(opt) > GameSettings.Options.getOptionValueMin(opt);
   }

   public static boolean canStepInc(GameSettings gs, GameSettings.Options opt) {
      if (opt == GameSettings.Options.CHUNK_UPDATES) {
         return gs.ofChunkUpdates < 5;
      }
      if (opt == GameSettings.Options.SCREENSHOT_SIZE) {
         return gs.ofScreenshotSize < 4;
      }
      return gs.getOptionFloatValue(opt) < GameSettings.Options.getOptionValueMax(opt);
   }

   private static int indexOfInt(int value, int[] array) {
      for (int i = 0; i < array.length; i++) {
         if (array[i] == value) {
            return i;
         }
      }
      return 0;
   }

   private static int indexOfFloat(float value, float[] array) {
      int best = 0;
      float bestDiff = Float.MAX_VALUE;
      for (int i = 0; i < array.length; i++) {
         float d = Math.abs(array[i] - value);
         if (d < bestDiff) {
            bestDiff = d;
            best = i;
         }
      }
      return best;
   }
}
