package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import dev.local.elytraflightfx.FxConfig;
import java.io.IOException;
import dev.local.elytraflightfx.client.compat.IrisCompat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class WingVaporShader {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("projectmach", "mach_wing_vapor");
   private static ShaderInstance shader;
   private static boolean broken;

   private WingVaporShader() {}

   static void onRegisterShaders(RegisterShadersEvent event) {
      shader = null;
      broken = false;
      try {
         event.registerShader(new ShaderInstance(event.getResourceProvider(), ID, DefaultVertexFormat.POSITION_TEX_COLOR), loaded -> {
            shader = loaded;
            LOG.info("mach_wing_vapor shader loaded");
         });
      } catch (IOException | RuntimeException | LinkageError error) {
         disable(error);
      }
   }

   static boolean available() {
      return shader != null && !broken;
   }

   static void disable(Throwable error) {
      if (!broken) {
         broken = true;
         LOG.warn("mach_wing_vapor disabled until shader reload", error);
      }
   }

   static void draw(MeshData mesh, Vec3 sky) {
      boolean pack = IrisCompat.shaderPackInUse();
      try (PackState state = pack ? new PackState(true, PackState.limit()) : null) {
         submit(mesh, sky, pack ? FxConfig.WING_VAPOR_SHADER_PACK_BRIGHTNESS.get().floatValue() : 1.0F);
      }
   }

   private static void submit(MeshData mesh, Vec3 sky, float brightness) {
      ShaderInstance previous = RenderSystem.getShader();
      boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
      boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
      boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
      boolean write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
      int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
      int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
      int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
      int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
      int equation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
      int equationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
      boolean submitted = false;
      try {
         RenderSystem.enableBlend();
         RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
         RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
         RenderSystem.enableDepthTest();
         RenderSystem.depthMask(false);
         RenderSystem.disableCull();
         RenderSystem.setShader(() -> shader);
         shader.safeGetUniform("SkyTint").set(0.64F + 0.27F * (float)sky.x, 0.70F + 0.25F * (float)sky.y,
            0.78F + 0.21F * (float)sky.z);
         shader.safeGetUniform("Params").set(FxConfig.WING_VAPOR_NOISE.get().floatValue(),
            FxConfig.WING_VAPOR_SOFTNESS.get().floatValue(), FxConfig.WING_VAPOR_STREAK_FREQUENCY.get().floatValue(),
            FxConfig.WING_VAPOR_BRIGHTNESS.get().floatValue() * brightness);
         submitted = true;
         BufferUploader.drawWithShader(mesh);
      } finally {
         RenderSystem.setShader(() -> previous);
         RenderSystem.depthMask(write);
         if (!depth) RenderSystem.disableDepthTest();
         if (cull) RenderSystem.enableCull();
         RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
         GL20.glBlendEquationSeparate(equation, equationAlpha);
         if (!blend) RenderSystem.disableBlend();
         if (!submitted) mesh.close();
      }
   }
}
