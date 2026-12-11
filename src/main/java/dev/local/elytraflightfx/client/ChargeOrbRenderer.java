package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ChargeOrbRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final int MAX_ORBS = 12;
   private static final int MAX_TOTAL = 24;
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform int   uCount;\nuniform vec4  uOrb[24];\nuniform float uAlpha[24];\n\n// ---- GPU occlusion: the observer's scene depth copy of this frame ----\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uProj22;\nuniform float uProj32;\n\nin vec2 vUv;\nout vec4 fragColor;\n\n// Camera axis distance of the opaque surface already at this pixel (1e30 = sky / no depth copy).\nfloat sceneViewDepth() {\n    if (uUseDepth == 0) return 1.0e30;\n    float sampleD = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n    if (sampleD >= 0.99999) return 1.0e30;\n    float zNdc = sampleD * 2.0 - 1.0;\n    float denom = zNdc + uProj22;\n    if (abs(denom) < 1.0e-5) return 1.0e30;\n    return uProj32 / denom;\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rayDir = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < 24; i++) {\n        if (i >= uCount) break;\n\n        vec3 centre = uOrb[i].xyz;\n        float radius = uOrb[i].w;\n        if (radius <= 0.001) continue;\n\n        vec3 oc = uCamPos - centre;\n        float b = dot(oc, rayDir);\n        float c = dot(oc, oc) - radius * radius;\n        float disc = b * b - c;\n        if (disc < 0.0) continue;\n\n        float sq = sqrt(disc);\n        float t = -b - sq;\n        if (t < 0.0) t = -b + sq;\n        if (t < 0.0) continue;\n\n        // Occluded by the terrain / blocks / aircraft body the observer already sees at this pixel.\n        float scene = sceneViewDepth();\n        if (scene < 1.0e29) {\n            float viewDepth = t * max(dot(rayDir, uCamForward), 1.0e-3);\n            if (viewDepth > scene + 0.30 + 0.0020 * scene) continue;\n        }\n\n        vec3 hit = uCamPos + rayDir * t;\n        vec3 normal = normalize(hit - centre);\n        // Fresnel: edge on to the view the sphere glows, straight through it stays clear. The\n        // exponent is deliberately low so the bright rim is wide - these orbs have to read as\n        // light shells closing in, not as blue marbles.\n        float fresnel = 1.0 - abs(dot(normal, rayDir));\n        float rim = pow(fresnel, 0.80);\n\n        float intensity = uAlpha[i] * (0.10 + 0.90 * rim);\n        if (intensity <= 0.002) continue;\n\n        // Blue shell with a white hot rim.\n        vec3 colour = mix(vec3(0.14, 0.40, 1.0), vec3(0.86, 0.95, 1.0), rim);\n        accum += colour * intensity;\n    }\n\n    fragColor = vec4(accum, 1.0);\n}\n";
   private static int program = -1;
   private static int vao = -1;
   private static int uCamPos = -1;
   private static int uCamRight = -1;
   private static int uCamUp = -1;
   private static int uCamForward = -1;
   private static int uTanHalfFov = -1;
   private static int uAspect = -1;
   private static int uCount = -1;
   private static int uOrb = -1;
   private static int uAlpha = -1;
   private static int uDepthTex = -1;
   private static int uUseDepth = -1;
   private static int uScreen = -1;
   private static int uProj22 = -1;
   private static int uProj32 = -1;
   private static boolean failed;
   private static final List<ChargeOrbRenderer.Orb> ORBS = new ArrayList<>();
   private static final Map<Integer, List<ChargeOrbRenderer.Orb>> REMOTE = new HashMap<>();

   public static void spawn(Vec3 offset, float durationSeconds, float startRadius, float strength) {
      ORBS.add(new ChargeOrbRenderer.Orb(offset, System.nanoTime(), Math.max(0.04F, durationSeconds), startRadius, strength));

      while (ORBS.size() > 12) {
         ORBS.remove(0);
      }
   }

   public static void reset() {
      ORBS.clear();
      REMOTE.clear();
   }

   public static void spawnRemote(int ownerId, float durationSeconds, float startRadius, float strength) {
      List<ChargeOrbRenderer.Orb> list = REMOTE.computeIfAbsent(ownerId, key -> new ArrayList<>());
      list.add(new ChargeOrbRenderer.Orb(Vec3.ZERO, System.nanoTime(), Math.max(0.04F, durationSeconds), startRadius, strength));

      while (list.size() > 12) {
         list.remove(0);
      }
   }

   public static void resetRemote(int ownerId) {
      REMOTE.remove(ownerId);
   }

   public static void resetRemoteAll() {
      REMOTE.clear();
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         if (event.getStage() == Stage.AFTER_LEVEL) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player != null && mc.level != null) {
               long nowNanos = System.nanoTime();
               ORBS.removeIf(orb -> (nowNanos - orb.bornNanos) / 1.0E9 > orb.duration);
               boolean anyRemote = false;

               for (List<ChargeOrbRenderer.Orb> list : REMOTE.values()) {
                  list.removeIf(orb -> (nowNanos - orb.bornNanos) / 1.0E9 > orb.duration);
                  if (!list.isEmpty()) {
                     anyRemote = true;
                  }
               }

               if (!ORBS.isEmpty() || anyRemote) {
                  if (mc.screen == null || EffectEditMode.isActive()) {
                     RenderSystem.assertOnRenderThread();
                     if (ensure()) {
                        Vec3 body = EffectAnchor.chargeAnchor(player, event.getPartialTick().getGameTimeDeltaPartialTick(false));
                        EffectProbe.recordWorld("充能球", body, null);
                        Camera camera = mc.gameRenderer.getMainCamera();
                        Vec3 camPos = camera.getPosition();
                        int count = Math.min(ORBS.size(), 24);
                        float[] orbs = new float[96];
                        float[] alphas = new float[24];

                        for (int i = 0; i < count; i++) {
                           ChargeOrbRenderer.Orb orb = ORBS.get(i);
                           double age = (nowNanos - orb.bornNanos) / 1.0E9;
                           float progress = (float)Math.min(1.0, age / orb.duration);
                           Vec3 centre = body.add(EffectAnchor.modelLocal(player, orb.offset.x, orb.offset.y, orb.offset.z));
                           float radius = orb.startRadius * (1.0F - progress * progress);
                           float fadeOut = progress > 0.85F ? Math.max(0.0F, (1.0F - progress) / 0.15F) : 1.0F;
                           alphas[i] = orb.strength * (0.35F + 0.65F * progress) * fadeOut;
                           orbs[i * 4] = (float)(centre.x - camPos.x);
                           orbs[i * 4 + 1] = (float)(centre.y - camPos.y);
                           orbs[i * 4 + 2] = (float)(centre.z - camPos.z);
                           orbs[i * 4 + 3] = radius;
                        }

                        for (Entry<Integer, List<ChargeOrbRenderer.Orb>> entry : REMOTE.entrySet()) {
                           if (count >= 24) {
                              break;
                           }

                           Vec3 anchor = ContrailRenderer.remoteChargeAnchor(entry.getKey(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
                           if (anchor != null && !ContrailRenderer.lineOfSightBlocked(mc, camPos, anchor)) {
                              double camDistance = anchor.distanceTo(camPos);
                              if (!(camDistance > 100000.0)) {
                                 double reference = Math.max(2.0, (double)ContrailRenderer.remoteOdCamDist(entry.getKey()));
                                 float gain = (float)Math.max(1.0, Math.min(10.0, camDistance / reference));

                                 for (ChargeOrbRenderer.Orb orb : entry.getValue()) {
                                    if (count >= 24) {
                                       break;
                                    }

                                    double age = (nowNanos - orb.bornNanos) / 1.0E9;
                                    float progress = (float)Math.min(1.0, age / orb.duration);
                                    float radius = orb.startRadius * (1.0F - progress * progress) * gain;
                                    float fadeOut = progress > 0.85F ? Math.max(0.0F, (1.0F - progress) / 0.15F) : 1.0F;
                                    alphas[count] = orb.strength * (0.35F + 0.65F * progress) * fadeOut;
                                    orbs[count * 4] = (float)(anchor.x - camPos.x);
                                    orbs[count * 4 + 1] = (float)(anchor.y - camPos.y);
                                    orbs[count * 4 + 2] = (float)(anchor.z - camPos.z);
                                    orbs[count * 4 + 3] = radius;
                                    count++;
                                 }
                              }
                           }
                        }

                        if (count != 0) {
                           int previousProgram = GL11.glGetInteger(35725);
                           boolean depthWasEnabled = GL11.glIsEnabled(2929);
                           boolean blendWasEnabled = GL11.glIsEnabled(3042);
                           boolean cullWasEnabled = GL11.glIsEnabled(2884);
                           int sceneDepth = ContrailRenderer.requestEffectSceneDepth(mc);
                           int sceneW = ContrailRenderer.effectDepthWidth();
                           int sceneH = ContrailRenderer.effectDepthHeight();
                           int previousActiveTexture = GL11.glGetInteger(34016);
                           GL13.glActiveTexture(33985);
                           int previousTexture1 = GL11.glGetInteger(32873);
                           GL13.glActiveTexture(previousActiveTexture);
                           GL11.glDisable(2929);
                           GL11.glDisable(2884);
                           GL11.glEnable(3042);
                           GL11.glBlendFunc(1, 1);
                           GL20.glUseProgram(program);
                           GL30.glBindVertexArray(vao);
                           GL20.glUniform3f(uCamPos, 0.0F, 0.0F, 0.0F);
                           GL20.glUniform1i(uCount, count);
                           GL20.glUniform4fv(uOrb, orbs);
                           GL20.glUniform1fv(uAlpha, alphas);
                           RawMeteorRenderer.uploadCameraBasis(camera, mc, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect);
                           GL20.glUniform1i(uUseDepth, sceneDepth > 0 ? 1 : 0);
                           GL20.glUniform1i(uDepthTex, 1);
                           GL20.glUniform2f(uScreen, sceneW, sceneH);
                           Matrix4f projection = RenderSystem.getProjectionMatrix();
                           GL20.glUniform1f(uProj22, projection.m22());
                           GL20.glUniform1f(uProj32, projection.m32());
                           GL13.glActiveTexture(33985);
                           GL11.glBindTexture(3553, sceneDepth > 0 ? sceneDepth : 0);
                           GL13.glActiveTexture(33984);
                           GL11.glDrawArrays(4, 0, 3);
                           GL13.glActiveTexture(33985);
                           GL11.glBindTexture(3553, previousTexture1);
                           GL13.glActiveTexture(previousActiveTexture);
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
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean ensure() {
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
               "#version 150\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform int   uCount;\nuniform vec4  uOrb[24];\nuniform float uAlpha[24];\n\n// ---- GPU occlusion: the observer's scene depth copy of this frame ----\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uProj22;\nuniform float uProj32;\n\nin vec2 vUv;\nout vec4 fragColor;\n\n// Camera axis distance of the opaque surface already at this pixel (1e30 = sky / no depth copy).\nfloat sceneViewDepth() {\n    if (uUseDepth == 0) return 1.0e30;\n    float sampleD = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n    if (sampleD >= 0.99999) return 1.0e30;\n    float zNdc = sampleD * 2.0 - 1.0;\n    float denom = zNdc + uProj22;\n    if (abs(denom) < 1.0e-5) return 1.0e30;\n    return uProj32 / denom;\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rayDir = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < 24; i++) {\n        if (i >= uCount) break;\n\n        vec3 centre = uOrb[i].xyz;\n        float radius = uOrb[i].w;\n        if (radius <= 0.001) continue;\n\n        vec3 oc = uCamPos - centre;\n        float b = dot(oc, rayDir);\n        float c = dot(oc, oc) - radius * radius;\n        float disc = b * b - c;\n        if (disc < 0.0) continue;\n\n        float sq = sqrt(disc);\n        float t = -b - sq;\n        if (t < 0.0) t = -b + sq;\n        if (t < 0.0) continue;\n\n        // Occluded by the terrain / blocks / aircraft body the observer already sees at this pixel.\n        float scene = sceneViewDepth();\n        if (scene < 1.0e29) {\n            float viewDepth = t * max(dot(rayDir, uCamForward), 1.0e-3);\n            if (viewDepth > scene + 0.30 + 0.0020 * scene) continue;\n        }\n\n        vec3 hit = uCamPos + rayDir * t;\n        vec3 normal = normalize(hit - centre);\n        // Fresnel: edge on to the view the sphere glows, straight through it stays clear. The\n        // exponent is deliberately low so the bright rim is wide - these orbs have to read as\n        // light shells closing in, not as blue marbles.\n        float fresnel = 1.0 - abs(dot(normal, rayDir));\n        float rim = pow(fresnel, 0.80);\n\n        float intensity = uAlpha[i] * (0.10 + 0.90 * rim);\n        if (intensity <= 0.002) continue;\n\n        // Blue shell with a white hot rim.\n        vec3 colour = mix(vec3(0.14, 0.40, 1.0), vec3(0.86, 0.95, 1.0), rim);\n        accum += colour * intensity;\n    }\n\n    fragColor = vec4(accum, 1.0);\n}\n"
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
               uOrb = GL20.glGetUniformLocation(program, "uOrb");
               uAlpha = GL20.glGetUniformLocation(program, "uAlpha");
               uDepthTex = GL20.glGetUniformLocation(program, "uDepthTex");
               uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
               uScreen = GL20.glGetUniformLocation(program, "uScreen");
               uProj22 = GL20.glGetUniformLocation(program, "uProj22");
               uProj32 = GL20.glGetUniformLocation(program, "uProj32");
               vao = GL30.glGenVertexArrays();
               GL30.glBindVertexArray(vao);
               GL30.glBindVertexArray(0);
               LOG.info("[projectmach] charge orb shader compiled (program {})", program);
               return true;
            }
         } catch (Throwable var2) {
            failed = true;
            LOG.error("[projectmach] charge orb shader failed", var2);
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

   private static final class Orb {
      final Vec3 offset;
      final long bornNanos;
      final float duration;
      final float startRadius;
      final float strength;

      Orb(Vec3 offset, long bornNanos, float duration, float startRadius, float strength) {
         this.offset = offset;
         this.bornNanos = bornNanos;
         this.duration = duration;
         this.startRadius = startRadius;
         this.strength = strength;
      }
   }
}
