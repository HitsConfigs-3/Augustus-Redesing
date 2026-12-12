package net.augustus.ui.modern.components;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.augustus.ClientManagers;
import net.augustus.modules.render.CustomCape;
import net.augustus.render.BufferedImageTextureUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ImageBufferDownload;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StringUtils;
import net.optifine.config.Config;
import org.lwjgl.opengl.GL11;

/**
 * Interactive full-body 3D player + cape preview renderer for Skin Customization.
 * Mirrors {@link EnumPlayerModelParts} toggles, pose selection, Slim/Classic arm style,
 * live drag rotation, zoom, and {@link CustomCape} selection in real time.
 */
public final class SkinPreviewRenderer {
   public static final int POSE_IDLE = 0;
   public static final int POSE_WALK = 1;
   public static final int POSE_SNEAK = 2;
   public static final int POSE_WAVE = 3;

   private static final float MODEL_HEIGHT = 2.0F;
   private static final float MODEL_FEET_Y = 1.5F;
   private static final float MODEL_SCALE = 0.0625F;

   private static final ResourceLocation STEVE_SKIN = new ResourceLocation("textures/entity/steve.png");
   private static final ResourceLocation ALEX_SKIN = new ResourceLocation("textures/entity/alex.png");

   private static ModelPlayer classicModel;
   private static ModelPlayer slimModel;
   private static final Map<String, ResourceLocation> downloadedSkins = new HashMap<>();
   private static long startNanos = System.nanoTime();

   private SkinPreviewRenderer() {
   }

   public static void drawFullPreview(
      float stageX,
      float stageY,
      float stageW,
      float stageH,
      String previewUsername,
      boolean slimArms,
      int poseMode,
      float yawDeg,
      float pitchDeg,
      float zoom,
      boolean autoSpin,
      EnumPlayerModelParts highlightedPart,
      float flashStrength,
      int mouseX,
      int mouseY,
      boolean hoveredStage
   ) {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null || mc.getTextureManager() == null || stageW < 40.0F || stageH < 60.0F) {
         return;
      }

      float centerX = stageX + stageW * 0.5F;
      float feetY = stageY + stageH * 0.86F;
      float modelHeightPx = Math.max(54.0F, stageH * 0.70F) * Math.max(0.65F, Math.min(1.45F, zoom));

      // Floor pedestal shadow & theme halo under player's feet
      int accent = UiTheme.accentColor();
      float haloR = Math.max(24.0F, modelHeightPx * 0.34F);
      GlassRenderer.drawRadialGlow(
         stageX, stageY, stageW, stageH, 8.0F,
         centerX, feetY - 2.0F, haloR, haloR * 0.32F, 2.0F, 2.0F,
         UiTheme.withAlpha(accent, 48)
      );
      GlassRenderer.drawRoundedBox(
         centerX - haloR * 0.72F,
         feetY - 5.0F,
         haloR * 1.44F,
         7.0F,
         3.5F,
         UiTheme.withAlpha(0xFF000000, 95),
         UiTheme.withAlpha(accent, 110),
         0.85F
      );

      double seconds = (double)(System.nanoTime() - startNanos) / 1.0E9;
      ModelPlayer model = getModel(slimArms);
      TextureManager tm = mc.getTextureManager();
      ResourceLocation skinLoc = resolveSkinTexture(mc, tm, previewUsername, slimArms);

      // Snapshot GL state cleanly (mirroring MenuPlayerFigure safety)
      boolean wasLighting = GlStateManager.isLightingEnabled();
      boolean wasDepth = GlStateManager.isDepthEnabled();
      boolean wasTexture2D = GlStateManager.isTexture2DEnabled();
      boolean wasCull = GlStateManager.isCullEnabled();
      boolean wasBlend = GlStateManager.isBlendEnabled();
      boolean wasAlphaTest = GlStateManager.isAlphaEnabled();
      int wasDepthFunc = GlStateManager.getDepthFunc();
      boolean wasDepthMask = GlStateManager.isDepthMaskEnabled();
      int wasAlphaFunc = GlStateManager.getAlphaFunc();
      int wasBlendSrc = GlStateManager.getBlendSrcFactor();
      int wasBlendDst = GlStateManager.getBlendDstFactor();
      int wasBlendSrcAlpha = GlStateManager.getBlendSrcFactorAlpha();
      int wasBlendDstAlpha = GlStateManager.getBlendDstFactorAlpha();
      int wasBoundTexture = GlStateManager.getBoundTexture();

      GlStateManager.pushAttrib();
      GlStateManager.pushMatrix();
      try {
         GlStateManager.disableLighting();
         GlStateManager.disableCull();
         GlStateManager.enableTexture2D();
         GlStateManager.enableDepth();
         GlStateManager.depthFunc(GL11.GL_LEQUAL);
         GlStateManager.depthMask(true);
         GL11.glDepthRange(0.0, 0.42);
         GlStateManager.enableBlend();
         GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
         GlStateManager.enableAlpha();
         GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);

         // Apply active EnumPlayerModelParts visibility flags live
         Set<?> parts = mc.gameSettings.getModelParts();
         model.isChild = false;
         model.aimedBow = false;
         model.heldItemLeft = 0;
         model.heldItemRight = 0;
         model.isSneak = poseMode == POSE_SNEAK;
         model.swingProgress = poseMode == POSE_WAVE ? (float)((Math.sin(seconds * 5.2) * 0.5 + 0.5) * 0.85) : 0.0F;

         model.bipedHeadwear.showModel = parts.contains(EnumPlayerModelParts.HAT);
         model.bipedBodyWear.showModel = parts.contains(EnumPlayerModelParts.JACKET);
         model.bipedLeftArmwear.showModel = parts.contains(EnumPlayerModelParts.LEFT_SLEEVE);
         model.bipedRightArmwear.showModel = parts.contains(EnumPlayerModelParts.RIGHT_SLEEVE);
         model.bipedLeftLegwear.showModel = parts.contains(EnumPlayerModelParts.LEFT_PANTS_LEG);
         model.bipedRightLegwear.showModel = parts.contains(EnumPlayerModelParts.RIGHT_PANTS_LEG);

         float limbSwing = poseMode == POSE_WALK ? (float)(seconds * 5.2) : 0.0F;
         float limbAmount = poseMode == POSE_WALK ? 0.68F : 0.0F;
         float ageInTicks = (float)(seconds * 20.0);

         float targetHeadYaw = 0.0F;
         float targetHeadPitch = 0.0F;
         if (hoveredStage && poseMode == POSE_IDLE) {
            float dx = MathHelper.clamp_float(((float)mouseX - centerX) / Math.max(30.0F, stageW * 0.5F), -1.0F, 1.0F);
            float dy = MathHelper.clamp_float(((float)mouseY - (feetY - modelHeightPx * 0.85F)) / Math.max(30.0F, stageH * 0.45F), -1.0F, 1.0F);
            targetHeadYaw = -dx * 24.0F;
            targetHeadPitch = dy * 16.0F;
         } else {
            targetHeadYaw = (float)(Math.sin(seconds * 0.7) * 8.0);
            targetHeadPitch = (float)(Math.sin(seconds * 0.5) * 4.0);
         }

         model.setRotationAngles(limbSwing, limbAmount, ageInTicks, targetHeadYaw, targetHeadPitch, MODEL_SCALE, null);

         if (poseMode == POSE_WAVE) {
            float wave = (float)Math.sin(seconds * 6.0);
            model.bipedRightArm.rotateAngleX = -2.45F + wave * 0.16F;
            model.bipedRightArm.rotateAngleZ = 0.35F + wave * 0.32F;
            ModelBase.copyModelAngles(model.bipedRightArm, model.bipedRightArmwear);
         }

         float effectiveYaw = 180.0F + yawDeg + (autoSpin ? (float)(seconds * 34.0) : 0.0F);
         float clampedPitch = MathHelper.clamp_float(pitchDeg, -32.0F, 32.0F);
         float breathing = poseMode == POSE_IDLE ? (float)(1.0 + 0.006 * Math.sin(seconds * 1.4)) : 1.0F;
         float scale = (modelHeightPx / MODEL_HEIGHT) * breathing;

         GlStateManager.translate(centerX, feetY, 0.0F);
         GlStateManager.rotate(clampedPitch, 1.0F, 0.0F, 0.0F);
         GlStateManager.rotate(effectiveYaw, 0.0F, 1.0F, 0.0F);
         GlStateManager.scale(scale, scale, scale);
         GlStateManager.translate(0.0F, -MODEL_FEET_Y, 0.0F);
         if (poseMode == POSE_SNEAK) {
            GlStateManager.translate(0.0F, 0.2F, 0.0F);
         }

         tm.bindTexture(skinLoc);
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         renderAllSkinParts(model, highlightedPart, flashStrength, accent, seconds);

         // Render 3D Cape on back when CAPE part is enabled
         if (parts.contains(EnumPlayerModelParts.CAPE) && bindPreviewCape(mc, tm)) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, 0.0F, 0.125F);
            float walkTilt = poseMode == POSE_WALK ? Math.abs(MathHelper.sin(limbSwing * 0.6662F)) * 18.0F : 0.0F;
            float breeze = (float)(Math.sin(seconds * 2.2) * 3.0 + 6.0F + walkTilt);
            if (poseMode == POSE_SNEAK) {
               breeze += 22.0F;
               GlStateManager.translate(0.0F, 0.142F, -0.0178F);
            }
            GlStateManager.rotate(breeze, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            applyHighlightTint(highlightedPart == EnumPlayerModelParts.CAPE, flashStrength, accent, seconds);
            model.renderCape(MODEL_SCALE);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
         }
      } catch (Throwable ignored) {
      } finally {
         GlStateManager.popMatrix();
         GlStateManager.popAttrib();
         GL11.glDepthRange(0.0, 1.0);
         GlStateManager.depthFunc(wasDepthFunc);
         GlStateManager.depthMask(wasDepthMask);
         GlStateManager.tryBlendFuncSeparate(wasBlendSrc, wasBlendDst, wasBlendSrcAlpha, wasBlendDstAlpha);
         GlStateManager.alphaFunc(wasAlphaFunc, 0.1F);
         reassert(wasLighting, wasDepth, wasTexture2D, wasCull, wasBlend, wasAlphaTest);
         if (wasBoundTexture != 0) {
            GlStateManager.bindTexture(wasBoundTexture);
         }
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      }
   }

   private static void renderAllSkinParts(
      ModelPlayer model,
      EnumPlayerModelParts highlightedPart,
      float flashStrength,
      int accent,
      double seconds
   ) {
      // Base body layers
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      model.bipedHead.render(MODEL_SCALE);
      model.bipedBody.render(MODEL_SCALE);
      model.bipedRightArm.render(MODEL_SCALE);
      model.bipedLeftArm.render(MODEL_SCALE);
      model.bipedRightLeg.render(MODEL_SCALE);
      model.bipedLeftLeg.render(MODEL_SCALE);

      // Outer customization layers (react live to EnumPlayerModelParts toggles & hover feedback)
      if (model.bipedHeadwear.showModel) {
         applyHighlightTint(highlightedPart == EnumPlayerModelParts.HAT, flashStrength, accent, seconds);
         model.bipedHeadwear.render(MODEL_SCALE);
      }
      if (model.bipedBodyWear.showModel) {
         applyHighlightTint(highlightedPart == EnumPlayerModelParts.JACKET, flashStrength, accent, seconds);
         model.bipedBodyWear.render(MODEL_SCALE);
      }
      if (model.bipedLeftArmwear.showModel) {
         applyHighlightTint(highlightedPart == EnumPlayerModelParts.LEFT_SLEEVE, flashStrength, accent, seconds);
         model.bipedLeftArmwear.render(MODEL_SCALE);
      }
      if (model.bipedRightArmwear.showModel) {
         applyHighlightTint(highlightedPart == EnumPlayerModelParts.RIGHT_SLEEVE, flashStrength, accent, seconds);
         model.bipedRightArmwear.render(MODEL_SCALE);
      }
      if (model.bipedLeftLegwear.showModel) {
         applyHighlightTint(highlightedPart == EnumPlayerModelParts.LEFT_PANTS_LEG, flashStrength, accent, seconds);
         model.bipedLeftLegwear.render(MODEL_SCALE);
      }
      if (model.bipedRightLegwear.showModel) {
         applyHighlightTint(highlightedPart == EnumPlayerModelParts.RIGHT_PANTS_LEG, flashStrength, accent, seconds);
         model.bipedRightLegwear.render(MODEL_SCALE);
      }
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static void applyHighlightTint(boolean highlighted, float flashStrength, int accent, double seconds) {
      if (!highlighted) {
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         return;
      }
      float pulse = (float)(0.5 + 0.5 * Math.sin(seconds * 8.0)) * 0.45F + Math.max(0.0F, flashStrength) * 0.45F;
      float r = 1.0F + ((float)(accent >> 16 & 255) / 255.0F - 0.5F) * pulse;
      float g = 1.0F + ((float)(accent >> 8 & 255) / 255.0F - 0.5F) * pulse;
      float b = 1.0F + ((float)(accent & 255) / 255.0F - 0.5F) * pulse;
      GlStateManager.color(
         MathHelper.clamp_float(r, 0.7F, 1.35F),
         MathHelper.clamp_float(g, 0.7F, 1.35F),
         MathHelper.clamp_float(b, 0.7F, 1.35F),
         1.0F
      );
   }

   private static ModelPlayer getModel(boolean slimArms) {
      if (slimArms) {
         if (slimModel == null) {
            slimModel = new ModelPlayer(0.0F, true);
         }
         return slimModel;
      }
      if (classicModel == null) {
         classicModel = new ModelPlayer(0.0F, false);
      }
      return classicModel;
   }

   private static ResourceLocation resolveSkinTexture(Minecraft mc, TextureManager tm, String username, boolean slimArms) {
      String clean = username != null ? StringUtils.stripControlCodes(username).trim() : "";
      if (clean.isEmpty() && mc.getSession() != null) {
         clean = StringUtils.stripControlCodes(mc.getSession().getUsername()).trim();
      }

      if (mc.thePlayer != null && mc.getNetHandler() != null && (clean.isEmpty() || clean.equalsIgnoreCase(mc.thePlayer.getName()))) {
         try {
            ResourceLocation loc = mc.thePlayer.getLocationSkin();
            if (loc != null && isUsable(tm, loc)) {
               return loc;
            }
         } catch (Throwable ignored) {
         }
      }

      if (!clean.isEmpty()) {
         String key = clean.toLowerCase();
         ResourceLocation cached = downloadedSkins.get(key);
         if (cached == null) {
            cached = new ResourceLocation("skins_preview/" + key);
            downloadedSkins.put(key, cached);
            String url = "https://minotar.net/skin/" + clean + ".png";
            ThreadDownloadImageData data = new ThreadDownloadImageData(
               null,
               url,
               slimArms ? ALEX_SKIN : STEVE_SKIN,
               new ImageBufferDownload()
            );
            tm.loadTexture(cached, (ITextureObject)data);
         }
         if (isUsable(tm, cached)) {
            return cached;
         }
      }

      return slimArms ? ALEX_SKIN : STEVE_SKIN;
   }

   private static boolean bindPreviewCape(Minecraft mc, TextureManager tm) {
      if (!Config.isShowCapes()) {
         return false;
      }
      CustomCape cc = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.customCape : null;
      if (cc != null && cc.isToggled()) {
         try {
            if ("LabyMod".equals(cc.type.getSelectedValue())) {
               String selected = cc.labyModCapes.getSelectedValue();
               Object texObj = selected != null ? cc.customCapeTextures.get(selected) : null;
               if (texObj instanceof Integer && (Integer)texObj != 0) {
                  GlStateManager.bindTexture((Integer)texObj);
                  return true;
               }
            } else {
               String selected = cc.mojangCapes.getSelectedValue();
               Object resObj = selected != null ? cc.mojangCapeResources.get(selected) : null;
               if (resObj instanceof ResourceLocation) {
                  tm.bindTexture((ResourceLocation)resObj);
                  return true;
               }
            }
         } catch (Throwable ignored) {
         }
      }

      if (mc.thePlayer != null) {
         try {
            ResourceLocation capeLoc = mc.thePlayer.getLocationCape();
            if (capeLoc != null) {
               tm.bindTexture(capeLoc);
               return true;
            }
         } catch (Throwable ignored) {
         }
      }
      return false;
   }

   private static boolean isUsable(TextureManager tm, ResourceLocation loc) {
      if (loc == null) {
         return false;
      }
      ITextureObject tex = tm.getTexture(loc);
      if (tex == null) {
         return false;
      }
      if (tex instanceof ThreadDownloadImageData) {
         return ((ThreadDownloadImageData)tex).imageFound == Boolean.TRUE;
      }
      return true;
   }

   private static void reassert(boolean lighting, boolean depth, boolean texture2D, boolean cull, boolean blend, boolean alphaTest) {
      if (lighting) {
         GlStateManager.enableLighting();
      } else {
         GlStateManager.disableLighting();
      }
      if (depth) {
         GlStateManager.enableDepth();
      } else {
         GlStateManager.disableDepth();
      }
      if (texture2D) {
         GlStateManager.enableTexture2D();
      } else {
         GlStateManager.disableTexture2D();
      }
      if (cull) {
         GlStateManager.enableCull();
      } else {
         GlStateManager.disableCull();
      }
      if (blend) {
         GlStateManager.enableBlend();
      } else {
         GlStateManager.disableBlend();
      }
      if (alphaTest) {
         GlStateManager.enableAlpha();
      } else {
         GlStateManager.disableAlpha();
      }
   }
}
