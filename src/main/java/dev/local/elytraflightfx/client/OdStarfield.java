package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Border jump background: replaces the sky (pixels at far-plane depth) with a procedural
 * starfield. Layered, direction based stars with colour variety (parallax comes for free because
 * they are a function of the view ray), a faint nebula, and radial streaks that grow with speed.
 * Drawn after OdDimFilter and before OdMeteorFx. Terrain is untouched.
 */
public final class OdStarfield {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final String VERTEX_SOURCE =
      "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = """
      #version 150

      in vec2 vUv;
      out vec4 fragColor;

      uniform vec3  uCamRight;
      uniform vec3  uCamUp;
      uniform vec3  uCamForward;
      uniform float uTan;
      uniform float uAspect;
      uniform float uTime;
      uniform float uAmount;
      uniform float uStreak;
      uniform vec3  uAxis;
      uniform sampler2D uDepthTex;
      uniform vec4  uDepthRect; // lower left and extent in the copied texture, normalized
      uniform float uPixelAngle;
      uniform mat3  uLayers[6];

      vec3 hash3(vec3 p) {
          p = vec3(dot(p, vec3(127.1, 311.7, 74.7)),
                   dot(p, vec3(269.5, 183.3, 246.1)),
                   dot(p, vec3(113.5, 271.9, 124.6)));
          return fract(sin(p) * 43758.5453);
      }

      float vnoise(vec3 x) {
          vec3 i = floor(x);
          vec3 f = fract(x);
          f = f * f * (3.0 - 2.0 * f);
          return mix(mix(mix(hash3(i).x, hash3(i + vec3(1, 0, 0)).x, f.x),
                         mix(hash3(i + vec3(0, 1, 0)).x, hash3(i + vec3(1, 1, 0)).x, f.x), f.y),
                     mix(mix(hash3(i + vec3(0, 0, 1)).x, hash3(i + vec3(1, 0, 1)).x, f.x),
                         mix(hash3(i + vec3(0, 1, 1)).x, hash3(i + vec3(1, 1, 1)).x, f.x), f.y), f.z);
      }

      float fbm(vec3 p) {
          float t = 0.0;
          float a = 0.5;
          for (int i = 0; i < 3; i++) {
              t += vnoise(p) * a;
              p *= 2.02;
              a *= 0.5;
          }
          return t;
      }

      vec3 starLayer(int layer, vec3 rd, vec3 axis, float scale, float density, float size, float seed) {
          mat3 basis = uLayers[layer];
          rd = basis * rd;
          axis = basis * axis;
          vec3 p = rd * scale + vec3(seed);
          vec3 id = floor(p);
          vec3 h = hash3(id);
          if (h.x > density) return vec3(0.0);
          vec3 h2 = hash3(id + 17.0);
          vec3 centre = id + 0.5 + (h2 - 0.5) * 0.60;
          vec3 d = p - centre;
          vec3 s = normalize(centre - vec3(seed));
          // Project the flight axis onto this star's tangent plane.
          vec3 radial = s * dot(s, axis) - axis;
          float offAxis = length(radial);
          vec3 g = radial / max(offAxis, 1.0e-5);
          float stretch = 1.0 + uStreak * 1.35 * offAxis;
          float a = dot(d, g);
          vec3 perp = d - a * g;
          float dist = sqrt(a * a / (stretch * stretch) + dot(perp, perp));
          float r = max(size * (0.45 + h.y), 1.0e-5);
          float pixel = min(0.16, scale * uPixelAngle * 0.54);
          float edge = sqrt(r*r + pixel*pixel);
          float core = (1.0 - smoothstep(0.0, edge, dist)) * (r*r / (edge*edge));
          float glow = exp(-dist / r * 2.2) * 0.30;
          float tw = 0.80 + 0.20 * sin(uTime * (2.0 + h.z * 6.0) + h.z * 40.0);
          vec3 c = vec3(0.76, 0.84, 1.0);
          c = mix(c, vec3(1.0, 0.85, 0.70), step(0.78, h2.x));
          c = mix(c, vec3(1.0, 0.66, 0.94), step(0.90, h2.y));
          c = mix(c, vec3(0.65, 1.0, 0.96), step(0.95, h2.z));
          float rim = 1.0 - smoothstep(0.16, 0.20, length(d));
          return c * (core + glow) * rim * tw * (0.68 + 1.5*h.y) / sqrt(stretch);
      }

      void main() {
          vec2 depthUv = uDepthRect.xy + vUv * uDepthRect.zw;
          float sd = texture(uDepthTex, depthUv).r;
          if (!(sd >= 0.99999)) discard;

          vec2 ndc = vUv * 2.0 - 1.0;
          vec3 rd = normalize(uCamForward + uCamRight * (ndc.x * uTan * uAspect)
                                         + uCamUp * (ndc.y * uTan));
          vec3 axis = normalize(uAxis);
          float n1 = fbm(rd * 2.3 + vec3(0.0, uTime * 0.012, 0.0));
          float n2 = fbm(rd * 5.1 + vec3(7.3, 1.7, uTime * 0.016));
          float band = abs(dot(rd, normalize(vec3(-0.38, 0.83, 0.21))) + (n2 - 0.44) * 0.55);
          float cloud = smoothstep(0.25, 0.74, n1) * (0.22 + 0.78 * exp(-band*band*9.0));
          vec3 col = vec3(0.007, 0.005, 0.019);
          col += mix(vec3(0.085, 0.096, 0.22), vec3(0.25, 0.094, 0.28), n2) * cloud * 0.46;
          col += starLayer(0,rd,axis, 16.0,0.20,0.047,  0.0) * vec3(1.12,1.05,1.00);
          col += starLayer(1,rd,axis, 34.0,0.27,0.064, 31.0) * vec3(0.91,0.99,1.04);
          col += starLayer(2,rd,axis, 51.0,0.32,0.072, 49.0) * vec3(0.96,0.82,0.98);
          col += starLayer(3,rd,axis, 70.0,0.36,0.081, 67.0) * vec3(0.73,0.82,0.90);
          col += starLayer(4,rd,axis,101.0,0.40,0.094, 89.0) * vec3(0.78,0.67,0.84);
          col += starLayer(5,rd,axis,140.0,0.44,0.105,113.0) * vec3(0.55,0.60,0.72);
          fragColor = vec4(clamp(col, 0.0, 1.0), clamp(uAmount, 0.0, 1.0));
      }
      """;

   private record Pipeline(int program, int vao, int right, int up, int forward, int tan,
      int aspect, int time, int amount, int streak, int axis, int depth, int rect, int pixel, int layers) {}

   private static Pipeline pipeline;
   private static boolean failed;
   private static float level;
   private static Vec3 lastAxis;
   private static long nextDepthWarning;
   private static final int[] viewport = new int[4];
   private static final float[] matrices = new float[6 * 9];
   private static final Matrix3f rotation = new Matrix3f();
   private static final Vector3f[] axes = {
      new Vector3f(1, 2,-1).normalize(), new Vector3f(-3,1, 2).normalize(),
      new Vector3f(2,-1, 4).normalize(), new Vector3f(1, 3, 1).normalize(),
      new Vector3f(3, 1,-2).normalize(), new Vector3f(-2,4, 3).normalize()
   };
   private static final float[] angles = {0.24F, 1.19F, 2.37F, -0.82F, 0.64F, -1.77F};
   private static final float[] rates = {0.006F,-0.004F,0.003F,-0.002F,0.0014F,-0.0009F};

   private OdStarfield() {}

   private static void compile(int shader, String stage, String source) {
      if (shader == 0) throw new IllegalStateException("od starfield shader allocation: " + stage);
      EffectShaders.setSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
         throw new IllegalStateException("od starfield shader " + stage + ": " + GL20.glGetShaderInfoLog(shader));
      }
   }

   private static int uniform(int p, String name) {
      int location = GL20.glGetUniformLocation(p, name);
      if (location < 0) throw new IllegalStateException("Missing od starfield uniform " + name);
      return location;
   }

   private static boolean ensure() {
      if (failed) return false;
      if (pipeline != null) return true;
      int vs = 0, fs = 0, p = 0, vao = 0;
      try {
         vs = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
         compile(vs, "vertex", VERTEX_SOURCE);
         fs = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
         compile(fs, "fragment", FRAGMENT_SOURCE);
         p = GL20.glCreateProgram();
         if (p == 0) throw new IllegalStateException("od starfield program allocation failed");
         GL20.glAttachShader(p, vs);
         GL20.glAttachShader(p, fs);
         GL20.glLinkProgram(p);
         if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("od starfield link: " + GL20.glGetProgramInfoLog(p));
         }
         GL20.glDetachShader(p, vs);
         GL20.glDetachShader(p, fs);
         vao = GL30.glGenVertexArrays();
         if (vao == 0) throw new IllegalStateException("od starfield VAO allocation failed");
         pipeline = new Pipeline(p, vao, uniform(p,"uCamRight"), uniform(p,"uCamUp"), uniform(p,"uCamForward"),
            uniform(p,"uTan"), uniform(p,"uAspect"), uniform(p,"uTime"), uniform(p,"uAmount"),
            uniform(p,"uStreak"), uniform(p,"uAxis"), uniform(p,"uDepthTex"), uniform(p,"uDepthRect"),
            uniform(p,"uPixelAngle"), uniform(p,"uLayers[0]"));
         LOG.info("[projectmach] od starfield compiled (program {})", p);
         return true;
      } catch (Throwable error) {
         failed = true;
         pipeline = null;
         LOG.error("[projectmach] od starfield init failed; skipping until resource reload", error);
         return false;
      } finally {
         if (pipeline == null) {
            if (vao != 0) GL30.glDeleteVertexArrays(vao);
            if (p != 0) GL20.glDeleteProgram(p);
         }
         if (vs != 0) GL20.glDeleteShader(vs);
         if (fs != 0) GL20.glDeleteShader(fs);
      }
   }

   static void reload() {
      if (!RenderSystem.isOnRenderThread()) {
         RenderSystem.recordRenderCall(OdStarfield::reload);
         return;
      }
      Pipeline old = pipeline;
      pipeline = null;
      failed = false;
      nextDepthWarning = 0;
      if (old != null) {
         GL30.glDeleteVertexArrays(old.vao);
         GL20.glDeleteProgram(old.program);
      }
   }

   static void resetFade() {
      level = 0.0F;
      lastAxis = null;
   }

   static boolean needsFrame() {
      return level > 0.0F || BorderDash.isActive();
   }

   static void renderBackgroundOnly(Minecraft mc, RenderLevelStageEvent event, float time, float dt) {
      Vec3 motion = mc.player.getDeltaMovement();
      Vec3 axis = lastAxis;
      if (motion.lengthSqr() >= 0.25) axis = EffectAnchor.axis(mc.player, motion);
      render(mc, event, axis, time, dt);
   }

   private static void skipped(String reason, int texture, int draw, RenderTarget main) {
      long now = System.nanoTime();
      if (nextDepthWarning == 0 || now >= nextDepthWarning) {
         nextDepthWarning = now + 10000000000L;
         LOG.warn("[projectmach] od starfield skipped: {} draw={} main={} texture={} viewport={},{},{}x{}",
            reason, draw, main.frameBufferId, texture, viewport[0], viewport[1], viewport[2], viewport[3]);
      }
   }

   private static boolean validView(RenderTarget main, int draw, int tex, int width, int height) {
      int x = viewport[0], y = viewport[1], w = viewport[2], h = viewport[3];
      if (tex <= 0 || draw <= 0 || draw != main.frameBufferId || !main.useDepth
          || !ContrailRenderer.matchesSkyDepth(tex, draw, viewport)
          || x < 0 || y < 0 || w <= 0 || h <= 0
          || x > Math.min(main.viewWidth, Math.min(width, main.width)) - w
          || y > Math.min(main.viewHeight, Math.min(height, main.height)) - h) return false;
      int attachment = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER,
         GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
      return attachment > 0 && attachment != tex && attachment == main.getDepthTextureId()
         && GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER,
            GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) == GL11.GL_TEXTURE;
   }

   public static void render(Minecraft mc, RenderLevelStageEvent event, Vec3 axis, float time, float dt) {
      float target = BorderDash.isActive() ? 1.0F : 0.0F;
      level += (target - level) * Math.min(1.0F, dt * (target > level ? 6.0F : 3.0F));
      if (target == 0.0F && level < 0.004F) {
         resetFade();
         return;
      }
      if (mc == null || mc.player == null || axis == null || !(axis.lengthSqr() > 1.0E-10)
         || !Double.isFinite(axis.lengthSqr()) || !Float.isFinite(time)) return;
      lastAxis = axis.normalize();
      if (!ensure()) return;
      Pipeline p = pipeline;
      int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
      int prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      int prevActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
      boolean blendOn = GL11.glIsEnabled(GL11.GL_BLEND);
      boolean depthOn = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
      boolean cullOn = GL11.glIsEnabled(GL11.GL_CULL_FACE);
      boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
      int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
      int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
      int srcA = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
      int dstA = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
      int prevTex1 = -1;
      try {
         GL13.glActiveTexture(GL13.GL_TEXTURE1);
         prevTex1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         int depthTex = ContrailRenderer.requestEffectSceneDepth(mc);
         int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
         GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
         RenderTarget main = mc.getMainRenderTarget();
         int dw = ContrailRenderer.effectDepthWidth();
         int dh = ContrailRenderer.effectDepthHeight();
         if (!validView(main, draw, depthTex, dw, dh)) {
            skipped("unavailable or unmatched scene depth", depthTex, draw, main);
            return;
         }
         var projection = event.getProjectionMatrix();
         float m00 = projection.m00(), m11 = projection.m11();
         float aspect = Math.abs(m11 / m00);
         float tanHalf = 1.0F / m11;
         Matrix3f inverseView = new Matrix3f(event.getModelViewMatrix()).invert();
         if (!projection.isFinite() || !inverseView.isFinite() || !Float.isFinite(aspect)
            || !Float.isFinite(tanHalf) || m00 <= 1.0E-5F || m11 <= 1.0E-5F
            || Math.abs(projection.m23() + 1.0F) > 0.0001F || Math.abs(projection.m33()) > 0.0001F
            || Math.abs(projection.m20()) > 0.0001F || Math.abs(projection.m21()) > 0.0001F) {
            skipped("unsupported projection or view", depthTex, draw, main);
            return;
         }
         Vector3f fwd = inverseView.transform(new Vector3f(0,0,-1)).normalize();
         Vector3f up = inverseView.transform(new Vector3f(0,1,0)).normalize();
         Vector3f right = inverseView.transform(new Vector3f(1,0,0)).normalize();
         float mach = (float)(mc.player.getDeltaMovement().length() / 17.15);
         float streak = Math.max(0.0F, Math.min(1.0F, (mach - 2.0F) / 28.0F));

         GL20.glUseProgram(p.program);
         GL20.glUniform3f(p.right, right.x(), right.y(), right.z());
         GL20.glUniform3f(p.up, up.x(), up.y(), up.z());
         GL20.glUniform3f(p.forward, fwd.x(), fwd.y(), fwd.z());
         GL20.glUniform1f(p.tan, tanHalf);
         GL20.glUniform1f(p.aspect, aspect);
         GL20.glUniform1f(p.time, time);
         GL20.glUniform1f(p.amount, level);
         GL20.glUniform1f(p.streak, streak);
         GL20.glUniform3f(p.axis, (float)lastAxis.x, (float)lastAxis.y, (float)lastAxis.z);
         // The shared blit preserves framebuffer coordinates, including a nonzero viewport origin.
         GL20.glUniform4f(p.rect, (float)viewport[0]/dw, (float)viewport[1]/dh,
            (float)viewport[2]/dw, (float)viewport[3]/dh);
         GL20.glUniform1f(p.pixel, 2.0F * tanHalf / viewport[3]);
         for (int i = 0; i < axes.length; i++) {
            rotation.rotation(angles[i] + rates[i] * time, axes[i]).get(matrices, i * 9);
         }
         GL20.glUniformMatrix3fv(p.layers, false, matrices);
         GL20.glUniform1i(p.depth, 1);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTex);
         GL11.glDisable(GL11.GL_DEPTH_TEST);
         GL11.glDisable(GL11.GL_CULL_FACE);
         GL11.glDepthMask(false);
         GL11.glEnable(GL11.GL_BLEND);
         GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
         GL30.glBindVertexArray(p.vao);
         GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
      } catch (Throwable error) {
         failed = true;
         LOG.error("[projectmach] od starfield draw failed; skipping until resource reload", error);
      } finally {
         GL30.glBindVertexArray(prevVao);
         GL13.glActiveTexture(GL13.GL_TEXTURE1);
         if (prevTex1 >= 0) GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex1);
         GL13.glActiveTexture(prevActive);
         GL20.glUseProgram(prevProgram);
         GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcA, dstA);
         if (!blendOn) GL11.glDisable(GL11.GL_BLEND);
         GL11.glDepthMask(depthMask);
         if (depthOn) GL11.glEnable(GL11.GL_DEPTH_TEST);
         if (cullOn) GL11.glEnable(GL11.GL_CULL_FACE);
      }
   }
}
