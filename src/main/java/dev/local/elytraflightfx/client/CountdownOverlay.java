package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CountdownOverlay {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final String VERTEX_SOURCE = "#version 150\n\nin vec2 aPos;\nout vec2 vUv;\n\nvoid main() {\n    vUv = aPos * 0.5 + 0.5;\n    gl_Position = vec4(aPos, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform vec2  uRes;\nuniform float uVignette;\nuniform float uFlash;\nuniform float uHalo;\nuniform float uStarStrength;\nuniform vec3  uStarA;\nuniform vec3  uStarB;\nuniform float uStarSize;\nuniform vec3  uFocus;\nuniform int   uMode;\nuniform sampler2D uScene;\nuniform float uMono;\nuniform float uSeed;\nuniform float uInkThreshold;\nuniform float uInkSoftness;\nuniform float uInkSmear;\nuniform float uInkContrast;\nuniform float uInkEdge;\nuniform float uInkEmit;\nuniform float uAlphaMask;\nuniform vec2  uModelCenter;\nuniform float uModelScale;            uniform float uInvert;\nuniform float uRayWidth;\nuniform float uRayRough;\nuniform float uFlare;\nuniform float uBodyMask;\nuniform float uSpin;\nuniform vec3  uTint;\nuniform float uStarFrame;\nuniform float uBodyYaw;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat L(vec2 uv) {\n    return dot(texture(uScene, uv).rgb, vec3(0.299, 0.587, 0.114));\n}\n\nfloat sdSeg(vec2 p, vec2 a, vec2 b, float r) {\n    vec2 pa = p - a;\n    vec2 ba = b - a;\n    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0E-5), 0.0, 1.0);\n    return length(pa - ba * h) - r;\n}\n\n/** Stylised humanoid, model space: height 1, hips at the origin. */\nfloat sdHumanoid(vec2 p) {\n    vec2 d = abs(p - vec2(0.0, 0.10)) - vec2(0.115, 0.19);\n    float body = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - 0.03;\n    float head = length(p - vec2(0.0, 0.44)) - 0.105;\n    float armL = sdSeg(p, vec2(-0.14, 0.26), vec2(-0.19, -0.02), 0.050);\n    float armR = sdSeg(p, vec2(0.14, 0.26), vec2(0.19, -0.02), 0.050);\n    float legL = sdSeg(p, vec2(-0.065, -0.10), vec2(-0.095, -0.46), 0.055);\n    float legR = sdSeg(p, vec2(0.065, -0.10), vec2(0.095, -0.46), 0.055);\n    return min(min(body, head), min(min(armL, armR), min(legL, legR)));\n}\n\n/**\n * Ink mask: 1 inside the ink, 0 outside. The body path is analytic, so it does not depend on the\n * world at all and its normals are exact. The frame path is the adaptive threshold fallback.\n */\nfloat M(vec2 uv) {\n    if (uBodyMask > 0.5) {\n        vec2 p = (uv - uModelCenter) / max(uModelScale, 0.001);\n        p.y = -p.y;\n        float cs = cos(uBodyYaw), sn = sin(uBodyYaw);\n        p = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);\n        p.x *= uRes.x / max(uRes.y, 1.0);\n        float d = sdHumanoid(p);\n        return 1.0 - smoothstep(-0.006, 0.006, d);\n    }\n    vec2 probe = (1.0 / uRes) * 20.0;\n    float la = 0.25 * (L(uv + vec2(probe.x, 0.0)) + L(uv - vec2(probe.x, 0.0))\n            + L(uv + vec2(0.0, probe.y)) + L(uv - vec2(0.0, probe.y)));\n    float band = mix(0.006, 0.10, clamp(uInkThreshold, 0.0, 1.0));\n    return 1.0 - smoothstep(la - band, la + band, L(uv));\n}\n\nfloat crossStar(vec2 d) {\n    float ax = exp(-abs(d.x) * 210.0) * exp(-abs(d.y) * 3.0);\n    float ay = exp(-abs(d.y) * 210.0) * exp(-abs(d.x) * 3.0);\n    float core = exp(-dot(d, d) * 2000.0);\n    return core * 2.6 + ax + ay;\n}\n\nfloat hash11(float p) {\n    p = fract(p * 0.1031);\n    p *= p + 33.33;\n    p *= p + p;\n    return fract(p);\n}\n\nvec3 starAt(vec3 p, float aspect) {\n    if (p.z <= 0.0) {\n        return vec3(0.0);\n    }\n    vec2 d = (vUv - p.xy) * vec2(aspect, 1.0) * uStarSize;\n    return vec3(0.74, 0.88, 1.0) * crossStar(d);\n}\n\nvoid main() {\n    float aspect = uRes.x / max(uRes.y, 1.0);\n\n    // Everything is measured from the pilot, not from the screen centre: with a shoulder camera\n    // they sit well off centre, so a centred vignette frames empty sky.\n    vec2 centre = uFocus.z > 0.0 ? uFocus.xy : vec2(0.5);\n    vec2 d = (vUv - centre) * vec2(aspect, 1.0);\n    float r = length(d) * 2.0;\n\n    if (uMode == 0) {\n        // Closing vignette around the pilot.\n        float a = uVignette * smoothstep(0.30, 1.25, r);\n        fragColor = vec4(0.0, 0.0, 0.0, a);\n    } else if (uMode == 1) {\n        // The hit frame: a hard white wash over everything.\n        fragColor = vec4(1.0, 1.0, 1.0, uFlash);\n    } else if (uMode == 5) {\n        // Solid card behind the star field. Polarity flips with the strobe.\n        fragColor = vec4(vec3(uInvert), uMono);\n    } else if (uMode == 7) {\n        // Anamorphic style cross flares, the thing that reads as \"Nakamura flash\": a bright core\n        // with a long horizontal and a shorter vertical streak, several of them scattered, plus\n        // one anchored on the pilot with the longest streak.\n        vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);\n        float acc = 0.0;\n        for (int i = 0; i < 6; i++) {\n            float fi = float(i);\n            vec2 c = i == 0\n                    ? (uModelCenter - 0.5) * vec2(aspect, 1.0)\n                    : vec2((hash11(fi * 3.17 + 1.7) - 0.5) * aspect * 1.25,\n                           (hash11(fi * 7.31 + 4.1) - 0.5) * 1.05);\n            float core = mix(60.0, 260.0, hash11(fi * 2.23 + 9.1));\n            float hLen = i == 0 ? 0.90 : mix(0.12, 0.48, hash11(fi * 5.51 + 2.4));\n            float vLen = i == 0 ? 0.34 : mix(0.05, 0.20, hash11(fi * 8.83 + 6.2));\n            float thick = mix(90.0, 210.0, hash11(fi * 4.41 + 3.3));\n            float ang = hash11(fi * 6.61 + 5.5) * 0.6 - 0.3;\n            float cs = cos(ang), sn = sin(ang);\n            vec2 p = (vUv - c - 0.5) * vec2(aspect, 1.0);\n            vec2 pr = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);\n            float corePart = exp(-dot(pr, pr) * core);\n            float hh = exp(-abs(pr.y) * thick) * exp(-abs(pr.x) / hLen);\n            float vv = exp(-abs(pr.x) * thick) * exp(-abs(pr.y) / vLen);\n            acc += corePart * 1.9 + hh * 1.15 + vv * 0.60;\n        }\n        fragColor = vec4(vec3(0.93, 0.96, 1.0) * acc * uFlare * uMono, 1.0);\n    } else if (uMode == 8) {\n        // Three opening frames, ordered left, right, centre, each with one big and one small four\n        // pointed star. The star is a distance field so it keeps a crisp outline, with only a\n        // modest halo - pure Gaussian falloffs turned it into a featureless white blob.\n        vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);\n        float side = uStarFrame < 0.5 ? -0.29 : (uStarFrame < 1.5 ? 0.29 : 0.0);\n        vec2 bigCentre = vec2(side * aspect, 0.05);\n        vec2 smallCentre = bigCentre + vec2(-0.16 * aspect, -0.26);\n\n        float acc = 0.0;\n        for (int s = 0; s < 2; s++) {\n            vec2 c = s == 0 ? bigCentre : smallCentre;\n            float sz = s == 0 ? 0.42 : 0.16;\n            vec2 p = (q - c) / sz;\n            float rot = uSpin * 0.12 + (s == 0 ? 0.0 : 0.6);\n            float cs = cos(rot), sn = sin(rot);\n            vec2 pr = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);\n\n            float r = length(pr);\n            float a4 = atan(pr.y, pr.x);\n            // Thin spikes (high exponent) with an almost zero waist, plus a compact glowing core.\n            // Verified offline before shipping: four long needles, not four petals.\n            float lobe = pow(abs(cos(a4 * 2.0)), 20.0);\n            float radius = 0.015 + 0.985 * lobe;\n            float qq = r / max(radius, 0.001);\n            float body = 1.0 - smoothstep(0.94, 1.0, qq);\n            float coreDisc = 1.0 - smoothstep(0.14, 0.24, r);\n            float glow = exp(-qq * 2.0) * 0.16 * (0.35 + 0.65 * lobe);\n            acc += body + coreDisc * 0.9 + glow;\n        }\n        fragColor = vec4(vec3(1.0) * clamp(acc, 0.0, 1.0) * uMono, 1.0);\n    } else if (uMode == 6) {\n        // Star field, modelled on the reference material: a black frame scattered with white\n        // spiky stars of different sizes, some sharp and some defocused, plus a few long thick\n        // light streaks. No frame capture involved.\n        vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);\n        float acc = 0.0;\n\n        for (int i = 0; i < 11; i++) {\n            float fi = float(i);\n            float sx = hash11(fi * 12.7 + 0.3 + uSeed * 3.0);\n            float sy = hash11(fi * 5.13 + 7.7 + uSeed * 2.0);\n            // The first star sits on the pilot, the rest are scattered and staggered.\n            vec2 c = i == 0\n                    ? (uFocus.xy - 0.5) * vec2(aspect, 1.0)\n                    : vec2((sx - 0.5) * aspect * 1.30, (sy - 0.5) * 1.10);\n            float sz = i == 0\n                    ? 0.34\n                    : mix(0.045, 0.26, pow(hash11(fi * 3.31 + 1.9), 2.2));\n            // Depth of field: some stars are sharp, others are blurred out.\n            float soft = mix(0.15, 1.0, hash11(fi * 8.83 + 2.2));\n\n            vec2 p = q - c;\n            float rr = length(p) / sz;\n            float ang = atan(p.y, p.x);\n            float spikes = 5.0 + floor(hash11(fi * 6.17 + 4.4) * 9.0);\n            // Thin needles: this is what gives the star its spiky silhouette.\n            float thin = pow(abs(cos(ang * spikes * 0.5)),\n                    110.0 - 70.0 * soft);\n            float rays = thin * exp(-rr * (3.2 + 5.5 * soft));\n            float core = exp(-rr * rr * (140.0 - 100.0 * soft));\n            float halo = exp(-rr * rr * 10.0) * 0.22;\n            acc += core * 2.3 + rays * 1.7 + halo;\n        }\n\n        // Long out of focus light bars crossing the frame.\n        for (int i = 0; i < 5; i++) {\n            float fi = float(20 + i);\n            float rot = hash11(fi * 9.1 + 3.3) * 6.2831853;\n            float offs = (hash11(fi * 4.7 + 8.1) - 0.5) * 1.0;\n            float thick = mix(0.004, 0.014, hash11(fi * 2.9 + 5.5));\n            float c = cos(rot), s = sin(rot);\n            vec2 p = vec2(q.x * c - q.y * s, q.x * s + q.y * c);\n            p.y -= offs;\n            float bar = exp(-abs(p.y) / thick) * (1.0 - smoothstep(0.15, 0.75, abs(p.x)));\n            acc += bar * 0.75;\n        }\n\n        // Polarity matched to the card: white stars on black, black stars on white.\n        fragColor = vec4(vec3(1.0 - uInvert), clamp(acc, 0.0, 1.0) * uMono);\n    } else if (uMode == 3) {\n        // Plain inversion filter: read the copied frame and print its negative. No thresholds, no\n        // dependence on brightness, so it works at noon and at night alike.\n        vec3 c = texture(uScene, vUv).rgb;\n        fragColor = vec4(vec3(1.0) - c, 1.0);\n    } else if (uMode == 4) {\n        // Manga impact frame, built the way the real convention works:\n        //   betafrush  - the card is solid ink black with a blank disc in the middle\n        //   unifrush   - chunky spikes climbing out of that blank disc\n        //   shuchusen  - thin wedges converging from the frame edge, wider outside, stopping\n        //                short of the blank so the centre stays empty\n        const float TAU = 6.2831853;\n        // Reseeded every frame, so the fan is redrawn with new lengths, widths and a small\n        // rotation each frame and reads as a snapshot of this instant instead of a logo.\n        float seed = uSeed * 137.0;\n        vec2 d = (vUv - centre) * vec2(aspect, 1.0);\n        float rr = length(d);\n        float ang = atan(d.y, d.x);\n        float a01 = fract(ang / TAU + 0.5 + uSpin);\n\n        // Concentration lines, drawn as irregular brush strokes: fewer of them, all thick, each\n        // with its own width, a taper towards the rim and a broken edge.\n        float lines = 0.0;\n        {\n            float sectors = 52.0;\n            float u = a01 * sectors;\n            float ui = floor(u);\n            float uf = fract(u);\n            float rndW = hash11(ui * 7.73 + 1.31 + seed);\n            // Cubic distribution: most strokes stay modest, but the top few are very wide, which\n            // is what leaves solid black masses near the centre like a drawn manga frame.\n            float halfW = (0.010 + 0.16 * pow(rndW, 3.0)) * uRayWidth;\n            // Thick near the pilot, thin at the rim, like a brush pulled out of the centre.\n            float taper = mix(1.0, 0.15, smoothstep(0.12, 0.90, rr));\n            // Broken edge: the width jumps as it travels outwards.\n            float jag = mix(1.0, 0.62 + 0.38 * hash11(floor(rr * 30.0) * 3.11 + ui + seed),\n                    uRayRough);\n            float w = max(halfW * taper * jag, 0.002);\n            // Anti alias in angle space, otherwise sub pixel strokes turn into dotted moire.\n            float aa = max(fwidth(uf) * 1.5, 0.0008);\n            float body = 1.0 - smoothstep(w - aa, w + aa, abs(uf - 0.5));\n            float reach = 0.62 + 0.38 * hash11(ui * 5.17 + 9.0 + seed);\n            float present = step(0.10, hash11(ui * 2.31 + 4.1 + seed * 0.7));\n            lines = body * present * step(0.135, rr) * step(rr, reach);\n        }\n\n        // Sea urchin spikes: a second, sparser fan of fatter strokes at a different angle offset\n        // and density, so the two layers do not line up into one regular fan.\n        float spikes = 0.0;\n        {\n            float wedges = 46.0;\n            float u = (a01 + 0.013) * wedges;\n            float ui = floor(u);\n            float uf = fract(u);\n            float rndW = hash11(ui * 4.19 + 6.7 + seed * 0.9);\n            float halfW = (0.006 + 0.034 * pow(rndW, 1.6)) * uRayWidth;\n            float taper = mix(0.85, 0.30, smoothstep(0.16, 0.8, rr));\n            float jag = mix(1.0, 0.55 + 0.45 * hash11(floor(rr * 26.0) * 5.7 + ui + seed),\n                    uRayRough);\n            float w = max(halfW * taper * jag, 0.002);\n            float aa = max(fwidth(uf) * 1.5, 0.0008);\n            float body = 1.0 - smoothstep(w - aa, w + aa, abs(uf - 0.5));\n            float start = 0.15;\n            float end = start + 0.18 + 0.62 * hash11(ui * 3.71 + 1.7 + seed * 1.3);\n            float present = step(0.55, hash11(ui * 8.13 + 2.9 + seed));\n            spikes = body * present * step(start, rr) * step(rr, end);\n        }\n\n        // No rosette and no ring: the high frequency cross terms aliased into concentric moire\n        // rings and turned the centre into an eye. The blank disc stays empty on purpose.\n        float mask = clamp(lines * 0.95 + spikes, 0.0, 1.0);\n        fragColor = vec4(vec3(1.0 - uInvert) * uTint, mask * uMono);\n    } else {\n        // Additive glow hugging the pilot, plus the pair of stars at the feet.\n        float halo = exp(-r * r * 3.4) * uHalo;\n        vec3 glow = vec3(0.55, 0.72, 1.0) * halo\n                  + (starAt(uStarA, aspect) + starAt(uStarB, aspect)) * uStarStrength;\n        fragColor = vec4(glow, 1.0);\n    }\n}\n";
   private int program = -1;
   private int vao = -1;
   private int vbo = -1;
   private int uRes = -1;
   private int uVignette = -1;
   private int uFlash = -1;
   private int uHalo = -1;
   private int uStarStrength = -1;
   private int uStarA = -1;
   private int uStarB = -1;
   private int uStarSize = -1;
   private int uFocus = -1;
   private int uMode = -1;
   private int uScene = -1;
   private int uMono = -1;
   private int uSeed = -1;
   private int uInkThreshold = -1;
   private int uInkSoftness = -1;
   private int uInkSmear = -1;
   private int uInkContrast = -1;
   private int uInkEdge = -1;
   private int uInkEmit = -1;
   private int uAlphaMask = -1;
   private int uModelCenter = -1;
   private int uModelScale = -1;
   private int uFlare = -1;
   private int uBodyMask = -1;
   private int uSpin = -1;
   private int uTint = -1;
   private int uStarFrame = -1;
   private int impactFrames;
   private float burstSpin;
   private boolean drawProbed;
   private long lastGateLog;
   private int uBodyYaw = -1;
   private int uInvert = -1;
   private int uRayWidth = -1;
   private int uRayRough = -1;
   private int frameCounter;
   private boolean invertProbed;
   private boolean captureProbed;
   private boolean frameCopied;
   private int monoTexture = -1;
   private int monoWidth;
   private int monoHeight;
   private boolean failed;
   private boolean ready;
   private int flashTicks;
   private static final float IMPACT_VISUAL_TIME_SCALE = 0.5F;
   private int impactTicks;
   private static int chargeOrbCooldown;
   private static float chargeLevel;
   private static float chargePulse;
   private static final Random ORB_RANDOM = new Random();
   private static CountdownOverlay INSTANCE;
   private final Matrix4f levelProjection = new Matrix4f();
   private final Quaternionf levelRotation = new Quaternionf();
   private Vec3 levelCamPos = Vec3.ZERO;
   private boolean levelCaptured;
   private boolean probed;
   private float smoothFocusU = 0.5F;
   private float smoothFocusV = 0.5F;
   private boolean focusInitialised;

   public static boolean impactActive() {
      return INSTANCE != null && INSTANCE.impactTicks > 0;
   }

   public CountdownOverlay() {
      INSTANCE = this;
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            if (event.getStage() == Stage.AFTER_PARTICLES) {
               this.frameCopied = false;
               if (this.impactTicks > 0 && this.ensureMonoTexture(mc)) {
                  GL13.glActiveTexture(33984);
                  GL11.glBindTexture(3553, this.monoTexture);
                  GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.monoWidth, this.monoHeight);
                  GL11.glBindTexture(3553, 0);
                  this.frameCopied = GL11.glGetError() == 0;
                  if (!this.captureProbed) {
                     this.captureProbed = true;
                     ByteBuffer px = BufferUtils.createByteBuffer(4);
                     GL11.glReadPixels(this.monoWidth / 2, this.monoHeight / 2, 1, 1, 6408, 5121, px);
                     LOG.debug(
                        "[projectmach] impact capture probe: captured={} centerRGBA={},{},{},{} invert={} tex={}x{}",
                        new Object[]{
                           this.frameCopied,
                           px.get(0) & 255,
                           px.get(1) & 255,
                           px.get(2) & 255,
                           px.get(3) & 255,
                           invertEnabled(),
                           this.monoWidth,
                           this.monoHeight
                        }
                     );
                  }
               }
            } else if (event.getStage() == Stage.AFTER_LEVEL) {
               this.levelProjection.set(RenderSystem.getProjectionMatrix());
               this.levelRotation.set(mc.gameRenderer.getMainCamera().rotation());
               this.levelCamPos = mc.gameRenderer.getMainCamera().getPosition();
               this.levelCaptured = true;
            }
         }
      }
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (mc.level != null && player != null) {
            if (this.flashTicks > 0) {
               this.flashTicks--;
            }

            if (this.impactTicks > 0) {
               this.impactTicks--;
            }

            int burn = Stage3Sequence.burnTicks();
            if (burn >= 0 && burn <= 4 && this.flashTicks == 0) {
               this.flashTicks = 6;
               int configured = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.IMPACT_TICKS.get() : 14;
               this.impactTicks = Math.max(1, Math.round(configured * 0.5F));
               this.impactFrames = 0;
            }

            tickChargeOrbs();
         }
      }
   }

   private static void tickChargeOrbs() {
      if (Stage3Sequence.getState() != 1) {
         chargeOrbCooldown = 0;
         chargeLevel = 0.0F;
         ChargeOrbRenderer.reset();
      } else {
         int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
         int left = Math.max(0, Stage3Sequence.countdownTicksLeft());
         float progress = 1.0F - Math.min(1.0F, (float)left / total);
         chargeLevel = progress;
         if (chargeOrbCooldown > 0) {
            chargeOrbCooldown--;
         }

         if (chargeOrbCooldown <= 0) {
            float remaining = 1.0F - progress;
            int gap = Math.max(1, Math.round(14.0F * remaining * remaining * remaining + 1.0F));
            float duration = 0.1F + 0.42F * remaining;
            float baseRadius = FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.CHARGE_ORB_RADIUS.get()).floatValue() : 9.0F;
            float variance = FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.CHARGE_ORB_VARIANCE.get()).floatValue() : 4.5F;
            float radius = baseRadius + ORB_RANDOM.nextFloat() * variance;
            ChargeOrbRenderer.spawn(Vec3.ZERO, duration, radius, 0.55F + 0.35F * progress);
            chargeOrbCooldown = gap;
            chargePulse = Math.max(chargePulse, 0.65F + 0.35F * progress);
            if (ORB_RANDOM.nextFloat() < 0.3F) {
               boolean audible = !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get();
               float master = FxConfig.SPEC.isLoaded() ? (float)((Double)FxConfig.MASTER_VOLUME.get()).doubleValue() : 1.0F;
               if (audible) {
                  Minecraft.getInstance()
                     .getSoundManager()
                     .play(
                        SimpleSoundInstance.forUI(
                           (SoundEvent)ElytraFlightFx.COUNTDOWN_CRACKLE.get(), 0.95F + progress * 1.25F, (0.08F + 0.12F * progress) * master
                        )
                     );
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderGui(Post event) {
      if (!ControlPanelScreen.isOpen()) {
         long gateNow = System.currentTimeMillis();
         if (gateNow - this.lastGateLog > 1000L) {
            this.lastGateLog = gateNow;
            LOG.debug("[projectmach] gate: state={} flashTicks={} impactTicks={}", new Object[]{Stage3Sequence.getState(), this.flashTicks, this.impactTicks});
         }

         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (mc.level != null && player != null && mc.screen == null && !mc.isPaused()) {
            boolean counting = Stage3Sequence.getState() == 1;
            float flash = this.flashTicks / 6.0F;
            if (counting || !(flash <= 0.01F) || this.impactTicks > 0) {
               if (this.ensure()) {
                  float charge = 0.0F;
                  if (counting) {
                     int total = Math.max(1, Stage3Sequence.totalCountdownTicks());
                     charge = 1.0F - Math.min(1.0F, (float)Stage3Sequence.countdownTicksLeft() / total);
                  }

                  float ramp = charge * charge;
                  boolean firstPerson = mc.options.getCameraType().isFirstPerson() && (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.FIRST_PERSON_CLEAN.get());
                  float closeUp = firstPerson ? 0.0F : ramp;
                  float vignette = focusVignette() * closeUp + flash * 0.85F;
                  int width = Math.max(mc.getWindow().getWidth(), 1);
                  int height = Math.max(mc.getWindow().getHeight(), 1);
                  float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
                  Vec3 renderPos = player.getPosition(partial);
                  float[] starA = new float[]{0.0F, 0.0F, 0.0F};
                  float[] starB = new float[]{0.0F, 0.0F, 0.0F};
                  boolean firstPersonView = mc.options.getCameraType().isFirstPerson();
                  if (counting && starEnabled()) {
                     starA = firstPersonView ? new float[]{0.5F, 0.5F, 1.0F} : this.project(mc, starAnchor(player, renderPos), width, height);
                  }

                  float starAnim = 0.7F + 0.3F * Math.min(1.0F, charge / 0.85F);
                  if (counting && Stage3Sequence.countdownTicksLeft() <= 20) {
                     long ticks = mc.level == null ? 0L : mc.level.getGameTime();
                     float twinkle = (float)(Math.sin(ticks * 1.1) * 0.5 + 0.5);
                     starAnim *= 0.5F + 0.5F * twinkle;
                  }

                  float starStrength = ramp * 1.75F * starAnim * (1.0F + chargeLevel * 1.8F);
                  float[] raw = this.project(mc, renderPos.add(0.0, 0.95, 0.0), width, height);
                  if (raw[2] > 0.0F) {
                     if (!this.focusInitialised) {
                        this.smoothFocusU = raw[0];
                        this.smoothFocusV = raw[1];
                        this.focusInitialised = true;
                     } else {
                        this.smoothFocusU = this.smoothFocusU + (raw[0] - this.smoothFocusU) * 0.35F;
                        this.smoothFocusV = this.smoothFocusV + (raw[1] - this.smoothFocusV) * 0.35F;
                     }
                  } else if (!this.focusInitialised) {
                     this.smoothFocusU = 0.5F;
                     this.smoothFocusV = 0.5F;
                  }

                  chargePulse *= 0.86F;
                  if (chargePulse < 0.01F) {
                     chargePulse = 0.0F;
                  }

                  float halo = focusHalo() * closeUp * (1.0F + chargePulse * 2.6F);
                  boolean depthWas = GL11.glIsEnabled(2929);
                  boolean blendWas = GL11.glIsEnabled(3042);
                  boolean cullWas = GL11.glIsEnabled(2884);
                  int previousProgram = GL11.glGetInteger(35725);
                  GL11.glDisable(2929);
                  GL11.glDisable(2884);
                  GL11.glEnable(3042);
                  GL20.glUseProgram(this.program);
                  GL30.glBindVertexArray(this.vao);
                  if (!this.drawProbed) {
                     this.drawProbed = true;
                     LOG.debug(
                        "[projectmach] overlay draw probe: vao={} vaoBound={} prog={} counting={} charge={} starStrength={} impactTicks={} flash={}",
                        new Object[]{this.vao, GL11.glGetInteger(34229), this.program, counting, charge, starStrength, this.impactTicks, flash}
                     );
                  }

                  GL20.glUniform2f(this.uRes, width, height);
                  GL20.glUniform1f(this.uVignette, vignette);
                  GL20.glUniform1f(this.uFlash, flash);
                  GL20.glUniform1f(this.uHalo, halo);
                  GL20.glUniform1f(this.uStarStrength, starStrength);
                  GL20.glUniform3f(this.uStarA, starA[0], starA[1], starA[2]);
                  GL20.glUniform3f(this.uStarB, starB[0], starB[1], starB[2]);
                  GL20.glUniform1f(this.uStarSize, starSize());
                  GL20.glUniform3f(this.uFocus, this.smoothFocusU, this.smoothFocusV, 1.0F);
                  if (this.impactTicks > 0) {
                     GL20.glUniform1f(this.uMono, 1.0F);
                     GL20.glUniform1f(this.uSeed, (float)(System.nanoTime() & 65535L) / 65535.0F);
                     float invert = invertEnabled() && (this.impactTicks & 1) == 0 ? 1.0F : 0.0F;
                     GL20.glUniform1f(this.uInvert, invert);
                     if (!this.invertProbed) {
                        this.invertProbed = true;
                        LOG.debug("[projectmach] impact invert: loc={} value={} enabled={}", new Object[]{this.uInvert, invert, invertEnabled()});
                     }

                     boolean negativePhase = (this.impactFrames & 1) == 1;
                     if (negativePhase && this.ensureMonoTexture(mc)) {
                        GL13.glActiveTexture(33984);
                        GL11.glBindTexture(3553, this.monoTexture);
                        GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.monoWidth, this.monoHeight);
                        GL20.glUniform1i(this.uScene, 0);
                        GL11.glBlendFunc(770, 771);
                        GL20.glUniform1i(this.uMode, 3);
                        GL11.glDrawArrays(4, 0, 6);
                        GL11.glBindTexture(3553, 0);
                     } else if (!negativePhase) {
                        GL20.glUniform1i(this.uMode, 1);
                        GL20.glUniform1f(this.uFlash, 0.62F);
                        GL11.glBlendFunc(770, 771);
                        GL11.glDrawArrays(4, 0, 6);
                        GL20.glUniform1f(this.uFlash, flash);
                     }

                     this.impactFrames++;
                  }

                  this.frameCounter++;
                  if (this.impactTicks <= 0) {
                     GL20.glUniform1i(this.uMode, 0);
                     GL11.glDrawArrays(4, 0, 6);
                  }

                  if (flash > 0.01F && this.impactTicks <= 0) {
                     GL20.glUniform1i(this.uMode, 1);
                     GL11.glDrawArrays(4, 0, 6);
                  }

                  if (halo > 0.01F || starStrength > 0.01F) {
                     GL11.glBlendFunc(1, 1);
                     GL20.glUniform1i(this.uMode, 2);
                     GL11.glDrawArrays(4, 0, 6);
                  }

                  GL30.glBindVertexArray(0);
                  GL20.glUseProgram(previousProgram);
                  if (!blendWas) {
                     GL11.glDisable(3042);
                  }

                  if (depthWas) {
                     GL11.glEnable(2929);
                  }

                  if (cullWas) {
                     GL11.glEnable(2884);
                  }
               }
            }
         }
      }
   }

   private float[] project(Minecraft mc, Vec3 world, int width, int height) {
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 camPos = camera.getPosition();
      Vec3 rel = world.subtract(camPos);
      Vector3f basisForward = new Vector3f();
      Vector3f basisUp = new Vector3f();
      Vector3f basisRight = new Vector3f();
      RawMeteorRenderer.stageCameraBasis(basisForward, basisUp, basisRight);
      Vec3 forward = new Vec3(basisForward.x, basisForward.y, basisForward.z);
      Vec3 up = new Vec3(basisUp.x, basisUp.y, basisUp.z);
      Vec3 right = new Vec3(basisRight.x, basisRight.y, basisRight.z);
      double depth = rel.dot(forward);
      if (depth <= 0.1) {
         this.probeOnce(mc, camera, world, "behind", 0.0, 0.0);
         return new float[]{0.0F, 0.0F, 0.0F};
      } else {
         double tanHalf = tanHalfFov(mc);
         double aspect = (double)Math.max(width, 1) / Math.max(height, 1);
         double x = rel.dot(right) / (depth * tanHalf * aspect);
         double y = rel.dot(up) / (depth * tanHalf);
         float u = (float)(x * 0.5 + 0.5);
         float v = (float)(y * 0.5 + 0.5);
         this.probeOnce(mc, camera, world, "ok", u, v);
         return new float[]{u, v, 1.0F};
      }
   }

   private void probeOnce(Minecraft mc, Camera camera, Vec3 world, String state, double u, double v) {
      if (!this.probed) {
         this.probed = true;
         LOG.debug(
            "[projectmach] focus probe: state={} cam=({},{},{}) target=({},{},{}) uv=({},{}) tanHalf={} fovMult={}",
            new Object[]{
               state,
               fmt(camera.getPosition().x),
               fmt(camera.getPosition().y),
               fmt(camera.getPosition().z),
               fmt(world.x),
               fmt(world.y),
               fmt(world.z),
               fmt(u),
               fmt(v),
               fmt(tanHalfFov(mc)),
               fmt(ClientFxHandler.getFovMultiplier())
            }
         );
      }
   }

   private static String fmt(double value) {
      return String.format("%.3f", value);
   }

   private static float tanHalfFov(Minecraft mc) {
      float stage = RawMeteorRenderer.stageTanHalfFov();
      if (stage > 1.0E-4F) {
         return stage;
      } else {
         double base = ((Integer)mc.options.fov().get()).intValue();
         float multiplier = ClientFxHandler.getFovMultiplier();
         if ((!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.FOV_IN_FIRST_PERSON.get() || !mc.options.getCameraType().isFirstPerson())
            && !CameraController.isFlybyActive()) {
            multiplier = Math.max(1.0F, multiplier);
         }

         double effective = base * Math.max(0.2, (double)multiplier);
         effective = Math.min(effective, 178.0);
         return (float)Math.tan(Math.toRadians(effective * 0.5));
      }
   }

   private boolean ensure() {
      if (this.ready) {
         return true;
      } else if (this.failed) {
         return false;
      } else {
         try {
            int vertex = compile(
               35633,
               "#version 150\n\nin vec2 aPos;\nout vec2 vUv;\n\nvoid main() {\n    vUv = aPos * 0.5 + 0.5;\n    gl_Position = vec4(aPos, 0.0, 1.0);\n}\n"
            );
            int fragment = compile(
               35632,
               "#version 150\n\nuniform vec2  uRes;\nuniform float uVignette;\nuniform float uFlash;\nuniform float uHalo;\nuniform float uStarStrength;\nuniform vec3  uStarA;\nuniform vec3  uStarB;\nuniform float uStarSize;\nuniform vec3  uFocus;\nuniform int   uMode;\nuniform sampler2D uScene;\nuniform float uMono;\nuniform float uSeed;\nuniform float uInkThreshold;\nuniform float uInkSoftness;\nuniform float uInkSmear;\nuniform float uInkContrast;\nuniform float uInkEdge;\nuniform float uInkEmit;\nuniform float uAlphaMask;\nuniform vec2  uModelCenter;\nuniform float uModelScale;            uniform float uInvert;\nuniform float uRayWidth;\nuniform float uRayRough;\nuniform float uFlare;\nuniform float uBodyMask;\nuniform float uSpin;\nuniform vec3  uTint;\nuniform float uStarFrame;\nuniform float uBodyYaw;\n\nin vec2 vUv;\nout vec4 fragColor;\n\nfloat L(vec2 uv) {\n    return dot(texture(uScene, uv).rgb, vec3(0.299, 0.587, 0.114));\n}\n\nfloat sdSeg(vec2 p, vec2 a, vec2 b, float r) {\n    vec2 pa = p - a;\n    vec2 ba = b - a;\n    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0E-5), 0.0, 1.0);\n    return length(pa - ba * h) - r;\n}\n\n/** Stylised humanoid, model space: height 1, hips at the origin. */\nfloat sdHumanoid(vec2 p) {\n    vec2 d = abs(p - vec2(0.0, 0.10)) - vec2(0.115, 0.19);\n    float body = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - 0.03;\n    float head = length(p - vec2(0.0, 0.44)) - 0.105;\n    float armL = sdSeg(p, vec2(-0.14, 0.26), vec2(-0.19, -0.02), 0.050);\n    float armR = sdSeg(p, vec2(0.14, 0.26), vec2(0.19, -0.02), 0.050);\n    float legL = sdSeg(p, vec2(-0.065, -0.10), vec2(-0.095, -0.46), 0.055);\n    float legR = sdSeg(p, vec2(0.065, -0.10), vec2(0.095, -0.46), 0.055);\n    return min(min(body, head), min(min(armL, armR), min(legL, legR)));\n}\n\n/**\n * Ink mask: 1 inside the ink, 0 outside. The body path is analytic, so it does not depend on the\n * world at all and its normals are exact. The frame path is the adaptive threshold fallback.\n */\nfloat M(vec2 uv) {\n    if (uBodyMask > 0.5) {\n        vec2 p = (uv - uModelCenter) / max(uModelScale, 0.001);\n        p.y = -p.y;\n        float cs = cos(uBodyYaw), sn = sin(uBodyYaw);\n        p = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);\n        p.x *= uRes.x / max(uRes.y, 1.0);\n        float d = sdHumanoid(p);\n        return 1.0 - smoothstep(-0.006, 0.006, d);\n    }\n    vec2 probe = (1.0 / uRes) * 20.0;\n    float la = 0.25 * (L(uv + vec2(probe.x, 0.0)) + L(uv - vec2(probe.x, 0.0))\n            + L(uv + vec2(0.0, probe.y)) + L(uv - vec2(0.0, probe.y)));\n    float band = mix(0.006, 0.10, clamp(uInkThreshold, 0.0, 1.0));\n    return 1.0 - smoothstep(la - band, la + band, L(uv));\n}\n\nfloat crossStar(vec2 d) {\n    float ax = exp(-abs(d.x) * 210.0) * exp(-abs(d.y) * 3.0);\n    float ay = exp(-abs(d.y) * 210.0) * exp(-abs(d.x) * 3.0);\n    float core = exp(-dot(d, d) * 2000.0);\n    return core * 2.6 + ax + ay;\n}\n\nfloat hash11(float p) {\n    p = fract(p * 0.1031);\n    p *= p + 33.33;\n    p *= p + p;\n    return fract(p);\n}\n\nvec3 starAt(vec3 p, float aspect) {\n    if (p.z <= 0.0) {\n        return vec3(0.0);\n    }\n    vec2 d = (vUv - p.xy) * vec2(aspect, 1.0) * uStarSize;\n    return vec3(0.74, 0.88, 1.0) * crossStar(d);\n}\n\nvoid main() {\n    float aspect = uRes.x / max(uRes.y, 1.0);\n\n    // Everything is measured from the pilot, not from the screen centre: with a shoulder camera\n    // they sit well off centre, so a centred vignette frames empty sky.\n    vec2 centre = uFocus.z > 0.0 ? uFocus.xy : vec2(0.5);\n    vec2 d = (vUv - centre) * vec2(aspect, 1.0);\n    float r = length(d) * 2.0;\n\n    if (uMode == 0) {\n        // Closing vignette around the pilot.\n        float a = uVignette * smoothstep(0.30, 1.25, r);\n        fragColor = vec4(0.0, 0.0, 0.0, a);\n    } else if (uMode == 1) {\n        // The hit frame: a hard white wash over everything.\n        fragColor = vec4(1.0, 1.0, 1.0, uFlash);\n    } else if (uMode == 5) {\n        // Solid card behind the star field. Polarity flips with the strobe.\n        fragColor = vec4(vec3(uInvert), uMono);\n    } else if (uMode == 7) {\n        // Anamorphic style cross flares, the thing that reads as \"Nakamura flash\": a bright core\n        // with a long horizontal and a shorter vertical streak, several of them scattered, plus\n        // one anchored on the pilot with the longest streak.\n        vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);\n        float acc = 0.0;\n        for (int i = 0; i < 6; i++) {\n            float fi = float(i);\n            vec2 c = i == 0\n                    ? (uModelCenter - 0.5) * vec2(aspect, 1.0)\n                    : vec2((hash11(fi * 3.17 + 1.7) - 0.5) * aspect * 1.25,\n                           (hash11(fi * 7.31 + 4.1) - 0.5) * 1.05);\n            float core = mix(60.0, 260.0, hash11(fi * 2.23 + 9.1));\n            float hLen = i == 0 ? 0.90 : mix(0.12, 0.48, hash11(fi * 5.51 + 2.4));\n            float vLen = i == 0 ? 0.34 : mix(0.05, 0.20, hash11(fi * 8.83 + 6.2));\n            float thick = mix(90.0, 210.0, hash11(fi * 4.41 + 3.3));\n            float ang = hash11(fi * 6.61 + 5.5) * 0.6 - 0.3;\n            float cs = cos(ang), sn = sin(ang);\n            vec2 p = (vUv - c - 0.5) * vec2(aspect, 1.0);\n            vec2 pr = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);\n            float corePart = exp(-dot(pr, pr) * core);\n            float hh = exp(-abs(pr.y) * thick) * exp(-abs(pr.x) / hLen);\n            float vv = exp(-abs(pr.x) * thick) * exp(-abs(pr.y) / vLen);\n            acc += corePart * 1.9 + hh * 1.15 + vv * 0.60;\n        }\n        fragColor = vec4(vec3(0.93, 0.96, 1.0) * acc * uFlare * uMono, 1.0);\n    } else if (uMode == 8) {\n        // Three opening frames, ordered left, right, centre, each with one big and one small four\n        // pointed star. The star is a distance field so it keeps a crisp outline, with only a\n        // modest halo - pure Gaussian falloffs turned it into a featureless white blob.\n        vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);\n        float side = uStarFrame < 0.5 ? -0.29 : (uStarFrame < 1.5 ? 0.29 : 0.0);\n        vec2 bigCentre = vec2(side * aspect, 0.05);\n        vec2 smallCentre = bigCentre + vec2(-0.16 * aspect, -0.26);\n\n        float acc = 0.0;\n        for (int s = 0; s < 2; s++) {\n            vec2 c = s == 0 ? bigCentre : smallCentre;\n            float sz = s == 0 ? 0.42 : 0.16;\n            vec2 p = (q - c) / sz;\n            float rot = uSpin * 0.12 + (s == 0 ? 0.0 : 0.6);\n            float cs = cos(rot), sn = sin(rot);\n            vec2 pr = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);\n\n            float r = length(pr);\n            float a4 = atan(pr.y, pr.x);\n            // Thin spikes (high exponent) with an almost zero waist, plus a compact glowing core.\n            // Verified offline before shipping: four long needles, not four petals.\n            float lobe = pow(abs(cos(a4 * 2.0)), 20.0);\n            float radius = 0.015 + 0.985 * lobe;\n            float qq = r / max(radius, 0.001);\n            float body = 1.0 - smoothstep(0.94, 1.0, qq);\n            float coreDisc = 1.0 - smoothstep(0.14, 0.24, r);\n            float glow = exp(-qq * 2.0) * 0.16 * (0.35 + 0.65 * lobe);\n            acc += body + coreDisc * 0.9 + glow;\n        }\n        fragColor = vec4(vec3(1.0) * clamp(acc, 0.0, 1.0) * uMono, 1.0);\n    } else if (uMode == 6) {\n        // Star field, modelled on the reference material: a black frame scattered with white\n        // spiky stars of different sizes, some sharp and some defocused, plus a few long thick\n        // light streaks. No frame capture involved.\n        vec2 q = (vUv - 0.5) * vec2(aspect, 1.0);\n        float acc = 0.0;\n\n        for (int i = 0; i < 11; i++) {\n            float fi = float(i);\n            float sx = hash11(fi * 12.7 + 0.3 + uSeed * 3.0);\n            float sy = hash11(fi * 5.13 + 7.7 + uSeed * 2.0);\n            // The first star sits on the pilot, the rest are scattered and staggered.\n            vec2 c = i == 0\n                    ? (uFocus.xy - 0.5) * vec2(aspect, 1.0)\n                    : vec2((sx - 0.5) * aspect * 1.30, (sy - 0.5) * 1.10);\n            float sz = i == 0\n                    ? 0.34\n                    : mix(0.045, 0.26, pow(hash11(fi * 3.31 + 1.9), 2.2));\n            // Depth of field: some stars are sharp, others are blurred out.\n            float soft = mix(0.15, 1.0, hash11(fi * 8.83 + 2.2));\n\n            vec2 p = q - c;\n            float rr = length(p) / sz;\n            float ang = atan(p.y, p.x);\n            float spikes = 5.0 + floor(hash11(fi * 6.17 + 4.4) * 9.0);\n            // Thin needles: this is what gives the star its spiky silhouette.\n            float thin = pow(abs(cos(ang * spikes * 0.5)),\n                    110.0 - 70.0 * soft);\n            float rays = thin * exp(-rr * (3.2 + 5.5 * soft));\n            float core = exp(-rr * rr * (140.0 - 100.0 * soft));\n            float halo = exp(-rr * rr * 10.0) * 0.22;\n            acc += core * 2.3 + rays * 1.7 + halo;\n        }\n\n        // Long out of focus light bars crossing the frame.\n        for (int i = 0; i < 5; i++) {\n            float fi = float(20 + i);\n            float rot = hash11(fi * 9.1 + 3.3) * 6.2831853;\n            float offs = (hash11(fi * 4.7 + 8.1) - 0.5) * 1.0;\n            float thick = mix(0.004, 0.014, hash11(fi * 2.9 + 5.5));\n            float c = cos(rot), s = sin(rot);\n            vec2 p = vec2(q.x * c - q.y * s, q.x * s + q.y * c);\n            p.y -= offs;\n            float bar = exp(-abs(p.y) / thick) * (1.0 - smoothstep(0.15, 0.75, abs(p.x)));\n            acc += bar * 0.75;\n        }\n\n        // Polarity matched to the card: white stars on black, black stars on white.\n        fragColor = vec4(vec3(1.0 - uInvert), clamp(acc, 0.0, 1.0) * uMono);\n    } else if (uMode == 3) {\n        // Plain inversion filter: read the copied frame and print its negative. No thresholds, no\n        // dependence on brightness, so it works at noon and at night alike.\n        vec3 c = texture(uScene, vUv).rgb;\n        fragColor = vec4(vec3(1.0) - c, 1.0);\n    } else if (uMode == 4) {\n        // Manga impact frame, built the way the real convention works:\n        //   betafrush  - the card is solid ink black with a blank disc in the middle\n        //   unifrush   - chunky spikes climbing out of that blank disc\n        //   shuchusen  - thin wedges converging from the frame edge, wider outside, stopping\n        //                short of the blank so the centre stays empty\n        const float TAU = 6.2831853;\n        // Reseeded every frame, so the fan is redrawn with new lengths, widths and a small\n        // rotation each frame and reads as a snapshot of this instant instead of a logo.\n        float seed = uSeed * 137.0;\n        vec2 d = (vUv - centre) * vec2(aspect, 1.0);\n        float rr = length(d);\n        float ang = atan(d.y, d.x);\n        float a01 = fract(ang / TAU + 0.5 + uSpin);\n\n        // Concentration lines, drawn as irregular brush strokes: fewer of them, all thick, each\n        // with its own width, a taper towards the rim and a broken edge.\n        float lines = 0.0;\n        {\n            float sectors = 52.0;\n            float u = a01 * sectors;\n            float ui = floor(u);\n            float uf = fract(u);\n            float rndW = hash11(ui * 7.73 + 1.31 + seed);\n            // Cubic distribution: most strokes stay modest, but the top few are very wide, which\n            // is what leaves solid black masses near the centre like a drawn manga frame.\n            float halfW = (0.010 + 0.16 * pow(rndW, 3.0)) * uRayWidth;\n            // Thick near the pilot, thin at the rim, like a brush pulled out of the centre.\n            float taper = mix(1.0, 0.15, smoothstep(0.12, 0.90, rr));\n            // Broken edge: the width jumps as it travels outwards.\n            float jag = mix(1.0, 0.62 + 0.38 * hash11(floor(rr * 30.0) * 3.11 + ui + seed),\n                    uRayRough);\n            float w = max(halfW * taper * jag, 0.002);\n            // Anti alias in angle space, otherwise sub pixel strokes turn into dotted moire.\n            float aa = max(fwidth(uf) * 1.5, 0.0008);\n            float body = 1.0 - smoothstep(w - aa, w + aa, abs(uf - 0.5));\n            float reach = 0.62 + 0.38 * hash11(ui * 5.17 + 9.0 + seed);\n            float present = step(0.10, hash11(ui * 2.31 + 4.1 + seed * 0.7));\n            lines = body * present * step(0.135, rr) * step(rr, reach);\n        }\n\n        // Sea urchin spikes: a second, sparser fan of fatter strokes at a different angle offset\n        // and density, so the two layers do not line up into one regular fan.\n        float spikes = 0.0;\n        {\n            float wedges = 46.0;\n            float u = (a01 + 0.013) * wedges;\n            float ui = floor(u);\n            float uf = fract(u);\n            float rndW = hash11(ui * 4.19 + 6.7 + seed * 0.9);\n            float halfW = (0.006 + 0.034 * pow(rndW, 1.6)) * uRayWidth;\n            float taper = mix(0.85, 0.30, smoothstep(0.16, 0.8, rr));\n            float jag = mix(1.0, 0.55 + 0.45 * hash11(floor(rr * 26.0) * 5.7 + ui + seed),\n                    uRayRough);\n            float w = max(halfW * taper * jag, 0.002);\n            float aa = max(fwidth(uf) * 1.5, 0.0008);\n            float body = 1.0 - smoothstep(w - aa, w + aa, abs(uf - 0.5));\n            float start = 0.15;\n            float end = start + 0.18 + 0.62 * hash11(ui * 3.71 + 1.7 + seed * 1.3);\n            float present = step(0.55, hash11(ui * 8.13 + 2.9 + seed));\n            spikes = body * present * step(start, rr) * step(rr, end);\n        }\n\n        // No rosette and no ring: the high frequency cross terms aliased into concentric moire\n        // rings and turned the centre into an eye. The blank disc stays empty on purpose.\n        float mask = clamp(lines * 0.95 + spikes, 0.0, 1.0);\n        fragColor = vec4(vec3(1.0 - uInvert) * uTint, mask * uMono);\n    } else {\n        // Additive glow hugging the pilot, plus the pair of stars at the feet.\n        float halo = exp(-r * r * 3.4) * uHalo;\n        vec3 glow = vec3(0.55, 0.72, 1.0) * halo\n                  + (starAt(uStarA, aspect) + starAt(uStarB, aspect)) * uStarStrength;\n        fragColor = vec4(glow, 1.0);\n    }\n}\n"
            );
            this.program = GL20.glCreateProgram();
            GL20.glAttachShader(this.program, vertex);
            GL20.glAttachShader(this.program, fragment);
            GL20.glBindAttribLocation(this.program, 0, "aPos");
            GL20.glLinkProgram(this.program);
            if (GL20.glGetProgrami(this.program, 35714) == 0) {
               throw new IllegalStateException("overlay link failed: " + GL20.glGetProgramInfoLog(this.program));
            } else {
               GL20.glDeleteShader(vertex);
               GL20.glDeleteShader(fragment);
               this.uRes = GL20.glGetUniformLocation(this.program, "uRes");
               this.uVignette = GL20.glGetUniformLocation(this.program, "uVignette");
               this.uFlash = GL20.glGetUniformLocation(this.program, "uFlash");
               this.uStarStrength = GL20.glGetUniformLocation(this.program, "uStarStrength");
               this.uStarA = GL20.glGetUniformLocation(this.program, "uStarA");
               this.uStarB = GL20.glGetUniformLocation(this.program, "uStarB");
               this.uStarSize = GL20.glGetUniformLocation(this.program, "uStarSize");
               this.uHalo = GL20.glGetUniformLocation(this.program, "uHalo");
               this.uFocus = GL20.glGetUniformLocation(this.program, "uFocus");
               this.uMode = GL20.glGetUniformLocation(this.program, "uMode");
               this.uScene = GL20.glGetUniformLocation(this.program, "uScene");
               this.uMono = GL20.glGetUniformLocation(this.program, "uMono");
               this.uSeed = GL20.glGetUniformLocation(this.program, "uSeed");
               this.uInkThreshold = GL20.glGetUniformLocation(this.program, "uInkThreshold");
               this.uInkSoftness = GL20.glGetUniformLocation(this.program, "uInkSoftness");
               this.uInkSmear = GL20.glGetUniformLocation(this.program, "uInkSmear");
               this.uInkContrast = GL20.glGetUniformLocation(this.program, "uInkContrast");
               this.uInkEdge = GL20.glGetUniformLocation(this.program, "uInkEdge");
               this.uInkEmit = GL20.glGetUniformLocation(this.program, "uInkEmit");
               this.uAlphaMask = GL20.glGetUniformLocation(this.program, "uAlphaMask");
               this.uModelCenter = GL20.glGetUniformLocation(this.program, "uModelCenter");
               this.uModelScale = GL20.glGetUniformLocation(this.program, "uModelScale");
               this.uFlare = GL20.glGetUniformLocation(this.program, "uFlare");
               this.uBodyMask = GL20.glGetUniformLocation(this.program, "uBodyMask");
               this.uSpin = GL20.glGetUniformLocation(this.program, "uSpin");
               this.uTint = GL20.glGetUniformLocation(this.program, "uTint");
               this.uStarFrame = GL20.glGetUniformLocation(this.program, "uStarFrame");
               this.uBodyYaw = GL20.glGetUniformLocation(this.program, "uBodyYaw");
               this.uInvert = GL20.glGetUniformLocation(this.program, "uInvert");
               this.uRayWidth = GL20.glGetUniformLocation(this.program, "uRayWidth");
               this.uRayRough = GL20.glGetUniformLocation(this.program, "uRayRough");
               float[] quad = new float[]{-1.0F, -1.0F, 1.0F, -1.0F, 1.0F, 1.0F, -1.0F, -1.0F, 1.0F, 1.0F, -1.0F, 1.0F};
               this.vao = GL30.glGenVertexArrays();
               this.vbo = GL15.glGenBuffers();
               GL30.glBindVertexArray(this.vao);
               GL15.glBindBuffer(34962, this.vbo);
               MemoryStack stack = MemoryStack.stackPush();

               try {
                  FloatBuffer buffer = stack.mallocFloat(quad.length);
                  buffer.put(quad).flip();
                  GL15.glBufferData(34962, buffer, 35044);
               } catch (Throwable var8) {
                  if (stack != null) {
                     try {
                        stack.close();
                     } catch (Throwable var7) {
                        var8.addSuppressed(var7);
                     }
                  }

                  throw var8;
               }

               if (stack != null) {
                  stack.close();
               }

               GL20.glEnableVertexAttribArray(0);
               GL20.glVertexAttribPointer(0, 2, 5126, false, 8, 0L);
               GL30.glBindVertexArray(0);
               GL15.glBindBuffer(34962, 0);
               this.ready = true;
               return true;
            }
         } catch (Throwable var9) {
            this.failed = true;
            LOG.error("[projectmach] overlay setup failed", var9);
            return false;
         }
      }
   }

   private boolean ensureMonoTexture(Minecraft mc) {
      int w = mc.getMainRenderTarget().width;
      int h = mc.getMainRenderTarget().height;
      if (w <= 0 || h <= 0) {
         return false;
      } else if (this.monoTexture >= 0 && w == this.monoWidth && h == this.monoHeight) {
         return true;
      } else {
         if (this.monoTexture >= 0) {
            GL11.glDeleteTextures(this.monoTexture);
         }

         this.monoTexture = GL11.glGenTextures();
         GL11.glBindTexture(3553, this.monoTexture);
         GL11.glTexParameteri(3553, 10241, 9729);
         GL11.glTexParameteri(3553, 10240, 9729);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GL11.glTexImage2D(3553, 0, 32856, w, h, 0, 6408, 5121, (ByteBuffer)null);
         GL11.glBindTexture(3553, 0);
         this.monoWidth = w;
         this.monoHeight = h;
         LOG.info("[projectmach] monochrome hit texture ready ({}x{})", w, h);
         return true;
      }
   }

   private static int compile(int type, String source) {
      int shader = GL20.glCreateShader(type);
      EffectShaders.setSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, 35713) == 0) {
         throw new IllegalStateException("overlay compile failed: " + GL20.glGetShaderInfoLog(shader));
      } else {
         return shader;
      }
   }

   private static float arcIntensity() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.ARC_INTENSITY.get()).floatValue() : 1.0F;
   }

   private static float focusVignette() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.FOCUS_VIGNETTE.get()).floatValue() : 0.62F;
   }

   private static boolean arcsEnabled() {
      return !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_ARCS.get();
   }

   private static boolean invertEnabled() {
      return FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.IMPACT_INVERT.get();
   }

   private static float cfgFloat(DoubleValue value, float fallback) {
      return FxConfig.SPEC.isLoaded() ? ((Double)value.get()).floatValue() : fallback;
   }

   private static float focusHalo() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.FOCUS_HALO.get()).floatValue() : 0.55F;
   }

   private static float starSize() {
      return FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.FOCUS_STAR_SIZE.get()).floatValue() : 1.15F;
   }

   private static boolean starEnabled() {
      return !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.FOCUS_STAR_ENABLED.get();
   }

   private static Vec3 starAnchor(LocalPlayer player, Vec3 renderPos) {
      double dx = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.FOCUS_STAR_X.get() : 0.0;
      double dy = (FxConfig.SPEC.isLoaded() ? (Double)FxConfig.FOCUS_STAR_Y.get() : 0.9) - 0.9;
      double dz = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.FOCUS_STAR_Z.get() : 0.0;
      Vec3 anchor = renderPos.add(EffectAnchor.modelLocal(player, 0.0, 1.0, 0.0)).add(EffectOffsets.worldOffset(player, "orb"));
      return anchor.add(EffectAnchor.modelLocal(player, dx, dy, dz));
   }
}
