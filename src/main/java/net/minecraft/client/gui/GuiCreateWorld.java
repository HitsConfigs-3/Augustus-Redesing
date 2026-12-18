package net.minecraft.client.gui;

import java.io.IOException;
import java.util.Random;
import net.augustus.font.FontManager;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.components.GlassMenuButton;
import net.augustus.ui.modern.render.LucideIcon;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.storage.ISaveFormat;
import net.minecraft.world.storage.WorldInfo;
import org.apache.commons.lang3.StringUtils;
import org.lwjgl.input.Keyboard;

public class GuiCreateWorld extends GuiScreen {
   private GuiTextField worldNameField;
   private GuiTextField worldSeedField;
   private String saveDirName;
   private String gameMode = "survival";
   private String savedGameMode;
   private boolean generateStructuresEnabled = true;
   private boolean allowCheats;
   private boolean allowCheatsWasSetByUser;
   private boolean bonusChestEnabled;
   private boolean hardCoreMode;
   private boolean alreadyGenerated;
   private boolean inMoreWorldOptionsDisplay;
   private static final String[] MODES = {"survival", "creative", "hardcore"};
   private final GlassMenuButton[] modeButtons = new GlassMenuButton[MODES.length];
   private PlayFormLayout form;
   private GuiButton submit;
   private GlassMenuButton btnMoreOptions;
   private GuiButton btnMapFeatures;
   private GuiButton btnBonusItems;
   private GuiButton btnMapType;
   private GuiButton btnAllowCommands;
   private GuiButton btnCustomizeType;
   private String gameModeDescLine1;
   private String gameModeDescLine2;
   private String worldSeed;
   private String worldName;
   private int selectedIndex;
   public String chunkProviderSettingsJson = "";
   private static final String[] disallowedFilenames = new String[]{
      "CON",
      "COM",
      "PRN",
      "AUX",
      "CLOCK$",
      "NUL",
      "COM1",
      "COM2",
      "COM3",
      "COM4",
      "COM5",
      "COM6",
      "COM7",
      "COM8",
      "COM9",
      "LPT1",
      "LPT2",
      "LPT3",
      "LPT4",
      "LPT5",
      "LPT6",
      "LPT7",
      "LPT8",
      "LPT9"
   };

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_ESCAPE && this.inMoreWorldOptionsDisplay) {
         this.showMoreWorldOptions(false);
      } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
         if (this.inMoreWorldOptionsDisplay) this.showMoreWorldOptions(false);
         else this.actionPerformed(this.submit);
      } else if (keyCode == Keyboard.KEY_TAB) {
         (this.inMoreWorldOptionsDisplay ? this.worldSeedField : this.worldNameField).setFocused(true);
      } else if (keyCode == Keyboard.KEY_ESCAPE) {
         super.keyTyped(typedChar, keyCode);
      } else if (this.inMoreWorldOptionsDisplay) {
         this.worldSeedField.textboxKeyTyped(typedChar, keyCode);
         this.worldSeed = this.worldSeedField.getText();
      } else if (this.worldNameField.textboxKeyTyped(typedChar, keyCode)) {
         if (!this.worldName.equals(this.worldNameField.getText())) {
            this.worldName = this.worldNameField.getText();
            this.calcSaveDirName();
         }
      }
   }

   @Override
   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
   }

   private void showMoreWorldOptions(boolean flag) {
      this.inMoreWorldOptionsDisplay = flag;
      this.worldNameField.setFocused(!flag);
      this.worldSeedField.setFocused(flag);
      WorldType type = WorldType.worldTypes[this.selectedIndex];
      boolean debug = type == WorldType.DEBUG_WORLD;
      if (debug) {
         if (this.savedGameMode == null) {
            this.savedGameMode = this.gameMode;
         }
         this.gameMode = "spectator";
      } else if (this.savedGameMode != null) {
         this.gameMode = this.savedGameMode;
         this.savedGameMode = null;
      }
      this.btnMapType.visible = flag;
      this.btnMapFeatures.visible = flag && !debug && type != WorldType.CUSTOMIZED;
      this.btnBonusItems.visible = this.btnAllowCommands.visible = flag && !debug;
      this.btnCustomizeType.visible = flag && (type == WorldType.FLAT || type == WorldType.CUSTOMIZED);
      this.btnMapType.width = this.btnMapFeatures.visible ? form.half : form.width;
      this.btnMoreOptions.width = this.btnCustomizeType.visible ? form.half : form.width;
      this.btnMoreOptions.displayString = PlayFormLayout.text(flag ? "augustus.play.worldBasics" : "selectWorld.moreWorldOptions");
      this.btnMoreOptions.withIcon(flag ? LucideIcon.ARROW_LEFT : LucideIcon.SLIDERS_HORIZONTAL);
      this.updateDisplayState();
   }

   public static String getUncollidingSaveDirName(ISaveFormat saveFormat, String str) {
      StringBuilder sb = new StringBuilder(str.replaceAll("[\\./\"]", "_"));

      for (String str2 : disallowedFilenames) {
         if (sb.toString().equalsIgnoreCase(str2)) {
            sb = new StringBuilder("_" + sb + "_");
         }
      }

      String base = sb.toString();
      str = base;
      for (int copy = 2; saveFormat.getWorldInfo(str) != null; copy++) str = base + " (" + copy + ")";

      return str;
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      form.draw(this.inMoreWorldOptionsDisplay ? "augustus.play.worldOptions" : "selectWorld.create");
      int hintY = form.firstY + form.controlH + 4;
      if (this.inMoreWorldOptionsDisplay) {
         form.label("selectWorld.enterSeed", form.firstY);
         this.worldSeedField.drawTextBoxWithShadowOption(false);
         form.hint(PlayFormLayout.text("selectWorld.seedInfo"), hintY, false);
         WorldType type = WorldType.worldTypes[this.selectedIndex];
         String info = type.showWorldInfoNotice() ? PlayFormLayout.text(type.getTranslatedInfo())
               : this.hardCoreMode ? PlaySelectionLayout.label("hardcoreHint") : "";
         if (btnMapFeatures.visible && btnMapFeatures.hovered) info = PlayFormLayout.text("selectWorld.mapFeatures.info");
         if (btnAllowCommands.visible && btnAllowCommands.enabled && btnAllowCommands.hovered) {
            info = PlayFormLayout.text("selectWorld.allowCommands.info");
         }
         this.describe(info, btnAllowCommands.yPosition + form.controlH + 3);
      } else {
         form.label("selectWorld.enterName", form.firstY);
         this.worldNameField.drawTextBoxWithShadowOption(false);
         form.hint(submit.enabled ? PlayFormLayout.text("selectWorld.resultFolder") + " " + this.saveDirName
               : PlaySelectionLayout.label("nameRequired"), hintY, !submit.enabled);
         form.label("selectWorld.gameMode", modeButtons[0].yPosition);
         this.describe(this.gameModeDescLine1 + " " + this.gameModeDescLine2, modeButtons[0].yPosition + form.controlH + 4);
      }

      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   private void describe(String description, int y) {
      if (description.isEmpty()) return;
      int lines = 0;
      for (String line : FontManager.uiWrap(ClientMenuTab.menuSmallFont(), description, form.width)) {
         if (lines++ == 2) break;
         form.hint(line, y, false);
         y += 11;
      }
   }

   @Override
   public void initGui() {
      Keyboard.enableRepeatEvents(true);
      this.buttonList.clear();
      this.form = new PlayFormLayout(this, 184, 148);
      this.submit = form.footer("selectWorld.create", LucideIcon.PLUS);
      int modeY = form.firstY + (form.compact ? 52 : 66);
      int moreY = form.footerY - form.controlH - 2 * form.gap;
      int advancedY = form.firstY + (form.compact ? 39 : 49);
      int secondY = advancedY + form.controlH + form.gap;
      int right = form.left + form.half + form.gap;
      int third = (form.width - 2 * form.gap) / 3;
      for (int i = 0; i < MODES.length; i++) {
         int x = form.left + i * (third + form.gap);
         modeButtons[i] = form.button(i == 0 ? 2 : 10 + i, x, modeY, i == 2 ? form.left + form.width - x : third,
               PlayFormLayout.text("selectWorld.gameMode." + MODES[i]), null);
      }
      this.btnMapFeatures = form.button(4, right, advancedY, form.half, "", null);
      this.btnMapType = form.button(5, form.left, advancedY, form.half, "", null);
      this.btnAllowCommands = form.button(6, form.left, secondY, form.half, "", null);
      this.btnBonusItems = form.button(7, right, secondY, form.half, "", null);
      this.btnCustomizeType = form.button(8, right, moreY, form.half, PlayFormLayout.text("selectWorld.customizeType"), LucideIcon.TOOL);
      // GuiScreen visits all buttons on a click. Reveal Customize only after its hit test has passed.
      this.btnMoreOptions = form.button(3, form.left, moreY, form.width, "", null);
      boolean firstVisit = this.worldNameField == null;
      this.worldNameField = form.field(9, form.firstY, this.worldName, 64, this.worldNameField);
      this.worldSeedField = form.field(10, form.firstY, this.worldSeed, 64, this.worldSeedField);
      if (firstVisit) this.worldNameField.setSelectionPos(0);
      this.showMoreWorldOptions(this.inMoreWorldOptionsDisplay);
      this.calcSaveDirName();
   }

   private boolean canSelectCurWorldType() {
      WorldType worldType = WorldType.worldTypes[this.selectedIndex];
      return worldType != null && worldType.getCanBeCreated() ? (worldType == WorldType.DEBUG_WORLD ? isShiftKeyDown() : true) : false;
   }

   private void toggleMoreWorldOptions() {
      this.showMoreWorldOptions(!this.inMoreWorldOptionsDisplay);
   }

   public void recreateFromExistingWorld(WorldInfo worldInfo) {
      this.worldName = I18n.format("selectWorld.newWorld.copyOf", new Object[]{worldInfo.getWorldName()});
      this.worldSeed = worldInfo.getSeed() + "";
      this.selectedIndex = worldInfo.getTerrainType().getWorldTypeID();
      this.chunkProviderSettingsJson = worldInfo.getGeneratorOptions();
      this.generateStructuresEnabled = worldInfo.isMapFeaturesEnabled();
      this.allowCheats = worldInfo.areCommandsAllowed();
      if (worldInfo.isHardcoreModeEnabled()) {
         this.gameMode = "hardcore";
      } else if (worldInfo.getGameType().isSurvivalOrAdventure()) {
         this.gameMode = "survival";
      } else if (worldInfo.getGameType().isCreative()) {
         this.gameMode = "creative";
      }
   }

   public GuiCreateWorld(GuiScreen screen) {
      super(screen);
      this.worldSeed = "";
      this.worldName = I18n.format("selectWorld.newWorld", new Object[0]);
   }

   private void calcSaveDirName() {
      this.saveDirName = this.worldNameField.getText().trim();
      this.submit.enabled = !this.saveDirName.isEmpty() && !this.alreadyGenerated;

      for (char ch : ChatAllowedCharacters.allowedCharactersArray) {
         this.saveDirName = this.saveDirName.replace(ch, '_');
      }

      if (StringUtils.isEmpty(this.saveDirName)) {
         this.saveDirName = "World";
      }

      this.saveDirName = getUncollidingSaveDirName(this.mc.getSaveLoader(), this.saveDirName);
   }

   @Override
   public void updateScreen() {
      this.worldNameField.updateCursorCounter();
      this.worldSeedField.updateCursorCounter();
   }

   private void updateDisplayState() {
      this.hardCoreMode = "hardcore".equals(this.gameMode);
      this.btnAllowCommands.enabled = this.btnBonusItems.enabled = !this.hardCoreMode;
      boolean spectator = "spectator".equals(this.gameMode);
      for (int i = 0; i < modeButtons.length; i++) {
         GlassMenuButton mode = modeButtons[i];
         mode.visible = !this.inMoreWorldOptionsDisplay && (!spectator || i == 0);
         mode.enabled = !spectator;
         mode.displayString = PlayFormLayout.text("selectWorld.gameMode." + (spectator ? "spectator" : MODES[i]));
         mode.withVariant(MODES[i].equals(this.gameMode) ? GlassMenuButton.Variant.PRIMARY : GlassMenuButton.Variant.DEFAULT);
      }
      modeButtons[0].width = spectator ? form.width : modeButtons[1].width;
      this.gameModeDescLine1 = I18n.format("selectWorld.gameMode." + this.gameMode + ".line1", new Object[0]);
      this.gameModeDescLine2 = I18n.format("selectWorld.gameMode." + this.gameMode + ".line2", new Object[0]);
      this.btnMapFeatures.displayString = I18n.format("selectWorld.mapFeatures", new Object[0]) + " ";
      if (this.generateStructuresEnabled) {
         this.btnMapFeatures.displayString = this.btnMapFeatures.displayString + I18n.format("options.on", new Object[0]);
      } else {
         this.btnMapFeatures.displayString = this.btnMapFeatures.displayString + I18n.format("options.off", new Object[0]);
      }

      this.btnBonusItems.displayString = I18n.format("selectWorld.bonusItems", new Object[0]) + " ";
      if (this.bonusChestEnabled && !this.hardCoreMode) {
         this.btnBonusItems.displayString = this.btnBonusItems.displayString + I18n.format("options.on", new Object[0]);
      } else {
         this.btnBonusItems.displayString = this.btnBonusItems.displayString + I18n.format("options.off", new Object[0]);
      }

      this.btnMapType.displayString = I18n.format("selectWorld.mapType", new Object[0])
         + " "
         + I18n.format(WorldType.worldTypes[this.selectedIndex].getTranslateName(), new Object[0]);
      this.btnAllowCommands.displayString = I18n.format("selectWorld.allowCommands", new Object[0]) + " ";
      if (this.allowCheats && !this.hardCoreMode) {
         this.btnAllowCommands.displayString = this.btnAllowCommands.displayString + I18n.format("options.on", new Object[0]);
      } else {
         this.btnAllowCommands.displayString = this.btnAllowCommands.displayString + I18n.format("options.off", new Object[0]);
      }
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      if (button.enabled && button.visible) {
         if (button.id == 1) {
            GuiScreen parentScreen2 = this.parentScreen;
            this.mc.displayGuiScreen(parentScreen2);
         } else if (button.id == 0) {
            if (this.alreadyGenerated || this.worldNameField.getText().trim().isEmpty()) return;
            this.calcSaveDirName();
            this.alreadyGenerated = true;
            this.submit.enabled = false;
            long l = new Random().nextLong();
            String text = this.worldSeedField.getText();
            if (!StringUtils.isEmpty(text)) {
               try {
                  l = Long.parseLong(text);
               } catch (NumberFormatException e) {
                  l = (long)text.hashCode();
               }
            }

            WorldSettings.GameType byName = this.hardCoreMode ? WorldSettings.GameType.SURVIVAL : WorldSettings.GameType.getByName(this.gameMode);
            WorldSettings worldSettings = new WorldSettings(l, byName, this.generateStructuresEnabled, this.hardCoreMode, WorldType.worldTypes[this.selectedIndex]);
            worldSettings.setWorldName(this.chunkProviderSettingsJson);
            if (this.bonusChestEnabled && !this.hardCoreMode) {
               worldSettings.enableBonusChest();
            }

            if (this.allowCheats && !this.hardCoreMode) {
               worldSettings.enableCommands();
            }

            this.mc.launchIntegratedServer(this.saveDirName, this.worldNameField.getText().trim(), worldSettings);
         } else if (button.id == 3) {
            this.toggleMoreWorldOptions();
         } else if (button.id == 2 || button.id == 11 || button.id == 12) {
            this.gameMode = MODES[button.id == 2 ? 0 : button.id - 10];
            if (!this.allowCheatsWasSetByUser) this.allowCheats = "creative".equals(this.gameMode);
            this.updateDisplayState();
         } else if (button.id == 4) {
            this.generateStructuresEnabled = !this.generateStructuresEnabled;
            this.updateDisplayState();
         } else if (button.id == 7) {
            this.bonusChestEnabled = !this.bonusChestEnabled;
            this.updateDisplayState();
         } else if (button.id == 5) {
            this.selectedIndex++;
            if (this.selectedIndex >= WorldType.worldTypes.length) {
               this.selectedIndex = 0;
            }

            while (!this.canSelectCurWorldType()) {
               this.selectedIndex++;
               if (this.selectedIndex >= WorldType.worldTypes.length) {
                  this.selectedIndex = 0;
               }
            }

            this.chunkProviderSettingsJson = "";
            this.updateDisplayState();
            this.showMoreWorldOptions(this.inMoreWorldOptionsDisplay);
         } else if (button.id == 6) {
            this.allowCheatsWasSetByUser = true;
            this.allowCheats = !this.allowCheats;
            this.updateDisplayState();
         } else if (button.id == 8) {
            if (WorldType.worldTypes[this.selectedIndex] == WorldType.FLAT) {
               this.mc.displayGuiScreen(new GuiCreateFlatWorld(this, this.chunkProviderSettingsJson));
            } else {
               this.mc.displayGuiScreen(new GuiCustomizeWorldScreen(this, this.chunkProviderSettingsJson));
            }
         }
      }
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.inMoreWorldOptionsDisplay) {
         this.worldSeedField.mouseClicked(mouseX, mouseY, mouseButton);
      } else {
         this.worldNameField.mouseClicked(mouseX, mouseY, mouseButton);
      }
      super.mouseClicked(mouseX, mouseY, mouseButton);
   }

}
