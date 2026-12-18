package net.minecraft.client.gui;

import com.google.common.net.HostAndPort;
import com.google.common.net.InetAddresses;
import java.io.IOException;
import java.net.IDN;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.render.LucideIcon;
import net.minecraft.client.multiplayer.ServerData;
import org.lwjgl.input.Keyboard;

public class GuiScreenAddServer extends GuiScreen {
   private final ServerData serverData;
   private final boolean editing;
   private ServerData.ServerResourceMode resourceMode;
   private GuiTextField serverIPField;
   private GuiTextField serverNameField;
   private GuiButton serverResourcePacks;
   private GuiButton submit;
   private PlayFormLayout form;
   private boolean validAddress;

   public GuiScreenAddServer(GuiScreen screen, ServerData data) {
      super(screen);
      this.serverData = data;
      this.editing = !data.serverIP.isEmpty();
      this.resourceMode = data.getResourceMode();
   }

   @Override
   public void initGui() {
      Keyboard.enableRepeatEvents(true);
      this.buttonList.clear();
      this.form = new PlayFormLayout(this, 150, 120);
      this.submit = form.footer(editing ? "augustus.play.save" : "selectServer.add", editing ? LucideIcon.CHECK : LucideIcon.PLUS);
      boolean firstVisit = serverNameField == null;
      this.serverNameField = form.field(0, form.firstY, serverData.serverName, 64, serverNameField);
      this.serverIPField = form.field(1, form.firstY + (form.compact ? 43 : 54), serverData.serverIP, 128, serverIPField);
      if (firstVisit) {
         serverNameField.setFocused(editing);
         serverIPField.setFocused(!editing);
      }
      this.serverResourcePacks = form.button(2, form.left, form.footerY - form.controlH - form.gap * 2,
            form.width, resourceLabel(), LucideIcon.BOXES);
      validateFields();
   }

   private String resourceLabel() {
      return PlayFormLayout.text("addServer.resourcePack") + ": " + resourceMode.getMotd().getFormattedText();
   }

   /** Syntax only; typing or pasting an address must never block on DNS. */
   static boolean validAddress(String address) {
      if (address.isEmpty() || address.length() > 128) return false;
      try {
         HostAndPort parsed = HostAndPort.fromString(address);
         String host = parsed.getHost();
         if (host.isEmpty() || parsed.getPortOrDefault(25565) == 0) return false;
         if (host.contains(":")) return InetAddresses.isInetAddress(host);
         if (address.endsWith(":") || address.startsWith("[")) return false;
         if (host.matches("[0-9.]+")) return InetAddresses.isInetAddress(host);
         String ascii = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES);
         return !ascii.equals(".") && !ascii.isEmpty();
      } catch (IllegalArgumentException invalid) {
         return false;
      }
   }

   private void validateFields() {
      validAddress = validAddress(serverIPField.getText().trim());
      submit.enabled = validAddress && !serverNameField.getText().trim().isEmpty();
   }

   @Override
   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
   }

   @Override
   public void updateScreen() {
      serverNameField.updateCursorCounter();
      serverIPField.updateCursorCounter();
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      if (!button.enabled) return;
      if (button.id == 2) {
         ServerData.ServerResourceMode[] modes = ServerData.ServerResourceMode.values();
         resourceMode = modes[(resourceMode.ordinal() + 1) % modes.length];
         serverResourcePacks.displayString = resourceLabel();
      } else if (button.id == 1) {
         parentScreen.confirmClicked(false, 0);
      } else if (button.id == 0) {
         validateFields();
         if (!submit.enabled) return;
         serverData.serverName = serverNameField.getText().trim();
         serverData.serverIP = serverIPField.getText().trim();
         serverData.setResourceMode(resourceMode);
         parentScreen.confirmClicked(true, 0);
      }
   }

   @Override
   public void keyTyped(char ch, int key) throws IOException {
      if (key == Keyboard.KEY_ESCAPE) {
         parentScreen.confirmClicked(false, 0);
      } else if (key == Keyboard.KEY_TAB) {
         boolean toAddress = serverNameField.isFocused();
         serverIPField.setFocused(toAddress);
         serverNameField.setFocused(!toAddress);
      } else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
         if (submit.enabled) actionPerformed(submit);
         else {
            boolean missingName = serverNameField.getText().trim().isEmpty();
            serverNameField.setFocused(missingName);
            serverIPField.setFocused(!missingName);
         }
      } else {
         serverNameField.textboxKeyTyped(ch, key);
         serverIPField.textboxKeyTyped(ch, key);
         validateFields();
      }
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      form.draw(editing ? "addServer.title" : "selectServer.add");
      form.label("addServer.enterName", serverNameField.yPosition);
      form.label("addServer.enterIp", serverIPField.yPosition);
      serverNameField.drawTextBoxWithShadowOption(false);
      serverIPField.drawTextBoxWithShadowOption(false);
      boolean missingName = serverNameField.getText().trim().isEmpty();
      boolean invalid = !validAddress && !serverIPField.getText().trim().isEmpty();
      if (missingName) {
         ClientMenuTab.menuTextRight(PlaySelectionLayout.label("nameRequired"), form.left + form.width,
               serverNameField.yPosition - (form.compact ? 13 : 16), 0xFFFFA9AD);
      }
      if (!validAddress) {
         form.hint(PlaySelectionLayout.label(invalid ? "invalidAddress" : "addressHint"),
               serverIPField.yPosition + form.controlH + 4, invalid);
      }
      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   @Override
   public void mouseClicked(int x, int y, int button) throws IOException {
      serverNameField.mouseClicked(x, y, button);
      serverIPField.mouseClicked(x, y, button);
      super.mouseClicked(x, y, button);
   }
}
