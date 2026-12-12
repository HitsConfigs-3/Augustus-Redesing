package net.augustus.ui.modern.components;

import com.google.common.collect.Lists;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.client.resources.data.PackMetadataSection;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Util;
import org.lwjgl.Sys;

/**
 * Manages active/available {@link ResourcePackRepository.Entry} lists, priority
 * reordering, live folder scanning, pack icons, and asynchronous apply/reload.
 */
public final class ResourcePacksViewHelper {
   public static final int TAB_ALL = 0;
   public static final int TAB_ACTIVE = 1;
   public static final int TAB_AVAILABLE = 2;

   private final List<ResourcePackRepository.Entry> availablePacks = new ArrayList<>();
   private final List<ResourcePackRepository.Entry> selectedPacks = new ArrayList<>();
   private boolean pendingChanges = false;
   private boolean initialized = false;
   private ResourceLocation defaultIconLoc = null;

   public static String tabDisplayName(int tab) {
      switch (tab) {
         case TAB_ACTIVE:
            return "Active Order";
         case TAB_AVAILABLE:
            return "Available";
         case TAB_ALL:
         default:
            return "All Packs";
      }
   }

   public void ensureSynced(Minecraft mc) {
      if (!this.initialized) {
         this.refreshFromRepository(mc);
      }
   }

   public void refreshFromRepository(Minecraft mc) {
      if (mc == null || mc.getResourcePackRepository() == null) {
         return;
      }
      ResourcePackRepository repo = mc.getResourcePackRepository();
      repo.updateRepositoryEntriesAll();

      this.availablePacks.clear();
      this.selectedPacks.clear();

      List<ResourcePackRepository.Entry> activeBottomToTop = repo.getRepositoryEntries();
      List<ResourcePackRepository.Entry> avail = new ArrayList<>(repo.getRepositoryEntriesAll());
      avail.removeAll(activeBottomToTop);
      this.availablePacks.addAll(avail);

      // Display order places highest-priority pack at index 0.
      this.selectedPacks.addAll(Lists.reverse(activeBottomToTop));
      this.pendingChanges = false;
      this.initialized = true;
   }

   public List<ResourcePackRepository.Entry> getAvailablePacks() {
      return this.availablePacks;
   }

   public List<ResourcePackRepository.Entry> getSelectedPacks() {
      return this.selectedPacks;
   }

   public boolean hasPendingChanges() {
      return this.pendingChanges;
   }

   public void addPack(ResourcePackRepository.Entry entry, boolean atTop) {
      if (entry == null || !this.availablePacks.remove(entry)) {
         return;
      }
      if (atTop || this.selectedPacks.isEmpty()) {
         this.selectedPacks.add(0, entry);
      } else {
         this.selectedPacks.add(entry);
      }
      this.pendingChanges = true;
   }

   public void removePack(ResourcePackRepository.Entry entry) {
      if (entry == null || !this.selectedPacks.remove(entry)) {
         return;
      }
      this.availablePacks.add(0, entry);
      this.pendingChanges = true;
   }

   public void moveSelected(int index, int delta) {
      int next = index + delta;
      if (index < 0 || index >= this.selectedPacks.size() || next < 0 || next >= this.selectedPacks.size()) {
         return;
      }
      ResourcePackRepository.Entry moved = this.selectedPacks.remove(index);
      this.selectedPacks.add(next, moved);
      this.pendingChanges = true;
   }

   public void clearAllSelected() {
      if (this.selectedPacks.isEmpty()) {
         return;
      }
      this.availablePacks.addAll(0, this.selectedPacks);
      this.selectedPacks.clear();
      this.pendingChanges = true;
   }

   public void applyAndReload(Minecraft mc) {
      if (mc == null || mc.getResourcePackRepository() == null) {
         return;
      }
      List<ResourcePackRepository.Entry> toApply = new ArrayList<>(this.selectedPacks);
      Collections.reverse(toApply);

      mc.getResourcePackRepository().setRepositories(toApply);
      mc.gameSettings.resourcePacks.clear();
      mc.gameSettings.incompatibleResourcePacks.clear();

      for (ResourcePackRepository.Entry entry : toApply) {
         mc.gameSettings.resourcePacks.add(entry.getResourcePackName());
         if (entry.getPackFormat() != 1) {
            mc.gameSettings.incompatibleResourcePacks.add(entry.getResourcePackName());
         }
      }

      mc.gameSettings.saveOptions();
      mc.refreshResources();
      this.pendingChanges = false;
   }

   public void bindDefaultIcon(Minecraft mc) {
      if (mc == null || mc.getTextureManager() == null || mc.getResourcePackRepository() == null) {
         return;
      }
      if (this.defaultIconLoc == null) {
         DynamicTexture dyn;
         try {
            dyn = new DynamicTexture(mc.getResourcePackRepository().rprDefaultResourcePack.getPackImage());
         } catch (IOException e) {
            dyn = TextureUtil.missingTexture;
         }
         this.defaultIconLoc = mc.getTextureManager().getDynamicTextureLocation("texturepackicon", dyn);
      }
      mc.getTextureManager().bindTexture(this.defaultIconLoc);
   }

   public String getDefaultDescription(Minecraft mc) {
      if (mc == null || mc.getResourcePackRepository() == null) {
         return "The default look of Minecraft";
      }
      try {
         IResourcePack def = mc.getResourcePackRepository().rprDefaultResourcePack;
         PackMetadataSection meta = (PackMetadataSection)def.getPackMetadata(mc.getResourcePackRepository().rprMetadataSerializer, "pack");
         if (meta != null && meta.getPackDescription() != null) {
            return meta.getPackDescription().getFormattedText();
         }
      } catch (Exception ignored) {
      }
      return "The default look of Minecraft";
   }

   public static void openResourcePacksFolder(Minecraft mc) {
      if (mc == null || mc.getResourcePackRepository() == null) {
         return;
      }
      File dir = mc.getResourcePackRepository().getDirResourcepacks();
      if (!dir.exists()) {
         dir.mkdirs();
      }
      String abs = dir.getAbsolutePath();
      try {
         if (Util.getOSType() == Util.EnumOS.OSX) {
            Runtime.getRuntime().exec(new String[]{"/usr/bin/open", abs});
            return;
         }
         if (Util.getOSType() == Util.EnumOS.WINDOWS) {
            Runtime.getRuntime().exec(String.format("cmd.exe /C start \"Open file\" \"%s\"", abs));
            return;
         }
      } catch (IOException ignored) {
      }
      try {
         Class<?> desktopClass = Class.forName("java.awt.Desktop");
         Object desktop = desktopClass.getMethod("getDesktop").invoke(null);
         desktopClass.getMethod("browse", URI.class).invoke(desktop, dir.toURI());
      } catch (Throwable ignored) {
         Sys.openURL("file://" + abs);
      }
   }

   public static String stripFormatting(String raw) {
      if (raw == null) {
         return "";
      }
      return raw.replaceAll("\u00a7.", "").replace('\n', ' ').trim();
   }
}
