package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RawShockwaveRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final int MAX_SHOCKS = 16;
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform int   uCount;\nuniform vec3  uOrigin[16];\nuniform vec3  uAxis[16];\nuniform float uRadius[16];\nuniform float uAlpha[16];\n\nin vec2 vUv;\nout vec4 fragColor;\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rayDir = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < 16; i++) {\n        if (i >= uCount) break;\n\n        // Plane through the boom point, perpendicular to the view direction at the moment\n        // the boom happened. That is what the reference data shows: the disks are spawned\n        // ahead of the player, oriented by the spawn view, and left in place.\n        vec3 normal = uAxis[i];\n        float denom = dot(rayDir, normal);\n        if (abs(denom) < 1e-4) continue;\n\n        float t = dot(uOrigin[i] - uCamPos, normal) / denom;\n        if (t <= 0.0) continue;\n\n        vec3 hit = uCamPos + rayDir * t;\n        float dist = length(hit - uOrigin[i]);\n        float edge = abs(dist - uRadius[i]);\n\n        // Pixel-sized antialiasing: the ring stays hairline sharp far away instead of\n        // smearing into a soft band.\n        float aa = max(fwidth(dist) * 1.2, 0.01);\n        float coreWidth = max(uRadius[i] * 0.016, 0.045);\n        float core = 1.0 - smoothstep(coreWidth, coreWidth + aa * 2.0, edge);\n\n        // A wider, much fainter halo for the pressure wave around the thin ring.\n        float halo = exp(-edge / (coreWidth * 7.0)) * 0.20;\n\n        float intensity = (core + halo) * uAlpha[i];\n        if (intensity <= 0.002) continue;\n\n        // Slight blue shift at the rim, white-hot on the core.\n        vec3 colour = mix(vec3(0.62, 0.78, 1.0), vec3(1.0, 1.0, 0.98), core);\n        accum += colour * intensity;\n    }\n\n    fragColor = vec4(accum, 1.0);\n}\n";
   private static int program = -1;
   private static int vao = -1;
   private static int uCamPos = -1;
   private static int uCamRight = -1;
   private static int uCamUp = -1;
   private static int uCamForward = -1;
   private static int uTanHalfFov = -1;
   private static int uAspect = -1;
   private static int uCount = -1;
   private static int uOrigin = -1;
   private static int uAxis = -1;
   private static int uRadius = -1;
   private static int uAlpha = -1;
   private static boolean failed;
   private static final List<RawShockwaveRenderer.Shock> SHOCKS = new ArrayList<>();

   public static void warmUp() {
      if (program == -1 && !failed) {
         ensureInitialized();
      }
   }

   public static boolean available() {
      return program != -1 && !failed;
   }

   public static void trigger(Vec3 origin, Vec3 axis, double speed, double maxRadius, float strength) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         SHOCKS.add(new RawShockwaveRenderer.Shock(origin, axis, System.nanoTime(), speed, maxRadius, strength));

         while (SHOCKS.size() > 16) {
            SHOCKS.remove(0);
         }
      }
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         if (event.getStage() == Stage.AFTER_LEVEL) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               long nowNanos = System.nanoTime();
               SHOCKS.removeIf(shock -> {
                  double age = (nowNanos - shock.bornNanos) / 1.0E9;
                  double lifex = shock.maxRadius / shock.speed;
                  return age > lifex || age > 5.5;
               });
               if (!SHOCKS.isEmpty() && (mc.screen == null || EffectEditMode.isActive())) {
                  double now = nowNanos / 1.0E9;
                  RenderSystem.assertOnRenderThread();
                  if (ensureInitialized()) {
                     Camera camera = mc.gameRenderer.getMainCamera();
                     Vec3 camPos = camera.getPosition();
                     int count = Math.min(SHOCKS.size(), 16);
                     float[] origins = new float[count * 3];
                     float[] axes = new float[count * 3];
                     float[] radii = new float[count];
                     float[] alphas = new float[count];
                     if (mc.player != null) {
                        mc.player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)).add(0.0, 0.35, 0.0);
                     }

                     Vec3 travel = mc.player == null ? new Vec3(0.0, 0.0, 1.0) : mc.player.getDeltaMovement();
                     Vec3 axisNow = travel.length() > 0.05 ? travel.normalize() : new Vec3(0.0, 0.0, 1.0);
                     if (!SHOCKS.isEmpty()) {
                        EffectProbe.recordWorld("冲击波", SHOCKS.get(SHOCKS.size() - 1).origin, axisNow);
                     }

                     for (int i = 0; i < count; i++) {
                        RawShockwaveRenderer.Shock shock = SHOCKS.get(SHOCKS.size() - count + i);
                        double ageSeconds = now - shock.bornNanos / 1.0E9;
                        radii[i] = (float)Math.min(shock.maxRadius, ageSeconds * shock.speed);
                        float life = (float)Math.min(1.0, ageSeconds / (shock.maxRadius / shock.speed));
                        alphas[i] = shock.strength * (1.0F - life) * (1.0F - life);
                        origins[i * 3] = (float)(shock.origin.x - camPos.x);
                        origins[i * 3 + 1] = (float)(shock.origin.y - camPos.y);
                        origins[i * 3 + 2] = (float)(shock.origin.z - camPos.z);
                        axes[i * 3] = (float)shock.axis.x;
                        axes[i * 3 + 1] = (float)shock.axis.y;
                        axes[i * 3 + 2] = (float)shock.axis.z;
                     }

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
                     GL20.glUniform3f(uCamPos, 0.0F, 0.0F, 0.0F);
                     GL20.glUniform1i(uCount, count);
                     GL20.glUniform3fv(uOrigin, origins);
                     GL20.glUniform3fv(uAxis, axes);
                     GL20.glUniform1fv(uRadius, radii);
                     GL20.glUniform1fv(uAlpha, alphas);
                     RawMeteorRenderer.uploadCameraBasis(camera, mc, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect);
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
               "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n"
            );
            int fragment = compile(
               35632,
               "#version 150\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform int   uCount;\nuniform vec3  uOrigin[16];\nuniform vec3  uAxis[16];\nuniform float uRadius[16];\nuniform float uAlpha[16];\n\nin vec2 vUv;\nout vec4 fragColor;\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rayDir = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < 16; i++) {\n        if (i >= uCount) break;\n\n        // Plane through the boom point, perpendicular to the view direction at the moment\n        // the boom happened. That is what the reference data shows: the disks are spawned\n        // ahead of the player, oriented by the spawn view, and left in place.\n        vec3 normal = uAxis[i];\n        float denom = dot(rayDir, normal);\n        if (abs(denom) < 1e-4) continue;\n\n        float t = dot(uOrigin[i] - uCamPos, normal) / denom;\n        if (t <= 0.0) continue;\n\n        vec3 hit = uCamPos + rayDir * t;\n        float dist = length(hit - uOrigin[i]);\n        float edge = abs(dist - uRadius[i]);\n\n        // Pixel-sized antialiasing: the ring stays hairline sharp far away instead of\n        // smearing into a soft band.\n        float aa = max(fwidth(dist) * 1.2, 0.01);\n        float coreWidth = max(uRadius[i] * 0.016, 0.045);\n        float core = 1.0 - smoothstep(coreWidth, coreWidth + aa * 2.0, edge);\n\n        // A wider, much fainter halo for the pressure wave around the thin ring.\n        float halo = exp(-edge / (coreWidth * 7.0)) * 0.20;\n\n        float intensity = (core + halo) * uAlpha[i];\n        if (intensity <= 0.002) continue;\n\n        // Slight blue shift at the rim, white-hot on the core.\n        vec3 colour = mix(vec3(0.62, 0.78, 1.0), vec3(1.0, 1.0, 0.98), core);\n        accum += colour * intensity;\n    }\n\n    fragColor = vec4(accum, 1.0);\n}\n"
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
               uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
               uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
               uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
               uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
               uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
               uAspect = GL20.glGetUniformLocation(program, "uAspect");
               uCount = GL20.glGetUniformLocation(program, "uCount");
               uOrigin = GL20.glGetUniformLocation(program, "uOrigin");
               uAxis = GL20.glGetUniformLocation(program, "uAxis");
               uRadius = GL20.glGetUniformLocation(program, "uRadius");
               uAlpha = GL20.glGetUniformLocation(program, "uAlpha");
               vao = GL30.glGenVertexArrays();
               GL30.glBindVertexArray(vao);
               GL30.glBindVertexArray(0);
               LOG.info("[projectmach] mach ring shader compiled (program {})", program);
               return true;
            }
         } catch (Throwable var2) {
            failed = true;
            LOG.error("[projectmach] mach ring shader failed", var2);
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

   private static final class Shock {
      final Vec3 origin;
      final Vec3 axis;
      final long bornNanos;
      final double speed;
      final double maxRadius;
      final float strength;

      Shock(Vec3 origin, Vec3 axis, long bornNanos, double speed, double maxRadius, float strength) {
         this.origin = origin;
         this.axis = axis;
         this.bornNanos = bornNanos;
         this.speed = speed;
         this.maxRadius = maxRadius;
         this.strength = strength;
      }
   }
}
