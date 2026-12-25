package net.augustus.ui.config;

import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.clickgui.ClickGuiWindow;
import net.augustus.clickgui.CreateConfigScreen;
import net.augustus.config.ConfigAutosave;
import net.augustus.config.ConfigManager;
import net.augustus.config.ModuleConfigStorage;
import net.augustus.config.share.ConfigShareCodec;
import net.augustus.config.share.ConfigShareImportScreen;
import net.augustus.config.share.ConfigShareLink;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.settings.options.NotificationCategoryOption;
import net.augustus.ui.modern.components.ModernButton;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.ui.notifications.NotificationManager;
import net.augustus.ui.widgets.SmoothScrollBar;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.file.ClientFileUtil;
import net.augustus.utils.file.ClientPaths;
import net.augustus.utils.file.DirectoryWatchService;
import net.augustus.utils.render.BlurComponent;
import net.augustus.utils.render.ScrollFadeCompositor;
import java.awt.Desktop;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.network.PacketThreadUtil;
import org.lwjgl.opengl.GL11;

public class ConfigSystemPanel extends ClickGuiWindow {
   static final String CONFIGS_DIRECTORY = ClientPaths.CLIENT_DIR + File.separator + "configs";
   private static final float MY_CONFIGS_HEADER_WIDTH = FontManager.consolas32.getStringWidth("Local Configs");
   private static final float CREATE_BUTTON_WIDTH = FontManager.consolas32.getStringWidth("Create");
   private static final float LOAD_BUTTON_WIDTH = FontManager.consolas32.getStringWidth("Load");
   private static final float SAVE_BUTTON_WIDTH = FontManager.consolas32.getStringWidth("Save");
   private static final float FOLDER_BUTTON_WIDTH = FontManager.consolas32.getStringWidth("Folder");
   private static final float REFRESH_BUTTON_WIDTH = FontManager.consolas32.getStringWidth("Refresh");
   private static final float DELETE_BUTTON_WIDTH = FontManager.consolas32.getStringWidth("Delete");
   private static final float CREATE_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth("Create");
   private static final float LOAD_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth("Load");
   private static final float SAVE_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth("Save");
   private static final float FOLDER_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth("Folder");
   private static final float REFRESH_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth("Refresh");
   private static final float DELETE_BUTTON_SMALL_WIDTH = FontManager.consolas30.getStringWidth("Delete");

   /**
    * Name a shared config gets when the code carries no usable {@code Config_Name}. Lower case and ASCII so it
    * also survives case-insensitive file systems and the panel's own name rules.
    */
   private static final String DEFAULT_IMPORT_NAME = "imported";
   private static final int IMPORT_NAME_MAX_LENGTH = 32;

   

   /**
    * Windows refuses to create a file whose base name is one of these, even with a {@code .json} extension, so
    * a config imported from a shared code that happens to be called "aux" would fail at write time otherwise.
    */
   private static final String RESERVED_FILE_NAMES = "|CON|PRN|AUX|NUL|COM1|COM2|COM3|COM4|COM5|COM6|COM7|COM8|COM9|LPT1|LPT2|LPT3|LPT4|LPT5|LPT6|LPT7|LPT8|LPT9|";

   public final CopyOnWriteArrayList<AbstractConfigListItem> userConfigs = new CopyOnWriteArrayList<>();
   public final CopyOnWriteArrayList<AbstractConfigListItem> onlineConfigs = new CopyOnWriteArrayList<>();
   private final SmoothScrollBar userConfigsScrollBar = new SmoothScrollBar();
   private final SmoothScrollBar onlineConfigsScrollBar = new SmoothScrollBar();
   private final CustomFontUtil itemFont = FontManager.interSemiBold;
   private final CustomFontUtil headerFont = FontManager.interBold;
   private final ModernButton createButton = new ModernButton();
   private final ModernButton loadButton = new ModernButton();
   private final ModernButton saveButton = new ModernButton();
   private final ModernButton folderButton = new ModernButton();
   private final ModernButton refreshButton = new ModernButton();
   private final ModernButton deleteButton = new ModernButton();
   private final ModernButton shareButton = new ModernButton();
   private final ModernButton importButton = new ModernButton();
   private int userConfigsScrollOffset = 0;
   private int onlineConfigsScrollOffset = 0;
   private boolean onlineTab = false;
   private volatile String selectedOnlineConfigName;
   public CompletableFuture<Boolean> onlineDownloadFuture;
   // Tracked by name: list entries are recreated whenever a config file changes (file watcher, refresh, save),
   // so holding on to the item object made the highlight silently disappear after such a rebuild.
   private volatile String selectedConfigName;
   public CompletableFuture refreshFuture;
   private boolean initialLoadTriggered = false;

   /**
    * Applies the ClickGUI open/close envelope to one ARGB at the point of draw.
    *
    * <p>WHY the panel needs this on top of its inherited shell fade: {@code ClickGuiWindow.drawWindow}
    * already fades the window chrome, but this panel's inner list separator, the "Local Configs" header,
    * every config row and its scrollbar are painted by this class, so without it they would stay bright over
    * the fading shell for the whole ~290 ms close.
    *
    * <p>The colours passed to the shared helpers here are always RAW tokens; the envelope is applied once, at
    * the argument position, so nothing is faded twice. Only alpha moves - the row geometry, the scissor rects
    * and the scroll offsets are untouched.
    */
   private static int faded(int argb) {
      // Settled overlay (everything except the ~288 ms open/close transition): skip the arithmetic.
      return screenTransition() >= 0.999F ? argb : fadedArgb(argb);
   }

   public ConfigSystemPanel(String title, int x, int y, int width, int height) {
      super(title, x, y, width, height);
      DirectoryWatchService.watch(CONFIGS_DIRECTORY)
         .onCreate(path -> this.onLocalConfigFileModified(((Path)path).toFile()))
         .onDelete(path -> this.onLocalConfigFileDeleted((Path)path))
         .register();
   }

   private void scanLocalConfigDirectory() {
      this.userConfigs.clear();
      try {
         File[] files = new File(CONFIGS_DIRECTORY).listFiles(file -> !file.isDirectory() && file.getName().endsWith(".json"));
         if (files != null) {
            for (File file : files) {
               this.loadLocalConfigEntry(file);
            }
         }
      } catch (Exception ignored) {
      }
      this.sortUserConfigs();
   }

   private void scanOnlineConfigDirectory() {
      List<AbstractConfigListItem> items = new ArrayList<>();
      try {
         File[] files = new File(ConfigManager.ONLINE_CONFIGS_DIRECTORY).listFiles(file -> !file.isDirectory() && file.getName().endsWith(".json"));
         if (files != null) {
            for (File file : files) {
               String name = file.getName().substring(0, file.getName().length() - 5);
               String[] info = Augustus.getInstance().getConfigManager().moduleConfigStorage.getConfigHeaderInfo(name, "onlineConfigs");
               items.add(new AbstractConfigListItem(name, info == null ? "" : info[info.length - 1], info == null ? "" : info[1], info == null ? "" : info[2], false) {
                  @Override
                  public void loadConfig() {
                     Augustus.getInstance().getConfigManager().snapshotAll();
                     Augustus.getInstance().getConfigManager().moduleConfigStorage.loadConfig(this.getConfigName(), "onlineConfigs");
                  }
               });
            }
         }
      } catch (Exception ignored) {
      }
      items.sort(Comparator.comparing(item -> item.getConfigName().toLowerCase(Locale.ROOT)));
      this.onlineConfigs.clear();
      this.onlineConfigs.addAll(items);
   }

   public void downloadOnlineConfigs() {
      if (this.onlineDownloadFuture != null && !this.onlineDownloadFuture.isDone()) {
         notifyConfigStatus("The download is still running...", NotificationLevel.INFO);
         return;
      }

      notifyConfigStatus("Started online configs download...", NotificationLevel.INFO);
      this.onlineDownloadFuture = CompletableFuture.supplyAsync(ConfigManager::downloadOnlineConfigs);
      this.onlineDownloadFuture.thenAccept(success -> {
         this.reloadAllConfigs();
         PacketThreadUtil.runOnMainThreadImmediate(
            () -> notifyConfigStatus(
               success ? "Finished online configs download." : "Failed to download online configs.",
               success ? NotificationLevel.INFO : NotificationLevel.ERROR
            )
         );
      });
   }

   private void onLocalConfigFileModified(File file) {
      // Autosave rewrites the active config through a temp file + atomic move, so the watcher reports a
      // delete plus a create for a file that is perfectly fine. Rebuilding the row on those echoes is what
      // made the config blink while it was being autosaved, so our own writes are skipped here.
      if (net.augustus.config.ModuleConfigStorage.isRecentSelfWrite(file)) {
         return;
      }
      this.removeConfigEntryForFile(file);
      this.loadLocalConfigEntry(file);
      this.sortUserConfigs();
   }

   private void onLocalConfigFileDeleted(Path path) {
      File file = path.toFile();
      if (net.augustus.config.ModuleConfigStorage.isRecentSelfWrite(file)) {
         return;
      }
      this.removeConfigEntryForFile(file);
   }

   private void sortUserConfigs() {
      this.userConfigs.sort(Comparator.comparing(item -> item.getConfigName().toLowerCase()));
   }

   private void removeConfigEntryForFile(File file) {
      String fileName = file.getName();
      int dotIdx = fileName.lastIndexOf('.');
      String name = dotIdx >= 0 ? fileName.substring(0, dotIdx) : fileName;
      this.userConfigs.stream()
         .filter(item -> item.getConfigName().equals(name))
         .findFirst()
         .ifPresent(this.userConfigs::remove);
      this.sortUserConfigs();
   }

   private void loadLocalConfigEntry(File file) {
      String fileName = file.getName();
      if (!fileName.endsWith(".json")) {
         return;
      }
      try {
         String configName = fileName.substring(0, fileName.length() - 5);
         String[] header = Augustus.getInstance().getConfigManager().moduleConfigStorage.getConfigHeaderInfo(configName, "configs");
         String date = header != null && header.length > 1 ? header[1] : "";
         String time = header != null && header.length > 2 ? header[2] : "";
         String editableStr = header != null && header.length == 5 ? header[3] : "true";
         String author = header != null && header.length >= 4 ? (header.length == 5 ? header[4] : header[3]) : "";
         // WHY an existing row is left alone: rebuilding it would throw away a live row object, and the new
         // row restarts its fade-in, so every save or autosave made the config name blink. A full rescan
         // ({@code scanLocalConfigDirectory}) clears the list first, so metadata still refreshes on Refresh
         // and whenever the panel is opened.
         if (this.userConfigs.stream().anyMatch(item -> item.getConfigName().equals(configName))) {
            return;
         }
         this.userConfigs.add(new UserConfigListItem(configName, author, date, time, Boolean.parseBoolean(editableStr)));
      } catch (Exception e) {
         e.printStackTrace();
         if (mc.theWorld != null) {
            notifyConfigStatus("Failed to load config: " + file.getName(), NotificationLevel.ERROR);
         }
      }
   }

   public static void notifyConfigStatus(String message, NotificationLevel level) {
      if (mc.theWorld != null) {
         ChatUtil.sendChat(message);
         if (Augustus.getInstance().getModuleManager().notifications.isToggled() && NotificationCategoryOption.CONFIG_SYSTEM.isSelected()) {
            NotificationManager.pushNotification("Configsystem", message, level);
         }
      }
   }

   /**
    * Draws the autosave state at the right end of the "Local Configs" header.
    *
    * <p>WHY this is visible at all: the autosave writes on its own after a short pause, so without a state
    * readout it looks like nothing was stored and people keep pressing Save out of doubt. The dot tells the
    * three states apart at a glance: grey = off, amber = pending write, green = already on disk.</p>
    */
   private void drawAutosaveStatus(float listWidth) {
      boolean enabled = ConfigAutosave.isAutosaveEnabled();
      boolean dirty = ConfigAutosave.isDirty();
      String activeName = ConfigAutosave.getActiveName();
      String text;
      int dotColor;
      if (!enabled) {
         text = "Autosave off";
         dotColor = 0xFF94A3B8;
      } else if (dirty) {
         text = "Saving...";
         dotColor = 0xFFFACC15;
      } else if (ConfigAutosave.getLastSavedAt() > 0L) {
         text = activeName != null
            ? activeName + " · " + new SimpleDateFormat("HH:mm:ss").format(new Date(ConfigAutosave.getLastSavedAt()))
            : "Saved " + new SimpleDateFormat("HH:mm:ss").format(new Date(ConfigAutosave.getLastSavedAt()));
         dotColor = 0xFF4ADE80;
      } else if (activeName != null) {
         text = "Autosave on";
         dotColor = 0xFF4ADE80;
      } else {
         text = "No config loaded";
         dotColor = 0xFF94A3B8;
      }

      CustomFontUtil font = FontManager.interRegular;
      if (font == null) {
         return;
      }
      float textWidth = font.getStringWidth(text);
      float dotX = Math.max(90.0F, listWidth - 24.0F - textWidth - 9.0F);
      float centerY = 34.0F + 24.0F;
      float dotSize = 4.0F;
      GlassRenderer.drawRoundedRect(dotX, centerY - dotSize * 0.5F, dotSize, dotSize, dotSize * 0.5F, faded(dotColor));
      font.drawString(text, (double)(dotX + dotSize + 5.0F), (double)(centerY - font.getFontHeight() * 0.5F), faded(UiTheme.TEXT_MUTED));
   }

   @Override
   public void drawWindow(int mouseX, int mouseY, float partialTicks) {
      super.drawWindow(mouseX, mouseY, partialTicks);
      if (!this.isVisible()) {
         return;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      GL11.glPushMatrix();
      GL11.glScaled(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
      mouseX *= sr.getScaleFactor();
      mouseY *= sr.getScaleFactor();
      GL11.glPushMatrix();
      mouseX -= this.getX();
      mouseY -= this.getY();
      GL11.glTranslatef((float)this.getX(), (float)this.getY(), 0.0F);

      int listWidth = this.getWidth() * 3 / 4;
      int sidebarWidth = this.getWidth() - listWidth;
      if (!this.isClassicStyle() && !ClientManagers.moduleManager.clickGui.isWindowBlurActive() && ClientManagers.moduleManager.clickGui.isPanelBlurActive()) {
         float blurRadius = ClientManagers.moduleManager.clickGui.getBlurRadius();
         float corner = this.isFullScreen() ? 0.0F : (float)this.cornerRadius;
         GlassRenderer.drawLiquidGlassSurface(0.0F, 34.0F, (float)listWidth, (float)(this.getHeight() - 34), 0.0F, 0.0F, 0.0F, corner, blurRadius, UiTheme.BORDER_THICKNESS, faded(UiTheme.glassBorderColor()));
         GlassRenderer.drawLiquidGlassSurface((float)listWidth, 34.0F, (float)sidebarWidth, (float)(this.getHeight() - 34), 0.0F, 0.0F, corner, 0.0F, blurRadius, UiTheme.BORDER_THICKNESS, faded(UiTheme.glassBorderColor()));
      }

      GlassRenderer.drawSeparator((float)listWidth, 34.0F, (float)listWidth, (float)this.getHeight(), UiTheme.SEPARATOR_THICKNESS, faded(UiTheme.GLASS_DIVIDER));
      GlassRenderer.drawSeparator(0.0F, 82.0F, (float)listWidth, 82.0F, UiTheme.SEPARATOR_THICKNESS, faded(UiTheme.GLASS_DIVIDER));

      GL11.glEnable(GL11.GL_SCISSOR_TEST);
      RenderUtil.scissorRectScaled(
         (float)this.getX(),
         (float)this.getY(),
         (float)(this.getX() + this.getWidth()),
         (float)(this.getY() + this.getHeight()),
         1.0
      );

      float localTabW = this.headerFont.getStringWidth("Local Configs");
      float onlineTabX = 16.0F + localTabW + 18.0F;
      float onlineTabW = this.headerFont.getStringWidth("Online Configs");
      this.headerFont.drawVerticallyCenteredString(
         "Local Configs", 16.0, 34.0, 44.0, faded(!this.onlineTab ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED)
      );
      this.headerFont.drawVerticallyCenteredString(
         "Online Configs", (double)onlineTabX, 34.0, 44.0, faded(this.onlineTab ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED)
      );
      float activeTabX = this.onlineTab ? onlineTabX : 16.0F;
      float activeTabW = this.onlineTab ? onlineTabW : localTabW;
      GlassRenderer.drawRoundedRect(activeTabX, 78.0F, activeTabW, 2.0F, 1.0F, faded(this.onlineTab ? UiTheme.accentColor() : UiTheme.accentSoftGlow()));
      this.drawAutosaveStatus((float)listWidth);

      RenderUtil.scissorRectScaled(
         (float)(this.getX() + this.cornerRadius),
         (float)(this.getY() + 90),
         (float)(this.getX() + listWidth - 3),
         (float)(this.getY() + this.getHeight() - this.cornerRadius),
         1.0
      );

      int bottomLimit = this.getHeight() - this.cornerRadius;
      List<AbstractConfigListItem> displayedConfigs = this.onlineTab ? this.onlineConfigs : this.userConfigs;
      SmoothScrollBar activeScrollBar = this.onlineTab ? this.onlineConfigsScrollBar : this.userConfigsScrollBar;
      int activeScrollOffset = this.onlineTab ? this.onlineConfigsScrollOffset : this.userConfigsScrollOffset;
      String activeSelectedName = this.onlineTab ? this.selectedOnlineConfigName : this.selectedConfigName;
      boolean fadeCaptured = ScrollFadeCompositor.beginRegion(
         (float)(this.getX() + this.cornerRadius), 90.0F + (float)this.getY(), (float)(listWidth - this.cornerRadius - 3), (float)(bottomLimit - 90)
      );
      int offsetY = 0;
      int itemAreaWidth = listWidth - 28;
      int itemHeight = 32;
      try {
         for (AbstractConfigListItem item : displayedConfigs) {
            int itemX = 14;
            int itemY = 92 + offsetY + activeScrollOffset;
            if (itemY + itemHeight >= 80 && itemY <= bottomLimit + 10) {
               boolean isSelected = item.getConfigName().equals(activeSelectedName);
               boolean rowHover = RenderUtil.isHovered((float)itemX, (float)itemY, (float)itemAreaWidth, (float)itemHeight, mouseX, mouseY);
               String animKey = (this.onlineTab ? "csp_online_" : "csp_") + item.getConfigName();
               float selT = UiAnimation.smoothState("csp_sel_" + animKey, isSelected ? 1.0F : 0.0F, 16.0F);
               float hovT = UiAnimation.smoothState("csp_hov_" + animKey, rowHover ? 1.0F : 0.0F, 16.0F);
               int border = UiTheme.lerpArgb(UiTheme.GLASS_BORDER, UiTheme.withAlpha(UiTheme.accentSoftGlow(), 225), Math.max(selT, hovT * 0.75F));
               GlassRenderer.drawGlassCardWithHover((float)itemX, (float)itemY, (float)itemAreaWidth, (float)itemHeight, UiTheme.CARD_RADIUS, hovT, selT, 0.0F, 0.0F, (float)mouseX, (float)mouseY, faded(UiTheme.accentColor()), faded(border), UiTheme.BORDER_THICKNESS);
               if (selT > 0.05F) {
                  GlassRenderer.drawRoundedRect((float)(itemX + 3), (float)(itemY + 6), 3.0F, (float)(itemHeight - 12), 1.5F, faded(UiTheme.withAlpha(UiTheme.accentColor(), Math.round(240.0F * selT))));
               }
               item.renderItem(itemX + 14 + Math.round(selT * 4.0F), itemY + (itemHeight - (int)this.itemFont.getFontHeight()) / 2, itemAreaWidth - 28, itemHeight, mouseX, mouseY, this.itemFont, isSelected);
            }
            offsetY += 38;
         }
      } finally {
         if (fadeCaptured) {
            float topFade = activeScrollOffset < -4 ? 12.0F : 0.0F;
            float bottomFade = (92 + offsetY + activeScrollOffset) > bottomLimit ? 22.0F : 0.0F;
            ScrollFadeCompositor.endAndComposite(
               (float)this.cornerRadius, 90.0F, (float)(listWidth - this.cornerRadius - 3), (float)(bottomLimit - 90), topFade, bottomFade
            );
         }
      }

      activeScrollBar.drawVerticalBar(listWidth - 11, 90, listWidth - 4, bottomLimit, 90 - activeScrollOffset, offsetY, faded(UiTheme.accentColor()));
      activeScrollOffset = activeScrollBar.updateScrollOffset(
         offsetY, 90, bottomLimit, activeScrollOffset, 0, 90, listWidth, bottomLimit - 90, mouseX, mouseY
      );
      if (this.onlineTab) {
         this.onlineConfigsScrollOffset = activeScrollOffset;
      } else {
         this.userConfigsScrollOffset = activeScrollOffset;
      }

      RenderUtil.scissorRectScaled(
         (float)(this.getX() + listWidth + 3),
         (float)(this.getY() + 36),
         (float)(this.getX() + this.getWidth() - this.cornerRadius),
         (float)(this.getY() + this.getHeight() - this.cornerRadius),
         1.0
      );

      float btnX = (float)listWidth + 16.0F;
      float btnW = Math.max(80.0F, (float)sidebarWidth - 32.0F);
      this.createButton.render(btnX, 46.0F, btnW, 28.0F, "Create", LucideIcon.PLUS, ModernButton.Variant.PRIMARY, mouseX, mouseY);
      this.loadButton.render(btnX, 82.0F, btnW, 28.0F, "Load", LucideIcon.UPLOAD, ModernButton.Variant.GLASS, mouseX, mouseY);
      this.saveButton.render(btnX, 118.0F, btnW, 28.0F, "Save", LucideIcon.DOWNLOAD, ModernButton.Variant.GLASS, mouseX, mouseY);
      this.folderButton.render(btnX, 154.0F, btnW, 28.0F, "Folder", LucideIcon.FOLDER, ModernButton.Variant.GLASS, mouseX, mouseY);
      this.refreshButton.render(btnX, 190.0F, btnW, 28.0F, this.onlineTab ? "Download" : "Refresh", this.onlineTab ? LucideIcon.DOWNLOAD : LucideIcon.REFRESH_CW, ModernButton.Variant.GLASS, mouseX, mouseY);

      float deleteY = (float)(this.getHeight() - 42);
      // Share/Import continue the same 36 px button column below Refresh, but only when the window is tall
      // enough for them to end above Delete - a resized (short) configs window keeps its old five-button
      // column instead of overlapping the danger button.
      if (this.hasRoomForShareActions(deleteY)) {
         this.shareButton.render(btnX, 226.0F, btnW, 28.0F, "Share", LucideIcon.COPY, ModernButton.Variant.GLASS, mouseX, mouseY);
         this.importButton.render(btnX, 262.0F, btnW, 28.0F, "Import", LucideIcon.CLIPBOARD, ModernButton.Variant.GLASS, mouseX, mouseY);
      }

      this.deleteButton.render(btnX, deleteY, btnW, 28.0F, "Delete", LucideIcon.TRASH_2, ModernButton.Variant.DANGER, mouseX, mouseY);

      GL11.glDisable(GL11.GL_SCISSOR_TEST);
      if (this.isMouseOver(0, 0, this.getWidth(), bottomLimit, mouseX, mouseY)) {
         for (AbstractConfigListItem item : displayedConfigs) {
            item.renderTooltip();
         }
      }

      GL11.glPopMatrix();
      GL11.glPopMatrix();
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      if (this.isVisible()) {
         super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      }
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      if (this.isVisible()) {
         super.mouseReleased(mouseX, mouseY, state);
         this.userConfigsScrollBar.mouseReleased(mouseX, mouseY, state);
         this.onlineConfigsScrollBar.mouseReleased(mouseX, mouseY, state);
      }
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (!this.isVisible()) {
         return;
      }

      super.mouseClicked(mouseX, mouseY, mouseButton);
      ScaledResolution sr = new ScaledResolution(mc);
      mouseX *= sr.getScaleFactor();
      mouseY *= sr.getScaleFactor();
      mouseX -= this.getX();
      mouseY -= this.getY();

      int listWidth = this.getWidth() * 3 / 4;

      if (mouseButton == 0 && mouseY >= 34 && mouseY <= 82) {
         float localTabW = this.headerFont.getStringWidth("Local Configs");
         float onlineTabX = 16.0F + localTabW + 18.0F;
         float onlineTabW = this.headerFont.getStringWidth("Online Configs");
         if (mouseX >= 10 && mouseX <= 16.0F + localTabW + 8.0F) {
            this.onlineTab = false;
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
            return;
         }
         if (mouseX >= onlineTabX - 8.0F && mouseX <= onlineTabX + onlineTabW + 8.0F) {
            this.onlineTab = true;
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
            return;
         }
      }

      if (mouseButton == 0 && Augustus.getInstance().isConfigEditingEnabled() && this.createButton.isHovered(mouseX, mouseY)) {
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         mc.displayGuiScreen(new CreateConfigScreen(Augustus.getInstance().getClickGui()));
      }

      AbstractConfigListItem selectedConfig = this.getSelectedConfig();
      AbstractConfigListItem selectedOnline = this.getSelectedOnlineConfig();
      if (mouseButton == 0 && this.loadButton.isHovered(mouseX, mouseY)) {
         if (this.onlineTab && selectedOnline != null) {
            Augustus.getInstance().getConfigManager().snapshotAll();
            Augustus.getInstance().getConfigManager().moduleConfigStorage.loadConfig(selectedOnline.getConfigName(), "onlineConfigs");
         } else if (!this.onlineTab && selectedConfig != null) {
            Augustus.getInstance().getConfigManager().snapshotAll();
            Augustus.getInstance().getConfigManager().moduleConfigStorage.loadConfig(selectedConfig.getConfigName(), "configs");
         }
      }

      if (mouseButton == 0
         && !this.onlineTab
         && Augustus.getInstance().isConfigEditingEnabled()
         && this.saveButton.isHovered(mouseX, mouseY)
         && selectedConfig != null) {
         String configName = selectedConfig.getConfigName();
         ModuleConfigStorage storage = Augustus.getInstance().getConfigManager().moduleConfigStorage;
         storage.saveConfig(configName, "configs", selectedConfig.isEditable());
         this.loadLocalConfigEntry(new File(storage.getDirectoryPath() + File.separator + "configs", configName + ".json"));
         this.sortUserConfigs();
      }

      if (mouseButton == 0 && this.folderButton.isHovered(mouseX, mouseY)) {
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         try {
            Desktop.getDesktop().open(new File(new File(ClientPaths.CLIENT_DIR + "/configs").getAbsolutePath()));
         } catch (Exception e) {
            notifyConfigStatus("Error opening folder", NotificationLevel.ERROR);
         }
      }

      if (mouseButton == 0 && this.refreshButton.isHovered(mouseX, mouseY)) {
         if (this.onlineTab) {
            this.downloadOnlineConfigs();
         } else {
            if (this.refreshFuture == null || this.refreshFuture.isDone()) {
               this.refreshFuture = CompletableFuture.runAsync(this::reloadAllConfigs);
            }
            notifyConfigStatus("Refreshing local configs...", NotificationLevel.INFO);
         }
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
      }

      if (mouseButton == 0 && !this.onlineTab && this.hasRoomForShareActions((float)(this.getHeight() - 42))) {
         if (this.shareButton.isHovered(mouseX, mouseY)) {
            this.shareSelectedConfig();
         }

         if (this.importButton.isHovered(mouseX, mouseY)) {
            this.beginShareImport();
         }
      }

      if (mouseButton == 0 && !this.onlineTab && this.deleteButton.isHovered(mouseX, mouseY) && selectedConfig != null) {
         String configName = selectedConfig.getConfigName();
         if (this.refreshFuture == null || this.refreshFuture.isDone()) {
            this.refreshFuture = CompletableFuture.runAsync(() -> {
               ClientFileUtil.moveToTrashOrDelete(new File(CONFIGS_DIRECTORY + File.separator + configName + ".json"));
               if (configName.equals(this.selectedConfigName)) {
                  this.selectedConfigName = null;
               }
               this.reloadAllConfigs();
            });
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
            notifyConfigStatus("Config moved to trash bin: §c" + configName, NotificationLevel.ERROR);
         }
      }

      (this.onlineTab ? this.onlineConfigsScrollBar : this.userConfigsScrollBar).mouseClicked(mouseX, mouseY, mouseButton);

      int listLeft = this.getX() + this.cornerRadius;
      int listTop = this.getY() + 90;
      int listRight = this.getX() + listWidth - 3;
      int listBottom = this.getY() + this.getHeight() - this.cornerRadius;
      boolean inList = this.isMouseWithinBounds(listLeft, listTop, listRight, listBottom, mouseX + this.getX(), mouseY + this.getY());
      if (inList) {
         int rowW = listWidth - 28;
         int y = 92 + (this.onlineTab ? this.onlineConfigsScrollOffset : this.userConfigsScrollOffset);
         for (AbstractConfigListItem item : (this.onlineTab ? this.onlineConfigs : this.userConfigs)) {
            if (mouseButton == 0 && RenderUtil.isHovered(14.0F, (float)y, (float)rowW, 32.0F, mouseX, mouseY)) {
               if (this.onlineTab) {
                  this.selectedOnlineConfigName = item.getConfigName();
               } else {
                  this.selectedConfigName = item.getConfigName();
               }
            }
            item.mouseClicked(mouseX, mouseY, mouseButton);
            y += 38;
         }
      }
   }

   public ConfigSystemPanel initPanel() {
      super.closeWindow();
      return this;
   }

   private void reloadAllConfigs() {
      this.scanLocalConfigDirectory();
      this.scanOnlineConfigDirectory();
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (this.isVisible()) {
         super.keyTyped(typedChar, keyCode);
      }
   }

   public void onPanelOpened() {
      if (!this.initialLoadTriggered || this.refreshFuture == null || this.refreshFuture.isDone()) {
         this.initialLoadTriggered = true;
         this.refreshFuture = CompletableFuture.runAsync(this::reloadAllConfigs);
      }
   }

   public void ensureConfigsLoaded() {
      if (!this.initialLoadTriggered) {
         this.initialLoadTriggered = true;
         this.refreshFuture = CompletableFuture.runAsync(this::reloadAllConfigs);
      }
   }

   @Override
   protected boolean usesPanelBlurLayout() {
      return true;
   }

   public AbstractConfigListItem getSelectedConfig() {
      String name = this.selectedConfigName;
      if (name == null) {
         return null;
      }

      for (AbstractConfigListItem item : this.userConfigs) {
         if (item.getConfigName().equals(name)) {
            return item;
         }
      }

      return null;
   }

   public void setSelectedConfig(AbstractConfigListItem item) {
      this.selectedConfigName = item == null ? null : item.getConfigName();
   }

   public AbstractConfigListItem getSelectedOnlineConfig() {
      String name = this.selectedOnlineConfigName;
      if (name == null) {
         return null;
      }
      for (AbstractConfigListItem item : this.onlineConfigs) {
         if (item.getConfigName().equals(name)) {
            return item;
         }
      }
      return null;
   }

   public void setSelectedOnlineConfig(AbstractConfigListItem item) {
      this.selectedOnlineConfigName = item == null ? null : item.getConfigName();
   }

   public void loadSelectedOnlineConfig() {
      AbstractConfigListItem selected = this.getSelectedOnlineConfig();
      if (selected != null && ConfigAutosave.flush(false)) {
         Augustus.getInstance().getConfigManager().snapshotAll();
         Augustus.getInstance().getConfigManager().moduleConfigStorage.loadConfig(selected.getConfigName(), "onlineConfigs");
      } else if (selected != null) {
         notifyConfigStatus("Could not save the current profile.", NotificationLevel.ERROR);
      }
   }

   public void openCreateConfigScreen() {
      if (Augustus.getInstance().isConfigEditingEnabled()) {
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         mc.displayGuiScreen(new CreateConfigScreen(Augustus.getInstance().getClickGui()));
      }
   }

   public void loadSelectedConfig() {
      AbstractConfigListItem selected = this.getSelectedConfig();
      if (selected != null && ConfigAutosave.flush(false)) {
         Augustus.getInstance().getConfigManager().snapshotAll();
         Augustus.getInstance().getConfigManager().moduleConfigStorage.loadConfig(selected.getConfigName(), "configs");
      } else if (selected != null) {
         notifyConfigStatus("Could not save the current profile.", NotificationLevel.ERROR);
      }
   }

   public void unloadCurrentConfig() {
      String unloadedName = ConfigAutosave.getActiveName();
      if (unloadedName == null) return;
      if (!ConfigAutosave.flush(false)) {
         notifyConfigStatus("Could not save the current profile.", NotificationLevel.ERROR);
         return;
      }
      // Stop autosave before disabling modules, or unloading rewrites the profile with everything off.
      ConfigAutosave.clearActive();
      if (Augustus.getInstance() != null && Augustus.getInstance().getModuleManager() != null) {
         net.augustus.modules.ModuleManager mm = Augustus.getInstance().getModuleManager();
         for (Object obj : mm.getModules()) {
            if (!(obj instanceof net.augustus.modules.Module)) {
               continue;
            }
            net.augustus.modules.Module m = (net.augustus.modules.Module)obj;
            if (m == mm.clickGui || m == mm.clientSettings || m == mm.irc || m == mm.noDiscordRPC) {
               continue;
            }
            if (m.isToggled()) {
               m.setToggled(false, false);
            }
         }
          Augustus.getInstance().getConfigManager().saveAllAsync();
      }
      this.selectedConfigName = null;
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      String msg = unloadedName.isEmpty()
         ? "Config descargada (módulos desactivados)"
         : ("Config descargada: §d" + unloadedName);
      notifyConfigStatus(msg, NotificationLevel.INFO);
   }

   public void saveSelectedConfig() {
      AbstractConfigListItem selectedConfig = this.getSelectedConfig();
      if (Augustus.getInstance().isConfigEditingEnabled() && selectedConfig != null) {
         String configName = selectedConfig.getConfigName();
         ModuleConfigStorage storage = Augustus.getInstance().getConfigManager().moduleConfigStorage;
         storage.saveConfig(configName, "configs", selectedConfig.isEditable());
         this.loadLocalConfigEntry(new File(storage.getDirectoryPath() + File.separator + "configs", configName + ".json"));
         this.sortUserConfigs();
      }
   }

   public void openConfigsFolder() {
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
      try {
         Desktop.getDesktop().open(new File(new File(ClientPaths.CLIENT_DIR + "/configs").getAbsolutePath()));
      } catch (Exception e) {
         notifyConfigStatus("Error opening folder", NotificationLevel.ERROR);
      }
   }

   public void refreshConfigsAsync() {
      if (this.refreshFuture == null || this.refreshFuture.isDone()) {
         this.refreshFuture = CompletableFuture.runAsync(this::reloadAllConfigs);
      }
      notifyConfigStatus("Refreshing local configs...", NotificationLevel.INFO);
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
   }

   public void deleteSelectedConfig() {
      AbstractConfigListItem selected = this.getSelectedConfig();
      if (selected == null || refreshFuture != null && !refreshFuture.isDone()) return;
      String name = selected.getConfigName();
      if (name.equalsIgnoreCase(ConfigAutosave.getActiveName())) {
         notifyConfigStatus("Unload this profile before deleting it.", NotificationLevel.WARNING);
         return;
      }
      File file = new File(CONFIGS_DIRECTORY, name + ".json");
      ClientFileUtil.moveToTrashOrDelete(file);
      if (file.exists()) {
         notifyConfigStatus("Could not delete " + name, NotificationLevel.ERROR);
         return;
      }
      selectedConfigName = null;
      removeConfigEntryForFile(file);
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      notifyConfigStatus("Deleted: " + name, NotificationLevel.INFO);
   }

   // ---------------------------------------------------------------------------------------------
   // Share / Import (self-contained config codes)
   // ---------------------------------------------------------------------------------------------

   /**
    * True when a config row is selected, so a host can grey out or hide the Share action.
    */
   public boolean isConfigSelected() {
      return this.selectedConfigName != null;
   }

   public void shareSelectedConfig() {
      shareSelectedConfig(true);
   }

   /** Sharing a selection must never serialize an unrelated, currently active profile. */
   public void shareSelectedConfig(boolean online) {
      AbstractConfigListItem selected = this.getSelectedConfig();
      if (selected == null) {
         notifyConfigStatus("Selecciona una config para compartirla", NotificationLevel.WARNING);
         return;
      }

      String name = selected.getConfigName();
      ModuleConfigStorage storage = Augustus.getInstance().getConfigManager().moduleConfigStorage;
      notifyConfigStatus("Reading " + name + "…", NotificationLevel.INFO);
      CompletableFuture.supplyAsync(() -> ConfigShareCodec.encode(ConfigHubData.read(storage, name, null).toString()))
         .whenComplete((code, failure) -> PacketThreadUtil.runOnMainThreadImmediate(() -> {
            if (failure != null) {
               notifyConfigStatus("Cannot share " + name + ": " + describe(failure), NotificationLevel.ERROR);
            } else if (online) {
               this.shareLink(code);
            } else if (copyToClipboard(code)) {
               notifyConfigStatus("Code copied: " + name, NotificationLevel.INFO);
            } else {
               notifyConfigStatus("Clipboard unavailable", NotificationLevel.ERROR);
            }
         }));
   }

   private void shareLink(String code) {
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
      // The thing that gets copied is a LINK, not the code: a real config is ~250 000 characters of Base64 and
      // no chat client survives that (see ConfigShareLink for the full reasoning and the hosts involved).
      // The upload is asynchronous, so this click answers twice: once now, so pressing Share is never silent,
      // and once with the outcome.
      final String shareCode = code;
      notifyConfigStatus("Creando el enlace de la config...", NotificationLevel.INFO);
      ConfigShareLink.createAsync(shareCode, link -> {
         if (!copyToClipboard(link)) {
            notifyConfigStatus("Enlace listo: §d" + link, NotificationLevel.WARNING);
            return;
         }
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
         notifyConfigStatus("Enlace copiado: §d" + link, NotificationLevel.INFO);
      }, failure -> {
         // Offline, or every host refused: the code itself always works without a network, so sharing degrades
         // to what it used to do instead of failing outright.
         if (!copyToClipboard(shareCode)) {
            notifyConfigStatus("§c" + failure, NotificationLevel.ERROR);
            return;
         }
         notifyConfigStatus("§e" + failure + "§f · código copiado (" + shareCode.length() + " caracteres)",
               NotificationLevel.WARNING);
      });
   }

   /**
    * Opens the paste-a-code-or-link dialog. All of its UI lives in {@link ConfigShareImportScreen}; this panel
    * only provides the entry point so a host (configs tab bar, detached window) does not have to know how the
    * import is presented.
    */
   public void beginShareImport() {
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
      GuiScreen parent = mc.currentScreen != null ? mc.currentScreen : Augustus.getInstance().getClickGui();
      mc.displayGuiScreen(new ConfigShareImportScreen(parent, this));
   }

   /**
    * Writes an imported config JSON as a <b>new</b> config file and returns the name it was given.
    *
    * <p>Robustness rules, all here so every entry point (dialog, future CLI) shares them:
    * <ul>
    *   <li>the name comes from {@code Config_Header.Config_Name}, is sanitized down to
    *       {@code [A-Za-z0-9 _-]} and trimmed (the same alphabet {@code ConfigNameValidator} accepts);</li>
    *   <li>an existing name is never reused: {@code -2}, {@code -3}... is appended instead, so importing the
    *       same code twice cannot destroy an edited config;</li>
    *   <li>the header name is rewritten to the final file name, otherwise the list row and the file would
    *       disagree about what the config is called;</li>
    *   <li>the write goes through {@code ModuleConfigStorage.writeJsonFile}, the same atomic tmp+move writer
    *       and pretty Gson the save path uses.</li>
    * </ul>
    *
    * @return the name of the created config (without the {@code .json} extension)
    * @throws IllegalArgumentException when the JSON or the file could not be used; the message is user-facing
    */
   public String importSharedConfigJson(String configJson) {
      if (configJson == null || configJson.trim().isEmpty()) {
         throw new IllegalArgumentException("La config importada está vacía");
      }

      JsonObject json;
      try {
         json = new JsonParser().parse(configJson).getAsJsonObject();
      } catch (Throwable invalidJson) {
         throw new IllegalArgumentException("El JSON de la config no se pudo leer (está incompleto o dañado)");
      }

      return writeNewProfile(json, suggestedImportedConfigName(json));
   }

   public String previewSharedConfig(String text) {
      JsonObject json = new JsonParser().parse(text).getAsJsonObject();
      int count = ConfigHubData.modules(json).entrySet().size();
      String name = sanitizeImportedConfigName(suggestedImportedConfigName(json));
      String version = "2";
      if (json.has("Config_Header") && json.get("Config_Header").isJsonObject()) {
         JsonObject header = json.getAsJsonObject("Config_Header");
         if (header.has("Config_Version")) version = header.get("Config_Version").getAsString();
      }
      return ("2".equals(version) ? "" : "Formato distinto · ") + name + " · " + count + " módulos · v" + version;
   }

   synchronized String writeNewProfile(JsonObject json, String suggestedName) {
      ConfigHubData.modules(json);
      String name = this.uniqueImportedConfigName(sanitizeImportedConfigName(suggestedName));
      if (!json.has("Config_Header") || !json.get("Config_Header").isJsonObject()) {
         json.add("Config_Header", new JsonObject());
      }
      json.getAsJsonObject("Config_Header").addProperty("Config_Name", name);

      File target = new File(CONFIGS_DIRECTORY, name + ".json");
      try {
         Augustus.getInstance().getConfigManager().moduleConfigStorage.writeJsonFile(target, json);
      } catch (Throwable writeFailure) {
         throw new IllegalArgumentException("No se pudo escribir la config importada: " + describe(writeFailure));
      }
      if (!target.isFile() || target.length() == 0L) {
         throw new IllegalArgumentException("No se pudo escribir la config importada en " + target.getName());
      }
      return name;
   }

   /**
    * Applies a freshly imported config and refreshes the list. Called by the import dialog once
    * {@link #importSharedConfigJson(String)} returned.
    *
    * <p>WHY the quiet load: the import already reported its own success, so a second "Config loaded" toast for
    * the same click would read as two events. The loading itself still goes through the Load button's path
    * ({@code ModuleConfigStorage.loadConfig}), so reporting, fallbacks and module re-sort stay identical.
    */
   public void onShareImported(String configName) {
      if (configName == null || configName.isEmpty()) {
         return;
      }
      try {
         Augustus.getInstance().getConfigManager().moduleConfigStorage.loadConfig(configName, "configs", false);
      } catch (Throwable failure) {
         notifyConfigStatus("Config importada, pero no se pudo aplicar: §c" + describe(failure), NotificationLevel.ERROR);
      }
      this.refreshConfigsAndSelect(configName);
   }

   /**
    * Rescans the configs folder off the render thread (like Refresh/Delete already do) and selects the named
    * config once the scan is done, on the main thread where {@code selectedConfig} is read by the draw loop.
    */
   public void refreshConfigsAndSelect(final String configName) {
      Runnable scan = () -> {
         this.reloadAllConfigs();
         PacketThreadUtil.runOnMainThreadImmediate(() -> {
            AbstractConfigListItem found = this.userConfigs.stream()
               .filter(item -> item.getConfigName().equalsIgnoreCase(configName))
               .findFirst()
               .orElse(null);
            if (found != null) {
               this.selectedConfigName = found.getConfigName();
            }
         });
      };
      CompletableFuture previous = this.refreshFuture;
      if (previous != null && !previous.isDone()) {
         // Chain a scan after the one already running instead of walking the folder twice in parallel, so the
         // freshly written file is always seen even if the running scan started before it existed.
         this.refreshFuture = previous.thenRunAsync(scan);
         return;
      }
      this.refreshFuture = CompletableFuture.runAsync(scan);
   }

   /**
    * True when the sidebar column has room for the two extra actions. The configs window can be resized
    * shorter than the 380 px it opens with, and Share/Import must never be drawn on top of Delete.
    */
   private boolean hasRoomForShareActions(float deleteY) {
      return deleteY > 296.0F;
   }

   private String uniqueImportedConfigName(String base) {
      if (!this.importedConfigNameTaken(base)) {
         return base;
      }
      for (int suffix = 2; suffix < 1000; suffix++) {
         String candidate = base + "-" + suffix;
         if (!this.importedConfigNameTaken(candidate)) {
            return candidate;
         }
      }
      return base + "-" + System.currentTimeMillis();
   }

   private boolean importedConfigNameTaken(String name) {
      if (new File(CONFIGS_DIRECTORY, name + ".json").exists()) {
         return true;
      }
      // The directory watcher can lag one tick behind a file that was just written, so the loaded list counts
      // too. Case-insensitive because the file systems this client runs on are.
      return this.userConfigs.stream().anyMatch(item -> item.getConfigName().equalsIgnoreCase(name));
   }

   /**
    * Keeps only {@code [A-Za-z0-9 _-]}, trims, and falls back to {@value #DEFAULT_IMPORT_NAME}.
    *
    * <p>WHY strip instead of reject: the name arrives from someone else's config header, and refusing an import
    * because their config was called "PvP §red§" would be a worse outcome than importing it as "PvP red".
    */
   private static String sanitizeImportedConfigName(String raw) {
      StringBuilder builder = new StringBuilder();
      if (raw != null) {
         for (char c : raw.trim().toCharArray()) {
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == ' ' || c == '_' || c == '-') {
               builder.append(c);
            }
         }
      }
      String cleaned = builder.toString().trim();
      if (cleaned.length() > IMPORT_NAME_MAX_LENGTH) {
         cleaned = cleaned.substring(0, IMPORT_NAME_MAX_LENGTH).trim();
      }
      if (cleaned.isEmpty()) {
         cleaned = DEFAULT_IMPORT_NAME;
      }
      if (RESERVED_FILE_NAMES.contains("|" + cleaned.toUpperCase(Locale.ROOT) + "|")) {
         cleaned = cleaned + "_";
      }
      // Belt and braces: the panel's own validator stays the single source of truth for legal config names.
      return ConfigNameValidator.isValidConfigName(cleaned) ? cleaned : DEFAULT_IMPORT_NAME;
   }

   private static String suggestedImportedConfigName(JsonObject json) {
      if (json.has("Config_Header") && json.get("Config_Header").isJsonObject()) {
         JsonObject header = json.getAsJsonObject("Config_Header");
         if (header.has("Config_Name") && !header.get("Config_Name").isJsonNull()) {
            try {
               return header.get("Config_Name").getAsString();
            } catch (Throwable notAString) {
               return null;
            }
         }
      }
      return null;
   }

   private static boolean copyToClipboard(String text) {
      try {
         Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
         return true;
      } catch (Throwable clipboardUnavailable) {
         return false;
      }
   }

   private static String describe(Throwable failure) {
      if (failure == null) {
         return "error desconocido";
      }
      String message = failure.getMessage();
      return message != null && !message.isEmpty() ? message : failure.getClass().getSimpleName();
   }
}
