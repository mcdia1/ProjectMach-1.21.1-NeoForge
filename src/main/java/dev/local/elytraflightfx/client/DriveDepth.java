package dev.local.elytraflightfx.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Private pilot + pack depth for the two exhaust rays. Never sample a live draw attachment. */
final class DriveDepth {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private final int[] viewport = new int[4];
   private int texture = -1, framebuffer = -1, format, width, height;
   private long nextWarning;
   private int lastDraw = -1, lastMain = -1, lastWidth, lastHeight, retry;
   private SceneDepthSelector.Selection selection;
   private String status = "unused";

   String status() { return status; }
   int realSamples() { return selection == null ? 0 : selection.samples(); }
   int source() { return selection == null ? lastDraw : selection.chosen(); }

   int width() { return width; }
   int height() { return height; }
   int framebuffer() { return framebuffer; }
   int texture() { return texture; }

   private int unavailable(String reason) {
      status = "unavailable:" + reason;
      long now = System.nanoTime();
      if (nextWarning == 0 || now >= nextWarning) {
         nextWarning = now + 10000000000L;
         LOG.warn("[projectmach] drive depth unavailable: {}", reason);
      }
      return -1;
   }

   private static int attachment(int name) {
      return GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, name);
   }

   // Depth blits require matching formats, including packed stencil attachments.
   private static int depthFormat() {
      if (attachment(GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) == GL11.GL_NONE) return 0;
      int bits = attachment(GL30.GL_FRAMEBUFFER_ATTACHMENT_DEPTH_SIZE);
      boolean stencil = attachment(GL30.GL_FRAMEBUFFER_ATTACHMENT_STENCIL_SIZE) > 0;
      if (bits == 24) return stencil ? GL30.GL_DEPTH24_STENCIL8 : GL14.GL_DEPTH_COMPONENT24;
      if (bits == 32 && attachment(GL30.GL_FRAMEBUFFER_ATTACHMENT_COMPONENT_TYPE) == GL11.GL_FLOAT) {
         return stencil ? GL30.GL_DEPTH32F_STENCIL8 : GL30.GL_DEPTH_COMPONENT32F;
      }
      if (bits == 32 && !stencil) return GL14.GL_DEPTH_COMPONENT32;
      if (bits == 16 && !stencil) return GL14.GL_DEPTH_COMPONENT16;
      return 0;
   }

   void release() {
      if (framebuffer > 0) GL30.glDeleteFramebuffers(framebuffer);
      if (texture > 0) GL11.glDeleteTextures(texture);
      texture = framebuffer = -1;
      width = height = format = 0;
      retry = 0;
   }

   // Called once immediately before the local shell draw, after entity buffers are flushed
   // and before GameRenderer clears level depth for the hand. No eye-position probe or TTL.
   int capture() { return capture(false, -1); }

   int capture(boolean pack, int main) {
      int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
      int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      if ((!pack && draw <= 0) || draw == framebuffer || read == framebuffer) return unavailable("invalid target");
      GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
      int x = viewport[0], y = viewport[1], w = viewport[2], h = viewport[3];
      if (x < 0 || y < 0 || w <= 0 || h <= 0) return unavailable("invalid viewport");
      int source = draw;
      if (pack) {
         // Throttle synchronous readbacks, never the actual depth copy. Recheck on target changes.
         if (selection == null || draw != lastDraw || main != lastMain || lastWidth != x+w || lastHeight != y+h || --retry <= 0) {
            selection = SceneDepthSelector.select(draw, main, x+w, y+h, true);
            retry = selection.chosen() > 0 ? 40 : 10;
            lastMain = main;
            lastWidth = x+w;
            lastHeight = y+h;
         }
         source = selection.chosen();
      } else selection = null;
      lastDraw = draw;
      if (source <= 0 || source == framebuffer || (pack && !GL30.glIsFramebuffer(source))) {
         status = "unavailable:no plausible scene depth";
         return -1;
      }
      int internal;
      try {
         if (source != draw) GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, source);
         internal = depthFormat();
      } finally {
         if (source != draw) GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
      }
      if (internal == 0) return unavailable("unsupported depth attachment");
      // Keep the viewport origin in the copy so gl_FragCoord / uScreen remains exact.
      if (framebuffer < 0 || width != x + w || height != y + h || format != internal) {
         release();
         width = x + w;
         height = y + h;
         format = internal;
         texture = GL11.glGenTextures();
         framebuffer = GL30.glGenFramebuffers();
         if (texture <= 0 || framebuffer <= 0 ||
               EffectDepthTarget.initialize(texture, framebuffer, width, height, internal) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            release();
            return unavailable("incomplete target");
         }
      }
      boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      try {
         if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source);
         GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
         GL30.glBlitFramebuffer(x, y, width, height, x, y, width, height, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
         int error = GL11.glGetError();
         if (error != GL11.GL_NO_ERROR) {
            retry = 0;
            return unavailable("depth copy error " + error);
         }
         status = "ok";
         return texture;
      } finally {
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
         GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
         if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
      }
   }
}
