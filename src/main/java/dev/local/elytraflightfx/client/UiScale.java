package dev.local.elytraflightfx.client;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

final class UiScale {
   static final int HUD_STAGE_W = 854;
   static final int HUD_STAGE_H = 480;
   private static final float STAGE_W = 960.0F;
   private static final float STAGE_H = 540.0F;

   private UiScale() {
   }

   static float panel(int guiWidth, int guiHeight) {
      float fit = Math.min(guiWidth / 960.0F, guiHeight / 540.0F);
      return Math.max(0.35F, Math.min(1.6F, fit));
   }

   static float hud(int guiWidth, int guiHeight) {
      float fit = Math.min(guiWidth / 854.0F, guiHeight / 480.0F);
      return Math.max(0.25F, Math.min(8.0F, fit));
   }

   static void pushHud(GuiGraphics graphics, int guiWidth, int guiHeight) {
      float scale = hud(guiWidth, guiHeight);
      float originX = (guiWidth - 854.0F * scale) * 0.5F;
      float originY = guiHeight - 480.0F * scale;
      graphics.pose().pushPose();
      graphics.pose().translate(originX, originY, 0.0F);
      graphics.pose().scale(scale, scale, 1.0F);
      graphics.pose().translate(HudPositionScreen.currentX(), HudPositionScreen.currentY(), 0.0);
   }

   static void pushFlightMarker(GuiGraphics graphics) {
      // The flight-path marker is aligned with the world, independent of panel placement.
      graphics.pose().pushPose();
      graphics.pose().translate(-HudPositionScreen.currentX(), -HudPositionScreen.currentY(), 0.0);
   }

   static void popHud(GuiGraphics graphics) {
      graphics.pose().popPose();
   }

   static float poseScale(GuiGraphics graphics) {
      Matrix4f m = graphics.pose().last().pose();
      float sx = (float)Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01());
      float sy = (float)Math.sqrt(m.m10() * m.m10() + m.m11() * m.m11());
      return Math.max(1.0E-4F, (sx + sy) * 0.5F);
   }

   static float poseX(GuiGraphics graphics, float x, float y) {
      Matrix4f m = graphics.pose().last().pose();
      return m.m00() * x + m.m10() * y + m.m30();
   }

   static float poseY(GuiGraphics graphics, float x, float y) {
      Matrix4f m = graphics.pose().last().pose();
      return m.m01() * x + m.m11() * y + m.m31();
   }
}
