package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PreloadMarkerRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final String VERTEX_SOURCE = "#version 150\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\n\nin vec3  aPos;\nin float aGlow;\n\nout float vGlow;\n\nvoid main() {\n    vec3 rel = aPos - uCamPos;\n    float z = dot(rel, uCamForward);\n    if (z < 0.05) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        vGlow = 0.0;\n        return;\n    }\n    float invZ = 1.0 / (z * uTanHalfFov);\n    vec2 ndc = vec2(dot(rel, uCamRight) * invZ / uAspect, dot(rel, uCamUp) * invZ);\n    gl_Position = vec4(ndc, 0.0, 1.0);\n    vGlow = aGlow;\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform vec3  uColour;\nuniform float uIntensity;\n\nin float vGlow;\nout vec4 fragColor;\n\nvoid main() {\n    fragColor = vec4(uColour * vGlow * uIntensity, 1.0);\n}\n";
   private static final int FLOATS_PER_VERTEX = 4;
   private static final int MAX_FLOATS = 16384;
   private static final int SEGMENTS = 96;
   private static final float MIN_ANGULAR = 0.06F;
   private static int program = -1;
   private static int vao = -1;
   private static int vbo = -1;
   private static int uCamPos = -1;
   private static int uCamRight = -1;
   private static int uCamUp = -1;
   private static int uCamForward = -1;
   private static int uTanHalfFov = -1;
   private static int uAspect = -1;
   private static int uColour = -1;
   private static int uIntensity = -1;
   private static boolean failed;
   private static final float[] DATA = new float[16384];
   private static int cursor;

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_LEVEL) {
         if (ChunkSkip.isPreloadMarkerVisible()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               RenderSystem.assertOnRenderThread();
               if (ensureInitialized()) {
                  double mx = ChunkSkip.getPreloadMarkX();
                  double my = ChunkSkip.getPreloadMarkY() + 0.25;
                  double mz = ChunkSkip.getPreloadMarkZ();
                  float radius = (float)((ChunkSkip.getPreloadRadiusChunks() * 2 + 1) * 8.0);
                  Vec3 camera = event.getCamera().getPosition();
                  double dx = mx - camera.x;
                  double dy = my - camera.y;
                  double dz = mz - camera.z;
                  double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                  float scale = 1.0F;
                  if (distance > 1.0) {
                     scale = (float)Math.max(1.0, 0.06F * distance / Math.max(0.001, (double)radius));
                  }

                  float ringRadius = radius * Math.min(scale, 40.0F);
                  float band = Math.max(0.9F, ringRadius * 0.035F);
                  cursor = 0;
                  addRing(mx, my, mz, ringRadius, band * 3.2F, 0.16F);
                  addRing(mx, my, mz, ringRadius, band, 0.85F);
                  long nanos = System.nanoTime();
                  float sweep = (float)(nanos / 5.0E8 % (Math.PI * 2));
                  float pulse = 0.78F + 0.22F * (float)Math.sin(nanos / 2.2E8);

                  for (int tail = 0; tail < 3; tail++) {
                     float angle = sweep - tail * 0.11F;
                     float glow = 1.0F - tail * 0.3F;
                     addWedge(mx, my, mz, ringRadius, angle, 0.045F, glow);
                  }

                  if (!ChunkSkip.isScanActive()) {
                     float cycle = (float)(nanos / 1.4E9 % 1.0);
                     float drop = cycle * 26.0F;
                     float arrowSize = Math.max(7.0F, ringRadius * 0.55F);
                     addDownArrow((float)mx, (float)my + 34.0F - drop, (float)mz, arrowSize);
                  }

                  float dotSize = Math.max(0.6F, ringRadius * 0.012F);
                  addQuad(mx - dotSize, my, mz - dotSize, mx + dotSize, my, mz + dotSize, 1.0F);
                  draw(mc, event, pulse);
               }
            }
         }
      }
   }

   private static void addRing(double mx, double my, double mz, float radius, float width, float glow) {
      double inner = radius - width * 0.5;
      double outer = radius + width * 0.5;

      for (int i = 0; i < 96; i++) {
         double a0 = i * Math.PI * 2.0 / 96.0;
         double a1 = (i + 1) * Math.PI * 2.0 / 96.0;
         double c0 = Math.cos(a0);
         double s0 = Math.sin(a0);
         double c1 = Math.cos(a1);
         double s1 = Math.sin(a1);
         addVertex(mx + c0 * inner, my, mz + s0 * inner, glow);
         addVertex(mx + c1 * inner, my, mz + s1 * inner, glow);
         addVertex(mx + c1 * outer, my, mz + s1 * outer, glow);
         addVertex(mx + c0 * inner, my, mz + s0 * inner, glow);
         addVertex(mx + c1 * outer, my, mz + s1 * outer, glow);
         addVertex(mx + c0 * outer, my, mz + s0 * outer, glow);
      }
   }

   private static void addWedge(double mx, double my, double mz, float radius, float angle, float halfWidth, float glow) {
      double a0 = angle - halfWidth;
      double a1 = angle + halfWidth;
      addVertex(mx, my, mz, glow);
      addVertex(mx + Math.cos(a0) * radius, my, mz + Math.sin(a0) * radius, glow * 0.55F);
      addVertex(mx + Math.cos(a1) * radius, my, mz + Math.sin(a1) * radius, glow * 0.55F);
   }

   private static void addQuad(double x0, double y0, double z0, double x1, double y1, double z1, float glow) {
      addVertex(x0, y0, z0, glow);
      addVertex(x1, y0, z0, glow);
      addVertex(x1, y1, z1, glow);
      addVertex(x0, y0, z0, glow);
      addVertex(x1, y1, z1, glow);
      addVertex(x0, y1, z1, glow);
   }

   private static void addVertex(double x, double y, double z, float glow) {
      if (cursor + 4 <= 16384) {
         DATA[cursor++] = (float)x;
         DATA[cursor++] = (float)y;
         DATA[cursor++] = (float)z;
         DATA[cursor++] = glow;
      }
   }

   private static void draw(Minecraft mc, RenderLevelStageEvent event, float pulse) {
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
      GL15.glBindBuffer(34962, vbo);
      float[] floats = new float[cursor];
      System.arraycopy(DATA, 0, floats, 0, cursor);
      GL15.glBufferData(34962, floats, 35040);
      RawMeteorRenderer.uploadCameraBasis(event.getCamera(), mc, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect);
      Vec3 cam = event.getCamera().getPosition();
      GL20.glUniform3f(uCamPos, (float)cam.x, (float)cam.y, (float)cam.z);
      GL20.glUniform3f(uColour, 0.28F, 0.58F, 1.0F);
      GL20.glUniform1f(uIntensity, pulse);
      GL11.glDrawArrays(4, 0, cursor / 4);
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

      GL11.glBlendFunc(770, 771);
   }

   private static void addDownArrow(float x, float y, float z, float size) {
      float w = size * 0.15F;
      float shaftTop = y + size * 1.9F;
      float shaftBottom = y + size * 0.75F;
      addVerticalQuadXY(x - w, shaftBottom, x + w, shaftTop, z, 0.9F);
      addTriangle(x, y, z, x - size * 0.45F, y + size * 0.8F, z, x + size * 0.45F, y + size * 0.8F, z, 1.0F);
      addVerticalQuadZY(z - w, shaftBottom, z + w, shaftTop, x, 0.9F);
      addTriangle(x, y, z, x, y + size * 0.8F, z - size * 0.45F, x, y + size * 0.8F, z + size * 0.45F, 1.0F);
   }

   private static void addVerticalQuadXY(float x0, float y0, float x1, float y1, float z, float glow) {
      addVertex(x0, y0, z, glow);
      addVertex(x1, y0, z, glow);
      addVertex(x1, y1, z, glow);
      addVertex(x0, y0, z, glow);
      addVertex(x1, y1, z, glow);
      addVertex(x0, y1, z, glow);
   }

   private static void addVerticalQuadZY(float z0, float y0, float z1, float y1, float x, float glow) {
      addVertex(x, y0, z0, glow);
      addVertex(x, y0, z1, glow);
      addVertex(x, y1, z1, glow);
      addVertex(x, y0, z0, glow);
      addVertex(x, y1, z1, glow);
      addVertex(x, y1, z0, glow);
   }

   private static void addTriangle(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float glow) {
      addVertex(x0, y0, z0, glow);
      addVertex(x1, y1, z1, glow);
      addVertex(x2, y2, z2, glow);
   }

   private static synchronized boolean ensureInitialized() {
      if (failed) {
         return false;
      } else if (program != -1) {
         return true;
      } else {
         try {
            program = compileProgram();
            uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
            uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
            uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
            uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
            uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
            uAspect = GL20.glGetUniformLocation(program, "uAspect");
            uColour = GL20.glGetUniformLocation(program, "uColour");
            uIntensity = GL20.glGetUniformLocation(program, "uIntensity");
            vao = GL30.glGenVertexArrays();
            GL30.glBindVertexArray(vao);
            vbo = GL15.glGenBuffers();
            GL15.glBindBuffer(34962, vbo);
            int stride = 16;
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 3, 5126, false, stride, 0L);
            GL20.glEnableVertexAttribArray(1);
            GL20.glVertexAttribPointer(1, 1, 5126, false, stride, 12L);
            GL30.glBindVertexArray(0);
            return true;
         } catch (Throwable var1) {
            failed = true;
            LOG.error("[projectmach] preload marker shader failed", var1);
            return false;
         }
      }
   }

   private static int compileProgram() {
      int vertex = compileShader(
         35633,
         "#version 150\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\n\nin vec3  aPos;\nin float aGlow;\n\nout float vGlow;\n\nvoid main() {\n    vec3 rel = aPos - uCamPos;\n    float z = dot(rel, uCamForward);\n    if (z < 0.05) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        vGlow = 0.0;\n        return;\n    }\n    float invZ = 1.0 / (z * uTanHalfFov);\n    vec2 ndc = vec2(dot(rel, uCamRight) * invZ / uAspect, dot(rel, uCamUp) * invZ);\n    gl_Position = vec4(ndc, 0.0, 1.0);\n    vGlow = aGlow;\n}\n"
      );
      int fragment = compileShader(
         35632,
         "#version 150\n\nuniform vec3  uColour;\nuniform float uIntensity;\n\nin float vGlow;\nout vec4 fragColor;\n\nvoid main() {\n    fragColor = vec4(uColour * vGlow * uIntensity, 1.0);\n}\n"
      );
      int prog = GL20.glCreateProgram();
      GL20.glAttachShader(prog, vertex);
      GL20.glAttachShader(prog, fragment);
      GL20.glBindAttribLocation(prog, 0, "aPos");
      GL20.glBindAttribLocation(prog, 1, "aGlow");
      GL20.glLinkProgram(prog);
      if (GL20.glGetProgrami(prog, 35714) == 0) {
         throw new IllegalStateException("marker program link failed: " + GL20.glGetProgramInfoLog(prog));
      } else {
         GL20.glDeleteShader(vertex);
         GL20.glDeleteShader(fragment);
         return prog;
      }
   }

   private static int compileShader(int type, String source) {
      int shader = GL20.glCreateShader(type);
      EffectShaders.setSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, 35713) == 0) {
         throw new IllegalStateException("marker shader compile failed: " + GL20.glGetShaderInfoLog(shader));
      } else {
         return shader;
      }
   }
}
