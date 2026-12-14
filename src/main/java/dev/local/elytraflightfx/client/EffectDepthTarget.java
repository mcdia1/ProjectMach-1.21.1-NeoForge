package dev.local.elytraflightfx.client;

import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

final class EffectDepthTarget {
   private EffectDepthTarget() {
   }

   static int initialize(int texture, int framebuffer, int width, int height) {
      return initialize(texture, framebuffer, width, height, GL14.GL_DEPTH_COMPONENT24);
   }

   static int initialize(int texture, int framebuffer, int width, int height, int internal) {
      boolean packed = internal == GL30.GL_DEPTH24_STENCIL8 || internal == GL30.GL_DEPTH32F_STENCIL8;
      int type = switch (internal) {
         case GL30.GL_DEPTH24_STENCIL8 -> GL30.GL_UNSIGNED_INT_24_8;
         case GL30.GL_DEPTH32F_STENCIL8 -> GL30.GL_FLOAT_32_UNSIGNED_INT_24_8_REV;
         case GL30.GL_DEPTH_COMPONENT32F -> GL11.GL_FLOAT;
         default -> GL11.GL_UNSIGNED_INT;
      };
      int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
      try {
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
         GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D, 0, internal, width, height, 0,
            packed ? GL30.GL_DEPTH_STENCIL : GL11.GL_DEPTH_COMPONENT, type, (ByteBuffer)null
         );
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);

         GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
         GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, packed ? GL30.GL_DEPTH_STENCIL_ATTACHMENT : GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, texture, 0);
         GL20.glDrawBuffers(GL11.GL_NONE);
         GL11.glReadBuffer(GL11.GL_NONE);
         return GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
      } finally {
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
         GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
      }
   }
}
