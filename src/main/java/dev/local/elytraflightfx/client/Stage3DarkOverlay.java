package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.FxTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;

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
               GuiGraphics graphics = event.getGuiGraphics();
               int width = event.getGuiGraphics().guiWidth();
               int height = event.getGuiGraphics().guiHeight();
               float strength = fade * 0.92F;
               PoseStack pose = graphics.pose();
               pose.pushPose();
               graphics.setColor(tintR(), tintG(), tintB(), strength);
               graphics.blit(TEXTURE, 0, 0, width, height, 0.0F, 0.0F, 512, 512, 512, 512);
               graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
               pose.popPose();
            }
         }
      }
   }
}
