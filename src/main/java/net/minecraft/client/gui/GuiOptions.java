package net.minecraft.client.gui;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.config.VisualsConfigFile;
import net.augustus.events.listeners.GuiScaleListener;
import net.augustus.font.FontManager;
import net.augustus.modules.render.ClickGui;
import net.augustus.modules.render.CustomCape;
import net.augustus.modules.render.CustomClientColor;
import net.augustus.performance.PerformanceManager;
import net.minecraft.client.Minecraft;
import net.augustus.render.RenderUtil;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.StringValue;
import net.augustus.ui.menu.HomeMainMenuScreen;
import net.augustus.ui.modern.components.ChatViewHelper;
import net.augustus.ui.modern.components.ClientSettingsCatalog;
import net.augustus.ui.modern.components.ControlsViewHelper;
import net.augustus.ui.modern.components.LanguageViewHelper;
import net.augustus.ui.modern.components.OptionsGridCatalog;
import net.augustus.ui.modern.components.OptionsSidebar;
import net.augustus.ui.modern.components.ResourcePacksViewHelper;
import net.augustus.ui.modern.components.SkinPreviewRenderer;
import net.augustus.ui.modern.components.SkinViewHelper;
import net.augustus.ui.modern.components.SoundsViewHelper;
import net.augustus.ui.modern.components.UnderlineTabs;
import net.augustus.ui.modern.components.VideoOptionAdapter;
import net.augustus.ui.modern.components.WebOptionWidgets;
import net.augustus.ui.modern.components.ChatViewHelper.ChatSection;
import net.augustus.ui.modern.components.ClientSettingsCatalog.ClientItem;
import net.augustus.ui.modern.components.ClientSettingsCatalog.ClientSection;
import net.augustus.ui.modern.components.ClientSettingsCatalog.ItemKind;
import net.augustus.ui.modern.components.ControlsViewHelper.KeySection;
import net.augustus.ui.modern.components.OptionsGridCatalog.SectionSpec;
import net.augustus.ui.modern.components.SkinViewHelper.SkinItem;
import net.augustus.ui.modern.components.SkinViewHelper.SkinItemKind;
import net.augustus.ui.modern.components.SkinViewHelper.SkinSection;
import net.augustus.ui.modern.components.SoundsViewHelper.SoundSection;
import net.augustus.ui.modern.components.UnderlineTabs.TabItem;
import net.augustus.ui.modern.components.VideoOptionAdapter.ControlKind;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.render.BlurComponent;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.audio.SoundEventAccessorComposite;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.GuiYesNoCallback;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.Language;
import net.minecraft.client.resources.ResourcePackRepository.Entry;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.settings.GameSettings.Options;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.EnumDifficulty;
import net.optifine.Lang;
import net.optifine.config.Config;
import net.optifine.gui.GuiScreenCapeOF;
import net.optifine.gui.TooltipProviderOptions;
import net.optifine.shaders.Shaders;
import net.optifine.shaders.gui.GuiShaderOptions;
import net.optifine.shaders.gui.GuiShaders;
import org.lwjgl.Sys;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public class GuiOptions extends GuiScreen implements GuiYesNoCallback {
   private static final int YESNO_DIFFICULTY_LOCK = 109;
   private static final int YESNO_RESET_VIDEO = 9999;
   private static int persistedSidebarSection = 101;
   private static int persistedVideoTab = 0;
   private static int persistedClientTab = 0;
   private static int persistedControlsTab = 0;
   private static int persistedSoundsTab = 0;
   private static int persistedSkinTab = 0;
   private static int persistedLanguageTab = 0;
   private static int persistedPacksTab = 0;
   private static int persistedChatTab = 0;
   private static boolean persistedSidebarCollapsed = false;
   final GameSettings game_settings_1;
   private final OptionsSidebar sidebar = new OptionsSidebar();
   final ResourcePacksViewHelper packsHelper = new ResourcePacksViewHelper();
   private TabItem[] videoTabs;
   private TabItem[] clientTabs;
   private TabItem[] controlsTabs;
   private TabItem[] soundsTabs;
   private TabItem[] skinTabs;
   private TabItem[] languageTabs;
   private TabItem[] packsTabs;
   private TabItem[] chatTabs;
   private UnderlineTabs videoUnderlineTabs;
   private UnderlineTabs clientUnderlineTabs;
   private UnderlineTabs controlsUnderlineTabs;
   private UnderlineTabs soundsUnderlineTabs;
   private UnderlineTabs skinUnderlineTabs;
   private UnderlineTabs languageUnderlineTabs;
   private UnderlineTabs packsUnderlineTabs;
   private UnderlineTabs chatUnderlineTabs;
   boolean chatPreviewFocused = true;
   private final Map switchAnim = new HashMap();
   private final Map hoverAnim = new HashMap();
   private final Map collapsedSections = new HashMap();
   private int cardX;
   private int cardY;
   private int cardW;
   private int cardH;
   private float sidebarAnimW = 162.0F;
   private int sidebarTargetW = 162;
   private int mainX;
   private int mainW;
   private int topBarX;
   private int topBarY;
   private int topBarW;
   private int topBarH;
   private int sidebarToggleX;
   private int sidebarToggleY;
   private int sidebarToggleSize;
   private int searchX;
   private int searchY;
   private int searchW;
   private int searchH;
   private int moreBtnX;
   private int moreBtnY;
   private int moreBtnSize;
   private int doneBtnX;
   private int doneBtnY;
   private int doneBtnW;
   private int doneBtnH;
   private boolean showBentoRow;
   private int bentoY;
   private int bentoH;
   private int bentoCardW;
   private int bentoGap;
   private int[] bentoCardX = new int[3];
   private int mainCardX;
   private int mainCardY;
   private int mainCardW;
   private int mainCardH;
   private int tabsY;
   private int tabsH;
   private int gridX;
   private int gridW;
   private int gridTop;
   private int gridBottom;
   private float gridScrollY = 0.0F;
   private float gridTotalHeight = 0.0F;
   private float unit = 1.0F;
   private int pad;
   private int titleY;
   private int mainTabX;
   private int mainTabY;
   private int mainTabH;
   private int mainTabRight;
   private int subTabX;
   private int subTabY;
   private int subTabW;
   private int subTabH;
   private int contentTop;
   private int detailX;
   private int detailW;
   private int detailTop;
   private int detailBottom;
   private int hintY;
   private InterFontUtil tabFontCache = null;
   private final List mainTabRects = new ArrayList();
   private final List subTabRects = new ArrayList();
   private String detailTitle = null;
   private String[] detailLines = null;
   private float reveal = 0.0F;
   private boolean closing = false;
   private float listReveal = 1.0F;
   private int listRevealKey = Integer.MIN_VALUE;
   private float detailReveal = 1.0F;
   private String detailRevealKey = null;
   private boolean guiScalePickerOpen = false;
   private float guiScalePickerReveal = 0.0F;
   private int guiScalePickerStartIndex = 0;
   private float gsChevLx;
   private float gsChevRx;
   private float gsChevY;
   private float gsChevSize;
   private float gsDoneX;
   private float gsDoneY;
   private float gsDoneW;
   private float gsDoneH;
   private float gsBackX;
   private float gsBackY;
   private float gsBackW;
   private float gsBackH;
   private float packsBarY;
   private float packsBarH;
   private float packsClearX;
   private float packsClearW;
   private float packsFolderX;
   private float packsFolderW;
   private float packsScanX;
   private float packsScanW;
   private float packsApplyX;
   private float packsApplyW;
   private static final int[] CATEGORY_ACTIONS = new int[]{101, 9001, 100, 106, 110, 102, 105, 103};
   private static final LucideIcon[] CATEGORY_ICONS = {LucideIcon.DEVICE_DESKTOP, LucideIcon.PALETTE,
         LucideIcon.KEYBOARD, LucideIcon.ACTIVITY, LucideIcon.SHIRT, LucideIcon.GLOBE, LucideIcon.BOXES, LucideIcon.USERS_GROUP};
   private final OptionsStudio studio = new OptionsStudio();
   private GridEntry inspected;
   private boolean compactDetail;
   private float scrollTarget;
   private float scrollGrab = -1;
   private Entry dragPack;
   private int dragPackY;
   private boolean draggingPack;
   private String lastSearch = "";
   private int currentSection = -1;
   private long profileErrorUntil;
   private boolean hasQuery() { return !searchQuery.trim().isEmpty(); }
   private boolean compact() { return width < 510; }
   private static String ui(String key) { return I18n.format("augustus.settings." + key, new Object[0]); }
   private String searchQuery = "";
   private boolean searchFocused = false;
   private Options activeVideoSliderDrag = null;
   private ClientItem activeClientSliderDrag = null;
   private SoundCategory activeSoundSliderDrag = null;
   private float dragStartX;
   private float dragWidth;
   KeyBinding activeKeybindListen = null;
   private int skinStageX;
   private int skinStageY;
   private int skinStageW;
   private int skinStageH;
   private boolean draggingSkinModel = false;
   private int skinDragLastX;
   private int skinDragLastY;
   private float skinYaw = 18.0F;
   private float skinPitch = 4.0F;
   private float skinZoom = 1.0F;
   private int skinPoseMode = 0;
   private boolean skinAutoSpin = false;
   private boolean skinSlimArms = false;
   private String skinPreviewUser = "";
   private EnumPlayerModelParts hoveredSkinPart = null;
   private EnumPlayerModelParts flashSkinPart = null;
   private long flashSkinUntilMs = 0L;
   private String skinStatusHint = "";
   private Options popoverVideoOption = null;
   private ClientItem popoverClientItem = null;
   private SkinItem popoverSkinItem = null;
   private boolean popoverIsMoreMenu = false;
   private boolean popoverSearchable = false;
   private String popoverSearchText = "";
   private float popoverX;
   private float popoverY;
   private float popoverW;
   private float popoverH;
   private float popoverScrollY = 0.0F;
   private final List laidOutEntries = new ArrayList();
   private String hoveredTooltipTitle = null;
   private String[] hoveredTooltipLines = null;
   private int hoverLastX = -1;
   private int hoverLastY = -1;
   private long hoverStillSince = 0L;
   private boolean drawingParent = false;
   private ArrayList shaderPackNames = new ArrayList();
   private int shaderSelectedIndex = 0;

   public GuiOptions(GuiScreen screen, GameSettings gameSettings) {
      super(screen);
      this.game_settings_1 = gameSettings;
      GuiScreen.NO_TOGGLE_SCREENS.add(this);
   }

   private boolean isClientSettingsMode() {
      return persistedSidebarSection == 9001;
   }

   private boolean isControlsMode() {
      return persistedSidebarSection == 100;
   }

   private boolean isSoundsMode() {
      return persistedSidebarSection == 106;
   }

   private boolean isSkinMode() {
      return persistedSidebarSection == 110;
   }

   private boolean isLanguageMode() {
      return persistedSidebarSection == 102;
   }

   private boolean isPacksMode() {
      return persistedSidebarSection == 105;
   }

   private boolean isChatMode() {
      return persistedSidebarSection == 103;
   }

   public void initGui() {
      this.studio.loadFavorites(this.mc);
      this.buttonList.clear();
      this.sidebar.rebuild(persistedSidebarSection);
      this.videoTabs = new TabItem[]{new TabItem("general", OptionsGridCatalog.tabDisplayName(0), "Gen", LucideIcon.SLIDERS_HORIZONTAL), new TabItem("quality", OptionsGridCatalog.tabDisplayName(1), "Qual", LucideIcon.SPARKLES), new TabItem("details", OptionsGridCatalog.tabDisplayName(2), "Det", LucideIcon.LIST), new TabItem("performance", OptionsGridCatalog.tabDisplayName(3), "Perf", LucideIcon.ZAP), new TabItem("animations", OptionsGridCatalog.tabDisplayName(4), "Anim", LucideIcon.WIND), new TabItem("other", OptionsGridCatalog.tabDisplayName(5), "Other", LucideIcon.SETTINGS), new TabItem("shaders", OptionsGridCatalog.tabDisplayName(6), "Shad", LucideIcon.EYE)};
      this.videoUnderlineTabs = new UnderlineTabs(this.videoTabs);
      this.clientTabs = new TabItem[]{new TabItem("theme", ClientSettingsCatalog.tabDisplayName(0), "Theme", LucideIcon.PALETTE), new TabItem("interface", ClientSettingsCatalog.tabDisplayName(1), "UI", LucideIcon.LAYOUT_GRID), new TabItem("behavior", ClientSettingsCatalog.tabDisplayName(2), "Behavior", LucideIcon.SLIDERS_HORIZONTAL)};
      this.clientUnderlineTabs = new UnderlineTabs(this.clientTabs);
      this.rebuildControlsTabs();
      this.soundsTabs = new TabItem[]{new TabItem("mixer", SoundsViewHelper.tabDisplayName(0), "Mixer", LucideIcon.SLIDERS_HORIZONTAL), new TabItem("profiles", SoundsViewHelper.tabDisplayName(1), "Profiles", LucideIcon.SPARKLES)};
      this.soundsUnderlineTabs = new UnderlineTabs(this.soundsTabs);
      this.skinTabs = new TabItem[]{new TabItem("layers", SkinViewHelper.tabDisplayName(0), "Layers", LucideIcon.SHIRT), new TabItem("capes", SkinViewHelper.tabDisplayName(1), "Capes", LucideIcon.SPARKLES), new TabItem("preview", SkinViewHelper.tabDisplayName(2), "Model", LucideIcon.USER)};
      this.skinUnderlineTabs = new UnderlineTabs(this.skinTabs);
      this.languageTabs = new TabItem[]{new TabItem("all_lang", LanguageViewHelper.tabDisplayName(0), "All", LucideIcon.GLOBE), new TabItem("pop_lang", LanguageViewHelper.tabDisplayName(1), "Popular", LucideIcon.STAR)};
      this.languageUnderlineTabs = new UnderlineTabs(this.languageTabs);
      this.packsTabs = new TabItem[]{new TabItem("all_packs", ResourcePacksViewHelper.tabDisplayName(0), "All", LucideIcon.BOXES), new TabItem("act_packs", ResourcePacksViewHelper.tabDisplayName(1), "Active", LucideIcon.CIRCLE_CHECK), new TabItem("avl_packs", ResourcePacksViewHelper.tabDisplayName(2), "Avail", LucideIcon.PLUS)};
      this.packsUnderlineTabs = new UnderlineTabs(this.packsTabs);
      this.chatTabs = new TabItem[]{new TabItem("chat_app", ChatViewHelper.tabDisplayName(0), "Look", LucideIcon.USERS_GROUP), new TabItem("chat_lnk", ChatViewHelper.tabDisplayName(1), "Tools", LucideIcon.LINK)};
      this.chatUnderlineTabs = new UnderlineTabs(this.chatTabs);
      this.packsHelper.ensureSynced(this.mc);
      if(this.skinPreviewUser.isEmpty() && this.mc != null) {
         if(this.mc.getSession() != null && this.mc.getSession().getUsername() != null) {
            this.skinPreviewUser = this.mc.getSession().getUsername();
         }

         if(this.mc.thePlayer != null && "slim".equalsIgnoreCase(this.mc.thePlayer.getSkinType())) {
            this.skinSlimArms = true;
         }
      }

      this.recomputeLayout(true);
      this.syncShadersList();
      Keyboard.enableRepeatEvents(true);
   }

   private void rebuildControlsTabs() {
      int conflicts = ControlsViewHelper.countConflicts(this.game_settings_1);
      this.controlsTabs = new TabItem[]{new TabItem("all", ControlsViewHelper.tabDisplayName(0, conflicts), "All", LucideIcon.KEYBOARD), new TabItem("move", ControlsViewHelper.tabDisplayName(1, conflicts), "Move", LucideIcon.ZAP), new TabItem("misc", ControlsViewHelper.tabDisplayName(2, conflicts), "Misc", LucideIcon.LIST), new TabItem("conflicts", ControlsViewHelper.tabDisplayName(3, conflicts), "Warn", LucideIcon.ALERT_TRIANGLE)};
      this.controlsUnderlineTabs = new UnderlineTabs(this.controlsTabs);
   }

   public void onGuiClosed() {
      studio.close();
      Keyboard.enableRepeatEvents(false);
      if(this.packsHelper.hasPendingChanges()) {
         this.packsHelper.applyAndReload(this.mc);
      }

      this.game_settings_1.saveOptions();
      if(Augustus.getInstance() != null && Augustus.getInstance().getConfigManager() != null) {
         Augustus.getInstance().getConfigManager().saveAllAsync();
      }

   }

   private void syncShadersList() {
      if(Shaders.shadersConfig == null) {
         Shaders.loadConfig();
      }

      this.shaderPackNames = Shaders.listOfShaders();
      this.shaderSelectedIndex = 0;

      for(int i = 0; i < this.shaderPackNames.size(); ++i) {
         if(String.valueOf(this.shaderPackNames.get(i)).equals(Shaders.currentShaderName)) {
            this.shaderSelectedIndex = i;
            break;
         }
      }

   }

   private void recomputeLayout(boolean snapSidebar) {
      float u = Math.min((float)this.width / 1024.0F, (float)this.height / 576.0F);
      u = Math.max(0.72F, Math.min(1.25F, u));
      this.unit = u;
      this.cardX = 0;
      this.cardY = 0;
      this.cardW = this.width;
      this.cardH = this.height;
      this.sidebarTargetW = 0;
      this.sidebarAnimW = 0.0F;
      this.mainX = 0;
      this.mainW = this.width;
      this.showBentoRow = false;
      this.skinStageW = 0;
      this.sidebarToggleSize = 0;
      this.pad = Math.round(20.0F * u);
      int topPad = Math.round(13.0F * u);
      this.titleY = topPad;
      this.mainTabX = this.pad;
      this.mainTabY = this.titleY + Math.max(24, Math.round(32.0F * u));
      this.mainTabH = Math.max(22, Math.round(29.0F * u));
      this.mainTabRight = this.width - this.pad;
      this.subTabX = this.pad;
      this.subTabY = this.mainTabY + this.mainTabH + Math.round(6.0F * u);
      this.subTabH = Math.round(24.0F * u);
      this.contentTop = this.subTabY + this.subTabH + Math.round(10.0F * u);
      int bottomReserve = Math.round((this.isPacksMode() ? 47.0F : 24.0F) * u);
      this.gridX = this.pad;
      int gap = Math.round(25.0F * u);
      this.gridW = this.width - 2 * this.pad - gap - Math.min(398, Math.max(190, Math.round(this.width * 0.35F)));
      this.detailX = this.gridX + this.gridW + gap;
      this.detailW = this.width - this.pad - this.detailX;
      if (compact()) {
         this.gridW = this.width - this.pad * 2;
         this.detailX = this.pad;
         this.detailW = this.compactDetail ? this.gridW : 0;
      }

      this.gridTop = this.contentTop;
      this.gridBottom = this.height - this.pad - bottomReserve;
      this.detailTop = this.contentTop;
      this.detailBottom = this.gridBottom;
      this.hintY = this.height - Math.round(18.0F * u);
      if (isSkinMode() && !hasQuery() && detailW > 0) {
         this.skinStageX = detailX;
         this.skinStageY = detailTop;
         this.skinStageW = detailW;
         this.skinStageH = detailBottom - detailTop;
      }
      this.subTabW = this.gridW;
      this.tabsY = this.subTabY;
      this.tabsH = this.subTabH;
      int ctrlH = Math.round(24.0F * u);
      this.searchH = ctrlH;
      this.searchW = Math.min(238, Math.max(120, this.width / 4));
      this.searchX = this.width - this.pad - this.searchW;
      this.searchY = this.titleY;
      this.doneBtnW = 0;
      this.doneBtnH = 0;
      this.doneBtnX = -9999;
      this.doneBtnY = -9999;
      this.moreBtnSize = 0;
      this.moreBtnX = -9999;
      this.moreBtnY = -9999;
      this.mainCardX = this.detailX;
      this.mainCardY = this.detailTop;
      this.mainCardW = this.detailW;
      this.mainCardH = Math.max(70, this.detailBottom - this.detailTop);
      this.buildMainTabs();
   }

   private String tabLabel(int actionId) {
      return ui("tab." + actionId);
   }

   private InterFontUtil tabFont() {
      if(this.tabFontCache == null) {
         InterFontUtil base = FontManager.interSemiBold != null?FontManager.interSemiBold:FontManager.uiSmall();
         this.tabFontCache = base != null?base.deriveSize(9.0F):FontManager.uiSmall();
      }

      return this.tabFontCache;
   }

   private void buildMainTabs() {
      this.mainTabRects.clear();
      float gap = compact() ? 3 : 6;
      float w = (mainTabRight - mainTabX - gap * (CATEGORY_ACTIONS.length - 1)) / CATEGORY_ACTIONS.length;
      for(int i = 0; i < CATEGORY_ACTIONS.length; ++i) {
         this.mainTabRects.add(new float[]{mainTabX + i * (w + gap), w});
      }

   }

   private void renderParentBackdrop(float partialTicks) {
      if(this.mc.theWorld == null && this.parentScreen instanceof HomeMainMenuScreen && !this.drawingParent) {
         label27: {
            this.drawingParent = true;

            try {
               if(this.parentScreen.width != this.width || this.parentScreen.height != this.height) {
                  this.parentScreen.setWorldAndResolution(this.mc, this.width, this.height);
               }

               UiAnimation.beginFrame();
               this.parentScreen.drawBackground(0);
            } catch (Throwable var6) {
               break label27;
            } finally {
               this.drawingParent = false;
            }

            return;
         }
      }

      this.drawDefaultBackground();
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.renderParentBackdrop(partialTicks);
      if (!lastSearch.equals(searchQuery) || currentSection != persistedSidebarSection * 10 + activeSubTab()) {
         currentSection = persistedSidebarSection * 10 + activeSubTab();
         lastSearch = searchQuery;
         inspected = null;
         detailTitle = null;
         detailLines = null;
         scrollTarget = gridScrollY = 0;
         compactDetail = false;
         dragPack = null;
         draggingPack = false;
      }
      this.recomputeLayout(false);
      this.advanceEnvelope();
      if(this.closing && this.reveal <= 0.002F) {
         this.completeClose();
      } else {
         this.advanceListReveal();
         this.advanceDetailReveal();
         this.drawBackdrop();
         this.guiScalePickerReveal = UiAnimation.moveTowards(this.guiScalePickerReveal, this.guiScalePickerOpen?1.0F:0.0F, 11.0F);
         if(this.guiScalePickerOpen) {
            this.drawGuiScalePicker(mouseX, mouseY);
         } else {
            int uiMouseX = !this.hasActivePopover() && !this.guiScalePickerOpen?mouseX:-9999;
            int uiMouseY = !this.hasActivePopover() && !this.guiScalePickerOpen?mouseY:-9999;
            this.hoveredTooltipTitle = null;
            this.hoveredTooltipLines = null;
            this.hoveredSkinPart = null;
            this.drawTitle();
            this.drawMainTabs(uiMouseX, uiMouseY);
            this.drawSubTabs(uiMouseX, uiMouseY);
            this.drawTopRightControls(uiMouseX, uiMouseY);
            if (!compact() || !compactDetail) {
               this.layoutAndDrawGrid(uiMouseX, uiMouseY);
               this.drawGridScrollbar();
               if(this.isPacksMode()) this.drawPacksActionBar(uiMouseX, uiMouseY);
               this.drawPackDrag(uiMouseX, uiMouseY);
            }

            this.handleActiveSliderDrag(mouseX);
            this.rememberDetail();
            this.studio.beginFrame();
            if (skinStageW > 0) {
               handleActiveSkinDrag(mouseX, mouseY);
               drawSkinPreviewStage(uiMouseX, uiMouseY);
            } else if (detailW > 0) {
               studio.draw(this, persistedSidebarSection, activeSubTab(), hasQuery(), inspected, detailTitle, detailLines,
                     detailX, detailTop, detailW, detailBottom - detailTop, uiMouseX, uiMouseY);
            }
            if (Minecraft.getSystemTime() < profileErrorUntil) {
               WebOptionWidgets.drawFittedCentered(ui("perf.error"), pad, hintY - 9, width - 2 * pad, 18, 0xFFFFB59F, true);
            } else {
               this.drawHints();
            }
            if(this.guiScalePickerOpen) {
               this.drawGuiScalePicker(mouseX, mouseY);
            } else if(this.hasActivePopover()) {
               this.drawActivePopover(mouseX, mouseY);
            }

         }
      }
   }

   private void drawBackdrop() {
      float r = this.reveal;
      if(r > 0.01F) {
         float w = (float)this.width;
         float h = (float)this.height;
         GlassBackdrop.beginGlassFrame();
         float base = UiTheme.blurRadius();
         float radius = base > 0.05F?Math.max(26.0F, Math.min(48.0F, base * 2.4F)):34.0F;
         BlurComponent.drawLiquidGlass(0.0F, 0.0F, w, h, 0.0F, 0.0F, 0.0F, 0.0F, radius, 0.0F, 0, 0.0F, 0.0F, 0, 0.0F, 0.0F, 1.16F, r);
         GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, 0.0F, 0.0F, w * 0.36F, h * 0.38F, 1.7F, 1.7F, UiTheme.withAlpha(-16513524, Math.round(166.0F * r)));
         this.drawGradientRect(0, 0, this.width, this.height, this.fadeTo(UiTheme.menuScrimTopArgb(), 92), this.fadeTo(UiTheme.menuScrimBottomArgb(), 158));
         int accent = UiTheme.accentColor();
         GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, w * 0.1F, h * 0.06F, w * 0.55F, h * 0.5F, 2.0F, 2.4F, this.fadeTo(accent, 62));
         GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, w * 0.94F, h * 0.3F, w * 0.42F, h * 0.42F, 2.0F, 2.0F, this.fadeTo(-2537745, 30));
         GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, w * 0.14F, h * 0.96F, w * 0.46F, h * 0.34F, 2.0F, 2.0F, this.fadeTo(-14494738, 18));
      }
   }

   private int fadeTo(int argb, int alpha0to255) {
      return UiTheme.withAlpha(argb, Math.round((float)alpha0to255 * this.reveal));
   }

   private void advanceEnvelope() {
      if(this.closing) {
         this.reveal = UiAnimation.moveTowards(this.reveal, 0.0F, 8.0F);
      } else {
         this.reveal = UiAnimation.moveTowards(this.reveal, 1.0F, 6.0F);
      }

   }

   private void beginClose() {
      this.closing = true;
   }

   private void completeClose() {
      this.closing = false;
      this.reveal = 0.0F;
      if(this.packsHelper.hasPendingChanges()) {
         this.packsHelper.applyAndReload(this.mc);
      }

      this.game_settings_1.saveOptions();
      this.mc.displayGuiScreen(this.parentScreen);
   }

   private int activeSubTab() {
      return this.isClientSettingsMode()?persistedClientTab:(this.isControlsMode()?persistedControlsTab:(this.isSoundsMode()?persistedSoundsTab:(this.isSkinMode()?persistedSkinTab:(this.isLanguageMode()?persistedLanguageTab:(this.isPacksMode()?persistedPacksTab:(this.isChatMode()?persistedChatTab:persistedVideoTab))))));
   }

   private void advanceListReveal() {
      int key = persistedSidebarSection * 100 + this.activeSubTab() + (this.searchQuery.isEmpty()?0:7);
      if(key != this.listRevealKey) {
         this.listRevealKey = key;
         this.listReveal = 0.0F;
      }

      this.listReveal = UiAnimation.moveTowards(this.listReveal, 1.0F, 7.0F);
   }

   private void advanceDetailReveal() {
      label0: {
         String key = this.detailTitle;
         if(key == null) {
            if(this.detailRevealKey == null) {
               break label0;
            }
         } else if(key.equals(this.detailRevealKey)) {
            break label0;
         }

         this.detailRevealKey = key;
         this.detailReveal = 0.0F;
      }

      this.detailReveal = UiAnimation.moveTowards(this.detailReveal, 1.0F, 10.0F);
   }

   private void drawTitle() {
      InterFontUtil title = FontManager.uiTitle();
      String text = I18n.format("options.title", new Object[0]);
      int col = UiTheme.scaleAlpha(-460036, this.reveal);
      float off = (1.0F - this.reveal) * 16.0F;
      float x = (float)this.pad - off + 27;
      float y = (float)this.titleY + off + (this.searchH - 15) / 2F;
      LucideIcon.ARROW_LEFT.drawCentered(this.pad + 9, this.titleY + this.searchH * 0.5F, 14, col);
      if(title != null) {
         title.drawStringWithShadow(text, (double)x, (double)y, col);
      } else {
         this.fontRendererObj.drawStringWithShadow(text, x, y, col);
      }

   }

   private void drawMainTabs(int mouseX, int mouseY) {
      InterFontUtil font = this.tabFont();
      float off = (1.0F - this.reveal) * 18.0F;
      float u = this.unit;
      float h = (float)this.mainTabH;
      int showLabel = persistedSidebarSection;
      for (int i = 0; i < mainTabRects.size(); i++) {
         float[] rect = (float[])mainTabRects.get(i);
         if (RenderUtil.isHovered(rect[0], mainTabY, rect[1], h, mouseX, mouseY)) showLabel = CATEGORY_ACTIONS[i];
      }

      for(int i = 0; i < this.mainTabRects.size() && i < CATEGORY_ACTIONS.length; ++i) {
         float[] r = (float[])this.mainTabRects.get(i);
         float x = r[0] - off;
         float w = r[1];
         float y = (float)this.mainTabY + off;
         boolean active = CATEGORY_ACTIONS[i] == persistedSidebarSection;
         boolean hov = RenderUtil.isHovered(x, y, w, h, mouseX, mouseY);
         float hovT = this.smoothHover("mtab_" + i, hov);
         float aT = UiAnimation.clamp01(this.smoothHover("mtabA_" + i, active));
         int tabTint = UiTheme.lerpArgb(-1, -6656064, 0.32F);
         int baseFill = UiTheme.withAlpha(tabTint, Math.round(34.0F + 26.0F * hovT));
         int activeFill = UiTheme.withAlpha(-1, 248);
         int fill = UiTheme.lerpArgb(baseFill, activeFill, aT);
         int baseBorder = UiTheme.withAlpha(UiTheme.lerpArgb(tabTint, -1, 0.55F), Math.round(70.0F + 50.0F * hovT));
         int border = UiTheme.lerpArgb(baseBorder, 0, aT);
         float tabRadius = Math.max(4.0F, Math.round(7.0F * u));
         GlassRenderer.drawRoundedBox(x, y, w, h, tabRadius, UiTheme.scaleAlpha(fill, reveal), UiTheme.scaleAlpha(border, reveal), 0.8F);
         String label = this.tabLabel(CATEGORY_ACTIONS[i]);
         int inCol = UiTheme.lerpArgb(-1513232, -1, hovT);
         int col = UiTheme.scaleAlpha(UiTheme.lerpArgb(inCol, -15396066, aT), this.reveal);
         float textW = font.getStringWidth(label);
         boolean showText = w >= textW + 24;
         float iconX = x + w * 0.5F - (showText ? (textW + 5) * 0.5F : 0);
         CATEGORY_ICONS[i].drawCentered(iconX, y + h * 0.5F, 12, col);
         if (showText) font.drawCenteredStringInBox(label, x + 16, y, w - 16, h, col);
         if (!showText && CATEGORY_ACTIONS[i] == showLabel) {
            WebOptionWidgets.drawFittedLeft(label, pad + 98, titleY, searchX - pad - 103, searchH, -1, true);
         }
      }

   }

   private TabItem[] subTabItems() {
      return this.isClientSettingsMode()?this.clientTabs:(this.isControlsMode()?this.controlsTabs:(this.isSoundsMode()?this.soundsTabs:(this.isSkinMode()?this.skinTabs:(this.isLanguageMode()?this.languageTabs:(this.isPacksMode()?this.packsTabs:(this.isChatMode()?this.chatTabs:this.videoTabs))))));
   }

   private void drawSubTabs(int mouseX, int mouseY) {
      this.subTabRects.clear();
      TabItem[] items = this.subTabItems();
      if(items != null && items.length != 0) {
         InterFontUtil font = FontManager.uiSmall();
         float off = (1.0F - this.reveal) * 18.0F;
         float gap = 3;
         float h = (float)this.subTabH;
         float y = (float)this.subTabY + off;
         float x = (float)this.subTabX - off;
         int active = this.activeSubTab();
         int safeActive = Math.max(0, Math.min(items.length - 1, active));
         int accent = UiTheme.accentColor();
         int activeText = UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.12F);

         for(int i = 0; i < items.length; ++i) {
            String label = persistedSidebarSection == 101 ? ui("video." + i) : OptionsStudio.localized(items[i].label);
            float w = Math.min(120, (width - pad * 2 - gap * (items.length - 1)) / items.length);
            if (font.getStringWidth(label) > w - 4) label = OptionsStudio.localized(items[i].shortLabel);
            this.subTabRects.add(new float[]{x, w});
            boolean hov = RenderUtil.isHovered(x, y, w, h, mouseX, mouseY);
            float hovT = this.smoothHover("stab_" + i, hov);
            float aT = UiAnimation.clamp01(this.smoothHover("stabA_" + i, i == safeActive));
            // Active sub-tab: red text with a red underline indicator, no filled pill.
            if (i != safeActive && hovT > 0.02F) {
               GlassRenderer.drawRoundedRect(x + 6.0F, y + 3.0F, w - 12.0F, h - 6.0F, 0.0F,
                  UiTheme.withAlpha(0xFFFFFFFF, Math.round(10.0F * hovT * this.reveal)));
            }
            if (aT > 0.02F) {
               GlassRenderer.drawRoundedRect(x + 2.0F, y + h - 2.0F, w - 4.0F, 2.0F, 1.0F,
                  UiTheme.scaleAlpha(accent, aT * this.reveal));
            }

            int col = UiTheme.lerpArgb(UiTheme.lerpArgb(0xFFCDD0DC, 0xFFFFFFFF, hovT * 0.55F), activeText, aT);
            col = UiTheme.scaleAlpha(col, this.reveal);
            if(font != null) {
               font.drawCenteredStringInBox(FontManager.uiFit(font, label, w - 3), (double)x, (double)y, (double)w, (double)(h - 2.0F), col);
            } else {
               this.fontRendererObj.drawStringWithShadow(label, x + 6.0F, y + (h - 8.0F) * 0.5F, col);
            }

            x += w + gap;
         }

      }
   }

   private void drawTopRightControls(int mouseX, int mouseY) {
      boolean searchHov = RenderUtil.isHovered((float)this.searchX, (float)this.searchY, (float)this.searchW, (float)this.searchH, mouseX, mouseY);
      WebOptionWidgets.drawSearchField(searchX, searchY, searchW, searchH, searchQuery, ui("search"), searchFocused, smoothHover("search_field", searchHov));
   }

   private void rememberDetail() {
      if(this.hoveredTooltipLines != null && this.hoveredTooltipLines.length != 0) {
         String head = this.hoveredTooltipTitle;
         String[] lines = this.hoveredTooltipLines;
         if(head == null || head.trim().isEmpty()) {
            head = lines[0];
            if(lines.length > 1) {
               String[] rest = new String[lines.length - 1];
               System.arraycopy(lines, 1, rest, 0, rest.length);
               lines = rest;
            } else {
               lines = new String[0];
            }
         }

         this.detailTitle = head;
         this.detailLines = lines;
      }
   }

   private void drawDetailPanel() {
      if(this.detailW >= 60) {
         float u = this.unit;
         float rev = this.detailReveal;
         float off = (1.0F - rev) * 18.0F;
         float x = (float)this.detailX + (float)Math.round(22.0F * u) - off;
         float w = (float)this.detailW - (float)Math.round(38.0F * u);
         float y = (float)this.detailTop + (float)Math.round(12.0F * u);
         InterFontUtil head = FontManager.uiHeading();
         InterFontUtil body = FontManager.uiSmall();
         int accent = UiTheme.accentColor();
         float env = rev * this.reveal;
         String heading = this.detailTitle != null && !this.detailTitle.trim().isEmpty()?this.detailTitle:this.tabLabel(persistedSidebarSection);
         heading = InterFontUtil.stripFormatting(heading).toUpperCase(Locale.ROOT);
         if(head != null) {
            String fitted = head.getStringWidthFormatted(heading) > w?head.trimToWidth(heading, w):heading;
            head.drawStringWithShadow(fitted, (double)x, (double)y, UiTheme.scaleAlpha(-460036, env));
            y = y + head.getFontHeight() + (float)Math.round(8.0F * u);
         } else {
            this.fontRendererObj.drawStringWithShadow(heading, x, y, UiTheme.scaleAlpha(-460036, env));
            y = y + 12.0F;
         }

         GlassRenderer.drawSeparator(x, y, x + w, y, 1.0F, UiTheme.withAlpha(accent, Math.round(150.0F * env)));
         y = y + (float)Math.round(12.0F * u);
         String[] lines = this.detailLines;
         if(lines == null || lines.length == 0) {
            lines = new String[]{"Pasa el cursor por una opcion para ver su descripcion."};
         }

         float lineH = body != null?body.getFontHeight() + 4.0F:12.0F;

         for(int i = 0; i < lines.length; ++i) {
            String line = lines[i];
            if(line != null && !line.isEmpty()) {
               if(y > (float)this.detailBottom) {
                  break;
               }

               int col = UiTheme.scaleAlpha(i == 0?-460036:-1906448, env);
               if(body != null) {
                  body.drawStringWithShadow(line, (double)x, (double)y, col);
               } else {
                  this.fontRendererObj.drawStringWithShadow(line, x, y, col);
               }

               y += lineH;
            }
         }

      }
   }

   private void drawGuiScalePicker(int mouseX, int mouseY) {
      float u = this.unit;
      float rev = UiAnimation.clamp01(this.guiScalePickerReveal);
      float w = (float)this.width;
      float h = (float)this.height;
      int veil = UiTheme.lerpArgb(-16382964, UiTheme.accentColor(), 0.2F);
      GlassRenderer.drawRoundedBox(0.0F, 0.0F, w, h, 0.0F, UiTheme.withAlpha(veil, Math.round(118.0F * rev)), 0, 0.0F);
      GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, w * 0.5F, h * 0.42F, w * 0.6F, h * 0.64F, 1.65F, 1.65F, UiTheme.withAlpha(UiTheme.accentColor(), Math.round(44.0F * rev)));
      InterFontUtil title = FontManager.interBoldTitle != null?FontManager.interBoldTitle:FontManager.uiTitle();
      InterFontUtil small = FontManager.uiSmall();
      InterFontUtil valueFont = FontManager.uiBody();
      InterFontUtil cap = FontManager.uiCaption();
      float cx = w * 0.5F;
      String[] titleLines = new String[]{"TAMAÑO DEL TEXTO DE LA", "INTERFAZ"};
      float ty = h * 0.24F;
      float lineH = title != null?title.getFontHeight() + (float)Math.round(3.0F * u):16.0F;

      for(String line : titleLines) {
         float lw = title != null?title.getStringWidthFormatted(line):(float)this.fontRendererObj.getStringWidth(line);
         if(title != null) {
            title.drawStringWithShadow(line, (double)(cx - lw * 0.5F), (double)ty, UiTheme.scaleAlpha(-1, rev));
         } else {
            this.fontRendererObj.drawStringWithShadow(line, cx - lw * 0.5F, ty, -1);
         }

         ty += lineH;
      }

      float sepW = Math.min(w * 0.54F, 540.0F * u);
      GlassRenderer.drawSeparator(cx - sepW * 0.5F, ty + (float)Math.round(8.0F * u), cx + sepW * 0.5F, ty + (float)Math.round(8.0F * u), 1.0F, UiTheme.withAlpha(-1, Math.round(70.0F * rev)));
      String[] choices = VideoOptionAdapter.getChoices(Options.GUI_SCALE);
      int count = Math.max(1, choices.length);
      int cur = Math.max(0, Math.min(count - 1, this.game_settings_1.guiScale));
      String value = cur < choices.length?choices[cur]:"";
      if(cur == 0 && !value.isEmpty()) {
         value = value + " (por defecto)";
      }

      float rowY = ty + (float)Math.round(52.0F * u);
      float chevSize = (float)Math.round(30.0F * u);
      float valueW = Math.min(w * 0.32F, 340.0F * u);
      float gap = (float)Math.round(22.0F * u);
      this.gsChevSize = chevSize;
      this.gsChevY = rowY;
      this.gsChevLx = cx - valueW * 0.5F - gap - chevSize;
      this.gsChevRx = cx + valueW * 0.5F + gap;
      boolean lHov = RenderUtil.isHovered(this.gsChevLx, this.gsChevY, chevSize, chevSize, mouseX, mouseY);
      boolean rHov = RenderUtil.isHovered(this.gsChevRx, this.gsChevY, chevSize, chevSize, mouseX, mouseY);
      this.drawPickerChevron(this.gsChevLx, chevSize, true, lHov, rev);
      this.drawPickerChevron(this.gsChevRx, chevSize, false, rHov, rev);
      if(valueFont != null) {
         valueFont.drawCenteredStringInBox(value, (double)(cx - valueW * 0.5F), (double)rowY, (double)valueW, (double)chevSize, UiTheme.scaleAlpha(-1, rev));
      }

      float dotY = rowY + chevSize + (float)Math.round(20.0F * u);
      float dotGap = (float)Math.round(13.0F * u);
      float dotR = Math.max(2.0F, (float)Math.round(3.0F * u));
      float dotsLeft = cx - (float)(count - 1) * dotGap * 0.5F;

      for(int i = 0; i < count; ++i) {
         int col = i == cur?UiTheme.withAlpha(-1, Math.round(240.0F * rev)):UiTheme.withAlpha(-1, Math.round(60.0F * rev));
         GlassRenderer.drawCircle(dotsLeft + (float)i * dotGap, dotY, dotR, col);
      }

      float by = h - (float)this.pad - (float)Math.round(18.0F * u);
      float infoR = (float)Math.round(9.0F * u);
      GlassRenderer.drawCircle((float)this.pad + infoR, by, infoR, UiTheme.withAlpha(-15069148, Math.round(100.0F * rev)), UiTheme.withAlpha(-1, Math.round(110.0F * rev)), 1.0F);
      if(cap != null) {
         cap.drawCenteredStringInBox("i", (double)((float)this.pad), (double)(by - infoR), (double)(infoR * 2.0F), (double)(infoR * 2.0F), UiTheme.scaleAlpha(-1, rev));
      }

      if(small != null) {
         float hintX = (float)this.pad + infoR * 2.0F + (float)Math.round(10.0F * u);
         String hint = this.guiScaleHint();
         String fit = FontManager.uiFit(small, hint, w * 0.5F);
         small.drawVerticallyCenteredString(fit, (double)hintX, (double)(by - (float)Math.round(9.0F * u)), (double)Math.round(18.0F * u), UiTheme.scaleAlpha(-1, rev));
      }

      String doneLabel = "CONTINUAR";
      String backLabel = "VOLVER";
      float rightEdge = w - (float)this.pad;
      float doneW = this.pickerActionWidth(doneLabel);
      float backW = this.pickerActionWidth(backLabel);
      float actionGap = (float)Math.round(26.0F * u);
      this.gsDoneW = doneW;
      this.gsDoneH = (float)Math.round(20.0F * u);
      this.gsBackW = backW;
      this.gsBackH = this.gsDoneH;
      this.gsBackX = rightEdge - backW;
      this.gsBackY = by - this.gsBackH * 0.5F;
      this.gsDoneX = this.gsBackX - actionGap - doneW;
      this.gsDoneY = this.gsBackY;
      boolean doneHov = RenderUtil.isHovered(this.gsDoneX, this.gsDoneY, this.gsDoneW, this.gsDoneH, mouseX, mouseY);
      boolean backHov = RenderUtil.isHovered(this.gsBackX, this.gsBackY, this.gsBackW, this.gsBackH, mouseX, mouseY);
      this.drawPickerAction(this.gsDoneX, by, doneLabel, LucideIcon.CHECK, doneHov, rev);
      this.drawPickerAction(this.gsBackX, by, backLabel, LucideIcon.CHEVRON_LEFT, backHov, rev);
   }

   private void drawPickerChevron(float x, float size, boolean left, boolean hovered, float rev) {
      GlassRenderer.drawCircle(x + size * 0.5F, this.gsChevY + size * 0.5F, size * 0.5F, UiTheme.withAlpha(-15069148, Math.round((hovered?150.0F:95.0F) * rev)), UiTheme.withAlpha(-1, Math.round((hovered?190.0F:95.0F) * rev)), 1.0F);
      LucideIcon icon = left?LucideIcon.CHEVRON_LEFT:LucideIcon.CHEVRON_RIGHT;
      if(icon.isAvailable()) {
         float is = (float)Math.round(11.0F * this.unit);
         icon.draw(x + (size - is) * 0.5F, this.gsChevY + (size - is) * 0.5F, is, UiTheme.scaleAlpha(-1, rev), false);
      }

   }

   private float pickerActionWidth(String label) {
      InterFontUtil cap = FontManager.uiCaption();
      float labelW = cap != null?cap.getStringWidthSpaced(label, 0.6F):(float)this.fontRendererObj.getStringWidth(label);
      return (float)(Math.round(16.0F * this.unit) + Math.round(7.0F * this.unit)) + labelW;
   }

   private void drawPickerAction(float x, float cy, String label, LucideIcon icon, boolean hovered, float rev) {
      float u = this.unit;
      float circle = (float)Math.round(16.0F * u);
      float gap = (float)Math.round(7.0F * u);
      GlassRenderer.drawCircle(x + circle * 0.5F, cy, circle * 0.5F, UiTheme.withAlpha(-15069148, Math.round((hovered?150.0F:95.0F) * rev)), UiTheme.withAlpha(-1, Math.round((hovered?190.0F:95.0F) * rev)), 1.0F);
      if(icon != null && icon.isAvailable()) {
         float is = (float)Math.round(9.0F * u);
         icon.draw(x + circle * 0.5F - is * 0.5F, cy - is * 0.5F, is, UiTheme.scaleAlpha(-1, rev), false);
      }

      InterFontUtil cap = FontManager.uiCaption();
      if(cap != null) {
         cap.drawStringSpaced(label, x + circle + gap, cy - cap.getFontHeight() * 0.5F, 0.6F, UiTheme.scaleAlpha(-1, rev));
      } else {
         this.fontRendererObj.drawStringWithShadow(label, x + circle + gap, cy - 4.0F, -1);
      }

   }

   private String guiScaleHint() {
      int idx = Math.max(0, Math.min(3, this.game_settings_1.guiScale));
      switch(idx) {
      case 0:
         return "El tamaño se adapta automáticamente a la resolución de tu pantalla.";
      case 1:
         return "El texto y los iconos tienen un tamaño proporcionado.";
      case 2:
         return "El texto y los iconos se ven un poco más grandes.";
      default:
         return "El texto y los iconos se ven mucho más grandes.";
      }
   }

   private void applyGuiScaleChoice(int idx, boolean announce) {
      int count = Math.max(1, VideoOptionAdapter.getChoices(Options.GUI_SCALE).length);
      idx = (idx % count + count) % count;
      if(idx != this.game_settings_1.guiScale) {
         VideoOptionAdapter.selectChoiceIndex(this.game_settings_1, Options.GUI_SCALE, idx);
         this.game_settings_1.saveOptions();
         this.applyGuiScaleReload();
         if(announce) {
            this.playClickSound();
         }

      }
   }

   private void closeGuiScalePicker(boolean revert) {
      this.guiScalePickerOpen = false;
      if(revert) {
         this.applyGuiScaleChoice(this.guiScalePickerStartIndex, false);
      }

   }

   private void handleGuiScalePickerClick(int mouseX, int mouseY) {
      int cur = Math.max(0, Math.min(3, this.game_settings_1.guiScale));
      if(RenderUtil.isHovered(this.gsChevLx, this.gsChevY, this.gsChevSize, this.gsChevSize, mouseX, mouseY)) {
         this.applyGuiScaleChoice(cur - 1, true);
      } else if(RenderUtil.isHovered(this.gsChevRx, this.gsChevY, this.gsChevSize, this.gsChevSize, mouseX, mouseY)) {
         this.applyGuiScaleChoice(cur + 1, true);
      } else if(RenderUtil.isHovered(this.gsDoneX, this.gsDoneY, this.gsDoneW, this.gsDoneH, mouseX, mouseY)) {
         this.playClickSound();
         this.closeGuiScalePicker(false);
      } else {
         if(RenderUtil.isHovered(this.gsBackX, this.gsBackY, this.gsBackW, this.gsBackH, mouseX, mouseY)) {
            this.playClickSound();
            this.closeGuiScalePicker(true);
         }

      }
   }

   private void drawHints() {
      InterFontUtil cap = FontManager.uiCaption();
      float cy = (float)this.hintY;
      float right = (float)this.width - (float)this.pad;
      float x = this.drawHint(right, cy, "ESC", ui("back"), cap);
      if (compact()) {
         WebOptionWidgets.drawButton(variantButtonX(), cy - 9, 105, 18, ui(compactDetail ? "list" : "preview"),
               LucideIcon.EYE, false, 0, true, -1, -1);
      } else {
         x = this.drawHint(x - 14, cy, "CTRL F", ui("find"), cap);
         this.drawHint(x - 14, cy, "RMB", ui("reset"), cap);
      }
      String counter = this.pageCounterText();
      if(cap != null) {
         cap.drawStringSpaced(counter, (float)this.pad, cy - cap.getFontHeight() * 0.5F, 1.4F, UiTheme.scaleAlpha(-7035976, this.reveal));
      } else {
         this.fontRendererObj.drawStringWithShadow(counter, (float)this.pad, cy - 4.0F, UiTheme.scaleAlpha(-7035976, this.reveal));
      }

   }

   private int variantButtonX() { return this.width / 2 - 52; }

   private String pageCounterText() {
      TabItem[] items = this.subTabItems();
      int total = items != null && items.length > 0?items.length:1;
      int cur = Math.max(1, Math.min(total, this.activeSubTab() + 1));
      return cur + " / " + total;
   }

   private float drawHint(float right, float cy, String key, String label, InterFontUtil cap) {
      float labelW = cap != null?cap.getStringWidthSpaced(label, 0.6F):(float)this.fontRendererObj.getStringWidth(label);
      float keyW = (cap != null?cap.getStringWidth(key):(float)this.fontRendererObj.getStringWidth(key)) + 12.0F;
      float keyH = (float)Math.round(16.0F * this.unit);
      float labelX = right - labelW;
      float keyX = labelX - 8.0F - keyW;
      GlassRenderer.drawRoundedBox(keyX, cy - keyH * 0.5F, keyW, keyH, 0.0F, UiTheme.withAlpha(-1, 28), UiTheme.withAlpha(-1, 51), 1.0F);
      if(cap != null) {
         cap.drawCenteredStringInBox(key, (double)keyX, (double)(cy - keyH * 0.5F), (double)keyW, (double)keyH, -460036);
         cap.drawStringSpaced(label, labelX, cy - cap.getFontHeight() * 0.5F, 0.6F, -1906448);
      } else {
         this.fontRendererObj.drawStringWithShadow(key, keyX + 5.0F, cy - 4.0F, -460036);
         this.fontRendererObj.drawStringWithShadow(label, labelX, cy - 4.0F, -1906448);
      }

      return keyX;
   }

   private void drawSectionHeader(GuiOptions.GridEntry e, boolean hovered) {
      InterFontUtil font = FontManager.uiHeading();
      float t = this.smoothHover(e.id, hovered);
      int col = UiTheme.lerpArgb(-1578254, -1, 0.4F + 0.6F * t);
      col = UiTheme.scaleAlpha(col, this.reveal * UiAnimation.clamp01(this.listReveal));
      String title = OptionsStudio.localized(InterFontUtil.stripFormatting(e.title));
      float x = e.x + 2.0F;
      float cy = e.y + e.h * 0.5F;
      if(font != null) {
         String fitted = FontManager.uiFit(font, title, e.w - 24);
         font.drawStringWithShadow(fitted, (double)x, (double)(cy - font.getFontHeight() * 0.5F), col);
      } else {
         this.fontRendererObj.drawStringWithShadow(title, x, cy - 4.0F, col);
      }

   }

   private void drawTopBreadcrumbHeader(int mouseX, int mouseY) {
      boolean toggleHov = RenderUtil.isHovered((float)this.sidebarToggleX, (float)this.sidebarToggleY, (float)this.sidebarToggleSize, (float)this.sidebarToggleSize, mouseX, mouseY);
      float togH = this.smoothHover("sidebar_toggle", toggleHov);
      WebOptionWidgets.drawButton((float)this.sidebarToggleX, (float)this.sidebarToggleY, (float)this.sidebarToggleSize, (float)this.sidebarToggleSize, "", LucideIcon.COMPACT_LIST, false, togH, true, mouseX, mouseY);
      float crumbX = (float)(this.sidebarToggleX + this.sidebarToggleSize + 8);
      float crumbMaxX = (float)(this.searchX - 8);
      float crumbY = (float)this.topBarY;
      float crumbH = (float)this.topBarH;
      InterFontUtil small = FontManager.uiSmall();
      FontRenderer legacy = this.fontRendererObj;
      LucideIcon rootIcon = LucideIcon.DEVICE_DESKTOP;
      String sectionLabel = clean(I18n.format("options.video", new Object[0]), "Video Settings");
      String leafLabel = OptionsGridCatalog.tabDisplayName(persistedVideoTab);
      if(this.isClientSettingsMode()) {
         rootIcon = LucideIcon.PALETTE;
         sectionLabel = "Client Settings";
         leafLabel = ClientSettingsCatalog.tabDisplayName(persistedClientTab);
      } else if(this.isControlsMode()) {
         rootIcon = LucideIcon.KEYBOARD;
         sectionLabel = clean(I18n.format("options.controls", new Object[0]), "Controls");
         leafLabel = ControlsViewHelper.tabDisplayName(persistedControlsTab, ControlsViewHelper.countConflicts(this.game_settings_1));
      } else if(this.isSoundsMode()) {
         rootIcon = LucideIcon.BROADCAST;
         sectionLabel = clean(I18n.format("options.sounds", new Object[0]), "Music & Sounds");
         leafLabel = SoundsViewHelper.tabDisplayName(persistedSoundsTab);
      } else if(this.isSkinMode()) {
         rootIcon = LucideIcon.SHIRT;
         sectionLabel = clean(I18n.format("options.skinCustomisation", new Object[0]), "Skin Customization");
         leafLabel = SkinViewHelper.tabDisplayName(persistedSkinTab);
      } else if(this.isLanguageMode()) {
         rootIcon = LucideIcon.GLOBE;
         sectionLabel = clean(I18n.format("options.language", new Object[0]), "Language");
         leafLabel = LanguageViewHelper.tabDisplayName(persistedLanguageTab);
      } else if(this.isPacksMode()) {
         rootIcon = LucideIcon.BOXES;
         sectionLabel = clean(I18n.format("options.resourcepack", new Object[0]), "Resource Packs");
         leafLabel = ResourcePacksViewHelper.tabDisplayName(persistedPacksTab);
      } else if(this.isChatMode()) {
         rootIcon = LucideIcon.USERS_GROUP;
         sectionLabel = clean(I18n.format("options.chat.title", new Object[0]), "Chat Settings");
         leafLabel = ChatViewHelper.tabDisplayName(persistedChatTab);
      }

      if(rootIcon.isAvailable() && crumbMaxX - crumbX > 90.0F) {
         rootIcon.draw(crumbX, crumbY + (crumbH - 10.0F) * 0.5F, 10.0F, UiTheme.accentSoftGlow(), false);
         crumbX += 14.0F;
      }

      String rootLabel = clean(I18n.format("options.title", new Object[0]), "Options");
      String[] crumbs = !this.searchQuery.trim().isEmpty()?new String[]{rootLabel, sectionLabel, "Search"}:new String[]{rootLabel, sectionLabel, leafLabel};

      for(int i = 0; i < crumbs.length && crumbX < crumbMaxX - 16.0F; ++i) {
         boolean last = i == crumbs.length - 1;
         String label = crumbs[i];
         float w = small != null?small.getStringWidthFormatted(label):(float)legacy.getStringWidth(label);
         if(crumbX + w > crumbMaxX) {
            label = small != null?FontManager.uiFit(small, label, crumbMaxX - crumbX):legacy.trimStringToWidth(label, Math.round(crumbMaxX - crumbX));
            w = small != null?small.getStringWidthFormatted(label):(float)legacy.getStringWidth(label);
         }

         int col = last?-460036:-7035976;
         if(small != null) {
            small.drawVerticallyCenteredString(label, (double)crumbX, (double)crumbY, (double)crumbH, col);
         } else {
            legacy.drawStringWithShadow(label, crumbX, crumbY + (crumbH - 8.0F) * 0.5F, col);
         }

         crumbX += w + 4.0F;
         if(!last && crumbX + 10.0F < crumbMaxX) {
            if(LucideIcon.CHEVRON_RIGHT.isAvailable()) {
               LucideIcon.CHEVRON_RIGHT.draw(crumbX, crumbY + (crumbH - 8.0F) * 0.5F, 8.0F, -10193781, false);
               crumbX += 11.0F;
            } else {
               crumbX += 6.0F;
            }
         }
      }

      boolean searchHov = RenderUtil.isHovered((float)this.searchX, (float)this.searchY, (float)this.searchW, (float)this.searchH, mouseX, mouseY);
      WebOptionWidgets.drawSearchField((float)this.searchX, (float)this.searchY, (float)this.searchW, (float)this.searchH, this.searchQuery, "Search...", this.searchFocused, this.smoothHover("search_field", searchHov));
      boolean moreHov = RenderUtil.isHovered((float)this.moreBtnX, (float)this.moreBtnY, (float)this.moreBtnSize, (float)this.moreBtnSize, mouseX, mouseY);
      WebOptionWidgets.drawButton((float)this.moreBtnX, (float)this.moreBtnY, (float)this.moreBtnSize, (float)this.moreBtnSize, "", LucideIcon.FILTER, this.popoverIsMoreMenu, this.smoothHover("more_btn", moreHov), true, mouseX, mouseY);
   }

   private void drawVideoBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("bento_0", h0), mouseX, mouseY, false);
      if(h0) {
         this.setVideoTooltip(Options.FOV);
      }

      this.drawSliderStepperControl(x0, y, w, h, padX, ctrlY, rowH, "bento_fov", VideoOptionAdapter.getLabel(this.game_settings_1, Options.FOV), VideoOptionAdapter.getValueText(this.game_settings_1, Options.FOV), String.valueOf(Math.round(this.game_settings_1.fovSetting)), Options.FOV.normalizeValue(this.game_settings_1.getOptionFloatValue(Options.FOV)), VideoOptionAdapter.canStepDec(this.game_settings_1, Options.FOV), VideoOptionAdapter.canStepInc(this.game_settings_1, Options.FOV), mouseX, mouseY);
      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("bento_1", h1), mouseX, mouseY, false);
      if(h1) {
         this.setVideoTooltip(Options.USE_FULLSCREEN);
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.USE_FULLSCREEN), x1 + padX, y + 4.0F, w - 48.0F, 14.0F, -1906448, true);
         float swW = 28.0F;
         float swH = 14.0F;
         float swX = x1 + w - padX - swW;
         float swY = y + 4.0F;
         boolean fsOn = VideoOptionAdapter.isBooleanOn(this.game_settings_1, Options.USE_FULLSCREEN);
         WebOptionWidgets.drawSwitch(swX, swY, swW, swH, this.smoothSwitch("v_" + Options.USE_FULLSCREEN.name(), fsOn), this.smoothHover("bento_fs_sw", RenderUtil.isHovered(swX, swY, swW, swH, mouseX, mouseY)));
         WebOptionWidgets.drawDropdownTrigger(x1 + padX, ctrlY, w - padX * 2.0F, rowH, VideoOptionAdapter.getValueText(this.game_settings_1, Options.FULLSCREEN_MODE), this.popoverVideoOption == Options.FULLSCREEN_MODE, true, this.smoothHover("bento_fs_cb", RenderUtil.isHovered(x1 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)));
      } else {
         boolean fsOn = VideoOptionAdapter.isBooleanOn(this.game_settings_1, Options.USE_FULLSCREEN);
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.USE_FULLSCREEN), x1 + padX, ctrlY, w - 46.0F, rowH, -460036, true);
         WebOptionWidgets.drawSwitch(x1 + w - 36.0F, ctrlY + (rowH - 14.0F) * 0.5F, 28.0F, 14.0F, this.smoothSwitch("v_" + Options.USE_FULLSCREEN.name(), fsOn), this.smoothHover("bento_fs_sw", h1));
      }

      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("bento_2", h2), mouseX, mouseY, false);
      if(h2) {
         this.setVideoTooltip(Options.RENDER_DISTANCE);
      }

      this.drawSliderStepperControl(x2, y, w, h, padX, ctrlY, rowH, "bento_rd", VideoOptionAdapter.getLabel(this.game_settings_1, Options.RENDER_DISTANCE), VideoOptionAdapter.getValueText(this.game_settings_1, Options.RENDER_DISTANCE), String.valueOf(this.game_settings_1.renderDistanceChunks), Options.RENDER_DISTANCE.normalizeValue(this.game_settings_1.getOptionFloatValue(Options.RENDER_DISTANCE)), VideoOptionAdapter.canStepDec(this.game_settings_1, Options.RENDER_DISTANCE), VideoOptionAdapter.canStepInc(this.game_settings_1, Options.RENDER_DISTANCE), mouseX, mouseY);
   }

   private void drawClientBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      CustomClientColor cc = ClientManagers.moduleManager != null?ClientManagers.moduleManager.customClientColor:null;
      ClickGui cg = ClientManagers.moduleManager != null?ClientManagers.moduleManager.clickGui:null;
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("cbento_0", h0), mouseX, mouseY, false);
      if(cc != null && cc.themePreset != null) {
         if(h0) {
            this.setClientTooltip("Theme Preset", cc.themePreset.getDescription());
         }

         if(h >= 40.0F) {
            WebOptionWidgets.drawFittedLeft("Client Theme", x0 + padX, y + 4.0F, w * 0.56F, 14.0F, -1906448, true);
            WebOptionWidgets.drawFittedRight(cc.themePreset.getSelectedValue(), x0 + w * 0.55F, y + 4.0F, x0 + w - padX, 14.0F, UiTheme.accentSoftGlow(), true);
         }

         String[] presets = cc.themePreset.getOptions();
         String[] shortPresets = new String[]{"Purp", "Blue", "Cyan", "Emrld", "Red", "Gray"};
         String[] useLabels = w < 200.0F && presets.length <= 6?shortPresets:presets;
         int curIdx = -1;

         for(int i = 0; i < presets.length; ++i) {
            if(presets[i].equals(cc.themePreset.getSelectedValue())) {
               curIdx = i;
               break;
            }
         }

         int hovIdx = this.hitSegment(x0 + padX, ctrlY, w - padX * 2.0F, rowH, useLabels.length, mouseX, mouseY);
         WebOptionWidgets.drawButtonGroup(x0 + padX, ctrlY, w - padX * 2.0F, rowH, useLabels, curIdx, hovIdx);
      }

      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("cbento_1", h1), mouseX, mouseY, false);
      if(cg != null && cg.blurIntensity != null) {
         if(h1) {
            this.setClientTooltip("Blur Intensity", cg.blurIntensity.getDescription());
         }

         DoubleValue dv = cg.blurIntensity;
         float p = (float)Math.max(0.0D, Math.min(1.0D, (dv.getValue() - dv.getMinValue()) / Math.max(1.0E-6D, dv.getMaxValue() - dv.getMinValue())));
         String v = String.format("%.1f", new Object[]{Double.valueOf(dv.getValue())});
         this.drawSliderStepperControl(x1, y, w, h, padX, ctrlY, rowH, "cbento_blur", "Blur Intensity", v, String.valueOf(Math.round(dv.getValue())), p, dv.getValue() > dv.getMinValue() + 1.0E-5D, dv.getValue() < dv.getMaxValue() - 1.0E-5D, mouseX, mouseY);
      }

      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("cbento_2", h2), mouseX, mouseY, false);
      if(cg != null && cg.glassOpacity != null) {
         if(h2) {
            this.setClientTooltip("Glass Opacity", cg.glassOpacity.getDescription());
         }

         DoubleValue dv = cg.glassOpacity;
         float p = (float)Math.max(0.0D, Math.min(1.0D, (dv.getValue() - dv.getMinValue()) / Math.max(1.0E-6D, dv.getMaxValue() - dv.getMinValue())));
         String v = Math.round(dv.getValue()) + "%";
         this.drawSliderStepperControl(x2, y, w, h, padX, ctrlY, rowH, "cbento_op", "Glass Opacity", v, String.valueOf(Math.round(dv.getValue())), p, dv.getValue() > dv.getMinValue() + 1.0E-5D, dv.getValue() < dv.getMaxValue() - 1.0E-5D, mouseX, mouseY);
      }

   }

   private void drawControlsBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("kbento_0", h0), mouseX, mouseY, false);
      if(h0) {
         this.setClientTooltip("Sensitivity", "Adjusts mouse look speed and displays percentage stepping.");
      }

      float sensNorm = Options.SENSITIVITY.normalizeValue(this.game_settings_1.getOptionFloatValue(Options.SENSITIVITY));
      this.drawSliderStepperControl(x0, y, w, h, padX, ctrlY, rowH, "kbento_sens", VideoOptionAdapter.getLabel(this.game_settings_1, Options.SENSITIVITY), VideoOptionAdapter.getValueText(this.game_settings_1, Options.SENSITIVITY), Math.round(sensNorm * 200.0F) + "%", sensNorm, VideoOptionAdapter.canStepDec(this.game_settings_1, Options.SENSITIVITY), VideoOptionAdapter.canStepInc(this.game_settings_1, Options.SENSITIVITY), mouseX, mouseY);
      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("kbento_1", h1), mouseX, mouseY, false);
      if(h1) {
         this.setClientTooltip("Mouse Input", "Quickly toggle Inverted Y-Axis and Touchscreen click behavior.");
      }

      float swW = 26.0F;
      float swH = 13.0F;
      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.INVERT_MOUSE), x1 + padX, y + 4.0F, w - 42.0F, 14.0F, -1906448, true);
         WebOptionWidgets.drawSwitch(x1 + w - padX - swW, y + 4.5F, swW, swH, this.smoothSwitch("kb_inv", this.game_settings_1.invertMouse), this.smoothHover("kb_inv_h", RenderUtil.isHovered(x1 + w - padX - swW, y + 4.0F, swW, 15.0F, mouseX, mouseY)));
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.TOUCHSCREEN), x1 + padX, ctrlY, w - 42.0F, rowH, -1906448, true);
         WebOptionWidgets.drawSwitch(x1 + w - padX - swW, ctrlY + (rowH - swH) * 0.5F, swW, swH, this.smoothSwitch("kb_touch", this.game_settings_1.touchscreen), this.smoothHover("kb_touch_h", RenderUtil.isHovered(x1 + w - padX - swW, ctrlY, swW, rowH, mouseX, mouseY)));
      } else {
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.INVERT_MOUSE), x1 + padX, ctrlY, w - 42.0F, rowH, -460036, true);
         WebOptionWidgets.drawSwitch(x1 + w - padX - swW, ctrlY + (rowH - swH) * 0.5F, swW, swH, this.smoothSwitch("kb_inv", this.game_settings_1.invertMouse), h1?1.0F:0.0F);
      }

      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("kbento_2", h2), mouseX, mouseY, false);
      int conflicts = ControlsViewHelper.countConflicts(this.game_settings_1);
      boolean modified = ControlsViewHelper.hasAnyModified(this.game_settings_1);
      if(h2) {
         this.setClientTooltip("Keybind Health", conflicts > 0?conflicts + " keybind conflicts detected. Click Resolve or Reset All.":"No keybind conflicts detected.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Keybind Status", x2 + padX, y + 4.0F, w * 0.52F, 14.0F, -1906448, true);
         String badge = conflicts > 0?conflicts + " conflicts":"Clean";
         int badgeCol = conflicts > 0?-219739:UiTheme.accentSoftGlow();
         WebOptionWidgets.drawFittedRight(badge, x2 + w * 0.5F, y + 4.0F, x2 + w - padX, 14.0F, badgeCol, true);
         float bw = (w - padX * 2.0F - 6.0F) * 0.5F;
         WebOptionWidgets.drawButton(x2 + padX, ctrlY, bw, rowH, conflicts > 0?"Resolve":"View All", conflicts > 0?LucideIcon.ALERT_TRIANGLE:LucideIcon.CHECK, conflicts > 0, this.smoothHover("kb_res", RenderUtil.isHovered(x2 + padX, ctrlY, bw, rowH, mouseX, mouseY)), true, mouseX, mouseY);
         WebOptionWidgets.drawButton(x2 + padX + bw + 6.0F, ctrlY, bw, rowH, I18n.format("controls.reset", new Object[0]), LucideIcon.ROTATE_CCW, false, this.smoothHover("kb_rst", RenderUtil.isHovered(x2 + padX + bw + 6.0F, ctrlY, bw, rowH, mouseX, mouseY)), modified, mouseX, mouseY);
      } else {
         WebOptionWidgets.drawButton(x2 + padX, ctrlY, w - padX * 2.0F, rowH, I18n.format("controls.resetAll", new Object[0]), LucideIcon.ROTATE_CCW, false, h2?1.0F:0.0F, modified, mouseX, mouseY);
      }

   }

   private void drawSoundsBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("sbento_0", h0), mouseX, mouseY, false);
      if(h0) {
         this.setClientTooltip("Master Volume", "Controls global audio volume across every Minecraft & Augustus channel.");
      }

      float masterVol = this.game_settings_1.getSoundLevel(SoundCategory.MASTER);
      this.drawSliderStepperControl(x0, y, w, h, padX, ctrlY, rowH, "sbento_master", SoundsViewHelper.categoryDisplayName(SoundCategory.MASTER), SoundsViewHelper.formatVolume(this.game_settings_1, SoundCategory.MASTER), Math.round(masterVol * 100.0F) + "%", masterVol, masterVol > 0.001F, masterVol < 0.999F, mouseX, mouseY);
      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("sbento_1", h1), mouseX, mouseY, false);
      if(h1) {
         this.setClientTooltip("Quick Audio Control", "Mute/restore master audio instantly or play a test tone.");
      }

      boolean muted = masterVol <= 0.001F;
      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Mute All Audio", x1 + padX, y + 4.0F, w - 42.0F, 14.0F, -1906448, true);
         float swW = 28.0F;
         float swH = 14.0F;
         WebOptionWidgets.drawSwitch(x1 + w - padX - swW, y + 4.0F, swW, swH, this.smoothSwitch("snd_mute_all", muted), this.smoothHover("snd_mute_all_h", RenderUtil.isHovered(x1 + w - padX - swW, y + 4.0F, swW, 15.0F, mouseX, mouseY)));
         float bw = (w - padX * 2.0F - 6.0F) * 0.5F;
         WebOptionWidgets.drawButton(x1 + padX, ctrlY, bw, rowH, "Test", LucideIcon.PLAYER_PLAY, false, this.smoothHover("snd_test", RenderUtil.isHovered(x1 + padX, ctrlY, bw, rowH, mouseX, mouseY)), true, mouseX, mouseY);
         WebOptionWidgets.drawButton(x1 + padX + bw + 6.0F, ctrlY, bw, rowH, "Stop", LucideIcon.CLOSE, false, this.smoothHover("snd_stop", RenderUtil.isHovered(x1 + padX + bw + 6.0F, ctrlY, bw, rowH, mouseX, mouseY)), true, mouseX, mouseY);
      } else {
         WebOptionWidgets.drawButton(x1 + padX, ctrlY, w - padX * 2.0F, rowH, muted?"Unmute Audio":"Mute All", LucideIcon.BROADCAST, muted, h1?1.0F:0.0F, true, mouseX, mouseY);
      }

      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("sbento_2", h2), mouseX, mouseY, false);
      if(h2) {
         this.setClientTooltip("Augustus Audio", "Controls volume of Augustus module toggles, notifications, and client effects.");
      }

      float augVol = this.game_settings_1.getSoundLevel(SoundCategory.AUGUSTUS);
      this.drawSliderStepperControl(x2, y, w, h, padX, ctrlY, rowH, "sbento_aug", SoundsViewHelper.categoryDisplayName(SoundCategory.AUGUSTUS), SoundsViewHelper.formatVolume(this.game_settings_1, SoundCategory.AUGUSTUS), Math.round(augVol * 100.0F) + "%", augVol, augVol > 0.001F, augVol < 0.999F, mouseX, mouseY);
   }

   private void drawSkinBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("skbento_0", h0), mouseX, mouseY, false);
      int enabledCount = this.game_settings_1.getModelParts().size();
      int totalCount = EnumPlayerModelParts.values().length;
      if(h0) {
         this.setClientTooltip("Quick Skin Layers", "Enable all 3D layers, strip to base skin, or invert every part at once.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Skin Layers", x0 + padX, y + 4.0F, w * 0.58F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(enabledCount + "/" + totalCount + " ON", x0 + w * 0.55F, y + 4.0F, x0 + w - padX, 14.0F, UiTheme.accentSoftGlow(), true);
      }

      String[] layerOps = new String[]{"All ON", "Base OFF", "Invert"};
      int hovOp = this.hitSegment(x0 + padX, ctrlY, w - padX * 2.0F, rowH, layerOps.length, mouseX, mouseY);
      int curOp = enabledCount == totalCount?0:(enabledCount == 0?1:-1);
      WebOptionWidgets.drawButtonGroup(x0 + padX, ctrlY, w - padX * 2.0F, rowH, layerOps, curOp, hovOp);
      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("skbento_1", h1), mouseX, mouseY, false);
      if(h1) {
         this.setClientTooltip("Cape & Arms", "Toggle cape visibility and switch between Classic (4px) or Slim (3px) arms in the 3D preview.");
         this.hoveredSkinPart = EnumPlayerModelParts.CAPE;
      }

      boolean capeOn = this.game_settings_1.getModelParts().contains(EnumPlayerModelParts.CAPE);
      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Show Cape", x1 + padX, y + 4.0F, w - 42.0F, 14.0F, -1906448, true);
         float swW = 28.0F;
         float swH = 14.0F;
         WebOptionWidgets.drawSwitch(x1 + w - padX - swW, y + 4.0F, swW, swH, this.smoothSwitch("sk_bento_cape", capeOn), this.smoothHover("sk_bento_cape_h", RenderUtil.isHovered(x1 + w - padX - swW, y + 4.0F, swW, 15.0F, mouseX, mouseY)));
         String[] armChoices = new String[]{"Classic", "Slim"};
         int hovArm = this.hitSegment(x1 + padX, ctrlY, w - padX * 2.0F, rowH, armChoices.length, mouseX, mouseY);
         WebOptionWidgets.drawButtonGroup(x1 + padX, ctrlY, w - padX * 2.0F, rowH, armChoices, this.skinSlimArms?1:0, hovArm);
      } else {
         WebOptionWidgets.drawFittedLeft("Show Cape", x1 + padX, ctrlY, w - 42.0F, rowH, -460036, true);
         WebOptionWidgets.drawSwitch(x1 + w - 36.0F, ctrlY + (rowH - 14.0F) * 0.5F, 28.0F, 14.0F, this.smoothSwitch("sk_bento_cape", capeOn), h1?1.0F:0.0F);
      }

      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("skbento_2", h2), mouseX, mouseY, false);
      if(h2) {
         this.setClientTooltip("3D Preview Studio", "Change animation pose or toggle continuous turntable rotation.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Auto Spin", x2 + padX, y + 4.0F, w - 42.0F, 14.0F, -1906448, true);
         float swW = 28.0F;
         float swH = 14.0F;
         WebOptionWidgets.drawSwitch(x2 + w - padX - swW, y + 4.0F, swW, swH, this.smoothSwitch("sk_bento_spin", this.skinAutoSpin), this.smoothHover("sk_bento_spin_h", RenderUtil.isHovered(x2 + w - padX - swW, y + 4.0F, swW, 15.0F, mouseX, mouseY)));
         String[] poses = new String[]{"Idle", "Walk", "Sneak", "Wave"};
         int hovPose = this.hitSegment(x2 + padX, ctrlY, w - padX * 2.0F, rowH, poses.length, mouseX, mouseY);
         WebOptionWidgets.drawButtonGroup(x2 + padX, ctrlY, w - padX * 2.0F, rowH, poses, this.skinPoseMode, hovPose);
      } else {
         String[] poses = new String[]{"Idle", "Walk", "Sneak", "Wave"};
         int hovPose = this.hitSegment(x2 + padX, ctrlY, w - padX * 2.0F, rowH, poses.length, mouseX, mouseY);
         WebOptionWidgets.drawButtonGroup(x2 + padX, ctrlY, w - padX * 2.0F, rowH, poses, this.skinPoseMode, hovPose);
      }

   }

   private void drawSkinPreviewStage(int mouseX, int mouseY) {
      float sx = (float)this.skinStageX;
      float sy = (float)this.skinStageY;
      float sw = (float)this.skinStageW;
      float sh = (float)this.skinStageH;
      boolean stageHov = RenderUtil.isHovered(sx, sy, sw, sh, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(sx, sy, sw, sh, 9.0F, this.smoothHover("skin_stage", stageHov || this.draggingSkinModel), mouseX, mouseY, this.draggingSkinModel);
      float pad = 8.0F;
      String displayUser = !this.skinPreviewUser.isEmpty()?this.skinPreviewUser:(this.mc.getSession() != null?this.mc.getSession().getUsername():"Steve");
      if(LucideIcon.USER.isAvailable()) {
         LucideIcon.USER.draw(sx + pad, sy + pad + 1.0F, 9.0F, UiTheme.accentSoftGlow(), false);
      }

      WebOptionWidgets.drawFittedLeft(displayUser, sx + pad + 12.0F, sy + pad - 1.0F, sw * 0.56F, 13.0F, -460036, true);
      String[] poseNames = new String[]{"Idle", "Walk", "Sneak", "Wave"};
      String poseBadge = poseNames[Math.max(0, Math.min(3, this.skinPoseMode))];
      WebOptionWidgets.drawFittedRight(poseBadge + (this.skinSlimArms?" • Slim":" • Classic"), sx + sw * 0.52F, sy + pad - 1.0F, sx + sw - pad, 13.0F, -7035976, true);
      GlassRenderer.drawSeparator(sx + pad, sy + 23.0F, sx + sw - pad, sy + 23.0F, 0.85F, 352321535);
      long now = System.currentTimeMillis();
      float flashStrength = now < this.flashSkinUntilMs?(float)(this.flashSkinUntilMs - now) / 900.0F:0.0F;
      EnumPlayerModelParts activePart = this.hoveredSkinPart != null?this.hoveredSkinPart:(flashStrength > 0.01F?this.flashSkinPart:null);
      float modelTop = sy + 26.0F;
      float modelBottom = sy + sh - 46.0F;
      if(modelBottom > modelTop + 40.0F) {
         SkinPreviewRenderer.drawFullPreview(sx + 6.0F, modelTop, sw - 12.0F, modelBottom - modelTop, displayUser, this.skinSlimArms, this.skinPoseMode, this.skinYaw, this.skinPitch, this.skinZoom, this.skinAutoSpin && !this.draggingSkinModel, activePart, flashStrength, mouseX, mouseY, stageHov);
      }

      String statusText = this.skinStatusHint != null && !this.skinStatusHint.isEmpty()?this.skinStatusHint:(activePart != null?activePart.getName().getFormattedText() + ": " + (this.game_settings_1.getModelParts().contains(activePart)?"ON":"OFF"):"Drag to rotate • Scroll to zoom");
      float pillY = sy + sh - 42.0F;
      GlassRenderer.drawRoundedBox(sx + pad, pillY, sw - pad * 2.0F, 15.0F, 5.0F, UiTheme.withAlpha(UiTheme.glassLevelRgb(9, 0.0F, 0.0F, 150), 165), UiTheme.withAlpha(activePart != null?UiTheme.accentColor():-1, activePart != null?150:40), 0.85F);
      WebOptionWidgets.drawFittedCentered(statusText, sx + pad + 4.0F, pillY, sw - pad * 2.0F - 8.0F, 15.0F, activePart != null?UiTheme.accentSoftGlow():-1906448, true);
      float camY = sy + sh - 23.0F;
      String[] camBtns = new String[]{"Front", "3/4", "Back"};
      int activeCam = Math.abs(this.skinYaw) < 8.0F?0:(Math.abs(this.skinYaw - 24.0F) < 12.0F?1:(Math.abs(Math.abs(this.skinYaw) - 180.0F) < 18.0F?2:-1));
      int hovCam = this.hitSegment(sx + pad, camY, sw - pad * 2.0F, 16.0F, camBtns.length, mouseX, mouseY);
      WebOptionWidgets.drawButtonGroup(sx + pad, camY, sw - pad * 2.0F, 16.0F, camBtns, activeCam, hovCam);
   }

   private void handleActiveSkinDrag(int mouseX, int mouseY) {
      if(this.draggingSkinModel) {
         if(!Mouse.isButtonDown(0)) {
            this.draggingSkinModel = false;
         } else {
            int dx = mouseX - this.skinDragLastX;
            int dy = mouseY - this.skinDragLastY;
            this.skinDragLastX = mouseX;
            this.skinDragLastY = mouseY;
            this.skinYaw = (this.skinYaw + (float)dx * 0.95F) % 360.0F;
            this.skinPitch = MathHelper.clamp_float(this.skinPitch - (float)dy * 0.55F, -32.0F, 32.0F);
         }
      }
   }

   private void drawLanguageBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      Language curLang = this.mc.getLanguageManager() != null?this.mc.getLanguageManager().getCurrentLanguage():null;
      String curName = curLang != null?curLang.toString():"English (US)";
      String curCode = curLang != null?curLang.getLanguageCode():"en_US";
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("lbento_0", h0), mouseX, mouseY, false);
      if(h0) {
         this.setClientTooltip("Active Language", curName + " (" + curCode + ")  •  Click Quick Swap to toggle English / Alternate.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Active Locale", x0 + padX, y + 4.0F, w * 0.52F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(curCode, x0 + w * 0.5F, y + 4.0F, x0 + w - padX, 14.0F, UiTheme.accentSoftGlow(), true);
      }

      String swapLbl = !"en_US".equals(curCode)?"Swap -> en_US":"Quick Swap Alt";
      WebOptionWidgets.drawButton(x0 + padX, ctrlY, w - padX * 2.0F, rowH, swapLbl, LucideIcon.REFRESH_CW, false, this.smoothHover("lang_swap", RenderUtil.isHovered(x0 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)), true, mouseX, mouseY);
      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("lbento_1", h1), mouseX, mouseY, false);
      if(h1) {
         this.setVideoTooltip(Options.FORCE_UNICODE_FONT);
      }

      boolean uniOn = this.game_settings_1.forceUnicodeFont;
      float swW = 28.0F;
      float swH = 14.0F;
      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.FORCE_UNICODE_FONT), x1 + padX, y + 4.0F, w - 42.0F, 14.0F, -1906448, true);
         WebOptionWidgets.drawSwitch(x1 + w - padX - swW, y + 4.5F, swW, swH, this.smoothSwitch("lang_uni", uniOn), this.smoothHover("lang_uni_h", RenderUtil.isHovered(x1 + w - padX - swW, y + 4.0F, swW, 15.0F, mouseX, mouseY)));
         WebOptionWidgets.drawFittedLeft(uniOn?"Thin crisp Unicode glyph mode":"Standard Minecraft glyph bitmap", x1 + padX, ctrlY, w - padX * 2.0F, rowH, -7035976, true);
      } else {
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.FORCE_UNICODE_FONT), x1 + padX, ctrlY, w - 42.0F, rowH, -460036, true);
         WebOptionWidgets.drawSwitch(x1 + w - padX - swW, ctrlY + (rowH - swH) * 0.5F, swW, swH, this.smoothSwitch("lang_uni", uniOn), h1?1.0F:0.0F);
      }

      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("lbento_2", h2), mouseX, mouseY, false);
      int totalLangs = this.mc.getLanguageManager() != null?this.mc.getLanguageManager().getLanguages().size():0;
      if(h2) {
         this.setClientTooltip("Language Pack", totalLangs + " locales available. Reload refreshes translations and chat layout.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Available Locales", x2 + padX, y + 4.0F, w * 0.62F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(String.valueOf(totalLangs), x2 + w * 0.6F, y + 4.0F, x2 + w - padX, 14.0F, -460036, true);
      }

      WebOptionWidgets.drawButton(x2 + padX, ctrlY, w - padX * 2.0F, rowH, "Reload Locale", LucideIcon.GLOBE, false, this.smoothHover("lang_reload", RenderUtil.isHovered(x2 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)), true, mouseX, mouseY);
   }

   private void drawPacksBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      int activeCount = this.packsHelper.getSelectedPacks().size();
      int availCount = this.packsHelper.getAvailablePacks().size();
      boolean pending = this.packsHelper.hasPendingChanges();
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("pbento_0", h0), mouseX, mouseY, false);
      if(h0) {
         this.setClientTooltip("Active Stack", activeCount + " active packs  •  " + availCount + " available.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Resource Stack", x0 + padX, y + 4.0F, w * 0.54F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(activeCount + " active", x0 + w * 0.52F, y + 4.0F, x0 + w - padX, 14.0F, UiTheme.accentSoftGlow(), true);
      }

      WebOptionWidgets.drawButton(x0 + padX, ctrlY, w - padX * 2.0F, rowH, "Clear Active Stack", LucideIcon.TRASH_2, false, this.smoothHover("rp_clear", RenderUtil.isHovered(x0 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)), activeCount > 0, mouseX, mouseY);
      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("pbento_1", h1), mouseX, mouseY, false);
      if(h1) {
         this.setClientTooltip("Pack Directory", "Open resourcepacks folder or rescan newly dropped .zip packs without leaving Options.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Pack Library", x1 + padX, y + 4.0F, w * 0.56F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(availCount + " ready", x1 + w * 0.54F, y + 4.0F, x1 + w - padX, 14.0F, -460036, true);
      }

      float bw = (w - padX * 2.0F - 6.0F) * 0.5F;
      WebOptionWidgets.drawButton(x1 + padX, ctrlY, bw, rowH, "Folder", LucideIcon.FOLDER, false, this.smoothHover("rp_dir", RenderUtil.isHovered(x1 + padX, ctrlY, bw, rowH, mouseX, mouseY)), true, mouseX, mouseY);
      WebOptionWidgets.drawButton(x1 + padX + bw + 6.0F, ctrlY, bw, rowH, "Scan", LucideIcon.REFRESH_CW, false, this.smoothHover("rp_scan", RenderUtil.isHovered(x1 + padX + bw + 6.0F, ctrlY, bw, rowH, mouseX, mouseY)), true, mouseX, mouseY);
      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("pbento_2", h2), mouseX, mouseY, pending);
      if(h2) {
         this.setClientTooltip("Apply Resource Packs", pending?"Click Apply & Reload to load your updated pack order.":"Resource packs are synced and loaded.");
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft("Sync Status", x2 + padX, y + 4.0F, w * 0.52F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(pending?"Pending":"Synced", x2 + w * 0.5F, y + 4.0F, x2 + w - padX, 14.0F, pending?-139193:UiTheme.accentSoftGlow(), true);
      }

      WebOptionWidgets.drawButton(x2 + padX, ctrlY, w - padX * 2.0F, rowH, pending?"Apply & Reload":"Reload Textures", LucideIcon.CHECK, pending, this.smoothHover("rp_apply", RenderUtil.isHovered(x2 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)), true, mouseX, mouseY);
   }

   private void drawChatBentoCards(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      boolean h0 = RenderUtil.isHovered(x0, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x0, y, w, h, 8.5F, this.smoothHover("chbento_0", h0), mouseX, mouseY, false);
      if(h0) {
         this.setVideoTooltip(Options.CHAT_VISIBILITY);
      }

      if(h >= 40.0F) {
         WebOptionWidgets.drawFittedLeft(VideoOptionAdapter.getLabel(this.game_settings_1, Options.CHAT_VISIBILITY), x0 + padX, y + 4.0F, w * 0.56F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(VideoOptionAdapter.getValueText(this.game_settings_1, Options.CHAT_VISIBILITY), x0 + w * 0.54F, y + 4.0F, x0 + w - padX, 14.0F, UiTheme.accentSoftGlow(), true);
      }

      String[] visLabels = new String[]{"Shown", "Commands", "Hidden"};
      int curVis = VideoOptionAdapter.getChoiceIndex(this.game_settings_1, Options.CHAT_VISIBILITY);
      int hovVis = this.hitSegment(x0 + padX, ctrlY, w - padX * 2.0F, rowH, visLabels.length, mouseX, mouseY);
      WebOptionWidgets.drawButtonGroup(x0 + padX, ctrlY, w - padX * 2.0F, rowH, visLabels, curVis, hovVis);
      float x1 = (float)this.bentoCardX[1];
      boolean h1 = RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x1, y, w, h, 8.5F, this.smoothHover("chbento_1", h1), mouseX, mouseY, false);
      if(h1) {
         this.setVideoTooltip(Options.CHAT_SCALE);
      }

      float scNorm = Options.CHAT_SCALE.normalizeValue(this.game_settings_1.getOptionFloatValue(Options.CHAT_SCALE));
      this.drawSliderStepperControl(x1, y, w, h, padX, ctrlY, rowH, "chbento_scale", VideoOptionAdapter.getLabel(this.game_settings_1, Options.CHAT_SCALE), VideoOptionAdapter.getValueText(this.game_settings_1, Options.CHAT_SCALE), Math.round(scNorm * 100.0F) + "%", scNorm, VideoOptionAdapter.canStepDec(this.game_settings_1, Options.CHAT_SCALE), VideoOptionAdapter.canStepInc(this.game_settings_1, Options.CHAT_SCALE), mouseX, mouseY);
      float x2 = (float)this.bentoCardX[2];
      boolean h2 = RenderUtil.isHovered(x2, y, w, h, mouseX, mouseY);
      WebOptionWidgets.drawBentoCard(x2, y, w, h, 8.5F, this.smoothHover("chbento_2", h2), mouseX, mouseY, false);
      if(h2) {
         this.setVideoTooltip(Options.CHAT_OPACITY);
      }

      float opNorm = Options.CHAT_OPACITY.normalizeValue(this.game_settings_1.getOptionFloatValue(Options.CHAT_OPACITY));
      this.drawSliderStepperControl(x2, y, w, h, padX, ctrlY, rowH, "chbento_op", VideoOptionAdapter.getLabel(this.game_settings_1, Options.CHAT_OPACITY), VideoOptionAdapter.getValueText(this.game_settings_1, Options.CHAT_OPACITY), Math.round(opNorm * 100.0F) + "%", opNorm, VideoOptionAdapter.canStepDec(this.game_settings_1, Options.CHAT_OPACITY), VideoOptionAdapter.canStepInc(this.game_settings_1, Options.CHAT_OPACITY), mouseX, mouseY);
   }

   private void drawSliderStepperControl(float cardX, float cardY, float cardW, float cardH, float padX, float ctrlY, float rowH, String keyPrefix, String leftLabel, String topRightValue, String stepValue, float progress, boolean canDec, boolean canInc, int mouseX, int mouseY) {
      float stepW = Math.min(60.0F, cardW * 0.34F);
      float sliderW = Math.max(36.0F, cardW - padX * 2.0F - stepW - 8.0F);
      if(cardH >= 40.0F) {
         WebOptionWidgets.drawFittedLeft(leftLabel, cardX + padX, cardY + 4.0F, cardW * 0.56F, 14.0F, -1906448, true);
         WebOptionWidgets.drawFittedRight(topRightValue, cardX + cardW * 0.55F, cardY + 4.0F, cardX + cardW - padX, 14.0F, -460036, true);
      }

      WebOptionWidgets.drawSlider(cardX + padX, ctrlY, sliderW, rowH, progress, (String)null, this.smoothHover(keyPrefix + "_s", RenderUtil.isHovered(cardX + padX, ctrlY, sliderW, rowH, mouseX, mouseY)));
      float stX = cardX + padX + sliderW + 8.0F;
      float btnZone = Math.min(20.0F, stepW * 0.29F);
      WebOptionWidgets.drawNumberStepper(stX, ctrlY, stepW, rowH, stepValue, canDec, canInc, this.smoothHover(keyPrefix + "_dec", RenderUtil.isHovered(stX, ctrlY, btnZone, rowH, mouseX, mouseY)), this.smoothHover(keyPrefix + "_inc", RenderUtil.isHovered(stX + stepW - btnZone, ctrlY, btnZone, rowH, mouseX, mouseY)));
   }

   private void layoutAndDrawGrid(int mouseX, int mouseY) {
      this.laidOutEntries.clear();
      if (hasQuery()) {
         for (int id : CATEGORY_ACTIONS) {
            int start = laidOutEntries.size();
            collectEntries(id, true);
            for (int j = laidOutEntries.size() - 1; j >= start; j--) {
               if (((GridEntry)laidOutEntries.get(j)).isSectionHeader) laidOutEntries.remove(j);
            }
            if (laidOutEntries.size() > start) {
               laidOutEntries.add(start, GridEntry.section("results_" + id, tabLabel(id), Integer.toString(laidOutEntries.size() - start)));
            }
         }
         if (laidOutEntries.isEmpty()) laidOutEntries.add(GridEntry.section("empty", ui("empty"), ""));
      } else {
         collectEntries(persistedSidebarSection, false);
      }
      drawEntries(mouseX, mouseY);
   }

   private void collectEntries(int section, boolean searching) {
      if(section == 9001) {
         if(searching) {
            List<ClientItem> results = ClientSettingsCatalog.searchAll(this.searchQuery);
            this.laidOutEntries.add(GuiOptions.GridEntry.section("c_search", "Search Results", results.size() + " found"));

            for(ClientItem item : results) {
               this.laidOutEntries.add(GuiOptions.GridEntry.clientCard(item));
            }
         } else {
            for(ClientSection sec : ClientSettingsCatalog.sectionsForTab(persistedClientTab)) {
               this.laidOutEntries.add(GuiOptions.GridEntry.section(sec.id, sec.title, String.valueOf(sec.items.size())));
               if(!Boolean.TRUE.equals(this.collapsedSections.get(sec.id))) {
                  for(ClientItem item : sec.items) {
                     this.laidOutEntries.add(GuiOptions.GridEntry.clientCard(item));
                  }
               }
            }
         }
      } else if(section == 100) {
         if (searching || persistedControlsTab == 0) {
            if (!searching) this.laidOutEntries.add(GridEntry.section("mouse", ui("mouse"), "3"));
            for (Options opt : new Options[]{Options.SENSITIVITY, Options.INVERT_MOUSE, Options.TOUCHSCREEN}) {
               if (!searching || matches(VideoOptionAdapter.getLabel(game_settings_1, opt))) laidOutEntries.add(GridEntry.videoCard(opt));
            }
         }
         List<KeySection> sections = ControlsViewHelper.buildSections(this.game_settings_1, persistedControlsTab, this.searchQuery);
         if(sections.isEmpty()) {
            this.laidOutEntries.add(GuiOptions.GridEntry.section("ctrl_empty", persistedControlsTab == 3 && !searching?"No Keybind Conflicts":"No Matching Keybinds", "0"));
         } else {
            for(KeySection sec : sections) {
               this.laidOutEntries.add(GuiOptions.GridEntry.section(sec.id, sec.title, String.valueOf(sec.bindings.size())));
               if(searching || !Boolean.TRUE.equals(this.collapsedSections.get(sec.id))) {
                  for(KeyBinding kb : sec.bindings) {
                     this.laidOutEntries.add(GuiOptions.GridEntry.keybindCard(kb));
                  }
               }
            }
         }
      } else if(section == 106) {
         if(persistedSoundsTab == 1 && !searching) {
            this.laidOutEntries.add(GuiOptions.GridEntry.section("snd_presets", "One-Click Mix Presets", "4"));
            if(!Boolean.TRUE.equals(this.collapsedSections.get("snd_presets"))) {
               this.laidOutEntries.add(GuiOptions.GridEntry.soundPresetCard(0, "Balanced (100%)", "Restores full 100% volume across all game and client channels."));
               this.laidOutEntries.add(GuiOptions.GridEntry.soundPresetCard(1, "PvP Focus", "Boosts footsteps, blocks, and players while muting music and lowering weather."));
               this.laidOutEntries.add(GuiOptions.GridEntry.soundPresetCard(2, "Chill & Survival", "Warm ambient, music, and block balance with gentler hostile mob levels."));
               this.laidOutEntries.add(GuiOptions.GridEntry.soundPresetCard(3, "Streamer / Quiet", "Lowered master output without music or jukebox tracks."));
            }

            this.laidOutEntries.add(GuiOptions.GridEntry.section("snd_tools", "Audio Engine Tools", "3"));
            if(!Boolean.TRUE.equals(this.collapsedSections.get("snd_tools"))) {
               this.laidOutEntries.add(GuiOptions.GridEntry.soundToolCard(0, "Play Test Tone", "Preview current Master & UI volume"));
               this.laidOutEntries.add(GuiOptions.GridEntry.soundToolCard(1, "Stop All Playing Sounds", "Silence active music or loop effects"));
               this.laidOutEntries.add(GuiOptions.GridEntry.soundToolCard(2, "Reload Audio Engine", "Re-initialize OpenAL sound system"));
            }
         } else {
            for(SoundSection sec : SoundsViewHelper.buildSections(persistedSoundsTab, this.searchQuery)) {
               int count = sec.categories.size() + sec.clientItems.size();
               this.laidOutEntries.add(GuiOptions.GridEntry.section(sec.id, sec.title, String.valueOf(count)));
               if(searching || !Boolean.TRUE.equals(this.collapsedSections.get(sec.id))) {
                  for(SoundCategory cat : sec.categories) {
                     this.laidOutEntries.add(GuiOptions.GridEntry.soundCategoryCard(cat));
                  }

                  for(ClientItem item : sec.clientItems) {
                     this.laidOutEntries.add(GuiOptions.GridEntry.clientCard(item));
                  }
               }
            }
         }
      } else if(section == 110) {
         for(SkinSection sec : SkinViewHelper.buildSections(persistedSkinTab, this.searchQuery)) {
            this.laidOutEntries.add(GuiOptions.GridEntry.section(sec.id, sec.title, String.valueOf(sec.items.size())));
            if(searching || !Boolean.TRUE.equals(this.collapsedSections.get(sec.id))) {
               for(SkinItem item : sec.items) {
                  this.laidOutEntries.add(GuiOptions.GridEntry.skinCard(item));
               }
            }
         }
      } else if(section == 102) {
         List<Language> langs = LanguageViewHelper.getLanguages(this.mc, persistedLanguageTab, this.searchQuery);
         if (searching || persistedLanguageTab == 0) {
            if (!searching || matches(VideoOptionAdapter.getLabel(game_settings_1, Options.FORCE_UNICODE_FONT)))
               this.laidOutEntries.add(GridEntry.videoCard(Options.FORCE_UNICODE_FONT));
            langs.sort(java.util.Comparator.comparing(lang -> !studio.favorite(lang)));
         }
         String title = !searching && persistedLanguageTab == 1?"Popular & Regional Locales":"Available Languages";
         this.laidOutEntries.add(GuiOptions.GridEntry.section("lang_list", title, String.valueOf(langs.size())));
         if(searching || !Boolean.TRUE.equals(this.collapsedSections.get("lang_list"))) {
            for(Language lang : langs) {
               this.laidOutEntries.add(GuiOptions.GridEntry.languageCard(lang));
            }
         }
      } else if(section == 105) {
         this.packsHelper.ensureSynced(this.mc);
         String needle = this.searchQuery == null?"":this.searchQuery.trim().toLowerCase();
         boolean packSearching = !needle.isEmpty();
         if(packSearching || persistedPacksTab == 0 || persistedPacksTab == 1) {
            List<Entry> active = this.packsHelper.getSelectedPacks();
            List<Entry> filteredActive = new ArrayList();

            for(Entry entry : active) {
               if(!packSearching || entry.getResourcePackName().toLowerCase().contains(needle) || ResourcePacksViewHelper.stripFormatting(entry.getTexturePackDescription()).toLowerCase().contains(needle)) {
                  filteredActive.add(entry);
               }
            }

            this.laidOutEntries.add(GuiOptions.GridEntry.section("rp_active", "Selected Resource Packs (Top = Highest Priority)", String.valueOf(filteredActive.size() + 1)));
            if(searching || !Boolean.TRUE.equals(this.collapsedSections.get("rp_active"))) {
               for(int idx = 0; idx < active.size(); ++idx) {
                  Entry entry = (Entry)active.get(idx);
                  if(filteredActive.contains(entry)) {
                     this.laidOutEntries.add(GuiOptions.GridEntry.packCard(entry, true, idx));
                  }
               }

               if(!packSearching || "default".contains(needle)) {
                  this.laidOutEntries.add(GuiOptions.GridEntry.defaultPackCard());
               }
            }
         }

         if(packSearching || persistedPacksTab == 0 || persistedPacksTab == 2) {
            List<Entry> avail = this.packsHelper.getAvailablePacks();
            List<Entry> filteredAvail = new ArrayList();

            for(Entry entry : avail) {
               if(!packSearching || entry.getResourcePackName().toLowerCase().contains(needle) || ResourcePacksViewHelper.stripFormatting(entry.getTexturePackDescription()).toLowerCase().contains(needle)) {
                  filteredAvail.add(entry);
               }
            }

            this.laidOutEntries.add(GuiOptions.GridEntry.section("rp_avail", "Available Resource Packs", String.valueOf(filteredAvail.size())));
            if(searching || !Boolean.TRUE.equals(this.collapsedSections.get("rp_avail"))) {
               for(int idx = 0; idx < avail.size(); ++idx) {
                  Entry entry = (Entry)avail.get(idx);
                  if(filteredAvail.contains(entry)) {
                     this.laidOutEntries.add(GuiOptions.GridEntry.packCard(entry, false, idx));
                  }
               }
            }
         }
      } else if(section == 103) {
         if(compact() && !searching && persistedChatTab == 0) {
            this.laidOutEntries.add(GuiOptions.GridEntry.section("chat_prev_sec", "Live Chat Box Preview", this.chatPreviewFocused?"Focused":"Unfocused"));
            if(!Boolean.TRUE.equals(this.collapsedSections.get("chat_prev_sec"))) {
               this.laidOutEntries.add(GuiOptions.GridEntry.chatPreviewCard());
            }
         }

         for(ChatSection sec : ChatViewHelper.buildSections(this.game_settings_1, persistedChatTab, this.searchQuery)) {
            this.laidOutEntries.add(GuiOptions.GridEntry.section(sec.id, sec.title, String.valueOf(sec.options.size())));
            if(searching || !Boolean.TRUE.equals(this.collapsedSections.get(sec.id))) {
               for(Options opt : sec.options) {
                  this.laidOutEntries.add(GuiOptions.GridEntry.videoCard(opt));
               }
            }
         }

         if(!searching && persistedChatTab == 1) {
            this.laidOutEntries.add(GuiOptions.GridEntry.section("chat_tools_sec", "Chat Utilities", "3"));
            if(!Boolean.TRUE.equals(this.collapsedSections.get("chat_tools_sec"))) {
               this.laidOutEntries.add(GuiOptions.GridEntry.chatToolCard(0, "Clear Chat History", "Clears all messages from your local chat HUD"));
               this.laidOutEntries.add(GuiOptions.GridEntry.chatToolCard(1, "Send Test Chat Message", "Prints a preview line to your HUD chat"));
               this.laidOutEntries.add(GuiOptions.GridEntry.chatToolCard(2, "Reset Chat Defaults", "Restores chat scale, opacity, width, and heights"));
            }
         }
      } else if(searching) {
         List<Options> results = OptionsGridCatalog.searchAll(this.game_settings_1, this.searchQuery);
         this.laidOutEntries.add(GuiOptions.GridEntry.section("search_res", "Search Results", results.size() + " found"));
         if (matches(ui("perf.title") + " " + ui("profiles") + " " + ui("perf.benchmark")
            + " FPS 1% low " + String.join(" ", performanceProfiles()))) {
            addPerformanceEntries(true);
         }

         for(Options opt : results) {
            this.laidOutEntries.add(GuiOptions.GridEntry.videoCard(opt));
         }
         if (shaderBlockerMessage() == null) {
            for (int i = 0; i < shaderPackNames.size(); i++) {
               String name = String.valueOf(shaderPackNames.get(i));
               if (matches("Shaders " + name)) laidOutEntries.add(GridEntry.shaderRow(i, name));
            }
         }
      } else if(persistedVideoTab == 6) {
         String blocker = this.shaderBlockerMessage();
         if(blocker != null) {
            this.laidOutEntries.add(GuiOptions.GridEntry.shaderBlocker(blocker));
         } else {
            this.laidOutEntries.add(GuiOptions.GridEntry.section("shader_packs", Lang.get("of.options.shaders"), this.shaderPackNames.size() + " packs"));

            for(int i = 0; i < this.shaderPackNames.size(); ++i) {
               String raw = String.valueOf(this.shaderPackNames.get(i));
               String label = raw.equals("OFF")?Lang.get("of.options.shaders.packNone"):(raw.equals("(internal)")?Lang.get("of.options.shaders.packDefault"):raw);
               this.laidOutEntries.add(GuiOptions.GridEntry.shaderRow(i, label));
            }

            this.laidOutEntries.add(GuiOptions.GridEntry.shaderActions());
         }
      } else {
         if (persistedVideoTab == OptionsGridCatalog.TAB_PERFORMANCE) {
            addPerformanceEntries(false);
         }
         if(persistedVideoTab == 4) {
            this.laidOutEntries.add(GuiOptions.GridEntry.actionPair());
         }

         for(SectionSpec sec : OptionsGridCatalog.sectionsForTab(persistedVideoTab)) {
            this.laidOutEntries.add(GuiOptions.GridEntry.section(sec.id, sec.title, String.valueOf(sec.options.length)));
            if(!Boolean.TRUE.equals(this.collapsedSections.get(sec.id))) {
               for(Options opt : sec.options) {
                  this.laidOutEntries.add(GuiOptions.GridEntry.videoCard(opt));
               }
            }
         }

         if(persistedVideoTab == 5) {
            this.laidOutEntries.add(GuiOptions.GridEntry.resetButton());
         }
      }

   }

   private String[] performanceProfiles() {
      return new String[]{ui("profile.0"), ui("profile.1"), ui("profile.2"), ui("profile.3")};
   }

   private void addPerformanceEntries(boolean searching) {
      PerformanceManager manager = mc.performance;
      if (!searching) {
         laidOutEntries.add(GridEntry.section("perf_manager", ui("perf.title"), ""));
         if (Boolean.TRUE.equals(collapsedSections.get("perf_manager"))) return;
      }
      laidOutEntries.add(GridEntry.performance("pm_profiles", ui("profiles"), ui("perf.info")));
      String test = manager.running() ? "perf.cancel" : "perf.start";
      String hint = mc.theWorld == null ? "perf.world" : manager.running() ? "perf.paused" : "perf.hint";
      laidOutEntries.add(GridEntry.performance("pm_test", ui(test), ui(hint)));
      addPerformanceResult("latest", manager.latest());
      addPerformanceResult("previous", manager.previous());
   }

   private void addPerformanceResult(String key, PerformanceManager.Result result) {
      if (result != null) {
         String title = ui("perf." + key) + " · " + ui("profile." + result.profile);
         laidOutEntries.add(GridEntry.performance("pm_" + key, title, result.summary));
      }
   }

   void applyPerformanceProfile(int index) {
      profileErrorUntil = mc.performance.select(game_settings_1, index) ? 0 : Minecraft.getSystemTime() + 6000L;
   }

   private void drawPerformanceRow(GridEntry e, int mouseX, int mouseY) {
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if (e.id.equals("pm_profiles")) {
         int active = mc.performance.profile(game_settings_1);
         int hover = hitSegment(e.x, e.y + 3, e.w, e.h - 6, 4, mouseX, mouseY);
         String[] profiles = performanceProfiles();
         WebOptionWidgets.drawButtonGroup(e.x, e.y + 3, e.w, e.h - 6, profiles, active, hover);
         if (hover >= 0) {
            String hint = hover == PerformanceManager.CUSTOM && !mc.performance.canRestore()
               ? "perf.custom" : "perf.desc." + hover;
            setClientTooltip(profiles[hover], ui(hint));
         }
         return;
      }
      float t = drawRowSurface(e, hovered, false);
      if (hovered) setClientTooltip(e.title, e.badge);
      if (e.id.equals("pm_test")) {
         boolean running = mc.performance.running();
         boolean enabled = running || mc.theWorld != null && mc.thePlayer != null;
         float button = Math.min(118, e.w * 0.38F);
         WebOptionWidgets.drawFittedLeft(e.badge, e.x + 8, e.y, e.w - button - 20, e.h, rowLabelColor(t), true);
         WebOptionWidgets.drawButton(e.x + e.w - button - 4, e.y + 5, button, e.h - 10,
            e.title, running ? LucideIcon.CLOSE : LucideIcon.PLAYER_PLAY, running, t, enabled, mouseX, mouseY, t);
      } else {
         WebOptionWidgets.drawFittedLeft(e.title, e.x + 8, e.y + 2, e.w - 16, 15,
            UiTheme.lerpArgb(UiTheme.TEXT_SECONDARY, 0xFF3B3545, t), true);
         WebOptionWidgets.drawFittedLeft(e.badge, e.x + 8, e.y + 17, e.w - 16, 18, rowLabelColor(t), true);
      }
   }

   private void clickPerformanceRow(GridEntry e, int mouseX, int mouseY) {
      if (e.id.equals("pm_profiles")) {
         int index = hitSegment(e.x, e.y + 3, e.w, e.h - 6, 4, mouseX, mouseY);
         if (index >= 0) {
            playClickSound();
            applyPerformanceProfile(index);
         }
      } else if (e.id.equals("pm_test")) {
         if (mc.performance.running()) {
            playClickSound();
            mc.performance.cancel();
         } else if (mc.theWorld != null && mc.thePlayer != null) {
            playClickSound();
            mc.performance.start(mc);
            mc.displayGuiScreen(null);
         }
      }
   }

   private boolean matches(String value) {
      return value.toLowerCase(Locale.ROOT).contains(searchQuery.trim().toLowerCase(Locale.ROOT));
   }

   private void drawEntries(int mouseX, int mouseY) {
      float rowH = Math.max(29, Math.round(36.0F * this.unit));
      float sectionH = (float)Math.round(30.0F * this.unit);
      float curY = (float)this.gridTop + 2.0F;

      for(int i = 0; i < this.laidOutEntries.size(); ++i) {
         GuiOptions.GridEntry e = (GuiOptions.GridEntry)this.laidOutEntries.get(i);
         e.x = (float)this.gridX;
         e.w = (float)this.gridW;
         if(e.isSectionHeader) {
            if(i > 0) {
               curY += (float)Math.round(16.0F * this.unit);
            }

            e.y = curY;
            e.h = sectionH;
            curY += sectionH;
         } else if (e.isPerformance()) {
            e.y = curY;
            e.h = Math.max(38, rowH);
            curY += e.h;
         } else if(e.isChatPreview) {
            e.y = curY;
            e.h = (float)Math.round(86.0F * this.unit);
            curY += e.h;
         } else if(e.isShaderBlocker) {
            e.y = curY;
            e.h = (float)Math.round(70.0F * this.unit);
            curY += e.h;
         } else if (e.isShaderRow || e.packEntry != null || e.isDefaultPack || e.soundCategory != null) {
            e.y = curY;
            e.h = e.isShaderRow ? 58 : e.soundCategory != null ? 40 : 52;
            curY += e.h;
         } else {
            e.y = curY;
            e.h = rowH;
            curY += rowH;
         }
      }

      this.gridTotalHeight = Math.max(0.0F, curY - (float)this.gridTop);
      scrollTarget = MathHelper.clamp_float(scrollTarget, 0, Math.max(0, gridTotalHeight - (gridBottom - gridTop)));
      gridScrollY = UiAnimation.smooth(gridScrollY, scrollTarget, 24);
      this.clampGridScroll();
      boolean inGrid = this.inGridViewport(mouseX, mouseY);
      int gMouseX = inGrid?mouseX:-9999;
      int gMouseY = inGrid?mouseY:-9999;
      WebOptionWidgets.pushScaledVerticalScissor((float)this.gridTop, (float)this.gridBottom, this.height);

      try {
         for(int i = 0; i < this.laidOutEntries.size(); ++i) {
            GuiOptions.GridEntry e = (GuiOptions.GridEntry)this.laidOutEntries.get(i);
            e.y -= this.gridScrollY;
            if(e.y + e.h >= (float)this.gridTop - 2.0F && e.y <= (float)this.gridBottom + 2.0F) {
               float rev = UiAnimation.clamp01(this.listReveal);
               float delay = Math.min(0.6F, (float)i * 0.02F);
               float rowT = UiAnimation.clamp01((rev - delay) / Math.max(1.0E-4F, 1.0F - delay));
               float baseX = e.x;
               e.x = baseX - (1.0F - rowT) * 26.0F;
               if (!e.isSectionHeader && RenderUtil.isHovered(e.x, e.y, e.w, e.h, gMouseX, gMouseY)) {
                  if (inspected == null || !inspected.id.equals(e.id)) {
                     detailTitle = null;
                     detailLines = null;
                  }
                  inspected = e;
               }
               if(e.isSectionHeader) {
                  boolean hov = inGrid && RenderUtil.isHovered(e.x, e.y, e.w, e.h, gMouseX, gMouseY);
                  this.drawSectionHeader(e, hov);
               } else if (e.isPerformance()) {
                  drawPerformanceRow(e, gMouseX, gMouseY);
               } else if(e.isActionPair) {
                  float hw = (e.w - 8.0F) * 0.5F;
                  boolean hOn = RenderUtil.isHovered(e.x, e.y, hw, e.h, gMouseX, gMouseY);
                  boolean hOff = RenderUtil.isHovered(e.x + hw + 8.0F, e.y, hw, e.h, gMouseX, gMouseY);
                  WebOptionWidgets.drawButton(e.x, e.y + 4.0F, hw, e.h - 8.0F, Lang.get("of.options.animation.allOn"), LucideIcon.CHECK, false, this.smoothHover("anim_on", hOn), true, gMouseX, gMouseY);
                  WebOptionWidgets.drawButton(e.x + hw + 8.0F, e.y + 4.0F, hw, e.h - 8.0F, Lang.get("of.options.animation.allOff"), LucideIcon.CLOSE, false, this.smoothHover("anim_off", hOff), true, gMouseX, gMouseY);
               } else if(e.isResetButton) {
                  boolean hov = RenderUtil.isHovered(e.x, e.y, e.w, e.h, gMouseX, gMouseY);
                  WebOptionWidgets.drawButton(e.x, e.y + 4.0F, e.w, e.h - 8.0F, I18n.format("of.options.other.reset", new Object[0]), LucideIcon.ROTATE_CCW, false, this.smoothHover("reset_btn", hov), true, gMouseX, gMouseY);
               } else if(e.isShaderBlocker) {
                  this.drawShaderBlockerCard(e, gMouseX, gMouseY);
               } else if(e.isShaderRow) {
                  this.drawShaderPackRow(e, gMouseX, gMouseY);
               } else if(e.isShaderActions) {
                  this.drawShaderActionBar(e, gMouseX, gMouseY);
               } else if(e.videoOption != null) {
                  this.drawVideoGridCard(e, gMouseX, gMouseY);
               } else if(e.clientItem != null) {
                  this.drawClientGridCard(e, gMouseX, gMouseY);
               } else if(e.keyBinding != null) {
                  this.drawKeybindGridCard(e, gMouseX, gMouseY);
               } else if(e.soundCategory != null) {
                  this.drawSoundCategoryCard(e, gMouseX, gMouseY);
               } else if(e.soundPreset >= 0) {
                  this.drawSoundPresetCard(e, gMouseX, gMouseY);
               } else if(e.soundToolId >= 0) {
                  this.drawSoundToolCard(e, gMouseX, gMouseY);
               } else if(e.skinItem != null) {
                  this.drawSkinGridCard(e, gMouseX, gMouseY);
               } else if(e.languageEntry != null) {
                  this.drawLanguageGridCard(e, gMouseX, gMouseY);
               } else if(e.packEntry == null && !e.isDefaultPack) {
                  if(e.isChatPreview) {
                     this.drawChatPreviewCard(e, gMouseX, gMouseY);
                  } else if(e.chatToolId >= 0) {
                     this.drawChatToolCard(e, gMouseX, gMouseY);
                  }
               } else {
                  this.drawPackGridCard(e, gMouseX, gMouseY);
               }

               if (studio.modified(game_settings_1, e)) {
                  GlassRenderer.drawCircle(e.x + 3, e.y + e.h / 2, 1.7F, UiTheme.accentSoftGlow());
               }
               e.x = baseX;
            }
         }
      } finally {
         GlassRenderer.popScissor();
      }

   }

   private float drawRowSurface(GuiOptions.GridEntry e, boolean hovered, boolean selected) {
      float t = UiAnimation.clamp01(this.smoothHover("row_" + e.id, hovered || selected));
      if(t > 0.01F) {
         // Full-width sharp row highlight: opaque white on the left fading to a translucent light
         // grey on the right, with labels switching to dark ink over it.
         int left = UiTheme.withAlpha(0xFFF7F7F7, Math.round(248.0F * t));
         int right = UiTheme.withAlpha(0xFFFFFFFF, Math.round(92.0F * t));
         GlassRenderer.drawRoundedGradientBoxHorizontal(e.x, e.y + 1.0F, e.w, e.h - 2.0F, 0.0F, left, right, 1.0F);
      }

      GlassRenderer.drawSeparator(e.x, e.y + e.h, e.x + e.w, e.y + e.h, 1.0F,
         UiTheme.lerpArgb(UiTheme.withAlpha(-1, 22), UiTheme.withAlpha(0xFF201C2A, 70), t));
      return t;
   }

   private int rowLabelColor(float t) {
      return UiTheme.lerpArgb(0xFFE7E9F2, 0xFF15131E, UiAnimation.clamp01(t));
   }

   private void drawChoiceStepper(float x, float y, float w, float h, String value, int index, int count, float hoverT) {
      float u = this.unit;
      float chev = Math.min(h, (float)Math.round(20.0F * u));
      float gap = (float)Math.round(7.0F * u);
      float right = x + w;
      boolean cycle = count > 1;
      InterFontUtil f = FontManager.uiSmall();
      float hot = UiAnimation.clamp01(hoverT);
      int cCol = cycle ? UiTheme.lerpArgb(0xFF64748B, 0xFF201C2A, hot) : -10193781;
      float rX = right - chev;
      float lX = rX - chev - gap;
      if(LucideIcon.CHEVRON_RIGHT.isAvailable()) {
         LucideIcon.CHEVRON_RIGHT.draw(rX + (chev - 11.0F) * 0.5F, y + (h - 11.0F) * 0.5F, 11.0F, cCol, false);
      }

      if(LucideIcon.CHEVRON_LEFT.isAvailable()) {
         LucideIcon.CHEVRON_LEFT.draw(lX + (chev - 11.0F) * 0.5F, y + (h - 11.0F) * 0.5F, 11.0F, cCol, false);
      }

      String counter = Math.max(0, index + 1) + " / " + count;
      float counterW = f != null?f.getStringWidth(counter):(float)this.fontRendererObj.getStringWidth(counter);
      float counterX = lX - gap - counterW;
      int counterCol = UiTheme.lerpArgb(0xFF94A3B8, 0xFF3B3545, hot);
      if(f != null) {
         f.drawStringWithShadow(counter, (double)counterX, (double)(y + (h - f.getFontHeight()) * 0.5F), counterCol);
      } else {
         this.fontRendererObj.drawStringWithShadow(counter, counterX, y + (h - 8.0F) * 0.5F, counterCol);
      }

      if(value != null && !value.isEmpty()) {
         float valW = f != null?f.getStringWidthFormatted(value):(float)this.fontRendererObj.getStringWidth(value);
         float valX = counterX - (float)Math.round(10.0F * u) - valW;
         int valueCol = UiTheme.lerpArgb(-1906448, 0xFF15131E, hot);
         if(f != null) {
            f.drawStringFormatted(value, (double)valX, (double)(y + (h - f.getFontHeight()) * 0.5F), valueCol, false);
         } else {
            this.fontRendererObj.drawStringWithShadow(value, valX, y + (h - 8.0F) * 0.5F, valueCol);
         }
      }

   }

   private int hitChoiceChevron(float x, float y, float w, float h, int mouseX, int mouseY) {
      float u = this.unit;
      float chev = Math.min(h, (float)Math.round(20.0F * u));
      float gap = (float)Math.round(7.0F * u);
      float rX = x + w - chev;
      float lX = rX - chev - gap;
      return RenderUtil.isHovered(rX, y, chev, h, mouseX, mouseY)?1:(RenderUtil.isHovered(lX, y, chev, h, mouseX, mouseY)?-1:0);
   }

   private void drawVideoGridCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      Options opt = e.videoOption;
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if(hovered) {
         this.setVideoTooltip(opt);
      }

      boolean popoverOpen = this.popoverVideoOption == opt;
      float rowT = this.drawRowSurface(e, hovered, popoverOpen);
      ControlKind kind = VideoOptionAdapter.controlKindFor(opt);
      String label = VideoOptionAdapter.getLabel(this.game_settings_1, opt);
      String valText = VideoOptionAdapter.getValueText(this.game_settings_1, opt);
      if(opt == Options.GUI_SCALE) {
         String[] choices = VideoOptionAdapter.getChoices(opt);
         int cur = Math.max(0, Math.min(choices.length - 1, VideoOptionAdapter.getChoiceIndex(this.game_settings_1, opt)));
         String value = cur >= 0 && cur < choices.length?choices[cur]:valText;
         float u = this.unit;
         float chev = (float)Math.round(18.0F * u);
         float right = e.x + e.w - (float)Math.round(9.0F * u);
         float valueRight = right - chev - (float)Math.round(8.0F * u);
         WebOptionWidgets.drawFittedLeft(label, e.x + 9.0F, e.y, e.w * 0.56F, e.h, this.rowLabelColor(rowT), true);
         WebOptionWidgets.drawFittedRight(value, e.x + e.w * 0.52F, e.y, valueRight, e.h, this.rowLabelColor(rowT), true);
         if(LucideIcon.CHEVRON_RIGHT.isAvailable()) {
            int cCol = UiTheme.lerpArgb(0xFF64748B, 0xFF201C2A, rowT);
            LucideIcon.CHEVRON_RIGHT.draw(right - chev, e.y + (e.h - 11.0F) * 0.5F, 11.0F, cCol, false);
         }

      } else if(kind == ControlKind.CELL_SLIDER) {
         float progress = opt.normalizeValue(this.game_settings_1.getOptionFloatValue(opt));
         WebOptionWidgets.drawCellSlider(e.x + 4.0F, e.y + 4.0F, e.w - 8.0F, e.h - 8.0F, label, valText, progress, this.smoothHover(e.id + "_ctl", hovered), rowT);
      } else if(kind == ControlKind.SWITCH) {
         float swW = 28.0F;
         float swH = 14.0F;
         float swX = e.x + e.w - 8.0F - swW;
         float swY = e.y + (e.h - swH) * 0.5F;
         boolean on = VideoOptionAdapter.isBooleanOn(this.game_settings_1, opt);
         WebOptionWidgets.drawFittedLeft(label, e.x + 9.0F, e.y, Math.max(20.0F, swX - e.x - 14.0F), e.h, this.rowLabelColor(rowT), true);
         WebOptionWidgets.drawSwitch(swX, swY, swW, swH, this.smoothSwitch(e.id, on), this.smoothHover(e.id + "_sw", hovered));
      } else {
         float leftRatio = kind == ControlKind.BUTTON_GROUP?0.39F:(kind == ControlKind.SLIDER_STEPPER?0.36F:0.44F);
         float leftW = Math.max(40.0F, e.w * leftRatio);
         WebOptionWidgets.drawFittedLeft(label, e.x + 8.0F, e.y, leftW, e.h, this.rowLabelColor(rowT), true);
         float ctrlX = e.x + leftW + 8.0F;
         float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
         float ctrlH = 19.0F;
         float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
         if(kind == ControlKind.SLIDER_STEPPER) {
            float stepW = Math.min(84.0F, ctrlW * 0.52F);
            float slW = Math.max(28.0F, ctrlW - stepW - 6.0F);
            float progress = opt.normalizeValue(this.game_settings_1.getOptionFloatValue(opt));
            WebOptionWidgets.drawSlider(ctrlX, ctrlY, slW, ctrlH, progress, (String)null, this.smoothHover(e.id + "_sl", RenderUtil.isHovered(ctrlX, ctrlY, slW, ctrlH, mouseX, mouseY)), rowT);
            float stX = ctrlX + slW + 6.0F;
            float bZone = Math.min(18.0F, stepW * 0.29F);
            String shortVal = Math.round(opt.normalizeValue(this.game_settings_1.getOptionFloatValue(opt)) * 100.0F) + "%";
            WebOptionWidgets.drawNumberStepper(stX, ctrlY, stepW, ctrlH, shortVal, VideoOptionAdapter.canStepDec(this.game_settings_1, opt), VideoOptionAdapter.canStepInc(this.game_settings_1, opt), this.smoothHover(e.id + "_dec", RenderUtil.isHovered(stX, ctrlY, bZone, ctrlH, mouseX, mouseY)), this.smoothHover(e.id + "_inc", RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, ctrlH, mouseX, mouseY)), rowT);
         } else if(kind == ControlKind.BUTTON_GROUP) {
            String[] choices = VideoOptionAdapter.getChoices(opt);
            int cur = VideoOptionAdapter.getChoiceIndex(this.game_settings_1, opt);
            String grpVal = cur >= 0 && cur < choices.length?choices[cur]:"";
            this.drawChoiceStepper(ctrlX, ctrlY, ctrlW, ctrlH, grpVal, cur, choices.length, this.smoothHover(e.id + "_grp", hovered));
         } else if(kind == ControlKind.NUMBER_STEPPER) {
            float bZone = Math.min(22.0F, ctrlW * 0.28F);
            WebOptionWidgets.drawNumberStepper(ctrlX, ctrlY, ctrlW, ctrlH, valText, VideoOptionAdapter.canStepDec(this.game_settings_1, opt), VideoOptionAdapter.canStepInc(this.game_settings_1, opt), this.smoothHover(e.id + "_dec", RenderUtil.isHovered(ctrlX, ctrlY, bZone, ctrlH, mouseX, mouseY)), this.smoothHover(e.id + "_inc", RenderUtil.isHovered(ctrlX + ctrlW - bZone, ctrlY, bZone, ctrlH, mouseX, mouseY)), rowT);
         } else if(kind == ControlKind.SLIDER) {
            float progress = opt.normalizeValue(this.game_settings_1.getOptionFloatValue(opt));
            WebOptionWidgets.drawSlider(ctrlX, ctrlY, ctrlW, ctrlH, progress, valText, this.smoothHover(e.id + "_sl", RenderUtil.isHovered(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY)), rowT);
         } else {
            boolean searchable = kind == ControlKind.COMBOBOX;
            WebOptionWidgets.drawDropdownTrigger(ctrlX, ctrlY, ctrlW, ctrlH, valText, popoverOpen, searchable, this.smoothHover(e.id + "_dd", RenderUtil.isHovered(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY)), rowT);
         }

      }
   }

   private void drawClientGridCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      ClientItem item = e.clientItem;
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if(hovered && item.description != null && !item.description.isEmpty()) {
         this.setClientTooltip(item.label, item.description);
      }

      boolean popoverOpen = this.popoverClientItem == item;
      float rowT = this.drawRowSurface(e, hovered, popoverOpen);
      if(item.kind != ItemKind.SWITCH && item.kind != ItemKind.RAINBOW_ACCENT) {
         float leftRatio = item.kind == ItemKind.BUTTON_GROUP?0.34F:(item.kind == ItemKind.SLIDER_STEPPER?0.38F:0.46F);
         float leftW = Math.max(36.0F, e.w * leftRatio);
         WebOptionWidgets.drawFittedLeft(item.label, e.x + 8.0F, e.y, leftW, e.h, this.rowLabelColor(rowT), true);
         float ctrlX = e.x + leftW + 8.0F;
         float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
         float ctrlH = 19.0F;
         float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
         if(item.kind == ItemKind.SLIDER_STEPPER) {
            float stepW = Math.min(84.0F, ctrlW * 0.52F);
            float slW = Math.max(28.0F, ctrlW - stepW - 6.0F);
            float p = ClientSettingsCatalog.getDoubleProgress(item);
            WebOptionWidgets.drawSlider(ctrlX, ctrlY, slW, ctrlH, p, (String)null, this.smoothHover(e.id + "_sl", RenderUtil.isHovered(ctrlX, ctrlY, slW, ctrlH, mouseX, mouseY)), rowT);
            float stX = ctrlX + slW + 6.0F;
            float bZone = Math.min(18.0F, stepW * 0.29F);
            WebOptionWidgets.drawNumberStepper(stX, ctrlY, stepW, ctrlH, ClientSettingsCatalog.formatDouble(item), ClientSettingsCatalog.canStepDec(item), ClientSettingsCatalog.canStepInc(item), this.smoothHover(e.id + "_dec", RenderUtil.isHovered(stX, ctrlY, bZone, ctrlH, mouseX, mouseY)), this.smoothHover(e.id + "_inc", RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, ctrlH, mouseX, mouseY)), rowT);
         } else if(item.kind == ItemKind.NUMBER_STEPPER) {
            float bZone = Math.min(22.0F, ctrlW * 0.28F);
            WebOptionWidgets.drawNumberStepper(ctrlX, ctrlY, ctrlW, ctrlH, ClientSettingsCatalog.formatDouble(item), ClientSettingsCatalog.canStepDec(item), ClientSettingsCatalog.canStepInc(item), this.smoothHover(e.id + "_dec", RenderUtil.isHovered(ctrlX, ctrlY, bZone, ctrlH, mouseX, mouseY)), this.smoothHover(e.id + "_inc", RenderUtil.isHovered(ctrlX + ctrlW - bZone, ctrlY, bZone, ctrlH, mouseX, mouseY)), rowT);
         } else if(item.kind == ItemKind.BUTTON_GROUP) {
            String[] choices = ClientSettingsCatalog.getChoices(item);
            int cur = ClientSettingsCatalog.getChoiceIndex(item);
            String grpVal = cur >= 0 && cur < choices.length?choices[cur]:"";
            this.drawChoiceStepper(ctrlX, ctrlY, ctrlW, ctrlH, grpVal, cur, choices.length, this.smoothHover(e.id + "_grp", hovered));
         } else {
            String[] choices = ClientSettingsCatalog.getChoices(item);
            int cur = ClientSettingsCatalog.getChoiceIndex(item);
            String valText = cur >= 0 && cur < choices.length?choices[cur]:"";
            WebOptionWidgets.drawDropdownTrigger(ctrlX, ctrlY, ctrlW, ctrlH, valText, popoverOpen, false, this.smoothHover(e.id + "_dd", RenderUtil.isHovered(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY)), rowT);
         }

      } else {
         float swW = 28.0F;
         float swH = 14.0F;
         float swX = e.x + e.w - 8.0F - swW;
         float swY = e.y + (e.h - swH) * 0.5F;
         boolean on = ClientSettingsCatalog.isBooleanOn(item);
         WebOptionWidgets.drawFittedLeft(item.label, e.x + 9.0F, e.y, Math.max(20.0F, swX - e.x - 14.0F), e.h, this.rowLabelColor(rowT), true);
         WebOptionWidgets.drawSwitch(swX, swY, swW, swH, this.smoothSwitch(e.id, on), this.smoothHover(e.id + "_sw", hovered));
      }
   }

   private void drawKeybindGridCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      KeyBinding kb = e.keyBinding;
      boolean listening = this.activeKeybindListen == kb;
      boolean conflict = !listening && ControlsViewHelper.hasConflict(this.game_settings_1, kb);
      boolean modified = kb.getKeyCode() != kb.getKeyCodeDefault();
      boolean bound = kb.getKeyCode() != 0;
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      String actionName = I18n.format(kb.getKeyDescription(), new Object[0]);
      if(hovered) {
         if(conflict) {
            List<String> others = ControlsViewHelper.getConflictNames(this.game_settings_1, kb);
            this.setClientTooltip(actionName, "Conflicts with: " + String.join(", ", others) + "!");
         } else {
            this.setClientTooltip(actionName, "Default: " + GameSettings.getKeyDisplayString(kb.getKeyCodeDefault()) + "  •  Click key to rebind");
         }
      }

      float rowT = this.drawRowSurface(e, hovered, listening);
      if(conflict) {
         GlassRenderer.drawRoundedOutline(e.x, e.y, e.w, e.h, 0.0F, 1.0F, UiTheme.withAlpha(-1096636, 130));
      }

      float leftW = Math.max(40.0F, e.w * 0.44F);
      float labelX = e.x + 9.0F;
      if(conflict) {
         GlassRenderer.drawCircle(labelX + 2.5F, e.y + e.h * 0.5F, 2.5F, -1096636);
         labelX += 8.0F;
         leftW = Math.max(32.0F, leftW - 8.0F);
      }

      WebOptionWidgets.drawFittedLeft(actionName, labelX, e.y, leftW, e.h,
         conflict ? UiTheme.lerpArgb(-79158, 0xFF8E1B2B, rowT) : this.rowLabelColor(rowT), true);
      float ctrlX = e.x + Math.max(44.0F, e.w * 0.44F) + 6.0F;
      float rightEdge = e.x + e.w - 6.0F;
      float btnSize = 18.0F;
      float ctrlY = e.y + (e.h - btnSize) * 0.5F;
      float rstX = rightEdge - btnSize;
      float unbindX = rstX - 4.0F - btnSize;
      float keyW = Math.max(38.0F, unbindX - 4.0F - ctrlX);
      String keyLabel = listening?"> Key... <":(bound?GameSettings.getKeyDisplayString(kb.getKeyCode()):"NONE");
      boolean keyHov = RenderUtil.isHovered(ctrlX, ctrlY, keyW, btnSize, mouseX, mouseY);
      WebOptionWidgets.drawButton(ctrlX, ctrlY, keyW, btnSize, keyLabel, (LucideIcon)null, listening, this.smoothHover(e.id + "_key", keyHov), true, mouseX, mouseY, rowT);
      boolean clrHov = RenderUtil.isHovered(unbindX, ctrlY, btnSize, btnSize, mouseX, mouseY);
      WebOptionWidgets.drawButton(unbindX, ctrlY, btnSize, btnSize, "", LucideIcon.CLOSE, false, this.smoothHover(e.id + "_clr", clrHov), bound, mouseX, mouseY, rowT);
      boolean rstHov = RenderUtil.isHovered(rstX, ctrlY, btnSize, btnSize, mouseX, mouseY);
      WebOptionWidgets.drawButton(rstX, ctrlY, btnSize, btnSize, "", LucideIcon.ROTATE_CCW, false, this.smoothHover(e.id + "_rst", rstHov), modified, mouseX, mouseY, rowT);
   }

   private void drawSoundCategoryCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      SoundCategory cat = e.soundCategory;
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      float vol = this.game_settings_1.getSoundLevel(cat);
      String label = SoundsViewHelper.categoryDisplayName(cat);
      String valText = SoundsViewHelper.formatVolume(this.game_settings_1, cat);
      if(hovered) {
         this.setClientTooltip(label, "Volume: " + valText + "  •  Click speaker pill to mute/unmute quickly.");
      }

      float rowT = this.drawRowSurface(e, hovered, false);
      float padX = 8.0F;
      float rowH = 16.0F;
      float ctrlY = e.y + e.h - rowH - 3.0F;
      float muteBtnW = 34.0F;
      float muteBtnX = e.x + e.w - padX - muteBtnW;
      WebOptionWidgets.drawFittedLeft(label, e.x + padX, e.y + 3.0F, Math.max(40.0F, muteBtnX - e.x - padX - 6.0F), 13.0F, this.rowLabelColor(rowT), true);
      RenderUtil.isHovered(muteBtnX, e.y + 3.0F, muteBtnW, 13.0F, mouseX, mouseY);
      boolean isMuted = vol <= 0.001F;
      int muteFill = UiTheme.lerpArgb(UiTheme.withAlpha(-1, 16), UiTheme.withAlpha(0xFF000000, 16), rowT);
      int muteBorder = UiTheme.lerpArgb(UiTheme.withAlpha(isMuted?-1096636:-1, isMuted?120:30),
         UiTheme.withAlpha(isMuted?0xFFB91C2C:0xFF15131E, isMuted?120:46), rowT);
      GlassRenderer.drawRoundedBox(muteBtnX, e.y + 3.0F, muteBtnW, 13.0F, 0.0F, muteFill, muteBorder, 1.0F);
      WebOptionWidgets.drawFittedCentered(valText, muteBtnX, e.y + 3.0F, muteBtnW, 13.0F,
         isMuted ? UiTheme.lerpArgb(-79158, 0xFF8E1B2B, rowT) : UiTheme.lerpArgb(-460036, 0xFF15131E, rowT), true);
      float stepW = Math.min(82.0F, e.w * 0.36F);
      float sliderW = Math.max(36.0F, e.w - padX * 2.0F - stepW - 8.0F);
      WebOptionWidgets.drawSlider(e.x + padX, ctrlY, sliderW, rowH, vol, (String)null, this.smoothHover(e.id + "_sl", RenderUtil.isHovered(e.x + padX, ctrlY, sliderW, rowH, mouseX, mouseY)), rowT);
      float stX = e.x + padX + sliderW + 8.0F;
      float bZone = Math.min(18.0F, stepW * 0.29F);
      WebOptionWidgets.drawNumberStepper(stX, ctrlY, stepW, rowH, Math.round(vol * 100.0F) + "%", vol > 0.001F, vol < 0.999F, this.smoothHover(e.id + "_dec", RenderUtil.isHovered(stX, ctrlY, bZone, rowH, mouseX, mouseY)), this.smoothHover(e.id + "_inc", RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, rowH, mouseX, mouseY)), rowT);
   }

   private void drawSoundPresetCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if(hovered && e.badge != null && !e.badge.isEmpty()) {
         this.setClientTooltip(e.title, e.badge);
      }

      float rowT = this.drawRowSurface(e, hovered, false);
      float btnW = 54.0F;
      float btnH = 18.0F;
      float btnX = e.x + e.w - 8.0F - btnW;
      float btnY = e.y + (e.h - btnH) * 0.5F;
      float textW = Math.max(40.0F, btnX - e.x - 14.0F);
      WebOptionWidgets.drawFittedLeft(e.title, e.x + 9.0F, e.y + 4.0F, textW, 14.0F, this.rowLabelColor(rowT), true);
      WebOptionWidgets.drawFittedLeft(e.badge, e.x + 9.0F, e.y + 19.0F, textW, 14.0F,
         UiTheme.lerpArgb(-7035976, 0xFF3B3545, rowT), true);
      WebOptionWidgets.drawButton(btnX, btnY, btnW, btnH, "Apply", LucideIcon.CHECK, false, this.smoothHover(e.id + "_apply", RenderUtil.isHovered(btnX, btnY, btnW, btnH, mouseX, mouseY)), true, mouseX, mouseY, rowT);
   }

   private void drawSoundToolCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if(hovered && e.badge != null && !e.badge.isEmpty()) {
         this.setClientTooltip(e.title, e.badge);
      }

      LucideIcon icon = e.soundToolId == 0?LucideIcon.PLAYER_PLAY:(e.soundToolId == 1?LucideIcon.CLOSE:LucideIcon.REFRESH_CW);
      WebOptionWidgets.drawButton(e.x, e.y, e.w, e.h, e.title, icon, false, this.smoothHover(e.id, hovered), true, mouseX, mouseY);
   }

   private void drawSkinGridCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      SkinItem item = e.skinItem;
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if(hovered) {
         if(item.modelPart != null) {
            this.hoveredSkinPart = item.modelPart;
         }

         if(item.description != null && !item.description.isEmpty()) {
            this.setClientTooltip(item.label, item.description);
         }
      }

      if(item.kind == SkinItemKind.CAPE_ACTIONS) {
         float hw = (e.w - 6.0F) * 0.5F;
         boolean h0 = RenderUtil.isHovered(e.x, e.y, hw, e.h, mouseX, mouseY);
         boolean h1 = RenderUtil.isHovered(e.x + hw + 6.0F, e.y, hw, e.h, mouseX, mouseY);
         WebOptionWidgets.drawButton(e.x, e.y, hw, e.h, "Capes Folder", LucideIcon.FOLDER, false, this.smoothHover(e.id + "_dir", h0), true, mouseX, mouseY);
         WebOptionWidgets.drawButton(e.x + hw + 6.0F, e.y, hw, e.h, "OptiFine Cape...", LucideIcon.EXTERNAL_LINK, false, this.smoothHover(e.id + "_of", h1), true, mouseX, mouseY);
      } else {
         boolean popoverOpen = this.popoverSkinItem == item;
         float rowT = this.drawRowSurface(e, hovered, popoverOpen);
         if(item.kind != SkinItemKind.MODEL_PART && item.kind != SkinItemKind.SHOW_CAPES_OPT && item.kind != SkinItemKind.CAPE_TOGGLE && item.kind != SkinItemKind.CAPE_PHYSICS_TOGGLE && item.kind != SkinItemKind.AUTO_SPIN_SWITCH) {
            if(item.kind == SkinItemKind.CAPE_CLIENT_SETTING && item.clientSetting != null) {
               ClientItem ci = new ClientItem(item.id, item.label, item.description, item.clientKind, item.clientSetting, (CustomClientColor)null);
               float leftRatio = ci.kind == ItemKind.BUTTON_GROUP?0.36F:0.4F;
               float leftW = Math.max(36.0F, e.w * leftRatio);
               WebOptionWidgets.drawFittedLeft(item.label, e.x + 8.0F, e.y, leftW, e.h, this.rowLabelColor(rowT), true);
               float ctrlX = e.x + leftW + 8.0F;
               float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
               float ctrlH = 19.0F;
               float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
               if(ci.kind == ItemKind.SLIDER_STEPPER) {
                  float stepW = Math.min(54.0F, ctrlW * 0.44F);
                  float slW = Math.max(24.0F, ctrlW - stepW - 6.0F);
                  WebOptionWidgets.drawSlider(ctrlX, ctrlY, slW, ctrlH, ClientSettingsCatalog.getDoubleProgress(ci), (String)null, this.smoothHover(e.id + "_sl", RenderUtil.isHovered(ctrlX, ctrlY, slW, ctrlH, mouseX, mouseY)), rowT);
                  float stX = ctrlX + slW + 6.0F;
                  float bZone = Math.min(18.0F, stepW * 0.29F);
                  WebOptionWidgets.drawNumberStepper(stX, ctrlY, stepW, ctrlH, ClientSettingsCatalog.formatDouble(ci), ClientSettingsCatalog.canStepDec(ci), ClientSettingsCatalog.canStepInc(ci), this.smoothHover(e.id + "_dec", RenderUtil.isHovered(stX, ctrlY, bZone, ctrlH, mouseX, mouseY)), this.smoothHover(e.id + "_inc", RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, ctrlH, mouseX, mouseY)), rowT);
               } else {
                  String[] choices = ClientSettingsCatalog.getChoices(ci);
                  int cur = ClientSettingsCatalog.getChoiceIndex(ci);
                  String grpVal = cur >= 0 && cur < choices.length?choices[cur]:"";
                  this.drawChoiceStepper(ctrlX, ctrlY, ctrlW, ctrlH, grpVal, cur, choices.length, this.smoothHover(e.id + "_grp", hovered));
               }

            } else {
               float leftW = Math.max(36.0F, e.w * 0.39F);
               WebOptionWidgets.drawFittedLeft(item.label, e.x + 8.0F, e.y, leftW, e.h, this.rowLabelColor(rowT), true);
               float ctrlX = e.x + leftW + 8.0F;
               float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
               float ctrlH = 19.0F;
               float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
               if(item.kind != SkinItemKind.CAPE_TYPE_GROUP && item.kind != SkinItemKind.ARM_STYLE_GROUP && item.kind != SkinItemKind.POSE_GROUP) {
                  String valText = item.kind == SkinItemKind.SKIN_USER_DROPDOWN?(!this.skinPreviewUser.isEmpty()?this.skinPreviewUser:"Steve"):(item.clientSetting instanceof StringValue?((StringValue)item.clientSetting).getSelectedValue():"None");
                  WebOptionWidgets.drawDropdownTrigger(ctrlX, ctrlY, ctrlW, ctrlH, valText != null?valText:"", popoverOpen, item.kind == SkinItemKind.CAPE_DESIGN_COMBO, this.smoothHover(e.id + "_dd", RenderUtil.isHovered(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY)), rowT);
               } else {
                  String[] choices;
                  int cur;
                  if(item.kind == SkinItemKind.ARM_STYLE_GROUP) {
                     choices = new String[]{"Classic", "Slim"};
                     cur = this.skinSlimArms?1:0;
                  } else if(item.kind == SkinItemKind.POSE_GROUP) {
                     choices = new String[]{"Idle", "Walk", "Sneak", "Wave"};
                     cur = this.skinPoseMode;
                  } else {
                     ClientItem ci = new ClientItem(item.id, item.label, item.description, ItemKind.BUTTON_GROUP, item.clientSetting, (CustomClientColor)null);
                     choices = ClientSettingsCatalog.getChoices(ci);
                     cur = ClientSettingsCatalog.getChoiceIndex(ci);
                  }

                  String grpVal = cur >= 0 && cur < choices.length?choices[cur]:"";
                  this.drawChoiceStepper(ctrlX, ctrlY, ctrlW, ctrlH, grpVal, cur, choices.length, this.smoothHover(e.id + "_grp", hovered));
               }

            }
         } else {
            boolean on;
            if(item.kind == SkinItemKind.MODEL_PART) {
               on = this.game_settings_1.getModelParts().contains(item.modelPart);
            } else if(item.kind == SkinItemKind.SHOW_CAPES_OPT) {
               on = this.game_settings_1.ofShowCapes;
            } else if(item.kind == SkinItemKind.CAPE_TOGGLE) {
               CustomCape cc = ClientManagers.moduleManager != null?ClientManagers.moduleManager.customCape:null;
               on = cc != null && cc.isToggled();
            } else if(item.kind == SkinItemKind.CAPE_PHYSICS_TOGGLE) {
               CustomCape cc = ClientManagers.moduleManager != null?ClientManagers.moduleManager.customCape:null;
               on = cc != null && cc.capePhysics.getValue();
            } else {
               on = this.skinAutoSpin;
            }

            float swW = 28.0F;
            float swH = 14.0F;
            float swX = e.x + e.w - 8.0F - swW;
            float swY = e.y + (e.h - swH) * 0.5F;
            WebOptionWidgets.drawFittedLeft(item.label, e.x + 9.0F, e.y, Math.max(20.0F, swX - e.x - 14.0F), e.h, this.rowLabelColor(rowT), true);
            WebOptionWidgets.drawSwitch(swX, swY, swW, swH, this.smoothSwitch(e.id, on), this.smoothHover(e.id + "_sw", hovered));
         }
      }
   }

   private void drawShaderBlockerCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      GlassRenderer.drawRoundedBox(e.x, e.y, e.w, e.h, 8.0F, UiTheme.withAlpha(-1096636, 34), UiTheme.withAlpha(-1096636, 135), 1.0F);
      InterFontUtil font = FontManager.uiSmall();
      if(font != null) {
         List<String> lines = FontManager.uiWrap(font, e.title, e.w - 18.0F);

         for(int i = 0; i < Math.min(2, lines.size()); ++i) {
            font.drawStringWithShadow((String)lines.get(i), (double)(e.x + 9.0F), (double)(e.y + 8.0F + (float)(i * 12)), -460036);
         }
      }

      float bw = Math.min(180.0F, e.w - 18.0F);
      float bx = e.x + 9.0F;
      float by = e.y + e.h - 24.0F;
      boolean hov = RenderUtil.isHovered(bx, by, bw, 18.0F, mouseX, mouseY);
      WebOptionWidgets.drawButton(bx, by, bw, 18.0F, "Disable Conflict", LucideIcon.TOOL, true, this.smoothHover("shader_fix", hov), true, mouseX, mouseY);
   }

   private void drawShaderPackRow(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      boolean sel = e.shaderIndex == this.shaderSelectedIndex;
      boolean hov = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      float rowT = this.drawRowSurface(e, hov, sel);
      studio.shaderRow(this, e, sel, String.valueOf(shaderPackNames.get(e.shaderIndex)), rowT);
   }

   private void drawShaderActionBar(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      float gap = 6.0F;
      float bw = (e.w - gap * 2.0F) / 3.0F;
      boolean optEnabled = Config.isShaderPackLoaded();
      WebOptionWidgets.drawButton(e.x, e.y, bw, e.h, Lang.get("of.options.shaders.shadersFolder"), LucideIcon.FOLDER, false, this.smoothHover("sh_dir", RenderUtil.isHovered(e.x, e.y, bw, e.h, mouseX, mouseY)), true, mouseX, mouseY);
      WebOptionWidgets.drawButton(e.x + bw + gap, e.y, bw, e.h, Lang.get("of.options.shaders.shaderOptions"), LucideIcon.SLIDERS_HORIZONTAL, false, this.smoothHover("sh_opt", RenderUtil.isHovered(e.x + bw + gap, e.y, bw, e.h, mouseX, mouseY)), optEnabled, mouseX, mouseY);
      WebOptionWidgets.drawButton(e.x + (bw + gap) * 2.0F, e.y, bw, e.h, "Shaders Screen...", LucideIcon.EXTERNAL_LINK, false, this.smoothHover("sh_full", RenderUtil.isHovered(e.x + (bw + gap) * 2.0F, e.y, bw, e.h, mouseX, mouseY)), true, mouseX, mouseY);
   }

   private void drawLanguageGridCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      Language lang = e.languageEntry;
      Language cur = this.mc.getLanguageManager() != null?this.mc.getLanguageManager().getCurrentLanguage():null;
      boolean selected = cur != null && lang.getLanguageCode().equals(cur.getLanguageCode());
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if(hovered) {
         this.setClientTooltip(lang.toString(), "Code: " + lang.getLanguageCode() + (lang.isBidirectional()?"  •  RTL":""));
      }

      float rowT = this.drawRowSurface(e, hovered, selected);
      float badgeW = 44.0F;
      float badgeX = e.x + e.w - 8.0F - badgeW;
      String nameStr = lang.toString();
      studio.flag(this.mc, lang, (int)e.x + 8, (int)(e.y + e.h / 2 - 6));
      LucideIcon.STAR.drawCentered(badgeX - 14, e.y + e.h / 2, 12, studio.favorite(lang) ? 0xFFFFD275 : 0xFFB7BDCD);
      float textMaxW = Math.max(40.0F, badgeX - e.x - 58.0F);
      if(LanguageViewHelper.canSafeUseInterFont(nameStr)) {
         WebOptionWidgets.drawFittedLeft(nameStr, e.x + 31.0F, e.y, textMaxW, e.h, this.rowLabelColor(rowT), true);
      } else {
         boolean prevBidi = this.fontRendererObj.getBidiFlag();
         this.fontRendererObj.setBidiFlag(lang.isBidirectional());
         String fit = this.fontRendererObj.trimStringToWidth(nameStr, Math.round(textMaxW));
         this.fontRendererObj.drawStringWithShadow(fit, e.x + 31.0F, e.y + (e.h - 8.0F) * 0.5F, this.rowLabelColor(rowT));
         this.fontRendererObj.setBidiFlag(prevBidi);
      }

      float badgeY = e.y + (e.h - 15.0F) * 0.5F;
      int badgeFill = UiTheme.lerpArgb(UiTheme.withAlpha(-1, 16), UiTheme.withAlpha(-15396066, 46), rowT);
      int badgeBorder = UiTheme.lerpArgb(UiTheme.withAlpha(-1, 34), UiTheme.withAlpha(-15396066, 90), rowT);
      GlassRenderer.drawRoundedBox(badgeX, badgeY, badgeW, 15.0F, 0.0F, badgeFill, badgeBorder, 1.0F);
      WebOptionWidgets.drawFittedCentered(lang.getLanguageCode().toUpperCase(Locale.ROOT), badgeX + 2.0F, badgeY, badgeW - 4.0F, 15.0F,
         UiTheme.lerpArgb(0xFFF4F5FC, 0xFF15131E, rowT), true);
   }

   private void drawPackGridCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      float rowT = this.drawRowSurface(e, hovered, false);
      int iconSize = 38;
      float iconX = e.x + 6.0F;
      float iconY = e.y + (e.h - (float)iconSize) * 0.5F;
      GlStateManager.enableTexture2D();
      GlStateManager.enableBlend();
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      if(e.isDefaultPack) {
         this.packsHelper.bindDefaultIcon(this.mc);
      } else {
         e.packEntry.bindTexturePackIcon(this.mc.getTextureManager());
      }

      Gui.drawModalRectWithCustomSizedTexture(Math.round(iconX), Math.round(iconY), 0.0F, 0.0F, iconSize, iconSize, (float)iconSize, (float)iconSize);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlassRenderer.drawRoundedOutline(iconX, iconY, (float)iconSize, (float)iconSize, 4.0F, 0.9F, UiTheme.withAlpha(-1, 45));
      String title = e.isDefaultPack?"Default":e.packEntry.getResourcePackName();
      String rawDesc = e.isDefaultPack?this.packsHelper.getDefaultDescription(this.mc):e.packEntry.getTexturePackDescription();
      String cleanDesc = ResourcePacksViewHelper.stripFormatting(rawDesc);
      int fmt = e.isDefaultPack?1:e.packEntry.getPackFormat();
      boolean incompat = fmt != 1;
      if(hovered) {
         String tip = cleanDesc;
         if(incompat) {
            tip = cleanDesc + " (Pack format " + fmt + " - made for another version!)";
         }

         this.setClientTooltip(title, tip);
      }

      float btnSize = 20.0F;
      float btnY = e.y + (e.h - btnSize) * 0.5F;
      float controlsLeft;
      if(e.isDefaultPack) {
         controlsLeft = e.x + e.w - 64.0F;
         GlassRenderer.drawRoundedBox(controlsLeft, btnY + 2.0F, 56.0F, 16.0F, 0.0F,
            UiTheme.lerpArgb(UiTheme.withAlpha(-1, 16), UiTheme.withAlpha(0xFF000000, 16), rowT),
            UiTheme.lerpArgb(UiTheme.withAlpha(-1, 30), UiTheme.withAlpha(0xFF15131E, 46), rowT), 1.0F);
         WebOptionWidgets.drawFittedCentered("Base", controlsLeft, btnY + 2.0F, 56.0F, 16.0F,
            UiTheme.lerpArgb(-1906448, 0xFF15131E, rowT), true);
      } else if(e.packActiveSide) {
         int totalActive = this.packsHelper.getSelectedPacks().size();
         boolean canUp = e.packIndex > 0;
         boolean canDown = e.packIndex < totalActive - 1;
         float remX = e.x + e.w - 8.0F - btnSize;
         float dnX = remX - 4.0F - btnSize;
         float upX = dnX - 4.0F - btnSize;
         controlsLeft = upX - 8.0F;
         WebOptionWidgets.drawButton(upX, btnY, btnSize, btnSize, "", LucideIcon.ARROW_UP, false, this.smoothHover(e.id + "_up", RenderUtil.isHovered(upX, btnY, btnSize, btnSize, mouseX, mouseY)), canUp, mouseX, mouseY, rowT);
         WebOptionWidgets.drawButton(dnX, btnY, btnSize, btnSize, "", LucideIcon.ARROW_DOWN, false, this.smoothHover(e.id + "_dn", RenderUtil.isHovered(dnX, btnY, btnSize, btnSize, mouseX, mouseY)), canDown, mouseX, mouseY, rowT);
         WebOptionWidgets.drawButton(remX, btnY, btnSize, btnSize, "", LucideIcon.CLOSE, false, this.smoothHover(e.id + "_rm", RenderUtil.isHovered(remX, btnY, btnSize, btnSize, mouseX, mouseY)), true, mouseX, mouseY, rowT);
      } else {
         float addW = 46.0F;
         float topW = 42.0F;
         float addX = e.x + e.w - 8.0F - addW;
         float topX = addX - 4.0F - topW;
         controlsLeft = topX - 8.0F;
         WebOptionWidgets.drawButton(topX, btnY, topW, btnSize, "Top", LucideIcon.ARROW_UP, false, this.smoothHover(e.id + "_top", RenderUtil.isHovered(topX, btnY, topW, btnSize, mouseX, mouseY)), true, mouseX, mouseY, rowT);
         WebOptionWidgets.drawButton(addX, btnY, addW, btnSize, "Add", LucideIcon.PLUS, true, this.smoothHover(e.id + "_add", RenderUtil.isHovered(addX, btnY, addW, btnSize, mouseX, mouseY)), true, mouseX, mouseY, rowT);
      }

      float textX = iconX + (float)iconSize + 9.0F;
      float textW = Math.max(40.0F, controlsLeft - textX);
      WebOptionWidgets.drawFittedLeft(title, textX, e.y + 10, textW, 14, incompat ? 0xFFFFCE90 : this.rowLabelColor(rowT), true);
      WebOptionWidgets.drawFittedLeft(incompat ? ui("incompatible") : cleanDesc, textX, e.y + 26, textW, 14,
         incompat ? UiTheme.lerpArgb(0xFFFFCE90, 0xFF8A4A14, rowT) : UiTheme.lerpArgb(0xFFCCD0DC, 0xFF3B3545, rowT), true);
   }

   private void drawChatPreviewCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      float rowT = this.drawRowSurface(e, hovered, false);
      float btnW = 104.0F;
      float btnH = 15.0F;
      float btnX = e.x + e.w - 8.0F - btnW;
      float btnY = e.y + 4.0F;
      WebOptionWidgets.drawFittedLeft("Live HUD Simulation", e.x + 8.0F, e.y + 4.0F, Math.max(40.0F, btnX - e.x - 14.0F), 15.0F, this.rowLabelColor(rowT), true);
      WebOptionWidgets.drawButtonGroup(btnX, btnY, btnW, btnH, new String[]{"Focused", "Idle"}, this.chatPreviewFocused?0:1, this.hitSegment(btnX, btnY, btnW, btnH, 2, mouseX, mouseY), rowT);
      ChatViewHelper.drawLiveChatPreview(e.x, e.y, e.w, e.h, this.game_settings_1, this.chatPreviewFocused);
   }

   private void drawChatToolCard(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      boolean hovered = RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY);
      if(hovered && e.badge != null && !e.badge.isEmpty()) {
         this.setClientTooltip(e.title, e.badge);
      }

      LucideIcon icon = e.chatToolId == 0?LucideIcon.TRASH_2:(e.chatToolId == 1?LucideIcon.USERS_GROUP:LucideIcon.ROTATE_CCW);
      WebOptionWidgets.drawButton(e.x, e.y, e.w, e.h, e.title, icon, false, this.smoothHover(e.id, hovered), true, mouseX, mouseY);
   }

   private void drawPacksActionBar(int mouseX, int mouseY) {
      float u = Math.min(this.unit, this.gridW / 344.0F);
      float barH = Math.max(16, Math.round(19.0F * u));
      float barY = (float)this.gridBottom + (float)Math.round(4.0F * u);
      float gap = (float)Math.round(6.0F * u);
      int active = this.packsHelper.getSelectedPacks().size();
      boolean pending = this.packsHelper.hasPendingChanges();
      this.packsBarY = barY;
      this.packsBarH = barH;
      GlassRenderer.drawSeparator((float)this.gridX, barY - (float)Math.round(4.0F * u), (float)(this.gridX + this.gridW), barY - (float)Math.round(4.0F * u), 1.0F, UiTheme.withAlpha(-1, 20));
      float x = (float)this.gridX;
      if(active > 0) {
         this.packsClearX = x;
         this.packsClearW = (float)Math.round(62.0F * u);
         WebOptionWidgets.drawButton(x, barY, this.packsClearW, barH, "Clear", LucideIcon.TRASH_2, false, this.smoothHover("rp_clear", RenderUtil.isHovered(x, barY, this.packsClearW, barH, mouseX, mouseY)), true, mouseX, mouseY);
         x += this.packsClearW + gap;
      } else {
         this.packsClearW = 0.0F;
      }

      this.packsFolderX = x;
      this.packsFolderW = (float)Math.round(74.0F * u);
      WebOptionWidgets.drawButton(x, barY, this.packsFolderW, barH, "Folder", LucideIcon.FOLDER, false, this.smoothHover("rp_dir", RenderUtil.isHovered(x, barY, this.packsFolderW, barH, mouseX, mouseY)), true, mouseX, mouseY);
      x = x + this.packsFolderW + gap;
      this.packsScanX = x;
      this.packsScanW = (float)Math.round(74.0F * u);
      WebOptionWidgets.drawButton(x, barY, this.packsScanW, barH, "Rescan", LucideIcon.REFRESH_CW, false, this.smoothHover("rp_scan", RenderUtil.isHovered(x, barY, this.packsScanW, barH, mouseX, mouseY)), true, mouseX, mouseY);
      x = x + this.packsScanW + gap;
      this.packsApplyX = x;
      this.packsApplyW = (float)Math.round(112.0F * u);
      WebOptionWidgets.drawButton(x, barY, this.packsApplyW, barH, pending?"Apply & Reload":"Reload", LucideIcon.CHECK, pending, this.smoothHover("rp_apply", RenderUtil.isHovered(x, barY, this.packsApplyW, barH, mouseX, mouseY)), true, mouseX, mouseY);
   }

   private void drawGridScrollbar() {
      float viewH = (float)Math.max(1, this.gridBottom - this.gridTop);
      if(this.gridTotalHeight > viewH) {
         float trackX = (float)(this.gridX + this.gridW + 5);
         float trackY = (float)this.gridTop;
         float trackW = 2.0F;
         GlassRenderer.drawRoundedBox(trackX, trackY, trackW, viewH, 1.5F, UiTheme.withAlpha(-1, 18), 0, 0.0F);
         float maxScroll = this.gridTotalHeight - viewH;
         float ratio = Math.min(1.0F, viewH / this.gridTotalHeight);
         float thumbH = Math.max(18.0F, viewH * ratio);
         float thumbY = trackY + (viewH - thumbH) * (maxScroll > 0.0F?this.gridScrollY / maxScroll:0.0F);
         GlassRenderer.drawRoundedBox(trackX, thumbY, trackW, thumbH, 1, UiTheme.scaleAlpha(UiTheme.accentSoftGlow(), this.reveal), 0, 0);
      }
   }

   private void drawActivePopover(int mouseX, int mouseY) {
      List<String> items = this.getPopoverFilteredItems();
      float rowH = 17.0F;
      float headerOffset = this.popoverSearchable?27.0F:4.0F;
      float maxH = Math.min(165.0F, (float)this.height - 20.0F);
      this.popoverH = Math.min(maxH, headerOffset + (float)Math.max(1, items.size()) * rowH + 5.0F);
      int selIdx = -1;
      if(this.popoverClientItem != null) {
         selIdx = ClientSettingsCatalog.getChoiceIndex(this.popoverClientItem);
      } else if(this.popoverSkinItem != null) {
         String curVal = this.popoverSkinItem.kind == SkinItemKind.SKIN_USER_DROPDOWN?this.skinPreviewUser:(this.popoverSkinItem.clientSetting instanceof StringValue?((StringValue)this.popoverSkinItem.clientSetting).getSelectedValue():"");

         for(int i = 0; i < items.size(); ++i) {
            if(((String)items.get(i)).equalsIgnoreCase(curVal)) {
               selIdx = i;
               break;
            }
         }
      } else if(this.popoverVideoOption != null && !this.popoverSearchable) {
         selIdx = VideoOptionAdapter.getChoiceIndex(this.game_settings_1, this.popoverVideoOption);
      } else if(this.popoverVideoOption != null) {
         String curVal = VideoOptionAdapter.getValueText(this.game_settings_1, this.popoverVideoOption);

         for(int i = 0; i < items.size(); ++i) {
            if(((String)items.get(i)).equals(curVal)) {
               selIdx = i;
               break;
            }
         }
      }

      int hovIdx = -1;
      if(RenderUtil.isHovered(this.popoverX, this.popoverY + headerOffset, this.popoverW, this.popoverH - headerOffset, mouseX, mouseY)) {
         int rawIdx = (int)(((float)mouseY - (this.popoverY + headerOffset) + this.popoverScrollY) / rowH);
         if(rawIdx >= 0 && rawIdx < items.size()) {
            hovIdx = rawIdx;
         }
      }

      WebOptionWidgets.drawGlassPopover(this.popoverX, this.popoverY, this.popoverW, this.popoverH, this.height, items, selIdx, hovIdx, this.popoverSearchable, this.popoverSearchText, this.popoverScrollY);
   }

   private List getPopoverFilteredItems() {
      List<String> out = new ArrayList();
      if(this.popoverIsMoreMenu) {
         out.add("Reset Video Settings...");
         out.add("Open Shaders Folder");
         out.add("Toggle Super Secret Shader");
         if(this.mc.theWorld != null) {
            out.add(this.getDifficultyText(this.mc.theWorld.getDifficulty()));
            if(this.mc.isSingleplayer() && !this.mc.theWorld.getWorldInfo().isHardcoreModeEnabled()) {
               out.add(this.mc.theWorld.getWorldInfo().isDifficultyLocked()?"Difficulty: Locked":"Lock Difficulty...");
            }
         }

         return out;
      } else if(this.popoverClientItem != null) {
         for(String s : ClientSettingsCatalog.getChoices(this.popoverClientItem)) {
            out.add(s);
         }

         return out;
      } else if(this.popoverSkinItem != null) {
         String needle = this.popoverSearchText == null?"":this.popoverSearchText.trim().toLowerCase();
         if(this.popoverSkinItem.kind == SkinItemKind.SKIN_USER_DROPDOWN) {
            for(String u : SkinViewHelper.availablePreviewUsernames(this.mc)) {
               if(needle.isEmpty() || u.toLowerCase().contains(needle)) {
                  out.add(u);
               }
            }
         } else if(this.popoverSkinItem.clientSetting instanceof StringValue) {
            String[] rawOpts = ((StringValue)this.popoverSkinItem.clientSetting).getOptions();
            if(rawOpts != null) {
               for(String s : rawOpts) {
                  if(needle.isEmpty() || s.toLowerCase().contains(needle)) {
                     out.add(s);
                  }
               }
            }
         }

         return out;
      } else if(this.popoverVideoOption == null) {
         return out;
      } else {
         String[] raw = VideoOptionAdapter.getChoices(this.popoverVideoOption);
         String needle = this.popoverSearchText == null?"":this.popoverSearchText.trim().toLowerCase();

         for(String s : raw) {
            if(needle.isEmpty() || s.toLowerCase().contains(needle)) {
               out.add(s);
            }
         }

         return out;
      }
   }

   private void setVideoTooltip(Options opt) {
      String[] lines = TooltipProviderOptions.getTooltipLines(opt.getEnumString());
      this.hoveredTooltipTitle = VideoOptionAdapter.getLabel(this.game_settings_1, opt);
      this.hoveredTooltipLines = lines != null && lines.length > 0 ? lines : new String[]{""};

   }

   private void setClientTooltip(String title, String desc) {
      if(desc != null && !desc.trim().isEmpty()) {
         InterFontUtil font = FontManager.uiSmall();
         List<String> wrapped = font != null?FontManager.uiWrap(font, desc, 210.0F):Collections.singletonList(desc);
         this.hoveredTooltipTitle = title;
         this.hoveredTooltipLines = (String[])wrapped.toArray(new String[0]);
      }
   }

   private void drawFrostedTooltip(int mouseX, int mouseY) {
      if(Math.abs(mouseX - this.hoverLastX) <= 4 && Math.abs(mouseY - this.hoverLastY) <= 4) {
         if(this.hoveredTooltipLines != null && this.hoveredTooltipLines.length != 0 && System.currentTimeMillis() - this.hoverStillSince >= 600L) {
            InterFontUtil font = FontManager.uiSmall();
            float pad = 8.0F;
            float lineH = 11.0F;
            float maxW = 0.0F;

            for(String l : this.hoveredTooltipLines) {
               float lw = font != null?font.getStringWidthFormatted(l):(float)this.fontRendererObj.getStringWidth(l);
               if(lw > maxW) {
                  maxW = lw;
               }
            }

            float boxW = Math.min((float)Math.max(180, this.mainCardW - 20), maxW + pad * 2.0F);
            float boxH = pad * 2.0F + (float)this.hoveredTooltipLines.length * lineH;
            float bx = Math.min((float)(this.width - 10) - boxW, Math.max((float)this.mainCardX, (float)mouseX + 10.0F));
            float by = mouseY > this.height / 2?(float)mouseY - boxH - 8.0F:(float)mouseY + 14.0F;
            GlassRenderer.drawFloatingGlassPopup(bx, by, boxW, boxH, 8.0F, 1.0F, 587202559);

            for(int i = 0; i < this.hoveredTooltipLines.length; ++i) {
               String line = this.hoveredTooltipLines[i];
               int col = line.endsWith("!")?-219739:(i == 0?-460036:-1906448);
               if(font != null) {
                  font.drawStringWithShadow(line, (double)(bx + pad), (double)(by + pad + (float)i * lineH), col);
               } else {
                  this.fontRendererObj.drawStringWithShadow(line, bx + pad, by + pad + (float)i * lineH, col);
               }
            }

         }
      } else {
         this.hoverLastX = mouseX;
         this.hoverLastY = mouseY;
         this.hoverStillSince = System.currentTimeMillis();
      }
   }

   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      int wheel = Mouse.getEventDWheel();
      if(wheel != 0) {
         int mx = Mouse.getEventX() * this.width / this.mc.displayWidth;
         int my = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
         if(this.hasActivePopover()) {
            if(RenderUtil.isHovered(this.popoverX, this.popoverY, this.popoverW, this.popoverH, mx, my)) {
               int count = this.getPopoverFilteredItems().size();
               float listH = this.popoverH - (this.popoverSearchable?27.0F:4.0F) - 5.0F;
               float maxS = Math.max(0.0F, (float)count * 17.0F - listH);
               this.popoverScrollY = MathHelper.clamp_float(this.popoverScrollY - (float)wheel * 0.2F, 0.0F, maxS);
            }

         } else {
            if(mx < this.cardX + Math.round(this.sidebarAnimW)) {
               this.sidebar.handleWheel(mx, my, wheel);
            } else if(this.isSkinMode() && this.skinStageW > 0 && RenderUtil.isHovered((float)this.skinStageX, (float)this.skinStageY, (float)this.skinStageW, (float)this.skinStageH, mx, my)) {
               this.skinZoom = MathHelper.clamp_float(this.skinZoom + (float)wheel * 8.0E-4F, 0.7F, 1.45F);
               this.skinStatusHint = "Zoom: " + Math.round(this.skinZoom * 100.0F) + "%";
            } else if(this.inGridViewport(mx, my)) {
               this.scrollTarget -= (float)wheel * 0.30F;
            }

         }
      }
   }

   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (!guiScalePickerOpen && !hasActivePopover()) {
         if (mouseButton == 0 && studio.click(mouseX, mouseY)) {
            playClickSound();
            return;
         }
         if (activeKeybindListen == null) {
            if (mouseButton == 0 && RenderUtil.isHovered(pad, titleY, 24, searchH, mouseX, mouseY)) {
               beginClose();
               return;
            }
            if (compact() && mouseButton == 0 && RenderUtil.isHovered(variantButtonX(), hintY - 9, 105, 18, mouseX, mouseY)) {
               compactDetail = !compactDetail;
               return;
            }
            if (!compact() || !compactDetail) {
               if (mouseButton == 1 && inGridViewport(mouseX, mouseY)) {
                  for (Object obj : laidOutEntries) {
                     GridEntry row = (GridEntry)obj;
                     if (RenderUtil.isHovered(row.x, row.y, row.w, row.h, mouseX, mouseY)) {
                        resetRow(row);
                        return;
                     }
                  }
               }
               if (mouseButton == 0 && gridTotalHeight > gridBottom - gridTop
                     && RenderUtil.isHovered(gridX + gridW + 1, gridTop, 11, gridBottom - gridTop, mouseX, mouseY)) {
                  float view = gridBottom - gridTop;
                  float thumb = Math.max(18, view * view / gridTotalHeight);
                  float offset = mouseY - gridTop - (view - thumb) * gridScrollY / (gridTotalHeight - view);
                  scrollGrab = offset < 0 || offset > thumb ? thumb / 2 : offset;
                  mouseClickMove(mouseX, mouseY, 0, 0);
                  return;
               }
            }
         }
      }
      if(this.guiScalePickerOpen) {
         if(mouseButton == 0) {
            this.handleGuiScalePickerClick(mouseX, mouseY);
         }

      } else if(this.activeKeybindListen != null) {
         this.game_settings_1.setOptionKeyBinding(this.activeKeybindListen, -100 + mouseButton);
         this.activeKeybindListen = null;
         KeyBinding.resetKeyBindingArrayAndHash();
         this.rebuildControlsTabs();
         this.game_settings_1.saveOptions();
         this.playClickSound();
      } else if(mouseButton != 0) {
         if(this.hasActivePopover()) {
            this.closePopover();
         }

      } else {
         if(this.hasActivePopover()) {
            if(this.handlePopoverClick(mouseX, mouseY)) {
               return;
            }

            this.closePopover();
         }

         if(RenderUtil.isHovered((float)this.searchX, (float)this.searchY, (float)this.searchW, (float)this.searchH, mouseX, mouseY)) {
            if(!this.searchQuery.isEmpty() && (float)mouseX >= (float)(this.searchX + this.searchW - 20)) {
               this.searchQuery = "";
               this.gridScrollY = 0.0F;
            }

            this.searchFocused = true;
         } else {
            this.searchFocused = false;

            for(int i = 0; i < this.mainTabRects.size() && i < CATEGORY_ACTIONS.length; ++i) {
               float[] r = (float[])this.mainTabRects.get(i);
               if(RenderUtil.isHovered(r[0], (float)this.mainTabY, r[1], (float)this.mainTabH, mouseX, mouseY)) {
                  this.handleSidebarClick(CATEGORY_ACTIONS[i]);
                  return;
               }
            }

            if(this.showBentoRow) {
               if(this.isClientSettingsMode() && this.handleClientBentoClick(mouseX, mouseY)) {
                  return;
               }

               if(this.isControlsMode() && this.handleControlsBentoClick(mouseX, mouseY)) {
                  return;
               }

               if(this.isSoundsMode() && this.handleSoundsBentoClick(mouseX, mouseY)) {
                  return;
               }

               if(this.isSkinMode() && this.handleSkinBentoClick(mouseX, mouseY)) {
                  return;
               }

               if(this.isLanguageMode() && this.handleLanguageBentoClick(mouseX, mouseY)) {
                  return;
               }

               if(this.isPacksMode() && this.handlePacksBentoClick(mouseX, mouseY)) {
                  return;
               }

               if(this.isChatMode() && this.handleChatBentoClick(mouseX, mouseY)) {
                  return;
               }

               if(!this.isClientSettingsMode() && !this.isControlsMode() && !this.isSoundsMode() && !this.isSkinMode() && !this.isLanguageMode() && !this.isPacksMode() && !this.isChatMode() && this.handleVideoBentoClick(mouseX, mouseY)) {
                  return;
               }
            }

            if(this.isSkinMode() && this.skinStageW > 0 && RenderUtil.isHovered((float)this.skinStageX, (float)this.skinStageY, (float)this.skinStageW, (float)this.skinStageH, mouseX, mouseY)) {
               float pad = 8.0F;
               float camY = (float)this.skinStageY + (float)this.skinStageH - 23.0F;
               int camIdx = this.hitSegment((float)this.skinStageX + pad, camY, (float)this.skinStageW - pad * 2.0F, 16.0F, 3, mouseX, mouseY);
               if(camIdx >= 0) {
                  this.playClickSound();
                  this.skinAutoSpin = false;
                  this.skinPitch = 4.0F;
                  if(camIdx == 0) {
                     this.skinYaw = 0.0F;
                     this.skinStatusHint = "Camera: Front View";
                  } else if(camIdx == 1) {
                     this.skinYaw = 24.0F;
                     this.skinStatusHint = "Camera: 3/4 View";
                  } else {
                     this.skinYaw = 180.0F;
                     this.skinStatusHint = "Camera: Back / Cape View";
                  }

               } else {
                  this.draggingSkinModel = true;
                  this.skinDragLastX = mouseX;
                  this.skinDragLastY = mouseY;
                  this.skinAutoSpin = false;
                  this.skinStatusHint = "Rotating 3D Model...";
               }
            } else {
               int clickedTab = -1;

               for(int i = 0; i < this.subTabRects.size(); ++i) {
                  float[] sr = (float[])this.subTabRects.get(i);
                  if(RenderUtil.isHovered(sr[0], (float)this.subTabY, sr[1], (float)this.subTabH, mouseX, mouseY)) {
                     clickedTab = i;
                     break;
                  }
               }

               if(clickedTab >= 0) {
                  this.playClickSound();
                  if(this.isClientSettingsMode()) {
                     persistedClientTab = clickedTab;
                  } else if(this.isControlsMode()) {
                     persistedControlsTab = clickedTab;
                  } else if(this.isSoundsMode()) {
                     persistedSoundsTab = clickedTab;
                  } else if(this.isSkinMode()) {
                     persistedSkinTab = clickedTab;
                  } else if(this.isLanguageMode()) {
                     persistedLanguageTab = clickedTab;
                  } else if(this.isPacksMode()) {
                     persistedPacksTab = clickedTab;
                  } else if(this.isChatMode()) {
                     persistedChatTab = clickedTab;
                  } else {
                     persistedVideoTab = clickedTab;
                     if(clickedTab == 6) {
                        this.syncShadersList();
                     }
                  }

                  this.searchQuery = "";
                  this.gridScrollY = 0.0F;
               } else if(!this.isPacksMode() || !this.handlePacksActionClick(mouseX, mouseY)) {
                  if((!compact() || !compactDetail) && this.inGridViewport(mouseX, mouseY)) {
                     this.handleGridClick(mouseX, mouseY);
                  }

               }
            }
         }
      }
   }

   private boolean handleVideoBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      float stepW = Math.min(60.0F, w * 0.34F);
      float sliderW = Math.max(36.0F, w - padX * 2.0F - stepW - 8.0F);
      if(RenderUtil.isHovered(x0 + padX - 4.0F, ctrlY, sliderW + 8.0F, rowH, mouseX, mouseY)) {
         this.beginVideoSliderDrag(Options.FOV, x0 + padX, sliderW, mouseX);
         return true;
      } else {
         float stX = x0 + padX + sliderW + 8.0F;
         float bZone = Math.min(20.0F, stepW * 0.29F);
         if(RenderUtil.isHovered(stX, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            VideoOptionAdapter.stepNumber(this.game_settings_1, Options.FOV, -1);
            return true;
         } else if(RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            VideoOptionAdapter.stepNumber(this.game_settings_1, Options.FOV, 1);
            return true;
         } else {
            float x1 = (float)this.bentoCardX[1];
            if(h >= 40.0F) {
               float swX = x1 + w - padX - 28.0F;
               if(RenderUtil.isHovered(swX - 4.0F, y + 2.0F, 36.0F, 18.0F, mouseX, mouseY)) {
                  this.playClickSound();
                  this.game_settings_1.setOptionValue(Options.USE_FULLSCREEN, 1);
                  return true;
               }

               if(RenderUtil.isHovered(x1 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)) {
                  this.playClickSound();
                  this.openVideoPopover(Options.FULLSCREEN_MODE, x1 + padX, ctrlY + rowH + 2.0F, Math.max(150.0F, w - padX * 2.0F), true);
                  return true;
               }
            } else if(RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY)) {
               this.playClickSound();
               this.game_settings_1.setOptionValue(Options.USE_FULLSCREEN, 1);
               return true;
            }

            float x2 = (float)this.bentoCardX[2];
            float rdStepW = Math.min(60.0F, w * 0.34F);
            float rdSliderW = Math.max(36.0F, w - padX * 2.0F - rdStepW - 8.0F);
            if(RenderUtil.isHovered(x2 + padX - 4.0F, ctrlY, rdSliderW + 8.0F, rowH, mouseX, mouseY)) {
               this.beginVideoSliderDrag(Options.RENDER_DISTANCE, x2 + padX, rdSliderW, mouseX);
               return true;
            } else {
               float rdStX = x2 + padX + rdSliderW + 8.0F;
               float rdZone = Math.min(20.0F, rdStepW * 0.29F);
               if(RenderUtil.isHovered(rdStX, ctrlY, rdZone, rowH, mouseX, mouseY)) {
                  this.playClickSound();
                  VideoOptionAdapter.stepNumber(this.game_settings_1, Options.RENDER_DISTANCE, -1);
                  return true;
               } else if(RenderUtil.isHovered(rdStX + rdStepW - rdZone, ctrlY, rdZone, rowH, mouseX, mouseY)) {
                  this.playClickSound();
                  VideoOptionAdapter.stepNumber(this.game_settings_1, Options.RENDER_DISTANCE, 1);
                  return true;
               } else {
                  return false;
               }
            }
         }
      }
   }

   private boolean handleClientBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      CustomClientColor cc = ClientManagers.moduleManager != null?ClientManagers.moduleManager.customClientColor:null;
      ClickGui cg = ClientManagers.moduleManager != null?ClientManagers.moduleManager.clickGui:null;
      if(cc != null && cc.themePreset != null) {
         float x0 = (float)this.bentoCardX[0];
         String[] presets = cc.themePreset.getOptions();
         int idx = this.hitSegment(x0 + padX, ctrlY, w - padX * 2.0F, rowH, presets.length, mouseX, mouseY);
         if(idx >= 0) {
            this.playClickSound();
            cc.themePreset.setSelectedValue(presets[idx]);
            cc.applyThemePresetNow();
            VisualsConfigFile.saveNow();
            return true;
         }
      }

      if(cg != null && cg.blurIntensity != null) {
         float x1 = (float)this.bentoCardX[1];
         ClientItem blurItem = new ClientItem("b_blur", "Blur", "", ItemKind.SLIDER_STEPPER, cg.blurIntensity, cc);
         if(this.tryHandleDoubleSliderStepperClick(x1, w, padX, ctrlY, rowH, blurItem, mouseX, mouseY)) {
            return true;
         }
      }

      if(cg != null && cg.glassOpacity != null) {
         float x2 = (float)this.bentoCardX[2];
         ClientItem opItem = new ClientItem("b_op", "Opacity", "", ItemKind.SLIDER_STEPPER, cg.glassOpacity, cc);
         if(this.tryHandleDoubleSliderStepperClick(x2, w, padX, ctrlY, rowH, opItem, mouseX, mouseY)) {
            return true;
         }
      }

      return false;
   }

   private boolean handleControlsBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      float stepW = Math.min(60.0F, w * 0.34F);
      float sliderW = Math.max(36.0F, w - padX * 2.0F - stepW - 8.0F);
      if(RenderUtil.isHovered(x0 + padX - 4.0F, ctrlY, sliderW + 8.0F, rowH, mouseX, mouseY)) {
         this.beginVideoSliderDrag(Options.SENSITIVITY, x0 + padX, sliderW, mouseX);
         return true;
      } else {
         float stX = x0 + padX + sliderW + 8.0F;
         float bZone = Math.min(20.0F, stepW * 0.29F);
         if(RenderUtil.isHovered(stX, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            VideoOptionAdapter.stepNumber(this.game_settings_1, Options.SENSITIVITY, -1);
            return true;
         } else if(RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            VideoOptionAdapter.stepNumber(this.game_settings_1, Options.SENSITIVITY, 1);
            return true;
         } else {
            float x1 = (float)this.bentoCardX[1];
            if(h >= 40.0F) {
               if(RenderUtil.isHovered(x1, y, w, y + h * 0.48F - y, mouseX, mouseY)) {
                  this.playClickSound();
                  this.game_settings_1.setOptionValue(Options.INVERT_MOUSE, 1);
                  this.game_settings_1.saveOptions();
                  return true;
               }

               if(RenderUtil.isHovered(x1, y + h * 0.48F, w, h * 0.52F, mouseX, mouseY)) {
                  this.playClickSound();
                  this.game_settings_1.setOptionValue(Options.TOUCHSCREEN, 1);
                  this.game_settings_1.saveOptions();
                  return true;
               }
            } else if(RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY)) {
               this.playClickSound();
               this.game_settings_1.setOptionValue(Options.INVERT_MOUSE, 1);
               this.game_settings_1.saveOptions();
               return true;
            }

            float x2 = (float)this.bentoCardX[2];
            int conflicts = ControlsViewHelper.countConflicts(this.game_settings_1);
            boolean modified = ControlsViewHelper.hasAnyModified(this.game_settings_1);
            if(h >= 40.0F) {
               float bw = (w - padX * 2.0F - 6.0F) * 0.5F;
               if(RenderUtil.isHovered(x2 + padX, ctrlY, bw, rowH, mouseX, mouseY)) {
                  this.playClickSound();
                  if(conflicts > 0) {
                     ControlsViewHelper.resolveDuplicateConflicts(this.game_settings_1);
                     this.rebuildControlsTabs();
                  } else {
                     persistedControlsTab = 0;
                     this.gridScrollY = 0.0F;
                  }

                  return true;
               }

               if(modified && RenderUtil.isHovered(x2 + padX + bw + 6.0F, ctrlY, bw, rowH, mouseX, mouseY)) {
                  this.playClickSound();
                  ControlsViewHelper.resetAll(this.game_settings_1);
                  this.activeKeybindListen = null;
                  this.rebuildControlsTabs();
                  return true;
               }
            } else if(modified && RenderUtil.isHovered(x2 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)) {
               this.playClickSound();
               ControlsViewHelper.resetAll(this.game_settings_1);
               this.activeKeybindListen = null;
               this.rebuildControlsTabs();
               return true;
            }

            return false;
         }
      }
   }

   private boolean handleSoundsBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      if(this.tryHandleSoundSliderStepperClick(x0, w, padX, ctrlY, rowH, SoundCategory.MASTER, mouseX, mouseY)) {
         return true;
      } else {
         float x1 = (float)this.bentoCardX[1];
         if(h >= 40.0F) {
            float swX = x1 + w - padX - 28.0F;
            if(RenderUtil.isHovered(swX - 6.0F, y + 2.0F, 36.0F, 17.0F, mouseX, mouseY)) {
               SoundsViewHelper.toggleMuteAll(this.game_settings_1);
               this.playClickSound();
               return true;
            }

            float bw = (w - padX * 2.0F - 6.0F) * 0.5F;
            if(RenderUtil.isHovered(x1 + padX, ctrlY, bw, rowH, mouseX, mouseY)) {
               SoundsViewHelper.playTestTone(this.mc);
               return true;
            }

            if(RenderUtil.isHovered(x1 + padX + bw + 6.0F, ctrlY, bw, rowH, mouseX, mouseY)) {
               SoundsViewHelper.stopAllSounds(this.mc);
               return true;
            }
         } else if(RenderUtil.isHovered(x1 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)) {
            SoundsViewHelper.toggleMuteAll(this.game_settings_1);
            this.playClickSound();
            return true;
         }

         float x2 = (float)this.bentoCardX[2];
         return this.tryHandleSoundSliderStepperClick(x2, w, padX, ctrlY, rowH, SoundCategory.AUGUSTUS, mouseX, mouseY);
      }
   }

   private boolean tryHandleSoundSliderStepperClick(float cardX, float cardW, float padX, float ctrlY, float rowH, SoundCategory cat, int mouseX, int mouseY) {
      float stepW = Math.min(60.0F, cardW * 0.34F);
      float sliderW = Math.max(36.0F, cardW - padX * 2.0F - stepW - 8.0F);
      if(RenderUtil.isHovered(cardX + padX - 4.0F, ctrlY, sliderW + 8.0F, rowH, mouseX, mouseY)) {
         this.beginSoundSliderDrag(cat, cardX + padX, sliderW, mouseX);
         return true;
      } else {
         float stX = cardX + padX + sliderW + 8.0F;
         float bZone = Math.min(20.0F, stepW * 0.29F);
         if(RenderUtil.isHovered(stX, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            SoundsViewHelper.stepCategoryVolume(this.game_settings_1, cat, -1);
            return true;
         } else if(RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            SoundsViewHelper.stepCategoryVolume(this.game_settings_1, cat, 1);
            return true;
         } else {
            return false;
         }
      }
   }

   private boolean handleSkinBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      int opIdx = this.hitSegment(x0 + padX, ctrlY, w - padX * 2.0F, rowH, 3, mouseX, mouseY);
      if(opIdx >= 0) {
         this.playClickSound();
         if(opIdx == 0) {
            SkinViewHelper.setAllModelParts(this.game_settings_1, true);
            this.skinStatusHint = "All 3D Layers: ON";
         } else if(opIdx == 1) {
            SkinViewHelper.setAllModelParts(this.game_settings_1, false);
            this.skinStatusHint = "All Outer Layers: OFF";
         } else {
            SkinViewHelper.invertModelParts(this.game_settings_1);
            this.skinStatusHint = "Inverted Skin Layers";
         }

         return true;
      } else {
         float x1 = (float)this.bentoCardX[1];
         if(h >= 40.0F) {
            float swX = x1 + w - padX - 28.0F;
            if(RenderUtil.isHovered(swX - 6.0F, y + 2.0F, 36.0F, 17.0F, mouseX, mouseY)) {
               this.playClickSound();
               this.game_settings_1.switchModelPartEnabled(EnumPlayerModelParts.CAPE);
               this.game_settings_1.saveOptions();
               boolean on = this.game_settings_1.getModelParts().contains(EnumPlayerModelParts.CAPE);
               this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, "Cape: " + (on?"ON":"OFF"));
               return true;
            }

            int armIdx = this.hitSegment(x1 + padX, ctrlY, w - padX * 2.0F, rowH, 2, mouseX, mouseY);
            if(armIdx >= 0) {
               this.playClickSound();
               this.skinSlimArms = armIdx == 1;
               this.skinStatusHint = "Arm Model: " + (this.skinSlimArms?"Slim (3px)":"Classic (4px)");
               return true;
            }
         } else if(RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY)) {
            this.playClickSound();
            this.game_settings_1.switchModelPartEnabled(EnumPlayerModelParts.CAPE);
            this.game_settings_1.saveOptions();
            return true;
         }

         float x2 = (float)this.bentoCardX[2];
         if(h >= 40.0F) {
            float swX = x2 + w - padX - 28.0F;
            if(RenderUtil.isHovered(swX - 6.0F, y + 2.0F, 36.0F, 17.0F, mouseX, mouseY)) {
               this.playClickSound();
               this.skinAutoSpin = !this.skinAutoSpin;
               this.skinStatusHint = "Auto Spin: " + (this.skinAutoSpin?"ON":"OFF");
               return true;
            }
         }

         int poseIdx = this.hitSegment(x2 + padX, ctrlY, w - padX * 2.0F, rowH, 4, mouseX, mouseY);
         if(poseIdx >= 0) {
            this.playClickSound();
            this.skinPoseMode = poseIdx;
            String[] poses = new String[]{"Idle", "Walk", "Sneak", "Wave"};
            this.skinStatusHint = "Pose: " + poses[poseIdx];
            return true;
         } else {
            return false;
         }
      }
   }

   private void triggerSkinFeedback(EnumPlayerModelParts part, String status) {
      this.flashSkinPart = part;
      this.flashSkinUntilMs = System.currentTimeMillis() + 900L;
      this.skinStatusHint = status;
   }

   private boolean handleLanguageBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      if(RenderUtil.isHovered(x0 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)) {
         this.playClickSound();
         LanguageViewHelper.quickSwapEnglishOrAlternate(this.mc, this.game_settings_1);
         this.rebuildLocalizedChrome();
         return true;
      } else {
         float x1 = (float)this.bentoCardX[1];
         if(RenderUtil.isHovered(x1, y, w, h, mouseX, mouseY)) {
            this.playClickSound();
            LanguageViewHelper.toggleForceUnicode(this.mc, this.game_settings_1);
            this.recomputeLayout(true);
            return true;
         } else {
            float x2 = (float)this.bentoCardX[2];
            if(RenderUtil.isHovered(x2 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)) {
               this.playClickSound();
               Language cur = this.mc.getLanguageManager() != null?this.mc.getLanguageManager().getCurrentLanguage():null;
               if(cur != null) {
                  LanguageViewHelper.selectLanguage(this.mc, this.game_settings_1, cur);
                  this.rebuildLocalizedChrome();
               }

               return true;
            } else {
               return false;
            }
         }
      }
   }

   private void rebuildLocalizedChrome() {
      this.sidebar.rebuild(persistedSidebarSection);
      this.recomputeLayout(true);
   }

   private boolean handlePacksActionClick(int mouseX, int mouseY) {
      int active = this.packsHelper.getSelectedPacks().size();
      if(active > 0 && this.packsClearW > 0.0F && RenderUtil.isHovered(this.packsClearX, this.packsBarY, this.packsClearW, this.packsBarH, mouseX, mouseY)) {
         this.playClickSound();
         this.packsHelper.clearAllSelected();
         return true;
      } else if(RenderUtil.isHovered(this.packsFolderX, this.packsBarY, this.packsFolderW, this.packsBarH, mouseX, mouseY)) {
         this.playClickSound();
         ResourcePacksViewHelper.openResourcePacksFolder(this.mc);
         return true;
      } else if(RenderUtil.isHovered(this.packsScanX, this.packsBarY, this.packsScanW, this.packsBarH, mouseX, mouseY)) {
         this.playClickSound();
         this.packsHelper.refreshFromRepository(this.mc);
         return true;
      } else if(RenderUtil.isHovered(this.packsApplyX, this.packsBarY, this.packsApplyW, this.packsBarH, mouseX, mouseY)) {
         this.playClickSound();
         this.packsHelper.applyAndReload(this.mc);
         return true;
      } else {
         return false;
      }
   }

   private boolean handlePacksBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      if(!this.packsHelper.getSelectedPacks().isEmpty() && RenderUtil.isHovered(x0 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)) {
         this.playClickSound();
         this.packsHelper.clearAllSelected();
         return true;
      } else {
         float x1 = (float)this.bentoCardX[1];
         float bw = (w - padX * 2.0F - 6.0F) * 0.5F;
         if(RenderUtil.isHovered(x1 + padX, ctrlY, bw, rowH, mouseX, mouseY)) {
            this.playClickSound();
            ResourcePacksViewHelper.openResourcePacksFolder(this.mc);
            return true;
         } else if(RenderUtil.isHovered(x1 + padX + bw + 6.0F, ctrlY, bw, rowH, mouseX, mouseY)) {
            this.playClickSound();
            this.packsHelper.refreshFromRepository(this.mc);
            return true;
         } else {
            float x2 = (float)this.bentoCardX[2];
            if(RenderUtil.isHovered(x2 + padX, ctrlY, w - padX * 2.0F, rowH, mouseX, mouseY)) {
               this.playClickSound();
               this.packsHelper.applyAndReload(this.mc);
               return true;
            } else {
               return false;
            }
         }
      }
   }

   private boolean handleChatBentoClick(int mouseX, int mouseY) {
      float y = (float)this.bentoY;
      float w = (float)this.bentoCardW;
      float h = (float)this.bentoH;
      float padX = 8.0F;
      float rowH = 17.0F;
      float ctrlY = h >= 40.0F?y + h - 22.0F:y + (h - rowH) * 0.5F;
      float x0 = (float)this.bentoCardX[0];
      int visIdx = this.hitSegment(x0 + padX, ctrlY, w - padX * 2.0F, rowH, 3, mouseX, mouseY);
      if(visIdx >= 0) {
         this.playClickSound();
         VideoOptionAdapter.selectChoiceIndex(this.game_settings_1, Options.CHAT_VISIBILITY, visIdx);
         return true;
      } else {
         float x1 = (float)this.bentoCardX[1];
         if(this.tryHandleVideoSliderStepperClick(x1, w, padX, ctrlY, rowH, Options.CHAT_SCALE, mouseX, mouseY)) {
            return true;
         } else {
            float x2 = (float)this.bentoCardX[2];
            return this.tryHandleVideoSliderStepperClick(x2, w, padX, ctrlY, rowH, Options.CHAT_OPACITY, mouseX, mouseY);
         }
      }
   }

   private boolean tryHandleVideoSliderStepperClick(float cardX, float cardW, float padX, float ctrlY, float rowH, Options opt, int mouseX, int mouseY) {
      float stepW = Math.min(60.0F, cardW * 0.34F);
      float sliderW = Math.max(36.0F, cardW - padX * 2.0F - stepW - 8.0F);
      if(RenderUtil.isHovered(cardX + padX - 4.0F, ctrlY, sliderW + 8.0F, rowH, mouseX, mouseY)) {
         this.beginVideoSliderDrag(opt, cardX + padX, sliderW, mouseX);
         return true;
      } else {
         float stX = cardX + padX + sliderW + 8.0F;
         float bZone = Math.min(20.0F, stepW * 0.29F);
         if(RenderUtil.isHovered(stX, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            VideoOptionAdapter.stepNumber(this.game_settings_1, opt, -1);
            return true;
         } else if(RenderUtil.isHovered(stX + stepW - bZone, ctrlY, bZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            VideoOptionAdapter.stepNumber(this.game_settings_1, opt, 1);
            return true;
         } else {
            return false;
         }
      }
   }

   private boolean tryHandleDoubleSliderStepperClick(float cardX, float cardW, float padX, float ctrlY, float rowH, ClientItem item, int mouseX, int mouseY) {
      float stepW = Math.min(60.0F, cardW * 0.34F);
      float sliderW = Math.max(36.0F, cardW - padX * 2.0F - stepW - 8.0F);
      if(RenderUtil.isHovered(cardX + padX - 4.0F, ctrlY, sliderW + 8.0F, rowH, mouseX, mouseY)) {
         this.beginClientSliderDrag(item, cardX + padX, sliderW, mouseX);
         return true;
      } else {
         float stX = cardX + padX + sliderW + 8.0F;
         float btnZone = Math.min(20.0F, stepW * 0.29F);
         if(RenderUtil.isHovered(stX, ctrlY, btnZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            ClientSettingsCatalog.stepDouble(item, -1);
            return true;
         } else if(RenderUtil.isHovered(stX + stepW - btnZone, ctrlY, btnZone, rowH, mouseX, mouseY)) {
            this.playClickSound();
            ClientSettingsCatalog.stepDouble(item, 1);
            return true;
         } else {
            return false;
         }
      }
   }

   private void handleGridClick(int mouseX, int mouseY) throws IOException {
      for(int i = 0; i < this.laidOutEntries.size(); ++i) {
         GuiOptions.GridEntry e = (GuiOptions.GridEntry)this.laidOutEntries.get(i);
         if(RenderUtil.isHovered(e.x, e.y, e.w, e.h, mouseX, mouseY)) {
            if(e.isSectionHeader) {
               if (hasQuery()) return;
               this.playClickSound();
               boolean wasCollapsed = Boolean.TRUE.equals(this.collapsedSections.get(e.id));
               this.collapsedSections.put(e.id, Boolean.valueOf(!wasCollapsed));
               return;
            }

            if (e.isPerformance()) {
               clickPerformanceRow(e, mouseX, mouseY);
               return;
            }

            if(e.isActionPair) {
               this.playClickSound();
               float hw = (e.w - 8.0F) * 0.5F;
               this.game_settings_1.setAllAnimations((float)mouseX < e.x + hw + 4.0F);
               return;
            }

            if(e.isResetButton) {
               this.playClickSound();
               this.game_settings_1.saveOptions();
               this.mc.displayGuiScreen(new GuiYesNo(this, I18n.format("of.message.other.reset", new Object[0]), "", 9999));
               return;
            }

            if(e.isShaderBlocker) {
               this.playClickSound();
               this.resolveShaderBlocker();
               return;
            }

            if(e.isShaderRow) {
               this.playClickSound();
               this.shaderSelectedIndex = e.shaderIndex;
               Shaders.setShaderPack(String.valueOf(this.shaderPackNames.get(e.shaderIndex)));
               Shaders.uninit();
               return;
            }

            if(e.isShaderActions) {
               float gap = 6.0F;
               float bw = (e.w - gap * 2.0F) / 3.0F;
               if((float)mouseX < e.x + bw + gap * 0.5F) {
                  this.playClickSound();
                  this.openShadersFolder();
               } else if((float)mouseX < e.x + (bw + gap) * 2.0F) {
                  if(Config.isShaderPackLoaded()) {
                     this.playClickSound();
                     this.game_settings_1.saveOptions();
                     this.mc.displayGuiScreen(new GuiShaderOptions(this, this.game_settings_1));
                  }
               } else {
                  this.playClickSound();
                  this.game_settings_1.saveOptions();
                  this.mc.displayGuiScreen(new GuiShaders(this, this.game_settings_1));
               }

               return;
            }

            if(e.videoOption != null) {
               this.handleVideoEntryClick(e, mouseX, mouseY);
               return;
            }

            if(e.clientItem != null) {
               this.handleClientEntryClick(e, mouseX, mouseY);
               return;
            }

            if(e.keyBinding != null) {
               this.handleKeybindEntryClick(e, mouseX, mouseY);
               return;
            }

            if(e.soundCategory != null) {
               this.handleSoundCategoryEntryClick(e, mouseX, mouseY);
               return;
            }

            if(e.soundPreset >= 0) {
               SoundsViewHelper.applyPreset(this.game_settings_1, e.soundPreset);
               SoundsViewHelper.playTestTone(this.mc);
               return;
            }

            if(e.soundToolId >= 0) {
               this.playClickSound();
               if(e.soundToolId == 0) {
                  SoundsViewHelper.playTestTone(this.mc);
               } else if(e.soundToolId == 1) {
                  SoundsViewHelper.stopAllSounds(this.mc);
               } else {
                  SoundsViewHelper.reloadAudioEngine(this.mc);
               }

               return;
            }

            if(e.skinItem != null) {
               this.handleSkinEntryClick(e, mouseX, mouseY);
               return;
            }

            if(e.languageEntry != null) {
               this.playClickSound();
               if (Math.abs(mouseX - (e.x + e.w - 66)) <= 11) {
                  studio.toggleFavorite(e.languageEntry);
                  return;
               }
               LanguageViewHelper.selectLanguage(this.mc, this.game_settings_1, e.languageEntry);
               this.rebuildLocalizedChrome();
               return;
            }

            if(e.packEntry != null) {
               if (mouseX < e.x + e.w - (e.packActiveSide ? 79 : 101)) {
                  dragPack = e.packEntry;
                  dragPackY = mouseY;
                  draggingPack = false;
                  return;
               }
               this.handlePackEntryClick(e, mouseX, mouseY);
               return;
            }

            if(e.isChatPreview) {
               float btnW = 104.0F;
               float btnH = 15.0F;
               float btnX = e.x + e.w - 8.0F - btnW;
               float btnY = e.y + 4.0F;
               int idx = this.hitSegment(btnX, btnY, btnW, btnH, 2, mouseX, mouseY);
               if(idx >= 0) {
                  this.playClickSound();
                  this.chatPreviewFocused = idx == 0;
               }

               return;
            }

            if(e.chatToolId >= 0) {
               this.playClickSound();
               if(e.chatToolId == 0) {
                  ChatViewHelper.clearChatHistory(this.mc);
               } else if(e.chatToolId == 1) {
                  ChatViewHelper.sendSampleChatMessage(this.mc);
               } else {
                  ChatViewHelper.resetChatDefaults(this.game_settings_1);
               }

               return;
            }
         }
      }

   }

   private void handlePackEntryClick(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      float btnSize = 20.0F;
      if(e.packActiveSide) {
         float remX = e.x + e.w - 8.0F - btnSize;
         float dnX = remX - 4.0F - btnSize;
         float upX = dnX - 4.0F - btnSize;
         this.playClickSound();
         if((float)mouseX >= remX - 1.0F) {
            this.packsHelper.removePack(e.packEntry);
         } else if((float)mouseX >= dnX - 1.0F) {
            this.packsHelper.moveSelected(e.packIndex, 1);
         } else if((float)mouseX >= upX - 1.0F) {
            this.packsHelper.moveSelected(e.packIndex, -1);
         }
      } else {
         float addW = 46.0F;
         float topW = 42.0F;
         float addX = e.x + e.w - 8.0F - addW;
         float topX = addX - 4.0F - topW;
         this.playClickSound();
         if((float)mouseX >= addX - 1.0F) {
            this.packsHelper.addPack(e.packEntry, false);
         } else if((float)mouseX >= topX - 1.0F) {
            this.packsHelper.addPack(e.packEntry, true);
         } else {
            this.packsHelper.addPack(e.packEntry, true);
         }
      }

   }

   private void handleKeybindEntryClick(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      KeyBinding kb = e.keyBinding;
      float ctrlX = e.x + Math.max(44.0F, e.w * 0.44F) + 6.0F;
      float rightEdge = e.x + e.w - 6.0F;
      float btnSize = 18.0F;
      float rstX = rightEdge - btnSize;
      float unbindX = rstX - 4.0F - btnSize;
      this.playClickSound();
      if((float)mouseX >= rstX - 1.0F) {
         if(kb.getKeyCode() != kb.getKeyCodeDefault()) {
            this.game_settings_1.setOptionKeyBinding(kb, kb.getKeyCodeDefault());
            KeyBinding.resetKeyBindingArrayAndHash();
            this.rebuildControlsTabs();
            this.game_settings_1.saveOptions();
         }

         this.activeKeybindListen = null;
      } else if((float)mouseX >= unbindX - 1.0F) {
         if(kb.getKeyCode() != 0) {
            this.game_settings_1.setOptionKeyBinding(kb, 0);
            KeyBinding.resetKeyBindingArrayAndHash();
            this.rebuildControlsTabs();
            this.game_settings_1.saveOptions();
         }

         this.activeKeybindListen = null;
      } else if((float)mouseX >= ctrlX - 2.0F) {
         this.activeKeybindListen = this.activeKeybindListen == kb?null:kb;
      }

   }

   private void handleSoundCategoryEntryClick(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      SoundCategory cat = e.soundCategory;
      float padX = 8.0F;
      float rowH = 16.0F;
      float ctrlY = e.y + e.h - rowH - 3.0F;
      float muteBtnW = 34.0F;
      float muteBtnX = e.x + e.w - padX - muteBtnW;
      if(RenderUtil.isHovered(muteBtnX - 4.0F, e.y, muteBtnW + 8.0F, 16.0F, mouseX, mouseY)) {
         SoundsViewHelper.toggleCategoryMute(this.game_settings_1, cat);
         this.playClickSound();
      } else {
         float stepW = Math.min(82.0F, e.w * 0.36F);
         float sliderW = Math.max(36.0F, e.w - padX * 2.0F - stepW - 8.0F);
         if(RenderUtil.isHovered(e.x + padX - 4.0F, ctrlY, sliderW + 8.0F, rowH, mouseX, mouseY)) {
            this.beginSoundSliderDrag(cat, e.x + padX, sliderW, mouseX);
         } else {
            float stX = e.x + padX + sliderW + 8.0F;
            float bZone = Math.min(18.0F, stepW * 0.29F);
            if(RenderUtil.isHovered(stX, ctrlY, bZone + 2.0F, rowH, mouseX, mouseY)) {
               this.playClickSound();
               SoundsViewHelper.stepCategoryVolume(this.game_settings_1, cat, -1);
            } else if(RenderUtil.isHovered(stX + stepW - bZone - 2.0F, ctrlY, bZone + 2.0F, rowH, mouseX, mouseY)) {
               this.playClickSound();
               SoundsViewHelper.stepCategoryVolume(this.game_settings_1, cat, 1);
            }

         }
      }
   }

   private void handleSkinEntryClick(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      SkinItem item = e.skinItem;
      CustomCape cc = ClientManagers.moduleManager != null?ClientManagers.moduleManager.customCape:null;
      if(item.kind == SkinItemKind.CAPE_ACTIONS) {
         float hw = (e.w - 6.0F) * 0.5F;
         this.playClickSound();
         if((float)mouseX < e.x + hw + 3.0F) {
            if(cc != null && cc.openFolder != null) {
               cc.openFolder.trigger();
               this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, "Opened CustomCapes Folder");
            }
         } else {
            this.game_settings_1.saveOptions();
            this.mc.displayGuiScreen(new GuiScreenCapeOF(this));
         }

      } else if(item.kind == SkinItemKind.MODEL_PART && item.modelPart != null) {
         this.playClickSound();
         this.game_settings_1.switchModelPartEnabled(item.modelPart);
         this.game_settings_1.saveOptions();
         boolean on = this.game_settings_1.getModelParts().contains(item.modelPart);
         this.triggerSkinFeedback(item.modelPart, item.label + ": " + (on?"ON":"OFF"));
      } else if(item.kind == SkinItemKind.SHOW_CAPES_OPT) {
         this.playClickSound();
         this.game_settings_1.setOptionValue(Options.SHOW_CAPES, 1);
         this.game_settings_1.saveOptions();
         this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, "Global Capes: " + (this.game_settings_1.ofShowCapes?"ON":"OFF"));
      } else if(item.kind == SkinItemKind.CAPE_TOGGLE && cc != null) {
         this.playClickSound();
         cc.toggle();
         VisualsConfigFile.saveNow();
         this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, "Custom Cape: " + (cc.isToggled()?"ON":"OFF"));
      } else if(item.kind == SkinItemKind.CAPE_PHYSICS_TOGGLE && cc != null) {
         this.playClickSound();
         cc.capePhysics.setValue(!cc.capePhysics.getValue());
         VisualsConfigFile.saveNow();
         this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, "Cape Physics: " + (cc.capePhysics.getValue()?"ON":"OFF"));
      } else if(item.kind == SkinItemKind.AUTO_SPIN_SWITCH) {
         this.playClickSound();
         this.skinAutoSpin = !this.skinAutoSpin;
         this.skinStatusHint = "Auto Spin: " + (this.skinAutoSpin?"ON":"OFF");
      } else if(item.kind == SkinItemKind.CAPE_CLIENT_SETTING && item.clientSetting != null) {
         ClientItem ci = new ClientItem(item.id, item.label, item.description, item.clientKind, item.clientSetting, (CustomClientColor)null);
         float leftRatio = ci.kind == ItemKind.BUTTON_GROUP?0.36F:0.4F;
         float leftW = Math.max(36.0F, e.w * leftRatio);
         float ctrlX = e.x + leftW + 8.0F;
         float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
         float ctrlH = 19.0F;
         float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
         if(ci.kind == ItemKind.SLIDER_STEPPER) {
            float stepW = Math.min(54.0F, ctrlW * 0.44F);
            float slW = Math.max(24.0F, ctrlW - stepW - 6.0F);
            if((float)mouseX <= ctrlX + slW + 3.0F) {
               this.beginClientSliderDrag(ci, ctrlX, slW, mouseX);
               return;
            }

            float stX = ctrlX + slW + 6.0F;
            float bZone = Math.min(18.0F, stepW * 0.29F);
            if((float)mouseX <= stX + bZone + 2.0F) {
               this.playClickSound();
               ClientSettingsCatalog.stepDouble(ci, -1);
            } else if((float)mouseX >= stX + stepW - bZone - 2.0F) {
               this.playClickSound();
               ClientSettingsCatalog.stepDouble(ci, 1);
            }
         } else {
            String[] choices = ClientSettingsCatalog.getChoices(ci);
            int dir = this.hitChoiceChevron(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY);
            if(dir != 0) {
               this.playClickSound();
               int cur = ClientSettingsCatalog.getChoiceIndex(ci);
               int next = ((cur + dir) % choices.length + choices.length) % choices.length;
               ClientSettingsCatalog.selectChoice(ci, next);
               this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, item.label + ": " + choices[next]);
            }
         }

      } else {
         float leftW = Math.max(36.0F, e.w * 0.39F);
         float ctrlX = e.x + leftW + 8.0F;
         float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
         float ctrlH = 19.0F;
         float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
         if(item.kind == SkinItemKind.ARM_STYLE_GROUP) {
            int dir = this.hitChoiceChevron(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY);
            if(dir != 0) {
               this.playClickSound();
               int cur = this.skinSlimArms?1:0;
               this.skinSlimArms = ((cur + dir) % 2 + 2) % 2 == 1;
               this.skinStatusHint = "Arms: " + (this.skinSlimArms?"Slim (3px)":"Classic (4px)");
            }
         } else if(item.kind == SkinItemKind.POSE_GROUP) {
            int dir = this.hitChoiceChevron(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY);
            if(dir != 0) {
               this.playClickSound();
               this.skinPoseMode = ((this.skinPoseMode + dir) % 4 + 4) % 4;
               String[] poses = new String[]{"Idle", "Walk", "Sneak", "Wave"};
               this.skinStatusHint = "Pose: " + poses[this.skinPoseMode];
            }
         } else if(item.kind == SkinItemKind.CAPE_TYPE_GROUP && item.clientSetting != null) {
            ClientItem ci = new ClientItem(item.id, item.label, item.description, ItemKind.BUTTON_GROUP, item.clientSetting, (CustomClientColor)null);
            String[] choices = ClientSettingsCatalog.getChoices(ci);
            int dir = this.hitChoiceChevron(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY);
            if(dir != 0) {
               this.playClickSound();
               int cur = ClientSettingsCatalog.getChoiceIndex(ci);
               int next = ((cur + dir) % choices.length + choices.length) % choices.length;
               ClientSettingsCatalog.selectChoice(ci, next);
               if(cc != null && !cc.isToggled()) {
                  cc.toggle();
               }

               this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, "Cape Source: " + choices[next]);
            }
         } else {
            this.playClickSound();
            this.openSkinPopover(item, ctrlX, ctrlY + ctrlH + 3.0F, Math.max(120.0F, ctrlW), item.kind == SkinItemKind.CAPE_DESIGN_COMBO);
         }

      }
   }

   private void handleVideoEntryClick(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      Options opt = e.videoOption;
      ControlKind kind = VideoOptionAdapter.controlKindFor(opt);
      if(opt == Options.GUI_SCALE) {
         this.playClickSound();
         this.guiScalePickerOpen = true;
         this.guiScalePickerReveal = 0.0F;
         this.guiScalePickerStartIndex = Math.max(0, Math.min(3, this.game_settings_1.guiScale));
      } else if(kind == ControlKind.CELL_SLIDER) {
         this.beginVideoSliderDrag(opt, e.x + 4.0F, e.w - 8.0F, mouseX);
      } else if(kind == ControlKind.SWITCH) {
         this.playClickSound();
         this.game_settings_1.setOptionValue(opt, 1);
      } else {
         float leftRatio = kind == ControlKind.BUTTON_GROUP?0.39F:(kind == ControlKind.SLIDER_STEPPER?0.36F:0.44F);
         float leftW = Math.max(40.0F, e.w * leftRatio);
         float ctrlX = e.x + leftW + 8.0F;
         float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
         float ctrlH = 19.0F;
         float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
         if(kind == ControlKind.SLIDER_STEPPER) {
            float stepW = Math.min(84.0F, ctrlW * 0.52F);
            float slW = Math.max(28.0F, ctrlW - stepW - 6.0F);
            float trackW = WebOptionWidgets.sliderTrackWidth(slW, (String)null);
            if((float)mouseX <= ctrlX + trackW + 3.0F) {
               this.beginVideoSliderDrag(opt, ctrlX, trackW, mouseX);
               return;
            }

            float stX = ctrlX + slW + 6.0F;
            float bZone = Math.min(18.0F, stepW * 0.29F);
            if((float)mouseX <= stX + bZone + 2.0F) {
               this.playClickSound();
               VideoOptionAdapter.stepNumber(this.game_settings_1, opt, -1);
            } else if((float)mouseX >= stX + stepW - bZone - 2.0F) {
               this.playClickSound();
               VideoOptionAdapter.stepNumber(this.game_settings_1, opt, 1);
            }
         } else if(kind == ControlKind.BUTTON_GROUP) {
            int dir = this.hitChoiceChevron(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY);
            if(dir != 0) {
               this.playClickSound();
               int count = VideoOptionAdapter.getChoices(opt).length;
               int cur = VideoOptionAdapter.getChoiceIndex(this.game_settings_1, opt);
               int next = ((cur + dir) % count + count) % count;
               int oldScale = this.game_settings_1.guiScale;
               VideoOptionAdapter.selectChoiceIndex(this.game_settings_1, opt, next);
               if(this.game_settings_1.guiScale != oldScale) {
                  this.applyGuiScaleReload();
               }
            }
         } else if(kind == ControlKind.NUMBER_STEPPER) {
            float bZone = Math.min(22.0F, ctrlW * 0.28F);
            if((float)mouseX <= ctrlX + bZone + 2.0F) {
               this.playClickSound();
               VideoOptionAdapter.stepNumber(this.game_settings_1, opt, -1);
            } else if((float)mouseX >= ctrlX + ctrlW - bZone - 2.0F) {
               this.playClickSound();
               VideoOptionAdapter.stepNumber(this.game_settings_1, opt, 1);
            }
         } else if(kind == ControlKind.SLIDER) {
            String valText = VideoOptionAdapter.getValueText(this.game_settings_1, opt);
            float trackW = WebOptionWidgets.sliderTrackWidth(ctrlW, valText);
            if((float)mouseX <= ctrlX + trackW + 6.0F) {
               this.beginVideoSliderDrag(opt, ctrlX, trackW, mouseX);
            }
         } else {
            this.playClickSound();
            this.openVideoPopover(opt, ctrlX, ctrlY + ctrlH + 3.0F, Math.max(115.0F, ctrlW), kind == ControlKind.COMBOBOX);
         }

      }
   }

   private void handleClientEntryClick(GuiOptions.GridEntry e, int mouseX, int mouseY) {
      ClientItem item = e.clientItem;
      if(item.kind != ItemKind.SWITCH && item.kind != ItemKind.RAINBOW_ACCENT) {
         float leftRatio = item.kind == ItemKind.BUTTON_GROUP?0.34F:(item.kind == ItemKind.SLIDER_STEPPER?0.38F:0.46F);
         float leftW = Math.max(36.0F, e.w * leftRatio);
         float ctrlX = e.x + leftW + 8.0F;
         float ctrlW = Math.max(46.0F, e.x + e.w - 7.0F - ctrlX);
         float ctrlH = 19.0F;
         float ctrlY = e.y + (e.h - ctrlH) * 0.5F;
         if(item.kind == ItemKind.SLIDER_STEPPER) {
            float stepW = Math.min(84.0F, ctrlW * 0.52F);
            float slW = Math.max(28.0F, ctrlW - stepW - 6.0F);
            if((float)mouseX <= ctrlX + slW + 3.0F) {
               this.beginClientSliderDrag(item, ctrlX, slW, mouseX);
               return;
            }

            float stX = ctrlX + slW + 6.0F;
            float bZone = Math.min(18.0F, stepW * 0.29F);
            if((float)mouseX <= stX + bZone + 2.0F) {
               this.playClickSound();
               ClientSettingsCatalog.stepDouble(item, -1);
            } else if((float)mouseX >= stX + stepW - bZone - 2.0F) {
               this.playClickSound();
               ClientSettingsCatalog.stepDouble(item, 1);
            }
         } else if(item.kind == ItemKind.NUMBER_STEPPER) {
            float bZone = Math.min(22.0F, ctrlW * 0.28F);
            if((float)mouseX <= ctrlX + bZone + 2.0F) {
               this.playClickSound();
               ClientSettingsCatalog.stepDouble(item, -1);
            } else if((float)mouseX >= ctrlX + ctrlW - bZone - 2.0F) {
               this.playClickSound();
               ClientSettingsCatalog.stepDouble(item, 1);
            }
         } else if(item.kind == ItemKind.BUTTON_GROUP) {
            int dir = this.hitChoiceChevron(ctrlX, ctrlY, ctrlW, ctrlH, mouseX, mouseY);
            if(dir != 0) {
               this.playClickSound();
               int count = ClientSettingsCatalog.getChoices(item).length;
               int cur = ClientSettingsCatalog.getChoiceIndex(item);
               int next = ((cur + dir) % count + count) % count;
               ClientSettingsCatalog.selectChoice(item, next);
            }
         } else {
            this.playClickSound();
            this.openClientPopover(item, ctrlX, ctrlY + ctrlH + 3.0F, Math.max(96.0F, ctrlW));
         }

      } else {
         this.playClickSound();
         ClientSettingsCatalog.toggleBoolean(item);
      }
   }

   private boolean handlePopoverClick(int mouseX, int mouseY) throws IOException {
      if(!RenderUtil.isHovered(this.popoverX, this.popoverY, this.popoverW, this.popoverH, mouseX, mouseY)) {
         return false;
      } else {
         float headerOffset = this.popoverSearchable?27.0F:4.0F;
         if((float)mouseY < this.popoverY + headerOffset) {
            return true;
         } else {
            List<String> items = this.getPopoverFilteredItems();
            int idx = (int)(((float)mouseY - (this.popoverY + headerOffset) + this.popoverScrollY) / 17.0F);
            if(idx >= 0 && idx < items.size()) {
               this.playClickSound();
               if(this.popoverIsMoreMenu) {
                  if(idx == 0) {
                     this.closePopover();
                     this.game_settings_1.saveOptions();
                     this.mc.displayGuiScreen(new GuiYesNo(this, I18n.format("of.message.other.reset", new Object[0]), "", 9999));
                  } else if(idx == 1) {
                     this.closePopover();
                     this.openShadersFolder();
                  } else if(idx == 2) {
                     this.mc.entityRenderer.activateNextShader();
                  } else if(idx == 3 && this.mc.theWorld != null) {
                     if(!this.mc.isSingleplayer() || !this.mc.theWorld.getWorldInfo().isDifficultyLocked()) {
                        this.mc.theWorld.getWorldInfo().setDifficulty(EnumDifficulty.getDifficultyEnum(this.mc.theWorld.getDifficulty().getDifficultyId() + 1));
                     }
                  } else if(idx == 4 && this.mc.theWorld != null && this.mc.isSingleplayer() && !this.mc.theWorld.getWorldInfo().isDifficultyLocked()) {
                     this.closePopover();
                     this.mc.displayGuiScreen(new GuiYesNo(this, (new ChatComponentTranslation("difficulty.lock.title", new Object[0])).getFormattedText(), (new ChatComponentTranslation("difficulty.lock.question", new Object[]{new ChatComponentTranslation(this.mc.theWorld.getWorldInfo().getDifficulty().getDifficultyResourceKey(), new Object[0])})).getFormattedText(), 109));
                  }

                  return true;
               } else if(this.popoverClientItem != null) {
                  ClientSettingsCatalog.selectChoice(this.popoverClientItem, idx);
                  this.closePopover();
                  return true;
               } else if(this.popoverSkinItem != null) {
                  String chosen = (String)items.get(idx);
                  if(this.popoverSkinItem.kind == SkinItemKind.SKIN_USER_DROPDOWN) {
                     this.skinPreviewUser = chosen;
                     this.skinStatusHint = "Previewing: " + chosen;
                  } else if(this.popoverSkinItem.clientSetting instanceof StringValue) {
                     ((StringValue)this.popoverSkinItem.clientSetting).setSelectedValue(chosen);
                     CustomCape cc = ClientManagers.moduleManager != null?ClientManagers.moduleManager.customCape:null;
                     if(cc != null && !cc.isToggled()) {
                        cc.toggle();
                     }

                     VisualsConfigFile.saveNow();
                     this.triggerSkinFeedback(EnumPlayerModelParts.CAPE, "Cape: " + chosen);
                  }

                  this.closePopover();
                  return true;
               } else {
                  if(this.popoverVideoOption != null) {
                     String chosen = (String)items.get(idx);
                     String[] all = VideoOptionAdapter.getChoices(this.popoverVideoOption);

                     for(int k = 0; k < all.length; ++k) {
                        if(all[k].equals(chosen)) {
                           VideoOptionAdapter.selectChoiceIndex(this.game_settings_1, this.popoverVideoOption, k);
                           break;
                        }
                     }
                  }

                  this.closePopover();
                  return true;
               }
            } else {
               return true;
            }
         }
      }
   }

   private void openVideoPopover(Options opt, float x, float y, float w, boolean searchable) {
      if(this.popoverVideoOption == opt && !this.popoverIsMoreMenu) {
         this.closePopover();
      } else {
         this.popoverVideoOption = opt;
         this.popoverClientItem = null;
         this.popoverIsMoreMenu = false;
         this.popoverSearchable = searchable;
         this.popoverSearchText = "";
         this.popoverScrollY = 0.0F;
         this.popoverW = Math.min((float)(this.width - 20), w);
         this.popoverX = Math.max(10.0F, Math.min((float)(this.width - 10) - this.popoverW, x));
         float estH = Math.min(165.0F, (searchable?27.0F:4.0F) + (float)VideoOptionAdapter.getChoices(opt).length * 17.0F + 6.0F);
         this.popoverY = y + estH > (float)(this.height - 10)?Math.max(10.0F, y - estH - 22.0F):y;
      }
   }

   private void openClientPopover(ClientItem item, float x, float y, float w) {
      if(this.popoverClientItem == item && !this.popoverIsMoreMenu) {
         this.closePopover();
      } else {
         this.popoverClientItem = item;
         this.popoverVideoOption = null;
         this.popoverIsMoreMenu = false;
         this.popoverSearchable = false;
         this.popoverSearchText = "";
         this.popoverScrollY = 0.0F;
         this.popoverW = Math.min((float)(this.width - 20), w);
         this.popoverX = Math.max(10.0F, Math.min((float)(this.width - 10) - this.popoverW, x));
         float estH = Math.min(165.0F, 4.0F + (float)ClientSettingsCatalog.getChoices(item).length * 17.0F + 6.0F);
         this.popoverY = y + estH > (float)(this.height - 10)?Math.max(10.0F, y - estH - 22.0F):y;
      }
   }

   private void openSkinPopover(SkinItem item, float x, float y, float w, boolean searchable) {
      if(this.popoverSkinItem == item && !this.popoverIsMoreMenu) {
         this.closePopover();
      } else {
         this.popoverSkinItem = item;
         this.popoverVideoOption = null;
         this.popoverClientItem = null;
         this.popoverIsMoreMenu = false;
         this.popoverSearchable = searchable;
         this.popoverSearchText = "";
         this.popoverScrollY = 0.0F;
         this.popoverW = Math.min((float)(this.width - 20), w);
         this.popoverX = Math.max(10.0F, Math.min((float)(this.width - 10) - this.popoverW, x));
         int count = 4;
         if(item.kind == SkinItemKind.SKIN_USER_DROPDOWN) {
            count = SkinViewHelper.availablePreviewUsernames(this.mc).size();
         } else if(item.clientSetting instanceof StringValue && ((StringValue)item.clientSetting).getOptions() != null) {
            count = ((StringValue)item.clientSetting).getOptions().length;
         }

         float estH = Math.min(165.0F, (searchable?27.0F:4.0F) + (float)count * 17.0F + 6.0F);
         this.popoverY = y + estH > (float)(this.height - 10)?Math.max(10.0F, y - estH - 22.0F):y;
      }
   }

   private void openMorePopover() {
      if(this.popoverIsMoreMenu) {
         this.closePopover();
      } else {
         this.popoverVideoOption = null;
         this.popoverClientItem = null;
         this.popoverSkinItem = null;
         this.popoverIsMoreMenu = true;
         this.popoverSearchable = false;
         this.popoverSearchText = "";
         this.popoverScrollY = 0.0F;
         this.popoverW = 166.0F;
         this.popoverX = Math.max(10.0F, (float)(this.moreBtnX + this.moreBtnSize) - this.popoverW);
         this.popoverY = (float)(this.moreBtnY + this.moreBtnSize + 4);
      }
   }

   private void closePopover() {
      this.popoverVideoOption = null;
      this.popoverClientItem = null;
      this.popoverSkinItem = null;
      this.popoverIsMoreMenu = false;
      this.popoverSearchable = false;
      this.popoverSearchText = "";
      this.popoverScrollY = 0.0F;
   }

   private boolean hasActivePopover() {
      return this.popoverIsMoreMenu || this.popoverVideoOption != null || this.popoverClientItem != null || this.popoverSkinItem != null;
   }

   private void beginVideoSliderDrag(Options opt, float trackX, float trackW, int mouseX) {
      this.activeVideoSliderDrag = opt;
      this.activeClientSliderDrag = null;
      this.activeSoundSliderDrag = null;
      this.dragStartX = trackX;
      this.dragWidth = Math.max(10.0F, trackW);
      this.applySliderAt(mouseX);
   }

   private void beginClientSliderDrag(ClientItem item, float trackX, float trackW, int mouseX) {
      this.activeClientSliderDrag = item;
      this.activeVideoSliderDrag = null;
      this.activeSoundSliderDrag = null;
      this.dragStartX = trackX;
      this.dragWidth = Math.max(10.0F, trackW);
      this.applySliderAt(mouseX);
   }

   private void beginSoundSliderDrag(SoundCategory cat, float trackX, float trackW, int mouseX) {
      this.activeSoundSliderDrag = cat;
      this.activeVideoSliderDrag = null;
      this.activeClientSliderDrag = null;
      this.dragStartX = trackX;
      this.dragWidth = Math.max(10.0F, trackW);
      this.applySliderAt(mouseX);
   }

   private void handleActiveSliderDrag(int mouseX) {
      if(this.activeVideoSliderDrag != null || this.activeClientSliderDrag != null || this.activeSoundSliderDrag != null) {
         if(Mouse.isButtonDown(0)) {
            this.applySliderAt(mouseX);
         } else {
            if(this.activeVideoSliderDrag != null || this.activeSoundSliderDrag != null) {
               this.game_settings_1.saveOptions();
            }

            this.activeVideoSliderDrag = null;
            this.activeClientSliderDrag = null;
            this.activeSoundSliderDrag = null;
         }
      }
   }

   private void applySliderAt(int mouseX) {
      float norm = MathHelper.clamp_float(((float)mouseX - this.dragStartX) / this.dragWidth, 0.0F, 1.0F);
      if(this.activeVideoSliderDrag != null) {
         this.game_settings_1.setOptionFloatValue(this.activeVideoSliderDrag, this.activeVideoSliderDrag.denormalizeValue(norm));
      } else if(this.activeClientSliderDrag != null) {
         ClientSettingsCatalog.setDoubleNormalized(this.activeClientSliderDrag, norm);
      } else if(this.activeSoundSliderDrag != null) {
         this.game_settings_1.setSoundLevel(this.activeSoundSliderDrag, norm);
      }

   }

   @Override
   public void mouseClickMove(int x, int y, int button, long time) {
      if (button != 0) return;
      if (scrollGrab >= 0) {
         float view = gridBottom - gridTop;
         float thumb = Math.max(18, view * view / Math.max(1, gridTotalHeight));
         gridScrollY = (y - gridTop - scrollGrab) * (gridTotalHeight - view) / Math.max(1, view - thumb);
         clampGridScroll();
         scrollTarget = gridScrollY;
      }
      if (dragPack != null && Math.abs(y - dragPackY) >= 4) draggingPack = true;
   }

   private GridEntry packTarget(int x, int y) {
      if (!inGridViewport(x, y)) return null;
      for (Object obj : laidOutEntries) {
         GridEntry row = (GridEntry)obj;
         if ((row.packEntry != null || row.isDefaultPack) && y >= row.y && y < row.y + row.h) return row;
      }
      return null;
   }

   private void drawPackDrag(int x, int y) {
      if (!draggingPack || dragPack == null) return;
      if (y < gridTop + 12) scrollTarget -= 180 * UiAnimation.dt();
      if (y > gridBottom - 12) scrollTarget += 180 * UiAnimation.dt();
      GridEntry target = packTarget(x, y);
      if (target != null) {
         float line = target.y + (y > target.y + target.h / 2 && !target.isDefaultPack ? target.h : 0);
         GlassRenderer.drawRoundedRect(gridX, line - 1, gridW, 2, 1, UiTheme.accentSoftGlow());
      }
      GlassRenderer.drawRoundedBox(gridX + 5, y - 10, gridW - 10, 20, 4, 0xEE121123, UiTheme.accentColor(), 1);
      WebOptionWidgets.drawFittedCentered(dragPack.getResourcePackName(), gridX + 8, y - 10, gridW - 16, 20, -1, true);
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      if (state == 0) {
         scrollGrab = -1;
         if (dragPack != null) {
            GridEntry target = packTarget(mouseX, mouseY);
            if (draggingPack && target != null) {
               if (target.packActiveSide || target.isDefaultPack) {
                  List<Entry> active = packsHelper.getSelectedPacks();
                  int slot = target.isDefaultPack ? active.size() : target.packIndex + (mouseY > target.y + target.h / 2 ? 1 : 0);
                  int from = active.indexOf(dragPack);
                  if (from >= 0 && from < slot) slot--;
                  if (from < 0) {
                     packsHelper.addPack(dragPack, false);
                     from = active.indexOf(dragPack);
                  }
                  if (from >= 0 && slot != from) packsHelper.moveSelected(from, slot - from);
               } else packsHelper.removePack(dragPack);
            } else if (!draggingPack && target != null && target.packEntry == dragPack && !target.packActiveSide) {
               packsHelper.addPack(dragPack, true);
            }
            draggingPack = false;
            dragPack = null;
         }
      }
      if(state == 0 && (this.activeVideoSliderDrag != null || this.activeClientSliderDrag != null || this.activeSoundSliderDrag != null)) {
         if(this.activeSoundSliderDrag != null) {
            this.playClickSound();
         }

         if(this.activeVideoSliderDrag != null || this.activeSoundSliderDrag != null) {
            this.game_settings_1.saveOptions();
         }

         this.activeVideoSliderDrag = null;
         this.activeClientSliderDrag = null;
         this.activeSoundSliderDrag = null;
      }

      if(state == 0 && this.draggingSkinModel) {
         this.draggingSkinModel = false;
         this.skinStatusHint = "";
      }

      super.mouseReleased(mouseX, mouseY, state);
   }

   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (!guiScalePickerOpen && activeKeybindListen == null && !hasActivePopover()) {
         if (keyCode == Keyboard.KEY_F && isCtrlKeyDown()) {
            searchFocused = true;
            compactDetail = false;
            return;
         }
         if (keyCode == Keyboard.KEY_ESCAPE && compactDetail) {
            compactDetail = false;
            return;
         }
         if (searchFocused && keyCode == Keyboard.KEY_V && isCtrlKeyDown()) {
            String next = searchQuery + net.minecraft.util.ChatAllowedCharacters.filterAllowedCharacters(getClipboardString());
            searchQuery = next.substring(0, Math.min(80, next.length()));
            return;
         }
         if (searchFocused && keyCode == Keyboard.KEY_RETURN) {
            searchFocused = false;
            return;
         }
         if (keyCode == Keyboard.KEY_ESCAPE && hasQuery()) {
            searchFocused = false;
            searchQuery = "";
            return;
         }
      }
      if(this.guiScalePickerOpen) {
         if(keyCode == 1) {
            this.closeGuiScalePicker(true);
         }

      } else if(this.activeKeybindListen != null) {
         if(keyCode == 1) {
            this.activeKeybindListen = null;
            return;
         } else if(keyCode != 0) {
            this.game_settings_1.setOptionKeyBinding(this.activeKeybindListen, keyCode);
         } else if(typedChar > 0) {
            this.game_settings_1.setOptionKeyBinding(this.activeKeybindListen, typedChar + 256);
         }

         this.activeKeybindListen = null;
         KeyBinding.resetKeyBindingArrayAndHash();
         this.rebuildControlsTabs();
         this.game_settings_1.saveOptions();
         this.playClickSound();
      } else {
         if(this.hasActivePopover() && this.popoverSearchable) {
            if(keyCode == 1) {
               this.closePopover();
               return;
            }

            if(keyCode == 14 && !this.popoverSearchText.isEmpty()) {
               this.popoverSearchText = this.popoverSearchText.substring(0, this.popoverSearchText.length() - 1);
               this.popoverScrollY = 0.0F;
               return;
            }

            if(isCtrlKeyDown() && keyCode == 30) {
               this.popoverSearchText = "";
               return;
            }

            if(Character.isLetterOrDigit(typedChar) || typedChar == 32 || typedChar == 120 || typedChar == 45 || typedChar == 95) {
               this.popoverSearchText = this.popoverSearchText + typedChar;
               this.popoverScrollY = 0.0F;
               return;
            }
         }

         if(this.searchFocused) {
            if(keyCode == 1) {
               if(!this.searchQuery.isEmpty()) {
                  this.searchQuery = "";
                  this.gridScrollY = 0.0F;
               } else {
                  this.searchFocused = false;
               }

               return;
            }

            if(keyCode == 14 && !this.searchQuery.isEmpty()) {
               this.searchQuery = this.searchQuery.substring(0, this.searchQuery.length() - 1);
               this.gridScrollY = 0.0F;
               return;
            }

            if(isCtrlKeyDown() && keyCode == 30) {
               this.searchQuery = "";
               return;
            }

            if(Character.isLetterOrDigit(typedChar) || typedChar == 32 || typedChar == 45 || typedChar == 95) {
               if (searchQuery.length() < 80) this.searchQuery = this.searchQuery + typedChar;
               this.gridScrollY = 0.0F;
               return;
            }
         }

         if(keyCode == 1) {
            if(this.hasActivePopover()) {
               this.closePopover();
            } else {
               this.game_settings_1.saveOptions();
               this.beginClose();
            }
         } else {
            super.keyTyped(typedChar, keyCode);
         }
      }
   }

   private void handleSidebarClick(int id) {
      if(id != 101 && id != 9001 && id != 100 && id != 106 && id != 110 && id != 102 && id != 105 && id != 103) {
         if(id == 8675309) {
            this.playRandomSecretSound();
            this.mc.entityRenderer.activateNextShader();
         }
      } else {
         this.playClickSound();
         persistedSidebarSection = id;
         this.sidebar.rebuild(persistedSidebarSection);
         this.searchQuery = "";
         this.gridScrollY = 0.0F;
         this.activeKeybindListen = null;
         if(id == 100) {
            this.rebuildControlsTabs();
         } else if(id == 105 && !this.packsHelper.hasPendingChanges()) {
            this.packsHelper.refreshFromRepository(this.mc);
         }

         this.closePopover();
      }
   }

   void resetRow(GridEntry row) {
      if (!studio.modified(game_settings_1, row)) return;
      if (row.videoOption != null) {
         OptionDefaults.reset(game_settings_1, row.videoOption);
         if (row.videoOption == Options.GUI_SCALE || row.videoOption == Options.FORCE_UNICODE_FONT) applyGuiScaleReload();
      } else if (row.clientItem != null && row.clientItem.setting != null) {
         row.clientItem.setting.resetToDefault();
         if (row.clientItem.colorModule != null) row.clientItem.colorModule.applyThemePresetNow();
      } else if (row.soundCategory != null) {
         game_settings_1.setSoundLevel(row.soundCategory, 1);
      } else if (row.keyBinding != null) {
         bind(row.keyBinding, row.keyBinding.getKeyCodeDefault());
      }
      playClickSound();
   }

   void bind(KeyBinding key, int code) {
      game_settings_1.setOptionKeyBinding(key, code);
      activeKeybindListen = null;
      KeyBinding.resetKeyBindingArrayAndHash();
      rebuildControlsTabs();
      game_settings_1.saveOptions();
   }

   void inspectBinding(KeyBinding binding) {
      if (activeKeybindListen != null) return;
      for (Object obj : laidOutEntries) {
         GridEntry row = (GridEntry)obj;
         if (row.keyBinding == binding) {
            inspected = row;
            scrollTarget = gridScrollY + row.y - gridTop - 8;
            activeKeybindListen = binding;
            return;
         }
      }
   }

   private void applyGuiScaleReload() {
      ScaledResolution sr = new ScaledResolution(this.mc);
      this.setWorldAndResolution(this.mc, sr.getScaledWidth(), sr.getScaledHeight());
      GuiScaleListener.postGuiScale();
   }

   private void resolveShaderBlocker() {
      if(Config.isAntialiasing() || Config.isAntialiasingConfigured()) {
         this.game_settings_1.ofAaLevel = 0;
      }

      if(Config.isAnisotropicFiltering()) {
         this.game_settings_1.ofAfLevel = 1;
      }

      if(Config.isFastRender()) {
         this.game_settings_1.ofFastRender = false;
      }

      if(this.game_settings_1.anaglyph) {
         this.game_settings_1.anaglyph = false;
      }

      this.game_settings_1.saveOptions();
      this.syncShadersList();
   }

   private String shaderBlockerMessage() {
      return !Config.isAntialiasing() && !Config.isAntialiasingConfigured()?(Config.isAnisotropicFiltering()?Lang.get("of.message.shaders.af1") + " " + Lang.get("of.message.shaders.af2"):(Config.isFastRender()?Lang.get("of.message.shaders.fr1") + " " + Lang.get("of.message.shaders.fr2"):(Config.getGameSettings().anaglyph?Lang.get("of.message.shaders.an1") + " " + Lang.get("of.message.shaders.an2"):null))):Lang.get("of.message.shaders.aa1") + " " + Lang.get("of.message.shaders.aa2");
   }

   private void openShadersFolder() {
      try {
         if(System.getProperty("os.name").toLowerCase().contains("win")) {
            Runtime.getRuntime().exec(String.format("cmd.exe /C start \"Open file\" \"%s\"", new Object[]{Shaders.shaderPacksDir.getAbsolutePath()}));
            return;
         }
      } catch (IOException var3) {
         ;
      }

      try {
         Desktop.getDesktop().browse(Shaders.shaderPacksDir.toURI());
      } catch (Throwable var2) {
         Sys.openURL("file://" + Shaders.shaderPacksDir.getAbsolutePath());
      }

   }

   public void confirmClicked(boolean flag, int id) {
      this.mc.displayGuiScreen(this);
      if(id == 109 && flag && this.mc.theWorld != null) {
         this.mc.theWorld.getWorldInfo().setDifficultyLocked(true);
      } else if(id == 9999 && flag) {
         this.game_settings_1.resetSettings();
      }

   }

   public String getDifficultyText(EnumDifficulty enumDifficulty) {
      ChatComponentText chatComponentText = new ChatComponentText("");
      chatComponentText.appendSibling(new ChatComponentTranslation("options.difficulty", new Object[0]));
      chatComponentText.appendText(": ");
      chatComponentText.appendSibling(new ChatComponentTranslation(enumDifficulty.getDifficultyResourceKey(), new Object[0]));
      return chatComponentText.getFormattedText();
   }

   private boolean inGridViewport(int mouseX, int mouseY) {
      return mouseX >= this.gridX && mouseX <= this.gridX + this.gridW && mouseY >= this.gridTop && mouseY <= this.gridBottom;
   }

   private void clampGridScroll() {
      float viewH = (float)Math.max(1, this.gridBottom - this.gridTop);
      float maxScroll = Math.max(0.0F, this.gridTotalHeight - viewH);
      this.gridScrollY = MathHelper.clamp_float(this.gridScrollY, 0.0F, maxScroll);
   }

   private int hitSegment(float x, float y, float w, float h, int count, int mouseX, int mouseY) {
      if(count > 0 && RenderUtil.isHovered(x, y, w, h, mouseX, mouseY)) {
         float pad = 2.0F;
         float segW = (w - pad * 2.0F) / (float)count;
         int idx = (int)(((float)mouseX - (x + pad)) / Math.max(1.0F, segW));
         return idx >= 0 && idx < count?idx:-1;
      } else {
         return -1;
      }
   }

   private float smoothHover(String key, boolean hovered) {
      float prev = this.hoverAnim.containsKey(key)?((Float)this.hoverAnim.get(key)).floatValue():0.0F;
      float next = UiTheme.smoothState(prev, hovered?1.0F:0.0F);
      this.hoverAnim.put(key, Float.valueOf(next));
      return next;
   }

   private float smoothSwitch(String key, boolean active) {
      float prev = this.switchAnim.containsKey(key)?((Float)this.switchAnim.get(key)).floatValue():(active?1.0F:0.0F);
      float next = UiTheme.smoothState(prev, active?1.0F:0.0F);
      this.switchAnim.put(key, Float.valueOf(next));
      return next;
   }

   private void playClickSound() {
      this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
   }

   private void playRandomSecretSound() {
      SoundHandler soundHandler = this.mc.getSoundHandler();
      SoundEventAccessorComposite composite = soundHandler.getRandomSoundFromCategories(new SoundCategory[]{SoundCategory.ANIMALS, SoundCategory.BLOCKS, SoundCategory.MOBS, SoundCategory.PLAYERS, SoundCategory.WEATHER});
      if(composite != null) {
         soundHandler.playSound(PositionedSoundRecord.create(composite.getSoundEventLocation(), 0.5F));
      }

   }

   private static String clean(String raw, String fallback) {
      return raw != null && !raw.trim().isEmpty()?(raw.endsWith("...")?raw.substring(0, raw.length() - 3):raw):fallback;
   }

   static final class GridEntry {
      final boolean isSectionHeader;
      final boolean isActionPair;
      final boolean isResetButton;
      final boolean isShaderBlocker;
      final boolean isShaderRow;
      final boolean isShaderActions;
      final String id;
      final String title;
      final String badge;
      final Options videoOption;
      final ClientItem clientItem;
      final KeyBinding keyBinding;
      final SoundCategory soundCategory;
      final int soundPreset;
      final int soundToolId;
      final SkinItem skinItem;
      final Language languageEntry;
      final Entry packEntry;
      final boolean packActiveSide;
      final int packIndex;
      final boolean isDefaultPack;
      final boolean isChatPreview;
      final int chatToolId;
      final int shaderIndex;
      float x;
      float y;
      float w;
      float h;

      private GridEntry(boolean isSectionHeader, boolean isActionPair, boolean isResetButton, boolean isShaderBlocker, boolean isShaderRow, boolean isShaderActions, String id, String title, String badge, Options videoOption, ClientItem clientItem, KeyBinding keyBinding, SoundCategory soundCategory, int soundPreset, int soundToolId, SkinItem skinItem, Language languageEntry, Entry packEntry, boolean packActiveSide, int packIndex, boolean isDefaultPack, boolean isChatPreview, int chatToolId, int shaderIndex) {
         this.isSectionHeader = isSectionHeader;
         this.isActionPair = isActionPair;
         this.isResetButton = isResetButton;
         this.isShaderBlocker = isShaderBlocker;
         this.isShaderRow = isShaderRow;
         this.isShaderActions = isShaderActions;
         this.id = id;
         this.title = title;
         this.badge = badge;
         this.videoOption = videoOption;
         this.clientItem = clientItem;
         this.keyBinding = keyBinding;
         this.soundCategory = soundCategory;
         this.soundPreset = soundPreset;
         this.soundToolId = soundToolId;
         this.skinItem = skinItem;
         this.languageEntry = languageEntry;
         this.packEntry = packEntry;
         this.packActiveSide = packActiveSide;
         this.packIndex = packIndex;
         this.isDefaultPack = isDefaultPack;
         this.isChatPreview = isChatPreview;
         this.chatToolId = chatToolId;
         this.shaderIndex = shaderIndex;
      }

      static GuiOptions.GridEntry section(String id, String title, String badge) {
         return new GuiOptions.GridEntry(true, false, false, false, false, false, id, title, badge, (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry videoCard(Options opt) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "v_" + opt.name(), "", "", opt, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      boolean isPerformance() {
         return id.startsWith("pm_");
      }

      static GridEntry performance(String id, String title, String description) {
         return new GridEntry(false, false, false, false, false, false, id, title, description,
            null, null, null, null, -1, -1, null, null, null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry clientCard(ClientItem item) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "c_" + item.id, "", "", (Options)null, item, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry keybindCard(KeyBinding kb) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "kb_" + kb.getKeyDescription(), "", "", (Options)null, (ClientItem)null, kb, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry soundCategoryCard(SoundCategory cat) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "sc_" + cat.getCategoryName(), "", "", (Options)null, (ClientItem)null, (KeyBinding)null, cat, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry soundPresetCard(int preset, String title, String desc) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "sp_" + preset, title, desc, (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, preset, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry soundToolCard(int toolId, String title, String desc) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "st_" + toolId, title, desc, (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, toolId, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry skinCard(SkinItem item) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "sk_" + item.id, "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, item, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry languageCard(Language lang) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "lg_" + lang.getLanguageCode(), "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, lang, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry packCard(Entry entry, boolean activeSide, int index) {
         String prefix = activeSide?"pa_":"pv_";
         return new GuiOptions.GridEntry(false, false, false, false, false, false, prefix + entry.getResourcePackName(), "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, entry, activeSide, index, false, false, -1, -1);
      }

      static GuiOptions.GridEntry defaultPackCard() {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "p_default", "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, true, -1, true, false, -1, -1);
      }

      static GuiOptions.GridEntry chatPreviewCard() {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "chat_preview", "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, true, -1, -1);
      }

      static GuiOptions.GridEntry chatToolCard(int toolId, String title, String desc) {
         return new GuiOptions.GridEntry(false, false, false, false, false, false, "ct_" + toolId, title, desc, (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, toolId, -1);
      }

      static GuiOptions.GridEntry actionPair() {
         return new GuiOptions.GridEntry(false, true, false, false, false, false, "anim_actions", "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry resetButton() {
         return new GuiOptions.GridEntry(false, false, true, false, false, false, "reset_video", "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry shaderBlocker(String message) {
         return new GuiOptions.GridEntry(false, false, false, true, false, false, "shader_blocker", message, "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }

      static GuiOptions.GridEntry shaderRow(int index, String label) {
         return new GuiOptions.GridEntry(false, false, false, false, true, false, "shader_" + index, label, "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, index);
      }

      static GuiOptions.GridEntry shaderActions() {
         return new GuiOptions.GridEntry(false, false, false, false, false, true, "shader_actions", "", "", (Options)null, (ClientItem)null, (KeyBinding)null, (SoundCategory)null, -1, -1, (SkinItem)null, (Language)null, (Entry)null, false, -1, false, false, -1, -1);
      }
   }
}
