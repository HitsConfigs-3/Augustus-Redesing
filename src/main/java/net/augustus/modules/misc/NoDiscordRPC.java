package net.augustus.modules.misc;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.discord.DiscordRpcManager;
import net.augustus.Augustus;
import net.augustus.clickgui.ClickGuiScreen;
import net.minecraft.client.gui.GuiChat;

public class NoDiscordRPC extends Module {

   public NoDiscordRPC() {
       super("NoDiscordRPC", "KeinDiscord", new Color(180, 246, 250), Categorys.MISC);
   }

   public void onEnable() {
      if (mc.isNotInGui() || mc.currentScreen instanceof GuiChat || mc.thePlayer != null || mc.theWorld != null || mc.currentScreen instanceof ClickGuiScreen) {
         Augustus.getInstance().getDiscordRpcManager().shutdown();
      }
   }

   public void onDisable() {
      if (!mc.isNotInGui() && !(mc.currentScreen instanceof GuiChat)) {
         if (mc.thePlayer == null) {
            if (mc.theWorld == null && !(mc.currentScreen instanceof ClickGuiScreen)) {
               return;
            }
         }
      }

      DiscordRpcManager discordRpcManager = Augustus.getInstance().getDiscordRpcManager();
      discordRpcManager.start();
      if (mc.theWorld != null) {
         if (mc.isSingleplayer()) {
            discordRpcManager.updatePresence("Dream Visuals - Singleplayer", DiscordRpcManager.DEFAULT_STATE);
         } else {
            discordRpcManager.updatePresence("Dream Visuals - Multiplayer", DiscordRpcManager.DEFAULT_STATE);
         }
      } else {
         discordRpcManager.updatePresence(DiscordRpcManager.DEFAULT_DETAILS, DiscordRpcManager.DEFAULT_STATE);
      }
   }

   public void updateEventSubscriptions() {
   }

}
