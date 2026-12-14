package dev.local.elytraflightfx.client;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

/** Original contrail sample positions, plausibility thresholds and draw-before-main order. */
final class SceneDepthSelector {
   private static final FloatBuffer pixel = BufferUtils.createFloatBuffer(4);
   record Selection(int chosen, int samples, boolean broken, boolean allOne, String diag) {}

   static Selection select(int previousDraw, int mainFbo, int width, int height, boolean strict) {
      // Never treat a CPU buffer address as an offset into an Iris pixel pack buffer.
      if (strict && (GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING) != 0
         || GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS) != 0 || GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS) != 0)) {
         return new Selection(-1, 0, true, false, "pixel pack busy");
      }
      int[] candidates = new int[]{previousDraw, mainFbo};
      int chosen = -1;
      int samples = 0;
      boolean seenImplausible = false;
      boolean allOne = true;
      StringBuilder diag = new StringBuilder();

      for (int i = 0; i < candidates.length; i++) {
         int candidate = candidates[i];
         if (candidate >= 0 && (i != 1 || candidate != candidates[0])) {
            if (strict && !readable(candidate)) continue;
            float[] values = readDepthValues(candidate, width, height);
            if (strict && GL11.glGetError() != GL11.GL_NO_ERROR) continue;
            int real = 0;
            boolean broken = false;

            for (float value : values) {
               if (value < 0.9F) {
                  broken = true;
               } else if (value < 0.99999F) {
                  real++;
               }
            }

            if (diag.length() > 0) {
               diag.append(' ');
            }

            diag.append(candidate).append(':').append(gridString(values));
            if (!broken) {
               allOne &= real == 0;
               if (real > 0 && chosen < 0) {
                  chosen = candidate;
                  samples = real;
               }
            } else {
               seenImplausible = true;
            }
         }
      }

      return new Selection(chosen, samples, seenImplausible, allOne, diag.toString());
   }

   private static boolean readable(int id) {
      if (id <= 0 || !GL30.glIsFramebuffer(id)) return false;
      int old = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      try {
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, id);
         return GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE
            && GL30.glGetFramebufferAttachmentParameteri(GL30.GL_READ_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
               GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) != GL11.GL_NONE;
      } finally {
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, old);
      }
   }

   static float[] readDepthValues(int framebuffer, int width, int height) {
      float[] values = new float[9];
      int previousRead = GL11.glGetInteger(36010);

      try {
         GL30.glBindFramebuffer(36008, framebuffer);
         int[] xs = new int[]{width / 2, width / 4, 3 * width / 4, width / 2, width / 8, 7 * width / 8, width / 8, width / 4, 3 * width / 4};
         int[] ys = new int[]{height / 2, height / 2, height / 2, height / 4, height / 4, height / 4, height / 8, height / 8, height / 8};

         for (int i = 0; i < values.length; i++) {
            pixel.clear();
            GL11.glReadPixels(xs[i], ys[i], 1, 1, 6402, 5126, pixel);
            values[i] = pixel.get(0);
         }
      } finally {
         GL30.glBindFramebuffer(36008, previousRead);
      }

      return values;
   }

   static String gridString(float[] values) {
      StringBuilder out = new StringBuilder();

      for (int i = 0; i < values.length; i++) {
         if (i > 0) {
            out.append('/');
         }

         out.append(String.format("%.4f", values[i]));
      }

      return out.toString();
   }

}
