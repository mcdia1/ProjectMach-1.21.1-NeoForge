package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.FxTheme;
import dev.local.elytraflightfx.network.ContrailNetwork;
import java.nio.ByteBuffer;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RawMeteorRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform float uTime;\nuniform float uIntensity;\nuniform float uFlow;\nuniform float uWhiten;\nuniform vec3  uFlameTint;\nuniform float uCone;\nuniform float uDensityMul;\nuniform float uDisk;\nuniform float uSeed;\nuniform float uTailSharpness;\nuniform float uHoleRadius;\nuniform float uHoleFeather;\nuniform float uHoleMin;\nuniform float uFirstPerson;\nuniform vec3  uSphereCentre;\nuniform float uSphereRadius;\nuniform float uSphereFeather;\nuniform float uSphereMin;\nuniform float uSphereStrength;\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform vec3  uHead;\nuniform vec3  uAxis;\nuniform float uLength;\nuniform float uRadius;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat hash(vec3 p) {\n    p = fract(p * 0.3183099 + vec3(0.1, 0.2, 0.3));\n    p *= 17.0;\n    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));\n}\n\nfloat vnoise(vec3 x) {\n    vec3 i = floor(x);\n    vec3 f = fract(x);\n    f = f * f * (3.0 - 2.0 * f);\n    return mix(mix(mix(hash(i + vec3(0, 0, 0)), hash(i + vec3(1, 0, 0)), f.x),\n                   mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),\n               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),\n                   mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);\n}\n\nfloat fbm(vec3 p) {\n    float total = 0.0;\n    float amp = 0.55;\n    for (int i = 0; i < 3; i++) {\n        total += vnoise(p) * amp;\n        p *= 2.03;\n        amp *= 0.5;\n    }\n    return total;\n}\n\n// Teardrop for the meteor, straight cone for the condensation cloud.\nfloat envelope(float axial, float cone) {\n    if (axial < 0.0 || axial > 1.0) return 0.0;\n    float head = smoothstep(0.0, 0.05, axial);\n    // The tail exponent is the shape of the needle: a low value bulges the trail out and ends\n    // in a blunt stub, a high value keeps the body fat and then collapses into a point.\n    float teardrop = head * pow(1.0 - axial, uTailSharpness);\n    float conical = smoothstep(0.0, 0.03, axial) * pow(axial, 0.85);\n    return mix(teardrop, conical, cone);\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rayDir = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 centre = uHead - uAxis * (uLength * 0.45);\n    float bound = uLength * 0.55 + uRadius * 2.0;\n    vec3 toCentre = centre - uCamPos;\n    float tMid = dot(toCentre, rayDir);\n    float d2 = dot(toCentre, toCentre) - tMid * tMid;\n    if (d2 > bound * bound) {\n        fragColor = vec4(0.0);\n        return;\n    }\n    float halfSpan = sqrt(max(bound * bound - d2, 0.0));\n    float tStart = max(tMid - halfSpan, 0.0);\n    float tEnd = tMid + halfSpan;\n\n    vec3 helper = abs(uAxis.y) > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);\n    vec3 b1 = normalize(cross(uAxis, helper));\n    vec3 b2 = cross(uAxis, b1);\n\n    const int STEPS = 56;\n    float stepLen = (tEnd - tStart) / float(STEPS);\n    float flow = uTime * uFlow;\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < STEPS; i++) {\n        float t = tStart + stepLen * (float(i) + 0.5);\n        vec3 p = uCamPos + rayDir * t;\n\n        vec3 rel = p - uHead;\n        float along = dot(rel, uAxis);\n        float lateral = length(rel - uAxis * along);\n        float axial = -along / uLength;\n\n        float density;\n\n        if (uDisk > 1.5) {\n            // Condensation cone. The old shape was a slab 5.4 blocks across and 2.4 thick, which\n            // reads as a sticker pasted on the aircraft: edge on there is nothing to see and\n            // face on it is a perfect disc. This is a shell that opens backwards from the nose,\n            // so the side view shows a cone with depth and the rear view shows a ring.\n            if (axial < 0.0 || axial > 1.0) continue;\n\n            float coneR = uRadius * pow(axial, 0.55);\n            if (coneR <= 0.001) continue;\n\n            float shellThick = max(coneR * 0.75, 0.36);\n            float shell = 1.0 - smoothstep(0.0, shellThick, abs(lateral - coneR));\n            // Hollow the axis out so the aircraft is framed, not buried.\n            shell *= smoothstep(0.02, 0.32, lateral / max(coneR, 1e-4));\n            if (shell <= 0.001) continue;\n\n            // Thin at the nose, then full almost all the way back and cut off at the tail, so the\n            // funnel stays wide enough to swallow the wings instead of pinching into a spike.\n            float taper = smoothstep(0.0, 0.08, axial) * (1.0 - smoothstep(0.72, 1.0, axial));\n\n            float ang = atan(dot(rel, b2), dot(rel, b1));\n            float phase = axial * 2.6 - uTime * uFlow;\n            float streak = fbm(vec3(cos(ang) * 2.4 + uSeed, sin(ang) * 2.4, phase))\n                         * fbm(vec3(cos(ang) * 5.2, sin(ang) * 5.2 + uSeed, phase * 2.1));\n\n            density = shell * taper * (0.50 + 1.05 * streak) * uDensityMul;\n            density = smoothstep(0.02, 0.46, density);\n        } else if (uDisk > 0.5) {\n            // Condensation disk: a slab perpendicular to the flight direction whose contents\n            // stream outwards from the centre; the rim is angle modulated so it is never a\n            // perfect circle.\n            float halfThick = uLength * 0.5;\n            if (abs(along) > halfThick) continue;\n            if (lateral > uRadius) continue;\n\n            float r01 = lateral / max(uRadius, 1e-4);\n            float ang = atan(dot(rel, b2), dot(rel, b1));\n\n            float rimNoise = fbm(vec3(cos(ang) * 1.7 + uSeed, sin(ang) * 1.7, uSeed * 0.7));\n            float rimScale = 0.80 + 0.34 * rimNoise;\n            float rim = 1.0 - smoothstep(0.42 * rimScale, 1.02 * rimScale, r01);\n            if (rim <= 0.001) continue;\n\n            float slab = 1.0 - smoothstep(0.22, 1.0, abs(along) / max(halfThick, 1e-4));\n\n            float phase = r01 - uTime * uFlow;\n            float streak = fbm(vec3(cos(ang) * 3.0 + uSeed, sin(ang) * 3.0, phase * 2.4))\n                         * fbm(vec3(cos(ang) * 6.5, sin(ang) * 6.5 + uSeed, phase * 5.0));\n\n            density = rim * rim * slab * (0.55 + 1.15 * streak) * uDensityMul;\n            density = smoothstep(0.03, 0.52, density);\n        } else {\n            if (axial < 0.0 || axial > 1.0) continue;\n\n            float radius = uRadius * envelope(axial, uCone);\n            if (radius <= 0.001) continue;\n            if (lateral > radius) continue;\n\n            float radial = 1.0 - lateral / radius;\n\n            vec3 lc = vec3(dot(rel, b1), dot(rel, b2), along);\n            vec3 q = vec3(lc.x * 2.6, lc.y * 2.6, lc.z * 0.55 + flow);\n            float warp = fbm(q * 0.7);\n            vec3 warped = q + vec3(warp * 1.3);\n            float streak = fbm(warped * 1.25) * fbm(warped * vec3(2.6, 2.6, 5.0));\n\n            density = radial * radial * streak * 2.4 * uDensityMul;\n            density *= smoothstep(0.0, 0.05, axial) * pow(1.0 - axial, 1.35);\n            density = smoothstep(0.04, 0.52, density);\n        }\n\n        // Stage 3 only: a spherical window around the pilot's body. A screen space hole cannot do\n        // this in third person - it would cut a disc out of whatever depth happened to sit behind\n        // it, not out of the fire wrapped around the body. This tests the world position of the\n        // sample instead, so the window is a real ball inside the volume and holds up from any\n        // camera angle.\n        if (uSphereStrength > 0.001) {\n            float sd = length(p - uSphereCentre);\n            float sph = smoothstep(uSphereRadius, uSphereRadius + uSphereFeather, sd);\n            density *= mix(1.0, mix(uSphereMin, 1.0, sph), uSphereStrength);\n        }\n\n        // Cockpit window. In first person this volume wraps around the camera, so the densest\n        // part of it sits exactly where the crosshair is. Instead of thinning the whole volume\n        // (which throws away the tension) this carves one feathered hole out of the centre of\n        // the screen: the fog still frames the view, it just stops covering it.\n        float screenR = length((vUv - 0.5) * vec2(uAspect, 1.0)) * 2.0;\n        float hole = smoothstep(uHoleRadius, uHoleRadius + uHoleFeather, screenR);\n        density *= mix(1.0, mix(uHoleMin, 1.0, hole), uFirstPerson);\n\n        if (density <= 0.002) continue;\n\n        float heat = clamp(density * 1.7, 0.0, 1.0);\n        // Everything from the theme colour: dark rim, saturated body, then a hot core pulled\n        // most of the way to white. Keeping that three step relationship is what lets an\n        // arbitrary pick still read as fire.\n        vec3 tint = uFlameTint;\n        vec3 colour = mix(tint * 0.30, tint * 1.05, smoothstep(0.10, 0.55, heat));\n        colour = mix(colour, mix(tint, vec3(1.0), 0.62), smoothstep(0.55, 0.86, heat));\n        colour = mix(colour, mix(tint, vec3(1.0), 0.93), smoothstep(0.86, 1.0, heat));\n\n        colour = mix(colour, vec3(0.88, 0.90, 0.94), uWhiten);\n\n        accum += colour * density * stepLen;\n    }\n\n    accum *= uIntensity;\n    fragColor = vec4(accum, 1.0);\n}\n";
   private static final String ABERRATION_FRAGMENT_SOURCE = "#version 150\n\nuniform sampler2D uScene;\nuniform float uAberration;\nuniform float uGrain;\nuniform float uSeed;\nuniform vec2  uRes;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat hash12(vec2 p) {\n    vec3 p3 = fract(vec3(p.xyx) * 0.1031);\n    p3 += dot(p3, p3.yzx + 33.33);\n    return fract((p3.x + p3.y) * p3.z);\n}\n\nvoid main() {\n    vec2 dir = vUv - 0.5;\n    float r = length(dir);\n    float k = uAberration * (0.22 + r * 1.9) * 0.020;\n    vec2 off = dir * k;\n    vec3 c;\n    c.r = texture(uScene, vUv + off).r;\n    c.g = texture(uScene, vUv).g;\n    c.b = texture(uScene, vUv - off).b;\n    // Film grain, reseeded once per frame. It rides the aberration pass so the stage 3 look\n    // still costs a single full screen draw instead of two.\n    if (uGrain > 0.0) {\n        float n = hash12(vUv * uRes + uSeed) - 0.5;\n        c += n * uGrain;\n    }\n    fragColor = vec4(c, 1.0);\n}\n";
   private static int program = -1;
   private static int vao = -1;
   private static int uTime = -1;
   private static int uIntensity = -1;
   private static int uFlow = -1;
   private static int uWhiten = -1;
   private static int uFlameTint = -1;
   private static int uCone = -1;
   private static int uDensityMul = -1;
   private static int uDisk = -1;
   private static int uSeed = -1;
   private static int uTailSharpness = -1;
   private static int uHoleRadius = -1;
   private static int uHoleFeather = -1;
   private static int uHoleMin = -1;
   private static int uFirstPerson = -1;
   private static int uSphereCentre = -1;
   private static int uSphereRadius = -1;
   private static int uSphereFeather = -1;
   private static int uSphereMin = -1;
   private static int uSphereStrength = -1;
   private static int uCamPos = -1;
   private static int uCamRight = -1;
   private static int uCamUp = -1;
   private static int uCamForward = -1;
   private static int uTanHalfFov = -1;
   private static int uAspect = -1;
   private static int uHead = -1;
   private static int uAxis = -1;
   private static int uLength = -1;
   private static int uRadius = -1;
   private static int aberrationProgram = -1;
   private static int uScene = -1;
   private static int uAberration = -1;
   private static int uGrain = -1;
   private static int uGrainSeed = -1;
   private static int uAberrationRes = -1;
   private static int aberrationTexture = -1;
   private static int aberrationWidth;
   private static int aberrationHeight;
   private static boolean failed;
   private static float fxRamp;
   private static final int FX_HOLD_FRAMES = 5;
   private static final int HANDOVER_TICKS = 3;
   private static float burnoutHandover;
   private static float airflowTint;
   private static float airflowWhiten = 1.0F;
   private static float stageTanHalf = 0.0F;
   private static float stage3Ramp;
   private static final boolean OD_METEOR_ARCHIVED = false;
   private static float odRamp;
   private static float odExit = -1.0F;
   private static float odDim;
   private static double odTimeBase;
   private static boolean odWasBurning;
   private static final float OD_EXIT_SECONDS = 0.55F;
   private static final boolean OD_EXIT_ANIMATION = false;
   private static final float OD_FADE_IN_SECONDS = 0.7F;
   private static final float OD_FADE_OUT_SECONDS = 0.9F;
   private float fade;
   private float scale = 1.0F;
   private float whiten;
   private Vec3 smoothAxis;
   private static Vec3 lastFlameHead = Vec3.ZERO;
   private static Vec3 lastFlameAxis = new Vec3(0.0, 0.0, 1.0);
   private static final double AXIS_SMOOTHING = 0.45;
   private static final float[] KEY_T = new float[]{0.0F, 0.06F, 0.17F, 0.38F, 0.66F, 1.0F};
   private static final float[] KEY_SIZE = new float[]{0.16F, 0.6F, 1.0F, 0.7F, 0.36F, 0.12F};
   private static final float[] KEY_ALPHA = new float[]{0.0F, 0.66F, 1.0F, 0.55F, 0.2F, 0.0F};
   private static float vapourPeak;
   private static float vapourSize = 1.0F;
   private static float vapourAge;
   private static float vapourDuration = 0.32F;
   private static float vapourSeed;
   private static int vapourDelay;
   private static float vapourDelayPeak;
   private static float vapourDelayDuration = 0.32F;
   private static float vapourDelaySize = 0.62F;
   private static Vec3 vapourOffset = Vec3.ZERO;
   private static long lastFrameNanos;
   private static final Random RANDOM = new Random();
   private static RawMeteorRenderer INSTANCE;
   private static boolean meteorReady;
   private static int previousProgram;
   private static int previousVao, previousUnit, previousTex0, previousTex1;
   private static int srcRgb, dstRgb, srcAlpha, dstAlpha;
   private static boolean previousDepthMask;
   private static boolean depthWasEnabled;
   private static boolean blendWasEnabled;
   private static boolean cullWasEnabled;

   public static boolean odMeteorActive() {
      return meteorReady && odRamp > 0.004F;
   }

   public static Vec3 getFlameHead() {
      return lastFlameHead;
   }

   public static Vec3 getFlameAxis() {
      return lastFlameAxis;
   }

   public static float getStage3Ramp() {
      return stage3Ramp;
   }

   public RawMeteorRenderer() {
      INSTANCE = this;
   }

   public static void triggerVapour(float peak, float durationSeconds, float size) {
      vapourPeak = peak;
      vapourDuration = Math.max(0.05F, durationSeconds);
      vapourSize = size;
      vapourAge = 0.0F;
      vapourSeed = RANDOM.nextFloat() * 40.0F;
      vapourOffset = Vec3.ZERO;
      sendVapourToOtherPlayers(peak, durationSeconds, size);
   }

   private static void sendVapourToOtherPlayers(float peak, float durationSeconds, float size) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null && mc.getConnection() != null && mc.getConnection().getOnlinePlayers().size() > 1) {
         try {
            Vec3 motion = player.getDeltaMovement();
            Vec3 axis = motion.lengthSqr() > 1.0E-4 ? motion.normalize() : player.getLookAngle().normalize();
            ContrailNetwork.sendFxEvent(
               1,
               player.getX(),
               player.getY() + 0.6,
               player.getZ(),
               (float)axis.x,
               (float)axis.y,
               (float)axis.z,
               peak,
               durationSeconds,
               size
            );
         } catch (Throwable var7) {
         }
      }
   }

   public static void triggerVapourAround(float peak, float durationSeconds, float size, double radius) {
      triggerVapour(peak, durationSeconds, size);
      vapourOffset = new Vec3(
         (RANDOM.nextDouble() - 0.5) * 2.0 * radius, (RANDOM.nextDouble() - 0.5) * 2.0 * radius, (RANDOM.nextDouble() - 0.5) * 2.0 * radius
      );
   }

   public static void triggerVapourDelayed(int ticks, float peak, float durationSeconds, float size) {
      vapourDelay = Math.max(1, ticks);
      vapourDelayPeak = peak;
      vapourDelayDuration = Math.max(0.05F, durationSeconds);
      vapourDelaySize = size;
   }

   private static float sampleCurve(float[] values, float t) {
      if (t <= KEY_T[0]) {
         return values[0];
      } else {
         for (int i = 1; i < KEY_T.length; i++) {
            if (t <= KEY_T[i]) {
               float span = KEY_T[i] - KEY_T[i - 1];
               float k = span <= 1.0E-5F ? 1.0F : (t - KEY_T[i - 1]) / span;
               return values[i - 1] + (values[i] - values[i - 1]) * k;
            }
         }

         return values[values.length - 1];
      }
   }

   @SubscribeEvent
   public void resetSky(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
      OdStarfield.resetFade();
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         if (event.getStage() == Stage.AFTER_LEVEL) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null && (mc.screen == null || EffectEditMode.isActive()) && !mc.isPaused()) {
               stageTanHalf = 1.0F / Math.max(event.getProjectionMatrix().m11(), 1.0E-4F);
               long now = System.nanoTime();
               float dt = lastFrameNanos == 0L ? 0.0F : (float)(now - lastFrameNanos) / 1.0E9F;
               lastFrameNanos = now;
               dt = Math.min(Math.max(dt, 0.0F), 0.1F);
               boolean burning = Stage3Sequence.isBurning() || BorderDash.isActive();
               boolean stage3 = DabrBoost.getStage() == 3;
               double speedNow = mc.player.getDeltaMovement().length();
               double frameTime = (mc.level.getGameTime() + (double)event.getCamera().getPartialTickTime()) * 0.0166;
               float time = (float)frameTime;
               boolean handoverDue = burning && DabrBoost.stage3TicksLeftNow() <= HANDOVER_TICKS;
               float whitenTarget = burning ? 0.0F : 1.0F;
               if (burning) {
                  if (!odWasBurning) {
                     odTimeBase = frameTime;
                  }

                  odExit = -1.0F;
                  odRamp = Math.min(1.0F, odRamp + dt / 0.7F);
               } else if (odRamp > 0.004F) {
                  odExit = -1.0F;
                  odRamp = Math.max(0.0F, odRamp - dt / 0.6F);
               } else {
                  odExit = -1.0F;
                  odRamp = Math.max(0.0F, odRamp - dt / 0.9F);
               }

               updateOdDim(dt, burning);
               odWasBurning = burning;
               meteorReady = odRamp > 0.004F && OdMeteorFx.ensureInitialized();
               boolean meteorOn = meteorReady;
               boolean skyVisited = false;
               float targetScale;
               float targetIntensity;
               if (meteorOn) {
                  targetIntensity = 0.0F;
                  targetScale = 1.0F;
               } else if (burning) {
                  float mach = (float)(speedNow / 17.15);
                  if (mach <= 2.5F) {
                     float t = Math.min(1.0F, Math.max(0.0F, (mach - 2.0F) / 0.5F));
                     targetIntensity = 0.16F + 0.12F * t;
                     targetScale = 0.55F + 0.14F * t;
                     whitenTarget = 1.0F;
                  } else {
                     float t = Math.min(1.0F, Math.max(0.0F, (mach - 2.5F) / 0.5F));
                     targetIntensity = 0.28F + 0.72F * t;
                     targetScale = 0.69F + 0.31F * t;
                     whitenTarget = 1.0F - t;
                  }
               } else if (DabrBoost.getStage() == 2) {
                  float ramp = (float)Math.min(1.0, Math.max(0.0, (speedNow - 17.0) / 2.5));
                  targetIntensity = 0.17F * ramp;
                  targetScale = 0.32F;
               } else {
                  targetIntensity = 0.0F;
                  targetScale = 0.32F;
               }

               float fadeRate = targetIntensity > this.fade ? 0.06F : Math.min(1.0F, dt * 0.55F);
               this.fade = this.fade + (targetIntensity - this.fade) * fadeRate;
               float scaleRate = targetScale > this.scale ? 0.03F : Math.min(1.0F, dt * 0.55F);
               this.scale = this.scale + (targetScale - this.scale) * scaleRate;
               this.whiten = this.whiten + (whitenTarget - this.whiten) * 0.05F;
               if (burning) {
                  stage3Ramp = Math.max(0.0F, Math.min(1.0F, this.fade));
               } else if ((stage3Ramp = stage3Ramp + (0.0F - stage3Ramp) * Math.min(1.0F, dt * 0.55F)) < 0.004F) {
                  stage3Ramp = 0.0F;
               }

               if (burning) {
                  fxRamp = Math.max(0.0F, Math.min(1.0F, this.fade));
               } else {
                  fxRamp = Math.max(0.0F, fxRamp - dt * 4.5F);
               }

               if (vapourDelay > 0 && --vapourDelay == 0) {
                  triggerVapour(vapourDelayPeak, vapourDelayDuration, vapourDelaySize);
               }

               if (vapourPeak > 0.0F && (vapourAge += dt) >= vapourDuration) {
                  vapourAge = 0.0F;
                  vapourPeak = 0.0F;
               }

               if (!(this.fade <= 0.01F) || !(vapourPeak <= 0.0F) || !(odRamp <= 0.004F)) {
                  RenderSystem.assertOnRenderThread();
                  boolean volumesReady = (this.fade > 0.01F || vapourPeak > 0.0F || handoverDue)
                     && ensureInitialized();
                  if (meteorOn || volumesReady) {
                     Vec3 velocity = mc.player.getDeltaMovement();
                     if (!(velocity.length() < 0.5)) {
                        Vec3 rawAxis = EffectAnchor.axis(mc.player, velocity);
                        if (EffectAnchor.bodyFrame(mc.player)) {
                           this.smoothAxis = rawAxis;
                        } else if (this.smoothAxis == null) {
                           this.smoothAxis = rawAxis;
                        } else {
                           this.smoothAxis = this.smoothAxis.scale(0.55).add(rawAxis.scale(0.45));
                           this.smoothAxis = this.smoothAxis.length() < 1.0E-4 ? rawAxis : this.smoothAxis.normalize();
                        }

                        Vec3 axis = this.smoothAxis;
                        Vec3 head;
                        lastFlameHead = head = EffectAnchor.origin(mc.player, event.getCamera().getPartialTickTime(), 0.35)
                           .add(axis.scale(1.2))
                           .add(EffectOffsets.worldOffset(mc.player, "airflow"));
                        lastFlameAxis = axis;
                        EffectProbe.recordWorld("气流", head, axis);
                        beginPass();
                        try {
                           if (odDim > 0.004F) {
                              OdDimFilter.render(mc, odDim * OdDimFilter.brightnessScale(mc));
                           }
                           skyVisited = true;
                           OdStarfield.render(mc, event, axis, (float)(frameTime - odTimeBase), dt);
                           float handover = 0.0F;
                           if (burning) {
                              handover = handoverDue ? 1.0F : 0.0F;
                           } else if (DabrBoost.getStage() == 2) {
                              handover = Math.max(0.0F, 1.0F - DabrBoost.burnoutDecelProgress());
                           }

                           burnoutHandover = handover;
                           if (meteorOn) {
                              OdMeteorFx.render(mc, event, head, axis, (float)(frameTime - odTimeBase), odRamp, odExit);
                           }

                           boolean flameOn = stage3 ? effectEnabled(FxConfig.ENABLE_FIRE, true) : effectEnabled(FxConfig.ENABLE_AURA, true);
                           if (volumesReady && (this.fade > 0.01F || burnoutHandover > 0.01F) && flameOn) {
                              float auraScale = stage3 ? 1.0F : auraSize();
                              float auraOpacity = stage3 ? 1.0F : auraDensity();
                              float airflowLength = 19.0F * this.scale * auraScale * (1.0F + (trailLength() - 1.0F) * stage3Ramp) * (1.0F + 0.5F * handover);
                              float airflowRadius = 3.2F * this.scale * auraScale * (1.0F + 0.08F * handover);
                              float airflowIntensity = this.fade * (2.5F + 1.0F * stage3Ramp) * auraOpacity + 1.3F * handover;
                              airflowWhiten = this.whiten * (1.0F - 0.7F * handover);
                              airflowTint = handover;
                              this.drawVolume(
                                 mc,
                                 event,
                                 head,
                                 axis,
                                 time,
                                 airflowLength,
                                 airflowRadius,
                                 48.0F,
                                 airflowWhiten,
                                 airflowIntensity,
                                 0.0F,
                                 1.0F,
                                 0.0F,
                                 0.0F,
                                 stage3Ramp * sphereAmount()
                              );
                              airflowWhiten = this.whiten;
                              airflowTint = 0.0F;
                           }

                           if (volumesReady && vapourPeak > 0.0F && effectEnabled(FxConfig.ENABLE_VAPOUR, true)) {
                              float t = Math.min(1.0F, vapourAge / vapourDuration);
                              float curveSize = sampleCurve(KEY_SIZE, t);
                              float curveAlpha = sampleCurve(KEY_ALPHA, t);
                              float intensity = vapourPeak * curveAlpha * 0.34F;
                              if (intensity > 0.004F) {
                                 float size = vapourSize * curveSize;
                                 this.drawVolume(
                                    mc,
                                    event,
                                    head.add(vapourOffset),
                                    axis,
                                    time,
                                    5.4F * size,
                                    4.0F * size,
                                    1.7F,
                                    1.0F,
                                    intensity,
                                    0.0F,
                                    1.15F,
                                    2.0F,
                                    vapourSeed,
                                    0.0F
                                 );
                              }
                           }

                           if (volumesReady) {
                              this.drawAberration(mc);
                           }
                        } finally {
                           endPass();
                        }
                     }
                  }
               }

               // The foreground can finish in 0.6 s, before the sky's exponential fade ends.
               // Do not relax any foreground gates or advance the fade twice.
               if (!skyVisited && OdStarfield.needsFrame()) {
                  OdStarfield.renderBackgroundOnly(mc, event, (float)(frameTime - odTimeBase), dt);
               }
            }
         }
      }
   }

   private void drawVolume(
      Minecraft mc,
      RenderLevelStageEvent event,
      Vec3 head,
      Vec3 axis,
      float time,
      float length,
      float radius,
      float flow,
      float whitenAmount,
      float intensity,
      float coneShape,
      float densityMul,
      float disk,
      float seed,
      float sphereStrength
   ) {
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 camPos = camera.getPosition();
      double camDist = camPos.distanceTo(head);
      float firstPerson = (float)Math.max(0.0, Math.min(1.0, (3.0 - camDist) / 1.5));
      Quaternionf localRotation = null;
      Vec3 localCamPos = Vec3.ZERO;
      Vec3 localAxis = axis;
      Vec3 localBodyCentre = null;
      Vec3 bodyCentre = mc.player == null ? head : EffectAnchor.origin(mc.player, event.getCamera().getPartialTickTime(), 0.9);
      Vec3 localHead;
      if (mc.player != null && EffectSpace.active(mc.player)) {
         localRotation = EffectSpace.rotation();
         Vec3 playerPos = mc.player.getPosition(event.getCamera().getPartialTickTime());
         localCamPos = EffectSpace.toLocal(localRotation, camPos.subtract(playerPos));
         localHead = EffectSpace.toLocal(localRotation, head.subtract(playerPos));
         localAxis = EffectSpace.toLocal(localRotation, axis);
         localBodyCentre = EffectSpace.toLocal(localRotation, bodyCentre.subtract(playerPos));
         Vec3 localUp = EffectSpace.up();
         localHead = localUp.scale(0.35).add(localAxis.scale(1.2)).add(EffectOffsets.raw("airflow"));
         if (mc.options.getCameraType().isFirstPerson()) {
            localHead = localCamPos.add(localAxis.scale(2.0));
            localBodyCentre = localCamPos;
         }
      } else {
         localHead = head.subtract(camPos);
         localBodyCentre = bodyCentre.subtract(camPos);
      }

      GL20.glUseProgram(program);
      GL30.glBindVertexArray(vao);
      GL20.glUniform1f(uTime, time);
      GL20.glUniform1f(uIntensity, intensity);
      GL20.glUniform1f(uFlow, flow);
      GL20.glUniform1f(uWhiten, whitenAmount);
      float tintMix = airflowTint;
      GL20.glUniform3f(
         uFlameTint,
         (float)(blueFlameR() + (1.0 - blueFlameR()) * tintMix),
         (float)(blueFlameG() + (0.55 - blueFlameG()) * tintMix),
         (float)(blueFlameB() + (0.18 - blueFlameB()) * tintMix)
      );
      GL20.glUniform1f(uCone, coneShape);
      GL20.glUniform1f(uDensityMul, densityMul);
      GL20.glUniform1f(uDisk, disk);
      GL20.glUniform1f(uSeed, seed);
      float sharpness = 2.35F + (tailSharpness() - 2.35F) * stage3Ramp;
      GL20.glUniform1f(uTailSharpness, sharpness);
      GL20.glUniform1f(uFirstPerson, firstPerson);
      GL20.glUniform1f(uHoleRadius, holeRadius());
      GL20.glUniform1f(uHoleFeather, holeFeather());
      GL20.glUniform1f(uHoleMin, holeMin());
      GL20.glUniform1f(uSphereStrength, sphereStrength * (1.0F - firstPerson));
      GL20.glUniform3f(uSphereCentre, (float)localBodyCentre.x, (float)localBodyCentre.y, (float)localBodyCentre.z);
      GL20.glUniform1f(uSphereRadius, sphereRadius());
      GL20.glUniform1f(uSphereFeather, sphereFeather());
      GL20.glUniform1f(uSphereMin, sphereMin());
      GL20.glUniform3f(uCamPos, (float)localCamPos.x, (float)localCamPos.y, (float)localCamPos.z);
      GL20.glUniform3f(uHead, (float)localHead.x, (float)localHead.y, (float)localHead.z);
      GL20.glUniform3f(uAxis, (float)localAxis.x, (float)localAxis.y, (float)localAxis.z);
      GL20.glUniform1f(uLength, length);
      GL20.glUniform1f(uRadius, radius);
      Matrix3f inverseViewRotation = new Matrix3f().rotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
      Vector3f camForward = inverseViewRotation.transform(new Vector3f(0.0F, 0.0F, -1.0F)).normalize();
      Vector3f camUp = inverseViewRotation.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
      Vector3f camRight = inverseViewRotation.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
      if (camForward.lengthSquared() < 0.5F) {
         camForward = new Vector3f(camera.getLookVector());
         camUp = new Vector3f(camera.getUpVector());
         camRight = new Vector3f(camera.getLeftVector()).negate();
      }

      if (localRotation != null) {
         camForward = localVector(localRotation, camForward);
         camUp = localVector(localRotation, camUp);
         camRight = localVector(localRotation, camRight);
      }

      uploadCameraBasis(camForward, camUp, camRight, uCamRight, uCamUp, uCamForward, uTanHalfFov, uAspect, mc);
      GL11.glDrawArrays(4, 0, 3);
   }

   private static boolean effectEnabled(BooleanValue value, boolean fallback) {
      return !FxConfig.SPEC.isLoaded() || (Boolean)value.get();
   }

   static float holeRadius() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_RADIUS.get()).floatValue() : 0.34F;
   }

   static float holeFeather() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_FEATHER.get()).floatValue() : 0.36F;
   }

   static float holeMin() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_MIN.get()).floatValue() : 0.15F;
   }

   private static float sphereRadius() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_SPHERE_RADIUS.get()).floatValue() : 1.45F;
   }

   private static float sphereFeather() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_SPHERE_FEATHER.get()).floatValue() : 0.25F;
   }

   private static float sphereMin() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.HOLE_SPHERE_MIN.get()).floatValue() : 0.3F;
   }

   private static float sphereAmount() {
      if (!FxConfig.SPEC.isLoaded()) {
         return 1.0F;
      } else {
         return FxConfig.HOLE_SPHERE_ENABLED.get() ? 1.0F : 0.0F;
      }
   }

   private static float auraSize() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.AURA_SIZE.get()).floatValue() : 1.0F;
   }

   private static float auraDensity() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.AURA_DENSITY.get()).floatValue() : 1.0F;
   }

   private static float tailSharpness() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.TAIL_SHARPNESS.get()).floatValue() : 4.2F;
   }

   private static float trailLength() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.TAIL_LENGTH.get()).floatValue() : 1.15F;
   }

   private static float aberration() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.ABERRATION.get()).floatValue() : 1.0F;
   }

   private static float grain() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.GRAIN.get()).floatValue() : 0.05F;
   }

   private static float blueFlame() {
      return FxConfig.SPEC.isLoaded() && FxConfig.BLUE_FLAME.get() ? 1.0F : 0.0F;
   }

   private static float blueFlameR() {
      return FxTheme.r();
   }

   private static float blueFlameG() {
      return FxTheme.g();
   }

   private static float blueFlameB() {
      return FxTheme.b();
   }

   private void drawAberration(Minecraft mc) {
      float amount = aberration();
      if (!(amount <= 0.0F) && !(fxRamp <= 0.02F) && ensureAberrationTexture(mc)) {
         int previous = GL11.glGetInteger(35725);
         boolean depthOn = GL11.glIsEnabled(2929);
         boolean blendOn = GL11.glIsEnabled(3042);
         GL11.glDisable(2929);
         GL11.glDisable(3042);
         GL20.glUseProgram(aberrationProgram);
         GL11.glBindTexture(3553, aberrationTexture);
         GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, aberrationWidth, aberrationHeight);
         GL30.glBindVertexArray(vao);
         GL20.glUniform1i(uScene, 0);
         GL20.glUniform1f(uAberration, amount * fxRamp);
         GL20.glUniform1f(uGrain, grain() * fxRamp);
         GL20.glUniform1f(uGrainSeed, (float)(System.nanoTime() & 65535L) / 65535.0F);
         GL20.glUniform2f(uAberrationRes, aberrationWidth, aberrationHeight);
         GL11.glDrawArrays(4, 0, 3);
         GL30.glBindVertexArray(0);
         GL11.glBindTexture(3553, 0);
         GL20.glUseProgram(previous);
         if (blendOn) {
            GL11.glEnable(3042);
         }

         if (depthOn) {
            GL11.glEnable(2929);
         }
      }
   }

   private static boolean ensureAberrationTexture(Minecraft mc) {
      RenderTarget target = mc.getMainRenderTarget();
      int w = target.width;
      int h = target.height;
      if (w <= 0 || h <= 0) {
         return false;
      } else if (aberrationTexture >= 0 && w == aberrationWidth && h == aberrationHeight) {
         return true;
      } else {
         if (aberrationTexture >= 0) {
            GL11.glDeleteTextures(aberrationTexture);
         }

         aberrationTexture = GL11.glGenTextures();
         GL11.glBindTexture(3553, aberrationTexture);
         GL11.glTexParameteri(3553, 10241, 9729);
         GL11.glTexParameteri(3553, 10240, 9729);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GL11.glTexImage2D(3553, 0, 32856, w, h, 0, 6408, 5121, (ByteBuffer)null);
         GL11.glBindTexture(3553, 0);
         aberrationWidth = w;
         aberrationHeight = h;
         return true;
      }
   }

   private static void updateOdDim(float dt, boolean burning) {
      if (burning) {
         odDim = Math.min(1.0F, odDim + dt / 0.3F);
      } else {
         odDim = odDim + (0.0F - odDim) * Math.min(1.0F, dt * 3.5F);
         if (odDim < 0.004F) {
            odDim = 0.0F;
         }
      }
   }

   private static void beginPass() {
      previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
      previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      previousUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
      GL13.glActiveTexture(GL13.GL_TEXTURE1);
      previousTex1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      GL13.glActiveTexture(GL13.GL_TEXTURE0);
      previousTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      previousDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
      srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
      dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
      srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
      dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
      depthWasEnabled = GL11.glIsEnabled(2929);
      blendWasEnabled = GL11.glIsEnabled(3042);
      cullWasEnabled = GL11.glIsEnabled(2884);
      GL11.glDisable(2929);
      GL11.glDisable(2884);
      GL11.glEnable(3042);
      GL11.glBlendFunc(1, 1);
   }

   private static void endPass() {
      GL30.glBindVertexArray(previousVao);
      GL20.glUseProgram(previousProgram);
      GL13.glActiveTexture(GL13.GL_TEXTURE1);
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTex1);
      GL13.glActiveTexture(GL13.GL_TEXTURE0);
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTex0);
      GL13.glActiveTexture(previousUnit);
      GL11.glDepthMask(previousDepthMask);
      GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
      restoreCapability(GL11.GL_BLEND, blendWasEnabled);
      restoreCapability(GL11.GL_DEPTH_TEST, depthWasEnabled);
      restoreCapability(GL11.GL_CULL_FACE, cullWasEnabled);
   }

   private static void restoreCapability(int cap, boolean enabled) {
      if (enabled) {
         GL11.glEnable(cap);
      } else {
         GL11.glDisable(cap);
      }
   }

   static void uploadCameraBasis(Camera camera, Minecraft mc, int rightLoc, int upLoc, int forwardLoc, int tanLoc, int aspectLoc) {
      Vector3f realForward = new Vector3f();
      Vector3f realUp = new Vector3f();
      Vector3f realRight = new Vector3f();
      stageCameraBasis(realForward, realUp, realRight);
      uploadCameraBasis(realForward, realUp, realRight, rightLoc, upLoc, forwardLoc, tanLoc, aspectLoc, mc);
   }

   static void stageCameraBasis(Vector3f forward, Vector3f up, Vector3f right) {
      Matrix3f inverseView = new Matrix3f().rotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
      forward.set(0.0F, 0.0F, -1.0F);
      up.set(0.0F, 1.0F, 0.0F);
      right.set(1.0F, 0.0F, 0.0F);
      inverseView.transform(forward);
      inverseView.transform(up);
      inverseView.transform(right);
      if (!(forward.lengthSquared() < 1.0E-6F) && !(up.lengthSquared() < 1.0E-6F) && !(right.lengthSquared() < 1.0E-6F)) {
         forward.normalize();
         up.normalize();
         right.normalize();
      } else {
         forward.set(0.0F, 0.0F, -1.0F);
         up.set(0.0F, 1.0F, 0.0F);
         right.set(1.0F, 0.0F, 0.0F);
      }
   }

   static float stageTanHalfFov() {
      return stageTanHalf;
   }

   static void uploadCameraBasis(
      Vector3f forward, Vector3f up, Vector3f right, int rightLoc, int upLoc, int forwardLoc, int tanLoc, int aspectLoc, Minecraft mc
   ) {
      Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
      float tanHalfFov = 1.0F / Math.max(projection.m11(), 1.0E-4F);
      int width = Math.max(mc.getWindow().getWidth(), 1);
      int height = Math.max(mc.getWindow().getHeight(), 1);
      float aspect = (float)width / height;
      GL20.glUniform3f(rightLoc, right.x, right.y, right.z);
      GL20.glUniform3f(upLoc, up.x, up.y, up.z);
      GL20.glUniform3f(forwardLoc, forward.x, forward.y, forward.z);
      GL20.glUniform1f(tanLoc, tanHalfFov);
      GL20.glUniform1f(aspectLoc, aspect);
   }

   private static Vector3f localVector(Quaternionf rotation, Vector3f world) {
      Vec3 local = EffectSpace.toLocal(rotation, new Vec3(world.x, world.y, world.z));
      return new Vector3f((float)local.x, (float)local.y, (float)local.z);
   }

   private static boolean ensureInitialized() {
      if (!failed && program > 0) {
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
               "#version 150\n\nuniform float uTime;\nuniform float uIntensity;\nuniform float uFlow;\nuniform float uWhiten;\nuniform vec3  uFlameTint;\nuniform float uCone;\nuniform float uDensityMul;\nuniform float uDisk;\nuniform float uSeed;\nuniform float uTailSharpness;\nuniform float uHoleRadius;\nuniform float uHoleFeather;\nuniform float uHoleMin;\nuniform float uFirstPerson;\nuniform vec3  uSphereCentre;\nuniform float uSphereRadius;\nuniform float uSphereFeather;\nuniform float uSphereMin;\nuniform float uSphereStrength;\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform vec3  uHead;\nuniform vec3  uAxis;\nuniform float uLength;\nuniform float uRadius;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat hash(vec3 p) {\n    p = fract(p * 0.3183099 + vec3(0.1, 0.2, 0.3));\n    p *= 17.0;\n    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));\n}\n\nfloat vnoise(vec3 x) {\n    vec3 i = floor(x);\n    vec3 f = fract(x);\n    f = f * f * (3.0 - 2.0 * f);\n    return mix(mix(mix(hash(i + vec3(0, 0, 0)), hash(i + vec3(1, 0, 0)), f.x),\n                   mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),\n               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),\n                   mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);\n}\n\nfloat fbm(vec3 p) {\n    float total = 0.0;\n    float amp = 0.55;\n    for (int i = 0; i < 3; i++) {\n        total += vnoise(p) * amp;\n        p *= 2.03;\n        amp *= 0.5;\n    }\n    return total;\n}\n\n// Teardrop for the meteor, straight cone for the condensation cloud.\nfloat envelope(float axial, float cone) {\n    if (axial < 0.0 || axial > 1.0) return 0.0;\n    float head = smoothstep(0.0, 0.05, axial);\n    // The tail exponent is the shape of the needle: a low value bulges the trail out and ends\n    // in a blunt stub, a high value keeps the body fat and then collapses into a point.\n    float teardrop = head * pow(1.0 - axial, uTailSharpness);\n    float conical = smoothstep(0.0, 0.03, axial) * pow(axial, 0.85);\n    return mix(teardrop, conical, cone);\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rayDir = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 centre = uHead - uAxis * (uLength * 0.45);\n    float bound = uLength * 0.55 + uRadius * 2.0;\n    vec3 toCentre = centre - uCamPos;\n    float tMid = dot(toCentre, rayDir);\n    float d2 = dot(toCentre, toCentre) - tMid * tMid;\n    if (d2 > bound * bound) {\n        fragColor = vec4(0.0);\n        return;\n    }\n    float halfSpan = sqrt(max(bound * bound - d2, 0.0));\n    float tStart = max(tMid - halfSpan, 0.0);\n    float tEnd = tMid + halfSpan;\n\n    vec3 helper = abs(uAxis.y) > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);\n    vec3 b1 = normalize(cross(uAxis, helper));\n    vec3 b2 = cross(uAxis, b1);\n\n    const int STEPS = 56;\n    float stepLen = (tEnd - tStart) / float(STEPS);\n    float flow = uTime * uFlow;\n\n    vec3 accum = vec3(0.0);\n\n    for (int i = 0; i < STEPS; i++) {\n        float t = tStart + stepLen * (float(i) + 0.5);\n        vec3 p = uCamPos + rayDir * t;\n\n        vec3 rel = p - uHead;\n        float along = dot(rel, uAxis);\n        float lateral = length(rel - uAxis * along);\n        float axial = -along / uLength;\n\n        float density;\n\n        if (uDisk > 1.5) {\n            // Condensation cone. The old shape was a slab 5.4 blocks across and 2.4 thick, which\n            // reads as a sticker pasted on the aircraft: edge on there is nothing to see and\n            // face on it is a perfect disc. This is a shell that opens backwards from the nose,\n            // so the side view shows a cone with depth and the rear view shows a ring.\n            if (axial < 0.0 || axial > 1.0) continue;\n\n            float coneR = uRadius * pow(axial, 0.55);\n            if (coneR <= 0.001) continue;\n\n            float shellThick = max(coneR * 0.75, 0.36);\n            float shell = 1.0 - smoothstep(0.0, shellThick, abs(lateral - coneR));\n            // Hollow the axis out so the aircraft is framed, not buried.\n            shell *= smoothstep(0.02, 0.32, lateral / max(coneR, 1e-4));\n            if (shell <= 0.001) continue;\n\n            // Thin at the nose, then full almost all the way back and cut off at the tail, so the\n            // funnel stays wide enough to swallow the wings instead of pinching into a spike.\n            float taper = smoothstep(0.0, 0.08, axial) * (1.0 - smoothstep(0.72, 1.0, axial));\n\n            float ang = atan(dot(rel, b2), dot(rel, b1));\n            float phase = axial * 2.6 - uTime * uFlow;\n            float streak = fbm(vec3(cos(ang) * 2.4 + uSeed, sin(ang) * 2.4, phase))\n                         * fbm(vec3(cos(ang) * 5.2, sin(ang) * 5.2 + uSeed, phase * 2.1));\n\n            density = shell * taper * (0.50 + 1.05 * streak) * uDensityMul;\n            density = smoothstep(0.02, 0.46, density);\n        } else if (uDisk > 0.5) {\n            // Condensation disk: a slab perpendicular to the flight direction whose contents\n            // stream outwards from the centre; the rim is angle modulated so it is never a\n            // perfect circle.\n            float halfThick = uLength * 0.5;\n            if (abs(along) > halfThick) continue;\n            if (lateral > uRadius) continue;\n\n            float r01 = lateral / max(uRadius, 1e-4);\n            float ang = atan(dot(rel, b2), dot(rel, b1));\n\n            float rimNoise = fbm(vec3(cos(ang) * 1.7 + uSeed, sin(ang) * 1.7, uSeed * 0.7));\n            float rimScale = 0.80 + 0.34 * rimNoise;\n            float rim = 1.0 - smoothstep(0.42 * rimScale, 1.02 * rimScale, r01);\n            if (rim <= 0.001) continue;\n\n            float slab = 1.0 - smoothstep(0.22, 1.0, abs(along) / max(halfThick, 1e-4));\n\n            float phase = r01 - uTime * uFlow;\n            float streak = fbm(vec3(cos(ang) * 3.0 + uSeed, sin(ang) * 3.0, phase * 2.4))\n                         * fbm(vec3(cos(ang) * 6.5, sin(ang) * 6.5 + uSeed, phase * 5.0));\n\n            density = rim * rim * slab * (0.55 + 1.15 * streak) * uDensityMul;\n            density = smoothstep(0.03, 0.52, density);\n        } else {\n            if (axial < 0.0 || axial > 1.0) continue;\n\n            float radius = uRadius * envelope(axial, uCone);\n            if (radius <= 0.001) continue;\n            if (lateral > radius) continue;\n\n            float radial = 1.0 - lateral / radius;\n\n            vec3 lc = vec3(dot(rel, b1), dot(rel, b2), along);\n            vec3 q = vec3(lc.x * 2.6, lc.y * 2.6, lc.z * 0.55 + flow);\n            float warp = fbm(q * 0.7);\n            vec3 warped = q + vec3(warp * 1.3);\n            float streak = fbm(warped * 1.25) * fbm(warped * vec3(2.6, 2.6, 5.0));\n\n            density = radial * radial * streak * 2.4 * uDensityMul;\n            density *= smoothstep(0.0, 0.05, axial) * pow(1.0 - axial, 1.35);\n            density = smoothstep(0.04, 0.52, density);\n        }\n\n        // Stage 3 only: a spherical window around the pilot's body. A screen space hole cannot do\n        // this in third person - it would cut a disc out of whatever depth happened to sit behind\n        // it, not out of the fire wrapped around the body. This tests the world position of the\n        // sample instead, so the window is a real ball inside the volume and holds up from any\n        // camera angle.\n        if (uSphereStrength > 0.001) {\n            float sd = length(p - uSphereCentre);\n            float sph = smoothstep(uSphereRadius, uSphereRadius + uSphereFeather, sd);\n            density *= mix(1.0, mix(uSphereMin, 1.0, sph), uSphereStrength);\n        }\n\n        // Cockpit window. In first person this volume wraps around the camera, so the densest\n        // part of it sits exactly where the crosshair is. Instead of thinning the whole volume\n        // (which throws away the tension) this carves one feathered hole out of the centre of\n        // the screen: the fog still frames the view, it just stops covering it.\n        float screenR = length((vUv - 0.5) * vec2(uAspect, 1.0)) * 2.0;\n        float hole = smoothstep(uHoleRadius, uHoleRadius + uHoleFeather, screenR);\n        density *= mix(1.0, mix(uHoleMin, 1.0, hole), uFirstPerson);\n\n        if (density <= 0.002) continue;\n\n        float heat = clamp(density * 1.7, 0.0, 1.0);\n        // Everything from the theme colour: dark rim, saturated body, then a hot core pulled\n        // most of the way to white. Keeping that three step relationship is what lets an\n        // arbitrary pick still read as fire.\n        vec3 tint = uFlameTint;\n        vec3 colour = mix(tint * 0.30, tint * 1.05, smoothstep(0.10, 0.55, heat));\n        colour = mix(colour, mix(tint, vec3(1.0), 0.62), smoothstep(0.55, 0.86, heat));\n        colour = mix(colour, mix(tint, vec3(1.0), 0.93), smoothstep(0.86, 1.0, heat));\n\n        colour = mix(colour, vec3(0.88, 0.90, 0.94), uWhiten);\n\n        accum += colour * density * stepLen;\n    }\n\n    accum *= uIntensity;\n    fragColor = vec4(accum, 1.0);\n}\n"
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
               uTime = GL20.glGetUniformLocation(program, "uTime");
               uIntensity = GL20.glGetUniformLocation(program, "uIntensity");
               uFlow = GL20.glGetUniformLocation(program, "uFlow");
               uWhiten = GL20.glGetUniformLocation(program, "uWhiten");
               uFlameTint = GL20.glGetUniformLocation(program, "uFlameTint");
               uCone = GL20.glGetUniformLocation(program, "uCone");
               uDensityMul = GL20.glGetUniformLocation(program, "uDensityMul");
               uDisk = GL20.glGetUniformLocation(program, "uDisk");
               uSeed = GL20.glGetUniformLocation(program, "uSeed");
               uTailSharpness = GL20.glGetUniformLocation(program, "uTailSharpness");
               uHoleRadius = GL20.glGetUniformLocation(program, "uHoleRadius");
               uHoleFeather = GL20.glGetUniformLocation(program, "uHoleFeather");
               uHoleMin = GL20.glGetUniformLocation(program, "uHoleMin");
               uSphereCentre = GL20.glGetUniformLocation(program, "uSphereCentre");
               uSphereRadius = GL20.glGetUniformLocation(program, "uSphereRadius");
               uSphereFeather = GL20.glGetUniformLocation(program, "uSphereFeather");
               uSphereMin = GL20.glGetUniformLocation(program, "uSphereMin");
               uSphereStrength = GL20.glGetUniformLocation(program, "uSphereStrength");
               uFirstPerson = GL20.glGetUniformLocation(program, "uFirstPerson");
               uCamPos = GL20.glGetUniformLocation(program, "uCamPos");
               uCamRight = GL20.glGetUniformLocation(program, "uCamRight");
               uCamUp = GL20.glGetUniformLocation(program, "uCamUp");
               uCamForward = GL20.glGetUniformLocation(program, "uCamForward");
               uTanHalfFov = GL20.glGetUniformLocation(program, "uTanHalfFov");
               uAspect = GL20.glGetUniformLocation(program, "uAspect");
               uHead = GL20.glGetUniformLocation(program, "uHead");
               uAxis = GL20.glGetUniformLocation(program, "uAxis");
               uLength = GL20.glGetUniformLocation(program, "uLength");
               uRadius = GL20.glGetUniformLocation(program, "uRadius");
               int aberrationVertex = compile(
                  35633,
                  "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n"
               );
               int aberrationFragment = compile(
                  35632,
                  "#version 150\n\nuniform sampler2D uScene;\nuniform float uAberration;\nuniform float uGrain;\nuniform float uSeed;\nuniform vec2  uRes;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat hash12(vec2 p) {\n    vec3 p3 = fract(vec3(p.xyx) * 0.1031);\n    p3 += dot(p3, p3.yzx + 33.33);\n    return fract((p3.x + p3.y) * p3.z);\n}\n\nvoid main() {\n    vec2 dir = vUv - 0.5;\n    float r = length(dir);\n    float k = uAberration * (0.22 + r * 1.9) * 0.020;\n    vec2 off = dir * k;\n    vec3 c;\n    c.r = texture(uScene, vUv + off).r;\n    c.g = texture(uScene, vUv).g;\n    c.b = texture(uScene, vUv - off).b;\n    // Film grain, reseeded once per frame. It rides the aberration pass so the stage 3 look\n    // still costs a single full screen draw instead of two.\n    if (uGrain > 0.0) {\n        float n = hash12(vUv * uRes + uSeed) - 0.5;\n        c += n * uGrain;\n    }\n    fragColor = vec4(c, 1.0);\n}\n"
               );
               aberrationProgram = GL20.glCreateProgram();
               GL20.glAttachShader(aberrationProgram, aberrationVertex);
               GL20.glAttachShader(aberrationProgram, aberrationFragment);
               GL20.glLinkProgram(aberrationProgram);
               if (GL20.glGetProgrami(aberrationProgram, 35714) == 0) {
                  throw new IllegalStateException("aberration link failed: " + GL20.glGetProgramInfoLog(aberrationProgram));
               } else {
                  GL20.glDeleteShader(aberrationVertex);
                  GL20.glDeleteShader(aberrationFragment);
                  uScene = GL20.glGetUniformLocation(aberrationProgram, "uScene");
                  uAberration = GL20.glGetUniformLocation(aberrationProgram, "uAberration");
                  uGrain = GL20.glGetUniformLocation(aberrationProgram, "uGrain");
                  uGrainSeed = GL20.glGetUniformLocation(aberrationProgram, "uSeed");
                  uAberrationRes = GL20.glGetUniformLocation(aberrationProgram, "uRes");
                  vao = GL30.glGenVertexArrays();
                  LOG.info("[projectmach] volumetric shader compiled (program {})", program);
                  return true;
               }
            }
         } catch (Throwable var4) {
            failed = true;
            LOG.error("[projectmach] volumetric shader failed", var4);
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
