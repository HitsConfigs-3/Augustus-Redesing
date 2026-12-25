package net.augustus.ui.config;

import com.google.gson.JsonObject;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.augustus.Augustus;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.clickgui.MainClickGuiWindow;
import net.augustus.config.ConfigAutosave;
import net.augustus.config.ModuleConfigStorage;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.ui.modern.components.ModernButton;
import net.augustus.ui.modern.components.ModernSettingsPanel;
import net.augustus.ui.modern.components.ModernTextInput;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.ui.widgets.SmoothScrollBar;
import net.augustus.utils.file.ClientPaths;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.network.PacketThreadUtil;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** Content-space view shared by the normal and compact ClickGUI layouts. */
public final class ConfigHubView {
   private enum Page { LIBRARY, MORE, DELETE, COMPARE, HISTORY }
   private enum Action {
      FAVORITES("Favorites", LucideIcon.STAR), ONLINE("Online", LucideIcon.GLOBE), CREATE("Create", LucideIcon.PLUS),
      IMPORT("Import", LucideIcon.CLIPBOARD), FOLDER("Folder", LucideIcon.FOLDER),
      REFRESH("Refresh", LucideIcon.REFRESH_CW), UNLOAD("Unload", LucideIcon.CLOSE),
      LOAD("Load", LucideIcon.UPLOAD), SAVE("Save", LucideIcon.DOWNLOAD),
      COMPARE("Compare", LucideIcon.LAYOUT_COLUMNS), HISTORY("History", LucideIcon.ROTATE_CCW),
      MORE("More", LucideIcon.CHEVRON_RIGHT), BACK("Back", LucideIcon.ARROW_LEFT),
      DUPLICATE("Duplicate", LucideIcon.COPY), CODE("Copy code", LucideIcon.CLIPBOARD),
      LINK("Share link", LucideIcon.LINK), DELETE("Delete", LucideIcon.TRASH_2),
      CONFIRM("Delete profile", LucideIcon.TRASH_2), CANCEL("Cancel", LucideIcon.CLOSE);

      final String label;
      final LucideIcon icon;

      Action(String label, LucideIcon icon) {
         this.label = label;
         this.icon = icon;
      }
   }

   private static final Action[] MAIN = {Action.LOAD, Action.SAVE, Action.COMPARE, Action.HISTORY, Action.MORE};
   private static final Action[] EXTRA = {Action.BACK, Action.DUPLICATE, Action.CODE, Action.LINK, Action.DELETE};
   private static final int ROW = 50;
   private final EnumMap<Action, ModernButton> buttons = new EnumMap<>(Action.class);
   private final EnumSet<Action> visible = EnumSet.noneOf(Action.class);
   private final ModernTextInput search = new ModernTextInput();
   private final SmoothScrollBar scroll = new SmoothScrollBar();
   private final List<AbstractConfigListItem> rows = new ArrayList<>();
   private final SimpleDateFormat date = new SimpleDateFormat("dd MMM yyyy  HH:mm:ss", Locale.getDefault());
   private ConfigHubData data;
   private ConfigSystemPanel panel;
   private Page page = Page.LIBRARY;
   private String query = "";
   private String subject;
   private boolean favorites;
   private boolean online;
   private boolean focused;
   private long cursor;
   private int offset, left, right, top, bottom, mx, my;
   private List<ConfigHubData.Change> changes = Collections.emptyList();
   private List<Long> history = Collections.emptyList();
   private boolean pending;
   private String failure;
   private int request;

   public ConfigHubView() {
      for (Action action : Action.values()) buttons.put(action, new ModernButton());
   }

   private boolean library() {
      return page == Page.LIBRARY || page == Page.MORE;
   }

   public boolean focused() { return focused; }

   public boolean consumes(int key) {
      return focused || key == Keyboard.KEY_ESCAPE && page != Page.LIBRARY;
   }

   public void back() {
      page = Page.LIBRARY;
      focused = pending = false;
      subject = failure = null;
      changes = Collections.emptyList();
      history = Collections.emptyList();
      request++;
      resetScroll();
   }

   private void resetScroll() {
      offset = 0;
      scroll.resetPendingScroll();
   }

   private void clearFilters() {
      query = "";
      favorites = false;
      back();
   }

   public boolean keyTyped(char ch, int key) {
      if (key == Keyboard.KEY_ESCAPE && !focused && !library()) {
         back();
         return true;
      }
      if (!library()) return false;
      if (GuiScreen.isCtrlKeyDown() && key == Keyboard.KEY_F) {
         focused = true;
         cursor = System.currentTimeMillis();
         return true;
      }
      if (!focused) {
         if (key != Keyboard.KEY_ESCAPE || page == Page.LIBRARY) return false;
         back();
         return true;
      }
      if (key == Keyboard.KEY_ESCAPE && !query.isEmpty()) query = "";
      else if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) focused = false;
      else if (key == Keyboard.KEY_BACK && !query.isEmpty()) query = query.substring(0, query.length() - 1);
      else if (GuiScreen.isCtrlKeyDown() && key == Keyboard.KEY_V) {
         String text = GuiScreen.getClipboardString();
         query = text.substring(0, Math.min(80, text.length())).replaceAll("\\p{Cntrl}", "");
      } else if (ch >= 32 && ch != 127 && query.length() < 80) query += ch;
      cursor = System.currentTimeMillis();
      resetScroll();
      return true;
   }

   public void draw(MainClickGuiWindow host, ConfigSystemPanel panel, int x, int end, int height, int mouseX, int mouseY) {
      this.panel = panel;
      panel.ensureConfigsLoaded();
      if (data == null) {
         try {
            data = new ConfigHubData(new File(ClientPaths.CLIENT_DIR, "settings").toPath());
         } catch (IOException e) {
            data = new ConfigHubData();
            error("Could not read favorites.");
         }
      }
      mx = mouseX;
      my = mouseY;
      left = x;
      right = end;
      int width = right - left;
      visible.clear();
      if (page == Page.DELETE) {
         int y = Math.max(74, height / 2 - 25);
         text(FontManager.interSemiBold, "Delete " + subject + "?", x, y, width, 24, UiTheme.TEXT_PRIMARY);
         button(Action.CANCEL, x, y + 38, 92, true);
         button(Action.CONFIRM, x + 100, y + 38, 144, true);
         return;
      }
      if (library()) {
         drawLibraryHeader(width);
         bottom = height - 58;
         top = 144;
         drawActions(width, height - 44);
      } else {
         button(Action.BACK, left, 66, 80, true);
         String title = page == Page.COMPARE ? "Compare  /  " : "History  /  ";
         text(FontManager.interSemiBold, title + subject, left + 96, 66, width - 96, 28, UiTheme.TEXT_PRIMARY);
         String info = page == Page.COMPARE ? changes.size() + " differences   ·   In use  →  Saved"
            : "Select a version to restore it as a new profile.";
         text(FontManager.interSmall, pending ? "Reading profile…" : info, left, 100, width, 24, UiTheme.TEXT_SECONDARY);
         top = 130;
         bottom = height - 16;
      }
      if (bottom > top) drawList(host);
   }

   private void drawLibraryHeader(int width) {
      int action = width >= 530 ? 90 : width >= 380 ? 67 : 36;
      int fav = width >= 580 ? 112 : 34;
      int onlineW = width >= 580 ? 104 : 34;
      int inputWidth = width - 2 * action - fav - onlineW - 28;
      search.renderString(left, 66, inputWidth, 28, query, focused, inputWidth < 250 ? "Search\u2026" : "Search name or author",
         LucideIcon.SEARCH, true, mx, my, cursor, FontManager.interMedium);
      button(Action.ONLINE, right - 2 * action - fav - onlineW - 21, 66, onlineW, true);
      button(Action.FAVORITES, right - 2 * action - fav - 14, 66, fav, !online);
      button(Action.IMPORT, right - 2 * action - 7, 66, action, !online);
      button(Action.CREATE, right - action, 66, action, !online && Augustus.getInstance().isConfigEditingEnabled());

      String filter = query.trim().toLowerCase(Locale.ROOT);
      rows.clear();
      for (AbstractConfigListItem item : (online ? panel.onlineConfigs : panel.userConfigs)) {
         if (!online && favorites && !data.favorite(item.getConfigName())) continue;
         if (filter.isEmpty() || item.getConfigName().toLowerCase(Locale.ROOT).contains(filter)
            || item.getAuthor().toLowerCase(Locale.ROOT).contains(filter)) rows.add(item);
      }
      String active = ConfigAutosave.getActiveName();
      int tool = width >= 630 ? 88 : 32;
      button(Action.REFRESH, right - tool, 105, tool, !refreshing());
      button(Action.FOLDER, right - tool * 2 - 6, 105, tool, !online);
      int toolsLeft = right - tool * 2 - 6;
      if (active != null && !online) {
         toolsLeft -= 86;
         button(Action.UNLOAD, toolsLeft, 105, 80, true);
      }
      String count = refreshing() ? "Refreshing\u2026" : rows.size() + (online ? (rows.size() == 1 ? " online profile" : " online profiles") : (rows.size() == 1 ? " profile" : " profiles"));
      String state = online || active == null ? "" : "   \u00b7   Active: " + active + (ConfigAutosave.isDirty() ? " *" : "");
      text(FontManager.interMedium, count + state, left + 2, 105, toolsLeft - left - 9, 28, UiTheme.TEXT_SECONDARY);
   }

   private boolean refreshing() {
      if (online) {
         return panel.onlineDownloadFuture != null && !panel.onlineDownloadFuture.isDone();
      }
      return panel.refreshFuture != null && !panel.refreshFuture.isDone();
   }

   private AbstractConfigListItem selection() {
      AbstractConfigListItem selected = online ? panel.getSelectedOnlineConfig() : panel.getSelectedConfig();
      return selected != null && rows.contains(selected) ? selected : null;
   }

   private void drawActions(int width, int y) {
      AbstractConfigListItem selected = selection();
      Action[] actions = page == Page.MORE ? EXTRA : MAIN;
      int w = (width - 24) / 5;
      for (int i = 0; i < actions.length; i++) {
         Action action = actions[i];
         boolean enabled = selected != null && !pending && !refreshing();
         if (online) enabled = action == Action.LOAD && selected != null && !pending && !refreshing();
         if (action == Action.SAVE) enabled &= Augustus.getInstance().isConfigEditingEnabled();
         int x = left + (w + 6) * i;
         button(action, x, y, i == 4 ? right - x : w, enabled || action == Action.BACK);
      }
   }

   private void button(Action action, int x, int y, int w, boolean enabled) {
      ModernButton b = buttons.get(action);
      visible.add(action);
      b.setEnabled(enabled);
      ModernButton.Variant variant = ModernButton.Variant.GLASS;
      if (action == Action.CREATE || action == Action.LOAD || action == Action.ONLINE && online || action == Action.FAVORITES && favorites) variant = ModernButton.Variant.PRIMARY;
      if (action == Action.CONFIRM || action == Action.DELETE) variant = ModernButton.Variant.DANGER;
      float labelWidth = FontManager.interMedium.getStringWidth(action.label);
      boolean iconOnly = labelWidth + 8 > w;
      b.render(x, y, w, 28, iconOnly ? "" : action.label, iconOnly || labelWidth + 33 <= w ? action.icon : null, variant, mx, my);
   }

   public String tooltip() {
      for (Action action : visible) {
         if (!buttons.get(action).isHovered(mx, my)) continue;
         if (action == Action.LINK) return "Upload the saved profile to a public host";
         if (action == Action.CODE) return "Copy a share code without uploading";
         if (action == Action.SAVE) return "Save current settings to the selected profile";
         if (action == Action.ONLINE) return online ? "Show local profiles" : "Show online configs";
         if (action == Action.REFRESH) return online ? "Download the latest online configs" : "Rescan local profiles";
         return action.label;
      }
      return null;
   }

   private void drawList(MainClickGuiWindow host) {
      int count = library() ? rows.size() : page == Page.COMPARE ? changes.size() : history.size();
      int width = right - left;
      int height = bottom - top;
      int content = count * ROW;
      offset = Math.max(Math.min(0, height - content), Math.min(0, offset));
      if (count == 0 || pending || failure != null) {
         String hint = page == Page.COMPARE ? "No differences found." : page == Page.HISTORY ? "No backups yet. Save a change to create one."
            : refreshing() ? "Reading profiles…" : online ? (!query.isEmpty() ? "No matches." : "Press Refresh to download online configs.")
            : !query.isEmpty() || favorites ? "No matches. Clear search or favorites."
            : "Create a profile or import a shared code.";
         text(FontManager.interMedium, failure != null ? failure : pending ? "Working…" : hint,
            left + 8, top, width - 16, Math.min(height, 66), failure == null ? UiTheme.TEXT_SECONDARY : UiTheme.DANGER_ACCENT);
         return;
      }
      GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
      try {
         RenderUtil.scissorRectScaled(host.contentToScreenX(left), host.contentToScreenY(top),
            host.contentToScreenX(right), host.contentToScreenY(bottom), 1.0);
         for (int i = -offset / ROW; i < count; i++) {
            int y = top + offset + i * ROW;
            if (y >= bottom) break;
            int w = width - 14;
            boolean hot = my >= top && my < bottom && RenderUtil.isHovered(left, y, w, ROW - 5, mx, my);
            if (library()) drawProfile(rows.get(i), y, w, hot);
            else if (page == Page.HISTORY) {
               surface(y, w, hot, false);
               text(FontManager.interMedium, date.format(new Date(history.get(i))), left + 12, y, w - 134, ROW - 5, UiTheme.TEXT_PRIMARY);
               text(FontManager.interSmall, "Restore copy", left + w - 108, y, 103, ROW - 5, UiTheme.accentSoftGlow());
            } else {
               ConfigHubData.Change change = changes.get(i);
               surface(y, w, false, false);
               text(FontManager.interMedium, change.label, left + 12, y + 3, w - 24, 21, UiTheme.TEXT_PRIMARY);
               text(FontManager.interSmall, change.values, left + 12, y + 23, w - 24, 18, UiTheme.TEXT_SECONDARY);
            }
         }
      } finally {
         GL11.glPopAttrib();
      }
      scroll.drawVerticalBar(right - 8, top, right, bottom, top - offset, content, UiTheme.accentColor());
      offset = scroll.updateScrollOffset(content, top, bottom, offset, left, top, width, height, mx, my);
   }

   private void drawProfile(AbstractConfigListItem item, int y, int w, boolean hot) {
      String name = item.getConfigName();
      boolean selected = item == (online ? panel.getSelectedOnlineConfig() : panel.getSelectedConfig());
      boolean active = !online && name.equalsIgnoreCase(ConfigAutosave.getActiveName());
      surface(y, w, hot, selected);
      int icon = online ? UiTheme.accentSoftGlow()
         : (data.favorite(name) ? 0xFFFFCC65 : hot && mx < left + 38 ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED);
      (online ? LucideIcon.GLOBE : LucideIcon.STAR).drawCentered(left + 20, y + 22, 16, ClickGuiScreen.fadeArgb(icon));
      int available = w - 54 - (active ? 76 : 0);
      text(FontManager.interSemiBold, name, left + 41, y + 3, available, 21, UiTheme.TEXT_PRIMARY);
      String author = item.getAuthor();
      String updated = item.getUpdated();
      String detail = author.isEmpty() ? updated : updated.isEmpty() ? author : author + "   ·   " + updated;
      text(FontManager.interSmall, detail.isEmpty() ? (online ? "Online profile" : "Local profile") : detail, left + 41, y + 22, available, 18, UiTheme.TEXT_SECONDARY);
      if (active) {
         LucideIcon.CIRCLE_CHECK.drawCentered(left + w - 66, y + 22, 14, ClickGuiScreen.fadeArgb(UiTheme.enabledColor()));
         text(FontManager.interSmall, "Active", left + w - 54, y, 52, ROW - 5, UiTheme.enabledColor());
      }
   }

   private void surface(int y, int w, boolean hot, boolean selected) {
      int fill = selected ? UiTheme.withAlpha(UiTheme.accentColor(), 58) : hot ? 0x25FFFFFF : 0x85101420;
      int border = selected ? UiTheme.accentSoftGlow() : hot ? 0x55FFFFFF : UiTheme.GLASS_BORDER;
      GlassRenderer.drawRoundedBox(left, y, w, ROW - 5, UiTheme.cardRadius(),
         ClickGuiScreen.fadeArgb(fill), ClickGuiScreen.fadeArgb(border), 1);
   }

   private static void text(CustomFontUtil font, String label, int x, int y, int w, int h, int color) {
      if (w <= 0) return;
      font.drawVerticallyCenteredString(ModernSettingsPanel.trimToWidth(font, label, w), x, y, h, ClickGuiScreen.fadeArgb(color));
   }

   public void release(int x, int y, int button) {
      scroll.mouseReleased(x, y, button);
   }

   public void click(int x, int y, int button) throws IOException {
      if (button != 0 || panel == null) return;
      focused = library() && search.isHovered(x, y);
      if (focused) {
         if (search.isClearButtonHovered(x, y)) {
            query = "";
            resetScroll();
         }
         cursor = System.currentTimeMillis();
         return;
      }
      for (Action action : visible) {
         if (buttons.get(action).isHovered(x, y)) {
            act(action);
            return;
         }
      }
      if (page == Page.DELETE || pending || failure != null) return;
      scroll.mouseClicked(x, y, button);
      if (x < left || x >= right - 14 || y < top || y >= bottom) return;
      int at = y - top - offset;
      if (at < 0 || at % ROW >= ROW - 5) return;
      int index = at / ROW;
      if (library() && index < rows.size()) {
         AbstractConfigListItem item = rows.get(index);
         if (online) panel.setSelectedOnlineConfig(item);
         else if (x < left + 38) favorite(item.getConfigName());
         else panel.setSelectedConfig(item);
      } else if (page == Page.HISTORY && index < history.size()) {
         copy(subject, history.get(index));
      }
   }

   private void favorite(String name) {
      try {
         data.toggleFavorite(name);
      } catch (IOException e) {
         error("Could not save favorites.");
      }
   }

   private void act(Action action) {
      AbstractConfigListItem selected = selection();
      if (action == Action.ONLINE) {
         online = !online;
         favorites = false;
         resetScroll();
         return;
      }
      if (action == Action.REFRESH) {
         if (online) panel.downloadOnlineConfigs();
         else panel.refreshConfigsAsync();
         return;
      }
      if (action == Action.LOAD && online) {
         if (selected != null && !refreshing() && !pending) panel.loadSelectedOnlineConfig();
         return;
      }
      if (online && action != Action.BACK && action != Action.CANCEL) {
         return;
      }
      switch (action) {
         case CREATE: clearFilters(); panel.openCreateConfigScreen(); return;
         case IMPORT: clearFilters(); panel.beginShareImport(); return;
         case FOLDER: panel.openConfigsFolder(); return;
         case UNLOAD: panel.unloadCurrentConfig(); return;
         case FAVORITES: favorites = !favorites; resetScroll(); return;
         case CANCEL: case BACK: back(); return;
         default: break;
      }
      if (selected == null || refreshing() || pending) return;
      String name = selected.getConfigName();
      switch (action) {
         case LOAD: panel.loadSelectedConfig(); break;
         case SAVE: panel.saveSelectedConfig(); break;
         case MORE: page = Page.MORE; break;
         case DUPLICATE: copy(name, null); break;
         case CODE: case LINK: panel.shareSelectedConfig(action == Action.LINK); break;
         case HISTORY:
            page = Page.HISTORY;
            subject = name;
            async(() -> {
               try {
                  return ConfigHubData.history(new File(ConfigSystemPanel.CONFIGS_DIRECTORY).toPath(), name);
               } catch (IOException e) {
                  throw new IllegalStateException(e);
               }
            }, list -> history = list);
            break;
         case COMPARE:
            page = Page.COMPARE;
            subject = name;
            compare(name);
            break;
         case DELETE:
            if (name.equalsIgnoreCase(ConfigAutosave.getActiveName())) {
               error("Unload this profile before deleting it.");
               return;
            }
            subject = name;
            page = Page.DELETE;
            break;
         case CONFIRM:
            if (name.equals(subject)) {
               panel.deleteSelectedConfig();
               if (panel.getSelectedConfig() == null && data.favorite(name)) favorite(name);
            }
            back();
            break;
         default: break;
      }
   }

   private void compare(String name) {
      ModuleConfigStorage storage = Augustus.getInstance().getConfigManager().moduleConfigStorage;
      // Serializing touches live settings; only the saved file and diff go to a worker.
      ConfigAutosave.suspend();
      try {
         JsonObject live = storage.buildConfigJson(name, true).getAsJsonObject("Configuration");
         async(() -> ConfigHubData.compare(live, ConfigHubData.modules(ConfigHubData.read(storage, name, null))),
            result -> changes = result);
      } finally {
         ConfigAutosave.resume();
      }
   }

   private void copy(String name, Long stamp) {
      ModuleConfigStorage storage = Augustus.getInstance().getConfigManager().moduleConfigStorage;
      async(() -> panel.writeNewProfile(ConfigHubData.read(storage, name, stamp),
         name + (stamp == null ? " Copy" : " Restored")), created -> {
         clearFilters();
         panel.refreshConfigsAndSelect(created);
         ConfigSystemPanel.notifyConfigStatus("Created " + created, NotificationLevel.INFO);
      });
   }

   private <T> void async(Supplier<T> read, Consumer<T> done) {
      pending = true;
      failure = null;
      resetScroll();
      int id = ++request;
      CompletableFuture.supplyAsync(read).whenComplete((result, err) -> PacketThreadUtil.runOnMainThreadImmediate(() -> {
         if (id != request) return;
         pending = false;
         if (err == null) done.accept(result);
         else if (library()) error("Could not copy the selected profile.");
         else failure = "Cannot read this version. Check the profile file.";
      }));
   }

   private static void error(String message) {
      ConfigSystemPanel.notifyConfigStatus(message, NotificationLevel.ERROR);
   }
}
