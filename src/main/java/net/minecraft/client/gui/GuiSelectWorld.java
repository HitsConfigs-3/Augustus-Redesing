package net.minecraft.client.gui;

import java.util.Date;
import net.augustus.font.FontManager;
import net.augustus.ui.VanillaScreenText;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiTheme;
import java.io.IOException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Collections;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.AnvilConverterException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.storage.ISaveFormat;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.SaveFormatComparator;
import net.minecraft.world.storage.WorldInfo;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class GuiSelectWorld extends GuiScreen implements GuiYesNoCallback {
   private PlaySelectionLayout layout;
   private static final Logger LOGGER2 = LogManager.getLogger();
   private final DateFormat dateFormat = new SimpleDateFormat();
   public String screenTitle = "Select world";
   private boolean selected;
   private int selectedIndex;
   private java.util.List saveList;
   private GuiSelectWorld.List availableWorlds;
   private String worldText;
   private String conversionText;
   private String[] gameModeNames = new String[4];
   private boolean confirmingDelete;
   private GuiButton deleteButton;
   private GuiButton selectButton;
   private GuiButton renameButton;
   private GuiButton recreateButton;

   public static String[] accessGameModeNames(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.gameModeNames;
   }

   public static GuiButton getDeleteButton(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.deleteButton;
   }

   public static GuiButton getRecreateButton(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.recreateButton;
   }

   public String getSaveName(int n) {
      String displayName = ((SaveFormatComparator)this.saveList.get(n)).getDisplayName();
      if (StringUtils.isEmpty(displayName)) {
         displayName = I18n.format("selectWorld.world", new Object[0]) + " " + (n + 1);
      }

      return displayName;
   }

   public static java.util.List accessSaveList(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.saveList;
   }

   public String getSaveFileName(int n) {
      return ((SaveFormatComparator)this.saveList.get(n)).getFileName();
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.layout.draw(this, this.screenTitle, this.saveList.size(), false);
      this.availableWorlds.drawScreen(mouseX, mouseY, partialTicks);
      super.drawScreen(mouseX, mouseY, partialTicks);
      this.layout.tooltips(this, mouseX, mouseY);
   }

   public void addWorldSelectionButtons() {
      this.buttonList.add(this.layout.back());
      this.buttonList.add(this.layout.tool(3, "selectWorld.create", LucideIcon.PLUS));
      this.selectButton = this.addAction(1, "selectWorld.select", LucideIcon.PLAYER_PLAY);
      this.renameButton = this.addAction(6, "selectWorld.rename", LucideIcon.FILE_TEXT);
      this.recreateButton = this.addAction(7, "selectWorld.recreate", LucideIcon.REFRESH_CW);
      this.deleteButton = this.addAction(2, "selectWorld.delete", LucideIcon.TRASH_2);
      this.availableWorlds.elementClicked(this.selectedIndex, false, 0, 0);
      PlaySelectionLayout.reveal(this.availableWorlds, this.selectedIndex);
   }

   private GuiButton addAction(int id, String key, LucideIcon icon) {
      GuiButton button = this.layout.action(id, key, icon);
      this.buttonList.add(button);
      return button;
   }

   private String modeLine(SaveFormatComparator save) {
      if (save.requiresConversion()) return this.conversionText;
      int id = save.getEnumGameType() == null ? -1 : save.getEnumGameType().getID();
      String mode = save.isHardcoreModeEnabled() ? I18n.format("gameMode.hardcore", new Object[0])
            : id < 0 || id >= this.gameModeNames.length ? this.worldText : this.gameModeNames[id];
      return save.getCheatsEnabled() ? mode + ", " + I18n.format("selectWorld.cheats", new Object[0]) : mode;
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      if (button.enabled && button.visible) {
         if (button.id == 2) {
            String saveName = this.getSaveName(this.selectedIndex);
            if (saveName != null) {
               this.confirmingDelete = true;
               GuiYesNo guiYesNo = makeDeleteWorldYesNo(this, saveName, this.selectedIndex);
               this.mc.displayGuiScreen(guiYesNo);
            }
         } else if (button.id == 1) {
            this.selectWorld(this.selectedIndex);
         } else if (button.id == 3) {
            this.mc.displayGuiScreen(new GuiCreateWorld(this));
         } else if (button.id == 6) {
            this.mc.displayGuiScreen(new GuiRenameWorld(this, this.getSaveFileName(this.selectedIndex)));
         } else if (button.id == 0) {
            GuiScreen parentScreen2 = this.parentScreen;
            this.mc.displayGuiScreen(parentScreen2);
         } else if (button.id == 7) {
            GuiCreateWorld guiCreateWorld2 = new GuiCreateWorld(this);
            ISaveHandler saveLoader = this.mc.getSaveLoader().getSaveLoader(this.getSaveFileName(this.selectedIndex), false);
            WorldInfo worldInfo = saveLoader.loadWorldInfo();
            saveLoader.flush();
            if (worldInfo == null) {
               this.showLoadError();
               return;
            }
            guiCreateWorld2.recreateFromExistingWorld(worldInfo);
            this.mc.displayGuiScreen(guiCreateWorld2);
         } else {
            this.availableWorlds.actionPerformed(button);
         }
      }
   }

   @Override
   public void initGui() {
      this.selected = false;
      this.screenTitle = I18n.format("selectWorld.title", new Object[0]);

      try {
         this.loadLevelList();
      } catch (AnvilConverterException e) {
         LOGGER2.error("Couldn't load level list", e);
         this.mc.displayGuiScreen(new GuiErrorScreen(PlaySelectionLayout.label("loadError"), e.getMessage()));
         return;
      }

      this.worldText = I18n.format("selectWorld.world", new Object[0]);
      this.conversionText = I18n.format("selectWorld.conversion", new Object[0]);
      this.gameModeNames[WorldSettings.GameType.SURVIVAL.getID()] = I18n.format("gameMode.survival", new Object[0]);
      this.gameModeNames[WorldSettings.GameType.CREATIVE.getID()] = I18n.format("gameMode.creative", new Object[0]);
      this.gameModeNames[WorldSettings.GameType.ADVENTURE.getID()] = I18n.format("gameMode.adventure", new Object[0]);
      this.gameModeNames[WorldSettings.GameType.SPECTATOR.getID()] = I18n.format("gameMode.spectator", new Object[0]);
      this.layout = new PlaySelectionLayout(this.width, this.height, false, this.saveList.size());
      this.availableWorlds = new GuiSelectWorld.List(this, this.mc);
      this.layout.position(this.availableWorlds);
      this.availableWorlds.registerScrollButtons(4, 5);
      this.addWorldSelectionButtons();
   }

   public static DateFormat accessDateFormat(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.dateFormat;
   }

   public static GuiYesNo makeDeleteWorldYesNo(GuiYesNoCallback guiYesNoCallback, String str, int n) {
      String str2 = I18n.format("selectWorld.deleteQuestion", new Object[0]);
      String str3 = "'" + str + "' " + I18n.format("selectWorld.deleteWarning", new Object[0]);
      String str4 = I18n.format("selectWorld.deleteButton", new Object[0]);
      String str5 = I18n.format("gui.cancel", new Object[0]);
      return new GuiYesNo(guiYesNoCallback, str2, str3, str4, str5, n);
   }

   public static int assignSelectedIndex(GuiSelectWorld guiSelectWorld, int n) {
      return guiSelectWorld.selectedIndex = n;
   }

   public static GuiButton getRenameButton(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.renameButton;
   }

   public static String getConversionText(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.conversionText;
   }

   private void loadLevelList() throws AnvilConverterException {
      String previous = this.saveList != null && this.selectedIndex >= 0 && this.selectedIndex < this.saveList.size()
            ? this.getSaveFileName(this.selectedIndex) : null;
      this.saveList = this.mc.getSaveLoader().getSaveList();
      Collections.sort(this.saveList);
      this.selectedIndex = this.saveList.isEmpty() ? -1 : 0;
      if (previous != null) {
         for (int i = 0; i < this.saveList.size(); i++) {
            if (previous.equals(this.getSaveFileName(i))) {
               this.selectedIndex = i;
               break;
            }
         }
      }
   }

   public static GuiButton getSelectButton(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.selectButton;
   }

   public GuiSelectWorld(GuiScreen screen) {
      super(screen);
   }

   public void selectWorld(int n) {
      if (!this.selected && n >= 0 && n < this.saveList.size()) {
         String saveFileName = this.getSaveFileName(n);
         if (saveFileName == null) {
            saveFileName = "World" + n;
         }

         String saveName = this.getSaveName(n);
         if (saveName == null) {
            saveName = "World" + n;
         }

         if (this.mc.getSaveLoader().canLoadWorld(saveFileName)) {
            this.selected = true;
            WorldSettings worldSettings = (WorldSettings)null;
            this.mc.launchIntegratedServer(saveFileName, saveName, worldSettings);
         } else {
            this.showLoadError();
         }
      }
   }

   private void showLoadError() {
      this.mc.displayGuiScreen(new GuiErrorScreen(PlaySelectionLayout.label("loadError"), this.getSaveName(this.selectedIndex)));
   }

   @Override
   public void confirmClicked(boolean flag, int n) {
      if (this.confirmingDelete) {
         this.confirmingDelete = false;
         if (flag) {
            ISaveFormat saveLoader = this.mc.getSaveLoader();
            saveLoader.flushCache();
            if (!saveLoader.deleteWorldDirectory(this.getSaveFileName(n))) {
               this.mc.displayGuiScreen(new GuiErrorScreen(PlaySelectionLayout.label("deleteError"), this.getSaveName(n)));
               return;
            }
         }

         this.mc.displayGuiScreen(this);
      }
   }

   public static String getWorldText(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.worldText;
   }

   public static int accessSelectedIndex(GuiSelectWorld guiSelectWorld) {
      return guiSelectWorld.selectedIndex;
   }

   @Override
   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      this.availableWorlds.handleMouseInput(false);
   }

   @Override
   public void mouseClicked(int x, int y, int button) throws IOException {
      super.mouseClicked(x, y, button);
      if (button != 0 || y < this.availableWorlds.top || y >= this.availableWorlds.bottom) return;
      int index = this.availableWorlds.getSlotIndexFromScreenCoords(x, y);
      if (index < 0) return;
      long now = Minecraft.getSystemTime();
      boolean twice = this.selectedIndex == index && this.availableWorlds.selectedElement == index
            && now - this.availableWorlds.lastClicked < 250L;
      this.availableWorlds.lastClicked = now;
      this.availableWorlds.selectedElement = index;
      this.availableWorlds.elementClicked(index, twice, x, y);
   }

   @Override
   public void keyTyped(char ch, int key) throws IOException {
      int index = PlaySelectionLayout.navigation(key, this.availableWorlds, this.selectedIndex);
      if (index >= 0) {
         this.availableWorlds.elementClicked(index, false, 0, 0);
         PlaySelectionLayout.reveal(this.availableWorlds, index);
      } else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
         if (this.saveList.isEmpty()) this.mc.displayGuiScreen(new GuiCreateWorld(this));
         else this.actionPerformed(this.selectButton);
      } else if (key == Keyboard.KEY_F2) {
         this.actionPerformed(this.renameButton);
      } else if (key == Keyboard.KEY_DELETE) {
         this.actionPerformed(this.deleteButton);
      } else {
         super.keyTyped(ch, key);
      }
   }


   public static class List extends GuiSlot {
      public final GuiSelectWorld selectWorldScreen;

      public List(GuiSelectWorld guiSelectWorld, Minecraft mc2) {
         super(mc2, guiSelectWorld.width, guiSelectWorld.height, 0, guiSelectWorld.height, PlaySelectionLayout.ROW);
         this.selectWorldScreen = guiSelectWorld;
      }

      @Override
      public int getListWidth() {
         return this.width - 14;
      }

      @Override
      public int getSlotIndexFromScreenCoords(int x, int y) {
         return PlaySelectionLayout.insideRow(this, y) ? super.getSlotIndexFromScreenCoords(x, y) : -1;
      }

      @Override
      public int getScrollBarX() {
         return this.left + (this.width + this.getListWidth()) / 2 + 4;
      }

      @Override
      public int getContentHeight() {
         return this.getSize() * this.slotHeight;
      }

      @Override
      public void drawBackground() {
      }

      @Override
      protected boolean drawListContainer() {
         return false;
      }

      @Override
      public void drawSlot(int n, int n2, int n3, int n4, int n5, int n6) {
         SaveFormatComparator save = (SaveFormatComparator)this.selectWorldScreen.saveList.get(n);
         String displayName = this.selectWorldScreen.getSaveName(n);
         String fileName = this.selectWorldScreen.dateFormat.format(new Date(save.getLastTimePlayed()));
         String modeLine = this.selectWorldScreen.modeLine(save);
         float rowX = n2 - 2;
         float rowY = n3;
         float rowW = this.getListWidth();
         float rowH = n4;
         boolean selected = this.isSelected(n);
         boolean hovered = n6 >= this.top && n6 < this.bottom && n5 >= rowX && n5 < rowX + rowW
               && n6 >= rowY && n6 < rowY + rowH;
         PlaySelectionLayout.row(rowX, rowY, rowW, rowH, selected,
               UiTheme.smoothState("world.row." + n, hovered ? 1.0F : 0.0F));

         // Leading world emblem tile
         float badgeSize = 30.0F;
         float badgeX = rowX + 10.0F;
         float badgeY = rowY + (rowH - badgeSize) * 0.5F;
         GlassRenderer.drawRoundedGradientBox(badgeX, badgeY, badgeSize, badgeSize, 5.5F,
            selected ? UiTheme.accentColor() : UiTheme.menuPillFillTopArgb(),
            selected ? UiTheme.accentDeep() : UiTheme.menuPillFillBottomArgb(), 0, 0.0F, 0.0F);
         GlassRenderer.drawRoundedOutline(badgeX, badgeY, badgeSize, badgeSize, 5.5F, 1.0F,
            selected ? UiTheme.withAlpha(UiTheme.accentColor(), 200) : UiTheme.GLASS_BORDER);
         LucideIcon.GLOBE.drawCentered(badgeX + badgeSize * 0.5F, badgeY + badgeSize * 0.5F, 13.0F, selected ? 0xFFF8FAFC : UiTheme.withAlpha(UiTheme.accentSoftGlow(), 0xCC));

         float textX = badgeX + badgeSize + 10.0F;
         float maxTextW = Math.max(40.0F, rowW - (textX - rowX) - 12.0F);
         InterFontUtil titleFace = FontManager.uiBody();
         InterFontUtil smallFace = FontManager.uiSmall();

         String fitMeta = FontManager.uiFit(smallFace, fileName, maxTextW * 0.42F);
         float dateW = smallFace.getStringWidth(fitMeta);
         String fitName = FontManager.uiFit(titleFace, displayName, maxTextW - dateW - 12);
         VanillaScreenText.drawString(fitName, Math.round(textX), Math.round(rowY + 9), 0xFFF8FAFC);
         VanillaScreenText.drawSmallString(fitMeta, textX + maxTextW - dateW, rowY + 10, 0xFFD2D6E2);
         VanillaScreenText.drawSmallString(FontManager.uiFit(smallFace, modeLine, maxTextW), textX, rowY + 25, 0xFFD2D6E2);

      }

      @Override
      public boolean isSelected(int n) {
         return n == GuiSelectWorld.accessSelectedIndex(this.selectWorldScreen);
      }

      @Override
      public void elementClicked(int n, boolean flag, int n2, int n3) {
         GuiSelectWorld.assignSelectedIndex(this.selectWorldScreen, n);
         boolean flag2 = GuiSelectWorld.accessSelectedIndex(this.selectWorldScreen) >= 0 && GuiSelectWorld.accessSelectedIndex(this.selectWorldScreen) < this.getSize();
         GuiSelectWorld.getSelectButton(this.selectWorldScreen).enabled = flag2;
         GuiSelectWorld.getDeleteButton(this.selectWorldScreen).enabled = flag2;
         GuiSelectWorld.getRenameButton(this.selectWorldScreen).enabled = flag2;
         GuiSelectWorld.getRecreateButton(this.selectWorldScreen).enabled = flag2;
         if (flag && flag2) {
            this.selectWorldScreen.selectWorld(n);
         }
      }

      @Override
      public int getSize() {
         return GuiSelectWorld.accessSaveList(this.selectWorldScreen).size();
      }
   }
}
