package net.minecraft.client.gui;

import net.augustus.ui.modern.render.LucideIcon;
import net.minecraft.client.network.LanServerDetector;
import com.google.common.base.Splitter;
import com.google.common.collect.Lists;
import java.io.IOException;
import net.augustus.viaversion.MultiplayerProtocolMenu;
import net.augustus.ui.multiplayer.ServerListHost;
import net.augustus.discord.DiscordRpcManager;
import net.augustus.ui.account.AccountEntry;
import net.augustus.Augustus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.network.OldServerPinger;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

public class GuiMultiplayer extends GuiScreen implements ServerListHost, GuiYesNoCallback {
   private PlaySelectionLayout layout;
   private GuiButton markBanned;
   public static final ResourceLocation AUGUSTUS_TEXTURE = new ResourceLocation("augustus", "pictures/true.png");
   public static final ResourceLocation AUGUSTUS_TEXTURE2 = new ResourceLocation("augustus", "pictures/false.png");
   public static final ResourceLocation AUGUSTUS_TEXTURE3 = new ResourceLocation("augustus", "pictures/unknown.png");
   private static final Logger LOGGER2 = LogManager.getLogger();
   private final OldServerPinger oldServerPinger = new OldServerPinger();
   private ServerSelectionList serverListSelector;
   private ServerList savedServerList;
   private GuiButton btnEditServer;
   private GuiButton btnSelectServer;
   private GuiButton btnDeleteServer;
   private boolean deletingServer;
   private boolean addingServer;
   private boolean editingServer;
   private boolean directConnect;
   private String hoveringText;
   private ServerData selectedServer;
   private LanServerDetector.LanServerList lanServerList;
   private LanServerDetector.ThreadLanServerFind lanServerDetector;
   private boolean initialized;
   private int layoutCount;

   public void moveServerUp(ServerListEntryNormal serverListEntryNormal, int n, boolean flag) {
      this.moveServer(n, flag ? 0 : n - 1);
   }

   public void connectToSelected() {
      GuiListExtended.IGuiListEntry guiListEntry = this.serverListSelector.getSelectedSlotIndex() < 0 ? null : this.serverListSelector.getEntry(this.serverListSelector.getSelectedSlotIndex());
      if (guiListEntry instanceof ServerListEntryNormal) {
         this.connectToServer(((ServerListEntryNormal)guiListEntry).getServerData());
      } else if (guiListEntry instanceof ServerListEntryLanDetected) {
         LanServerDetector.LanServer lanServer = ((ServerListEntryLanDetected)guiListEntry).getLanServer();
         this.connectToServer(new ServerData(lanServer.getServerMotd(), lanServer.getServerIpPort(), true));
      }
   }

   public void renderHoveringText(GuiScreen screen, int n, int n2) {
      if (this.hoveringText != null) {
         screen.drawHoveringText(Lists.newArrayList(Splitter.on("\n").split(this.hoveringText)), n, n2);
      }
   }

   @Override
   public void initGui() {
      MultiplayerProtocolMenu.getSidebar().initSidebar();
      DiscordRpcManager discordRpcManager = Augustus.getInstance().getDiscordRpcManager();
      discordRpcManager.updatePresence("Dream Visuals - Menu", DiscordRpcManager.DEFAULT_STATE);
      Keyboard.enableRepeatEvents(true);
      // Esc in an edit or direct-connect form can return without a confirmation callback.
      this.deletingServer = this.addingServer = this.editingServer = this.directConnect = false;
      if (!this.initialized) {
         this.initialized = true;
         this.savedServerList = new ServerList(this.mc);
         this.lanServerList = new LanServerDetector.LanServerList();
         this.serverListSelector = new ServerSelectionList(this, this.mc, this.width, this.height, 0, this.height, PlaySelectionLayout.ROW);
         this.serverListSelector.loadInternetServers(this.savedServerList);
      }
      if (this.lanServerDetector == null || !this.lanServerDetector.isAlive()) {
         try {
            this.lanServerDetector = new LanServerDetector.ThreadLanServerFind(this.lanServerList);
            this.lanServerDetector.start();
         } catch (IOException e) {
            LOGGER2.warn("Unable to start LAN server detection: " + e.getMessage());
         }
      }
      this.layoutList();
   }

   private void layoutList() {
      this.layoutCount = this.serverListSelector.getSize();
      this.layout = new PlaySelectionLayout(this.width, this.height, true, this.layoutCount);
      this.layout.position(this.serverListSelector);
      this.buttonList.clear();
      this.createButtons();
      PlaySelectionLayout.reveal(this.serverListSelector, this.getSelectedSlotIndex());
   }

   public void selectServer(int n) {
      if (n < 0 || n >= this.serverListSelector.getSize()) n = -1;
      this.serverListSelector.setSelectedSlotIndex(n);
      GuiListExtended.IGuiListEntry guiListEntry = n < 0 ? null : this.serverListSelector.getEntry(n);
      boolean saved = guiListEntry instanceof ServerListEntryNormal;
      this.btnSelectServer.enabled = guiListEntry != null;
      this.btnEditServer.enabled = this.btnDeleteServer.enabled = saved;
      this.markBanned.visible = this.markBanned.enabled = saved && this.hasAccount();
   }

   private boolean hasAccount() {
      return this.mc.getSession() != null && this.mc.getSession().getAccountEntry() != null;
   }

   @Override
   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      if (!MultiplayerProtocolMenu.getSidebar().handleMouseWheel()) {
         this.serverListSelector.handleMouseInput(false);
      }
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      MultiplayerProtocolMenu.getSidebar().mouseClickMove(mouseX, mouseY);
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (!MultiplayerProtocolMenu.getSidebar().mouseClicked(mouseX, mouseY, mouseButton)) {
         super.mouseClicked(mouseX, mouseY, mouseButton);
         if (mouseButton == 0) this.serverListSelector.mouseClicked(mouseX, mouseY, mouseButton);
      }
   }

   public void moveServerDown(ServerListEntryNormal serverListEntryNormal, int n, boolean flag) {
      this.moveServer(n, flag ? this.savedServerList.countServers() - 1 : n + 1);
   }

   private void moveServer(int from, int to) {
      if (from < 0 || to < 0 || from >= this.savedServerList.countServers() || to >= this.savedServerList.countServers()) return;
      this.savedServerList.swapServers(from, to);
      this.serverListSelector.loadInternetServers(this.savedServerList);
      this.selectServer(to);
      PlaySelectionLayout.reveal(this.serverListSelector, to);
   }

   @Override
   public void updateScreen() {
      super.updateScreen();
      synchronized (this.lanServerList) {
         if (this.lanServerList.getWasUpdated()) {
            this.serverListSelector.setLanServerList(this.lanServerList.getLanServers());
            this.lanServerList.setWasNotUpdated();
         }
      }
      if (this.layoutCount != this.serverListSelector.getSize()) this.layoutList();

      this.oldServerPinger.pingPendingNetworks();
   }

   public GuiMultiplayer(GuiScreen screen) {
      super(screen);
   }

   public boolean canMoveUp(ServerListEntryNormal serverListEntryNormal, int n) {
      return n > 0;
   }

   @Override
   public void confirmClicked(boolean flag, int n) {
      GuiListExtended.IGuiListEntry guiListEntry = this.serverListSelector.getSelectedSlotIndex() < 0 ? null : this.serverListSelector.getEntry(this.serverListSelector.getSelectedSlotIndex());
      if (this.deletingServer) {
         this.deletingServer = false;
         if (flag && guiListEntry instanceof ServerListEntryNormal) {
            this.savedServerList.removeServerData(this.serverListSelector.getSelectedSlotIndex());
            this.savedServerList.saveServerList();
            this.serverListSelector.loadInternetServers(this.savedServerList);
            this.serverListSelector.setSelectedSlotIndex(Math.min(n, this.serverListSelector.getSize() - 1));
         }

         this.mc.displayGuiScreen(this);
      } else if (this.directConnect) {
         this.directConnect = false;
         if (flag) {
            this.connectToServer(this.selectedServer);
         } else {
            this.mc.displayGuiScreen(this);
         }
      } else if (this.addingServer) {
         this.addingServer = false;
         if (flag) {
            this.savedServerList.addServerData(this.selectedServer);
            this.savedServerList.saveServerList();
            this.serverListSelector.loadInternetServers(this.savedServerList);
            this.serverListSelector.setSelectedSlotIndex(this.savedServerList.countServers() - 1);
         }

         this.mc.displayGuiScreen(this);
      } else if (this.editingServer) {
         this.editingServer = false;
         if (flag && guiListEntry instanceof ServerListEntryNormal) {
            ServerData serverData = ((ServerListEntryNormal)guiListEntry).getServerData();
            if (!serverData.serverIP.equals(this.selectedServer.serverIP)) {
               this.selectedServer.setBase64EncodedIconData(null);
               this.savedServerList.setServerData(this.getSelectedSlotIndex(), this.selectedServer);
            } else {
               serverData.copyFrom(this.selectedServer);
            }
            this.savedServerList.saveServerList();
            this.serverListSelector.loadInternetServers(this.savedServerList);
         }

         this.mc.displayGuiScreen(this);
      }
   }

   public void createButtons() {
      this.buttonList.add(this.layout.back());
      this.buttonList.add(this.layout.tool(3, "selectServer.add", LucideIcon.PLUS));
      this.buttonList.add(this.layout.tool(4, "selectServer.direct", LucideIcon.LINK));
      this.buttonList.add(this.layout.tool(8, "selectServer.refresh", LucideIcon.REFRESH_CW));
      this.btnSelectServer = this.addAction(1, "selectServer.select", LucideIcon.LOGIN);
      this.btnEditServer = this.addAction(7, "selectServer.edit", LucideIcon.FILE_TEXT);
      this.btnDeleteServer = this.addAction(2, "selectServer.delete", LucideIcon.TRASH_2);
      this.markBanned = this.addAction(-1338, "augustus.play.markBanned", LucideIcon.ALERT_TRIANGLE);
      this.selectServer(Math.max(0, Math.min(this.getSelectedSlotIndex(), this.layoutCount - 1)));
   }

   private GuiButton addAction(int id, String label, LucideIcon icon) {
      GuiButton button = this.layout.action(id, label, icon);
      this.buttonList.add(button);
      return button;
   }

   private void connectToServer(ServerData serverData) {
      this.mc.displayGuiScreen(new GuiConnecting(this, this.mc, serverData));
   }

   @Override
   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
      if (this.lanServerDetector != null) {
         this.lanServerDetector.interrupt();
         this.lanServerDetector = null;
      }

      this.oldServerPinger.clearPendingNetworks();
      if (this.savedServerList == null) return;
      for (int i = 0; i < this.savedServerList.countServers(); i++) {
         ServerData server = this.savedServerList.getServerData(i);
         if (server.pingToServer == -2 || "Pinging...".equals(server.serverMOTD)) server.pinged = false;
      }
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.hoveringText = null;
      this.layout.draw(this, I18n.format("multiplayer.title", new Object[0]), this.layoutCount,
            this.lanServerDetector != null && this.lanServerDetector.isAlive());
      this.serverListSelector.drawScreen(mouseX, mouseY, partialTicks);
      super.drawScreen(mouseX, mouseY, partialTicks);
      this.layout.tooltips(this, mouseX, mouseY);
      this.renderHoveringText(this, mouseX, mouseY);
      MultiplayerProtocolMenu.getSidebar().drawSidebar(mouseX, mouseY, partialTicks);
   }

   private void refreshServerList() {
      int index = this.getSelectedSlotIndex();
      this.oldServerPinger.clearPendingNetworks();
      this.savedServerList.loadServerList();
      this.serverListSelector.loadInternetServers(this.savedServerList);
      this.serverListSelector.setSelectedSlotIndex(index);
      this.layoutList();
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      if (button.enabled && button.visible) {
         GuiListExtended.IGuiListEntry guiListEntry = this.serverListSelector.getSelectedSlotIndex() < 0 ? null : this.serverListSelector.getEntry(this.serverListSelector.getSelectedSlotIndex());
         if (button.id == 2 && guiListEntry instanceof ServerListEntryNormal) {
            String serverName = ((ServerListEntryNormal)guiListEntry).getServerData().serverName;
            if (serverName != null) {
               this.deletingServer = true;
               String str = I18n.format("selectServer.deleteQuestion", new Object[0]);
               String str2 = "'" + serverName + "' " + I18n.format("selectServer.deleteWarning", new Object[0]);
               String str3 = I18n.format("selectServer.deleteButton", new Object[0]);
               String str4 = I18n.format("gui.cancel", new Object[0]);
               GuiYesNo guiYesNo = new GuiYesNo(this, str, str2, str3, str4, this.serverListSelector.getSelectedSlotIndex());
               this.mc.displayGuiScreen(guiYesNo);
            }
         } else if (button.id == 1) {
            this.connectToSelected();
         } else if (button.id == 4) {
            this.directConnect = true;
            this.mc.displayGuiScreen(new GuiScreenServerList(
               this, this.selectedServer = new ServerData(I18n.format("selectServer.defaultName", new Object[0]), "", false)
            ));
         } else if (button.id == 3) {
            this.addingServer = true;
            this.mc.displayGuiScreen((GuiScreen)new GuiScreenAddServer(
               this, this.selectedServer = new ServerData(I18n.format("selectServer.defaultName", new Object[0]), "", false)
            ));
         } else if (button.id == 7 && guiListEntry instanceof ServerListEntryNormal) {
            this.editingServer = true;
            ServerData serverData = ((ServerListEntryNormal)guiListEntry).getServerData();
            this.selectedServer = new ServerData(serverData.serverName, serverData.serverIP, false);
            this.selectedServer.copyFrom(serverData);
            this.mc.displayGuiScreen((GuiScreen)new GuiScreenAddServer(this, this.selectedServer));
         } else if (button.id == 0) {
            GuiScreen parentScreen2 = this.parentScreen;
            this.mc.displayGuiScreen(parentScreen2);
         } else if (button.id == 8) {
            this.refreshServerList();
         } else if (button.id == -1338
            && guiListEntry instanceof ServerListEntryNormal
            && Minecraft.getMinecraft().getSession() != null
            && Minecraft.getMinecraft().getSession().getAccountEntry() != null) {
            ServerData serverData2 = ((ServerListEntryNormal)guiListEntry).getServerData();
            if (serverData2 != null) {
               AccountEntry accountEntry = Minecraft.getMinecraft().getSession().getAccountEntry();
               String serverIP = serverData2.serverIP;
               Long val = 0L;
               accountEntry.markBannedOnServer(serverIP, val);
            }
         }
      }
   }

   public OldServerPinger getOldServerPinger() {
      return this.oldServerPinger;
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      int current = this.getSelectedSlotIndex();
      int next = PlaySelectionLayout.navigation(keyCode, this.serverListSelector, current);
      if (keyCode >= Keyboard.KEY_1 && keyCode <= Keyboard.KEY_9) next = keyCode - Keyboard.KEY_1;
      if (keyCode == Keyboard.KEY_F5) {
         this.refreshServerList();
      } else if (next >= 0 && next < this.serverListSelector.getSize()) {
         if (isShiftKeyDown() && (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN)) {
            if (next != current) this.moveServer(current, next);
         } else {
            this.selectServer(next);
            PlaySelectionLayout.reveal(this.serverListSelector, next);
         }
      } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
         this.actionPerformed(this.btnSelectServer);
      } else if (keyCode == Keyboard.KEY_F2) {
         this.actionPerformed(this.btnEditServer);
      } else if (keyCode == Keyboard.KEY_DELETE) {
         this.actionPerformed(this.btnDeleteServer);
      } else {
         super.keyTyped(typedChar, keyCode);
      }
   }

   public boolean canMoveDown(ServerListEntryNormal serverListEntryNormal, int n) {
      return n < this.savedServerList.countServers() - 1;
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.serverListSelector.mouseReleased(mouseX, mouseY, state);
   }

   public ServerList getServerList() {
      return this.savedServerList;
   }

   /**
    * The row this screen currently has selected, for the entries that paint themselves.
    *
    * <p>WHY this accessor exists: a {@code GuiListExtended} entry is handed the <em>hover</em> boolean by
    * {@code GuiListExtended.drawSlot} (it is {@code getSlotIndexFromScreenCoords(...) == n}), so a server row
    * cannot tell from its arguments whether it is the selected one - and the selection is what decides if it
    * wears {@link net.augustus.ui.modern.render.MenuScreenSkin#drawSelectionRing}. The index lives on the list,
    * the list lives here, and the entry only holds the {@code ServerListHost}; this is the read-only bridge,
    * with no state and no layout of its own. The {@code -1} is the list's own "nothing selected".</p>
    */
   public int getSelectedSlotIndex() {
      return this.serverListSelector == null ? -1 : this.serverListSelector.getSelectedSlotIndex();
   }

   public void setHoveringText(String str) {
      this.hoveringText = str;
   }

}
