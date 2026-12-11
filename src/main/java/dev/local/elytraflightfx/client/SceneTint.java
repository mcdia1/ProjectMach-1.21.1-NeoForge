package dev.local.elytraflightfx.client;

import java.nio.ByteBuffer;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class SceneTint {
   private static final int SIZE = 8;
   private static final int UPDATE_EVERY = 4;
   private static final float STRENGTH = 0.55F;
   private static final ByteBuffer PIXELS = BufferUtils.createByteBuffer(256);
   private static int framebuffer = -1;
   private static int texture = -1;
   private static boolean broken;
   private static int frameCounter;
   private static long lastLogNanos;
   private static float red = 1.0F;
   private static float green = 1.0F;
   private static float blue = 1.0F;

   public static float red() {
      return red;
   }

   public static float green() {
      return green;
   }

   public static float blue() {
      return blue;
   }

   public static void update() {
      if (!broken) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getWindow() != null && mc.level != null) {
            if (++frameCounter % 4 == 0) {
               try {
                  ensureTarget();
                  int drawBinding = GL11.glGetInteger(36006);
                  int readBinding = GL11.glGetInteger(36010);
                  int width = mc.getWindow().getWidth();
                  int height = mc.getWindow().getHeight();
                  int halfWidth = Math.max(8, width / 5);
                  int halfHeight = Math.max(8, height / 5);
                  int x0 = Math.max(0, width / 2 - halfWidth);
                  int x1 = Math.min(width, width / 2 + halfWidth);
                  int y0 = Math.max(0, height / 2 - halfHeight);
                  int y1 = Math.min(height, height / 2 + halfHeight);
                  GL30.glBindFramebuffer(36008, drawBinding);
                  GL30.glBindFramebuffer(36009, framebuffer);
                  if (drawBinding == 0) {
                     GL11.glReadBuffer(1029);
                  } else {
                     GL11.glReadBuffer(36064);
                  }

                  GL30.glBlitFramebuffer(x0, y0, x1, y1, 0, 0, 8, 8, 16384, 9729);
                  GL30.glBindFramebuffer(36008, framebuffer);
                  PIXELS.clear();
                  GL11.glReadPixels(0, 0, 8, 8, 6408, 5121, PIXELS);
                  GL30.glBindFramebuffer(36008, readBinding);
                  GL30.glBindFramebuffer(36009, drawBinding);
                  if (GL11.glGetError() != 0) {
                     broken = true;
                     return;
                  }

                  double sumR = 0.0;
                  double sumG = 0.0;
                  double sumB = 0.0;
                  int count = 64;

                  for (int i = 0; i < count; i++) {
                     sumR += (PIXELS.get(i * 4) & 255) / 255.0;
                     sumG += (PIXELS.get(i * 4 + 1) & 255) / 255.0;
                     sumB += (PIXELS.get(i * 4 + 2) & 255) / 255.0;
                  }

                  double averageR = sumR / count;
                  double averageG = sumG / count;
                  double averageB = sumB / count;
                  double luminance = 0.2126 * averageR + 0.7152 * averageG + 0.0722 * averageB;
                  if (luminance < 0.04) {
                     return;
                  }

                  double hueR = clamp(averageR / luminance, 0.55, 1.55);
                  double hueG = clamp(averageG / luminance, 0.55, 1.55);
                  double hueB = clamp(averageB / luminance, 0.55, 1.55);
                  double targetR = 1.0 + (hueR - 1.0) * 0.55F;
                  double targetG = 1.0 + (hueG - 1.0) * 0.55F;
                  double targetB = 1.0 + (hueB - 1.0) * 0.55F;
                  red = red + (float)((targetR - red) * 0.25);
                  green = green + (float)((targetG - green) * 0.25);
                  blue = blue + (float)((targetB - blue) * 0.25);
                  long now = System.nanoTime();
                  if (now - lastLogNanos > 5000000000L) {
                     lastLogNanos = now;
                     MachProbe.event(
                        "scene_tint", String.format(Locale.ROOT, "tint=%.2f,%.2f,%.2f scene=%.2f,%.2f,%.2f", red, green, blue, averageR, averageG, averageB)
                     );
                  }
               } catch (Throwable var40) {
                  broken = true;
               }
            }
         }
      }
   }

   private static double clamp(double value, double low, double high) {
      return Math.max(low, Math.min(high, value));
   }

   private static void ensureTarget() {
      if (framebuffer == -1) {
         texture = GL11.glGenTextures();
         GL11.glBindTexture(3553, texture);
         GL11.glTexImage2D(3553, 0, 32856, 8, 8, 0, 6408, 5121, (ByteBuffer)null);
         GL11.glTexParameteri(3553, 10241, 9729);
         GL11.glTexParameteri(3553, 10240, 9729);
         framebuffer = GL30.glGenFramebuffers();
         GL30.glBindFramebuffer(36009, framebuffer);
         GL30.glFramebufferTexture2D(36009, 36064, 3553, texture, 0);
         GL30.glBindFramebuffer(36009, 0);
      }
   }

   private SceneTint() {
   }
}
