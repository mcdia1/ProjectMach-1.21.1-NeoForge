package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.bus.api.SubscribeEvent;

public class RingOverlay {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/shockwave_ring.png");
   private static final int TEX_SIZE = 512;
   private static final float DURATION_SECONDS = 0.55F;
   private static volatile long startTick = -1L;
   private static volatile int startStage = 0;

   public static void trigger(int stage) {
      Minecraft mc = Minecraft.getInstance();
      startTick = mc.level == null ? -1L : mc.level.getGameTime();
      startStage = stage;
   }

   @SubscribeEvent
   public void onRenderGui(Post event) {
      if (startTick >= 0L && cfgBool(FxConfig.ENABLE_BOOM_RING, true)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && !mc.options.hideGui) {
            long now = mc.level.getGameTime();
            float ageSeconds = (float)(now - startTick) + event.getPartialTick().getGameTimeDeltaPartialTick(false);
            float progress = ageSeconds / 11.0F;
            if (!(progress >= 1.0F) && !(progress < 0.0F)) {
               int screenWidth = event.getGuiGraphics().guiWidth();
               int screenHeight = event.getGuiGraphics().guiHeight();
               float maxSize = Math.max(screenWidth, screenHeight) * 1.9F;
               float size = maxSize * (0.3F + 0.7F * (float)Math.sqrt(progress));
               float alpha = (1.0F - progress) * (1.0F - progress) * 0.85F;
               int tint = startStage >= 2 ? 16742964 : 9427199;
               float red = (tint >> 16 & 0xFF) / 255.0F;
               float green = (tint >> 8 & 0xFF) / 255.0F;
               float blue = (tint & 0xFF) / 255.0F;
               GuiGraphics graphics = event.getGuiGraphics();
               RenderSystem.enableBlend();
               RenderSystem.defaultBlendFunc();
               RenderSystem.setShaderColor(red, green, blue, alpha);
               graphics.pose().pushPose();
               graphics.pose().translate(screenWidth / 2.0F, screenHeight / 2.0F, 0.0F);
               graphics.pose().scale(size / 512.0F, size / 512.0F, 1.0F);
               graphics.blit(TEXTURE, -256, -256, 0.0F, 0.0F, 512, 512, 512, 512);
               graphics.pose().popPose();
               RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
               RenderSystem.disableBlend();
            } else {
               startTick = -1L;
            }
         }
      }
   }

   private static boolean cfgBool(BooleanValue value, boolean fallback) {
      return FxConfig.SPEC.isLoaded() ? (Boolean)value.get() : fallback;
   }
}
