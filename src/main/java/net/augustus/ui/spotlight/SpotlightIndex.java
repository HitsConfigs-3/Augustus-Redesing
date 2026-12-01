package net.augustus.ui.spotlight;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.augustus.Augustus;
import net.augustus.irc.IrcManager;
import net.augustus.irc.IrcUserRecord;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.ModuleManager;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.utils.file.ClientPaths;

/**
 * The palette's data source: one flat list of everything the palette can run, built once per opening.
 *
 * <p>Four families, in the order they are useful to a player who just pressed the shortcut:</p>
 * <ol>
 *   <li><b>Modules</b> - every module the ClickGUI would show ({@code ModuleManager.getModules()}, minus the
 *       ones flagged hidden in the GUI), labelled with its name and carrying its live {@code isToggled()}
 *       state so the row can say ON/OFF and the palette can flip it in place.</li>
 *   <li><b>Configs</b> - the {@code .json} files of the client's own configs folder, i.e. exactly the folder
 *       {@code ConfigSystemPanel} lists and loads ({@code ClientPaths.CLIENT_DIR + "/configs"}). The entry id
 *       is the file name without its extension, which is what {@code ModuleConfigStorage.loadConfig} takes.</li>
 *   <li><b>Tabs</b> - the pages of the redesigned menu ({@code getClientTabManager().getTabs()}), each carrying
 *       its own Lucide icon, and its index in that same list so opening it reproduces what the sidebar does.</li>
 *   <li><b>Users</b> - the people currently online on the client's IRC
 *       ({@code IrcManager.getInstance().getOnlineUsersSorted()}). The local user is skipped: a DM to yourself
 *       is not an action.</li>
 * </ol>
 *
 * <p>WHY it is rebuilt on opening rather than kept as a static snapshot: a module can be toggled, a tab list can
 * change and IRC presence changes every few seconds, so a cache would show a palette that disagrees with the
 * client it sits on. Rebuilding costs one directory listing and one list copy, and it happens on the render
 * thread inside {@code initGui}, never from a worker.</p>
 */
public final class SpotlightIndex {
   /** Sub-directory of the client directory that holds the local config files; same as ConfigSystemPanel. */
   private static final String CONFIG_SUBDIR = "configs";
   private static final String CONFIG_SUFFIX = ".json";
   /**
    * Longest description kept verbatim on a row. A palette row is a single muted line, and a few modules
    * describe themselves in a paragraph; the renderer clips to the row width on top of this cap, so the
    * number only has to be large enough to never cut a sentence that would have fitted anyway.
    */
   private static final int MAX_DESCRIPTION_LENGTH = 96;

   private final List<SpotlightEntry> entries = new ArrayList<SpotlightEntry>();
   private final Map<String, Module> modulesById = new HashMap<String, Module>();

   /** The live entry list. The palette filters this without modifying it. */
   public List<SpotlightEntry> entries() {
      return this.entries;
   }

   /** The module behind a {@code MODULE} row, or {@code null} if the list changed since it was built. */
   public Module module(String name) {
      return name == null ? null : this.modulesById.get(name);
   }

   /** Rebuilds every family from the live client state. Safe to call repeatedly. */
   public void rebuild() {
      this.entries.clear();
      this.modulesById.clear();
      this.addModules();
      this.addConfigs();
      this.addTabs();
      this.addUsers();
   }

   // ---------------------------------------------------------------------------------------------
   // Modules
   // ---------------------------------------------------------------------------------------------

   private void addModules() {
      Augustus augustus = Augustus.getInstance();
      if (augustus == null) {
         return;
      }
      ModuleManager manager = augustus.getModuleManager();
      if (manager == null) {
         return;
      }
      List<Module> modules = new ArrayList<Module>();
      try {
         for (Object candidate : manager.getModules()) {
            if (candidate instanceof Module) {
               Module module = (Module) candidate;
               if (!module.isHiddenInGui()) {
                  modules.add(module);
               }
            }
         }
      } catch (Throwable ignored) {
         // An empty module family is a degraded palette, never a crashed screen.
         return;
      }
      // Alphabetical inside the family: the list is scanned by eye far more than it is read top-down, and the
      // fuzzy score re-orders it the moment the user types anything.
      Collections.sort(modules, new Comparator<Module>() {
         @Override
         public int compare(Module a, Module b) {
            return a.getModuleName().compareToIgnoreCase(b.getModuleName());
         }
      });
      for (Module module : modules) {
         String name = module.getModuleName();
         if (name == null || name.isEmpty()) {
            continue;
         }
         Categorys category = module.getCategorys();
         String categoryName = category == null ? "" : category.name().toLowerCase(java.util.Locale.ROOT);
         SpotlightEntry entry = new SpotlightEntry(
            SpotlightEntry.Kind.MODULE,
            name,
            name,
            module.isToggled() ? "ON" : "OFF",
            moduleDescription(module, categoryName),
            LucideIcon.forCategory(category),
            categoryName + " modulo module toggle activar desactivar favorito favorite",
            category
         );
         entry.setActive(module.isToggled());
         this.entries.add(entry);
         this.modulesById.put(name, module);
      }
   }

   /**
    * The one line a module row shows under its name: the module's own description when it has one (the same
    * string the ClickGUI's tooltips and the module panel already display, loaded from the descriptions
    * file), and its category otherwise.
    *
    * <p>WHY it is trimmed and length-capped here and not at draw time: the row is one line, and a few
    * modules carry multi-sentence descriptions. The palette still clips to width with the font's own
    * measured fit, so this is only a guard against handing the renderer a paragraph.</p>
    */
   private static String moduleDescription(Module module, String categoryName) {
      String description;
      try {
         description = module.getDescription();
      } catch (Throwable ignored) {
         description = null;
      }
      description = description == null ? "" : description.trim();
      if (description.isEmpty()) {
         return categoryName.isEmpty() ? "Módulo del cliente" : "Módulo de " + categoryName;
      }
      return description.length() <= MAX_DESCRIPTION_LENGTH
         ? description
         : description.substring(0, MAX_DESCRIPTION_LENGTH).trim() + "...";
   }

   // ---------------------------------------------------------------------------------------------
   // Configs
   // ---------------------------------------------------------------------------------------------

   private void addConfigs() {
      File directory = localConfigDirectory();
      if (directory == null) {
         return;
      }
      File[] files;
      try {
         files = directory.listFiles();
      } catch (Throwable ignored) {
         return;
      }
      if (files == null) {
         return;
      }
      List<String> names = new ArrayList<String>();
      for (File file : files) {
         if (file == null || !file.isFile()) {
            continue;
         }
         String fileName = file.getName();
         if (fileName.length() <= CONFIG_SUFFIX.length() || !fileName.endsWith(CONFIG_SUFFIX)) {
            continue;
         }
         names.add(fileName.substring(0, fileName.length() - CONFIG_SUFFIX.length()));
      }
      Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
      for (String name : names) {
         this.entries.add(new SpotlightEntry(
            SpotlightEntry.Kind.CONFIG,
            name,
            name,
            "",
            "Cargar config local",
            LucideIcon.FILE_TEXT,
            "config configuracion configs preset cargar load"
         ));
      }
   }

   /**
    * The client's local configs folder, resolved exactly the way {@code ConfigSystemPanel} resolves it, or
    * {@code null} when it cannot be resolved (early boot, no client instance).
    */
   private static File localConfigDirectory() {
      try {
         return new File(ClientPaths.CLIENT_DIR, CONFIG_SUBDIR);
      } catch (Throwable ignored) {
         return null;
      }
   }

   // ---------------------------------------------------------------------------------------------
   // Menu tabs
   // ---------------------------------------------------------------------------------------------

   private void addTabs() {
      Augustus augustus = Augustus.getInstance();
      if (augustus == null || augustus.getClientTabManager() == null) {
         return;
      }
      List tabs;
      try {
         tabs = augustus.getClientTabManager().getTabs();
      } catch (Throwable ignored) {
         return;
      }
      if (tabs == null) {
         return;
      }
      for (int i = 0; i < tabs.size(); i++) {
         Object candidate = tabs.get(i);
         if (!(candidate instanceof ClientMenuTab)) {
            continue;
         }
         ClientMenuTab tab = (ClientMenuTab) candidate;
         String title = tab.getTabTitle();
         if (title == null || title.isEmpty()) {
            continue;
         }
         LucideIcon icon = tab.getTabIcon();
         if (icon == null) {
            icon = LucideIcon.SETTINGS;
         }
         // The id is the tab's position in this very list, which is what ClientTabContainerScreen's
         // initialTabIndex expects -- i.e. opening it lands on the same page the sidebar would.
         this.entries.add(new SpotlightEntry(
            SpotlightEntry.Kind.TAB,
            Integer.toString(i),
            title,
            "Abrir",
            "Abrir esta pestaña del menú",
            icon,
            "tab menu pestana pagina abrir open"
         ));
      }
   }

   // ---------------------------------------------------------------------------------------------
   // IRC users
   // ---------------------------------------------------------------------------------------------

   private void addUsers() {
      List<IrcUserRecord> users;
      try {
         users = IrcManager.getInstance().getOnlineUsersSorted();
      } catch (Throwable ignored) {
         return;
      }
      if (users == null) {
         return;
      }
      List<SpotlightEntry> userEntries = new ArrayList<SpotlightEntry>();
      for (IrcUserRecord user : users) {
         if (user == null || user.isLocalUser()) {
            continue;
         }
         String nick = user.getDisplayOriginalNick();
         if (nick == null || nick.isEmpty()) {
            continue;
         }
         StringBuilder keywords = new StringBuilder("irc usuario user dm privado mensaje ");
         keywords.append(user.getCurrentNick()).append(' ').append(user.getServerContext());
         userEntries.add(new SpotlightEntry(
            SpotlightEntry.Kind.USER,
            nick,
            nick,
            "Lv." + user.getLevel(),
            // The redesigned row shows the level inside its second line instead of as a right-hand badge: the
            // badge column now belongs to the module switch, and losing the level entirely would be a silent
            // regression in what the palette tells you about a player.
            "Escribir un mensaje privado · nivel " + user.getLevel(),
            LucideIcon.USER,
            keywords.toString()
         ));
      }
      // getOnlineUsersSorted() already orders friends and levels first; that order is kept inside the family.
      this.entries.addAll(userEntries);
   }
}