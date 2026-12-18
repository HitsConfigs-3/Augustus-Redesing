package net.minecraft.client.gui;

import java.io.IOException;
import net.augustus.ui.modern.render.LucideIcon;
import net.minecraft.world.storage.WorldInfo;
import org.lwjgl.input.Keyboard;

public class GuiRenameWorld extends GuiScreen {
   private GuiTextField nameEdit;
   private final String saveName;
   private PlayFormLayout form;
   private GuiButton submit;

   @Override
   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
   }

   @Override
   public void initGui() {
      Keyboard.enableRepeatEvents(true);
      this.buttonList.clear();
      WorldInfo info = this.mc.getSaveLoader().getWorldInfo(this.saveName);
      if (info == null) {
         this.mc.displayGuiScreen(new GuiErrorScreen(PlaySelectionLayout.label("loadError"), this.saveName));
         return;
      }
      this.form = new PlayFormLayout(this, 58, 48);
      this.submit = form.footer("selectWorld.renameButton", LucideIcon.CHECK);
      boolean firstVisit = this.nameEdit == null;
      this.nameEdit = form.field(2, form.firstY, info.getWorldName(), 64, this.nameEdit);
      this.nameEdit.setFocused(true);
      if (firstVisit) this.nameEdit.setSelectionPos(0);
      this.submit.enabled = !this.nameEdit.getText().trim().isEmpty();
   }

   @Override
   public void updateScreen() {
      this.nameEdit.updateCursorCounter();
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      this.nameEdit.mouseClicked(mouseX, mouseY, mouseButton);
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      if (button.enabled) {
         if (button.id == 1) {
            GuiScreen parentScreen2 = this.parentScreen;
            this.mc.displayGuiScreen(parentScreen2);
         } else if (button.id == 0) {
            this.mc.getSaveLoader().renameWorld(this.saveName, this.nameEdit.getText().trim());
            GuiScreen parentScreen3 = this.parentScreen;
            this.mc.displayGuiScreen(parentScreen3);
         }
      }
   }

   public GuiRenameWorld(GuiScreen screen, String str) {
      super(screen);
      this.saveName = str;
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.form.draw("selectWorld.renameTitle");
      this.form.label("selectWorld.enterName", form.firstY);
      this.nameEdit.drawTextBoxWithShadowOption(false);
      this.form.hint(submit.enabled ? PlayFormLayout.text("selectWorld.resultFolder") + " " + saveName
            : PlaySelectionLayout.label("nameRequired"), form.firstY + form.controlH + 4, !submit.enabled);
      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_ESCAPE) {
         super.keyTyped(typedChar, keyCode);
      } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
         this.actionPerformed(this.submit);
      } else {
         this.nameEdit.textboxKeyTyped(typedChar, keyCode);
         this.submit.enabled = !this.nameEdit.getText().trim().isEmpty();
      }
   }

}
