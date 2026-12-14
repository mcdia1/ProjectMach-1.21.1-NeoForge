package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.client.compat.IrisCompat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RemoteFxRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final double MAX_EFFECT_DISTANCE = 500000.0;
   private static final double NEAR_EFFECT_DISTANCE = 320.0;
   private static final double REAL_DISTANCE = 320.0;
   private static final int MAX_REMOTES = 8;
   private static final int MAX_VAPOURS = 12;
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform float uTime;\nuniform int   uCount;\nuniform vec3  uOrigin[8];\nuniform vec3  uAxis[8];\nuniform vec3  uCenter[8];\nuniform float uLen[8];\nuniform float uRadius[8];\nuniform float uIntensity[8];\nuniform float uBurn[8];\nuniform int   uVapCount;\nuniform vec3  uVapPos[8];\nuniform float uVapRadius[8];\nuniform float uVapAlpha[8];\nuniform int   uStarCount;\nuniform vec2  uStarPos[8];\nuniform float uStarSize[8];\nuniform float uStarAlpha[8];\nuniform float uStarDepth[8];\n\n// ---- observer side GPU occlusion: the scene depth copy of this frame ----\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uProj22;\nuniform float uProj32;\n\nin vec2 vUv;\nout vec4 fragColor;\n\n// Camera axis distance of the opaque surface the observer already sees at this pixel. 1e30 when the\n// pixel is sky or there is no readable depth copy, i.e. when nothing occludes the effect there.\nfloat sceneViewDepth() {\n    if (uUseDepth == 0) return 1.0e30;\n    float sampleD = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n    if (sampleD >= 0.99999) return 1.0e30;\n    float zNdc = sampleD * 2.0 - 1.0;\n    float denom = zNdc + uProj22;\n    if (abs(denom) < 1.0e-5) return 1.0e30;\n    return uProj32 / denom;\n}\n\n// True when a surface the observer already sees is closer than this point of the effect along the view\n// axis: the terrain / blocks / remote body hides it.\nbool hiddenBehindScene(float rayDistance, vec3 rd) {\n    float scene = sceneViewDepth();\n    if (scene >= 1.0e29) return false;\n    float viewDepth = rayDistance * max(dot(rd, uCamForward), 1.0e-3);\n    return viewDepth > scene + 0.30 + 0.0020 * scene;\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rd = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < 8; i++) {\n        if (i >= uCount) break;\n        float len = max(uLen[i], 0.5);\n        float rad = max(uRadius[i], 0.05);\n        vec3 o = uOrigin[i];\n        vec3 a = uAxis[i];\n\n        // Closest point of the exhaust segment to this pixel ray. The segment starts at the nozzle and\n        // runs backwards along the aircraft; the flame profile expands and fades towards the tip.\n        float dOD = dot(o, rd);\n        float dOA = dot(o, a);\n        float bb = dot(rd, a);\n        float ee = 1.0 - bb * bb;\n        float s = ee > 1.0e-4 ? (dOD * bb - dOA) / ee : 0.0;\n        s = clamp(s, 0.0, len);\n        float t = dOD + s * bb;\n        if (t > 0.05 && !hiddenBehindScene(t, rd)) {\n            float x = s / len;\n            vec3 hit = rd * t;\n            vec3 axisPoint = o + a * s;\n            float d = length(hit - axisPoint);\n            float r = rad * (0.85 + 2.1 * x) * (1.0 - 0.30 * x * x);\n            // Lower bound grows with the distance so a 2 km aircraft still keeps a pixel or two.\n            float rp = max(r, t * 0.0016);\n            float core = exp(-(d * d) / (rp * rp) * 2.4);\n            float env = pow(1.0 - x, 1.35);\n            // Shock diamonds: soft bands drifting backwards along the flame.\n            env *= 0.80 + 0.20 * sin(x * 22.0 - uTime * 14.0);\n            vec3 cold = vec3(0.40, 0.66, 1.0);\n            vec3 hot = vec3(1.0, 0.97, 0.92);\n            vec3 col = mix(hot, cold, pow(x, 0.55));\n            col = mix(col, vec3(1.0, 0.48, 0.14), uBurn[i] * 0.75);\n            accum += col * core * env * uIntensity[i];\n        }\n\n        // OVERDRIVE: the aircraft itself is a white-hot fireball (the pilot's screen is owned by the\n        // meteor, from the outside it reads as a burning flash with an orange rim).\n        if (uBurn[i] > 0.01) {\n            vec3 c = uCenter[i];\n            float tc = max(dot(c, rd), 0.0);\n            if (tc > 0.0 && !hiddenBehindScene(tc, rd)) {\n            float d = length(rd * tc - c);\n            float rr = max(2.4, tc * 0.0028);\n            float glow = exp(-(d * d) / (rr * rr) * 2.2)\n                    + 0.55 * exp(-(d * d) / (rr * rr * 9.0) * 2.2);\n            float flicker = 0.85 + 0.15 * sin(uTime * 37.0 + float(i) * 1.7);\n            accum += vec3(1.0, 0.94, 0.84) * glow * uBurn[i] * uIntensity[i] * 1.6 * flicker;\n            accum += vec3(1.0, 0.55, 0.22) * glow * 0.35 * uBurn[i];\n            }\n        }\n    }\n\n    // Transient condensation / sonic boom puffs: soft expanding white spheres.\n    for (int i = 0; i < 8; i++) {\n        if (i >= uVapCount) break;\n        vec3 c = uVapPos[i];\n        float tc = max(dot(c, rd), 0.0);\n        if (tc <= 0.0 || hiddenBehindScene(tc, rd)) continue;\n        float d = length(rd * tc - c);\n        float rr = max(uVapRadius[i], tc * 0.0022);\n        float glow = exp(-(d * d) / (rr * rr) * 1.8);\n        accum += vec3(0.82, 0.90, 1.0) * glow * uVapAlpha[i];\n    }\n\n    // Charge cross stars: the same cross the pilot sees while the OVERDRIVE charges, projected at\n    // that player's charge anchor. Strength follows the charge progress; the size follows the same\n    // 5x bounded distance growth as the meteor.\n    for (int i = 0; i < 8; i++) {\n        if (i >= uStarCount) break;\n        // Charge cross star: hidden when the charge anchor is behind a surface the observer sees.\n        float scene = sceneViewDepth();\n        if (scene < 1.0e29 && uStarDepth[i] > scene + 0.35 + 0.0020 * scene) continue;\n        vec2 d = (vUv - uStarPos[i]) * vec2(uAspect, 1.0) * uStarSize[i];\n        float ax = exp(-abs(d.x) * 210.0) * exp(-abs(d.y) * 3.0);\n        float ay = exp(-abs(d.y) * 210.0) * exp(-abs(d.x) * 3.0);\n        float core = exp(-dot(d, d) * 2000.0);\n        accum += vec3(0.74, 0.88, 1.0) * (core * 2.6 + ax + ay) * uStarAlpha[i];\n    }\n\n    fragColor = vec4(accum, 1.0);\n}\n";
   private static int program = -1;
   private static int vao = -1;
   private static int uCamRight = -1;
   private static int uCamUp = -1;
   private static int uCamForward = -1;
   private static int uTanHalfFov = -1;
   private static int uAspect = -1;
   private static int uTime = -1;
   private static int uCount = -1;
   private static int uOrigin = -1;
   private static int uAxis = -1;
   private static int uCenter = -1;
   private static int uLen = -1;
   private static int uRadius = -1;
   private static int uIntensity = -1;
   private static int uBurn = -1;
   private static int uVapCount = -1;
   private static int uVapPos = -1;
   private static int uVapRadius = -1;
   private static int uVapAlpha = -1;
   private static int uStarCount = -1;
   private static int uStarPos = -1;
   private static int uStarSizeLoc = -1;
   private static int uStarAlpha = -1;
   private static int uStarDepth = -1;
   private static int uDepthTex = -1;
   private static int uUseDepth = -1;
   private static int uScreen = -1;
   private static int uProj22 = -1;
   private static int uProj32 = -1;
   private static boolean failed;
   private static final List<ContrailRenderer.RemoteFxState> STATES = new ArrayList<>();
   private static long lastFrameNanos;
   private static volatile long lastEffectMs;
   private static final Map<Integer, RemoteFxRenderer.OdSmooth> OD_SMOOTH = new HashMap<>();
   private static final Map<Integer, Boolean> OD_EXIT_SOUNDED = new HashMap<>();
   private static final List<ContrailRenderer.RemoteFxState> NEAR = new ArrayList<>();
   private static final float[] ORIGINS = new float[24];
   private static final float[] AXES = new float[24];
   private static final float[] CENTERS = new float[24];
   private static final float[] LENS = new float[8];
   private static final float[] RADII = new float[8];
   private static final float[] INTENSITIES = new float[8];
   private static final float[] BURNS = new float[8];
   private static final float[] STAR_POS = new float[16];
   private static final float[] STAR_SIZES = new float[8];
   private static final float[] STAR_ALPHAS = new float[8];
   private static final float[] STAR_DEPTH = new float[8];
   private static int sceneDepthTexture = -1;
   private static int sceneDepthWidth = 1;
   private static int sceneDepthHeight = 1;
   private static final List<RemoteFxRenderer.Vapour> VAPOURS = new ArrayList<>();

   public static boolean remoteEffectsRecent() {
      return System.currentTimeMillis() - lastEffectMs < 150L;
   }

   public static void acceptFxEvent(int senderId, int type, double x, double y, double z, float ax, float ay, float az, float a, float b, float c) {
      if (type == 1) {
         VAPOURS.add(new RemoteFxRenderer.Vapour(x, y, z, System.currentTimeMillis(), a, Math.max(0.05F, b) * 1000.0F, Math.max(0.05F, c)));

         while (VAPOURS.size() > 12) {
            VAPOURS.remove(0);
         }
      }
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         if (event.getStage() == Stage.AFTER_LEVEL && !IrisCompat.renderingShadowPass()) {
            boolean pack = IrisCompat.shaderPackInUse();
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null && mc.options != null) {
               long nowMs = System.currentTimeMillis();
               VAPOURS.removeIf(vapour -> (float)(nowMs - vapour.bornMs) > vapour.durationMs);
               long frameNanos = System.nanoTime();
               float frameDt = lastFrameNanos == 0L ? 0.016F : Math.min(0.12F, Math.max(0.001F, (float)(frameNanos - lastFrameNanos) / 1.0E9F));
               lastFrameNanos = frameNanos;
               ContrailRenderer.collectRemoteFx(STATES, frameDt);
               if (!STATES.isEmpty() || !VAPOURS.isEmpty()) {
                  RenderSystem.assertOnRenderThread();
                  if (ensureInitialized()) {
                     sceneDepthTexture = ContrailRenderer.requestEffectSceneDepth(mc);
                     sceneDepthWidth = ContrailRenderer.effectDepthWidth();
                     sceneDepthHeight = ContrailRenderer.effectDepthHeight();
                     AfterburnerFx.setRemoteSceneDepth(sceneDepthTexture, sceneDepthWidth, sceneDepthHeight);
                     Camera camera = mc.gameRenderer.getMainCamera();
                     Vec3 camPos = camera.getPosition();
                     double time = (float)mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
                     NEAR.clear();

                     for (ContrailRenderer.RemoteFxState state : STATES) {
                        if (NEAR.size() >= 8) {
                           break;
                        }

                        double dx = state.x - camPos.x;
                        double dy = state.y - camPos.y;
                        double dz = state.z - camPos.z;
                        if (dx * dx + dy * dy + dz * dz <= 102400.0) {
                           NEAR.add(state);
                        }
                     }

                     boolean rawDrive = pack && AfterburnerFx.mode(pack) == FxConfig.ThrusterMode.RAW_GL;
                     try (PackState stateGuard = rawDrive && !NEAR.isEmpty() ? new PackState(false, PackState.limit()) : null) {
                        if (!NEAR.isEmpty() && AfterburnerFx.beginRemotePass()) {
                           Vector3f worldForward = new Vector3f(camera.getLookVector());
                           Vector3f worldUp = new Vector3f(camera.getUpVector());
                           Vector3f worldRight = new Vector3f(camera.getLeftVector()).negate();

                           try {
                              for (ContrailRenderer.RemoteFxState state : NEAR) {
                                 if ((state.fxFlags & 1) != 0 && state.hasAttitude) {
                                    boolean overdrive = (state.fxFlags & 4) != 0;
                                    float plume = Math.max(0.0F, Math.min(1.0F, state.plume));
                                    float reveal = DriveShellLayer.submitted(state.entityId) ? 0 : Math.max(0.0F, Math.min(1.0F, state.reveal));
                                    if (!overdrive
                                       && (!(plume < 0.01F) || !(reveal < 0.01F))
                                       && !ContrailRenderer.lineOfSightBlocked(mc, camPos, new Vec3(state.x, state.y, state.z))) {
                                       AfterburnerFx.drawRemoteFx(
                                          state.entityId, mc,
                                          camPos,
                                          state.x,
                                          state.y,
                                          state.z,
                                          new Quaternionf(state.attitude),
                                          plume,
                                          reveal,
                                          1.5F,
                                          false,
                                          worldForward,
                                          worldUp,
                                          worldRight,
                                          time
                                       );
                                    }
                                 }
                              }
                           } finally {
                              AfterburnerFx.endRemotePass();
                           }
                        }
                     }

                     Set<Integer> activeOd = new HashSet<>();

                     for (ContrailRenderer.RemoteFxState statex : STATES) {
                        if (!(statex.odRamp <= 0.004F)) {
                           RemoteFxRenderer.OdSmooth smooth = OD_SMOOTH.get(statex.entityId);
                           if (!(statex.odElapsed < 0.0F) || smooth != null) {
                              Vector3f forward;
                              Vector3f up;
                              if (statex.hasAttitude) {
                                 Quaternionf attitude = new Quaternionf(statex.attitude);
                                 forward = attitude.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
                                 up = attitude.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
                              } else {
                                 float yawRad = (float)Math.toRadians(statex.yaw);
                                 forward = new Vector3f((float)(-Math.sin(yawRad)), 0.0F, (float)Math.cos(yawRad));
                                 up = new Vector3f(0.0F, 1.0F, 0.0F);
                              }

                              Vec3 axis = new Vec3(forward.x, forward.y, forward.z);
                              if (statex.odPath != null && statex.odPath.size() >= 2) {
                                 Vec3 a = statex.odPath.get(statex.odPath.size() - 2);
                                 Vec3 b = statex.odPath.get(statex.odPath.size() - 1);
                                 Vec3 delta = b.subtract(a);
                                 if (delta.lengthSqr() > 1.0E-6) {
                                    axis = delta.normalize();
                                 }
                              }

                              Vec3 head = new Vec3(
                                 statex.x + axis.x * 1.2 + up.x * 0.35,
                                 statex.y + axis.y * 1.2 + up.y * 0.35,
                                 statex.z + axis.z * 1.2 + up.z * 0.35
                              );
                              double odDistance = Math.sqrt(
                                 (statex.x - camPos.x) * (statex.x - camPos.x)
                                    + (statex.y - camPos.y) * (statex.y - camPos.y)
                                    + (statex.z - camPos.z) * (statex.z - camPos.z)
                              );
                              if (!(odDistance > 500000.0)) {
                                 float scale = statex.odScale > 1.0E-4F ? statex.odScale : OdMeteorFx.currentScale();
                                 double odReference = Math.max(2.0, (double)statex.odCamDist);
                                 float odGain = (float)Math.max(1.0, Math.min(10.0, odDistance / odReference));
                                 if (smooth == null) {
                                    smooth = new RemoteFxRenderer.OdSmooth();
                                    OD_SMOOTH.put(statex.entityId, smooth);
                                 }

                                 if (!smooth.init) {
                                    smooth.head = head;
                                    smooth.axis.set(axis.x, axis.y, axis.z);
                                    smooth.localElapsed = Math.max(0.0F, statex.odElapsed);
                                    smooth.init = true;
                                 } else {
                                    float alpha = 1.0F - (float)Math.exp(-Math.max(0.001F, frameDt) * 18.0F);
                                    smooth.head = new Vec3(
                                       smooth.head.x + (head.x - smooth.head.x) * alpha,
                                       smooth.head.y + (head.y - smooth.head.y) * alpha,
                                       smooth.head.z + (head.z - smooth.head.z) * alpha
                                    );
                                    smooth.axis.lerp(new Vector3f((float)axis.x, (float)axis.y, (float)axis.z), alpha);
                                    if (smooth.axis.lengthSquared() < 1.0E-6F) {
                                       smooth.axis.set((float)axis.x, (float)axis.y, (float)axis.z);
                                    } else {
                                       smooth.axis.normalize();
                                    }

                                    smooth.localElapsed = smooth.localElapsed + Math.max(0.0F, frameDt);
                                    if (statex.odElapsed >= 0.0F) {
                                       float diff = statex.odElapsed - smooth.localElapsed;
                                       if (Math.abs(diff) > 0.3F) {
                                          smooth.localElapsed = statex.odElapsed;
                                       } else {
                                          smooth.localElapsed = smooth.localElapsed + diff * Math.min(1.0F, frameDt * 8.0F);
                                       }
                                    }
                                 }

                                 float elapsed = Math.max(0.0F, smooth.localElapsed);
                                 float meteorTime = Math.max(0.0F, elapsed - 3.0F);
                                 Vec3 smoothAxis = new Vec3(smooth.axis.x, smooth.axis.y, smooth.axis.z);
                                 activeOd.add(statex.entityId);
                                 if (elapsed >= OdMeteorFx.flashSeconds()) {
                                    if (OD_EXIT_SOUNDED.put(statex.entityId, Boolean.TRUE) == null) {
                                       RemoteAudioCue.playOdExit(smooth.head.x, smooth.head.y, smooth.head.z);
                                       ContrailRenderer.logRemoteFx("remote_od_exit d=" + fmt(odDistance) + " gain=" + fmt(odGain) + " elapsed=" + fmt(elapsed));
                                    }
                                 } else {
                                    OD_EXIT_SOUNDED.remove(statex.entityId);
                                 }

                                 if (!ContrailRenderer.lineOfSightBlocked(mc, camPos, smooth.head)) {
                                    ContrailRenderer.logRemoteFx(
                                       "remote_od_meteor d="
                                          + fmt(odDistance)
                                          + " gain="
                                          + fmt(odGain)
                                          + " ramp="
                                          + fmt(statex.odRamp)
                                          + " elapsed="
                                          + fmt(elapsed)
                                          + " trail="
                                          + (statex.odPath == null ? 0 : statex.odPath.size())
                                          + " occ="
                                          + sceneDepthTexture
                                          + (ContrailRenderer.effectDepthActive() ? " on" : " off")
                                          + " size="
                                          + sceneDepthWidth
                                          + "x"
                                          + sceneDepthHeight
                                    );
                                    OdMeteorFx.setRemoteSceneDepth(sceneDepthTexture, sceneDepthWidth, sceneDepthHeight);
                                    float flashAge = elapsed - OdMeteorFx.flashSeconds();
                                    float flashGrowth = 1.0F;
                                    if (flashAge >= 0.0F && flashAge < 1.2F) {
                                       flashGrowth = (float)Math.max(1.0, Math.min(60.0, odDistance / 2000.0));
                                    }

                                    float renderGain = odGain * flashGrowth;
                                    float rayScale = (float)Math.max(1.0, Math.min(40000.0, odDistance / 6000.0 * flashGrowth));
                                    OdMeteorFx.renderRemote(
                                       mc,
                                       smooth.head,
                                       smoothAxis,
                                       meteorTime,
                                       statex.odRamp,
                                       elapsed,
                                       scale,
                                       renderGain,
                                       0.0F,
                                       statex.hasAttitude ? new Quaternionf(statex.attitude) : null,
                                       rayScale
                                    );
                                 }
                              }
                           }
                        }
                     }

                     if (!OD_SMOOTH.isEmpty()) {
                        OD_SMOOTH.keySet().removeIf(id -> !activeOd.contains(id));
                     }

                     if (!OD_EXIT_SOUNDED.isEmpty()) {
                        OD_EXIT_SOUNDED.keySet().removeIf(id -> !activeOd.contains(id));
                     }

                     int count = 0;
                     int starCount = 0;
                     StringBuilder probe = new StringBuilder();
                     Vector3f starForward = new Vector3f(camera.getLookVector());
                     Vector3f starUp = new Vector3f(camera.getUpVector());
                     Vector3f starRight = new Vector3f(camera.getLeftVector()).negate();
                     float starTanHalf = 1.0F / Math.max(RenderSystem.getProjectionMatrix().m11(), 1.0E-4F);
                     float starAspect = (float)mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());

                     for (ContrailRenderer.RemoteFxState statexx : STATES) {
                        if (starCount >= 8) {
                           break;
                        }

                        float progress = statexx.countdownProgress;
                        if (!(progress < 0.0F) && !(progress >= 1.0F)) {
                           Vec3 anchor = ContrailRenderer.remoteChargeAnchor(statexx.entityId, event.getPartialTick().getGameTimeDeltaPartialTick(false));
                           if (anchor != null && !ContrailRenderer.lineOfSightBlocked(mc, camPos, anchor)) {
                              double rx = anchor.x - camPos.x;
                              double ry = anchor.y - camPos.y;
                              double rz = anchor.z - camPos.z;
                              double starDistance = Math.sqrt(rx * rx + ry * ry + rz * rz);
                              if (!(starDistance > 500000.0)) {
                                 float z = (float)(rx * starForward.x + ry * starForward.y + rz * starForward.z);
                                 if (!(z <= 0.1F)) {
                                    float nx = (float)(rx * starRight.x + ry * starRight.y + rz * starRight.z) / (z * starTanHalf * starAspect);
                                    float ny = (float)(rx * starUp.x + ry * starUp.y + rz * starUp.z) / (z * starTanHalf);
                                    float u = nx * 0.5F + 0.5F;
                                    float v = ny * 0.5F + 0.5F;
                                    if (!(u < -0.5F) && !(u > 1.5F) && !(v < -0.5F) && !(v > 1.5F)) {
                                       double reference = Math.max(2.0, (double)statexx.odCamDist);
                                       float starGain = (float)Math.max(1.0, Math.min(10.0, starDistance / reference));
                                       float screenScale = starGain * (float)reference / (float)Math.max(starDistance, 0.001);
                                       float starConfigSize = FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.FOCUS_STAR_SIZE.get()).floatValue() : 1.15F;
                                       STAR_POS[starCount * 2] = u;
                                       STAR_POS[starCount * 2 + 1] = v;
                                       STAR_SIZES[starCount] = starConfigSize / Math.max(screenScale, 0.001F);
                                       float starAnim = 0.7F + 0.3F * Math.min(1.0F, progress / 0.85F);
                                       float twinkle = 0.5F + 0.5F * (float)Math.sin(((float)mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false)) * 0.9F);
                                       starAnim *= 0.5F + 0.5F * twinkle;
                                       STAR_ALPHAS[starCount] = 1.75F * starAnim * (1.0F + progress * 1.8F);
                                       STAR_DEPTH[starCount] = z;
                                       if (probe.length() < 140) {
                                          if (probe.length() > 0) {
                                             probe.append(" | ");
                                          }

                                          probe.append("cd=")
                                             .append(fmt(progress))
                                             .append(" d=")
                                             .append(fmt(starDistance))
                                             .append(" gain=")
                                             .append(fmt(starGain));
                                       }

                                       starCount++;
                                    }
                                 }
                              }
                           }
                        }
                     }

                     float[] vapPos = new float[36];
                     float[] vapRadius = new float[12];
                     float[] vapAlpha = new float[12];
                     int vapCount = 0;

                     for (RemoteFxRenderer.Vapour vapour : VAPOURS) {
                        if (vapCount >= 12) {
                           break;
                        }

                        float age = (float)(nowMs - vapour.bornMs) / vapour.durationMs;
                        if (!(age < 0.0F) && !(age > 1.0F)) {
                           double vapourDistance = Math.sqrt(
                              (vapour.x - camPos.x) * (vapour.x - camPos.x)
                                 + (vapour.y - camPos.y) * (vapour.y - camPos.y)
                                 + (vapour.z - camPos.z) * (vapour.z - camPos.z)
                           );
                           if (!(vapourDistance > 20000.0) && !ContrailRenderer.lineOfSightBlocked(mc, camPos, new Vec3(vapour.x, vapour.y, vapour.z))) {
                              float vapourGain = (float)Math.max(1.0, Math.min(5.0, vapourDistance / 24.0));
                              float envelope = (1.0F - age) * (1.0F - age);
                              vapPos[vapCount * 3] = (float)(vapour.x - camPos.x);
                              vapPos[vapCount * 3 + 1] = (float)(vapour.y - camPos.y);
                              vapPos[vapCount * 3 + 2] = (float)(vapour.z - camPos.z);
                              vapRadius[vapCount] = vapour.size * (1.2F + 7.0F * age) * vapourGain;
                              vapAlpha[vapCount] = vapour.peak * envelope * 0.75F;
                              vapCount++;
                           }
                        }
                     }

                     if (count != 0 || vapCount != 0 || starCount != 0) {
                        lastEffectMs = nowMs;
                        ContrailRenderer.logRemoteFx("remote_fx stars=" + starCount + " vapours=" + vapCount + " " + probe);
                        int previousProgram = GL11.glGetInteger(35725);
                        boolean depthWasEnabled = GL11.glIsEnabled(2929);
                        boolean blendWasEnabled = GL11.glIsEnabled(3042);
                        boolean cullWasEnabled = GL11.glIsEnabled(2884);
                        boolean depthMask = GL11.glGetBoolean(2930);
                        int previousActiveTexture = GL11.glGetInteger(34016);
                        GL13.glActiveTexture(33985);
                        int previousTexture1 = GL11.glGetInteger(32873);
                        GL13.glActiveTexture(previousActiveTexture);

                        try (PackState guard = pack ? new PackState(false, PackState.limit()) : null) {
                           GL11.glDisable(2929);
                           GL11.glDepthMask(false);
                           GL11.glDisable(2884);
                           GL11.glEnable(3042);
                           GL11.glBlendFunc(1, 1);
                           GL20.glUseProgram(program);
                           GL30.glBindVertexArray(vao);
                           GL20.glUniform1i(uCount, count);
                           GL20.glUniform1f(uTime, (float)(time * 0.05));
                           GL20.glUniform3fv(uOrigin, ORIGINS);
                           GL20.glUniform3fv(uAxis, AXES);
                           GL20.glUniform3fv(uCenter, CENTERS);
                           GL20.glUniform1fv(uLen, LENS);
                           GL20.glUniform1fv(uRadius, RADII);
                           GL20.glUniform1fv(uIntensity, INTENSITIES);
                           GL20.glUniform1fv(uBurn, BURNS);
                           GL20.glUniform1i(uVapCount, vapCount);
                           GL20.glUniform1i(uStarCount, starCount);
                           if (starCount > 0) {
                              GL20.glUniform2fv(uStarPos, STAR_POS);
                              GL20.glUniform1fv(uStarSizeLoc, STAR_SIZES);
                              GL20.glUniform1fv(uStarAlpha, STAR_ALPHAS);
                              GL20.glUniform1fv(uStarDepth, STAR_DEPTH);
                           }

                           if (vapCount > 0) {
                              GL20.glUniform3fv(uVapPos, vapPos);
                              GL20.glUniform1fv(uVapRadius, vapRadius);
                              GL20.glUniform1fv(uVapAlpha, vapAlpha);
                           }

                           RawMeteorRenderer.uploadCameraBasis(camera, mc, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect);
                           GL13.glActiveTexture(33985);
                           GL11.glBindTexture(3553, sceneDepthTexture > 0 ? sceneDepthTexture : 0);
                           GL20.glUniform1i(uDepthTex, 1);
                           GL20.glUniform1i(uUseDepth, sceneDepthTexture > 0 ? 1 : 0);
                           GL20.glUniform2f(uScreen, sceneDepthWidth, sceneDepthHeight);
                           Matrix4f projection = RenderSystem.getProjectionMatrix();
                           GL20.glUniform1f(uProj22, projection.m22());
                           GL20.glUniform1f(uProj32, projection.m32());
                           GL11.glDrawArrays(4, 0, 3);
                           GL30.glBindVertexArray(0);
                           GL20.glUseProgram(previousProgram);
                        } catch (Throwable var52) {
                           failed = true;
                           LOG.error("[projectmach] remote fx draw failed", var52);
                        } finally {
                           GL11.glDepthMask(depthMask);
                           if (!pack && !blendWasEnabled) {
                              GL11.glDisable(3042);
                           }

                           if (depthWasEnabled) {
                              GL11.glEnable(2929);
                           }

                           if (cullWasEnabled) {
                              GL11.glEnable(2884);
                           }

                           GL13.glActiveTexture(33985);
                           GL11.glBindTexture(3553, previousTexture1);
                           GL13.glActiveTexture(previousActiveTexture);
                           if (!pack) RenderSystem.setShader(() -> (ShaderInstance)null);
                        }
                     }
                  }
               }
            } else {
               VAPOURS.clear();
            }
         }
      }
   }

   private static String fmt(double value) {
      return String.format(Locale.ROOT, "%.2f", value);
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
               "#version 150\n\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform float uTime;\nuniform int   uCount;\nuniform vec3  uOrigin[8];\nuniform vec3  uAxis[8];\nuniform vec3  uCenter[8];\nuniform float uLen[8];\nuniform float uRadius[8];\nuniform float uIntensity[8];\nuniform float uBurn[8];\nuniform int   uVapCount;\nuniform vec3  uVapPos[8];\nuniform float uVapRadius[8];\nuniform float uVapAlpha[8];\nuniform int   uStarCount;\nuniform vec2  uStarPos[8];\nuniform float uStarSize[8];\nuniform float uStarAlpha[8];\nuniform float uStarDepth[8];\n\n// ---- observer side GPU occlusion: the scene depth copy of this frame ----\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uProj22;\nuniform float uProj32;\n\nin vec2 vUv;\nout vec4 fragColor;\n\n// Camera axis distance of the opaque surface the observer already sees at this pixel. 1e30 when the\n// pixel is sky or there is no readable depth copy, i.e. when nothing occludes the effect there.\nfloat sceneViewDepth() {\n    if (uUseDepth == 0) return 1.0e30;\n    float sampleD = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n    if (sampleD >= 0.99999) return 1.0e30;\n    float zNdc = sampleD * 2.0 - 1.0;\n    float denom = zNdc + uProj22;\n    if (abs(denom) < 1.0e-5) return 1.0e30;\n    return uProj32 / denom;\n}\n\n// True when a surface the observer already sees is closer than this point of the effect along the view\n// axis: the terrain / blocks / remote body hides it.\nbool hiddenBehindScene(float rayDistance, vec3 rd) {\n    float scene = sceneViewDepth();\n    if (scene >= 1.0e29) return false;\n    float viewDepth = rayDistance * max(dot(rd, uCamForward), 1.0e-3);\n    return viewDepth > scene + 0.30 + 0.0020 * scene;\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rd = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < 8; i++) {\n        if (i >= uCount) break;\n        float len = max(uLen[i], 0.5);\n        float rad = max(uRadius[i], 0.05);\n        vec3 o = uOrigin[i];\n        vec3 a = uAxis[i];\n\n        // Closest point of the exhaust segment to this pixel ray. The segment starts at the nozzle and\n        // runs backwards along the aircraft; the flame profile expands and fades towards the tip.\n        float dOD = dot(o, rd);\n        float dOA = dot(o, a);\n        float bb = dot(rd, a);\n        float ee = 1.0 - bb * bb;\n        float s = ee > 1.0e-4 ? (dOD * bb - dOA) / ee : 0.0;\n        s = clamp(s, 0.0, len);\n        float t = dOD + s * bb;\n        if (t > 0.05 && !hiddenBehindScene(t, rd)) {\n            float x = s / len;\n            vec3 hit = rd * t;\n            vec3 axisPoint = o + a * s;\n            float d = length(hit - axisPoint);\n            float r = rad * (0.85 + 2.1 * x) * (1.0 - 0.30 * x * x);\n            // Lower bound grows with the distance so a 2 km aircraft still keeps a pixel or two.\n            float rp = max(r, t * 0.0016);\n            float core = exp(-(d * d) / (rp * rp) * 2.4);\n            float env = pow(1.0 - x, 1.35);\n            // Shock diamonds: soft bands drifting backwards along the flame.\n            env *= 0.80 + 0.20 * sin(x * 22.0 - uTime * 14.0);\n            vec3 cold = vec3(0.40, 0.66, 1.0);\n            vec3 hot = vec3(1.0, 0.97, 0.92);\n            vec3 col = mix(hot, cold, pow(x, 0.55));\n            col = mix(col, vec3(1.0, 0.48, 0.14), uBurn[i] * 0.75);\n            accum += col * core * env * uIntensity[i];\n        }\n\n        // OVERDRIVE: the aircraft itself is a white-hot fireball (the pilot's screen is owned by the\n        // meteor, from the outside it reads as a burning flash with an orange rim).\n        if (uBurn[i] > 0.01) {\n            vec3 c = uCenter[i];\n            float tc = max(dot(c, rd), 0.0);\n            if (tc > 0.0 && !hiddenBehindScene(tc, rd)) {\n            float d = length(rd * tc - c);\n            float rr = max(2.4, tc * 0.0028);\n            float glow = exp(-(d * d) / (rr * rr) * 2.2)\n                    + 0.55 * exp(-(d * d) / (rr * rr * 9.0) * 2.2);\n            float flicker = 0.85 + 0.15 * sin(uTime * 37.0 + float(i) * 1.7);\n            accum += vec3(1.0, 0.94, 0.84) * glow * uBurn[i] * uIntensity[i] * 1.6 * flicker;\n            accum += vec3(1.0, 0.55, 0.22) * glow * 0.35 * uBurn[i];\n            }\n        }\n    }\n\n    // Transient condensation / sonic boom puffs: soft expanding white spheres.\n    for (int i = 0; i < 8; i++) {\n        if (i >= uVapCount) break;\n        vec3 c = uVapPos[i];\n        float tc = max(dot(c, rd), 0.0);\n        if (tc <= 0.0 || hiddenBehindScene(tc, rd)) continue;\n        float d = length(rd * tc - c);\n        float rr = max(uVapRadius[i], tc * 0.0022);\n        float glow = exp(-(d * d) / (rr * rr) * 1.8);\n        accum += vec3(0.82, 0.90, 1.0) * glow * uVapAlpha[i];\n    }\n\n    // Charge cross stars: the same cross the pilot sees while the OVERDRIVE charges, projected at\n    // that player's charge anchor. Strength follows the charge progress; the size follows the same\n    // 5x bounded distance growth as the meteor.\n    for (int i = 0; i < 8; i++) {\n        if (i >= uStarCount) break;\n        // Charge cross star: hidden when the charge anchor is behind a surface the observer sees.\n        float scene = sceneViewDepth();\n        if (scene < 1.0e29 && uStarDepth[i] > scene + 0.35 + 0.0020 * scene) continue;\n        vec2 d = (vUv - uStarPos[i]) * vec2(uAspect, 1.0) * uStarSize[i];\n        float ax = exp(-abs(d.x) * 210.0) * exp(-abs(d.y) * 3.0);\n        float ay = exp(-abs(d.y) * 210.0) * exp(-abs(d.x) * 3.0);\n        float core = exp(-dot(d, d) * 2000.0);\n        accum += vec3(0.74, 0.88, 1.0) * (core * 2.6 + ax + ay) * uStarAlpha[i];\n    }\n\n    fragColor = vec4(accum, 1.0);\n}\n"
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
               uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
               uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
               uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
               uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
               uAspect = GL20.glGetUniformLocation(program, "uAspect");
               uTime = GL20.glGetUniformLocation(program, "uTime");
               uCount = GL20.glGetUniformLocation(program, "uCount");
               uOrigin = GL20.glGetUniformLocation(program, "uOrigin");
               uAxis = GL20.glGetUniformLocation(program, "uAxis");
               uCenter = GL20.glGetUniformLocation(program, "uCenter");
               uLen = GL20.glGetUniformLocation(program, "uLen");
               uRadius = GL20.glGetUniformLocation(program, "uRadius");
               uIntensity = GL20.glGetUniformLocation(program, "uIntensity");
               uBurn = GL20.glGetUniformLocation(program, "uBurn");
               uVapCount = GL20.glGetUniformLocation(program, "uVapCount");
               uVapPos = GL20.glGetUniformLocation(program, "uVapPos");
               uVapRadius = GL20.glGetUniformLocation(program, "uVapRadius");
               uVapAlpha = GL20.glGetUniformLocation(program, "uVapAlpha");
               uStarCount = GL20.glGetUniformLocation(program, "uStarCount");
               uStarPos = GL20.glGetUniformLocation(program, "uStarPos");
               uStarSizeLoc = GL20.glGetUniformLocation(program, "uStarSize");
               uStarAlpha = GL20.glGetUniformLocation(program, "uStarAlpha");
               uStarDepth = GL20.glGetUniformLocation(program, "uStarDepth");
               uDepthTex = GL20.glGetUniformLocation(program, "uDepthTex");
               uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
               uScreen = GL20.glGetUniformLocation(program, "uScreen");
               uProj22 = GL20.glGetUniformLocation(program, "uProj22");
               uProj32 = GL20.glGetUniformLocation(program, "uProj32");
               vao = GL30.glGenVertexArrays();
               int priorVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
               GL30.glBindVertexArray(vao);
               GL30.glBindVertexArray(priorVao);
               LOG.info("[projectmach] remote fx shader compiled (program {})", program);
               return true;
            }
         } catch (Throwable var2) {
            failed = true;
            LOG.error("[projectmach] remote fx shader failed", var2);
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

   private static final class OdSmooth {
      Vec3 head;
      final Vector3f axis = new Vector3f(0.0F, 0.0F, 1.0F);
      float localElapsed;
      boolean init;
   }

   private static final class Vapour {
      final double x;
      final double y;
      final double z;
      final long bornMs;
      final float peak;
      final float durationMs;
      final float size;

      Vapour(double x, double y, double z, long bornMs, float peak, float durationMs, float size) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.bornMs = bornMs;
         this.peak = peak;
         this.durationMs = durationMs;
         this.size = size;
      }
   }
}
