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

public final class HudStick {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final ResourceLocation SHADER_ID = ResourceLocation.fromNamespaceAndPath("projectmach", "mach_hud_stick");
   private static ShaderInstance shader;
   private static boolean broken;

   private HudStick() {
   }

   public static void onRegisterShaders(RegisterShadersEvent event) {
      try {
         event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER_ID, DefaultVertexFormat.POSITION_TEX), loaded -> {
            shader = loaded;
            LOG.info("mach_hud_stick shader loaded");
         });
      } catch (RuntimeException | IOException var2) {
         broken = true;
         LOG.error("mach_hud_stick shader failed to load", var2);
      }
   }

   public static boolean available() {
      return shader != null && !broken;
   }

   public static void draw(
      GuiGraphics graphics,
      float centerX,
      float centerY,
      float halfW,
      float halfH,
      int color,
      int ringColor,
      float thickness,
      float phase,
      boolean round,
      float dashCount,
      float progress,
      float stickX,
      float stickY,
      float dotSize,
      float slideX,
      float slideY,
      float superFlow,
      float redness,
      float overGlitch,
      float warp,
      float heat,
      float heatAlpha,
      float time
   ) {
      if (shader != null && !broken && !(progress <= 0.001F) && !(halfW <= 0.0F) && !(halfH <= 0.0F)) {
         ShaderInstance instance = shader;
         float poseScale = UiScale.poseScale(graphics);
         setUniform(instance, "Center", UiScale.poseX(graphics, centerX, centerY), UiScale.poseY(graphics, centerX, centerY));
         setUniform(instance, "HalfSize", halfW * poseScale, halfH * poseScale);
         setUniform(instance, "Color", argb(color));
         setUniform(instance, "RingColor", argb(ringColor));
         setUniform(instance, "Thickness", Math.max(0.6F, thickness) * poseScale);
         setUniform(instance, "Phase", phase);
         setUniform(instance, "Round", round ? 1.0F : 0.0F);
         setUniform(instance, "DashCount", Math.max(1.0F, dashCount));
         setUniform(instance, "Stick", Math.max(-1.0F, Math.min(1.0F, stickX)), Math.max(-1.0F, Math.min(1.0F, stickY)));
         setUniform(instance, "DotSize", Math.max(0.8F, dotSize) * poseScale);
         setUniform(instance, "Progress", Math.max(0.0F, Math.min(1.0F, progress)));
         setUniform(instance, "Slide", slideX * poseScale, slideY * poseScale);
         setUniform(instance, "SuperFlow", Math.max(0.0F, Math.min(1.0F, superFlow)));
         setUniform(instance, "Redness", Math.max(0.0F, Math.min(1.0F, redness)));
         setUniform(instance, "OverGlitch", Math.max(0.0F, Math.min(1.0F, overGlitch)));
         setUniform(instance, "Warp", Math.max(0.0F, Math.min(1.0F, warp)));
         setUniform(instance, "Heat", Math.max(0.0F, Math.min(1.0F, heat)));
         setUniform(instance, "HeatAlpha", Math.max(0.0F, Math.min(1.0F, heatAlpha)));
         setUniform(instance, "Time", time);
         setUniform(instance, "Offline", HudFx.offline());
         RenderSystem.setShader(() -> instance);
         HudPass.begin();
         Matrix4f matrix = graphics.pose().last().pose();
         BufferBuilder buffer = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
         float pad = 4.0F + Math.max(Math.abs(slideX), Math.abs(slideY));
         float x0 = centerX - halfW - pad;
         float y0 = centerY - halfH - pad;
         float x1 = centerX + halfW + pad;
         float y1 = centerY + halfH + pad;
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

   private static float[] argb(int color) {
      return new float[]{(color >>> 16 & 0xFF) / 255.0F, (color >>> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24 & 0xFF) / 255.0F};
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
}
