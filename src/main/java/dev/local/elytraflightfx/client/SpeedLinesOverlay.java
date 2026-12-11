package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.local.elytraflightfx.FxConfig;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;

public class SpeedLinesOverlay {
   private static final int COUNT = 110;
   private static final float LEN_PCT = 18.0F;
   private static final float WIDTH = 1.6F;
   private static final float SPEED = 3.4F;
   private static final float HOLE_PCT = 46.0F;
   private static final float JITTER = 0.6F;
   private static final float GLOW = 0.6F;
   private static final float BRIGHT = 1.0F;
   private static final int HERO_EVERY = 7;
   private static final float CENTER_Y_PCT = 42.0F;
   private static final int RGB = 16773858;
   private static final float FADE_IN_SECONDS = 0.6F;
   private static final float FADE_OUT_SECONDS = 0.55F;
   private static final int MAX_LINES = 400;
   private static final float[] ANGLES = new float[400];
   private static final float[] OFFSETS = new float[400];
   private static final float[] LENGTHS = new float[400];
   private static final float[] WIDTHS = new float[400];
   private static double realTime;
   private static long lastFrameNanos;
   private static float gain;

   @SubscribeEvent
   public void onRenderOverlay(Post event) {
      if (event.getName().equals(VanillaGuiLayers.HOTBAR)) {
         long now = System.nanoTime();
         float dt = lastFrameNanos == 0L ? 0.0F : (float)((now - lastFrameNanos) / 1.0E9);
         lastFrameNanos = now;
         dt = Math.min(Math.max(dt, 0.0F), 0.1F);
         realTime += dt;
         boolean live = DabrBoost.getStage() == 3 && Stage3Sequence.isBurning() && !CountdownOverlay.impactActive();
         if (live) {
            gain = Math.min(1.0F, gain + dt / 0.6F);
         } else {
            gain = Math.max(0.0F, gain - dt / 0.55F);
         }

         if (!(gain <= 0.02F)) {
            if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SPEED_LINES.get()) {
               Minecraft mc = Minecraft.getInstance();
               if (mc.player != null && mc.level != null && !mc.options.hideGui) {
                  double speed = mc.player.getDeltaMovement().length();
                  float intensity = Mth.clamp((float)((speed - 16.0) / 20.0), 0.0F, 1.0F);
                  float level = gain * (0.2F + 0.8F * intensity) * 1.0F;
                  if (!(level <= 0.015F)) {
                     GuiGraphics graphics = event.getGuiGraphics();
                     int width = event.getGuiGraphics().guiWidth();
                     int height = event.getGuiGraphics().guiHeight();
                     float cx = width / 2.0F;
                     float cy = height * 0.42F;
                     float maxR = (float)Math.hypot(width, height) * 0.6F;
                     float holeR = Math.min(width, height) * 0.5F * 0.46F;
                     float band = Math.max(1.0F, maxR - holeR);
                     float lenBase = height * 0.18F;
                     float speedFactor = 1.0F + intensity * 3.6F;
                     double time = realTime * 3.4F;
                     PoseStack pose = graphics.pose();

                     for (int i = 0; i < 110; i++) {
                        float raw = (float)((time * 0.45 * speedFactor + OFFSETS[i]) % 1.0);
                        if (raw < 0.0F) {
                           raw++;
                        }

                        float p = raw * raw * 0.55F + raw * 0.45F;
                        boolean hero = i % 7 == 0;
                        float r0 = holeR + band * p * 1.02F;
                        float len = lenBase * (0.39999998F + 1.2F * LENGTHS[i]) * (0.3F + 0.85F * p) * (hero ? 1.5F : 1.0F);
                        float alpha = level * (0.15F + 0.85F * p) * (1.0F - (float)Math.pow(p, 2.4)) * (hero ? 1.25F : 1.0F) * 0.95F;
                        if (!(alpha <= 0.012F)) {
                           float w = 1.6F * (0.55F + 0.95F * p) * WIDTHS[i] * (hero ? 2.1F : 1.0F);
                           float head = r0 + len;
                           pose.pushPose();
                           pose.translate(cx, cy, 0.0F);
                           pose.mulPose(Axis.ZP.rotation(ANGLES[i]));
                           fillLine(graphics, r0, head, w * 6.0F, (int)(alpha * 0.16F * 0.6F * 255.0F));
                           fillLine(graphics, r0, head, w * 2.6F, (int)(alpha * 0.34F * 0.6F * 255.0F));
                           fillGradientLine(graphics, r0, head, w, alpha);
                           fillLine(graphics, r0 - len * 0.42F, r0 + len * 0.25F, Math.max(0.5F, w * 0.7F), (int)(alpha * 0.2F * 255.0F));
                           pose.popPose();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void fillLine(GuiGraphics graphics, float from, float to, float thick, int alpha) {
      if (alpha > 2 && !(to <= from)) {
         float half = Math.max(0.5F, thick * 0.5F);
         int a = Math.min(255, Math.max(0, alpha));
         graphics.fill((int)from, (int)(-half), (int)to, (int)half, a << 24 | 16773858);
      }
   }

   private static void fillGradientLine(GuiGraphics graphics, float from, float to, float thick, float alpha) {
      int segments = 5;
      float span = to - from;
      if (!(span <= 0.0F)) {
         float half = Math.max(0.5F, thick * 0.5F);

         for (int s = 0; s < 5; s++) {
            float f0 = s / 5.0F;
            float f1 = (s + 1) / 5.0F;
            float mid = (f0 + f1) * 0.5F;
            float shape = gradientAt(mid);
            int a = Math.min(255, Math.max(0, (int)(alpha * shape * 255.0F)));
            if (a > 2) {
               graphics.fill((int)(from + span * f0), (int)(-half), (int)(from + span * f1), (int)half, a << 24 | 16773858);
            }
         }
      }
   }

   private static float gradientAt(float f) {
      if (f <= 0.0F) {
         return 0.0F;
      } else if (f < 0.45F) {
         return 0.45F * (f / 0.45F);
      } else {
         return f < 0.92F ? 0.45F + 0.59999996F * ((f - 0.45F) / 0.47F) : 1.05F * (1.0F - (f - 0.92F) / 0.08F);
      }
   }

   static {
      Random random = new Random(20261124L);

      for (int i = 0; i < 400; i++) {
         ANGLES[i] = (float)(random.nextDouble() * Math.PI * 2.0);
         OFFSETS[i] = random.nextFloat();
         LENGTHS[i] = 0.55F + random.nextFloat() * 0.9F;
         WIDTHS[i] = 0.6F + random.nextFloat() * 0.8F;
      }
   }
}
