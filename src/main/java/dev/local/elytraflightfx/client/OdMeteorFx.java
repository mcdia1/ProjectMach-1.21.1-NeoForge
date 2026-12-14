package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OdMeteorFx {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static Vec3 prevAxis;
   private static long prevAxisNanos;
   private static final double EDITOR_CAMERA_DISTANCE = 104.7;
   private static final double GAME_FRAMING = 1.0;
   private static final double INNER_CAMERA_DISTANCE = 0.75;
   private static final float INNER_CAMERA_FADE = 0.5F;
   private static final float EDITOR_TAN_HALF_FOV = (float)Math.tan(Math.toRadians(35.0));
   private static final double SCALE_MIN = 0.01;
   private static final double SCALE_MAX = 8.0;
   private static final String WHEEL_ID = "odmeteor";
   private static final double EDITOR_LEN = 90.0;
   private static final double BEND_MAX_SLIP_DEG = 40.0;
   private static final double BEND_GAIN = 1.0;
   private static final float BEND_POW = 1.8F;
   private static final float BEND_TAIL = 0.0F;
   private static final double TURN_LAG_SECONDS = 0.25;
   private static final double SLIP_WEIGHT = 0.5;
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String FRAGMENT_SOURCE = """
      #version 150

                  in vec2 vUv;
                  out vec4 fragColor;

                  uniform vec3  uCamPos;
                  uniform vec3  uCamRight;
                  uniform vec3  uCamUp;
                  uniform vec3  uCamForward;
                  uniform float uTanHalfFov;
                  uniform float uAspect;
                  uniform float uTime;
                  uniform float uRamp;
                  uniform float uS;
                  uniform vec3  uHead;
                  uniform vec3  uAxis;
                  // Turn deformation: lateral direction the beam bends towards (editor units, already scaled by
                  // sin(slip)), how the bend grows along the length, and an extra tail offset in editor units.
                  uniform vec3  uBendVec;
                  uniform float uBendPow;
                  uniform float uBendTail;
                  uniform float uExit;
      uniform float uExitFade;
      uniform float uWarm;
      uniform float uFlare;
      uniform float uFlareSize;
      uniform float uFlareBright;
      // Cockpit window, first person only: carve a feathered hole out of the middle of the screen so
      // the meteor frames the view instead of covering the crosshair. Third person leaves this at 0.
      uniform float uFirstPerson;
      uniform float uHoleRadius;
      uniform float uHoleFeather;
      uniform float uHoleMin;

      // ---- observer side GPU occlusion: the scene depth copy of the frame ----
      uniform sampler2D uDepthTex;
      uniform int   uUseDepth;
      uniform vec2  uScreen;
      uniform float uProj22;
      uniform float uProj32;

                  // ---- tuned values (browser editor JSON), in editor units ----
                  const float GAIN       = 1.0;
                  const float LEN        = 90.0;
                  const float W_HEAD     = 0.73;
                  const float W_TAIL     = 0.30;
                  const float POWER      = 0.20;
                  const float SOFTNESS   = 1.05;
                  const float CORE_B     = 3.61;
                  const float SOFT_B     = 2.37;
                  const float GRAIN      = 0.85;
                  const float GRAIN_SC   = 14.5;
                  const float TAIL_FLOOR = 0.04;
                  const float FLOW_DEN   = 3.19;
                  const float FLOW_SPD   = 40.00;

                  const vec3  BEAM_HEAD  = vec3(0.659, 0.925, 1.000);
                  const vec3  BEAM_TAIL  = vec3(0.169, 0.333, 1.000);


                  const float NEB_B       = 3.00;
                  const float NEB_LEN     = 10.00;
                  const float NEB_WH      = 2.76;
                  const float NEB_WT      = 45.03;
                  const float NEB_WAVE    = 0.35;
                  const float NEB_WSPD    = 32.11;
                  const float NEB_FALL    = 1.70;
                  const float NEB_TEXSPD  = 10.00;
                  const float NEB_NOISE   = 0.61;
                  const float NEB_STRETCH = 5.75;
                  const float NEB_ROLL    = 8.00;
                  const float NEB_TWIST   = 11.32;
                  const vec3  NEB_IN      = vec3(0.435, 0.816, 1.000);
                  const vec3  NEB_OUT     = vec3(0.506, 0.443, 0.996);

                  const float STAR_SIZE   = 3.96;
                  const float STAR_B      = 3.83;
                  const float STAR_FLICK  = 0.55;
                  const float CORE_SIZE   = 1.77;
                  const float RAY_H       = 9.00;
                  const float RAY_V       = 7.00;
                  const float RAY_WH      = 0.69;
                  const float RAY_WV      = 0.33;
                  const float STAR_SHARP  = 0.43;
                  const float HALO_SIZE   = 1.14;
                  const float HALO_B      = 1.38;
                  const float HALO_SOFT   = 0.50;
                  const vec3  STAR_CORE   = vec3(0.949, 0.984, 1.000);
                  const vec3  STAR_HALO   = vec3(0.424, 0.718, 0.996);
                  // Editor axes are X right / Y up / Z along the beam; this pass works in model space
                  // (+Y nose, +Z up), so the editor offset maps through (x, z, -y).
                  const vec3  STAR_OFF    = vec3(0.0, 2.7, 0.0);

                  const int   PHOTON_N          = 57;
                  const float PHOTON_LEN        = 1.65;
                  const float PHOTON_SIZE       = 0.100;
                  const float PHOTON_SPD        = 6.93;
                  const float PHOTON_B          = 16.00;
                  const vec3  PHOTON_COL        = vec3(0.086, 0.267, 0.996);
                  const float PHOTON_GLOW       = 1.10;
                  const float PHOTON_GLOW_SIZE  = 0.61;
                  const float PHOTON_GLOW_STRETCH = 3.00;
                  const vec3  PHOTON_OFF        = vec3(0.00, 0.00, -3.50);
                  const float PHOTON_TRAVEL     = 3.99;
                  const float PHOTON_ANGLE      = 8.90;
                  const float PHOTON_ANGLE_RAND = 1.00;
                  const float PHOTON_SIZE_RAND  = 1.00;

                  float hash1(float n) {
                      return fract(sin(n * 127.1 + 311.7) * 43758.5453);
                  }
                  float hash2(vec2 p) {
                      p = fract(p * vec2(123.34, 456.21));
                      p += dot(p, p + 45.32);
                      return fract(p.x * p.y);
                  }
                  float vn2(vec2 p) {
                      vec2 i = floor(p);
                      vec2 f = fract(p);
                      vec2 u = f * f * (3.0 - 2.0 * f);
                      return mix(mix(hash2(i), hash2(i + vec2(1.0, 0.0)), u.x),
                                 mix(hash2(i + vec2(0.0, 1.0)), hash2(i + vec2(1.0, 1.0)), u.x), u.y);
                  }
                  float fbm2(vec2 p) {
                      float t = 0.0;
                      float a = 0.5;
                      for (int i = 0; i < 3; i++) {
                          t += vn2(p) * a;
                          p *= 2.03;
                          a *= 0.5;
                      }
                      return t;
                  }
                  float starI(vec2 q) {
                      float rr = length(q);
                      vec2 ad = abs(q);
                      float ang = atan(q.y, q.x);
                      float coreS = exp(-rr * 30.0 / max(CORE_SIZE, 0.05)) * 1.7;
                      float hray = exp(-ad.y * max(RAY_WH, 0.05) * 30.0 * STAR_SHARP)
                                 * pow(max(1.0 - ad.x / max(RAY_H, 0.01), 0.0), 1.3);
                      float vray = exp(-ad.x * max(RAY_WV, 0.05) * 30.0 * STAR_SHARP)
                                 * pow(max(1.0 - ad.y / max(RAY_V, 0.01), 0.0), 2.2);
                      float diag = pow(abs(sin(2.0 * ang)), 14.0) * exp(-rr * 6.5) * min(RAY_H, RAY_V) * 0.10;
                      return coreS + hray + vray + diag;
                  }

                  // Turn deformation ("转弯骨骼"). Same skeleton the editor previews (its bendPoints()):
                  //   offset(t) = (length * 0.30 + bendTail) * pow(t, bendPow)
                  // applied along the lateral direction uBendVec, with t = 0 at the head (never bent) and t = 1 at the
                  // beam tail. The editor shades against an 11 point polyline of that curve; the game used to
                  // approximate it with one shifted point, which from the chase camera (looking almost straight down
                  // the beam) looked like only the middle of the beam twisting sideways. It is a polyline again here.
                  vec3 beamPoint(vec3 head, vec3 back, float t) {
                      float grow = pow(clamp(t, 0.0, 1.0), max(uBendPow, 0.4));
                      return head + back * (LEN * t) + uBendVec * ((LEN * 0.30 + uBendTail) * grow);
                  }

                  void main() {
                      // The editor maps its fullscreen triangle exactly like this, see RawMeteorRenderer.
                      vec2 ndc = vUv * 2.0 - 1.0;
                      vec3 rd = normalize(uCamForward
                              + uCamRight * (ndc.x * uTanHalfFov * uAspect)
                              + uCamUp * (ndc.y * uTanHalfFov));
                      vec2 sc2 = vec2(ndc.x * uAspect, ndc.y) * uTanHalfFov;
                      // Distance along this view ray to the closest point of the whole meteor rig: the GPU occlusion
                      // test compares it with the opaque surface the observer already sees at this pixel.
                      float nearestRt = 1.0e9;

                      // The whole rig is authored around the editor camera: divide the head and the camera by
                      // the same scale and the pass renders in editor units no matter how close the game camera
                      // is. Directions stay untouched.
                      float S = max(uS, 1.0e-4);
                      vec3 camPos = uCamPos / S;
                      vec3 head = uHead / S;
                      vec3 back = -uAxis;
                      float ramp = clamp(uRamp, 0.0, 1.5);

                      // ---- closest approach to the bent beam skeleton, segment by segment like the editor ----
                      float sc = 0.0;
                      float dist = 1.0e9;
                      vec3 pBeam = beamPoint(head, back, 0.0);
                      for (int i = 0; i < 10; i++) {
                          vec3 a = beamPoint(head, back, float(i) / 10.0);
                          vec3 b = beamPoint(head, back, float(i + 1) / 10.0);
                          vec3 ab = b - a;
                          float aa = dot(ab, ab);
                          if (aa < 1.0e-8) {
                              continue;
                          }
                          vec3 w0 = a - camPos;
                          float bb = dot(ab, rd);
                          float dd = dot(ab, w0);
                          float ee = dot(rd, w0);
                          float denom = max(aa - bb * bb, 1.0e-5);
                          float sl = clamp((bb * ee - dd) / denom, 0.0, 1.0);
                          vec3 pb = a + ab * sl;
                          float rt = max(dot(pb - camPos, rd), 0.0);
                          vec3 pr = camPos + rd * rt;
                          float d = length(pr - pb);
                          if (d < dist) {
                              dist = d;
                              sc = (float(i) + sl) / 10.0;
                              pBeam = pb;
                              nearestRt = rt > 0.0 ? rt : 1.0e9;
                          }
                      }
                      // The star / flare at the head counts as part of the rig for the occlusion distance.
                      float headRt = max(dot(head - camPos, rd), 0.0);
                      // A distant tail segment cannot put the star in front of a wall.
                      if (dist > 4.0 * mix(W_HEAD, W_TAIL, pow(sc, 0.65))) {
                          nearestRt = headRt;
                      } else {
                          nearestRt = min(nearestRt, headRt);
                      }

                      vec3 accum = vec3(0.0);
                      float grain = fbm2(vec2(sc * GRAIN_SC - uTime * FLOW_SPD * 0.30, dist * 2.2 + uTime * 0.12));
                      float grainAmt = mix(1.0, 0.30 + 1.55 * grain, clamp(GRAIN, 0.0, 1.5) * 0.85);

                      // ---- main beam ----
                      float width = mix(W_HEAD, W_TAIL, pow(sc, 0.65));
                      float safeW = max(width, 1.0e-4);
                      float soft = exp(-pow(dist / (safeW * (1.0 + SOFTNESS * 2.2)), 2.0));
                      float core = exp(-pow(dist / (safeW * 0.22), 2.0));
                      float life = mix(pow(1.0 - sc, POWER), TAIL_FLOOR, smoothstep(0.72, 1.0, sc));
                      life *= 1.0 - smoothstep(0.975, 1.0, sc);
                      float band = 0.5 + 0.5 * sin(sc * FLOW_DEN * 6.2831 - uTime * FLOW_SPD * 2.2);
                      float breathe = 1.0 + 0.10 * sin(sc * 12.0 - uTime * FLOW_SPD * 3.1);
                      vec3 beamCol = mix(BEAM_HEAD, BEAM_TAIL, clamp(sc, 0.0, 1.0));
                      beamCol = mix(beamCol, vec3(1.0, 0.66, 0.30), uWarm);
                      vec3 white = mix(beamCol, vec3(1.0), 0.6 * (1.0 - smoothstep(0.0, 0.5, sc)));
                      accum += white * ((soft * SOFT_B + core * CORE_B) * life * grainAmt * breathe
                              * (0.55 + 0.75 * band)) * ramp;

                      // ---- conical nebula: can run far past the beam tail ----
                      float nebLen = LEN * max(NEB_LEN, 0.05);
                      float nebT = sc;
                      float nebDist = dist;
                      if (nebLen > LEN * 1.001) {
                          // Extend off the last segment of the bent skeleton, exactly like the editor's
                          // bendPoints()[10] - bendPoints()[9] direction, so a turning beam hands over to the haze
                          // without a kink.
                          vec3 tdir = normalize(beamPoint(head, back, 1.0) - beamPoint(head, back, 0.9) + vec3(1.0e-6));
                          vec3 extA = beamPoint(head, back, 1.0);
                          vec3 extB = extA + tdir * (nebLen - LEN);
                          vec3 eab = extB - extA;
                          vec3 ew0 = extA - camPos;
                          float ea = dot(eab, eab);
                          float eb = dot(eab, rd);
                          float ed = dot(eab, ew0);
                          float ee = dot(rd, ew0);
                          float eden = max(ea - eb * eb, 1.0e-5);
                          float es = clamp((eb * ee - ed) / eden, 0.0, 1.0);
                          vec3 epb = extA + eab * es;
                          // Looking along the beam puts the eye inside the long cone. Sampling at
                          // the eye makes all pixels share the same bright, zero-distance point.
                          float slice = min(length(head - camPos) * 0.15, max(dot(extA - camPos, rd), 0.0));
                          float ert = max(dot(epb - camPos, rd), slice);
                          vec3 epr = camPos + rd * ert;
                          float edist = length(epr - epb);
                          float tExt = (LEN + es * (nebLen - LEN)) / nebLen;
                          float tBeamPart = sc * LEN / nebLen;
                          if (edist < nebDist) {
                              nebDist = edist;
                              nebT = tExt;
                          } else {
                              nebT = tBeamPart;
                          }
                          float extWidth = mix(NEB_WH, NEB_WT, pow(clamp(tExt, 0.0, 1.0), 0.65));
                          if (ert > 0.0 && edist < dist && edist < 3.0 * extWidth) {
                              nearestRt = min(nearestRt, ert);
                          }
                      }
                      float coneR = max(mix(NEB_WH, NEB_WT, pow(clamp(nebT, 0.0, 1.0), 0.65)), 1.0e-3);
                      // Ripples: a travelling wave along the cone. Coherent (a sine, not noise), so the amplitude
                      // can be turned up without tearing the silhouette apart.
                      float ripple = sin(nebT * 8.0 - uTime * NEB_WSPD * 0.75);
                      float radialN = nebDist / (coneR * max(0.30, 1.0 + NEB_WAVE * 0.22 * ripple));
                      float neb = exp(-pow(radialN, 2.1)) * pow(max(1.0 - nebT, 0.0), NEB_FALL);
                      // Streaming lanes. The radial frequency is FIXED and only the axial one is divided by the
                      // stretch, so a high stretch gives long unbroken lanes instead of a 17-band moire that
                      // averages back into a smooth glow. The drift is radial on purpose: from the chase camera
                      // the beam axis is the view axis, so axial travel is depth and cannot be seen - the lanes
                      // racing outwards across the cone is what reads as air rushing past. Same math as the editor.
                      float nebStretch = clamp(NEB_STRETCH, 1.0, 10.0);
                      float nebFlowT = uTime * NEB_TEXSPD;
                      // Airflow streaks in world units: one noise cell ~50 格 along the beam, grain stretched
                      // along the axis, scroll in cells per second so the streaks actually race towards the
                      // tail. Two layers at different speeds give the shear.
                      float nebAxial = nebT * nebLen * 0.020 / nebStretch;
                      // Roll: azimuth of the ray's closest point around the beam axis, sampled on a circle
                      // (seamless, atan2 wraps) and advanced by time, so the twist pattern spins. It displaces
                      // the radial texture coordinate, so the streaks are helical and the helix rotates.
                      // Screen space azimuth around the head (a closest-point azimuth clamps at the beam
                      // tail and tears the texture just past it, which is exactly where the twist showed up).
                      vec3 relH = head - camPos;
                      float zcH = max(dot(relH, uCamForward), 0.05);
                      vec2 nebHeadScr = vec2(dot(relH, uCamRight), dot(relH, uCamUp)) / zcH;
                      vec2 dirScr = sc2 - nebHeadScr;
                      float nebAng = atan(dirScr.y, dirScr.x + 1.0e-6);
                      float rollA = uTime * NEB_ROLL;
                      vec2 cir = vec2(cos(nebAng + rollA), sin(nebAng + rollA));
                      float angN = fbm2(cir * 2.40 + vec2(nebAxial * 0.50, 1.30));
                      float nebRadC = radialN * 5.0 + (angN - 0.4375) * NEB_TWIST;
                      float nebWarp = fbm2(vec2(nebRadC * 0.60 + 11.0, nebAxial * 0.45 - nebFlowT * 0.22));
                      float nebShift = (nebWarp - 0.4375) * 1.0;
                      float nebN1 = fbm2(vec2(nebAxial - nebFlowT * 0.85 + nebShift * 0.55,
                                              nebRadC + nebShift * 1.60 - nebFlowT * 0.12));
                      float nebN2 = fbm2(vec2(nebAxial * 2.30 - nebFlowT * 1.25 + 7.0 + nebShift * 1.10,
                                              nebRadC * 2.10 + nebShift * 2.40 + 3.3));
                      float nebTex = clamp(((nebN1 * 0.64 + nebN2 * 0.36) - 0.4375) * 2.2 + 0.5, 0.0, 1.0);
                      neb *= 1.0 + NEB_NOISE * (-0.80 + 1.30 * nebTex);
                      vec3 nebCol = mix(NEB_IN, NEB_OUT, clamp(radialN, 0.0, 1.0));
                      nebCol = mix(nebCol, vec3(1.0, 0.72, 0.36), uWarm);
                      accum += nebCol * neb * NEB_B * ramp;


                      // ---- star head: world sized like the editor, cross rays aligned with the body ----
                      vec3 starPos = head + STAR_OFF;
                      vec3 rel = starPos - camPos;
                      float z = max(dot(rel, uCamForward), 0.05);
                      vec2 headScr = vec2(dot(rel, uCamRight), dot(rel, uCamUp)) / z;
                      vec2 dv = (sc2 - headScr) / max(STAR_SIZE / z, 1.0e-5);
                      vec2 bodyUp = vec2(0.0, 1.0);
                      {
                          vec3 relU = (starPos + vec3(0.0, 0.0, 2.0)) - camPos;
                          float zU = max(dot(relU, uCamForward), 0.05);
                          vec2 scrU = vec2(dot(relU, uCamRight), dot(relU, uCamUp)) / zU;
                          vec2 dirU = scrU - headScr;
                          if (dot(dirU, dirU) > 1.0e-9) {
                              bodyUp = normalize(dirU);
                          }
                      }
                      // rotate into the body frame: rolling banks rolls the star with the aircraft
                      vec2 starQ = vec2(dv.x * bodyUp.y - dv.y * bodyUp.x,
                                        dv.x * bodyUp.x + dv.y * bodyUp.y);
                      float pr = length(starQ);
                      if (pr < 50.0) {
                          float halo = exp(-pow(pr / max(HALO_SIZE * 1.2, 0.05), max(HALO_SOFT, 0.3)));
                          // Same grain sample that flickers the beam at the head, so the cross blinks with it.
                          float headGrain = fbm2(vec2(-uTime * FLOW_SPD * 0.30, uTime * 0.12 + 4.7));
                          float starFlick = mix(1.0, 0.30 + 1.45 * headGrain, STAR_FLICK);
                          vec3 starCoreCol = mix(STAR_CORE, vec3(1.0, 0.82, 0.45), uWarm * 0.85);
                          vec3 starHaloCol = mix(STAR_HALO, vec3(1.0, 0.72, 0.35), uWarm);
                          accum += starCoreCol * starI(starQ) * STAR_B * starFlick * ramp;
                          accum += starHaloCol * halo * HALO_B * STAR_B * 0.55 * starFlick * ramp;
                      }

                      // ---- ignition flare (browser demo): a NEW, much bigger glow with no cut-off at all ----
                      // The star block above is clipped at pr < 50 and its halo saturates at the top of its range, so
                      // scaling it produced a hard edged ball. This is a separate exponential falloff on a much larger
                      // radius, in the same world sized units as pr, so it stays soft at any distance.
                      if (uFlare > 0.001) {
                          float fr = pr / max(uFlareSize, 1.0);
                          float softF = exp(-fr * 1.35) + 0.45 * exp(-fr * 0.45) + 0.22 * exp(-fr * 0.12);
                          float coreF = exp(-fr * fr * 6.0);
                          vec3 flareCol = mix(vec3(1.0, 0.50, 0.14), vec3(1.0, 0.97, 0.90),
                                              clamp(coreF * 1.5, 0.0, 1.0));
                          accum += flareCol * softF * uFlare * uFlareBright * ramp;
                      }

                      // ---- photons: debris ejected from the head in a cone ----
                      // Chips used to travel along the beam with only a sideways nudge, so every trail ran
                      // parallel to it. Each chip now picks an ejection angle and runs along that ray, with its
                      // streak drawn along its own motion direction.
                      int pn = int(clamp(PHOTON_N, 0, 80));
                      vec3 paxis = normalize(back + vec3(1.0e-6));
                      vec3 pn1 = normalize(cross(paxis, abs(paxis.y) < 0.9 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0)));
                      vec3 pn2 = cross(paxis, pn1);
                      float pAng = clamp(PHOTON_ANGLE, 0.0, 90.0) * 0.01745329;
                      for (int i = 0; i < PHOTON_N; i++) {
                          float fi = float(i);
                          float hs = hash1(fi * 3.1 + 1.7);
                          float hb = hash1(fi * 11.9 + 8.3);
                          // Re-roll per emission cycle so a small count still fires in fresh directions.
                          float lifeT = hs + uTime * PHOTON_SPD * (0.35 + 0.8 * hb);
                          float cyc = floor(lifeT);
                          float ph = lifeT - cyc;
                          float ha = hash1(cyc * 2.71 + fi * 7.3 + 4.1);
                          float hc = hash1(cyc * 4.13 + fi * 17.1 + 2.9);
                          float hd = hash1(cyc * 5.77 + fi * 23.7 + 6.7);
                          float he = hash1(cyc * 7.31 + fi * 29.3 + 1.3);
                          float az = hd * 6.28318;
                          vec3 dirW = pn1 * cos(az) + pn2 * sin(az);
                          float ang = pAng * mix(0.35, 1.35, he)
                                  * (1.0 + (hc - 0.5) * 2.0 * PHOTON_ANGLE_RAND);
                          ang = clamp(ang, 0.0, 1.55329);
                          vec3 dir3 = normalize(paxis * cos(ang) + dirW * sin(ang));
                          float distP = ph * LEN * PHOTON_TRAVEL;
                          vec3 pos3 = head + PHOTON_OFF + dir3 * distP;
                          vec3 rp = pos3 - camPos;
                          float rz = max(dot(rp, uCamForward), 0.05);
                          vec2 pw = vec2(dot(rp, uCamRight), dot(rp, uCamUp)) / rz;
                          vec2 dd = (sc2 - pw) * rz;
                          vec2 cdir = vec2(dot(dir3, uCamRight) * uAspect, dot(dir3, uCamUp));
                          if (dot(cdir, cdir) < 1.0e-9) cdir = vec2(0.0, 1.0);
                          cdir = normalize(cdir);
                          float along = dot(dd, cdir);
                          float across = dot(dd, vec2(-cdir.y, cdir.x));
                          float lenRnd = mix(1.0 - PHOTON_SIZE_RAND, 1.0 + PHOTON_SIZE_RAND, hc);
                          float widRnd = mix(1.0 - PHOTON_SIZE_RAND, 1.0 + PHOTON_SIZE_RAND, ha);
                          float len = max(PHOTON_LEN * (0.35 + 1.30 * hc) * lenRnd, 1.0e-3);
                          float wid = max(PHOTON_SIZE * (0.35 + 1.30 * ha) * widRnd, 1.0e-3);
                          float ptail = exp(-pow((along + len * 0.45) / (len * 0.30), 2.0));
                          float phead = exp(-pow((along + len * 0.9) / (wid * 1.6), 2.0));
                          float pg = (ptail * 0.85 + phead * 1.6) * exp(-pow(across / wid, 2.0));
                          float plife = smoothstep(0.0, 0.06, ph) * (1.0 - smoothstep(0.86, 1.0, ph));
                          float glowR = max(PHOTON_GLOW_SIZE * (0.5 + 0.9 * he), 1.0e-3);
                          float glowA = along / (glowR * max(PHOTON_GLOW_STRETCH, 1.0));
                          float glowC = across / glowR;
                          float glow = exp(-(glowA * glowA + glowC * glowC));
                          accum += PHOTON_COL * (pg * plife * PHOTON_B * ramp);
                          accum += mix(PHOTON_COL, vec3(1.0), 0.45) * (glow * plife * PHOTON_GLOW * ramp);
                      }

                      // ---- OVERDRIVE exit burst: warm up, shockwave ring, full screen flash (browser demo) ----
                      if (uExit >= 0.0) {
                          float e = 0.55;
                          float t = clamp(uExit, 0.0, e);
                          float p1 = e * 0.30;
                          float p2 = e * 0.12;
                          float warm = 0.0;
                          float bulge = 1.0;
                          float shock = 0.0;
                          float shockR = 0.0;
                          float flash = 0.0;
                          if (t < p1) {
                              float k = t / p1;
                              warm = k;
                              bulge = 1.0 + 0.45 * k;
                          } else if (t < p1 + p2) {
                              float k = (t - p1) / p2;
                              float kk = pow(k, 0.42);
                              warm = 1.0;
                              bulge = max(0.0, 1.45 - 3.4 * k);
                              shock = 1.0 - 0.15 * k;
                              shockR = 0.5 + 130.0 * kk;
                              flash = 0.10 + 0.5 * k;
                          } else {
                              float k = (t - p1 - p2) / max(0.001, e - p1 - p2);
                              warm = 1.0 - 0.4 * k;
                              bulge = 0.0;
                              shock = 0.85 * (1.0 - k) * (1.0 - k);
                              shockR = 130.0 + 260.0 * k;
                              flash = k;
                          }
                          accum *= bulge;
                          accum = mix(accum, accum * vec3(1.0, 0.72, 0.36), warm * 0.85);
                          float ringD = abs(pr - shockR);
                          float ring = exp(-pow(ringD / 1.2, 2.0))
                                  + 0.45 * exp(-pow(abs(pr - shockR * 0.72) / (1.2 * 1.7), 2.0));
                          accum += vec3(0.65, 0.90, 1.00) * ring * shock * 1.6;
                          float angEx = atan(dv.y, dv.x);
                          float raysEx = pow(0.5 + 0.5 * sin(angEx * 9.0 + uTime * 3.0), 6.0);
                          accum += vec3(1.0, 0.92, 0.80) * flash * (0.35 + 0.65 * raysEx) * exp(-pr * 0.02) * 2.0;
                      }
                      accum *= uExitFade;
                      accum *= GAIN;
                      // Keep additive light below saturation inside the wake, without dimming side views.
                      float axial = dot(relH, uAxis) / max(length(relH), 1.0e-5);
                      float inside = smoothstep(0.96, 0.999, axial);
                      float peak = max(accum.r, max(accum.g, accum.b));
                      accum = mix(accum, accum / (1.0 + peak), inside * (1.0 - clamp(uFlare, 0.0, 1.0)));
                      if (uFirstPerson > 0.001 && uHoleRadius > 0.0) {
                          float screenR = length((vUv - 0.5) * vec2(uAspect, 1.0)) * 2.0;
                          float holeFade = smoothstep(uHoleRadius, uHoleRadius + uHoleFeather, screenR);
                          accum *= mix(1.0, mix(uHoleMin, 1.0, holeFade), uFirstPerson);
                      }
                      // ---- GPU occlusion (observer side): if the closest point of the whole rig on this view ray is
                      // behind the opaque surface the observer already sees, none of the meteor can be in front of it.
                      //
                      // The exit burst / flare is the exception the pilot caught: it is a wide screen space flash around
                      // the head, so on those pixels the beam skeleton is nowhere near and nearestRt stays at 1e9 -
                      // which used to skip the test entirely and paint the flash straight through a hill. While the
                      // burst is up, compare the depth of the head itself instead.
                      if (uUseDepth == 1) {
                          float sampleD = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;
                          if (sampleD < 0.99999) {
                              float zNdc = sampleD * 2.0 - 1.0;
                              float denom = zNdc + uProj22;
                              if (abs(denom) > 1.0e-5) {
                                  float sceneD = uProj32 / denom;
                                  float occlRt = nearestRt;
                                  if (uExit >= 0.0 || uFlare > 0.001) {
                                      occlRt = max(dot(head - camPos, rd), 0.0);
                                  }
                                  if (occlRt < 1.0e8) {
                                      float viewD = occlRt * S * max(dot(rd, uCamForward), 1.0e-3);
                                      if (viewD > sceneD + 0.30 + 0.0020 * sceneD) {
                                          fragColor = vec4(0.0);
                                          return;
                                      }
                                  }
                              }
                          }
                      }
                      if (accum.r + accum.g + accum.b < 0.002) {
                          discard;
                      }
                      fragColor = vec4(accum, clamp(accum.r + accum.g + accum.b, 0.0, 1.0));
                  }
      """;
   private static long lastProbeNanos = 0L;
   private static int program = -1;
   private static boolean failed;
   private static int uCamPos = -1;
   private static int uCamRight = -1;
   private static int uCamUp = -1;
   private static int uCamForward = -1;
   private static int uTan = -1;
   private static int uAspect = -1;
   private static int uTime = -1;
   private static int uRamp = -1;
   private static int uS = -1;
   private static int uHead = -1;
   private static int uAxis = -1;
   private static int uBendVec = -1;
   private static int uBendPow = -1;
   private static int uBendTail = -1;
   private static final float WARM_START_SECONDS = 12.0F;
   private static final float WARM_RAMP_SECONDS = 2.0F;
   private static final float FLASH_SECONDS = 17.85F;
   private static final float FLASH_RISE_SECONDS = 0.03F;
   private static final float FLASH_DECAY_SECONDS = 0.42F;
   private static final float FLARE_SIZE = 126.0F;
   private static final float FLARE_BRIGHT = 5.2F;
   private static final float FLARE_AMOUNT = 1.0F;
   private static int uExit = -1;
   private static int uExitFade = -1;
   private static int uWarm = -1;
   private static int uFlare = -1;
   private static int uFlareSize = -1;
   private static int uFlareBright = -1;
   private static int uFirstPerson = -1;
   private static int uHoleRadius = -1;
   private static int uHoleFeather = -1;
   private static int uHoleMin = -1;
   private static int uDepthTex = -1;
   private static int uUseDepth = -1;
   private static int uScreen = -1;
   private static int uProj22 = -1;
   private static int uProj32 = -1;
   private static int vao = -1;
   private static int remoteSceneDepth = -1;
   private static int remoteSceneWidth = 1;
   private static int remoteSceneHeight = 1;
   private static boolean exitStarted;
   private static long exitStartMillis;
   private static float lastScale = 0.04775549F;
   private static float lastCamDist = 5.0F;
   private static boolean localExitSoundPlayed;

   private OdMeteorFx() {
   }

   public static void setRemoteSceneDepth(int texture, int width, int height) {
      remoteSceneDepth = texture;
      remoteSceneWidth = Math.max(1, width);
      remoteSceneHeight = Math.max(1, height);
   }

   private static void uploadOcclusion(int depthTexture, int width, int height, Matrix4f projection) {
      GL20.glUniform1i(uUseDepth, depthTexture > 0 ? 1 : 0);
      GL20.glUniform1i(uDepthTex, 1);
      GL20.glUniform2f(uScreen, Math.max(1, width), Math.max(1, height));
      GL20.glUniform1f(uProj22, projection.m22());
      GL20.glUniform1f(uProj32, projection.m32());
      GL13.glActiveTexture(33985);
      GL11.glBindTexture(3553, depthTexture > 0 ? depthTexture : 0);
      GL13.glActiveTexture(33984);
   }

   private static int link(String vs, String fs) {
      boolean ok = true;
      int v = GL20.glCreateShader(35633);
      EffectShaders.setSource(v, vs);
      GL20.glCompileShader(v);
      if (GL20.glGetShaderi(v, 35713) == 0) {
         LOG.error("[projectmach] od meteor vertex shader: {}", GL20.glGetShaderInfoLog(v));
         ok = false;
      }

      int f = GL20.glCreateShader(35632);
      EffectShaders.setSource(f, fs);
      GL20.glCompileShader(f);
      if (GL20.glGetShaderi(f, 35713) == 0) {
         LOG.error("[projectmach] od meteor fragment shader: {}", GL20.glGetShaderInfoLog(f));
         ok = false;
      }

      int p = GL20.glCreateProgram();
      GL20.glAttachShader(p, v);
      GL20.glAttachShader(p, f);
      GL20.glLinkProgram(p);
      if (GL20.glGetProgrami(p, 35714) == 0) {
         LOG.error("[projectmach] od meteor link: {}", GL20.glGetProgramInfoLog(p));
         ok = false;
      }

      GL20.glDeleteShader(v);
      GL20.glDeleteShader(f);
      if (!ok) {
         GL20.glDeleteProgram(p);
         return -1;
      } else {
         return p;
      }
   }

   private static float clamp01(float value) {
      return value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
   }

   private static int location(String name) {
      return GL20.glGetUniformLocation(program, name);
   }

   public static boolean ensureInitialized() {
      if (!failed && program > 0) {
         return true;
      } else if (failed) {
         return false;
      } else {
         try {
            program = link(VERTEX_SOURCE, FRAGMENT_SOURCE);
            if (program <= 0) {
               failed = true;
               LOG.error("[projectmach] od meteor pass disabled: the shader would not build (see above)");
               return false;
            } else {
               uCamPos = location("uCamPos");
               uCamRight = location("uCamRight");
               uCamUp = location("uCamUp");
               uCamForward = location("uCamForward");
               uTan = location("uTanHalfFov");
               uAspect = location("uAspect");
               uTime = location("uTime");
               uRamp = location("uRamp");
               uS = location("uS");
               uHead = location("uHead");
               uAxis = location("uAxis");
               uBendVec = location("uBendVec");
               uBendPow = location("uBendPow");
               uBendTail = location("uBendTail");
               uExit = location("uExit");
               uExitFade = location("uExitFade");
               uWarm = location("uWarm");
               uFlare = location("uFlare");
               uFlareSize = location("uFlareSize");
               uFlareBright = location("uFlareBright");
               uFirstPerson = location("uFirstPerson");
               uHoleRadius = location("uHoleRadius");
               uHoleFeather = location("uHoleFeather");
               uHoleMin = location("uHoleMin");
               uDepthTex = location("uDepthTex");
               uUseDepth = location("uUseDepth");
               uScreen = location("uScreen");
               uProj22 = location("uProj22");
               uProj32 = location("uProj32");
               vao = GL30.glGenVertexArrays();
               LOG.info("[projectmach] od meteor shader compiled (program {})", program);
               return true;
            }
         } catch (Throwable var1) {
            failed = true;
            LOG.error("[projectmach] od meteor init failed", var1);
            return false;
         }
      }
   }

   private static Vector3f localVector(Quaternionf rotation, Vector3f world) {
      Vec3 local = EffectSpace.toLocal(rotation, new Vec3(world.x, world.y, world.z));
      return new Vector3f((float)local.x, (float)local.y, (float)local.z);
   }

   public static void render(Minecraft mc, RenderLevelStageEvent event, Vec3 head, Vec3 axis, float time, float ramp, float exitSec) {
      if (ensureInitialized() && mc != null && mc.player != null) {
         float shakeAmp = (float)(FxConfig.SPEC.isLoaded() && ClientFxHandler.odShakeEnabled() ? (Double)FxConfig.OD_METEOR_SHAKE.get() : 0.0);
         shakeAmp *= Math.min(1.0F, ramp);
         if (shakeAmp > 0.001F) {
            double st = time * 41.0;
            head = head.add(
               new Vec3(Math.sin(st * 1.7) + 0.6 * Math.sin(st * 4.3 + 1.1), Math.cos(st * 2.1) + 0.6 * Math.cos(st * 5.1 + 2.3), Math.sin(st * 3.3 + 0.7))
                  .scale(shakeAmp * 0.5)
            );
            axis = axis.add(new Vec3(Math.sin(st * 2.9), Math.cos(st * 3.7), Math.sin(st * 1.3)).scale(shakeAmp * 0.02)).normalize();
         }

         Camera camera = event.getCamera();
         Vec3 camPos = camera.getPosition();
         boolean cockpit = mc.options.getCameraType().isFirstPerson();
         double camDistWorld = cockpit ? 2.0 : camPos.distanceTo(head);
         lastCamDist = (float)Math.max(1.0, camDistWorld);
         float firstPerson = cockpit ? 1.0F : 0.0F;
         Vec3 localCamPos = Vec3.ZERO;
         Vec3 localAxis = axis;
         Quaternionf localRotation = null;
         LocalPlayer player = mc.player;
         Vec3 playerPos = player.getPosition(camera.getPartialTickTime());
         Vec3 localHead;
         if (EffectSpace.active(player)) {
            localRotation = EffectSpace.rotation();
            localCamPos = EffectSpace.toLocal(localRotation, camPos.subtract(playerPos));
            localAxis = EffectSpace.toLocal(localRotation, axis);
            Vec3 localUp = EffectSpace.up();
            localHead = localUp.scale(0.35).add(localAxis.scale(1.2)).add(EffectOffsets.raw("airflow")).add(EffectOffsets.raw("odmeteor"));
         } else {
            localHead = head.add(EffectOffsets.worldOffset(player, "odmeteor")).subtract(camPos);
            localCamPos = Vec3.ZERO;
         }

         if (cockpit) {
            localHead = localCamPos.add(localAxis.scale(camDistWorld));
         }
         Matrix3f inverseViewRotation = new Matrix3f(event.getModelViewMatrix()).invert();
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

         Matrix4f lens = event.getProjectionMatrix();
         float tanLens = 1.0F / Math.max(lens.m11(), 1.0E-4F);
         float fovComp = Math.max(0.25F, Math.min(6.0F, tanLens / EDITOR_TAN_HALF_FOV));
         float scale = (float)Math.max(0.01, Math.min(8.0, 1.0 * camDistWorld / 104.7 * fovComp * EffectOffsets.scale("odmeteor")));
         lastScale = scale;
         float rampUse = ramp;
         if (!(rampUse <= 0.002F)) {
            Vec3 bendLocal = Vec3.ZERO;
            double slipRight = 0.0;
            double slipUp = 0.0;
            double yawRate = 0.0;
            double pitchRate = 0.0;
            if (player != null) {
               Vec3 look = player.getLookAngle();
               Vec3 bodyRight = EffectAnchor.right(player);
               Vec3 bodyUp = EffectAnchor.up(player);
               long now = System.nanoTime();
               if (prevAxis != null && now - prevAxisNanos > 1000000L && now - prevAxisNanos < 200000000L) {
                  double dt = (now - prevAxisNanos) / 1.0E9;
                  Vec3 omega = prevAxis.cross(axis).scale(1.0 / dt);
                  yawRate = omega.dot(bodyUp);
                  pitchRate = omega.dot(bodyRight);
                  if (!Double.isFinite(yawRate)) {
                     yawRate = 0.0;
                  }

                  if (!Double.isFinite(pitchRate)) {
                     pitchRate = 0.0;
                  }
               }

               prevAxis = axis;
               prevAxisNanos = now;
               double maxSlant = Math.sin(Math.toRadians(40.0));
               slipRight = Math.max(-maxSlant, Math.min(maxSlant, look.dot(bodyRight)));
               slipUp = Math.max(-maxSlant, Math.min(maxSlant, look.dot(bodyUp)));
               double yawLag = Math.max(-maxSlant, Math.min(maxSlant, yawRate * 0.25));
               double pitchLag = Math.max(-maxSlant, Math.min(maxSlant, pitchRate * 0.25));
               Vec3 bendWorld = bodyRight.scale(-(slipRight * 0.5 + yawLag) * 1.0).add(bodyUp.scale(-(slipUp * 0.5 + pitchLag) * 1.0));
               if (bendWorld.length() > maxSlant) {
                  bendWorld = bendWorld.normalize().scale(maxSlant);
               }

               bendLocal = localRotation != null ? EffectSpace.toLocal(localRotation, bendWorld) : bendWorld;
            } else {
               prevAxis = null;
            }

            float shaderTime = time * 3.0F;
            if (System.nanoTime() - lastProbeNanos > 1000000000L) {
               lastProbeNanos = System.nanoTime();
               Matrix4f probeProjection = lens;
               float tanHalfProbe = 1.0F / Math.max(probeProjection.m11(), 1.0E-4F);
               float aspectNow = (float)Math.max(mc.getWindow().getWidth(), 1) / Math.max(mc.getWindow().getHeight(), 1);
               Vec3 right3 = new Vec3(camRight.x, camRight.y, camRight.z);
               Vec3 up3 = new Vec3(camUp.x, camUp.y, camUp.z);
               Vec3 fwd3 = new Vec3(camForward.x, camForward.y, camForward.z);
               Vec3 rel = localHead.subtract(localCamPos);
               float zc = (float)rel.dot(fwd3);
               float nx = zc > 0.05F ? (float)rel.dot(right3) / (zc * tanHalfProbe * aspectNow) : Float.NaN;
               float ny = zc > 0.05F ? (float)rel.dot(up3) / (zc * tanHalfProbe) : Float.NaN;
               Vec3 tail = localHead.subtract(localAxis.scale(90.0 * scale));
               Vec3 relT = tail.subtract(localCamPos);
               float zt = (float)relT.dot(fwd3);
               float nxT = zt > 0.05F ? (float)relT.dot(right3) / (zt * tanHalfProbe * aspectNow) : Float.NaN;
               float nyT = zt > 0.05F ? (float)relT.dot(up3) / (zt * tanHalfProbe) : Float.NaN;
               LOG.info(
                  "[projectmach] od_meteor probe t={} ramp={} space={} dist={} scale={} fov={} headZ={} headNdc=({},{}) tailZ={} tailNdc=({},{}) bend=({},{})",
                  new Object[]{
                     String.format("%.2f", shaderTime),
                     String.format("%.2f", rampUse),
                     EffectSpace.active(player) ? "model" : "world",
                     String.format("%.1f", camDistWorld),
                     String.format("%.3f", scale),
                     String.format("%.1f", 2.0 * Math.toDegrees(Math.atan(tanHalfProbe))),
                     String.format("%.2f", zc),
                     String.format("%.2f", nx),
                     String.format("%.2f", ny),
                     String.format("%.2f", zt),
                     String.format("%.2f", nxT),
                     String.format("%.2f", nyT),
                     String.format("%.2f", slipRight),
                     String.format("%.2f", slipUp)
                  }
               );
            }

            float width = mc.getWindow().getWidth();
            float height = Math.max(1.0F, (float)mc.getWindow().getHeight());
            float aspect = width / height;
            int sceneDepth = ContrailRenderer.requestEffectSceneDepth(mc);
            int sceneW = ContrailRenderer.effectDepthWidth();
            int sceneH = ContrailRenderer.effectDepthHeight();
            int previousActiveTexture = GL11.glGetInteger(34016);
            GL13.glActiveTexture(33985);
            int previousTexture1 = GL11.glGetInteger(32873);
            GL13.glActiveTexture(previousActiveTexture);
            GL20.glUseProgram(program);
            GL20.glUniform3f(uCamPos, (float)localCamPos.x, (float)localCamPos.y, (float)localCamPos.z);
            GL20.glUniform3f(uCamRight, camRight.x(), camRight.y(), camRight.z());
            GL20.glUniform3f(uCamUp, camUp.x(), camUp.y(), camUp.z());
            GL20.glUniform3f(uCamForward, camForward.x(), camForward.y(), camForward.z());
            GL20.glUniform1f(uTan, tanLens);
            GL20.glUniform1f(uAspect, aspect);
            GL20.glUniform1f(uTime, shaderTime);
            GL20.glUniform1f(uExit, exitSec);
            float odElapsed = (DabrBoost.stage3WindowTicks() - DabrBoost.stage3TicksLeftNow()) / 20.0F + camera.getPartialTickTime() / 20.0F;
            float window = DabrBoost.stage3WindowTicks() / 20.0F;
            float warm = clamp01((odElapsed - (window - 6.0F)) / 2.0F);
            float flashAge;
            if (odElapsed >= window - 0.15F) {
               long nowMillis = System.currentTimeMillis();
               if (!exitStarted) {
                  exitStarted = true;
                  exitStartMillis = nowMillis;
               }

               flashAge = (float)(nowMillis - exitStartMillis) / 1000.0F;
            } else {
               exitStarted = false;
               flashAge = -1.0F;
            }

            float flare = 0.0F;
            float exitFade = 1.0F;
            if (flashAge > 0.0F) {
               flare = flashAge < 0.03F ? flashAge / 0.03F : Math.max(0.0F, 1.0F - (flashAge - 0.03F) / 0.42F);
               exitFade = Math.max(0.0F, 1.0F - flashAge / 0.42F);
            }

            GL20.glUniform1f(uWarm, warm);
            GL20.glUniform1f(uExitFade, exitFade);
            GL20.glUniform1f(uFlare, flare * 1.0F);
            GL20.glUniform1f(uFlareSize, 126.0F);
            GL20.glUniform1f(uFlareBright, 5.2F);
            GL20.glUniform1f(uRamp, rampUse);
            GL20.glUniform1f(uS, scale);
            GL20.glUniform3f(uHead, (float)localHead.x, (float)localHead.y, (float)localHead.z);
            GL20.glUniform3f(uAxis, (float)localAxis.x, (float)localAxis.y, (float)localAxis.z);
            GL20.glUniform3f(uBendVec, (float)bendLocal.x, (float)bendLocal.y, (float)bendLocal.z);
            GL20.glUniform1f(uBendPow, 1.8F);
            GL20.glUniform1f(uBendTail, 0.0F);
            GL20.glUniform1f(uFirstPerson, firstPerson);
            GL20.glUniform1f(uHoleRadius, RawMeteorRenderer.holeRadius());
            GL20.glUniform1f(uHoleFeather, RawMeteorRenderer.holeFeather());
            GL20.glUniform1f(uHoleMin, RawMeteorRenderer.holeMin());
            uploadOcclusion(sceneDepth, sceneW, sceneH, lens);
            boolean depth = GL11.glIsEnabled(2929);
            boolean cull = GL11.glIsEnabled(2884);
            GL11.glDisable(2929);
            GL11.glDisable(2884);
            GL11.glEnable(3042);
            GL11.glBlendFunc(1, 1);
            GL11.glDepthMask(false);
            GL13.glActiveTexture(33984);
            GL11.glBindTexture(3553, 0);
            GL30.glBindVertexArray(vao);
            GL11.glDrawArrays(4, 0, 3);
            OdExitRays.setOcclusionDepth(sceneDepth, sceneW, sceneH);
            OdExitRays.draw(localHead, localCamPos, camRight, camUp, camForward, flashAge, 1.0F);
            GL30.glBindVertexArray(0);
            GL13.glActiveTexture(33985);
            GL11.glBindTexture(3553, previousTexture1);
            GL13.glActiveTexture(previousActiveTexture);
            GL11.glDepthMask(true);
            GL20.glUseProgram(0);
            if (depth) {
               GL11.glEnable(2929);
            }

            if (cull) {
               GL11.glEnable(2884);
            }

            if (flashAge > 0.0F && !localExitSoundPlayed) {
               localExitSoundPlayed = true;
               playLocalExitBoom(mc);
            } else if (flashAge < 0.0F) {
               localExitSoundPlayed = false;
            }
         }
      }
   }

   private static void playLocalExitBoom(Minecraft mc) {
      if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_SOUND.get() && mc.getSoundManager() != null) {
         double master = Math.max(0.0, Math.min(4.0, (Double)FxConfig.MASTER_VOLUME.get()));
         double gain = Math.max(0.0, Math.min(4.0, (Double)FxConfig.OD_EXIT_VOLUME.get()));
         mc.getSoundManager()
            .play(
               new SimpleSoundInstance(
                  ((SoundEvent)ElytraFlightFx.CUE_OD_EXIT_NEAR.get()).getLocation(),
                  SoundSource.PLAYERS,
                  (float)(1.5 * master * gain),
                  1.0F,
                  RandomSource.create(),
                  false,
                  0,
                  Attenuation.NONE,
                  0.0,
                  0.0,
                  0.0,
                  true
               )
            );
      }
   }

   public static float currentScale() {
      return lastScale > 1.0E-4F ? lastScale : 0.04775549F;
   }

   public static float currentCamDistance() {
      return lastCamDist > 1.0E-4F ? lastCamDist : 5.0F;
   }

   public static float flashSeconds() {
      return 17.85F;
   }

   public static void renderRemote(
      Minecraft mc,
      Vec3 head,
      Vec3 axis,
      float time,
      float ramp,
      float odElapsed,
      float scale,
      float distanceGain,
      float shakeScale,
      Quaternionf attitude,
      float rayScale
   ) {
      if (ensureInitialized() && mc != null && mc.level != null) {
         float shakeAmp = (float)(FxConfig.SPEC.isLoaded() && ClientFxHandler.odShakeEnabled() ? (Double)FxConfig.OD_METEOR_SHAKE.get() : 0.0);
         shakeAmp *= Math.min(1.0F, ramp) * Math.max(0.0F, shakeScale);
         if (shakeAmp > 0.001F) {
            double st = time * 41.0;
            head = head.add(
               new Vec3(Math.sin(st * 1.7) + 0.6 * Math.sin(st * 4.3 + 1.1), Math.cos(st * 2.1) + 0.6 * Math.cos(st * 5.1 + 2.3), Math.sin(st * 3.3 + 0.7))
                  .scale(shakeAmp * 0.5)
            );
            axis = axis.add(new Vec3(Math.sin(st * 2.9), Math.cos(st * 3.7), Math.sin(st * 1.3)).scale(shakeAmp * 0.02)).normalize();
         }

         Camera camera = mc.gameRenderer.getMainCamera();
         Vec3 camPos = camera.getPosition();
         Vec3 localHead = head.subtract(camPos);
         Vec3 localCamPos = Vec3.ZERO;
         Matrix3f inverseViewRotation = new Matrix3f().rotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
         Vector3f camForward = inverseViewRotation.transform(new Vector3f(0.0F, 0.0F, -1.0F)).normalize();
         Vector3f camUp = inverseViewRotation.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
         Vector3f camRight = inverseViewRotation.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
         if (camForward.lengthSquared() < 0.5F) {
            camForward = new Vector3f(camera.getLookVector());
            camUp = new Vector3f(camera.getUpVector());
            camRight = new Vector3f(camera.getLeftVector()).negate();
         }

         Vec3 bendLocal = Vec3.ZERO;
         if (attitude != null) {
            Vec3 nose = rotationVec(attitude, 0.0, 0.0, 1.0);
            Vec3 bodyRight = rotationVec(attitude, 1.0, 0.0, 0.0);
            Vec3 bodyUp = rotationVec(attitude, 0.0, 1.0, 0.0);
            double maxSlant = Math.sin(Math.toRadians(40.0));
            double slipRight = Math.max(-maxSlant, Math.min(maxSlant, nose.dot(bodyRight)));
            double slipUp = Math.max(-maxSlant, Math.min(maxSlant, nose.dot(bodyUp)));
            Vec3 bendWorld = bodyRight.scale(-slipRight * 0.5 * 1.0).add(bodyUp.scale(-slipUp * 0.5 * 1.0));
            if (bendWorld.length() > maxSlant) {
               bendWorld = bendWorld.normalize().scale(maxSlant);
            }

            bendLocal = bendWorld;
         }

         float gain = Math.max(1.0F, Math.min(20000.0F, distanceGain));
         float effectiveScale = scale * gain;
         float shaderTime = time * 3.0F;
         float width = mc.getWindow().getWidth();
         float height = Math.max(1.0F, (float)mc.getWindow().getHeight());
         float tanHalf = 1.0F / Math.max(new Matrix4f(RenderSystem.getProjectionMatrix()).m11(), 1.0E-4F);
         float aspect = width / height;
         float warm = clamp01((odElapsed - 12.0F) / 2.0F);
         float flashAge = -1.0F;
         if (odElapsed >= 17.85F) {
            flashAge = Math.max(0.0F, odElapsed - 17.85F);
         }

         float flare = 0.0F;
         float exitFade = 1.0F;
         if (flashAge > 0.0F) {
            flare = flashAge < 0.03F ? flashAge / 0.03F : Math.max(0.0F, 1.0F - (flashAge - 0.03F) / 0.42F);
            exitFade = Math.max(0.0F, 1.0F - flashAge / 0.42F);
         }

         int previousActiveTexture = GL11.glGetInteger(34016);
         GL13.glActiveTexture(33985);
         int previousTexture1 = GL11.glGetInteger(32873);
         GL13.glActiveTexture(previousActiveTexture);
         GL20.glUseProgram(program);
         GL20.glUniform3f(uCamPos, 0.0F, 0.0F, 0.0F);
         GL20.glUniform3f(uCamRight, camRight.x(), camRight.y(), camRight.z());
         GL20.glUniform3f(uCamUp, camUp.x(), camUp.y(), camUp.z());
         GL20.glUniform3f(uCamForward, camForward.x(), camForward.y(), camForward.z());
         GL20.glUniform1f(uTan, tanHalf);
         GL20.glUniform1f(uAspect, aspect);
         GL20.glUniform1f(uTime, shaderTime);
         GL20.glUniform1f(uExit, flashAge);
         GL20.glUniform1f(uWarm, warm);
         GL20.glUniform1f(uExitFade, exitFade);
         GL20.glUniform1f(uFlare, flare * 1.0F);
         GL20.glUniform1f(uFlareSize, 126.0F);
         GL20.glUniform1f(uFlareBright, 5.2F);
         GL20.glUniform1f(uRamp, ramp);
         GL20.glUniform1f(uS, effectiveScale);
         GL20.glUniform3f(uHead, (float)localHead.x, (float)localHead.y, (float)localHead.z);
         GL20.glUniform3f(uAxis, (float)axis.x, (float)axis.y, (float)axis.z);
         GL20.glUniform3f(uBendVec, (float)bendLocal.x, (float)bendLocal.y, (float)bendLocal.z);
         GL20.glUniform1f(uBendPow, 1.8F);
         GL20.glUniform1f(uBendTail, 0.0F);
         GL20.glUniform1f(uFirstPerson, 0.0F);
         GL20.glUniform1f(uHoleRadius, 0.0F);
         GL20.glUniform1f(uHoleFeather, 1.0F);
         GL20.glUniform1f(uHoleMin, 0.0F);
         uploadOcclusion(remoteSceneDepth, remoteSceneWidth, remoteSceneHeight, RenderSystem.getProjectionMatrix());
         boolean depth = GL11.glIsEnabled(2929);
         boolean cull = GL11.glIsEnabled(2884);

         try {
            GL11.glDisable(2929);
            GL11.glDisable(2884);
            GL11.glEnable(3042);
            GL11.glBlendFunc(1, 1);
            GL11.glDepthMask(false);
            GL13.glActiveTexture(33984);
            GL11.glBindTexture(3553, 0);
            GL30.glBindVertexArray(vao);
            GL11.glDrawArrays(4, 0, 3);
            OdExitRays.setOcclusionDepth(remoteSceneDepth, remoteSceneWidth, remoteSceneHeight);
            OdExitRays.draw(localHead, localCamPos, camRight, camUp, camForward, flashAge, rayScale);
         } finally {
            GL30.glBindVertexArray(0);
            GL13.glActiveTexture(33985);
            GL11.glBindTexture(3553, previousTexture1);
            GL13.glActiveTexture(previousActiveTexture);
            GL11.glDepthMask(true);
            GL20.glUseProgram(0);
            if (depth) {
               GL11.glEnable(2929);
            }

            if (cull) {
               GL11.glEnable(2884);
            }
         }
      }
   }

   private static Vec3 rotationVec(Quaternionf rotation, double x, double y, double z) {
      Vector3f v = new Vector3f((float)x, (float)y, (float)z);
      v.rotate(rotation);
      return new Vec3(v.x, v.y, v.z);
   }
}
