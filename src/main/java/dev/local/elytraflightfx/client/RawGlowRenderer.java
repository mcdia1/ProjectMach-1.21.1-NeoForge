package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RawGlowRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    // Fullscreen triangle: no vertex buffer needed, the id builds the corners.\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform vec2 uResolution;\nuniform float uTime;\nuniform float uIntensity;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nvoid main() {\n    vec2 centred = vUv - 0.5;\n    centred.x *= uResolution.x / max(uResolution.y, 1.0);\n\n    float dist = length(centred);\n    float core = smoothstep(0.20, 0.0, dist);\n    float halo = smoothstep(0.42, 0.05, dist) * 0.45;\n    float pulse = 0.75 + 0.25 * sin(uTime * 5.0);\n\n    vec3 heat = mix(vec3(1.0, 0.28, 0.05), vec3(1.0, 0.90, 0.70), core);\n    float glow = (core + halo) * pulse * uIntensity;\n\n    // Additive blending: the colour is added to the scene, alpha is ignored.\n    fragColor = vec4(heat * glow, 1.0);\n}\n";
   private static int program = -1;
   private static int vao = -1;
   private static int uResolution = -1;
   private static int uTime = -1;
   private static int uIntensity = -1;
   private static boolean failed;

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_LEVEL) {
         if (Stage3Sequence.isBurning()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null) {
               RenderSystem.assertOnRenderThread();
               if (ensureInitialized()) {
                  float intensity = 1.0F;
                  double time = (float)mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
                  int previousProgram = GL11.glGetInteger(35725);
                  boolean depthWasEnabled = GL11.glIsEnabled(2929);
                  boolean blendWasEnabled = GL11.glIsEnabled(3042);
                  boolean cullWasEnabled = GL11.glIsEnabled(2884);
                  GL11.glDisable(2929);
                  GL11.glDisable(2884);
                  GL11.glEnable(3042);
                  GL11.glBlendFunc(1, 1);
                  GL20.glUseProgram(program);
                  GL30.glBindVertexArray(vao);
                  GL20.glUniform2f(uResolution, mc.getWindow().getWidth(), mc.getWindow().getHeight());
                  GL20.glUniform1f(uTime, (float)time * 0.05F);
                  GL20.glUniform1f(uIntensity, intensity);
                  GL11.glDrawArrays(4, 0, 3);
                  GL30.glBindVertexArray(0);
                  GL20.glUseProgram(previousProgram);
                  if (!blendWasEnabled) {
                     GL11.glDisable(3042);
                  }

                  if (depthWasEnabled) {
                     GL11.glEnable(2929);
                  }

                  if (cullWasEnabled) {
                     GL11.glEnable(2884);
                  }

                  RenderSystem.setShader(() -> (ShaderInstance)null);
               }
            }
         }
      }
   }

   private static boolean ensureInitialized() {
      if (program != -1) {
         return true;
      } else if (failed) {
         return false;
      } else {
         try {
            int vertex = compile(
               35633,
               "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    // Fullscreen triangle: no vertex buffer needed, the id builds the corners.\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n"
            );
            int fragment = compile(
               35632,
               "#version 150\n\nuniform vec2 uResolution;\nuniform float uTime;\nuniform float uIntensity;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nvoid main() {\n    vec2 centred = vUv - 0.5;\n    centred.x *= uResolution.x / max(uResolution.y, 1.0);\n\n    float dist = length(centred);\n    float core = smoothstep(0.20, 0.0, dist);\n    float halo = smoothstep(0.42, 0.05, dist) * 0.45;\n    float pulse = 0.75 + 0.25 * sin(uTime * 5.0);\n\n    vec3 heat = mix(vec3(1.0, 0.28, 0.05), vec3(1.0, 0.90, 0.70), core);\n    float glow = (core + halo) * pulse * uIntensity;\n\n    // Additive blending: the colour is added to the scene, alpha is ignored.\n    fragColor = vec4(heat * glow, 1.0);\n}\n"
            );
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, 35714) == 0) {
               throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(program));
            } else {
               GL20.glDeleteShader(vertex);
               GL20.glDeleteShader(fragment);
               uResolution = GL20.glGetUniformLocation(program, "uResolution");
               uTime = GL20.glGetUniformLocation(program, "uTime");
               uIntensity = GL20.glGetUniformLocation(program, "uIntensity");
               vao = GL30.glGenVertexArrays();
               GL30.glBindVertexArray(vao);
               GL30.glBindVertexArray(0);
               LOG.info("[projectmach] raw glow pass compiled (program {})", program);
               return true;
            }
         } catch (Throwable var2) {
            failed = true;
            LOG.error("[projectmach] raw glow pass failed", var2);
            return false;
         }
      }
   }

   private static int compile(int type, String source) {
      int shader = GL20.glCreateShader(type);
      EffectShaders.setSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, 35713) == 0) {
         throw new IllegalStateException("compile failed: " + GL20.glGetShaderInfoLog(shader));
      } else {
         return shader;
      }
   }
}
