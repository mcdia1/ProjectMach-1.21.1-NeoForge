package dev.local.elytraflightfx.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MsdfFont {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final ResourceLocation SHADER_ID = ResourceLocation.fromNamespaceAndPath("projectmach", "mach_msdf_text");
   private static final int[] ASCII_SIZES = new int[]{32, 64, 90, 128, 192, 256};
   private static final int[] CJK_SIZES = new int[]{32, 64};
   private static final int CJK_START = 11904;
   private static final Map<String, MsdfFont.Atlas> ATLASES = new HashMap<>();
   private static final Set<String> FAILED_ATLASES = new HashSet<>();
   private static ShaderInstance shader;
   private static boolean broken;
   private static float trackedEm;
   private static boolean fxSuppressed;
   private static boolean fxTintSuppressed;
   private static boolean fxFlowSuppressed;
   private static boolean stageFxEnabled;
   private static float stageFxLevel;
   private static float stageFxPulse;
   private static float stageFxSoft;
   private static float stageFxPad;
   private static final float OUTLINE_PAD = 0.0F;
   private static final float OUTLINE_WIDTH = 0.0F;
   private static float fxFlow;
   private static float fxGlitch;
   private static float fxRedness;
   private static float fxSlideX;
   private static float fxSlideY;
   private static float fxTime;
   private static float fxFlowPhase;
   private static float fxWarp;
   private static float fxHeat;
   private static float fxHeatAlpha = 1.0F;
   private static float fxOffline;
   private static float fxWipe = 1.0F;
   private static float fxWipeFlash;
   private static float fxWipeX0;
   private static float fxWipeX1;
   private static long lastFxDiagMs;
   private static final List<float[]> STAGE_GLYPHS = new ArrayList<>();
   private static ResourceLocation STAGE_ATLAS;
   private static int STAGE_ATLAS_W;
   private static int STAGE_ATLAS_H;

   private MsdfFont() {
   }

   public static void onRegisterShaders(RegisterShadersEvent event) {
      try {
         event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER_ID, DefaultVertexFormat.POSITION_TEX), loadedShader -> {
            shader = loadedShader;
            LOG.info("mach_msdf_text shader loaded");
         });
      } catch (RuntimeException | IOException var2) {
         broken = true;
         LOG.error("mach_msdf_text shader failed to load", var2);
      }
   }

   public static boolean available() {
      return shader != null && !broken;
   }

   private static ResourceLocation atlasJson(String family, int size) {
      return ResourceLocation.fromNamespaceAndPath("projectmach", "textcov/" + family + "_" + size + ".json");
   }

   private static ResourceLocation atlasPng(String family, int size) {
      return ResourceLocation.fromNamespaceAndPath("projectmach", "textures/textcov/" + family + "_" + size + ".png");
   }

   private static MsdfFont.Atlas atlas(String family, int size) {
      String key = family + "_" + size;
      MsdfFont.Atlas cached = ATLASES.get(key);
      if (cached != null) {
         return cached;
      } else if (FAILED_ATLASES.contains(key)) {
         return null;
      } else {
         try {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(atlasJson(family, size));
            if (resource.isEmpty()) {
               return null;
            } else {
               MsdfFont.Atlas var18;
               try (BufferedReader reader = resource.get().openAsReader()) {
                  JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                  JsonObject atlasJson = root.getAsJsonObject("atlas");
                  int width = atlasJson.get("width").getAsInt();
                  int height = atlasJson.get("height").getAsInt();
                  Map<Integer, MsdfFont.Glyph> glyphs = new HashMap<>();
                  if (root.has("glyphs")) {
                     readGlyphs(root.getAsJsonArray("glyphs"), glyphs);
                  } else if (root.has("variants")) {
                     JsonArray variants = root.getAsJsonArray("variants");

                     for (int i = 0; i < variants.size(); i++) {
                        JsonObject variant = variants.get(i).getAsJsonObject();
                        if (variant.has("glyphs")) {
                           readGlyphs(variant.getAsJsonArray("glyphs"), glyphs);
                        }
                     }
                  }

                  MsdfFont.Atlas result = new MsdfFont.Atlas(family, size, width, height, glyphs);
                  ATLASES.put(key, result);
                  var18 = result;
               }

               return var18;
            }
         } catch (RuntimeException | IOException var16) {
            if (FAILED_ATLASES.add(key)) {
               LOG.warn("MSDF atlas {} unavailable: {}", key, var16.toString());
            }

            return null;
         }
      }
   }

   private static void readGlyphs(JsonArray array, Map<Integer, MsdfFont.Glyph> target) {
      for (int i = 0; i < array.size(); i++) {
         JsonObject glyph = array.get(i).getAsJsonObject();
         JsonObject plane = glyph.getAsJsonObject("planeBounds");
         JsonObject box = glyph.getAsJsonObject("atlasBounds");
         if (plane != null && box != null) {
            target.put(
               glyph.get("unicode").getAsInt(),
               new MsdfFont.Glyph(
                  glyph.get("advance").getAsFloat(),
                  plane.get("left").getAsFloat(),
                  plane.get("bottom").getAsFloat(),
                  plane.get("right").getAsFloat(),
                  plane.get("top").getAsFloat(),
                  box.get("left").getAsFloat(),
                  box.get("bottom").getAsFloat(),
                  box.get("right").getAsFloat(),
                  box.get("top").getAsFloat()
               )
            );
         } else if (glyph.has("advance")) {
            target.put(glyph.get("unicode").getAsInt(), new MsdfFont.Glyph(glyph.get("advance").getAsFloat(), 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
         }
      }
   }

   private static int nearest(int[] sizes, float physicalSize) {
      int best = sizes[0];
      float bestRatio = Float.MAX_VALUE;

      for (int size : sizes) {
         float ratio = Math.max(physicalSize / size, size / physicalSize);
         if (ratio < bestRatio) {
            bestRatio = ratio;
            best = size;
         }
      }

      return best;
   }

   private static MsdfFont.Atlas atlasFor(int codepoint, float physicalSize) {
      if (codepoint >= 11904) {
         int size = nearest(CJK_SIZES, physicalSize);
         MsdfFont.Atlas cjk = atlas("cjk", size);
         if (cjk != null && cjk.glyphs().containsKey(codepoint)) {
            return cjk;
         } else {
            for (int other : CJK_SIZES) {
               if (other != size) {
                  MsdfFont.Atlas fallback = atlas("cjk", other);
                  if (fallback != null && fallback.glyphs().containsKey(codepoint)) {
                     return fallback;
                  }
               }
            }

            return atlas("ascii", nearest(ASCII_SIZES, physicalSize));
         }
      } else {
         MsdfFont.Atlas ascii = atlas("ascii", nearest(ASCII_SIZES, physicalSize));
         if (ascii != null && ascii.glyphs().containsKey(codepoint)) {
            return ascii;
         } else {
            for (int size : CJK_SIZES) {
               MsdfFont.Atlas fallback = atlas("cjk", size);
               if (fallback != null && fallback.glyphs().containsKey(codepoint)) {
                  return fallback;
               }
            }

            return ascii;
         }
      }
   }

   private static float guiScale() {
      return (float)Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
   }

   public static boolean supports(String text, float size) {
      if (text != null && !text.isEmpty()) {
         float physical = size * guiScale();

         for (int i = 0; i < text.length(); i++) {
            MsdfFont.Atlas atlas = atlasFor(text.charAt(i), physical);
            if (atlas == null || !atlas.glyphs().containsKey(Integer.valueOf(text.charAt(i)))) {
               return false;
            }
         }

         return true;
      } else {
         return true;
      }
   }

   public static float width(String text, float size) {
      if (text != null && !text.isEmpty()) {
         float physical = size * guiScale();
         float total = 0.0F;

         for (int i = 0; i < text.length(); i++) {
            MsdfFont.Atlas atlas = atlasFor(text.charAt(i), physical);
            if (atlas != null) {
               MsdfFont.Glyph glyph = atlas.glyphs().get(Integer.valueOf(text.charAt(i)));
               if (glyph != null) {
                  total += glyph.advance() * size;
               }
            }
         }

         return total;
      } else {
         return 0.0F;
      }
   }

   public static boolean draw(GuiGraphics graphics, String text, float x, float baselineY, float size, int color) {
      return drawInternal(graphics, text, x, baselineY, size, color, 0.0F, 0.0F, 0.0F, fxTime, 300.0F);
   }

   public static boolean drawTracked(GuiGraphics graphics, String text, float x, float baselineY, float size, int color, float trackingEm) {
      trackedEm = trackingEm;

      boolean var7;
      try {
         var7 = drawInternal(graphics, text, x, baselineY, size, color, 0.0F, 0.0F, 0.0F, fxTime, 300.0F);
      } finally {
         trackedEm = 0.0F;
      }

      return var7;
   }

   public static boolean drawTintFree(GuiGraphics graphics, String text, float x, float baselineY, float size, int color) {
      fxTintSuppressed = true;

      boolean var6;
      try {
         var6 = drawInternal(graphics, text, x, baselineY, size, color, 0.0F, 0.0F, 0.0F, fxTime, 300.0F);
      } finally {
         fxTintSuppressed = false;
      }

      return var6;
   }

   public static boolean drawFlowFree(GuiGraphics graphics, String text, float x, float baselineY, float size, int color) {
      fxFlowSuppressed = true;

      boolean var6;
      try {
         var6 = drawInternal(graphics, text, x, baselineY, size, color, 0.0F, 0.0F, 0.0F, fxTime, 300.0F);
      } finally {
         fxFlowSuppressed = false;
      }

      return var6;
   }

   public static boolean drawPlain(GuiGraphics graphics, String text, float x, float baselineY, float size, int color) {
      fxSuppressed = true;

      boolean var6;
      try {
         var6 = drawInternal(graphics, text, x, baselineY, size, color, 0.0F, 0.0F, 0.0F, fxTime, 300.0F);
      } finally {
         fxSuppressed = false;
      }

      return var6;
   }

   public static void setHeat(float heat, float alpha) {
      fxHeat = heat;
      fxHeatAlpha = alpha;
   }

   public static void setOffline(float offline) {
      fxOffline = offline;
   }

   public static void setWarp(float warp) {
      fxWarp = warp;
   }

   public static void setFlowPhase(float phase) {
      fxFlowPhase = phase;
   }

   public static void setFrameFx(float flow, float glitch, float redness, float slideX, float slideY, float time) {
      fxFlow = flow;
      fxGlitch = glitch;
      fxRedness = redness;
      fxSlideX = slideX;
      fxSlideY = slideY;
      fxTime = time;
   }

   private static void diagFx(float flowTime) {
      long now = System.currentTimeMillis();
      if (now - lastFxDiagMs >= 1000L) {
         lastFxDiagMs = now;
         boolean superUniform = shader != null && shader.getUniform("SuperFlow") != null;
         boolean redUniform = shader != null && shader.getUniform("Redness") != null;
         LOG.info(
            "[msdf] t={} super={} red={} uniforms(super={}, red={})",
            new Object[]{Math.round(flowTime * 100.0F) / 100.0F, fxFlow, fxRedness, superUniform, redUniform}
         );
      }
   }

   public static void setWipe(float wipe, float flash, float x0, float x1) {
      fxWipe = wipe;
      fxWipeFlash = flash;
      fxWipeX0 = x0;
      fxWipeX1 = x1;
   }

   public static void resetWipe() {
      fxWipe = 1.0F;
      fxWipeFlash = 0.0F;
   }

   public static List<float[]> stageGlyphs() {
      return STAGE_GLYPHS;
   }

   public static ResourceLocation stageAtlasId() {
      return STAGE_ATLAS == null ? atlasPng("ascii", 64) : STAGE_ATLAS;
   }

   public static int stageAtlasWidth() {
      return STAGE_ATLAS_W > 0 ? STAGE_ATLAS_W : 1024;
   }

   public static int stageAtlasHeight() {
      return STAGE_ATLAS_H > 0 ? STAGE_ATLAS_H : 1024;
   }

   public static boolean drawStage(GuiGraphics graphics, String text, float x, float baselineY, float size, int color, float level, float pulse, boolean soft) {
      stageFxEnabled = true;
      stageFxLevel = level;
      stageFxPulse = pulse;
      stageFxSoft = soft ? 1.0F : 0.0F;
      stageFxPad = soft ? 1.0F : 2.5F;
      STAGE_GLYPHS.clear();
      float flowTime = (float)(System.currentTimeMillis() % 1000000L) / 1000.0F;
      boolean drawn = drawInternal(graphics, text, x, baselineY, size, color, 0.0F, 0.0F, 0.0F, flowTime, 300.0F);
      stageFxEnabled = false;
      stageFxPad = 0.0F;
      return drawn;
   }

   public static boolean drawFlow(
      GuiGraphics graphics,
      String text,
      float x,
      float baselineY,
      float size,
      int color,
      float flowAmount,
      float marqueeAmount,
      float rimAmount,
      float flowTime,
      float flowScale
   ) {
      return drawInternal(graphics, text, x, baselineY, size, color, flowAmount, marqueeAmount, rimAmount, flowTime, flowScale);
   }

   private static boolean drawInternal(
      GuiGraphics graphics,
      String text,
      float x,
      float baselineY,
      float size,
      int color,
      float flowAmount,
      float marqueeAmount,
      float rimAmount,
      float flowTime,
      float flowScale
   ) {
      if (shader != null && !broken && text != null && !text.isEmpty()) {
         float grid = guiScale();
         float renderEm = size * grid;
         ShaderInstance instance = shader;
         float baseAlpha = (color >>> 24 & 0xFF) / 255.0F;
         setUniform(instance, "BaseColor", (color >>> 16 & 0xFF) / 255.0F, (color >>> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, baseAlpha);
         setUniform(instance, "FlowTime", flowTime);
         setUniform(instance, "FlowAmount", Math.max(0.0F, Math.min(1.0F, flowAmount)));
         setUniform(instance, "MarqueeAmount", Math.max(0.0F, Math.min(1.0F, marqueeAmount)));
         setUniform(instance, "RimAmount", Math.max(0.0F, Math.min(1.0F, rimAmount)));
         setUniform(instance, "FlowScale", Math.max(1.0F, flowScale));
         setUniform(instance, "EffectMode", 0.0F);
         setUniform(instance, "EffectSeed", 0.0F);
         setUniform(instance, "StageEnabled", stageFxEnabled ? 1.0F : 0.0F);
         setUniform(instance, "StageLevel", stageFxLevel);
         setUniform(instance, "StagePulse", stageFxPulse);
         setUniform(instance, "StageSoft", stageFxSoft);
         setUniform(instance, "OutlineWidth", 0.0F);
         setUniform(instance, "PixelScale", grid);
         boolean plain = fxSuppressed;
         boolean noFlow = plain || fxTintSuppressed;
         setUniform(instance, "SuperFlow", !noFlow && !fxFlowSuppressed ? fxFlow : 0.0F);
         setUniform(instance, "FlowPhase", fxFlowPhase);
         setUniform(instance, "Warp", fxWarp);
         setUniform(instance, "Heat", fxHeat);
         setUniform(instance, "HeatAlpha", fxHeatAlpha);
         setUniform(instance, "Offline", fxOffline);
         setUniform(instance, "OverGlitch", noFlow ? 0.0F : fxGlitch);
         setUniform(instance, "Redness", plain ? 0.0F : fxRedness);
         float poseScale = UiScale.poseScale(graphics);
         setUniform(instance, "Slide", plain ? 0.0F : fxSlideX * poseScale, plain ? 0.0F : fxSlideY * poseScale);
         setUniform(instance, "Wipe", fxSuppressed ? 1.0F : fxWipe);
         setUniform(instance, "WipeFlash", fxSuppressed ? 0.0F : fxWipeFlash);
         setUniform(instance, "WipeRange", fxWipeX0, fxWipeX1);
         diagFx(flowTime);
         RenderSystem.setShader(() -> instance);
         Matrix4f matrix = graphics.pose().last().pose();
         return drawPenRuns(graphics, matrix, text, x, baselineY, renderEm, grid);
      } else {
         return false;
      }
   }

   private static boolean drawPenRuns(GuiGraphics graphics, Matrix4f matrix, String text, float x, float baselineY, float renderEm, float grid) {
      boolean any = false;
      float pen = Math.round(x * grid);
      float baselinePhysical = Math.round(baselineY * grid);
      int index = 0;

      while (index < text.length()) {
         int start = index;
         MsdfFont.Atlas runAtlas = atlasFor(text.charAt(index), renderEm);
         if (runAtlas == null) {
            index++;
         } else {
            while (index < text.length()) {
               MsdfFont.Atlas current = atlasFor(text.charAt(index), renderEm);
               if (current == null || !current.equals(runAtlas)) {
                  break;
               }

               index++;
            }

            String run = text.substring(start, index);
            any |= drawRun(graphics, matrix, run, runAtlas, pen, baselinePhysical, renderEm, grid);
            float advance = 0.0F;

            for (int i = 0; i < run.length(); i++) {
               MsdfFont.Glyph glyph = runAtlas.glyphs().get(Integer.valueOf(run.charAt(i)));
               if (glyph != null) {
                  advance += glyph.advance() * renderEm + trackedEm * renderEm;
               }
            }

            pen += advance;
         }
      }

      return any;
   }

   public static boolean drawDemo(GuiGraphics graphics, String text, float x, float baselineY, float size, int color, float time) {
      if (shader != null && !broken && text != null && !text.isEmpty()) {
         float grid = guiScale();
         float renderEm = size * grid;
         Matrix4f matrix = graphics.pose().last().pose();
         float pen = Math.round(x * grid);
         float baselinePhysical = Math.round(baselineY * grid);
         boolean any = false;

         for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            MsdfFont.Atlas atlas = atlasFor(ch, renderEm);
            if (atlas != null) {
               MsdfFont.Glyph glyph = atlas.glyphs().get(Integer.valueOf(ch));
               if (glyph != null) {
                  ShaderInstance instance = shader;
                  setUniform(
                     instance,
                     "BaseColor",
                     (color >>> 16 & 0xFF) / 255.0F,
                     (color >>> 8 & 0xFF) / 255.0F,
                     (color & 0xFF) / 255.0F,
                     (color >>> 24 & 0xFF) / 255.0F
                  );
                  setUniform(instance, "FlowTime", time);
                  setUniform(instance, "FlowAmount", 1.0F);
                  setUniform(instance, "MarqueeAmount", 0.0F);
                  setUniform(instance, "RimAmount", 0.0F);
                  setUniform(instance, "FlowScale", 300.0F);
                  setUniform(instance, "EffectMode", i + 1);
                  setUniform(instance, "EffectSeed", i);
                  RenderSystem.setShader(() -> instance);
                  any |= drawRun(graphics, matrix, String.valueOf(ch), atlas, pen, baselinePhysical, renderEm, grid);
                  pen += glyph.advance() * renderEm;
               }
            }
         }

         return any;
      } else {
         return false;
      }
   }

   private static boolean drawRun(
      GuiGraphics graphics, Matrix4f matrix, String run, MsdfFont.Atlas atlas, float pen, float baselinePhysical, float renderEm, float grid
   ) {
      AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(atlasPng(atlas.family(), atlas.emSize()));
      texture.setFilter(true, true);
      RenderSystem.setShaderTexture(0, atlasPng(atlas.family(), atlas.emSize()));
      HudPass.begin();
      BufferBuilder buffer = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
      boolean any = false;

      for (int i = 0; i < run.length(); i++) {
         MsdfFont.Glyph glyph = atlas.glyphs().get(Integer.valueOf(run.charAt(i)));
         if (glyph != null) {
            if (!(glyph.planeRight() <= glyph.planeLeft()) && !(glyph.planeTop() <= glyph.planeBottom())) {
               any = true;
               float wantPad = Math.max(stageFxPad, 0.0F);
               float atlasPad = wantPad > 0.0F ? Math.min(3.0F, wantPad * grid * atlas.emSize() / Math.max(1.0F, renderEm)) : 0.0F;
               float pad = atlasPad * renderEm / (grid * atlas.emSize());
               if (stageFxEnabled) {
                  STAGE_GLYPHS.add(
                     new float[]{
                        (pen + glyph.planeLeft() * renderEm) / grid,
                        (baselinePhysical - glyph.planeTop() * renderEm) / grid,
                        (pen + glyph.planeRight() * renderEm) / grid,
                        (baselinePhysical - glyph.planeBottom() * renderEm) / grid,
                        glyph.atlasLeft() / atlas.width(),
                        1.0F - glyph.atlasTop() / atlas.height(),
                        glyph.atlasRight() / atlas.width(),
                        1.0F - glyph.atlasBottom() / atlas.height()
                     }
                  );
                  STAGE_ATLAS = atlasPng(atlas.family(), atlas.emSize());
                  STAGE_ATLAS_W = atlas.width();
                  STAGE_ATLAS_H = atlas.height();
               }

               float left = (pen + glyph.planeLeft() * renderEm) / grid - pad;
               float right = (pen + glyph.planeRight() * renderEm) / grid + pad;
               float top = (baselinePhysical - glyph.planeTop() * renderEm) / grid - pad;
               float bottom = (baselinePhysical - glyph.planeBottom() * renderEm) / grid + pad;
               float u0 = (glyph.atlasLeft() - atlasPad) / atlas.width();
               float u1 = (glyph.atlasRight() + atlasPad) / atlas.width();
               float v0 = 1.0F - (glyph.atlasTop() + atlasPad) / atlas.height();
               float v1 = 1.0F - (glyph.atlasBottom() - atlasPad) / atlas.height();
               buffer.addVertex(matrix, left, bottom, 0.0F).setUv(u0, v1);
               buffer.addVertex(matrix, right, bottom, 0.0F).setUv(u1, v1);
               buffer.addVertex(matrix, right, top, 0.0F).setUv(u1, v0);
               buffer.addVertex(matrix, left, top, 0.0F).setUv(u0, v0);
               pen += glyph.advance() * renderEm + trackedEm * renderEm;
            } else {
               pen += glyph.advance() * renderEm + trackedEm * renderEm;
            }
         }
      }

      MeshData mesh = buffer.build();
      if (mesh != null) {
         BufferUploader.drawWithShader(mesh);
      }
      return any;
   }

   private static void setUniform(ShaderInstance instance, String name, float... values) {
      Uniform uniform = instance.getUniform(name);
      if (uniform != null) {
         switch (values.length) {
            case 1:
               uniform.set(values[0]);
               break;
            case 2:
               uniform.set(values[0], values[1]);
               break;
            case 3:
               uniform.set(values[0], values[1], values[2]);
               break;
            case 4:
               uniform.set(values[0], values[1], values[2], values[3]);
         }
      }
   }

   private record Atlas(String family, int emSize, int width, int height, Map<Integer, MsdfFont.Glyph> glyphs) {
   }

   private record Glyph(
      float advance, float planeLeft, float planeBottom, float planeRight, float planeTop, float atlasLeft, float atlasBottom, float atlasRight, float atlasTop
   ) {
   }
}
