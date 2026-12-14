package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

public class Stage3DarkOverlay {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/gui/vignette_warm.png");
   private static final int TEXTURE_SIZE = 512;
   private static float fade;

   private static float tintR() {
      return FxTheme.drop(FxTheme.r(), 0.35F);
   }

   private static float tintG() {
      return FxTheme.drop(FxTheme.g(), 0.35F);
   }

   private static float tintB() {
      return FxTheme.drop(FxTheme.b(), 0.35F);
   }

   @SubscribeEvent
   public void onRenderOverlay(Pre event) {
      if (event.getName().equals(VanillaGuiLayers.HOTBAR)) {
         if (!CountdownOverlay.impactActive()) {
            Minecraft mc = Minecraft.getInstance();
            float target = 0.0F;
            if (Stage3Sequence.isBurning() && mc.screen == null && !mc.isPaused()) {
               target = Math.max(0.35F, RawMeteorRenderer.getStage3Ramp());
            }

            fade = fade + (target - fade) * 0.05F;
            if (!(fade <= 0.01F)) {
               drawVignette(event.getGuiGraphics(), fade * 0.92F);
            }
         }
      }
   }

   private static void drawVignette(GuiGraphics graphics, float strength) {
      // The HOTBAR pre-event can follow a layer that disabled blending. The mask is white even at its centre.
      boolean blendEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
      int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
      int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
      int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
      int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
      float[] color = RenderSystem.getShaderColor().clone();
      int texture = RenderSystem.getShaderTexture(0);
      var shader = RenderSystem.getShader();
      try {
         RenderSystem.setShaderColor(tintR(), tintG(), tintB(), strength);
         RenderSystem.enableBlend();
         RenderSystem.defaultBlendFunc();
         graphics.blit(TEXTURE, 0, 0, graphics.guiWidth(), graphics.guiHeight(),
            0.0F, 0.0F, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
      } finally {
         RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
         RenderSystem.setShaderTexture(0, texture);
         RenderSystem.setShader(() -> shader);
         RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
         if (!blendEnabled) {
            RenderSystem.disableBlend();
         }
      }
   }
}
