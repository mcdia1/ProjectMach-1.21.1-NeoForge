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

public final class HudFpm {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final ResourceLocation SHADER_ID = ResourceLocation.fromNamespaceAndPath("projectmach", "mach_hud_fpm");
   private static final float GAP_SIN = 0.342F;
   private static ShaderInstance shader;
   private static boolean broken;

   private HudFpm() {
   }

   public static void onRegisterShaders(RegisterShadersEvent event) {
      try {
         event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER_ID, DefaultVertexFormat.POSITION_TEX), loaded -> {
            shader = loaded;
            LOG.info("mach_hud_fpm shader loaded");
         });
      } catch (RuntimeException | IOException var2) {
         broken = true;
         LOG.error("mach_hud_fpm shader failed to load", var2);
      }
   }

   public static boolean available() {
      return shader != null && !broken;
   }

   public static void draw(
      GuiGraphics graphics,
      float centerX,
      float centerY,
      float radius,
      float thickness,
      float wingLength,
      float dotRadius,
      int color,
      int dotColor,
      float warp,
      float heat,
      float heatAlpha
   ) {
      if (shader != null && !broken && !(radius < 0.5F)) {
         float margin = Math.max(6.0F, radius * 0.6F + wingLength + thickness * 4.0F);
         float x0 = centerX - radius - wingLength - margin;
         float y0 = centerY - radius - margin;
         float x1 = centerX + radius + wingLength + margin;
         float y1 = centerY + radius + margin;
         ShaderInstance instance = shader;
         float poseScale = UiScale.poseScale(graphics);
         setUniform(instance, "Center", UiScale.poseX(graphics, centerX, centerY), UiScale.poseY(graphics, centerX, centerY));
         setUniform(
            instance, "BaseColor", (color >>> 16 & 0xFF) / 255.0F, (color >>> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24 & 0xFF) / 255.0F
         );
         setUniform(
            instance,
            "DotColor",
            (dotColor >>> 16 & 0xFF) / 255.0F,
            (dotColor >>> 8 & 0xFF) / 255.0F,
            (dotColor & 0xFF) / 255.0F,
            (dotColor >>> 24 & 0xFF) / 255.0F
         );
         setUniform(instance, "Radius", radius * poseScale);
         setUniform(instance, "Thickness", Math.max(0.5F, thickness) * poseScale);
         setUniform(instance, "GapCos", 0.342F);
         setUniform(instance, "WingLength", Math.max(1.0F, wingLength) * poseScale);
         setUniform(instance, "DotRadius", Math.max(0.8F, dotRadius) * poseScale);
         setUniform(instance, "Warp", Math.max(0.0F, Math.min(1.0F, warp)));
         setUniform(instance, "Heat", Math.max(0.0F, Math.min(1.0F, heat)));
         setUniform(instance, "HeatAlpha", Math.max(0.0F, Math.min(1.0F, heatAlpha)));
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
