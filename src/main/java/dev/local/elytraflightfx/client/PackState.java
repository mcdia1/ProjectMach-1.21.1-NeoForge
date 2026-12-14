package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.local.elytraflightfx.FxConfig;
import java.util.Arrays;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL33.*;
import static org.lwjgl.opengl.GL40.glBlendEquationSeparatei;
import static org.lwjgl.opengl.GL40.glBlendFuncSeparatei;
import org.slf4j.LoggerFactory;

/** Scoped to a single raw pass or an isolated vanilla batch. FBO draw routing belongs to the FBO. */
final class PackState implements AutoCloseable {
   private final int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
   private final int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
   private final int program = glGetInteger(GL_CURRENT_PROGRAM), vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
   private final int vbo = glGetInteger(GL_ARRAY_BUFFER_BINDING), active = glGetInteger(GL_ACTIVE_TEXTURE);
   private final boolean depth = glIsEnabled(GL_DEPTH_TEST), mask = glGetBoolean(GL_DEPTH_WRITEMASK), cull = glIsEnabled(GL_CULL_FACE);
   private final int func = glGetInteger(GL_DEPTH_FUNC);
   private final int[] buffers = routes();
   private final boolean indexed = GL.getCapabilities().OpenGL40;
   private final int[] blends = new int[buffers.length * 7];
   private final int[] textures = new int[3], samplers = new int[3];
   private final boolean managed, restricted;
   private final ShaderInstance shader;
   private static String lastDiagnostic;

   static int[] routes() {
      int[] ids = new int[glGetInteger(GL_MAX_DRAW_BUFFERS)];
      for (int i=0; i<ids.length; i++) ids[i] = glGetInteger(GL_DRAW_BUFFER0+i);
      return ids;
   }

   static boolean limit() { return !FxConfig.SPEC.isLoaded() || FxConfig.THRUSTER_LIMIT_DRAW_BUFFERS.get(); }

   private static int attachment(int slot, int param) {
      return glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, slot, param);
   }

   PackState(boolean managed, boolean limit) {
      this.managed = managed;
      shader = managed ? RenderSystem.getShader() : null;
      for (int i=0; i<buffers.length; i++) {
         int k = 7*i;
         blends[k] = glIsEnabledi(GL_BLEND, i) ? 1 : 0;
         if (indexed || i==0) {
            blends[k+1] = param(GL_BLEND_SRC_RGB, i);
            blends[k+2] = param(GL_BLEND_DST_RGB, i);
            blends[k+3] = param(GL_BLEND_SRC_ALPHA, i);
            blends[k+4] = param(GL_BLEND_DST_ALPHA, i);
            blends[k+5] = param(GL_BLEND_EQUATION_RGB, i);
            blends[k+6] = param(GL_BLEND_EQUATION_ALPHA, i);
         }
      }
      if (managed) for (int i=0;i<3;i++) {
         samplers[i] = RenderSystem.getShaderTexture(i);
         glActiveTexture(GL_TEXTURE0+i);
         textures[i] = glGetInteger(GL_TEXTURE_BINDING_2D);
      }
      glActiveTexture(active);
      // Default framebuffer uses GL_BACK. Never enable color writes on depth-only targets.
      restricted = limit && draw > 0;
      // Iris may remap output 0. If attachment zero is absent preserve its actual color destination.
      if (restricted) glDrawBuffer(buffers[0] != GL_NONE && attachment(GL_COLOR_ATTACHMENT0, GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) != GL_NONE
         ? GL_COLOR_ATTACHMENT0 : buffers[0]);
      if (!managed) glBlendEquation(GL_FUNC_ADD);
   }

   private int param(int pname, int i) {
      return indexed ? glGetIntegeri(pname, i) : glGetInteger(pname);
   }

   static void diagnostic(PackState state, boolean pack, int main, DriveDepth copy, String mode) {
      if (!FxConfig.SPEC.isLoaded() || !FxConfig.THRUSTER_DEBUG_LOG.get()) { lastDiagnostic = null; return; }
      int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
      int count = 0;
      String fmt = "default";
      if (draw != 0) {
         fmt = "none";
         int max = glGetInteger(GL_MAX_COLOR_ATTACHMENTS);
         for (int i=0; i<max; i++) {
            int slot = GL_COLOR_ATTACHMENT0+i;
            if (attachment(slot, GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) == GL_NONE) continue;
            count++;
            if (i==0) {
               int bits = attachment(slot, GL_FRAMEBUFFER_ATTACHMENT_RED_SIZE);
               fmt = (attachment(slot, GL_FRAMEBUFFER_ATTACHMENT_ALPHA_SIZE)>0 ? "RGBA" : "RGB") + bits
                  + (attachment(slot, GL_FRAMEBUFFER_ATTACHMENT_COMPONENT_TYPE)==GL_FLOAT ? "F" : "");
            }
         }
      }
      String line = "iris="+(pack?1:0)+" mode="+mode+" draw="+draw+" read="+glGetInteger(GL_READ_FRAMEBUFFER_BINDING)
         +" main="+main+" drawBuffers="+Arrays.toString(state==null ? routes() : state.buffers)
         +" limited="+(state!=null && state.restricted)+" colorAttachments="+count+" colorFmt="+fmt
         +" depthBits="+glGetInteger(GL_DEPTH_BITS)+" sceneDepth="+(copy==null?"unused":copy.status())
         +" source="+(copy==null?-1:copy.source())+" realSamples="+(copy==null?0:copy.realSamples())+"/"+(pack && copy!=null?9:0);
      if (!line.equals(lastDiagnostic)) {
         LoggerFactory.getLogger("ProjectMach").info("[projectmach] thruster diag {}", line);
         lastDiagnostic = line;
      }
   }

   @Override public void close() {
      glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
      glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
      if (draw != 0 && (restricted || managed)) glDrawBuffers(buffers);
      if (managed) {
         BufferUploader.invalidate();
         RenderSystem.setShader(() -> shader);
         for (int i=0;i<3;i++) {
            RenderSystem.setShaderTexture(i, samplers[i]);
            RenderSystem.activeTexture(GL_TEXTURE0+i);
            RenderSystem.bindTexture(textures[i]);
         }
         RenderSystem.activeTexture(active);
         RenderSystem.depthFunc(func);
         RenderSystem.depthMask(mask);
         if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
         if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
         RenderSystem.blendFuncSeparate(blends[1], blends[2], blends[3], blends[4]);
         if (blends[0]!=0) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
      }
      glActiveTexture(active);
      glUseProgram(program);
      glBindVertexArray(vao);
      glBindBuffer(GL_ARRAY_BUFFER,vbo);
      for (int i=0; i<buffers.length; i++) {
         int k=7*i;
         if (blends[k]!=0) glEnablei(GL_BLEND,i); else glDisablei(GL_BLEND,i);
         if (indexed) {
            glBlendFuncSeparatei(i, blends[k+1], blends[k+2], blends[k+3], blends[k+4]);
            glBlendEquationSeparatei(i, blends[k+5], blends[k+6]);
         } else if (i==0) {
            glBlendFuncSeparate(blends[1],blends[2],blends[3],blends[4]);
            glBlendEquationSeparate(blends[5],blends[6]);
         }
      }
   }
}
