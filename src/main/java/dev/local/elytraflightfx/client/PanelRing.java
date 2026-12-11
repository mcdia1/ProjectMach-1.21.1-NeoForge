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

public final class PanelRing {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final ResourceLocation SHADER_ID = ResourceLocation.fromNamespaceAndPath("projectmach", "mach_panel_ring");
   private static ShaderInstance shader;
   private static boolean broken;

   private PanelRing() {
   }

   public static void onRegisterShaders(RegisterShadersEvent event) {
      try {
         event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER_ID, DefaultVertexFormat.POSITION_TEX), loaded -> {
            shader = loaded;
            LOG.info("mach_panel_ring shader loaded");
         });
      } catch (RuntimeException | IOException var2) {
         broken = true;
         LOG.error("mach_panel_ring shader failed to load", var2);
      }
   }

   public static boolean available() {
      return shader != null && !broken;
   }

   public static void arc(GuiGraphics graphics, float centerX, float centerY, float radius, float thickness, float fill, int colorA, int colorB, int trackColor) {
      draw(graphics, centerX, centerY, radius, thickness, fill, colorA, colorB, trackColor, 0.0F, 0.7F, 0, 0.0F, 0, 0, 0, 0.0F);
   }

   public static void ticks(GuiGraphics graphics, float centerX, float centerY, float radius, float thickness, int count, float tickWidthDegrees, int color) {
      draw(graphics, centerX, centerY, radius, thickness, 0.0F, 0, 0, 0, count, tickWidthDegrees, color, 0.0F, 0, 0, 0, 0.0F);
   }

   public static void disc(GuiGraphics graphics, float centerX, float centerY, float radius, int colorA, int colorB, int strokeColor, float strokeWidth) {
      draw(graphics, centerX, centerY, radius, 0.0F, 0.0F, 0, 0, 0, 0.0F, 0.0F, 0, radius, colorA, colorB, strokeColor, strokeWidth);
   }

   private static void draw(
      GuiGraphics graphics,
      float centerX,
      float centerY,
      float radius,
      float thickness,
      float fill,
      int colorA,
      int colorB,
      int trackColor,
      float ticks,
      float tickWidth,
      int tickColor,
      float discRadius,
      int discA,
      int discB,
      int discStroke,
      float discStrokeWidth
   ) {
      if (shader != null && !broken && !(radius <= 0.5F)) {
         float extent = Math.max(radius + thickness * 0.5F, discRadius) + 14.0F;
         float x0 = centerX - extent;
         float y0 = centerY - extent;
         float x1 = centerX + extent;
         float y1 = centerY + extent;
         ShaderInstance instance = shader;
         float poseScale = UiScale.poseScale(graphics);
         set(instance, "Center", UiScale.poseX(graphics, centerX, centerY), UiScale.poseY(graphics, centerX, centerY));
         set(instance, "HalfSize", extent * poseScale, extent * poseScale);
         set(instance, "Radius", radius * poseScale);
         set(instance, "Thickness", Math.max(0.0F, thickness) * poseScale);
         set(instance, "Fill", Math.max(0.0F, Math.min(1.0F, fill)));
         set(instance, "ColorA", colorA);
         set(instance, "ColorB", colorB);
         set(instance, "TrackColor", trackColor);
         set(instance, "Ticks", Math.max(0.0F, ticks));
         set(instance, "TickWidth", Math.max(0.15F, tickWidth) * poseScale);
         set(instance, "TickColor", tickColor);
         set(instance, "DiscRadius", Math.max(0.0F, discRadius) * poseScale);
         set(instance, "DiscColorA", discA);
         set(instance, "DiscColorB", discB);
         set(instance, "DiscStroke", discStroke);
         set(instance, "DiscStrokeWidth", Math.max(0.0F, discStrokeWidth) * poseScale);
         set(instance, "Time", (float)(System.currentTimeMillis() % 1000000L) / 1000.0F);
         RenderSystem.setShader(() -> shader);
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

   private static void set(ShaderInstance instance, String name, float value) {
      Uniform uniform = instance.getUniform(name);
      if (uniform != null) {
         uniform.set(value);
      }
   }

   private static void set(ShaderInstance instance, String name, float a, float b) {
      Uniform uniform = instance.getUniform(name);
      if (uniform != null) {
         uniform.set(a, b);
      }
   }

   private static void set(ShaderInstance instance, String name, int color) {
      Uniform uniform = instance.getUniform(name);
      if (uniform != null) {
         uniform.set((color >>> 16 & 0xFF) / 255.0F, (color >>> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24 & 0xFF) / 255.0F);
      }
   }
}
