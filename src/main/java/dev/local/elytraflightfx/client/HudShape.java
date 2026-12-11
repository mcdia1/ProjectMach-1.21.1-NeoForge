package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.io.IOException;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HudShape {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final ResourceLocation SHADER_ID = ResourceLocation.fromNamespaceAndPath("projectmach", "mach_hud_shape");
   private static ShaderInstance shader;
   private static boolean broken;

   private HudShape() {
   }

   public static void onRegisterShaders(RegisterShadersEvent event) {
      try {
         event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER_ID, DefaultVertexFormat.POSITION_TEX), loaded -> {
            shader = loaded;
            LOG.info("mach_hud_shape shader loaded");
         });
      } catch (RuntimeException | IOException var2) {
         broken = true;
         LOG.error("mach_hud_shape shader failed to load", var2);
      }
   }

   public static boolean available() {
      return shader != null && !broken;
   }

   public static void roundedBox(
      GuiGraphics graphics,
      float left,
      float top,
      float width,
      float height,
      float radius,
      int fillColor,
      int strokeColor,
      float strokeThickness,
      int glowColor,
      float glowWidth,
      float progress,
      float sweepAmount,
      float sweepSpeed,
      float sweepWidth,
      float time
   ) {
      if (shader != null && !broken && !(width <= 0.0F) && !(height <= 0.0F)) {
         float centerX = left + width * 0.5F;
         float centerY = top + height * 0.5F;
         float halfW = width * 0.5F;
         float halfH = height * 0.5F;
         float margin = Math.max(4.0F, strokeThickness * 2.0F + glowWidth);
         float x0 = left - margin;
         float y0 = top - margin;
         float x1 = left + width + margin;
         float y1 = top + height + margin;
         ShaderInstance instance = shader;
         float poseScale = UiScale.poseScale(graphics);
         setUniform(instance, "Center", UiScale.poseX(graphics, centerX, centerY), UiScale.poseY(graphics, centerX, centerY));
         setUniform(instance, "HalfSize", halfW * poseScale, halfH * poseScale);
         setUniform(instance, "FillColor", argb(fillColor));
         setUniform(instance, "StrokeColor", argb(strokeColor));
         setUniform(instance, "GlowColor", argb(glowColor));
         setUniform(instance, "Radius", Math.min(radius, Math.min(halfW, halfH)) * poseScale);
         setUniform(instance, "StrokeThickness", Math.max(0.0F, strokeThickness) * poseScale);
         setUniform(instance, "GlowWidth", Math.max(0.0F, glowWidth) * poseScale);
         setUniform(instance, "Progress", Math.max(0.0F, Math.min(1.0F, progress)));
         setUniform(instance, "ProgressSoftness", 1.0F);
         setUniform(instance, "SweepAmount", Math.max(0.0F, Math.min(1.0F, sweepAmount)));
         setUniform(instance, "SweepSpeed", sweepSpeed);
         setUniform(instance, "SweepWidth", Math.max(0.02F, Math.min(0.5F, sweepWidth)));
         setUniform(instance, "Time", time);
         setUniform(instance, "DebugMode", 0.0F);
         setUniform(instance, "Offline", HudFx.offline());
         RenderSystem.setShader(() -> instance);
         HudPass.begin();
         Matrix4f matrix = graphics.pose().last().pose();
         BufferBuilder buffer = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
         buffer.addVertex(matrix, x0, y1, 0.0F).setUv(0.0F, 1.0F);
         buffer.addVertex(matrix, x1, y1, 0.0F).setUv(1.0F, 1.0F);
         buffer.addVertex(matrix, x1, y0, 0.0F).setUv(1.0F, 0.0F);
         buffer.addVertex(matrix, x0, y0, 0.0F).setUv(0.0F, 0.0F);
         MeshData mesh = buffer.build();
         if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
         }
      }
   }

   public static void panel(
      GuiGraphics graphics,
      float left,
      float top,
      float width,
      float height,
      float radius,
      int fillColor,
      int strokeColor,
      float strokeThickness,
      int glowColor,
      float glowWidth,
      float sweepAmount,
      float sweepSpeed,
      float sweepWidth,
      float time
   ) {
      roundedBox(
         graphics,
         left,
         top,
         width,
         height,
         radius,
         fillColor,
         strokeColor,
         strokeThickness,
         glowColor,
         glowWidth,
         1.0F,
         sweepAmount,
         sweepSpeed,
         sweepWidth,
         time
      );
   }

   public static void bar(
      GuiGraphics graphics,
      float left,
      float top,
      float width,
      float height,
      float radius,
      int trackColor,
      int fillColor,
      int strokeColor,
      float strokeThickness,
      float progress,
      float time
   ) {
      roundedBox(graphics, left, top, width, height, radius, trackColor, 0, 0.0F, 0, 0.0F, 1.0F, 0.0F, 0.0F, 0.02F, time);
      roundedBox(graphics, left, top, width, height, radius, fillColor, strokeColor, strokeThickness, 0, 0.0F, progress, 0.0F, 0.0F, 0.02F, time);
   }

   private static float[] argb(int color) {
      return new float[]{(color >>> 16 & 0xFF) / 255.0F, (color >>> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24 & 0xFF) / 255.0F};
   }

   private static void setUniform(ShaderInstance instance, String name, float value) {
      Uniform uniform = instance.getUniform(name);
      if (uniform != null) {
         uniform.set(value);
      }
   }

   private static void setUniform(ShaderInstance instance, String name, float a, float b) {
      Uniform uniform = instance.getUniform(name);
      if (uniform != null) {
         uniform.set(a, b);
      }
   }

   private static void setUniform(ShaderInstance instance, String name, float[] values) {
      Uniform uniform = instance.getUniform(name);
      if (uniform != null) {
         uniform.set(values[0], values[1], values[2], values[3]);
      }
   }
}
