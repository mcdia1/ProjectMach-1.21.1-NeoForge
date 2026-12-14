package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OdDimFilter {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final float TINT_R = 0.24F;
   private static final float TINT_G = 0.33F;
   private static final float TINT_B = 0.66F;
   private static final float DESAT = 0.3F;
   private static final float VIGNETTE = 0.35F;
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform sampler2D uScene;\nuniform float uAmount;\nuniform float uAspect;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nvoid main() {\n    vec3 c = texture(uScene, vUv).rgb;\n    float a = clamp(uAmount, 0.0, 1.0);\n    float lum = dot(c, vec3(0.299, 0.587, 0.114));\n    vec3 graded = mix(c, vec3(lum), 0.25 * a);\n    graded *= mix(vec3(1.0), vec3(0.24, 0.33, 0.66), a);\n    vec2 d = (vUv - 0.5) * vec2(uAspect, 1.0);\n    graded *= 1.0 - 0.35 * a * smoothstep(0.25, 0.85, length(d));\n    fragColor = vec4(graded, 1.0);\n}\n";
   private static int program = -1;
   private static int vao = -1;
   private static int texture = -1;
   private static int texWidth;
   private static int texHeight;
   private static int uScene = -1;
   private static int uAmount = -1;
   private static int uAspect = -1;
   private static boolean failed;

   private OdDimFilter() {
   }

   private static int compile(int type, String source) {
      int shader = GL20.glCreateShader(type);
      EffectShaders.setSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, 35713) == 0) {
         LOG.error("[projectmach] od dim shader: {}", GL20.glGetShaderInfoLog(shader));
      }

      return shader;
   }

   private static boolean ensure() {
      if (failed) {
         return false;
      } else if (program != -1) {
         return true;
      } else {
         try {
            int vs = compile(
               35633,
               "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n"
            );
            int fs = compile(
               35632,
               "#version 150\n\nuniform sampler2D uScene;\nuniform float uAmount;\nuniform float uAspect;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nvoid main() {\n    vec3 c = texture(uScene, vUv).rgb;\n    float a = clamp(uAmount, 0.0, 1.0);\n    float lum = dot(c, vec3(0.299, 0.587, 0.114));\n    vec3 graded = mix(c, vec3(lum), 0.25 * a);\n    graded *= mix(vec3(1.0), vec3(0.24, 0.33, 0.66), a);\n    vec2 d = (vUv - 0.5) * vec2(uAspect, 1.0);\n    graded *= 1.0 - 0.35 * a * smoothstep(0.25, 0.85, length(d));\n    fragColor = vec4(graded, 1.0);\n}\n"
            );
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vs);
            GL20.glAttachShader(program, fs);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, 35714) == 0) {
               LOG.error("[projectmach] od dim link: {}", GL20.glGetProgramInfoLog(program));
               GL20.glDeleteShader(vs);
               GL20.glDeleteShader(fs);
               GL20.glDeleteProgram(program);
               program = -1;
               failed = true;
               return false;
            }

            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            uScene = GL20.glGetUniformLocation(program, "uScene");
            uAmount = GL20.glGetUniformLocation(program, "uAmount");
            uAspect = GL20.glGetUniformLocation(program, "uAspect");
            vao = GL30.glGenVertexArrays();
            LOG.info("[projectmach] od dim filter compiled (program {})", program);
            return true;
         } catch (Throwable var2) {
            failed = true;
            LOG.error("[projectmach] od dim filter init failed", var2);
            return false;
         }
      }
   }

   private static boolean ensureTexture(int width, int height) {
      if (texture >= 0 && width == texWidth && height == texHeight) {
         return true;
      } else {
         if (texture >= 0) {
            GL11.glDeleteTextures(texture);
         }

         texture = GL11.glGenTextures();
         GL11.glBindTexture(3553, texture);
         GL11.glTexParameteri(3553, 10241, 9729);
         GL11.glTexParameteri(3553, 10240, 9729);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GL11.glTexImage2D(3553, 0, 32856, width, height, 0, 6408, 5121, (ByteBuffer)null);
         GL11.glBindTexture(3553, 0);
         texWidth = width;
         texHeight = height;
         return texture >= 0;
      }
   }

   public static float brightnessScale(Minecraft mc) {
      if (mc != null && mc.level != null && mc.player != null) {
         Level level = mc.level;
         Vec3 eye = mc.player.getEyePosition();
         BlockPos pos = BlockPos.containing(eye.x, eye.y, eye.z);
         int raw = level.getMaxLocalRawBrightness(pos);
         float light = Math.max(0.0F, Math.min(1.0F, raw / 15.0F));
         float k = Math.max(0.0F, Math.min(1.0F, (light - 0.15F) / 0.7F));
         k = k * k * (3.0F - 2.0F * k);
         return 0.3F + 0.7F * k;
      } else {
         return 1.0F;
      }
   }

   public static void render(Minecraft mc, float amount) {
      if (!(amount <= 0.004F) && mc != null && mc.level != null) {
         if (ensure()) {
            RenderTarget target = mc.getMainRenderTarget();
            int width = target.width;
            int height = target.height;
            if (width > 0 && height > 0 && ensureTexture(width, height)) {
               int previousProgram = GL11.glGetInteger(35725);
               boolean depthOn = GL11.glIsEnabled(2929);
               boolean blendOn = GL11.glIsEnabled(3042);
               GL11.glDisable(2929);
               GL11.glDisable(3042);
               GL20.glUseProgram(program);
               GL13.glActiveTexture(33984);
               GL11.glBindTexture(3553, texture);
               GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, width, height);
               GL30.glBindVertexArray(vao);
               GL20.glUniform1i(uScene, 0);
               GL20.glUniform1f(uAmount, Math.max(0.0F, Math.min(1.0F, amount)));
               GL20.glUniform1f(uAspect, (float)width / Math.max(1, height));
               GL11.glDrawArrays(4, 0, 3);
               GL30.glBindVertexArray(0);
               GL11.glBindTexture(3553, 0);
               GL20.glUseProgram(previousProgram);
               if (blendOn) {
                  GL11.glEnable(3042);
               }

               if (depthOn) {
                  GL11.glEnable(2929);
               }
            }
         }
      }
   }
}
