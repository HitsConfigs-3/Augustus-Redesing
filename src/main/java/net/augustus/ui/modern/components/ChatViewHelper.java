package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.List;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;

/**
 * Organizes Chat Settings into Appearance &amp; Size + Links &amp; Tools tabs,
 * plus renders an interactive miniature live chat preview reacting to all chat sliders.
 */
public final class ChatViewHelper {
   public static final int TAB_APPEARANCE = 0;
   public static final int TAB_LINKS_TOOLS = 1;

   public static final class ChatSection {
      public final String id;
      public final String title;
      public final List<GameSettings.Options> options = new ArrayList<>();

      public ChatSection(String id, String title) {
         this.id = id;
         this.title = title;
      }
   }

   private ChatViewHelper() {
   }

   public static String tabDisplayName(int tab) {
      return tab == TAB_LINKS_TOOLS ? "Links & Tools" : "Box & Appearance";
   }

   public static List<ChatSection> buildSections(GameSettings gs, int tab, String searchQuery) {
      List<ChatSection> out = new ArrayList<>();
      String needle = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
      boolean searching = !needle.isEmpty();

      if (searching || tab == TAB_APPEARANCE) {
         ChatSection box = new ChatSection("chat_box", "Chat Box Dimensions");
         addIfMatches(gs, box.options, GameSettings.Options.CHAT_VISIBILITY, needle);
         addIfMatches(gs, box.options, GameSettings.Options.CHAT_SCALE, needle);
         addIfMatches(gs, box.options, GameSettings.Options.CHAT_OPACITY, needle);
         addIfMatches(gs, box.options, GameSettings.Options.CHAT_WIDTH, needle);
         addIfMatches(gs, box.options, GameSettings.Options.CHAT_HEIGHT_FOCUSED, needle);
         addIfMatches(gs, box.options, GameSettings.Options.CHAT_HEIGHT_UNFOCUSED, needle);
         addIfMatches(gs, box.options, GameSettings.Options.CHAT_COLOR, needle);
         addIfMatches(gs, box.options, GameSettings.Options.REDUCED_DEBUG_INFO, needle);
         if (!box.options.isEmpty()) {
            out.add(box);
         }
      }

      if (searching || tab == TAB_LINKS_TOOLS) {
         ChatSection links = new ChatSection("chat_links", "Links & Privacy");
         addIfMatches(gs, links.options, GameSettings.Options.CHAT_LINKS, needle);
         addIfMatches(gs, links.options, GameSettings.Options.CHAT_LINKS_PROMPT, needle);
         if (!links.options.isEmpty()) {
            out.add(links);
         }
      }

      return out;
   }

   private static void addIfMatches(GameSettings gs, List<GameSettings.Options> list, GameSettings.Options opt, String needle) {
      if (needle.isEmpty() || VideoOptionAdapter.getLabel(gs, opt).toLowerCase().contains(needle)) {
         list.add(opt);
      }
   }

   public static void resetChatDefaults(GameSettings gs) {
      if (gs == null) {
         return;
      }
      gs.chatVisibility = EntityPlayer.EnumChatVisibility.FULL;
      gs.chatColours = true;
      gs.chatLinks = true;
      gs.chatLinksPrompt = true;
      gs.chatOpacity = 1.0F;
      gs.chatScale = 1.0F;
      gs.chatWidth = 1.0F;
      gs.chatHeightFocused = 1.0F;
      gs.chatHeightUnfocused = 0.44366196F;
      gs.reducedDebugInfo = false;
      gs.saveOptions();
   }

   public static void clearChatHistory(Minecraft mc) {
      if (mc != null && mc.ingameGUI != null && mc.ingameGUI.getChatGUI() != null) {
         mc.ingameGUI.getChatGUI().clearChatMessages();
      }
   }

   public static void sendSampleChatMessage(Minecraft mc) {
      if (mc != null && mc.ingameGUI != null && mc.ingameGUI.getChatGUI() != null) {
         mc.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText("\u00a7d[Augustus]\u00a7r Preview: Chat settings updated."));
      }
   }

   /**
    * Draws a live miniature preview of how the in-game chat box looks with the
    * current Chat Width, Focused/Unfocused Height, Scale, Opacity, Color, and Visibility.
    */
   public static void drawLiveChatPreview(float x, float y, float w, float h, GameSettings gs, boolean simulateFocused) {
      if (gs == null) {
         return;
      }
      float pad = 8.0F;
      float innerW = w - pad * 2.0F;
      float boxW = Math.max(70.0F, innerW * (0.35F + 0.52F * gs.chatWidth));
      float heightFactor = simulateFocused ? gs.chatHeightFocused : gs.chatHeightUnfocused;
      float maxBoxH = h - 22.0F;
      float boxH = Math.max(16.0F, maxBoxH * (0.30F + 0.70F * heightFactor));
      float boxX = x + pad;
      float boxY = y + h - 8.0F - boxH;

      int bgAlpha = Math.max(18, Math.min(200, Math.round((0.12F + gs.chatOpacity * 0.58F) * 255.0F)));
      GlassRenderer.drawRoundedBox(boxX, boxY, boxW, boxH, 5.0F, UiTheme.withAlpha(0xFF000000, bgAlpha), UiTheme.withAlpha(0xFFFFFFFF, 28), 0.75F);

      if (gs.chatVisibility == EntityPlayer.EnumChatVisibility.HIDDEN) {
         WebOptionWidgets.drawFittedCentered("Chat Hidden", boxX, boxY, boxW, boxH, UiTheme.textDisabled(), true);
         return;
      }

      boolean commandsOnly = gs.chatVisibility == EntityPlayer.EnumChatVisibility.SYSTEM;
      float scale = Math.max(0.65F, Math.min(1.05F, 0.70F + gs.chatScale * 0.35F));
      float lineH = 10.5F * scale;
      int maxLines = Math.max(1, (int)((boxH - 6.0F) / lineH));

      String[] sampleLines = commandsOnly
         ? new String[]{
            "[Server] Teleported to spawn",
            "[Client] Gamemode updated to Survival",
            "[System] Only command feedback shown"
         }
         : new String[]{
            gs.chatColours ? "\u00a7d[Augustus]\u00a7r Welcome!" : "[Augustus] Welcome!",
            gs.chatColours ? "\u00a7b<Steve>\u00a7r gg wp! " + (gs.chatLinks ? "\u00a7nhttps://augustus.gg" : "https://augustus.gg") : "<Steve> gg wp! https://augustus.gg",
            gs.chatColours ? "\u00a7a[Party]\u00a7r Queuing next match in 3s..." : "[Party] Queuing next match in 3s...",
            "[Server] Saving world chunks..."
         };

      int start = Math.max(0, sampleLines.length - maxLines);
      float curY = boxY + 4.0F;
      for (int i = start; i < sampleLines.length && curY + lineH <= boxY + boxH; i++) {
         String line = sampleLines[i];
         WebOptionWidgets.drawFittedLeft(line, boxX + 6.0F, curY, boxW - 12.0F, lineH, UiTheme.textPrimary(), true);
         curY += lineH;
      }
   }
}
