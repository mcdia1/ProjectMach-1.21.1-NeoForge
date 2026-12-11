package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AfterburnerFx {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final double CIRCLE_RADIUS = 0.14;
   private static final double CIRCLE_DRAW_UP = 0.09090909090909091;
   private static final double CIRCLE_DRAW_DOWN = 0.11904761904761904;
   private static final double PLUME_RISE = 0.3;
   private static final double PLUME_FALL = 0.05;
   private static final String VERTEX_SOURCE = "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n";
   private static final String THRUSTER_VERTEX_SOURCE = "#version 150\n\nin vec3 aPos;\nin vec3 aNormal;\nin vec3 aSmooth;\nin vec2 aUv;\nin float aKind;\n\nuniform float uScale;\nuniform mat4  uProj;\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform vec3  uOrigin;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform vec3  uAxis;\n\nout vec3 vNormal;\nout vec3 vSmooth;\nout vec3 vModel;\nout vec2 vUv;\nout float vKind;\nout vec3 vLocal;\nout vec3 vWorld;\n\nvoid main() {\n    vec3 scaled = aPos * uScale;\n    vec3 world = uOrigin + uRight * scaled.x + uUp * scaled.y + uAxis * scaled.z;\n    vec3 rel = world - uCamPos;\n    float depth = dot(rel, uCamForward);\n    vNormal = normalize(uRight * aNormal.x + uUp * aNormal.y + uAxis * aNormal.z);\n    vSmooth = normalize(uRight * aSmooth.x + uUp * aSmooth.y + uAxis * aSmooth.z);\n    vModel = aPos;\n    vKind = aKind;\n    vUv = aUv;\n    vLocal = scaled;\n    vWorld = world;\n    if (depth <= 0.02) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    // Camera space, then the real projection matrix. Writing true depth is what hides the\n    // inner faces of the shell: with a constant z every face qualifies as \"in front\" and the\n    // far wall of every box painted straight through the near one.\n    vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);\n    gl_Position = uProj * vec4(cam, 1.0);\n}\n";
   private static final String THRUSTER_FRAGMENT_SOURCE = "#version 150\n\nin vec3 vNormal;\nin vec3 vSmooth;\nin vec3 vModel;\nin vec2 vUv;\nin float vKind;\nin vec3 vLocal;\nin vec3 vWorld;\n\nuniform sampler2D uTex;       // Blockbench material atlas\nuniform int   uUseTex;        // 0 only for the built-in fallback boxes\nuniform vec3  uLightDir;      // sun direction in the effect frame\nuniform vec3  uSkyDir;        // world up in the effect frame\nuniform float uMach;          // current Mach number, drives the Mach-3 nose heat\nuniform sampler2D uDepthTex;  // copy of the scene depth (see ContrailRenderer)\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uReveal;\nuniform float uTime;\nuniform float uLight;\nuniform vec3  uTint;          // scene hue around the pilot (see SceneTint), 1,1,1 = neutral\nuniform int   uWire;\nuniform vec3  uCamPos;\nuniform vec3  uOrigin;\nuniform vec3  uAxis;\nuniform mat4  uProj;          // same projection the level used, to decode the depth copy\n// Body capsules (hip..chest, foot..knee), same frame as uOrigin.\nuniform vec3  uBodyA;\nuniform vec3  uBodyB;\nuniform vec3  uLegA;\nuniform vec3  uLegB;\n\nout vec4 fragColor;\n\nfloat hash31(vec3 p) {\n    p = fract(p * 0.1031);\n    p += dot(p, p.yzx + 33.33);\n    return fract((p.x + p.y) * p.z);\n}\n\n// Closest distance between two segments: used to cut the shell where the pilot's body is in front\n// of it, without asking the depth buffer (which is not reliable under a shader pack here).\nfloat segSegDistance(vec3 p1, vec3 q1, vec3 p2, vec3 q2) {\n    vec3 d1 = q1 - p1;\n    vec3 d2 = q2 - p2;\n    vec3 r = p1 - p2;\n    float a = dot(d1, d1);\n    float e = dot(d2, d2);\n    float f = dot(d2, r);\n    float s;\n    float t;\n    if (a <= 1.0e-6 && e <= 1.0e-6) {\n        return length(p1 - p2);\n    } else if (a <= 1.0e-6) {\n        s = 0.0;\n        t = clamp(f / e, 0.0, 1.0);\n    } else {\n        float c = dot(d1, r);\n        if (e <= 1.0e-6) {\n            t = 0.0;\n            s = clamp(-c / a, 0.0, 1.0);\n        } else {\n            float b = dot(d1, d2);\n            float denom = a * e - b * b;\n            s = denom != 0.0 ? clamp((b * f - c * e) / denom, 0.0, 1.0) : 0.0;\n            t = (b * s + f) / e;\n            if (t < 0.0) {\n                t = 0.0;\n                s = clamp(-c / a, 0.0, 1.0);\n            } else if (t > 1.0) {\n                t = 1.0;\n                s = clamp((b - c) / a, 0.0, 1.0);\n            }\n        }\n    }\n    return length((p1 + d1 * s) - (p2 + d2 * t));\n}\n\nfloat vnoise3(vec3 p) {\n    vec3 i = floor(p);\n    vec3 f = fract(p);\n    vec3 u = f * f * (3.0 - 2.0 * f);\n    float n000 = hash31(i);\n    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));\n    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));\n    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));\n    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));\n    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));\n    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));\n    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));\n    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),\n               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);\n}\n\nvoid main() {\n    // Back face: the per-face normal is authored outward, so this test is independent of the\n    // frame handedness (which flips between the model-space and world-space flight branches and\n    // made a fixed GL culling side show the inside of the shell).\n    if (uWire == 0 && dot(normalize(vNormal), normalize(uCamPos - vWorld)) < 0.0) {\n        discard;\n    }\n    // Occlusion against the real scene depth: whatever the level already rendered at this\n    // pixel (the pilot's model, terrain, walls) hides the shell exactly, instead of the body\n    // capsules that never lined up with the animated pose. The depth copy is requested once\n    // per frame in the draw pass; when it is not readable (a shader pack replaced the depth\n    // attachment) the capsules stay as the fallback.\n    if (uUseDepth == 1) {\n        float pilot = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n        float zPilot = pilot * 2.0 - 1.0;\n        float zFrag = gl_FragCoord.z * 2.0 - 1.0;\n        float dPilot = uProj[3][2] / (zPilot + uProj[2][2]);\n        float dFrag = uProj[3][2] / (zFrag + uProj[2][2]);\n        // Camera distance, not window space: a fixed window bias is about 0.6 blocks at the\n        // 40 block flyby camera (it swallowed the whole shell) and too tight up close.\n        if (dFrag > dPilot + 0.02) {\n            discard;\n        }\n    }\n    // Colour comes from the Blockbench atlas: the panel lines, engine bands, intake fan and\n    // nozzle rings are painted into it. Keeping only four name-based flat colours (what the\n    // first version did) is exactly why the model looked detailed in Blockbench and lost all of\n    // it in game.\n    vec4 texel = uUseTex == 1 ? texture(uTex, vUv) : vec4(0.0);\n    vec3 base = uUseTex == 1 ? texel.rgb : vec3(0.87, 0.90, 0.93);\n    float emissive = vKind > 2.5 ? 1.0 : 0.0;\n    if (uUseTex == 0) {\n        if (vKind > 2.5) {\n            base = vec3(0.31, 0.85, 1.0);\n        } else if (vKind > 1.5) {\n            base = vec3(0.37, 0.45, 0.59);\n        } else if (vKind > 0.5) {\n            base = vec3(0.97, 0.98, 1.00);\n        }\n    }\n\n    if (uWire == 1) {\n        float front = clamp(-vLocal.z * 0.32 + 0.55, 0.0, 1.0);\n        float lit = smoothstep(front - 0.28, front + 0.06, uReveal * 1.3);\n        float pulse = 0.75 + 0.25 * sin(uTime * 9.0 + vLocal.z * 4.0);\n        vec3 wire = mix(vec3(0.35, 0.75, 1.0), vec3(0.85, 1.0, 1.0), emissive);\n        float fade = 1.0 - smoothstep(0.55, 1.0, uReveal);\n        fragColor = vec4(wire * lit * pulse * fade * (1.2 + 1.6 * uReveal), 1.0);\n        return;\n    }\n\n    float n = vnoise3(vLocal * 11.0 + 7.3);\n    float th = mix(1.15, -0.15, uReveal);\n    float a = smoothstep(th, th + 0.22, n);\n    if (a <= 0.01) {\n        discard;\n    }\n    vec3 nn = normalize(vNormal);\n    // The direction uniforms stay untouched when a lookup fails, so normalise defensively: a\n    // zero vector would give NaN and paint the whole pack black.\n    vec3 lightVector = uLightDir;\n    vec3 skyVector = uSkyDir;\n    float lightLength = length(lightVector);\n    float skyLength = length(skyVector);\n    float lam = lightLength > 1.0e-4 ? max(dot(nn, lightVector / lightLength), 0.0) : 0.35;\n    float dome = skyLength > 1.0e-4 ? max(dot(nn, skyVector / skyLength), 0.0) : 0.5;\n    float rim = pow(1.0 - lam, 2.5);\n    // World light: the shell is real geometry, so the diffuse half follows the pilot's light\n    // level (night, caves, torchlight) while the glow lip keeps its own emission. The key\n    // light follows the actual sun so turning and rolling move the lit side; the floor stays\n    // high enough that a shadow side is still a readable grey rather than a black silhouette\n    // (the first version of this term kept only the sun and every away-facing plate went\n    // black).\n    float lightLevel = clamp(uLight, 0.0, 1.0);\n    float ambient = mix(0.20, 1.0, lightLevel);\n    // Scene hue: the shader pack's colour temperature (sunset orange, nether red, underwater blue)\n    // is copied from the frame centre (SceneTint) and multiplied into the diffuse term; the\n    // luminance was normalised away there, so the light level still sets the brightness.\n    vec3 tint = length(uTint) > 1.0e-4 ? uTint : vec3(1.0);\n    vec3 diffuse = base * (0.46 + 0.20 * dome + 0.50 * lam) * ambient * tint;\n    // Metal highlight: without a specular term the plates read as flat paint. The sun direction is\n    // the same one the diffuse uses, so the highlight moves with the sun and the roll.\n    vec3 viewDir = normalize(uCamPos - vWorld);\n    vec3 lightDir = lightLength > 1.0e-4 ? lightVector / lightLength : nn;\n    vec3 halfDir = normalize(lightDir + viewDir);\n    float specular = pow(max(dot(nn, halfDir), 0.0), 26.0) * 0.32 * (0.35 + 0.65 * lam)\n            * (0.35 + 0.65 * lightLevel);\n    vec3 col = diffuse\n            + vec3(0.78, 0.86, 1.0) * specular * tint\n            + vec3(0.30, 0.55, 0.75) * rim * 0.20 * ambient * tint;\n    vec3 glowCol = uUseTex == 1 ? mix(vec3(0.37, 0.91, 1.0), base, 0.55)\n                                : vec3(0.37, 0.91, 1.0);\n    col += glowCol * emissive * (0.9 + 0.35 * sin(uTime * 11.0 + vLocal.z * 7.0));\n    float edge = 1.0 - smoothstep(0.0, 0.30, abs(n - th - 0.10));\n    col += vec3(0.45, 0.85, 1.0) * edge * (1.0 - uReveal) * 2.2;\n    fragColor = vec4(col * a, a);\n}\n";
   private static final String CIRCLE_FRAGMENT_SOURCE = "#version 150\n\nin vec2 vUv;\nout vec4 fragColor;\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform vec3  uOrigin;\nuniform vec3  uNormal;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform float uRadius;\nuniform float uDraw;\nuniform float uSpin;\nuniform float uShake;      // throttle-driven wobble, in circle radii\nuniform float uIntensity;\nuniform float uTime;\n\nfloat hash21(vec2 p) {\n    p = fract(p * vec2(123.34, 456.21));\n    p += dot(p, p + 45.32);\n    return fract(p.x * p.y);\n}\n\nfloat vnoise(vec2 p) {\n    vec2 i = floor(p);\n    vec2 f = fract(p);\n    vec2 u = f * f * (3.0 - 2.0 * f);\n    float a = hash21(i);\n    float b = hash21(i + vec2(1.0, 0.0));\n    float c = hash21(i + vec2(0.0, 1.0));\n    float d = hash21(i + vec2(1.0, 1.0));\n    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);\n}\n\nfloat fbm2(vec2 p) {\n    float total = 0.0;\n    float amp = 0.5;\n    for (int i = 0; i < 3; i++) {\n        total += amp * vnoise(p);\n        p = p * 2.03 + vec2(17.0, -9.0);\n        amp *= 0.5;\n    }\n    return total;\n}\n\nfloat segDist(vec2 p, vec2 a, vec2 b) {\n    vec2 v = b - a;\n    vec2 w = p - a;\n    float l = max(dot(v, v), 1.0e-6);\n    float t = clamp(dot(w, v) / l, 0.0, 1.0);\n    return length(w - v * t);\n}\n\nfloat ring(float r, float radius, float width) {\n    return smoothstep(width, width * 0.2, abs(r - radius));\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rd = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n    vec3 normal = normalize(uNormal);\n    float denom = dot(rd, normal);\n    if (abs(denom) < 1.0e-4) {\n        discard;\n    }\n    float t = dot(uOrigin - uCamPos, normal) / denom;\n    if (t <= 0.0) {\n        discard;\n    }\n    vec3 d = uCamPos + rd * t - uOrigin;\n    vec2 q = vec2(dot(d, uRight), dot(d, uUp)) / uRadius;\n    // shiver with the throttle: the harder the push, the more the circle shakes\n    float shT = uTime * 43.0;\n    vec2 wob = vec2(sin(shT) + 0.55 * sin(shT * 2.31 + 1.7),\n                    cos(shT * 1.27 + 0.9) + 0.55 * sin(shT * 3.07 + 2.3));\n    q += wob * uShake;\n    float r = length(q);\n    if (r > 1.35) {\n        discard;\n    }\n\n    float ang = atan(q.y, q.x) + uSpin;\n    float a01 = fract(ang / 6.2831853);\n    float head = uDraw * 1.18;\n    float sweep = smoothstep(head, head - 0.14, a01);\n    float appear = smoothstep(0.0, 0.08, uDraw);\n\n    float light = 0.0;\n    light += 1.00 * ring(r, 0.970, 0.010) * sweep;\n    light += 0.55 * ring(r, 0.905, 0.005) * sweep;\n    light += 0.40 * ring(r, 0.620, 0.004);\n    light += 0.42 * ring(r, 0.300, 0.004);\n\n    float band = step(0.90, r) * step(r, 0.97);\n    float tick = abs(fract(a01 * 48.0 + 0.5) - 0.5);\n    light += band * smoothstep(0.16, 0.03, tick) * 0.85 * sweep;\n\n    float glyph = 0.0;\n    for (int i = 0; i < 12; i++) {\n        float base = 6.2831853 * float(i) / 12.0;\n        for (int k = 0; k < 3; k++) {\n            float aa = base + (float(k) - 1.0) * 0.11;\n            vec2 a = 0.72 * vec2(cos(aa), sin(aa));\n            float h = (k == 1) ? 0.05 : 0.035;\n            vec2 b = a + h * vec2(cos(base + 1.5708), sin(base + 1.5708));\n            glyph += smoothstep(0.004, 0.0, segDist(q, a, b));\n        }\n    }\n    light += glyph * 0.60 * sweep;\n\n    for (int f = 0; f < 2; f++) {\n        float flip = (f == 0) ? 0.0 : 1.0471976;\n        vec2 p0 = 0.52 * vec2(cos(flip), sin(flip));\n        vec2 p1 = 0.52 * vec2(cos(flip + 2.0943951), sin(flip + 2.0943951));\n        vec2 p2 = 0.52 * vec2(cos(flip + 4.1887902), sin(flip + 4.1887902));\n        light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p0, p1)) * sweep;\n        light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p1, p2)) * sweep;\n        light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p2, p0)) * sweep;\n    }\n\n    light += 1.20 * smoothstep(0.055, 0.020, r) * appear;\n    light += 0.50 * exp(-pow(r / 0.10, 2.0)) * appear;\n    light += 0.10 * exp(-pow((r - 0.97) / 0.06, 2.0)) * sweep;\n\n    float nz = fbm2(vec2(ang * 1.3 + uTime * 0.20, r * 3.0 - uTime * 0.35));\n    light += 0.12 * smoothstep(0.55, 0.78, nz)\n            * smoothstep(0.20, 0.60, r) * (1.0 - smoothstep(0.75, 0.95, r));\n\n    float alpha = light * uIntensity;\n    vec3 colour = mix(vec3(0.55, 0.85, 1.0), vec3(1.0),\n            clamp(light, 0.0, 1.0));\n    fragColor = vec4(colour * alpha, 1.0);\n}\n";
   private static final String PLUME_FRAGMENT_SOURCE = "#version 150\n\nin vec2 vUv;\nout vec4 fragColor;\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform mat4  uProj;      // the same projection the level used, to decode the depth copy\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uScreenH;   // framebuffer height in pixels (for pixel-sized anti-aliasing)\nuniform int   uSteps;     // ray march steps (more = finer small details, slower)\nuniform float uPlumeShake; // whole-plume vibration amplitude, blocks\n// Body capsules (hip..chest, foot..knee) in the same frame as uOrigin, for the occlusion cut.\nuniform vec3  uBodyA;\nuniform vec3  uBodyB;\nuniform vec3  uLegA;\nuniform vec3  uLegB;\nuniform vec3  uOrigin;\nuniform vec3  uAxis;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform float uLength;\nuniform float uRadiusMax;\nuniform float uEmerge;\nuniform float uIntensity;\nuniform float uTime;\n\n// packed tuning (see the TUNE_ constants in Java; all from tools/fx-editor/saved-params.json)\nuniform vec4 uP0;  // mouth radius, tip radius, expansion power, streak axial offset (blocks)\nuniform vec4 uP1;  // tube opacity, tube fade, core brightness, core clear\nuniform vec4 uP2;  // hollow start, hollow span, edge brightness, edge decay\nuniform vec4 uP3;  // outer bright, outer width, outer falloff, inner bright\nuniform vec4 uP4;  // inner width, inner falloff, edge tail, tube glow\nuniform vec4 uP5;  // flow bright, flow speed, flow spread, flow decay\nuniform vec4 uP6;  // streak contrast, streak length, streak width, flow tail\nuniform vec4 uP7;  // edge noise, edge noise freq, global opacity, wake collar axial offset (blocks)\nuniform vec4 uP8;  // cell count, cell start, cell spacing, cell diameter\nuniform vec4 uP9;  // ring bright, ring width, ring decay, ring tail\nuniform vec4 uP10; // ring noise, ring noise freq, wake bright, wake decay\nuniform vec4 uP11; // wake length, wake width, wake diameter, wake tail\nuniform vec4 uP12; // wake noise, wake noise freq, nozzle disc, nozzle size\nuniform vec4 uP13; // magenta, magenta radius, flow streak diameter (x tube radius), ring axial offset (blocks)\nuniform vec4 uP14; // shell width, ring axial scale, ring radial scale, wake axial scale\nuniform vec4 uP15; // exposure, master on, body on, edges on\nuniform vec4 uP16; // flow on, ring on, wake on, nozzle on\nuniform vec4 uP17; // halo width, magenta ring width, ring core thickness, core radius (x tube radius)\nuniform vec4 uP18; // nozzle disc edge softness, ring shake amp, ring shake freq, ring flicker\nuniform vec4 uP19; // body boil speed, edge noise drift speed, rim noise amount, (unused)\nuniform vec4 uP20; // rim radius (x tube), rim thickness, rim noise density, rim flow speed (blocks/s)\nuniform vec4 uP21; // emerge-hole amount (0 = solid, 1 = old holes), middle fill (0 = solid, 1 = see-through)\nuniform vec4 uP22; // airflow: bright, diameter (x tube), thickness, length (blocks)\nuniform vec4 uP23; // airflow: noise, noise density, flow speed (blocks/s), axial decay\nuniform vec4 uP24; // airflow: tail fade, on, fore/aft offset (blocks), start fade-in\nuniform vec3 uCoreColor;\nuniform vec3 uEdgeColor;\nuniform vec3 uFlowColor;\nuniform vec3 uRingColor;\nuniform vec3 uRingCoreColor;\nuniform vec3 uWakeColor;\nuniform vec3 uAirColor;\nuniform vec3 uMagColor;\n\nfloat hash31(vec3 p) {\n    p = fract(p * 0.1031);\n    p += dot(p, p.yzx + 33.33);\n    return fract((p.x + p.y) * p.z);\n}\n\nfloat vnoise3(vec3 p) {\n    vec3 i = floor(p);\n    vec3 f = fract(p);\n    vec3 u = f * f * (3.0 - 2.0 * f);\n    float n000 = hash31(i);\n    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));\n    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));\n    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));\n    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));\n    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));\n    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));\n    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));\n    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),\n               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);\n}\n\nfloat fbm2(vec3 p) {\n    return vnoise3(p) * 0.65 + vnoise3(p * 2.07 + vec3(3.7, 1.1, 8.2)) * 0.35;\n}\n\n// Closest distance between two segments, so a flame sample can be tested against the pilot's\n// body without needing a scene depth buffer (which some shader packs do not leave readable).\nfloat segSegDistance(vec3 p1, vec3 q1, vec3 p2, vec3 q2) {\n    vec3 d1 = q1 - p1;\n    vec3 d2 = q2 - p2;\n    vec3 r = p1 - p2;\n    float a = dot(d1, d1);\n    float e = dot(d2, d2);\n    float f = dot(d2, r);\n    float s;\n    float t;\n    if (a <= 1.0e-6 && e <= 1.0e-6) {\n        return length(p1 - p2);\n    } else if (a <= 1.0e-6) {\n        s = 0.0;\n        t = clamp(f / e, 0.0, 1.0);\n    } else {\n        float c = dot(d1, r);\n        if (e <= 1.0e-6) {\n            t = 0.0;\n            s = clamp(-c / a, 0.0, 1.0);\n        } else {\n            float b = dot(d1, d2);\n            float denom = a * e - b * b;\n            s = denom != 0.0 ? clamp((b * f - c * e) / denom, 0.0, 1.0) : 0.0;\n            t = (b * s + f) / e;\n            if (t < 0.0) {\n                t = 0.0;\n                s = clamp(-c / a, 0.0, 1.0);\n            } else if (t > 1.0) {\n                t = 1.0;\n                s = clamp((b - c) / a, 0.0, 1.0);\n            }\n        }\n    }\n    return length((p1 + d1 * s) - (p2 + d2 * t));\n}\n\n// Squared anisotropic distance (in half-width units) between the view ray and a thin\n// circle of radius R around the plume axis at axial position si. Sampling such a thin\n// ring inside the ray march gives salt-and-pepper dots (a 40 step march mostly misses\n// it), so rings / wake collars are shaded from this exact distance instead.\nfloat ringCoverage(float si, float R, float halfR, float halfA,\n                   vec3 camPos, vec3 rd, vec3 origin, vec3 axis,\n                   float md, float nd, float t0, float t1, out float grazing, out float hitAng) {\n    float best = 1.0e9;\n    vec3 bestPerp = vec3(1.0, 0.0, 0.0);\n    // candidate 1: where the ray crosses the ring's plane\n    if (abs(nd) > 1.0e-4) {\n        vec3 q = camPos + rd * clamp((si - md) / nd, t0, t1) - origin;\n        float sq = dot(q, axis);\n        vec3 perp = q - axis * sq;\n        float dR = (length(perp) - R) / halfR;\n        float dA = (sq - si) / halfA;\n        best = dR * dR + dA * dA;\n        bestPerp = perp;\n    }\n    // candidate 2: closest approach of the ray to the axis (rings seen edge-on)\n    {\n        vec3 q0 = camPos - origin;\n        vec3 q0p = q0 - axis * dot(q0, axis);\n        vec3 rdp = rd - axis * dot(rd, axis);\n        vec3 q = camPos + rd * clamp(-dot(q0p, rdp) / max(dot(rdp, rdp), 1.0e-6), t0, t1) - origin;\n        float sq = dot(q, axis);\n        vec3 perp = q - axis * sq;\n        float dR = (length(perp) - R) / halfR;\n        float dA = (sq - si) / halfA;\n        float d2 = dR * dR + dA * dA;\n        if (d2 < best) {\n            best = d2;\n            bestPerp = perp;\n        }\n    }\n    // How fast the distance changes across the screen: where the view ray runs along the\n    // ring tangent (grazing), a plain distance-to-curve field stretches the ring into a\n    // wide bright band, so thickness knobs only moved those bands. Reporting the tangent\n    // component perpendicular to the ray lets the caller normalise that away.\n    vec3 perpN = length(bestPerp) > 1.0e-5 ? normalize(bestPerp) : vec3(1.0, 0.0, 0.0);\n    vec3 tangent = normalize(cross(axis, perpN));\n    float tr = dot(tangent, rd);\n    grazing = sqrt(max(0.0, 1.0 - tr * tr));\n    hitAng = atan(dot(perpN, uUp), dot(perpN, uRight));\n    return best;\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rd = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 origin = uOrigin;\n    // whole plume shivers with the throttle (rings / shell / streaks all move together)\n    origin += vec3(sin(uTime * 131.0) + 0.5 * sin(uTime * 257.0 + 1.3),\n                   cos(uTime * 149.0 + 0.7) + 0.5 * sin(uTime * 271.0 + 2.1),\n                   sin(uTime * 167.0 + 1.9) + 0.5 * cos(uTime * 233.0 + 0.4))\n            * uPlumeShake;\n    vec3 axis = normalize(uAxis);\n    vec3 m = uCamPos - origin;\n    float nd = dot(rd, axis);\n    float md = dot(m, axis);\n    float a = max(1.0 - nd * nd, 1.0e-5);\n    float b = 2.0 * (dot(m, rd) - md * nd);\n    float c = dot(m, m) - md * md - uRadiusMax * uRadiusMax;\n    float disc = b * b - 4.0 * a * c;\n    if (disc < 0.0) {\n        discard;\n    }\n    float sq = sqrt(disc);\n    float t0 = (-b - sq) / (2.0 * a);\n    float t1 = (-b + sq) / (2.0 * a);\n    if (abs(nd) > 1.0e-4) {\n        float ta = -md / nd;\n        float tb = (uLength - md) / nd;\n        t0 = max(t0, min(ta, tb));\n        t1 = min(t1, max(ta, tb));\n    }\n    t0 = max(t0, 0.02);\n    if (t1 <= t0) {\n        discard;\n    }\n\n    // Distance to whatever the level already drew at this pixel: one texture fetch per pixel\n    // gives exact occlusion by the pilot's model and the terrain (the old body capsules never\n    // followed the animated pose, so the flame painted straight over the model). Samples past\n    // this distance are behind that surface and are skipped.\n    float tLimit = 1.0e9;\n    if (uUseDepth == 1) {\n        float scene = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n        float zNdc = scene * 2.0 - 1.0;\n        float denom = zNdc + uProj[2][2];\n        if (abs(denom) > 1.0e-5) {\n            float d = uProj[3][2] / denom;    // camera-space distance along the view axis\n            float cosA = max(dot(rd, normalize(uCamForward)), 0.05);\n            tLimit = d / cosA;\n            if (t0 > tLimit) {\n                discard;\n            }\n        }\n    }\n\n    float mouth = max(0.02, uP0.x);\n    float tipR = max(0.01, uP0.y);\n    float expo = max(0.05, uP0.z);\n    float tubeOpacity = uP1.x;\n    float tubeFade = max(0.01, uP1.y);\n    float coreBright = uP1.z;\n    float coreClear = clamp(uP1.w, 0.0, 1.0);\n    float hollowStart = uP2.x;\n    float hollowSpan = max(0.03, uP2.y);\n    float edgeBright = uP2.z;\n    float edgeDecay = max(0.01, uP2.w);\n    float outBright = uP3.x;\n    float outWidth = max(0.02, uP3.y);\n    float outFalloff = max(0.05, uP3.z);\n    float inBright = uP3.w;\n    float inWidth = max(0.02, uP4.x);\n    float inFalloff = max(0.05, uP4.y);\n    float edgeTail = clamp(uP4.z, 0.0, 1.0);\n    float tubeGlow = uP4.w;\n    float flowBright = uP5.x;\n    float flowSpeed = uP5.y;\n    float flowSpread = clamp(uP5.z, 0.0, 1.0);\n    float flowDecay = max(0.0, uP5.w);\n    float streakContrast = uP6.x;\n    float streakLen = max(0.05, uP6.y);\n    float streakWidth = max(0.05, uP6.z);\n    float flowTail = clamp(uP6.w, 0.0, 1.0);\n    float edgeNoise = max(0.0, uP7.x);\n    float edgeNoiseFreq = max(0.0, uP7.y);\n    float globalOpacity = max(0.0, uP7.z);\n    float cellCount = uP8.x;\n    float cellStart = uP8.y;\n    float cellSpacing = max(0.01, uP8.z);\n    float cellDia = uP8.w;\n    float ringBright = uP9.x;\n    float ringWidth = max(0.004, uP9.y);\n    float ringDecay = uP9.z;\n    float ringTail = clamp(uP9.w, 0.0, 1.0);\n    float ringNoise = uP10.x;\n    float ringNoiseFreq = uP10.y;\n    float wakeBright = uP10.z;\n    float wakeDecay = uP10.w;\n    float wakeLen = uP11.x;\n    float wakeWidth = max(0.02, uP11.y);\n    float wakeDia = uP11.z;\n    float wakeTail = clamp(uP11.w, 0.0, 1.0);\n    float wakeNoise = uP12.x;\n    float wakeNoiseFreq = uP12.y;\n    float nozzleDisc = uP12.z;\n    float nozzleSize = uP12.w;\n    float shellW = max(0.02, uP14.x);\n    float ringAxScale = max(0.2, uP14.y);\n    float ringRadScale = max(0.02, uP14.z);\n    float wakeAxScale = max(0.1, uP14.w);\n    float exposure = max(0.01, uP15.x);\n    float masterOn = uP15.y;\n    float bodyOn = uP15.z;\n    float edgeOn = uP15.w;\n    float flowOn = uP16.x;\n    float ringOn = uP16.y;\n    float wakeOn = uP16.z;\n    float nozzleOn = uP16.w;\n    float magentaAmt = uP13.x;\n    float magentaRadius = uP13.y;\n    float flowDia = max(0.05, uP13.z);\n                    float haloWidth = max(0.02, uP17.x);\n    float magentaWidth = max(0.01, uP17.y);\n    float ringCoreW = clamp(uP17.z, 0.1, 2.0);\n    float coreRadius = max(0.05, uP17.w);\n    float discSoft = max(0.2, uP18.x);\n    float ringShake = max(0.0, uP18.y);      // fast wobble amplitude, blocks\n    float ringShakeFreq = max(0.0, uP18.z);  // wobble speed, Hz-ish\n    float ringFlicker = clamp(uP18.w, 0.0, 1.0);\n    float emergeSpeed = max(0.0, uP19.x);   // how fast the body boils/shimmers\n    float edgeSpeed = max(0.0, uP19.y);     // edge noise drift speed\n    float rimRadius = clamp(uP20.x, 0.05, 3.0);\n    float rimThick = max(0.01, uP20.y);\n    float rimNoiseFreq = max(0.0, uP20.z);\n    float rimSpeed = uP20.w;\n    float rimNoise = clamp(uP19.z, 0.0, 4.0);\n    float emergeCarve = clamp(uP21.x, 0.0, 1.0);\n    float midClear = clamp(uP21.y, 0.0, 1.0);\n    float airBright = max(0.0, uP22.x);\n    float airDia = max(0.005, uP22.y);\n    float airThick = max(0.002, uP22.z);\n    float airLen = max(0.015, uP22.w);\n    float airNoise = max(0.0, uP23.x);\n    float airNoiseFreq = max(0.0, uP23.y);\n    float airSpeed = uP23.z;\n    float airDecay = max(0.0, uP23.w);\n    float airTail = clamp(uP24.x, 0.0, 1.0);\n    float airOn = uP24.y;\n    float airOffset = uP24.z;\n    float airFadeIn = clamp(uP24.w, 0.0, 1.0);\n    float flowOffset = uP0.w;\n    float wakeOffset = uP7.w;\n    float ringOffset = uP13.w;\n\n    // How far out from the tube axis any radial feature can reach, in tube radii.\n    // Rings / wake collars / streak lanes are allowed to sit well outside the tube wall,\n    // so this must follow their own diameters instead of the old \"1 + outWidth\" cap\n    // (that cap is why the diameter sliders used to stop doing anything past ~1.25).\n    float rnLimit = 1.0 + max(outWidth, 0.05);\n    rnLimit = max(rnLimit, cellDia + 3.0 * ringRadScale);\n    rnLimit = max(rnLimit, wakeDia * (1.0 + 3.0 * wakeWidth));\n    rnLimit = max(rnLimit, flowDia);\n    rnLimit = max(rnLimit, 1.0 + 2.2 * haloWidth);\n    // the nozzle disc / magenta holder are sized in absolute units, convert to tube radii\n    rnLimit = max(rnLimit, max(0.30 * nozzleSize,\n            (magentaRadius + 2.5 * magentaWidth) * nozzleSize / 6.0));\n\n    int STEPS = clamp(uSteps, 8, 160);\n    float dt = (t1 - t0) / float(STEPS);\n    float jitter = fract(sin(dot(vUv, vec2(12.9898, 78.233)) + uTime) * 43758.5453);\n    vec3 acc = vec3(0.0);\n    float seconds = uTime;\n\n    // The pilot's body, as two capsules passed in from the CPU and anchored on the effect frame\n    // origin: torso from the hips to the shoulders, legs from the feet to the knees. A flame\n    // sample whose view ray runs through either one is behind the body and must not be added.\n    vec3 torsoTop = uBodyB;\n    vec3 torsoBottom = uBodyA;\n    vec3 legsTop = uLegB;\n    vec3 legsBottom = uLegA;\n\n    for (int i = 0; i < STEPS; i++) {\n        float tRay = t0 + (float(i) + jitter) * dt;\n        vec3 p = uCamPos + rd * tRay;\n        if (tRay > tLimit) {\n            break;      // everything past the scene surface is hidden\n        }\n        vec3 rel = p - origin;\n        float s = dot(rel, axis);\n        if (s < 0.0 || s > uLength) {\n            continue;\n        }\n        float tt = s / uLength;\n        vec3 perp = rel - axis * s;\n        float radial = length(perp);\n        float ang = atan(dot(perp, uUp), dot(perp, uRight));\n\n        float baseR = mix(mouth, tipR, pow(tt, expo));\n        float rt = max(0.02, baseR);\n        float rn = radial / rt;\n        if (rn > rnLimit) {\n            continue;\n        }\n\n        float tailE = edgeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - edgeTail, 1.0, tt);\n        float tailF = flowTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - flowTail, 1.0, tt);\n        float tailR = ringTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - ringTail, 1.0, tt);\n        float tailW = wakeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - wakeTail, 1.0, tt);\n        float fade = max(0.0, 1.0 - tt);\n\n        // ---- edge layer: a hollow shell wrapped around the tube ----\n        // One thin radial gaussian at rimRadius.  Because it is a shell, the ray only\n        // travels along the wall where it grazes the silhouette, so the rim is always the\n        // brightest part and the middle stays see-through, from every viewing angle.\n        // The width is widened to at least one ray step (in rim-radii) so a thin shell\n        // can never break up into raymarch speckle.\n        vec3 perpDir = perp / max(radial, 1.0e-4);\n        float rimSlope = abs(dot(rd - axis * nd, perpDir));\n        float rimSig = max(0.02, rimThick) + dt * rimSlope / max(baseR, 0.02);\n        float rimD = (rn - rimRadius) / rimSig;\n        float shell = exp(-rimD * rimD);\n        // 中间透: 1 = pure hollow shell, 0 = the inside is filled up as well\n        shell += (1.0 - midClear) * (1.0 - smoothstep(0.0, max(rimRadius, 0.05), rn)) * 0.85;\n        // noise streaming towards the tail:  rimSpeed is in blocks per second\n        float rimN = fbm2(vec3((tt - seconds * rimSpeed / uLength) * rimNoiseFreq, ang * 1.1, 5.3));\n        shell *= max(0.0, 1.0 + rimNoise * (rimN * 2.0 - 1.0));\n        float rimFade = pow(fade, edgeDecay) * tailE;\n        vec3 emission = uEdgeColor * shell * rimFade * edgeBright * 0.5 * edgeOn;\n\n        // see-through bore: solid right behind the circle, empty further out\n        float solid = 1.0 - coreClear * smoothstep(hollowStart, hollowStart + hollowSpan, tt);\n        float body = tubeOpacity * pow(fade, tubeFade) * solid * coreBright * 0.05\n                * (1.0 - smoothstep(coreRadius * 0.8, coreRadius, rn));\n        emission += uCoreColor * body * bodyOn * (0.55 + 0.45 * smoothstep(0.2, 1.0, rn));\n\n        // streaking air along the bore (flowDia = streak region diameter, in tube radii;\n        // flowSpread now = how soft the lane edge is, 0.55 = the old hard-coded value)\n        float sp = flowDia;\n        float lane = 1.0 - smoothstep(sp * clamp(flowSpread, 0.05, 0.95), sp, rn);\n        // streak texture: flowSpeed is in blocks/second (independent of the stripe length),\n        // and streakWidth scales the cross-section feature size (bigger = fatter wisps)\n        float stW = clamp(streakWidth, 0.1, 8.0);\n        float flowN = fbm2(vec3((tt + flowOffset / uLength) * streakLen * 9.0\n                        - seconds * flowSpeed * (streakLen * 9.0 / uLength),\n                rn * (2.2 / stW), ang * (1.6 / stW) + seconds * 0.25));\n        float streak = smoothstep(0.78 - streakContrast * 0.20, 1.0, flowN * 0.6 + 0.4 * (1.0 - rn / max(sp, 0.1)));\n        emission += uFlowColor * streak * lane * flowBright * pow(fade, flowDecay) * tailF * 0.55 * flowOn;\n\n        // ---- Mach-ring airflow: a soft turbulent puff trailing behind every shock\n        // diamond (it used to be drawn as hard glowing circles, which read as rings) ----\n        if (airOn > 0.5 && cellCount > 0.5 && airBright > 0.001) {\n            float cellPosA = (tt - cellStart) / cellSpacing;\n            int nearestA = int(floor(cellPosA + 0.5));\n            for (int kA = -1; kA <= 1; kA++) {\n                int ciA = nearestA + kA;\n                if (ciA < 0 || float(ciA) > cellCount - 0.5) {\n                    continue;\n                }\n                float tiA = cellStart + float(ciA) * cellSpacing;\n                if (tiA <= 0.0 || tiA >= 0.98) {\n                    continue;\n                }\n                float dsA = s - (tiA * uLength + airOffset);\n                if (dsA < 0.0 || dsA > airLen) {\n                    continue;\n                }\n                float rAir = max(0.004, airDia * mix(mouth, tipR, pow(tiA, expo)));\n                // only a light anti-speckle widening so tiny settings really get tiny\n                float sigA = max(0.002, min(airThick, 0.85) * rAir) + dt * 0.30;\n                float dA = (radial - rAir) / sigA;\n                // hollow centre so it reads as a ring of air, not a filled blob\n                float holeMask = smoothstep(0.0, 0.55 * rAir, radial);\n                float axT = dsA / max(0.012, airLen);\n                // soft ramp at the ring end so the airflow does not start with a hard edge\n                float fadeIn = airFadeIn <= 0.001 ? 1.0 : smoothstep(0.0, airFadeIn, axT);\n                float prof = exp(-dA * dA) * holeMask * fadeIn\n                        * exp(-pow(dsA / max(0.012, airLen * 0.45), 2.0));\n                if (prof > 0.002) {\n                    float aN = fbm2(vec3((s - seconds * airSpeed) * airNoiseFreq,\n                            ang * 1.2, float(ciA) * 3.1 + 7.0));\n                    float dens = max(0.0, 1.0 + airNoise * (aN * 2.0 - 1.0));\n                    float tailA = airTail <= 0.001 ? 1.0\n                            : 1.0 - smoothstep(1.0 - airTail, 1.0, tiA);\n                    float decayA = pow(max(0.0, 1.0 - tiA), airDecay);\n                    emission += uAirColor * (prof * dens * tailA * decayA) * airBright * 0.25;\n                }\n            }\n        }\n\n        // nozzle: white hot disc with the magenta flame holder\n        float discOn = 1.0 - smoothstep(0.008, 0.048, tt);\n        float rootR = max(0.02, mouth * (nozzleSize / 6.0));\n        float rootN = radial / rootR;\n        emission += vec3(1.0) * nozzleDisc * discOn * exp(-rootN * rootN * discSoft) * 0.85 * nozzleOn;\n        emission += uMagColor * magentaAmt * discOn\n                * exp(-pow((rootN - magentaRadius) / magentaWidth, 2.0)) * 0.9 * nozzleOn;\n\n        float emergeN = smoothstep(0.78 - 0.60 * uEmerge, 1.16 - 0.60 * uEmerge,\n                fbm2(vec3(s * 1.7 - seconds * emergeSpeed, rn * 1.6, ang)));\n        // 噪声穿孔：0 = 完全不穿孔（不会出现突然发黑的地块），1 = 老行为\n        float emerge = mix(1.0, emergeN, emergeCarve);\n        acc += emission * (globalOpacity * uIntensity * emerge * dt);\n    }\n\n\n    // ---- Mach rings + wake collars, shaded analytically ----\n    // (see ringCoverage: exact ray-to-circle distance, so they stay solid at any angle\n    //  and get one-pixel anti-aliasing instead of raymarch speckle)\n    float pxBase = 2.0 * uTanHalfFov / max(uScreenH, 1.0);\n    vec3 ringCol = vec3(0.0);\n    vec3 wakeCol = vec3(0.0);\n    if (cellCount > 0.5 && cellDia > 0.01) {\n        float sA = md + nd * t0;\n        float sB = md + nd * t1;\n        int iLo = int(floor((min(sA, sB) / uLength - cellStart) / cellSpacing)) - 1;\n        int iHi = int(ceil((max(sA, sB) / uLength - cellStart) / cellSpacing)) + 1;\n        iLo = max(iLo, 0);\n        iHi = min(iHi, int(cellCount - 0.5));\n        iLo = max(iLo, iHi - 63);\n        for (int ci = iLo; ci <= iHi; ci++) {\n            float ti = cellStart + float(ci) * cellSpacing;\n            if (ti <= 0.0 || ti >= 0.98) {\n                continue;\n            }\n            float rti = max(0.02, mix(mouth, tipR, pow(ti, expo)));\n            float px = pxBase * max(t0, 0.1);\n            // rapid shock-diamond judder: each ring wobbles along the axis, in radius\n            // and in brightness, at ringShakeFreq\n            float shDx = 0.0;\n            float shDr = 0.0;\n            float shBr = 1.0;\n            if (ringShake > 0.0001 || ringFlicker > 0.0001) {\n                float ph = float(ci) * 2.31;\n                float tp = seconds * ringShakeFreq;\n                shDx = (vnoise3(vec3(ph, tp, 1.7)) - 0.5) * 2.0 * ringShake;\n                shDr = (vnoise3(vec3(ph + 5.1, tp, 9.3)) - 0.5) * 2.0 * ringShake;\n                shBr = 1.0 + (vnoise3(vec3(ph + 9.7, tp, 3.1)) - 0.5) * 2.0 * ringFlicker;\n            }\n            if (ringOn > 0.5) {\n                float si = ti * uLength + ringOffset + shDx;\n                if (si < 0.0 || si > uLength) {\n                    si = -1000.0;   // pushed out of the plume: coverage ~ 0\n                }\n                float tailRi = ringTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - ringTail, 1.0, ti);\n                float rc = pow(max(0.0, 1.0 - ti), ringDecay) * tailRi;\n                if (rc > 0.0019) {\n                    float halfR = max(0.004, ringRadScale * rti) + px;\n                    float halfA = max(0.004, ringWidth * ringAxScale) + px;\n                    float grz = 1.0;\n                    float ang0 = 0.0;\n                    float d2 = ringCoverage(si, max(0.02, cellDia * rti + shDr), halfR, halfA,\n                            uCamPos, rd, origin, axis, md, nd, t0, t1, grz, ang0);\n                    d2 /= max(grz * grz, 0.0225);   // keep the band width on screen even\n                    if (d2 < 9.0) {\n                        float jag = 1.0 + ringNoise * (fbm2(vec3(ti * ringNoiseFreq * 3.0 - seconds * 1.1,\n                                float(ci) * 3.7, 7.0)) - 0.5) * 2.0;\n                        ringCol += (uRingColor * exp(-d2)\n                                + uRingCoreColor * exp(-d2 / (ringCoreW * ringCoreW)) * 0.5)\n                                * ringBright * rc * jag * shBr;\n                    }\n                }\n            }\n            if (wakeOn > 0.5) {\n                float tailWi = wakeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - wakeTail, 1.0, ti);\n                float wc = pow(max(0.0, 1.0 - ti), wakeDecay) * tailWi;\n                if (wc > 0.003) {\n                    float wr = rti * wakeDia;\n                    float halfR = max(0.02, wakeWidth * wr) + px;\n                    float halfA = max(0.02, wakeLen * uLength * 0.16 * wakeAxScale) + px;\n                    float jagW = 1.0 + wakeNoise * (fbm2(vec3(ti * wakeNoiseFreq * 3.0 - seconds * 1.3,\n                            float(ci) * 1.9, 2.2)) - 0.5) * 2.0;\n                    for (int j = 1; j <= 3; j++) {\n                        float f = float(j) / 3.0;\n                        float si = ti * uLength + wakeOffset + shDx + wakeLen * uLength * 0.40 * f;\n                        if (si < 0.0 || si > uLength) {\n                            si = -1000.0;\n                        }\n                        float grzW = 1.0;\n                        float angW = 0.0;\n                        float d2 = ringCoverage(si, wr, halfR, halfA,\n                                uCamPos, rd, origin, axis, md, nd, t0, t1, grzW, angW);\n                        d2 /= max(grzW * grzW, 0.04);\n                        wakeCol += uWakeColor * exp(-d2) * (d2 < 16.0 ? 1.0 : 0.0)\n                                * wakeBright * wc * jagW * (1.0 - f * 0.55) * shBr;\n                    }\n                }\n            }\n        }\n    }\n    acc += (ringCol * 0.20 + wakeCol * 0.10) * globalOpacity * uIntensity;\n\n    fragColor = vec4(acc * exposure * masterOn, 1.0);\n}\n";
   private static final String SHELL_DEPTH_VERTEX_SOURCE = "#version 150\n\nin vec3 aPos;\n\nuniform float uScale;\nuniform mat4  uProj;\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform vec3  uOrigin;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform vec3  uAxis;\n\nvoid main() {\n    vec3 scaled = aPos * uScale;\n    vec3 world = uOrigin + uRight * scaled.x + uUp * scaled.y + uAxis * scaled.z;\n    vec3 rel = world - uCamPos;\n    float depth = dot(rel, uCamForward);\n    if (depth <= 0.02) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);\n    gl_Position = uProj * vec4(cam, 1.0);\n}\n";
   private static final String SHELL_DEPTH_FRAGMENT_SOURCE = "#version 150\n\nvoid main() {\n}\n";
   private static int gearDepthProgram = -1;
   private static int gearScale = -1;
   private static int gearProj = -1;
   private static int gearCamPos = -1;
   private static int gearCamRight = -1;
   private static int gearCamUp = -1;
   private static int gearCamForward = -1;
   private static int gearOrigin = -1;
   private static int gearRight = -1;
   private static int gearUp = -1;
   private static int gearAxis = -1;
   private static final FloatBuffer gearProjBuffer = BufferUtils.createFloatBuffer(16);
   private static int passPlumeDepth = -1;
   private static int circleProgram = -1;
   private static int plumeProgram = -1;
   private static int vao = -1;
   private static final boolean SHOW_MAGIC_CIRCLE = false;
   private static final double THRUSTER_MACH_ON = 0.75;
   private static final double THRUSTER_BUILD_SECONDS = 0.5;
   private static final double THRUSTER_BOOST_SECONDS = 0.18;
   private static final double THRUSTER_FOLD_SECONDS = 0.45;
   private static final double THRUSTER_RISE = 0.1;
   private static final double THRUSTER_RISE_BOOST = 0.2777777777777778;
   private static final double THRUSTER_FALL = 0.1111111111111111;
   private static final double THRUSTER_FLAME_RISE = 0.075;
   private static final float MODEL_ANCHOR_LIMIT = (float)Math.toRadians(25.0);
   private static long lastAnchorProbeNanos;
   private static long lastLightProbeNanos;
   private static long lastMotionProbeNanos;
   private static long lastDrawnFrameStamp = Long.MIN_VALUE;
   private static int drawCallsThisFrame;
   private static int duplicateDrawsThisFrame;
   private static int otherPassesThisFrame;
   private static long lastDrawProbeNanos;
   private static final float NOZZLE_RADIUS = 0.28125F;
   private static double thrusterScale = 0.85;
   private static boolean thrusterBuildSounded;
   private static boolean thrusterStowSounded;
   private static boolean boostSequence;
   private static boolean boostFired;
   private static int boostSequenceTicks;
   private static int boostBurstDelayTicks;
   private static final int BOOST_BURST_DELAY_TICKS = 3;
   private static int boostFlameTicks;
   // Engine deployment controls boost timing and audio independently of the equipped shell.
   private static double reveal;
   private static float equippedShellReveal;
   private static final float[] THRUSTER_BOXES = new float[]{
      -3.5F,
      2.0F,
      -5.8F,
      3.5F,
      3.0F,
      -4.4F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      1.0F,
      -3.5F,
      -3.0F,
      -5.8F,
      3.5F,
      -2.0F,
      -4.4F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      1.0F,
      -3.5F,
      -2.0F,
      -5.8F,
      -2.5F,
      2.0F,
      -4.4F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      1.0F,
      2.5F,
      -2.0F,
      -5.8F,
      3.5F,
      2.0F,
      -4.4F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      1.0F,
      -4.1F,
      2.5F,
      -4.4F,
      4.1F,
      3.5F,
      -0.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      -4.1F,
      -3.5F,
      -4.4F,
      4.1F,
      -2.5F,
      -0.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      -4.1F,
      -2.5F,
      -4.4F,
      -3.1F,
      2.5F,
      -0.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      3.1F,
      -2.5F,
      -4.4F,
      4.1F,
      2.5F,
      -0.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      -4.7F,
      3.0F,
      -0.6F,
      4.7F,
      4.0F,
      3.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      -4.7F,
      -4.0F,
      -0.6F,
      4.7F,
      -3.0F,
      3.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      -4.7F,
      -3.0F,
      -0.6F,
      -3.7F,
      3.0F,
      3.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      3.7F,
      -3.0F,
      -0.6F,
      4.7F,
      3.0F,
      3.6F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      0.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      45.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      90.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      135.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      180.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      225.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      270.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.116F,
      1.9F,
      3.0F,
      1.116F,
      3.5F,
      4.4F,
      315.0F,
      0.0F,
      0.0F,
      3.7F,
      2.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      0.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      45.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      90.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      135.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      180.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      225.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      270.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.715F,
      3.4F,
      3.6F,
      1.715F,
      4.9F,
      4.4F,
      315.0F,
      0.0F,
      0.0F,
      4.0F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      0.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      45.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      90.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      135.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      180.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      225.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      270.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -1.695F,
      3.6F,
      4.4F,
      1.695F,
      4.6F,
      5.3F,
      315.0F,
      0.0F,
      0.0F,
      4.85F,
      0.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      0.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      45.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      90.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      135.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      180.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      225.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      270.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -2.025F,
      4.5F,
      5.3F,
      2.025F,
      5.3F,
      6.1F,
      315.0F,
      0.0F,
      0.0F,
      5.7F,
      3.0F,
      -3.6F,
      4.0F,
      -0.2F,
      -2.4F,
      4.8F,
      2.8F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      1.0F,
      2.4F,
      4.0F,
      -0.2F,
      3.6F,
      4.8F,
      2.8F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      1.0F,
      -1.2F,
      3.5F,
      -3.4F,
      1.2F,
      4.0F,
      2.2F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      1.0F,
      -2.0F,
      3.5F,
      -4.2F,
      2.0F,
      3.9F,
      -3.2F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      2.0F,
      -4.85F,
      -1.6F,
      0.2F,
      -4.7F,
      1.6F,
      3.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      3.0F,
      4.7F,
      -1.6F,
      0.2F,
      4.85F,
      1.6F,
      3.0F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      3.0F,
      -4.6F,
      -4.6F,
      -0.4F,
      -3.8F,
      -4.0F,
      3.4F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      2.0F,
      3.8F,
      -4.6F,
      -0.4F,
      4.6F,
      -4.0F,
      3.4F,
      0.0F,
      0.0F,
      0.0F,
      0.0F,
      2.0F
   };
   private static int thrusterProgram = -1;
   private static boolean thrusterMeshNeedsReload;
   private static int thrusterVaoSolid = -1;
   private static int thrusterVboSolid = -1;
   private static int thrusterVaoWire = -1;
   private static int thrusterVboWire = -1;
   private static int thrusterSolidVerts;
   private static int thrusterWireVerts;
   private static float[] thrusterSolidCpu;
   private static int thrusterTriangles;
   private static long[] thrusterSortKeys = new long[0];
   private static FloatBuffer thrusterSortBuffer = BufferUtils.createFloatBuffer(0);
   private static int thrCamPos = -1;
   private static int thrCamRight = -1;
   private static int thrCamUp = -1;
   private static int thrCamFwd = -1;
   private static int thrTan = -1;
   private static int thrAspect = -1;
   private static int thrProj = -1;
   private static final FloatBuffer thrProjBuffer = BufferUtils.createFloatBuffer(16);
   private static int thrOrigin = -1;
   private static int thrRight = -1;
   private static int thrUp = -1;
   private static int thrAxis = -1;
   private static int thrReveal = -1;
   private static int thrTime = -1;
   private static int thrWire = -1;
   private static int thrScale = -1;
   private static int thrBodyA = -1;
   private static int thrBodyB = -1;
   private static int thrLegA = -1;
   private static int thrLegB = -1;
   private static int thrLight = -1;
   private static int thrTint = -1;
   private static int thrTex = -1;
   private static int thrUseTex = -1;
   private static int thrDepthTex = -1;
   private static int thrUseDepth = -1;
   private static int thrScreen = -1;
   private static int thrMach = -1;
   private static double passMach;
   private static int thrLightDir = -1;
   private static int thrSkyDir = -1;
   private static int plumeProjL = -1;
   private static int plumeDepthTexL = -1;
   private static int plumeUseDepthL = -1;
   private static int plumeScreenL = -1;
   private static final FloatBuffer plumeProjBuffer = BufferUtils.createFloatBuffer(16);
   private static final ResourceLocation JETPACK_MESH = ResourceLocation.fromNamespaceAndPath("projectmach", "effect/jetpack_mesh.txt");
   private static final ResourceLocation JETPACK_TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/jetpack.png");
   private static int jetpackTextureId = -1;
   private static boolean thrusterMeshTextured;
   private static int passSceneDepth = -1;
   private static int bodyDepthFbo = -1;
   private static int bodyDepthTex = -1;
   private static int bodyDepthWidth;
   private static int bodyDepthHeight;
   private static int bodyDepthScreenW = 1;
   private static int bodyDepthScreenH = 1;
   private static long bodyDepthLogMs;
   private static boolean pilotDepthReady;
   private static long pilotDepthStampMs;
   private static String bodyDepthError = "";
   private static Vec3 passLightDir = new Vec3(0.35, 0.8, 0.5);
   private static Vec3 passSkyDir = new Vec3(0.0, 1.0, 0.0);
   private static long lastDepthProbeNanos;
   private static long lastPackProbeNanos;
   private static boolean failed;
   private static int circleCamPos = -1;
   private static int circleCamRight = -1;
   private static int circleCamUp = -1;
   private static int circleCamFwd = -1;
   private static int circleTan = -1;
   private static int circleAspect = -1;
   private static int circleOrigin = -1;
   private static int circleNormal = -1;
   private static int circleRight = -1;
   private static int circleUp = -1;
   private static int circleRadius = -1;
   private static int circleDraw = -1;
   private static int circleSpin = -1;
   private static int circleShake = -1;
   private static int circleIntensity = -1;
   private static int circleTime = -1;
   private static int plumeCamPos = -1;
   private static int plumeCamRight = -1;
   private static int plumeCamUp = -1;
   private static int plumeCamFwd = -1;
   private static int plumeTan = -1;
   private static int plumeAspect = -1;
   private static int plumeScreenH = -1;
   private static int plumeSteps = -1;
   private static int plumeShakeLoc = -1;
   private static int plumeBodyA = -1;
   private static int plumeBodyB = -1;
   private static int plumeLegA = -1;
   private static int plumeLegB = -1;
   private static int plumeOrigin = -1;
   private static int plumeAxis = -1;
   private static int plumeRight = -1;
   private static int plumeUp = -1;
   private static int plumeLength = -1;
   private static int plumeRadiusMouth = -1;
   private static int plumeRadiusTip = -1;
   private static int plumeRadiusMax = -1;
   private static int plumeEmerge = -1;
   private static int plumeIntensity = -1;
   private static int plumeTime = -1;
   private static final int[] plumePacked = new int[25];
   private static final int[] plumeColorLoc = new int[8];
   private static double draw;
   private static double plume;
   private static boolean logged;
   private static final float PX = 0.016129032F;
   private static final float TUNE_LENGTH = 3.0938F;
   private static final float TUNE_MOUTH = 0.15750967F;
   private static final float TUNE_TIP = 0.026209679F;
   private static final float TUNE_EXPO = 1.0F;
   private static final float TUNE_TUBE_OPACITY = 10.0F;
   private static final float TUNE_TUBE_FADE = 2.25F;
   private static final float TUNE_CORE_BRIGHT = 40.0F;
   private static final float TUNE_CORE_CLEAR = 1.0F;
   private static final float TUNE_HOLLOW_START = -0.67F;
   private static final float TUNE_HOLLOW_SPAN = 1.32F;
   private static final float TUNE_EDGE_BRIGHT = 13.5F;
   private static final float TUNE_EDGE_DECAY = 0.25F;
   private static final float TUNE_OUT_BRIGHT = 0.0F;
   private static final float TUNE_OUT_WIDTH = 0.0F;
   private static final float TUNE_OUT_FALLOFF = 0.05F;
   private static final float TUNE_IN_BRIGHT = 0.35F;
   private static final float TUNE_IN_WIDTH = 0.2F;
   private static final float TUNE_IN_FALLOFF = 0.05F;
   private static final float TUNE_EDGE_TAIL = 0.95F;
   private static final float TUNE_TUBE_GLOW = 0.4F;
   private static final float TUNE_FLOW_BRIGHT = 17.5F;
   private static final float TUNE_FLOW_SPEED = 46.0F;
   private static final float TUNE_FLOW_SPREAD = 0.48F;
   private static final float TUNE_FLOW_DIA = 1.28F;
   private static final float TUNE_FLOW_OFFSET = 5.0F;
   private static final float TUNE_WAKE_OFFSET = -0.0625F;
   private static final float TUNE_RING_OFFSET = 0.0F;
   private static final float TUNE_HALO_WIDTH = 0.02F;
   private static final float TUNE_MAGENTA_WIDTH = 0.16F;
   private static final float TUNE_RING_CORE_W = 0.5F;
   private static final float TUNE_CORE_RADIUS = 1.07F;
   private static final float TUNE_DISC_SOFT = 2.2F;
   private static final float TUNE_RING_SHAKE = 0.0094F;
   private static final float TUNE_RING_SHAKE_FREQ = 60.0F;
   private static final float TUNE_RING_FLICKER = 0.19F;
   private static final float TUNE_EMERGE_SPEED = 0.0F;
   private static final float TUNE_EDGE_SPEED = 0.9F;
   private static final float TUNE_RIM_RADIUS = 1.17F;
   private static final float TUNE_RIM_THICK = 0.01F;
   private static final float TUNE_RIM_NOISE_FREQ = 10.0F;
   private static final float TUNE_RIM_SPEED = 86.5F;
   private static final float TUNE_RIM_NOISE = 2.12F;
   private static final float TUNE_EMERGE_CARVE = 0.45F;
   private static final float TUNE_MID_CLEAR = 1.0F;
   private static final float TUNE_AIR_BRIGHT = 65.0F;
   private static final float TUNE_AIR_DIA = 0.43F;
   private static final float TUNE_AIR_THICK = 0.204F;
   private static final float TUNE_AIR_LEN = 0.3563F;
   private static final float TUNE_AIR_NOISE = 1.2F;
   private static final float TUNE_AIR_NOISE_FREQ = 8.0F;
   private static final float TUNE_AIR_SPEED = 25.5F;
   private static final float TUNE_AIR_DECAY = 1.9F;
   private static final float TUNE_AIR_OFFSET = -0.2812F;
   private static final float TUNE_AIR_TAIL = 0.9F;
   private static final float TUNE_AIR_FADE_IN = 0.35F;
   private static final float TUNE_FLOW_DECAY = 2.65F;
   private static final float TUNE_TEX_CONTRAST = 1.9F;
   private static final float TUNE_STREAK_LEN = 2.05F;
   private static final float TUNE_STREAK_WIDTH = 0.85F;
   private static final float TUNE_FLOW_TAIL = 0.67F;
   private static final float TUNE_EDGE_NOISE = 8.0F;
   private static final float TUNE_EDGE_NOISE_FREQ = 0.0F;
   private static final float TUNE_OPACITY = 1.5F;
   private static final float TUNE_CELL_COUNT = 31.0F;
   private static final float TUNE_CELL_START = 0.11F;
   private static final float TUNE_CELL_SPACING = 0.08F;
   private static final float TUNE_CELL_DIA = 0.94F;
   private static final float TUNE_RING_BRIGHT = 5.25F;
   private static final float TUNE_RING_WIDTH = 0.02016129F;
   private static final float TUNE_RING_DECAY = 2.25F;
   private static final float TUNE_RING_TAIL = 1.0F;
   private static final float TUNE_RING_NOISE = 0.7F;
   private static final float TUNE_RING_NOISE_FREQ = 59.0F;
   private static final float TUNE_WAKE_BRIGHT = 3.75F;
   private static final float TUNE_WAKE_DECAY = 3.2F;
   private static final float TUNE_WAKE_LEN = 0.26F;
   private static final float TUNE_WAKE_WIDTH = 0.31F;
   private static final float TUNE_WAKE_DIA = 1.14F;
   private static final float TUNE_WAKE_TAIL = 1.0F;
   private static final float TUNE_WAKE_NOISE = 0.8F;
   private static final float TUNE_WAKE_NOISE_FREQ = 0.0F;
   private static final float TUNE_NOZZLE_DISC = 5.4F;
   private static final float TUNE_NOZZLE_SIZE = 3.9F;
   private static final float TUNE_MAGENTA = 2.35F;
   private static final float TUNE_MAGENTA_RADIUS = 0.63F;
   private static final float TUNE_SHELL_W = 0.17F;
   private static final float TUNE_RING_AX = 0.3F;
   private static final float TUNE_RING_RAD = 0.47F;
   private static final float TUNE_WAKE_AX = 10.3F;
   private static final float TUNE_PLUME_SHAKE = 0.012F;
   private static final float TUNE_EXPOSURE = 0.35F;
   private static boolean remoteOverdrivePalette;
   private static boolean remotePassActive;
   private static int remoteSavedProgram;
   private static int remoteSavedVao;
   private static boolean remoteSavedDepth;
   private static boolean remoteSavedBlend;
   private static boolean remoteSavedCull;
   private static boolean remoteSavedDepthMask;
   private static int remoteSavedActiveTexture;
   private static int remoteSavedTexture0;
   private static int remoteSavedTexture1;
   private static int remoteSceneDepth = -1;
   private static int remoteSceneWidth = 1;
   private static int remoteSceneHeight = 1;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null && !mc.isPaused()) {
            int stage = DabrBoost.getStage();
            boolean powered = stage >= 1 || EffectEditMode.isActive();
            boolean countingDown = stage == 3 && Stage3Sequence.getState() == 1;
            if (powered) {
            }

            draw = Math.max(0.0, draw - 0.11904761904761904);
            double target = 0.0;
            boolean speedLocked = SpeedLock.isLocked();
            if (powered && !countingDown && (player.isFallFlying() || RealisticFlight.isRealisticFlying(player))) {
               target = Throttle.value();
               if (speedLocked) {
                  target = 1.0;
               }

               if (DabrBoost.isOverdriveBurning()) {
                  target = Math.max(target, 0.92);
               }
            }

            boolean editing = EffectEditMode.isActive() && (EffectEditMode.isEditing("afterburner") || EffectEditMode.isEditing("thruster"));
            boolean placing = false;
            if (editing) {
               reveal = 1.0;
               plume = Math.max(plume, 0.9);
            }

            thrusterScale = EffectOffsets.scale("thruster");
            boolean flyingNow = player.isFallFlying() || RealisticFlight.isRealisticFlying(player) || EffectEditMode.isActive();
            double mach = player.getDeltaMovement().length() / DabrBoost.mach1Speed();
            passMach = mach;
            boolean burningOverdrive = DabrBoost.isOverdriveBurning();
            boolean leverOpen = Throttle.value() > 0.05;
            boolean thrustOn = leverOpen || speedLocked;
            boolean boostBuilding = boostSequence && !boostFired;
            boolean jetpackOn = jetpackVisualsEnabled();
            boolean canCarryThruster = powered && flyingNow && jetpackOn;
            boolean wantThruster = canCarryThruster && (boostBuilding || thrustOn && mach >= 0.75);
            if (!placing) {
               if (!wantThruster) {
                  if (plume <= 0.05 || !canCarryThruster) {
                     if (reveal > 0.02 && !thrusterStowSounded) {
                        thrusterStowSounded = true;
                        playThrusterSound((SoundEvent)ElytraFlightFx.THRUSTER_STOW.get(), 0.9F * thrusterGain(), 1.0F);
                     }

                     reveal = Math.max(0.0, reveal - 0.1111111111111111);
                  }
               } else {
                  boolean fast = boostBuilding || burningOverdrive;
                  reveal = Math.min(1.0, reveal + (fast ? 0.2777777777777778 : 0.1));
                  if (!thrusterBuildSounded) {
                     thrusterBuildSounded = true;
                     thrusterStowSounded = false;
                     if (fast) {
                        playThrusterSound((SoundEvent)ElytraFlightFx.THRUSTER_DEPLOY_FAST.get(), 1.0F * thrusterGain(), 1.0F);
                     } else {
                        playThrusterSound((SoundEvent)ElytraFlightFx.THRUSTER_DEPLOY.get(), 0.9F * thrusterGain(), 1.0F);
                     }

                     MachProbe.event("thruster_build_audio", fast ? "fast" : "normal");
                  }

                  if (boostBuilding && reveal >= 0.999 && ++boostBurstDelayTicks >= 3) {
                     fireBoostBurst();
                  }
               }

               if (jetpackOn && reveal < 0.999) {
                  target *= smoothStep(0.85, 1.0, reveal);
               }

               if (boostBuilding && reveal >= 0.999) {
                  target = 0.0;
               }

               if (reveal <= 0.02) {
                  thrusterBuildSounded = false;
                  thrusterStowSounded = false;
                  boostSequence = false;
                  boostFired = false;
                  boostSequenceTicks = 0;
                  boostBurstDelayTicks = 0;
               }

               if (boostSequence && !boostFired && ++boostSequenceTicks > 30) {
                  fireBoostBurst();
               }

               if (boostFlameTicks > 0) {
                  boostFlameTicks--;
                  target = 1.0;
               }
            }

            boolean wornInFlight = player.isFallFlying() && ElytraPhysics.wearingUnit(player);
            equippedShellReveal = jetpackOn && wornInFlight ? Math.min(1.0F, equippedShellReveal + 0.1F) : 0.0F;
            if (!placing && !jetpackOn) {
               reveal = 0.0;
            }
            if (!placing && (countingDown || Stage3Sequence.isBurning())) {
               double keep = countingDown ? Stage3Sequence.modelWireKeep(0.0F) : 0.0;
               reveal = Math.min(reveal, keep);
               equippedShellReveal = Math.min(equippedShellReveal, (float)keep);
               plume = Math.min(plume, keep);
               target = Math.min(target, keep);
            }

            double flameRise = burningOverdrive ? 0.55 : 0.075;
            boolean braking = Minecraft.getInstance().options != null && Minecraft.getInstance().options.keyDown.isDown();
            double flameFall = flyingNow && !braking ? 0.05 : 0.3;
            plume = plume + (target - plume) * (target > plume ? flameRise : flameFall);
            ThrusterEngineAudio.tick(!placing && reveal > 0.05, plume, target > plume + 0.01, braking);
            if (!logged && draw > 0.02) {
               logged = true;
               MachProbe.event("afterburner_fx", "circle drawn stage=" + stage + " throttle=" + String.format("%.2f", Throttle.value()));
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         if (event.getStage() == Stage.AFTER_ENTITIES) {
            Minecraft entityStage = Minecraft.getInstance();
            if (!pilotDepthReady && entityStage.player != null && entityStage.level != null && entityStage.screen == null) {
               capturePilotDepth(entityStage, event.getPartialTick().getGameTimeDeltaPartialTick(false));
            }
         } else if (event.getStage() == Stage.AFTER_LEVEL) {
            float shellReveal = revealStrength();
            if (draw > 0.01 || plume > 0.01 || shellReveal > 0.01F) {
               Minecraft mc = Minecraft.getInstance();
               LocalPlayer player = mc.player;
               if (player != null && mc.level != null && (mc.screen == null || EffectEditMode.isActive()) && !mc.isPaused()) {
                  if (mc.options == null || !mc.options.getCameraType().isFirstPerson()) {
                     boolean drawShockwave = draw > 0.01 && (!FxConfig.SPEC.isLoaded() || FxConfig.ENABLE_SHOCKWAVES.get());
                     if (shellReveal > 0.01F || plume > 0.01 || drawShockwave) {
                        RenderSystem.assertOnRenderThread();
                        if (ensureInitialized()) {
                           drawCallsThisFrame++;
                           float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                           double time = (float)mc.level.getGameTime() + partial;
                           Camera camera = mc.gameRenderer.getMainCamera();
                           Vec3 camPos = camera.getPosition();
                           Vec3 playerPos = player.getPosition(partial);
                           boolean modelSpace = EffectSpace.active(player);
                           Quaternionf localRotation = modelSpace ? EffectSpace.rotation() : null;
                           Vector3f worldForward = new Matrix3f().rotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().rotation()).transform(new Vector3f(0.0F, 0.0F, -1.0F));
                           Vector3f worldUp = new Matrix3f().rotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().rotation()).transform(new Vector3f(0.0F, 1.0F, 0.0F));
                           Vector3f worldRight = new Matrix3f().rotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().rotation()).transform(new Vector3f(1.0F, 0.0F, 0.0F));
                           if (worldForward.lengthSquared() < 0.5F) {
                              worldForward = new Vector3f(camera.getLookVector());
                              worldUp = new Vector3f(camera.getUpVector());
                              worldRight = new Vector3f(camera.getLeftVector()).negate();
                           }

                           worldForward.normalize();
                           worldUp.normalize();
                           worldRight.normalize();
                           float viewDot = worldForward.dot(camera.getLookVector());
                           boolean perspectivePass = Math.abs(RenderSystem.getProjectionMatrix().m11()) > 0.3F;
                           if (viewDot < 0.9F && !perspectivePass) {
                              otherPassesThisFrame++;
                           } else {
                              float stampPartial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                              long frameStamp = mc.level.getGameTime() * 2000L + (long)(stampPartial * 1000.0F);
                              if (frameStamp == lastDrawnFrameStamp) {
                                 duplicateDrawsThisFrame++;
                              } else {
                                 lastDrawnFrameStamp = frameStamp;
                                 long nowNanos = System.nanoTime();
                                 if (nowNanos - lastDrawProbeNanos > 2000000000L) {
                                    MachProbe.event(
                                       "effect_draws",
                                       "calls=" + drawCallsThisFrame + " otherPass=" + otherPassesThisFrame + " duplicates=" + duplicateDrawsThisFrame
                                    );
                                    drawCallsThisFrame = 0;
                                    otherPassesThisFrame = 0;
                                    duplicateDrawsThisFrame = 0;
                                    lastDrawProbeNanos = nowNanos;
                                 }

                                 Vec3 frameCamPos;
                                 Vec3 frameOrigin;
                                 Vec3 frameNormal;
                                 Vec3 frameRight;
                                 Vec3 frameUp;
                                 Vector3f camForward;
                                 Vector3f camUp;
                                 Vector3f camRight;
                                 if (modelSpace) {
                                    frameCamPos = EffectSpace.toLocal(localRotation, camPos.subtract(playerPos));
                                    frameOrigin = Vec3.ZERO;
                                    frameNormal = new Vec3(0.0, 1.0, 0.0);
                                    frameRight = new Vec3(1.0, 0.0, 0.0);
                                    frameUp = new Vec3(0.0, 0.0, 1.0);
                                    camForward = toVector(EffectSpace.toLocal(localRotation, new Vec3(worldForward.x, worldForward.y, worldForward.z)));
                                    camUp = toVector(EffectSpace.toLocal(localRotation, new Vec3(worldUp.x, worldUp.y, worldUp.z)));
                                    camRight = toVector(EffectSpace.toLocal(localRotation, new Vec3(worldRight.x, worldRight.y, worldRight.z)));
                                 } else {
                                    Vec3 motion = player.getDeltaMovement();
                                    Vec3 head = motion.lengthSqr() > 1.0E-4 ? motion.normalize() : player.getLookAngle().normalize();
                                    Vec3 helper = Math.abs(head.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
                                    Vec3 right = head.cross(helper);
                                    if (right.lengthSqr() < 1.0E-6) {
                                       right = new Vec3(1.0, 0.0, 0.0);
                                    }

                                    right = right.normalize();
                                    Vec3 up = head.cross(right).normalize();
                                    frameCamPos = Vec3.ZERO;
                                    frameOrigin = playerPos.subtract(camPos);
                                    frameNormal = head;
                                    frameRight = right;
                                    frameUp = up;
                                    camForward = worldForward;
                                    camUp = worldUp;
                                    camRight = worldRight;
                                 }

                                 if (modelSpace) {
                                    Quaternionf anchorDelta = modelAnchorDelta(camRight, camUp, camForward);
                                    if (anchorDelta != null) {
                                       frameRight = rotateVec(frameRight, anchorDelta);
                                       frameNormal = rotateVec(frameNormal, anchorDelta);
                                       frameUp = rotateVec(frameUp, anchorDelta);
                                    }
                                 }

                                 double airspeed = player.getDeltaMovement().length();
                                 double shakeRamp = Math.min(1.0, Math.max(0.0, (airspeed - 1.2) / 8.0));
                                 double packShake = DabrBoost.getStage() == 3 ? 0.0 : 0.0215 * shakeRamp;
                                 if ((shellReveal > 0.01F || plume > 0.01) && packShake > 1.0E-4) {
                                    double shakeTime = time * 0.05;
                                    frameOrigin = frameOrigin.add(
                                          frameRight.scale((Math.sin(shakeTime * 80.0) * 0.5 + Math.sin(shakeTime * 134.0) * 0.25) * packShake)
                                       )
                                       .add(frameUp.scale((Math.cos(shakeTime * 107.0) * 0.45 + Math.cos(shakeTime * 167.0) * 0.15) * packShake * 0.9))
                                       .add(frameNormal.scale(Math.sin(shakeTime * 64.0 + 1.3) * 0.2 * packShake * 0.5));
                                 }

                                 if (System.nanoTime() - lastMotionProbeNanos > 2000000000L) {
                                    lastMotionProbeNanos = System.nanoTime();
                                    MachProbe.event("model_motion", String.format(Locale.ROOT, "speed=%.2f shake=%.4f", airspeed, packShake));
                                 }

                                 Vec3 afterburnerOffset = EffectOffsets.raw("afterburner");
                                 Vec3 plumeOrigin = frameOrigin.add(frameRight.scale(afterburnerOffset.x))
                                    .add(frameNormal.scale(afterburnerOffset.y))
                                    .add(frameUp.scale(afterburnerOffset.z));
                                 float worldLight = worldLight(Minecraft.getInstance(), player);
                                 float timeOfDay = mc.level.getTimeOfDay(partial);
                                 double sunAngle = timeOfDay * Math.PI * 2.0;
                                 Vec3 sunWorld = new Vec3(Math.sin(sunAngle), Math.max(Math.cos(sunAngle), 0.22), 0.0).normalize();
                                 Vec3 skyWorld = new Vec3(0.0, 1.0, 0.0);
                                 if (modelSpace) {
                                    passLightDir = EffectSpace.toLocal(localRotation, sunWorld);
                                    passSkyDir = EffectSpace.toLocal(localRotation, skyWorld);
                                 } else {
                                    passLightDir = sunWorld;
                                    passSkyDir = skyWorld;
                                 }

                                 if (System.nanoTime() - lastLightProbeNanos > 2000000000L) {
                                    lastLightProbeNanos = System.nanoTime();
                                    MachProbe.event("world_light", String.format("%.2f", worldLight));
                                 }

                                 Vec3 packOffset = EffectOffsets.raw("thruster");
                                 Vec3 bodySpine = frameOrigin.add(frameRight.scale(packOffset.x))
                                    .add(frameNormal.scale(packOffset.y))
                                    .add(frameUp.scale(packOffset.z - 0.16));
                                 Vec3 bodyHip = bodySpine.add(frameNormal.scale(-0.2));
                                 Vec3 bodyChest = bodySpine.add(frameNormal.scale(0.55));
                                 Vec3 legFoot = bodySpine.add(frameNormal.scale(-1.1));
                                 Vec3 legKnee = bodySpine.add(frameNormal.scale(-0.2));
                                 int previousProgram = GL11.glGetInteger(35725);
                                 int previousVao = GL11.glGetInteger(34229);
                                 boolean depthWasEnabled = GL11.glIsEnabled(2929);
                                 boolean blendWasEnabled = GL11.glIsEnabled(3042);
                                 boolean cullWasEnabled = GL11.glIsEnabled(2884);
                                 boolean depthMask = GL11.glGetBoolean(2930);
                                 int previousActiveTexture = GL11.glGetInteger(34016);
                                 GL13.glActiveTexture(33984);
                                 int previousTexture0 = GL11.glGetInteger(32873);
                                 GL13.glActiveTexture(33985);
                                 int previousTexture1 = GL11.glGetInteger(32873);

                                 try {
                                    GL11.glDisable(2929);
                                    GL11.glDepthMask(false);
                                    GL11.glEnable(3042);
                                    GL11.glBlendFunc(1, 1);
                                    GL11.glDisable(2884);
                                    GL30.glBindVertexArray(vao);
                                    passSceneDepth = takePilotDepth();
                                    passPlumeDepth = passSceneDepth;
                                    long depthProbeNow = System.nanoTime();
                                    if (depthProbeNow - lastDepthProbeNanos > 3000000000L) {
                                       lastDepthProbeNanos = depthProbeNow;
                                       MachProbe.event("scene_depth", passSceneDepth > 0 ? "on" : "off");
                                    }

                                    if (Stage3Sequence.isBurning()) {
                                       long packProbeNow = System.nanoTime();
                                       if (packProbeNow - lastPackProbeNanos > 1000000000L) {
                                          lastPackProbeNanos = packProbeNow;
                                          LOG.info(
                                             "[projectmach] od_pack reveal={} plume={} draw={} sceneDepth={} modelSpace={} view={} fov={} camType={}",
                                             new Object[]{
                                                fmt(shellReveal),
                                                fmt(plume),
                                                fmt(draw),
                                                passSceneDepth,
                                                modelSpace,
                                                fmt(viewDot),
                                                fmt(((Integer)mc.options.fov().get()).intValue()),
                                                mc.options.getCameraType()
                                             }
                                          );
                                       }
                                    }

                                    SceneTint.update();
                                    if (shellReveal > 0.01F && thrusterProgram > 0) {
                                       Vec3 thrusterOffset = EffectOffsets.raw("thruster");
                                       Vec3 thrusterOrigin = frameOrigin.add(frameRight.scale(thrusterOffset.x))
                                          .add(frameNormal.scale(thrusterOffset.y))
                                          .add(frameUp.scale(thrusterOffset.z));
                                       drawThruster(
                                          shellReveal,
                                          frameCamPos,
                                          thrusterOrigin,
                                          frameNormal.scale(-1.0),
                                          frameRight,
                                          frameUp,
                                          camForward,
                                          camUp,
                                          camRight,
                                          time,
                                          worldLight,
                                          bodyHip,
                                          bodyChest,
                                          legFoot,
                                          legKnee
                                       );
                                       passPlumeDepth = writeShellDepth(
                                          frameCamPos,
                                          thrusterOrigin,
                                          frameNormal.scale(-1.0),
                                          frameRight,
                                          frameUp,
                                          (float)thrusterScale,
                                          passSceneDepth <= 0,
                                          camForward,
                                          camUp,
                                          camRight
                                       );
                                    }

                                    if (plume > 0.01) {
                                       double halfSpacing = EffectOffsets.spacing("afterburner") * 0.5;
                                       Vec3 sideOffset = frameRight.scale(halfSpacing);
                                       drawPlume(
                                          frameCamPos,
                                          plumeOrigin.subtract(sideOffset),
                                          frameNormal.scale(-1.0),
                                          frameRight,
                                          frameUp,
                                          camForward,
                                          camUp,
                                          camRight,
                                          time,
                                          bodyHip,
                                          bodyChest,
                                          legFoot,
                                          legKnee,
                                          plume
                                       );
                                       drawPlume(
                                          frameCamPos,
                                          plumeOrigin.add(sideOffset),
                                          frameNormal.scale(-1.0),
                                          frameRight,
                                          frameUp,
                                          camForward,
                                          camUp,
                                          camRight,
                                          time,
                                          bodyHip,
                                          bodyChest,
                                          legFoot,
                                          legKnee,
                                          plume
                                       );
                                    }

                                    if (drawShockwave) {
                                       drawCircle(frameCamPos, plumeOrigin, frameNormal, frameRight, frameUp, camForward, camUp, camRight, time);
                                    }
                                 } finally {
                                    passSceneDepth = -1;
                                    passPlumeDepth = -1;
                                    GL13.glActiveTexture(33985);
                                    GL11.glBindTexture(3553, previousTexture1);
                                    GL13.glActiveTexture(33984);
                                    GL11.glBindTexture(3553, previousTexture0);
                                    GL13.glActiveTexture(previousActiveTexture);
                                    GL20.glUseProgram(previousProgram);
                                    GL30.glBindVertexArray(previousVao);
                                    GL11.glDepthMask(depthMask);
                                    if (depthWasEnabled) {
                                       GL11.glEnable(2929);
                                    } else {
                                       GL11.glDisable(2929);
                                    }

                                    if (blendWasEnabled) {
                                       GL11.glEnable(3042);
                                    } else {
                                       GL11.glDisable(3042);
                                    }

                                    if (cullWasEnabled) {
                                       GL11.glEnable(2884);
                                    } else {
                                       GL11.glDisable(2884);
                                    }

                                    RenderSystem.setShader(() -> (ShaderInstance)null);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void drawCircle(
      Vec3 camPos, Vec3 origin, Vec3 normal, Vec3 right, Vec3 up, Vector3f camForward, Vector3f camUp, Vector3f camRight, double time
   ) {
      double radius = 0.14 * (0.82 + 0.18 * draw);
      float spin = (float)(time * 0.018);
      float intensity = (float)(draw * (0.85 + 0.15 * Math.sin(time * 0.12)));
      GL20.glUseProgram(circleProgram);
      RawMeteorRenderer.uploadCameraBasis(camForward, camUp, camRight, circleCamRight, circleCamUp, circleCamFwd, circleTan, circleAspect, Minecraft.getInstance());
      GL20.glUniform3f(circleCamPos, (float)camPos.x, (float)camPos.y, (float)camPos.z);
      GL20.glUniform3f(circleOrigin, (float)origin.x, (float)origin.y, (float)origin.z);
      GL20.glUniform3f(circleNormal, (float)normal.x, (float)normal.y, (float)normal.z);
      GL20.glUniform3f(circleRight, (float)right.x, (float)right.y, (float)right.z);
      GL20.glUniform3f(circleUp, (float)up.x, (float)up.y, (float)up.z);
      GL20.glUniform1f(circleRadius, (float)radius);
      GL20.glUniform1f(circleDraw, (float)draw);
      GL20.glUniform1f(circleSpin, spin);
      GL20.glUniform1f(circleShake, (float)(0.14 * Math.pow(plume, 1.5)));
      GL20.glUniform1f(circleIntensity, intensity);
      GL20.glUniform1f(circleTime, (float)time * 0.05F);
      GL11.glDrawArrays(4, 0, 3);
   }

   private static Vector3f hexColor(String hex) {
      try {
         int rgb = Integer.parseInt(hex.substring(1), 16);
         return new Vector3f((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F);
      } catch (RuntimeException var2) {
         return new Vector3f(1.0F, 1.0F, 1.0F);
      }
   }

   private static void uploadVec4(int loc, float x, float y, float z, float w) {
      GL20.glUniform4f(loc, x, y, z, w);
   }

   private static void uploadVec3(int loc, Vector3f c) {
      GL20.glUniform3f(loc, c.x, c.y, c.z);
   }

   private static void drawPlume(
      Vec3 camPos,
      Vec3 origin,
      Vec3 axis,
      Vec3 right,
      Vec3 up,
      Vector3f camForward,
      Vector3f camUp,
      Vector3f camRight,
      double time,
      Vec3 bodyA,
      Vec3 bodyB,
      Vec3 legA,
      Vec3 legB,
      double throttle
   ) {
      double scale = 0.38 + 0.62 * throttle;
      double plumeScale = EffectOffsets.scale("afterburner");
      double plumeLengthScale = EffectOffsets.length("afterburner");
      double length = 3.0938F * scale * plumeLengthScale;
      double nozzleRadius = 0.28125 * plumeScale;
      double radiusTip = nozzleRadius * 0.16640045F;
      double rnLimit = 1.0 + Math.max(0.0, 0.05);
      rnLimit = Math.max(rnLimit, 2.3499999940395355);
      rnLimit = Math.max(rnLimit, 2.200199980545044);
      rnLimit = Math.max(rnLimit, 1.28F);
      rnLimit = Math.max(rnLimit, 1.0439999990165234);
      rnLimit = Math.max(rnLimit, Math.max(1.1700000286102294, 0.6695000074605145));
      double radiusMax = Math.max(nozzleRadius, radiusTip) * rnLimit + 0.3;
      float intensity = (float)(Math.pow(throttle, 1.35) * (0.9 + 0.1 * Math.sin(time * 0.35)) * (1.0 + 0.2 * smoothStep(0.55, 1.0, throttle)));
      GL20.glUseProgram(plumeProgram);
      RawMeteorRenderer.uploadCameraBasis(camForward, camUp, camRight, plumeCamRight, plumeCamUp, plumeCamFwd, plumeTan, plumeAspect, Minecraft.getInstance());
      GL20.glUniform3f(plumeCamPos, (float)camPos.x, (float)camPos.y, (float)camPos.z);
      GL20.glUniform3f(plumeOrigin, (float)origin.x, (float)origin.y, (float)origin.z);
      GL20.glUniform3f(plumeAxis, (float)axis.x, (float)axis.y, (float)axis.z);
      GL20.glUniform3f(plumeRight, (float)right.x, (float)right.y, (float)right.z);
      GL20.glUniform3f(plumeUp, (float)up.x, (float)up.y, (float)up.z);
      GL20.glUniform1f(plumeLength, (float)length);
      GL20.glUniform1f(plumeRadiusMax, (float)radiusMax);
      GL20.glUniform1f(plumeScreenH, Math.max(1, Minecraft.getInstance().getWindow().getHeight()));
      GL20.glUniform1i(plumeSteps, 40);
      GL20.glUniform1f(plumeShakeLoc, (float)(0.012F * Math.pow(throttle, 1.3)));
      Minecraft plumeMc = Minecraft.getInstance();
      plumeProjBuffer.clear();
      RenderSystem.getProjectionMatrix().get(plumeProjBuffer);
      GL20.glUniformMatrix4fv(plumeProjL, false, plumeProjBuffer);
      GL13.glActiveTexture(33985);
      GL11.glBindTexture(3553, passPlumeDepth > 0 ? passPlumeDepth : 0);
      GL20.glUniform1i(plumeDepthTexL, 1);
      GL20.glUniform1i(plumeUseDepthL, passPlumeDepth > 0 ? 1 : 0);
      GL20.glUniform2f(plumeScreenL, bodyDepthScreenW, bodyDepthScreenH);
      GL20.glUniform3f(plumeBodyA, (float)bodyA.x, (float)bodyA.y, (float)bodyA.z);
      GL20.glUniform3f(plumeBodyB, (float)bodyB.x, (float)bodyB.y, (float)bodyB.z);
      GL20.glUniform3f(plumeLegA, (float)legA.x, (float)legA.y, (float)legA.z);
      GL20.glUniform3f(plumeLegB, (float)legB.x, (float)legB.y, (float)legB.z);
      GL20.glUniform1f(plumeEmerge, (float)throttle);
      GL20.glUniform1f(plumeIntensity, intensity);
      GL20.glUniform1f(plumeTime, (float)(time * 0.05));
      uploadVec4(plumePacked[0], (float)nozzleRadius, (float)radiusTip, 1.0F, 5.0F);
      uploadVec4(plumePacked[1], 10.0F, 2.25F, 40.0F, 1.0F);
      uploadVec4(plumePacked[2], -0.67F, 1.32F, 13.5F, 0.25F);
      uploadVec4(plumePacked[3], 0.0F, 0.0F, 0.05F, 0.35F);
      uploadVec4(plumePacked[4], 0.2F, 0.05F, 0.95F, 0.4F);
      uploadVec4(plumePacked[5], 17.5F, 46.0F, 0.48F, 2.65F);
      uploadVec4(plumePacked[6], 1.9F, 2.05F, 0.85F, 0.67F);
      uploadVec4(plumePacked[7], 8.0F, 0.0F, 1.5F, -0.0625F);
      uploadVec4(plumePacked[8], 31.0F, 0.11F, 0.08F, 0.94F);
      uploadVec4(plumePacked[9], 5.25F, 0.02016129F, 2.25F, 1.0F);
      uploadVec4(plumePacked[10], 0.7F, 59.0F, 3.75F, 3.2F);
      uploadVec4(plumePacked[11], 0.26F, 0.31F, 1.14F, 1.0F);
      uploadVec4(plumePacked[12], 0.8F, 0.0F, 5.4F, 3.9F);
      uploadVec4(plumePacked[13], 2.35F, 0.63F, 1.28F, 0.0F);
      uploadVec4(plumePacked[14], 0.17F, 0.3F, 0.47F, 10.3F);
      uploadVec4(plumePacked[15], 0.35F, 1.0F, 1.0F, 1.0F);
      uploadVec4(plumePacked[16], 1.0F, 1.0F, 0.0F, 0.0F);
      uploadVec4(plumePacked[17], 0.02F, 0.16F, 0.5F, 1.07F);
      float shakeScale = (float)(0.3 + 0.7 * throttle);
      uploadVec4(plumePacked[18], 2.2F, 0.0094F * shakeScale, 60.0F, 0.19F * shakeScale);
      uploadVec4(plumePacked[19], 0.0F, 0.9F, 2.12F, 0.0F);
      uploadVec4(plumePacked[20], 1.17F, 0.01F, 10.0F, 86.5F);
      uploadVec4(plumePacked[21], 0.45F, 1.0F, 0.0F, 0.0F);
      uploadVec4(plumePacked[22], 65.0F, 0.43F, 0.204F, 0.3563F);
      uploadVec4(plumePacked[23], 1.2F, 8.0F, 25.5F, 1.9F);
      uploadVec4(plumePacked[24], 0.9F, 1.0F, -0.2812F, 0.35F);
      if (remoteOverdrivePalette) {
         uploadVec3(plumeColorLoc[0], hexColor("#ffd8a8"));
         uploadVec3(plumeColorLoc[1], hexColor("#ff7a33"));
         uploadVec3(plumeColorLoc[2], hexColor("#fff8e8"));
         uploadVec3(plumeColorLoc[3], hexColor("#ff4d1a"));
         uploadVec3(plumeColorLoc[4], hexColor("#fff2d0"));
         uploadVec3(plumeColorLoc[5], hexColor("#ff9a4d"));
         uploadVec3(plumeColorLoc[6], hexColor("#ff5522"));
         uploadVec3(plumeColorLoc[7], hexColor("#ffb070"));
      } else {
         uploadVec3(plumeColorLoc[0], hexColor("#ffb8b8"));
         uploadVec3(plumeColorLoc[1], hexColor("#80aaff"));
         uploadVec3(plumeColorLoc[2], hexColor("#ffffff"));
         uploadVec3(plumeColorLoc[3], hexColor("#ff8b4d"));
         uploadVec3(plumeColorLoc[4], hexColor("#ffffff"));
         uploadVec3(plumeColorLoc[5], hexColor("#99b8ff"));
         uploadVec3(plumeColorLoc[6], hexColor("#c76bff"));
         uploadVec3(plumeColorLoc[7], hexColor("#ff7070"));
      }

      GL11.glDrawArrays(4, 0, 3);
   }

   private static Vector3f toVector(Vec3 vector) {
      return new Vector3f((float)vector.x, (float)vector.y, (float)vector.z);
   }

   private static double smoothStep(double edge0, double edge1, double value) {
      double t = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
      return t * t * (3.0 - 2.0 * t);
   }

   static void invalidateThrusterMesh() {
      thrusterMeshNeedsReload = true;
   }

   private static boolean ensureInitialized() {
      if (circleProgram != -1 && plumeProgram != -1) {
         if (thrusterMeshNeedsReload && thrusterProgram > 0) {
            buildThrusterMesh();
         }
         return true;
      } else if (failed) {
         return false;
      } else {
         try {
            circleProgram = link(
               "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n",
               "#version 150\n\nin vec2 vUv;\nout vec4 fragColor;\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform vec3  uOrigin;\nuniform vec3  uNormal;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform float uRadius;\nuniform float uDraw;\nuniform float uSpin;\nuniform float uShake;      // throttle-driven wobble, in circle radii\nuniform float uIntensity;\nuniform float uTime;\n\nfloat hash21(vec2 p) {\n    p = fract(p * vec2(123.34, 456.21));\n    p += dot(p, p + 45.32);\n    return fract(p.x * p.y);\n}\n\nfloat vnoise(vec2 p) {\n    vec2 i = floor(p);\n    vec2 f = fract(p);\n    vec2 u = f * f * (3.0 - 2.0 * f);\n    float a = hash21(i);\n    float b = hash21(i + vec2(1.0, 0.0));\n    float c = hash21(i + vec2(0.0, 1.0));\n    float d = hash21(i + vec2(1.0, 1.0));\n    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);\n}\n\nfloat fbm2(vec2 p) {\n    float total = 0.0;\n    float amp = 0.5;\n    for (int i = 0; i < 3; i++) {\n        total += amp * vnoise(p);\n        p = p * 2.03 + vec2(17.0, -9.0);\n        amp *= 0.5;\n    }\n    return total;\n}\n\nfloat segDist(vec2 p, vec2 a, vec2 b) {\n    vec2 v = b - a;\n    vec2 w = p - a;\n    float l = max(dot(v, v), 1.0e-6);\n    float t = clamp(dot(w, v) / l, 0.0, 1.0);\n    return length(w - v * t);\n}\n\nfloat ring(float r, float radius, float width) {\n    return smoothstep(width, width * 0.2, abs(r - radius));\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rd = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n    vec3 normal = normalize(uNormal);\n    float denom = dot(rd, normal);\n    if (abs(denom) < 1.0e-4) {\n        discard;\n    }\n    float t = dot(uOrigin - uCamPos, normal) / denom;\n    if (t <= 0.0) {\n        discard;\n    }\n    vec3 d = uCamPos + rd * t - uOrigin;\n    vec2 q = vec2(dot(d, uRight), dot(d, uUp)) / uRadius;\n    // shiver with the throttle: the harder the push, the more the circle shakes\n    float shT = uTime * 43.0;\n    vec2 wob = vec2(sin(shT) + 0.55 * sin(shT * 2.31 + 1.7),\n                    cos(shT * 1.27 + 0.9) + 0.55 * sin(shT * 3.07 + 2.3));\n    q += wob * uShake;\n    float r = length(q);\n    if (r > 1.35) {\n        discard;\n    }\n\n    float ang = atan(q.y, q.x) + uSpin;\n    float a01 = fract(ang / 6.2831853);\n    float head = uDraw * 1.18;\n    float sweep = smoothstep(head, head - 0.14, a01);\n    float appear = smoothstep(0.0, 0.08, uDraw);\n\n    float light = 0.0;\n    light += 1.00 * ring(r, 0.970, 0.010) * sweep;\n    light += 0.55 * ring(r, 0.905, 0.005) * sweep;\n    light += 0.40 * ring(r, 0.620, 0.004);\n    light += 0.42 * ring(r, 0.300, 0.004);\n\n    float band = step(0.90, r) * step(r, 0.97);\n    float tick = abs(fract(a01 * 48.0 + 0.5) - 0.5);\n    light += band * smoothstep(0.16, 0.03, tick) * 0.85 * sweep;\n\n    float glyph = 0.0;\n    for (int i = 0; i < 12; i++) {\n        float base = 6.2831853 * float(i) / 12.0;\n        for (int k = 0; k < 3; k++) {\n            float aa = base + (float(k) - 1.0) * 0.11;\n            vec2 a = 0.72 * vec2(cos(aa), sin(aa));\n            float h = (k == 1) ? 0.05 : 0.035;\n            vec2 b = a + h * vec2(cos(base + 1.5708), sin(base + 1.5708));\n            glyph += smoothstep(0.004, 0.0, segDist(q, a, b));\n        }\n    }\n    light += glyph * 0.60 * sweep;\n\n    for (int f = 0; f < 2; f++) {\n        float flip = (f == 0) ? 0.0 : 1.0471976;\n        vec2 p0 = 0.52 * vec2(cos(flip), sin(flip));\n        vec2 p1 = 0.52 * vec2(cos(flip + 2.0943951), sin(flip + 2.0943951));\n        vec2 p2 = 0.52 * vec2(cos(flip + 4.1887902), sin(flip + 4.1887902));\n        light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p0, p1)) * sweep;\n        light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p1, p2)) * sweep;\n        light += 0.50 * smoothstep(0.004, 0.0, segDist(q, p2, p0)) * sweep;\n    }\n\n    light += 1.20 * smoothstep(0.055, 0.020, r) * appear;\n    light += 0.50 * exp(-pow(r / 0.10, 2.0)) * appear;\n    light += 0.10 * exp(-pow((r - 0.97) / 0.06, 2.0)) * sweep;\n\n    float nz = fbm2(vec2(ang * 1.3 + uTime * 0.20, r * 3.0 - uTime * 0.35));\n    light += 0.12 * smoothstep(0.55, 0.78, nz)\n            * smoothstep(0.20, 0.60, r) * (1.0 - smoothstep(0.75, 0.95, r));\n\n    float alpha = light * uIntensity;\n    vec3 colour = mix(vec3(0.55, 0.85, 1.0), vec3(1.0),\n            clamp(light, 0.0, 1.0));\n    fragColor = vec4(colour * alpha, 1.0);\n}\n"
            );
            plumeProgram = link(
               "#version 150\n\nout vec2 vUv;\n\nvoid main() {\n    vec2 corner = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n    vUv = corner;\n    gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0);\n}\n",
               "#version 150\n\nin vec2 vUv;\nout vec4 fragColor;\n\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform float uTanHalfFov;\nuniform float uAspect;\nuniform mat4  uProj;      // the same projection the level used, to decode the depth copy\nuniform sampler2D uDepthTex;\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uScreenH;   // framebuffer height in pixels (for pixel-sized anti-aliasing)\nuniform int   uSteps;     // ray march steps (more = finer small details, slower)\nuniform float uPlumeShake; // whole-plume vibration amplitude, blocks\n// Body capsules (hip..chest, foot..knee) in the same frame as uOrigin, for the occlusion cut.\nuniform vec3  uBodyA;\nuniform vec3  uBodyB;\nuniform vec3  uLegA;\nuniform vec3  uLegB;\nuniform vec3  uOrigin;\nuniform vec3  uAxis;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform float uLength;\nuniform float uRadiusMax;\nuniform float uEmerge;\nuniform float uIntensity;\nuniform float uTime;\n\n// packed tuning (see the TUNE_ constants in Java; all from tools/fx-editor/saved-params.json)\nuniform vec4 uP0;  // mouth radius, tip radius, expansion power, streak axial offset (blocks)\nuniform vec4 uP1;  // tube opacity, tube fade, core brightness, core clear\nuniform vec4 uP2;  // hollow start, hollow span, edge brightness, edge decay\nuniform vec4 uP3;  // outer bright, outer width, outer falloff, inner bright\nuniform vec4 uP4;  // inner width, inner falloff, edge tail, tube glow\nuniform vec4 uP5;  // flow bright, flow speed, flow spread, flow decay\nuniform vec4 uP6;  // streak contrast, streak length, streak width, flow tail\nuniform vec4 uP7;  // edge noise, edge noise freq, global opacity, wake collar axial offset (blocks)\nuniform vec4 uP8;  // cell count, cell start, cell spacing, cell diameter\nuniform vec4 uP9;  // ring bright, ring width, ring decay, ring tail\nuniform vec4 uP10; // ring noise, ring noise freq, wake bright, wake decay\nuniform vec4 uP11; // wake length, wake width, wake diameter, wake tail\nuniform vec4 uP12; // wake noise, wake noise freq, nozzle disc, nozzle size\nuniform vec4 uP13; // magenta, magenta radius, flow streak diameter (x tube radius), ring axial offset (blocks)\nuniform vec4 uP14; // shell width, ring axial scale, ring radial scale, wake axial scale\nuniform vec4 uP15; // exposure, master on, body on, edges on\nuniform vec4 uP16; // flow on, ring on, wake on, nozzle on\nuniform vec4 uP17; // halo width, magenta ring width, ring core thickness, core radius (x tube radius)\nuniform vec4 uP18; // nozzle disc edge softness, ring shake amp, ring shake freq, ring flicker\nuniform vec4 uP19; // body boil speed, edge noise drift speed, rim noise amount, (unused)\nuniform vec4 uP20; // rim radius (x tube), rim thickness, rim noise density, rim flow speed (blocks/s)\nuniform vec4 uP21; // emerge-hole amount (0 = solid, 1 = old holes), middle fill (0 = solid, 1 = see-through)\nuniform vec4 uP22; // airflow: bright, diameter (x tube), thickness, length (blocks)\nuniform vec4 uP23; // airflow: noise, noise density, flow speed (blocks/s), axial decay\nuniform vec4 uP24; // airflow: tail fade, on, fore/aft offset (blocks), start fade-in\nuniform vec3 uCoreColor;\nuniform vec3 uEdgeColor;\nuniform vec3 uFlowColor;\nuniform vec3 uRingColor;\nuniform vec3 uRingCoreColor;\nuniform vec3 uWakeColor;\nuniform vec3 uAirColor;\nuniform vec3 uMagColor;\n\nfloat hash31(vec3 p) {\n    p = fract(p * 0.1031);\n    p += dot(p, p.yzx + 33.33);\n    return fract((p.x + p.y) * p.z);\n}\n\nfloat vnoise3(vec3 p) {\n    vec3 i = floor(p);\n    vec3 f = fract(p);\n    vec3 u = f * f * (3.0 - 2.0 * f);\n    float n000 = hash31(i);\n    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));\n    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));\n    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));\n    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));\n    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));\n    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));\n    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));\n    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),\n               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);\n}\n\nfloat fbm2(vec3 p) {\n    return vnoise3(p) * 0.65 + vnoise3(p * 2.07 + vec3(3.7, 1.1, 8.2)) * 0.35;\n}\n\n// Closest distance between two segments, so a flame sample can be tested against the pilot's\n// body without needing a scene depth buffer (which some shader packs do not leave readable).\nfloat segSegDistance(vec3 p1, vec3 q1, vec3 p2, vec3 q2) {\n    vec3 d1 = q1 - p1;\n    vec3 d2 = q2 - p2;\n    vec3 r = p1 - p2;\n    float a = dot(d1, d1);\n    float e = dot(d2, d2);\n    float f = dot(d2, r);\n    float s;\n    float t;\n    if (a <= 1.0e-6 && e <= 1.0e-6) {\n        return length(p1 - p2);\n    } else if (a <= 1.0e-6) {\n        s = 0.0;\n        t = clamp(f / e, 0.0, 1.0);\n    } else {\n        float c = dot(d1, r);\n        if (e <= 1.0e-6) {\n            t = 0.0;\n            s = clamp(-c / a, 0.0, 1.0);\n        } else {\n            float b = dot(d1, d2);\n            float denom = a * e - b * b;\n            s = denom != 0.0 ? clamp((b * f - c * e) / denom, 0.0, 1.0) : 0.0;\n            t = (b * s + f) / e;\n            if (t < 0.0) {\n                t = 0.0;\n                s = clamp(-c / a, 0.0, 1.0);\n            } else if (t > 1.0) {\n                t = 1.0;\n                s = clamp((b - c) / a, 0.0, 1.0);\n            }\n        }\n    }\n    return length((p1 + d1 * s) - (p2 + d2 * t));\n}\n\n// Squared anisotropic distance (in half-width units) between the view ray and a thin\n// circle of radius R around the plume axis at axial position si. Sampling such a thin\n// ring inside the ray march gives salt-and-pepper dots (a 40 step march mostly misses\n// it), so rings / wake collars are shaded from this exact distance instead.\nfloat ringCoverage(float si, float R, float halfR, float halfA,\n                   vec3 camPos, vec3 rd, vec3 origin, vec3 axis,\n                   float md, float nd, float t0, float t1, out float grazing, out float hitAng) {\n    float best = 1.0e9;\n    vec3 bestPerp = vec3(1.0, 0.0, 0.0);\n    // candidate 1: where the ray crosses the ring's plane\n    if (abs(nd) > 1.0e-4) {\n        vec3 q = camPos + rd * clamp((si - md) / nd, t0, t1) - origin;\n        float sq = dot(q, axis);\n        vec3 perp = q - axis * sq;\n        float dR = (length(perp) - R) / halfR;\n        float dA = (sq - si) / halfA;\n        best = dR * dR + dA * dA;\n        bestPerp = perp;\n    }\n    // candidate 2: closest approach of the ray to the axis (rings seen edge-on)\n    {\n        vec3 q0 = camPos - origin;\n        vec3 q0p = q0 - axis * dot(q0, axis);\n        vec3 rdp = rd - axis * dot(rd, axis);\n        vec3 q = camPos + rd * clamp(-dot(q0p, rdp) / max(dot(rdp, rdp), 1.0e-6), t0, t1) - origin;\n        float sq = dot(q, axis);\n        vec3 perp = q - axis * sq;\n        float dR = (length(perp) - R) / halfR;\n        float dA = (sq - si) / halfA;\n        float d2 = dR * dR + dA * dA;\n        if (d2 < best) {\n            best = d2;\n            bestPerp = perp;\n        }\n    }\n    // How fast the distance changes across the screen: where the view ray runs along the\n    // ring tangent (grazing), a plain distance-to-curve field stretches the ring into a\n    // wide bright band, so thickness knobs only moved those bands. Reporting the tangent\n    // component perpendicular to the ray lets the caller normalise that away.\n    vec3 perpN = length(bestPerp) > 1.0e-5 ? normalize(bestPerp) : vec3(1.0, 0.0, 0.0);\n    vec3 tangent = normalize(cross(axis, perpN));\n    float tr = dot(tangent, rd);\n    grazing = sqrt(max(0.0, 1.0 - tr * tr));\n    hitAng = atan(dot(perpN, uUp), dot(perpN, uRight));\n    return best;\n}\n\nvoid main() {\n    vec2 ndc = vUv * 2.0 - 1.0;\n    vec3 rd = normalize(uCamForward\n            + uCamRight * (ndc.x * uTanHalfFov * uAspect)\n            + uCamUp * (ndc.y * uTanHalfFov));\n\n    vec3 origin = uOrigin;\n    // whole plume shivers with the throttle (rings / shell / streaks all move together)\n    origin += vec3(sin(uTime * 131.0) + 0.5 * sin(uTime * 257.0 + 1.3),\n                   cos(uTime * 149.0 + 0.7) + 0.5 * sin(uTime * 271.0 + 2.1),\n                   sin(uTime * 167.0 + 1.9) + 0.5 * cos(uTime * 233.0 + 0.4))\n            * uPlumeShake;\n    vec3 axis = normalize(uAxis);\n    vec3 m = uCamPos - origin;\n    float nd = dot(rd, axis);\n    float md = dot(m, axis);\n    float a = max(1.0 - nd * nd, 1.0e-5);\n    float b = 2.0 * (dot(m, rd) - md * nd);\n    float c = dot(m, m) - md * md - uRadiusMax * uRadiusMax;\n    float disc = b * b - 4.0 * a * c;\n    if (disc < 0.0) {\n        discard;\n    }\n    float sq = sqrt(disc);\n    float t0 = (-b - sq) / (2.0 * a);\n    float t1 = (-b + sq) / (2.0 * a);\n    if (abs(nd) > 1.0e-4) {\n        float ta = -md / nd;\n        float tb = (uLength - md) / nd;\n        t0 = max(t0, min(ta, tb));\n        t1 = min(t1, max(ta, tb));\n    }\n    t0 = max(t0, 0.02);\n    if (t1 <= t0) {\n        discard;\n    }\n\n    // Distance to whatever the level already drew at this pixel: one texture fetch per pixel\n    // gives exact occlusion by the pilot's model and the terrain (the old body capsules never\n    // followed the animated pose, so the flame painted straight over the model). Samples past\n    // this distance are behind that surface and are skipped.\n    float tLimit = 1.0e9;\n    if (uUseDepth == 1) {\n        float scene = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n        float zNdc = scene * 2.0 - 1.0;\n        float denom = zNdc + uProj[2][2];\n        if (abs(denom) > 1.0e-5) {\n            float d = uProj[3][2] / denom;    // camera-space distance along the view axis\n            float cosA = max(dot(rd, normalize(uCamForward)), 0.05);\n            tLimit = d / cosA;\n            if (t0 > tLimit) {\n                discard;\n            }\n        }\n    }\n\n    float mouth = max(0.02, uP0.x);\n    float tipR = max(0.01, uP0.y);\n    float expo = max(0.05, uP0.z);\n    float tubeOpacity = uP1.x;\n    float tubeFade = max(0.01, uP1.y);\n    float coreBright = uP1.z;\n    float coreClear = clamp(uP1.w, 0.0, 1.0);\n    float hollowStart = uP2.x;\n    float hollowSpan = max(0.03, uP2.y);\n    float edgeBright = uP2.z;\n    float edgeDecay = max(0.01, uP2.w);\n    float outBright = uP3.x;\n    float outWidth = max(0.02, uP3.y);\n    float outFalloff = max(0.05, uP3.z);\n    float inBright = uP3.w;\n    float inWidth = max(0.02, uP4.x);\n    float inFalloff = max(0.05, uP4.y);\n    float edgeTail = clamp(uP4.z, 0.0, 1.0);\n    float tubeGlow = uP4.w;\n    float flowBright = uP5.x;\n    float flowSpeed = uP5.y;\n    float flowSpread = clamp(uP5.z, 0.0, 1.0);\n    float flowDecay = max(0.0, uP5.w);\n    float streakContrast = uP6.x;\n    float streakLen = max(0.05, uP6.y);\n    float streakWidth = max(0.05, uP6.z);\n    float flowTail = clamp(uP6.w, 0.0, 1.0);\n    float edgeNoise = max(0.0, uP7.x);\n    float edgeNoiseFreq = max(0.0, uP7.y);\n    float globalOpacity = max(0.0, uP7.z);\n    float cellCount = uP8.x;\n    float cellStart = uP8.y;\n    float cellSpacing = max(0.01, uP8.z);\n    float cellDia = uP8.w;\n    float ringBright = uP9.x;\n    float ringWidth = max(0.004, uP9.y);\n    float ringDecay = uP9.z;\n    float ringTail = clamp(uP9.w, 0.0, 1.0);\n    float ringNoise = uP10.x;\n    float ringNoiseFreq = uP10.y;\n    float wakeBright = uP10.z;\n    float wakeDecay = uP10.w;\n    float wakeLen = uP11.x;\n    float wakeWidth = max(0.02, uP11.y);\n    float wakeDia = uP11.z;\n    float wakeTail = clamp(uP11.w, 0.0, 1.0);\n    float wakeNoise = uP12.x;\n    float wakeNoiseFreq = uP12.y;\n    float nozzleDisc = uP12.z;\n    float nozzleSize = uP12.w;\n    float shellW = max(0.02, uP14.x);\n    float ringAxScale = max(0.2, uP14.y);\n    float ringRadScale = max(0.02, uP14.z);\n    float wakeAxScale = max(0.1, uP14.w);\n    float exposure = max(0.01, uP15.x);\n    float masterOn = uP15.y;\n    float bodyOn = uP15.z;\n    float edgeOn = uP15.w;\n    float flowOn = uP16.x;\n    float ringOn = uP16.y;\n    float wakeOn = uP16.z;\n    float nozzleOn = uP16.w;\n    float magentaAmt = uP13.x;\n    float magentaRadius = uP13.y;\n    float flowDia = max(0.05, uP13.z);\n                    float haloWidth = max(0.02, uP17.x);\n    float magentaWidth = max(0.01, uP17.y);\n    float ringCoreW = clamp(uP17.z, 0.1, 2.0);\n    float coreRadius = max(0.05, uP17.w);\n    float discSoft = max(0.2, uP18.x);\n    float ringShake = max(0.0, uP18.y);      // fast wobble amplitude, blocks\n    float ringShakeFreq = max(0.0, uP18.z);  // wobble speed, Hz-ish\n    float ringFlicker = clamp(uP18.w, 0.0, 1.0);\n    float emergeSpeed = max(0.0, uP19.x);   // how fast the body boils/shimmers\n    float edgeSpeed = max(0.0, uP19.y);     // edge noise drift speed\n    float rimRadius = clamp(uP20.x, 0.05, 3.0);\n    float rimThick = max(0.01, uP20.y);\n    float rimNoiseFreq = max(0.0, uP20.z);\n    float rimSpeed = uP20.w;\n    float rimNoise = clamp(uP19.z, 0.0, 4.0);\n    float emergeCarve = clamp(uP21.x, 0.0, 1.0);\n    float midClear = clamp(uP21.y, 0.0, 1.0);\n    float airBright = max(0.0, uP22.x);\n    float airDia = max(0.005, uP22.y);\n    float airThick = max(0.002, uP22.z);\n    float airLen = max(0.015, uP22.w);\n    float airNoise = max(0.0, uP23.x);\n    float airNoiseFreq = max(0.0, uP23.y);\n    float airSpeed = uP23.z;\n    float airDecay = max(0.0, uP23.w);\n    float airTail = clamp(uP24.x, 0.0, 1.0);\n    float airOn = uP24.y;\n    float airOffset = uP24.z;\n    float airFadeIn = clamp(uP24.w, 0.0, 1.0);\n    float flowOffset = uP0.w;\n    float wakeOffset = uP7.w;\n    float ringOffset = uP13.w;\n\n    // How far out from the tube axis any radial feature can reach, in tube radii.\n    // Rings / wake collars / streak lanes are allowed to sit well outside the tube wall,\n    // so this must follow their own diameters instead of the old \"1 + outWidth\" cap\n    // (that cap is why the diameter sliders used to stop doing anything past ~1.25).\n    float rnLimit = 1.0 + max(outWidth, 0.05);\n    rnLimit = max(rnLimit, cellDia + 3.0 * ringRadScale);\n    rnLimit = max(rnLimit, wakeDia * (1.0 + 3.0 * wakeWidth));\n    rnLimit = max(rnLimit, flowDia);\n    rnLimit = max(rnLimit, 1.0 + 2.2 * haloWidth);\n    // the nozzle disc / magenta holder are sized in absolute units, convert to tube radii\n    rnLimit = max(rnLimit, max(0.30 * nozzleSize,\n            (magentaRadius + 2.5 * magentaWidth) * nozzleSize / 6.0));\n\n    int STEPS = clamp(uSteps, 8, 160);\n    float dt = (t1 - t0) / float(STEPS);\n    float jitter = fract(sin(dot(vUv, vec2(12.9898, 78.233)) + uTime) * 43758.5453);\n    vec3 acc = vec3(0.0);\n    float seconds = uTime;\n\n    // The pilot's body, as two capsules passed in from the CPU and anchored on the effect frame\n    // origin: torso from the hips to the shoulders, legs from the feet to the knees. A flame\n    // sample whose view ray runs through either one is behind the body and must not be added.\n    vec3 torsoTop = uBodyB;\n    vec3 torsoBottom = uBodyA;\n    vec3 legsTop = uLegB;\n    vec3 legsBottom = uLegA;\n\n    for (int i = 0; i < STEPS; i++) {\n        float tRay = t0 + (float(i) + jitter) * dt;\n        vec3 p = uCamPos + rd * tRay;\n        if (tRay > tLimit) {\n            break;      // everything past the scene surface is hidden\n        }\n        vec3 rel = p - origin;\n        float s = dot(rel, axis);\n        if (s < 0.0 || s > uLength) {\n            continue;\n        }\n        float tt = s / uLength;\n        vec3 perp = rel - axis * s;\n        float radial = length(perp);\n        float ang = atan(dot(perp, uUp), dot(perp, uRight));\n\n        float baseR = mix(mouth, tipR, pow(tt, expo));\n        float rt = max(0.02, baseR);\n        float rn = radial / rt;\n        if (rn > rnLimit) {\n            continue;\n        }\n\n        float tailE = edgeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - edgeTail, 1.0, tt);\n        float tailF = flowTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - flowTail, 1.0, tt);\n        float tailR = ringTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - ringTail, 1.0, tt);\n        float tailW = wakeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - wakeTail, 1.0, tt);\n        float fade = max(0.0, 1.0 - tt);\n\n        // ---- edge layer: a hollow shell wrapped around the tube ----\n        // One thin radial gaussian at rimRadius.  Because it is a shell, the ray only\n        // travels along the wall where it grazes the silhouette, so the rim is always the\n        // brightest part and the middle stays see-through, from every viewing angle.\n        // The width is widened to at least one ray step (in rim-radii) so a thin shell\n        // can never break up into raymarch speckle.\n        vec3 perpDir = perp / max(radial, 1.0e-4);\n        float rimSlope = abs(dot(rd - axis * nd, perpDir));\n        float rimSig = max(0.02, rimThick) + dt * rimSlope / max(baseR, 0.02);\n        float rimD = (rn - rimRadius) / rimSig;\n        float shell = exp(-rimD * rimD);\n        // 中间透: 1 = pure hollow shell, 0 = the inside is filled up as well\n        shell += (1.0 - midClear) * (1.0 - smoothstep(0.0, max(rimRadius, 0.05), rn)) * 0.85;\n        // noise streaming towards the tail:  rimSpeed is in blocks per second\n        float rimN = fbm2(vec3((tt - seconds * rimSpeed / uLength) * rimNoiseFreq, ang * 1.1, 5.3));\n        shell *= max(0.0, 1.0 + rimNoise * (rimN * 2.0 - 1.0));\n        float rimFade = pow(fade, edgeDecay) * tailE;\n        vec3 emission = uEdgeColor * shell * rimFade * edgeBright * 0.5 * edgeOn;\n\n        // see-through bore: solid right behind the circle, empty further out\n        float solid = 1.0 - coreClear * smoothstep(hollowStart, hollowStart + hollowSpan, tt);\n        float body = tubeOpacity * pow(fade, tubeFade) * solid * coreBright * 0.05\n                * (1.0 - smoothstep(coreRadius * 0.8, coreRadius, rn));\n        emission += uCoreColor * body * bodyOn * (0.55 + 0.45 * smoothstep(0.2, 1.0, rn));\n\n        // streaking air along the bore (flowDia = streak region diameter, in tube radii;\n        // flowSpread now = how soft the lane edge is, 0.55 = the old hard-coded value)\n        float sp = flowDia;\n        float lane = 1.0 - smoothstep(sp * clamp(flowSpread, 0.05, 0.95), sp, rn);\n        // streak texture: flowSpeed is in blocks/second (independent of the stripe length),\n        // and streakWidth scales the cross-section feature size (bigger = fatter wisps)\n        float stW = clamp(streakWidth, 0.1, 8.0);\n        float flowN = fbm2(vec3((tt + flowOffset / uLength) * streakLen * 9.0\n                        - seconds * flowSpeed * (streakLen * 9.0 / uLength),\n                rn * (2.2 / stW), ang * (1.6 / stW) + seconds * 0.25));\n        float streak = smoothstep(0.78 - streakContrast * 0.20, 1.0, flowN * 0.6 + 0.4 * (1.0 - rn / max(sp, 0.1)));\n        emission += uFlowColor * streak * lane * flowBright * pow(fade, flowDecay) * tailF * 0.55 * flowOn;\n\n        // ---- Mach-ring airflow: a soft turbulent puff trailing behind every shock\n        // diamond (it used to be drawn as hard glowing circles, which read as rings) ----\n        if (airOn > 0.5 && cellCount > 0.5 && airBright > 0.001) {\n            float cellPosA = (tt - cellStart) / cellSpacing;\n            int nearestA = int(floor(cellPosA + 0.5));\n            for (int kA = -1; kA <= 1; kA++) {\n                int ciA = nearestA + kA;\n                if (ciA < 0 || float(ciA) > cellCount - 0.5) {\n                    continue;\n                }\n                float tiA = cellStart + float(ciA) * cellSpacing;\n                if (tiA <= 0.0 || tiA >= 0.98) {\n                    continue;\n                }\n                float dsA = s - (tiA * uLength + airOffset);\n                if (dsA < 0.0 || dsA > airLen) {\n                    continue;\n                }\n                float rAir = max(0.004, airDia * mix(mouth, tipR, pow(tiA, expo)));\n                // only a light anti-speckle widening so tiny settings really get tiny\n                float sigA = max(0.002, min(airThick, 0.85) * rAir) + dt * 0.30;\n                float dA = (radial - rAir) / sigA;\n                // hollow centre so it reads as a ring of air, not a filled blob\n                float holeMask = smoothstep(0.0, 0.55 * rAir, radial);\n                float axT = dsA / max(0.012, airLen);\n                // soft ramp at the ring end so the airflow does not start with a hard edge\n                float fadeIn = airFadeIn <= 0.001 ? 1.0 : smoothstep(0.0, airFadeIn, axT);\n                float prof = exp(-dA * dA) * holeMask * fadeIn\n                        * exp(-pow(dsA / max(0.012, airLen * 0.45), 2.0));\n                if (prof > 0.002) {\n                    float aN = fbm2(vec3((s - seconds * airSpeed) * airNoiseFreq,\n                            ang * 1.2, float(ciA) * 3.1 + 7.0));\n                    float dens = max(0.0, 1.0 + airNoise * (aN * 2.0 - 1.0));\n                    float tailA = airTail <= 0.001 ? 1.0\n                            : 1.0 - smoothstep(1.0 - airTail, 1.0, tiA);\n                    float decayA = pow(max(0.0, 1.0 - tiA), airDecay);\n                    emission += uAirColor * (prof * dens * tailA * decayA) * airBright * 0.25;\n                }\n            }\n        }\n\n        // nozzle: white hot disc with the magenta flame holder\n        float discOn = 1.0 - smoothstep(0.008, 0.048, tt);\n        float rootR = max(0.02, mouth * (nozzleSize / 6.0));\n        float rootN = radial / rootR;\n        emission += vec3(1.0) * nozzleDisc * discOn * exp(-rootN * rootN * discSoft) * 0.85 * nozzleOn;\n        emission += uMagColor * magentaAmt * discOn\n                * exp(-pow((rootN - magentaRadius) / magentaWidth, 2.0)) * 0.9 * nozzleOn;\n\n        float emergeN = smoothstep(0.78 - 0.60 * uEmerge, 1.16 - 0.60 * uEmerge,\n                fbm2(vec3(s * 1.7 - seconds * emergeSpeed, rn * 1.6, ang)));\n        // 噪声穿孔：0 = 完全不穿孔（不会出现突然发黑的地块），1 = 老行为\n        float emerge = mix(1.0, emergeN, emergeCarve);\n        acc += emission * (globalOpacity * uIntensity * emerge * dt);\n    }\n\n\n    // ---- Mach rings + wake collars, shaded analytically ----\n    // (see ringCoverage: exact ray-to-circle distance, so they stay solid at any angle\n    //  and get one-pixel anti-aliasing instead of raymarch speckle)\n    float pxBase = 2.0 * uTanHalfFov / max(uScreenH, 1.0);\n    vec3 ringCol = vec3(0.0);\n    vec3 wakeCol = vec3(0.0);\n    if (cellCount > 0.5 && cellDia > 0.01) {\n        float sA = md + nd * t0;\n        float sB = md + nd * t1;\n        int iLo = int(floor((min(sA, sB) / uLength - cellStart) / cellSpacing)) - 1;\n        int iHi = int(ceil((max(sA, sB) / uLength - cellStart) / cellSpacing)) + 1;\n        iLo = max(iLo, 0);\n        iHi = min(iHi, int(cellCount - 0.5));\n        iLo = max(iLo, iHi - 63);\n        for (int ci = iLo; ci <= iHi; ci++) {\n            float ti = cellStart + float(ci) * cellSpacing;\n            if (ti <= 0.0 || ti >= 0.98) {\n                continue;\n            }\n            float rti = max(0.02, mix(mouth, tipR, pow(ti, expo)));\n            float px = pxBase * max(t0, 0.1);\n            // rapid shock-diamond judder: each ring wobbles along the axis, in radius\n            // and in brightness, at ringShakeFreq\n            float shDx = 0.0;\n            float shDr = 0.0;\n            float shBr = 1.0;\n            if (ringShake > 0.0001 || ringFlicker > 0.0001) {\n                float ph = float(ci) * 2.31;\n                float tp = seconds * ringShakeFreq;\n                shDx = (vnoise3(vec3(ph, tp, 1.7)) - 0.5) * 2.0 * ringShake;\n                shDr = (vnoise3(vec3(ph + 5.1, tp, 9.3)) - 0.5) * 2.0 * ringShake;\n                shBr = 1.0 + (vnoise3(vec3(ph + 9.7, tp, 3.1)) - 0.5) * 2.0 * ringFlicker;\n            }\n            if (ringOn > 0.5) {\n                float si = ti * uLength + ringOffset + shDx;\n                if (si < 0.0 || si > uLength) {\n                    si = -1000.0;   // pushed out of the plume: coverage ~ 0\n                }\n                float tailRi = ringTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - ringTail, 1.0, ti);\n                float rc = pow(max(0.0, 1.0 - ti), ringDecay) * tailRi;\n                if (rc > 0.0019) {\n                    float halfR = max(0.004, ringRadScale * rti) + px;\n                    float halfA = max(0.004, ringWidth * ringAxScale) + px;\n                    float grz = 1.0;\n                    float ang0 = 0.0;\n                    float d2 = ringCoverage(si, max(0.02, cellDia * rti + shDr), halfR, halfA,\n                            uCamPos, rd, origin, axis, md, nd, t0, t1, grz, ang0);\n                    d2 /= max(grz * grz, 0.0225);   // keep the band width on screen even\n                    if (d2 < 9.0) {\n                        float jag = 1.0 + ringNoise * (fbm2(vec3(ti * ringNoiseFreq * 3.0 - seconds * 1.1,\n                                float(ci) * 3.7, 7.0)) - 0.5) * 2.0;\n                        ringCol += (uRingColor * exp(-d2)\n                                + uRingCoreColor * exp(-d2 / (ringCoreW * ringCoreW)) * 0.5)\n                                * ringBright * rc * jag * shBr;\n                    }\n                }\n            }\n            if (wakeOn > 0.5) {\n                float tailWi = wakeTail <= 0.001 ? 1.0 : 1.0 - smoothstep(1.0 - wakeTail, 1.0, ti);\n                float wc = pow(max(0.0, 1.0 - ti), wakeDecay) * tailWi;\n                if (wc > 0.003) {\n                    float wr = rti * wakeDia;\n                    float halfR = max(0.02, wakeWidth * wr) + px;\n                    float halfA = max(0.02, wakeLen * uLength * 0.16 * wakeAxScale) + px;\n                    float jagW = 1.0 + wakeNoise * (fbm2(vec3(ti * wakeNoiseFreq * 3.0 - seconds * 1.3,\n                            float(ci) * 1.9, 2.2)) - 0.5) * 2.0;\n                    for (int j = 1; j <= 3; j++) {\n                        float f = float(j) / 3.0;\n                        float si = ti * uLength + wakeOffset + shDx + wakeLen * uLength * 0.40 * f;\n                        if (si < 0.0 || si > uLength) {\n                            si = -1000.0;\n                        }\n                        float grzW = 1.0;\n                        float angW = 0.0;\n                        float d2 = ringCoverage(si, wr, halfR, halfA,\n                                uCamPos, rd, origin, axis, md, nd, t0, t1, grzW, angW);\n                        d2 /= max(grzW * grzW, 0.04);\n                        wakeCol += uWakeColor * exp(-d2) * (d2 < 16.0 ? 1.0 : 0.0)\n                                * wakeBright * wc * jagW * (1.0 - f * 0.55) * shBr;\n                    }\n                }\n            }\n        }\n    }\n    acc += (ringCol * 0.20 + wakeCol * 0.10) * globalOpacity * uIntensity;\n\n    fragColor = vec4(acc * exposure * masterOn, 1.0);\n}\n"
            );
            vao = GL30.glGenVertexArrays();
            circleCamPos = location(circleProgram, "uCamPos");
            circleCamRight = location(circleProgram, "uCamRight");
            circleCamUp = location(circleProgram, "uCamUp");
            circleCamFwd = location(circleProgram, "uCamForward");
            circleTan = location(circleProgram, "uTanHalfFov");
            circleAspect = location(circleProgram, "uAspect");
            circleOrigin = location(circleProgram, "uOrigin");
            circleNormal = location(circleProgram, "uNormal");
            circleRight = location(circleProgram, "uRight");
            circleUp = location(circleProgram, "uUp");
            circleRadius = location(circleProgram, "uRadius");
            circleDraw = location(circleProgram, "uDraw");
            circleSpin = location(circleProgram, "uSpin");
            circleShake = location(circleProgram, "uShake");
            circleIntensity = location(circleProgram, "uIntensity");
            circleTime = location(circleProgram, "uTime");
            plumeCamPos = location(plumeProgram, "uCamPos");
            plumeCamRight = location(plumeProgram, "uCamRight");
            plumeCamUp = location(plumeProgram, "uCamUp");
            plumeCamFwd = location(plumeProgram, "uCamForward");
            plumeTan = location(plumeProgram, "uTanHalfFov");
            plumeAspect = location(plumeProgram, "uAspect");
            plumeScreenH = location(plumeProgram, "uScreenH");
            plumeSteps = location(plumeProgram, "uSteps");
            plumeShakeLoc = location(plumeProgram, "uPlumeShake");
            plumeProjL = location(plumeProgram, "uProj");
            plumeDepthTexL = location(plumeProgram, "uDepthTex");
            plumeUseDepthL = location(plumeProgram, "uUseDepth");
            plumeScreenL = location(plumeProgram, "uScreen");
            plumeBodyA = location(plumeProgram, "uBodyA");
            plumeBodyB = location(plumeProgram, "uBodyB");
            plumeLegA = location(plumeProgram, "uLegA");
            plumeLegB = location(plumeProgram, "uLegB");
            plumeOrigin = location(plumeProgram, "uOrigin");
            plumeAxis = location(plumeProgram, "uAxis");
            plumeRight = location(plumeProgram, "uRight");
            plumeUp = location(plumeProgram, "uUp");
            plumeLength = location(plumeProgram, "uLength");
            plumeRadiusMouth = location(plumeProgram, "uRadiusMouth");
            plumeRadiusTip = location(plumeProgram, "uRadiusTip");
            plumeRadiusMax = location(plumeProgram, "uRadiusMax");
            plumeEmerge = location(plumeProgram, "uEmerge");
            plumeIntensity = location(plumeProgram, "uIntensity");
            plumeTime = location(plumeProgram, "uTime");

            for (int i = 0; i < plumePacked.length; i++) {
               plumePacked[i] = location(plumeProgram, "uP" + i);
            }

            plumeColorLoc[0] = location(plumeProgram, "uCoreColor");
            plumeColorLoc[1] = location(plumeProgram, "uEdgeColor");
            plumeColorLoc[2] = location(plumeProgram, "uFlowColor");
            plumeColorLoc[3] = location(plumeProgram, "uRingColor");
            plumeColorLoc[4] = location(plumeProgram, "uRingCoreColor");
            plumeColorLoc[5] = location(plumeProgram, "uWakeColor");
            plumeColorLoc[6] = location(plumeProgram, "uMagColor");
            plumeColorLoc[7] = location(plumeProgram, "uAirColor");

            try {
               thrusterProgram = link(
                  "#version 150\n\nin vec3 aPos;\nin vec3 aNormal;\nin vec3 aSmooth;\nin vec2 aUv;\nin float aKind;\n\nuniform float uScale;\nuniform mat4  uProj;\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform vec3  uOrigin;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform vec3  uAxis;\n\nout vec3 vNormal;\nout vec3 vSmooth;\nout vec3 vModel;\nout vec2 vUv;\nout float vKind;\nout vec3 vLocal;\nout vec3 vWorld;\n\nvoid main() {\n    vec3 scaled = aPos * uScale;\n    vec3 world = uOrigin + uRight * scaled.x + uUp * scaled.y + uAxis * scaled.z;\n    vec3 rel = world - uCamPos;\n    float depth = dot(rel, uCamForward);\n    vNormal = normalize(uRight * aNormal.x + uUp * aNormal.y + uAxis * aNormal.z);\n    vSmooth = normalize(uRight * aSmooth.x + uUp * aSmooth.y + uAxis * aSmooth.z);\n    vModel = aPos;\n    vKind = aKind;\n    vUv = aUv;\n    vLocal = scaled;\n    vWorld = world;\n    if (depth <= 0.02) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    // Camera space, then the real projection matrix. Writing true depth is what hides the\n    // inner faces of the shell: with a constant z every face qualifies as \"in front\" and the\n    // far wall of every box painted straight through the near one.\n    vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);\n    gl_Position = uProj * vec4(cam, 1.0);\n}\n",
                  "#version 150\n\nin vec3 vNormal;\nin vec3 vSmooth;\nin vec3 vModel;\nin vec2 vUv;\nin float vKind;\nin vec3 vLocal;\nin vec3 vWorld;\n\nuniform sampler2D uTex;       // Blockbench material atlas\nuniform int   uUseTex;        // 0 only for the built-in fallback boxes\nuniform vec3  uLightDir;      // sun direction in the effect frame\nuniform vec3  uSkyDir;        // world up in the effect frame\nuniform float uMach;          // current Mach number, drives the Mach-3 nose heat\nuniform sampler2D uDepthTex;  // copy of the scene depth (see ContrailRenderer)\nuniform int   uUseDepth;\nuniform vec2  uScreen;\nuniform float uReveal;\nuniform float uTime;\nuniform float uLight;\nuniform vec3  uTint;          // scene hue around the pilot (see SceneTint), 1,1,1 = neutral\nuniform int   uWire;\nuniform vec3  uCamPos;\nuniform vec3  uOrigin;\nuniform vec3  uAxis;\nuniform mat4  uProj;          // same projection the level used, to decode the depth copy\n// Body capsules (hip..chest, foot..knee), same frame as uOrigin.\nuniform vec3  uBodyA;\nuniform vec3  uBodyB;\nuniform vec3  uLegA;\nuniform vec3  uLegB;\n\nout vec4 fragColor;\n\nfloat hash31(vec3 p) {\n    p = fract(p * 0.1031);\n    p += dot(p, p.yzx + 33.33);\n    return fract((p.x + p.y) * p.z);\n}\n\n// Closest distance between two segments: used to cut the shell where the pilot's body is in front\n// of it, without asking the depth buffer (which is not reliable under a shader pack here).\nfloat segSegDistance(vec3 p1, vec3 q1, vec3 p2, vec3 q2) {\n    vec3 d1 = q1 - p1;\n    vec3 d2 = q2 - p2;\n    vec3 r = p1 - p2;\n    float a = dot(d1, d1);\n    float e = dot(d2, d2);\n    float f = dot(d2, r);\n    float s;\n    float t;\n    if (a <= 1.0e-6 && e <= 1.0e-6) {\n        return length(p1 - p2);\n    } else if (a <= 1.0e-6) {\n        s = 0.0;\n        t = clamp(f / e, 0.0, 1.0);\n    } else {\n        float c = dot(d1, r);\n        if (e <= 1.0e-6) {\n            t = 0.0;\n            s = clamp(-c / a, 0.0, 1.0);\n        } else {\n            float b = dot(d1, d2);\n            float denom = a * e - b * b;\n            s = denom != 0.0 ? clamp((b * f - c * e) / denom, 0.0, 1.0) : 0.0;\n            t = (b * s + f) / e;\n            if (t < 0.0) {\n                t = 0.0;\n                s = clamp(-c / a, 0.0, 1.0);\n            } else if (t > 1.0) {\n                t = 1.0;\n                s = clamp((b - c) / a, 0.0, 1.0);\n            }\n        }\n    }\n    return length((p1 + d1 * s) - (p2 + d2 * t));\n}\n\nfloat vnoise3(vec3 p) {\n    vec3 i = floor(p);\n    vec3 f = fract(p);\n    vec3 u = f * f * (3.0 - 2.0 * f);\n    float n000 = hash31(i);\n    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));\n    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));\n    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));\n    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));\n    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));\n    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));\n    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));\n    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),\n               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);\n}\n\nvoid main() {\n    // Back face: the per-face normal is authored outward, so this test is independent of the\n    // frame handedness (which flips between the model-space and world-space flight branches and\n    // made a fixed GL culling side show the inside of the shell).\n    if (uWire == 0 && dot(normalize(vNormal), normalize(uCamPos - vWorld)) < 0.0) {\n        discard;\n    }\n    // Occlusion against the real scene depth: whatever the level already rendered at this\n    // pixel (the pilot's model, terrain, walls) hides the shell exactly, instead of the body\n    // capsules that never lined up with the animated pose. The depth copy is requested once\n    // per frame in the draw pass; when it is not readable (a shader pack replaced the depth\n    // attachment) the capsules stay as the fallback.\n    if (uUseDepth == 1) {\n        float pilot = texture(uDepthTex, gl_FragCoord.xy / uScreen).r;\n        float zPilot = pilot * 2.0 - 1.0;\n        float zFrag = gl_FragCoord.z * 2.0 - 1.0;\n        float dPilot = uProj[3][2] / (zPilot + uProj[2][2]);\n        float dFrag = uProj[3][2] / (zFrag + uProj[2][2]);\n        // Camera distance, not window space: a fixed window bias is about 0.6 blocks at the\n        // 40 block flyby camera (it swallowed the whole shell) and too tight up close.\n        if (dFrag > dPilot + 0.02) {\n            discard;\n        }\n    }\n    // Colour comes from the Blockbench atlas: the panel lines, engine bands, intake fan and\n    // nozzle rings are painted into it. Keeping only four name-based flat colours (what the\n    // first version did) is exactly why the model looked detailed in Blockbench and lost all of\n    // it in game.\n    vec4 texel = uUseTex == 1 ? texture(uTex, vUv) : vec4(0.0);\n    vec3 base = uUseTex == 1 ? texel.rgb : vec3(0.87, 0.90, 0.93);\n    float emissive = vKind > 2.5 ? 1.0 : 0.0;\n    if (uUseTex == 0) {\n        if (vKind > 2.5) {\n            base = vec3(0.31, 0.85, 1.0);\n        } else if (vKind > 1.5) {\n            base = vec3(0.37, 0.45, 0.59);\n        } else if (vKind > 0.5) {\n            base = vec3(0.97, 0.98, 1.00);\n        }\n    }\n\n    if (uWire == 1) {\n        float front = clamp(-vLocal.z * 0.32 + 0.55, 0.0, 1.0);\n        float lit = smoothstep(front - 0.28, front + 0.06, uReveal * 1.3);\n        float pulse = 0.75 + 0.25 * sin(uTime * 9.0 + vLocal.z * 4.0);\n        vec3 wire = mix(vec3(0.35, 0.75, 1.0), vec3(0.85, 1.0, 1.0), emissive);\n        float fade = 1.0 - smoothstep(0.55, 1.0, uReveal);\n        fragColor = vec4(wire * lit * pulse * fade * (1.2 + 1.6 * uReveal), 1.0);\n        return;\n    }\n\n    float n = vnoise3(vLocal * 11.0 + 7.3);\n    float th = mix(1.15, -0.15, uReveal);\n    float a = smoothstep(th, th + 0.22, n);\n    if (a <= 0.01) {\n        discard;\n    }\n    vec3 nn = normalize(vNormal);\n    // The direction uniforms stay untouched when a lookup fails, so normalise defensively: a\n    // zero vector would give NaN and paint the whole pack black.\n    vec3 lightVector = uLightDir;\n    vec3 skyVector = uSkyDir;\n    float lightLength = length(lightVector);\n    float skyLength = length(skyVector);\n    float lam = lightLength > 1.0e-4 ? max(dot(nn, lightVector / lightLength), 0.0) : 0.35;\n    float dome = skyLength > 1.0e-4 ? max(dot(nn, skyVector / skyLength), 0.0) : 0.5;\n    float rim = pow(1.0 - lam, 2.5);\n    // World light: the shell is real geometry, so the diffuse half follows the pilot's light\n    // level (night, caves, torchlight) while the glow lip keeps its own emission. The key\n    // light follows the actual sun so turning and rolling move the lit side; the floor stays\n    // high enough that a shadow side is still a readable grey rather than a black silhouette\n    // (the first version of this term kept only the sun and every away-facing plate went\n    // black).\n    float lightLevel = clamp(uLight, 0.0, 1.0);\n    float ambient = mix(0.20, 1.0, lightLevel);\n    // Scene hue: the shader pack's colour temperature (sunset orange, nether red, underwater blue)\n    // is copied from the frame centre (SceneTint) and multiplied into the diffuse term; the\n    // luminance was normalised away there, so the light level still sets the brightness.\n    vec3 tint = length(uTint) > 1.0e-4 ? uTint : vec3(1.0);\n    vec3 diffuse = base * (0.46 + 0.20 * dome + 0.50 * lam) * ambient * tint;\n    // Metal highlight: without a specular term the plates read as flat paint. The sun direction is\n    // the same one the diffuse uses, so the highlight moves with the sun and the roll.\n    vec3 viewDir = normalize(uCamPos - vWorld);\n    vec3 lightDir = lightLength > 1.0e-4 ? lightVector / lightLength : nn;\n    vec3 halfDir = normalize(lightDir + viewDir);\n    float specular = pow(max(dot(nn, halfDir), 0.0), 26.0) * 0.32 * (0.35 + 0.65 * lam)\n            * (0.35 + 0.65 * lightLevel);\n    vec3 col = diffuse\n            + vec3(0.78, 0.86, 1.0) * specular * tint\n            + vec3(0.30, 0.55, 0.75) * rim * 0.20 * ambient * tint;\n    vec3 glowCol = uUseTex == 1 ? mix(vec3(0.37, 0.91, 1.0), base, 0.55)\n                                : vec3(0.37, 0.91, 1.0);\n    col += glowCol * emissive * (0.9 + 0.35 * sin(uTime * 11.0 + vLocal.z * 7.0));\n    float edge = 1.0 - smoothstep(0.0, 0.30, abs(n - th - 0.10));\n    col += vec3(0.45, 0.85, 1.0) * edge * (1.0 - uReveal) * 2.2;\n    fragColor = vec4(col * a, a);\n}\n"
               );
               buildThrusterMesh();
               thrCamPos = location(thrusterProgram, "uCamPos");
               thrCamRight = location(thrusterProgram, "uCamRight");
               thrCamUp = location(thrusterProgram, "uCamUp");
               thrCamFwd = location(thrusterProgram, "uCamForward");
               thrTan = location(thrusterProgram, "uTanHalfFov");
               thrAspect = location(thrusterProgram, "uAspect");
               thrOrigin = location(thrusterProgram, "uOrigin");
               thrRight = location(thrusterProgram, "uRight");
               thrUp = location(thrusterProgram, "uUp");
               thrAxis = location(thrusterProgram, "uAxis");
               thrReveal = location(thrusterProgram, "uReveal");
               thrTime = location(thrusterProgram, "uTime");
               thrWire = location(thrusterProgram, "uWire");
               thrScale = location(thrusterProgram, "uScale");
               thrBodyA = location(thrusterProgram, "uBodyA");
               thrBodyB = location(thrusterProgram, "uBodyB");
               thrLegA = location(thrusterProgram, "uLegA");
               thrLegB = location(thrusterProgram, "uLegB");
               thrProj = location(thrusterProgram, "uProj");
               thrLight = location(thrusterProgram, "uLight");
               thrTint = location(thrusterProgram, "uTint");
               thrTex = location(thrusterProgram, "uTex");
               thrUseTex = location(thrusterProgram, "uUseTex");
               thrDepthTex = location(thrusterProgram, "uDepthTex");
               thrUseDepth = location(thrusterProgram, "uUseDepth");
               thrScreen = location(thrusterProgram, "uScreen");
               thrMach = location(thrusterProgram, "uMach");
               thrLightDir = location(thrusterProgram, "uLightDir");
               thrSkyDir = location(thrusterProgram, "uSkyDir");

               try {
                  gearDepthProgram = link(
                     "#version 150\n\nin vec3 aPos;\n\nuniform float uScale;\nuniform mat4  uProj;\nuniform vec3  uCamPos;\nuniform vec3  uCamRight;\nuniform vec3  uCamUp;\nuniform vec3  uCamForward;\nuniform vec3  uOrigin;\nuniform vec3  uRight;\nuniform vec3  uUp;\nuniform vec3  uAxis;\n\nvoid main() {\n    vec3 scaled = aPos * uScale;\n    vec3 world = uOrigin + uRight * scaled.x + uUp * scaled.y + uAxis * scaled.z;\n    vec3 rel = world - uCamPos;\n    float depth = dot(rel, uCamForward);\n    if (depth <= 0.02) {\n        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);\n        return;\n    }\n    vec3 cam = vec3(dot(rel, uCamRight), dot(rel, uCamUp), -depth);\n    gl_Position = uProj * vec4(cam, 1.0);\n}\n",
                     "#version 150\n\nvoid main() {\n}\n"
                  );
                  gearScale = location(gearDepthProgram, "uScale");
                  gearProj = location(gearDepthProgram, "uProj");
                  gearCamPos = location(gearDepthProgram, "uCamPos");
                  gearCamRight = location(gearDepthProgram, "uCamRight");
                  gearCamUp = location(gearDepthProgram, "uCamUp");
                  gearCamForward = location(gearDepthProgram, "uCamForward");
                  gearOrigin = location(gearDepthProgram, "uOrigin");
                  gearRight = location(gearDepthProgram, "uRight");
                  gearUp = location(gearDepthProgram, "uUp");
                  gearAxis = location(gearDepthProgram, "uAxis");
               } catch (Throwable var1) {
                  gearDepthProgram = -1;
                  LOG.error("[projectmach] shell depth pass failed (flames keep only the pilot occluder)", var1);
               }
            } catch (Throwable var2) {
               thrusterProgram = -1;
               LOG.error("[projectmach] foot thruster pass failed (plume/circle unaffected)", var2);
            }

            LOG.info("[projectmach] afterburner passes compiled (circle {}, plume {})", circleProgram, plumeProgram);
            return true;
         } catch (Throwable var3) {
            failed = true;
            LOG.error("[projectmach] afterburner passes failed", var3);
            return false;
         }
      }
   }

   public static boolean jetpackVisualsEnabled() {
      return !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.JETPACK_ENABLED.get();
   }

   public static float plumeStrength() {
      return (float)plume;
   }

   public static float revealStrength() {
      return Math.max(equippedShellReveal, (float)reveal);
   }

   public static void setRemoteSceneDepth(int texture, int width, int height) {
      remoteSceneDepth = texture;
      remoteSceneWidth = Math.max(1, width);
      remoteSceneHeight = Math.max(1, height);
   }

   public static boolean beginRemotePass() {
      if (remotePassActive) {
         return true;
      } else if (!ensureInitialized()) {
         return false;
      } else {
         remotePassActive = true;
         remoteSavedProgram = GL11.glGetInteger(35725);
         remoteSavedVao = GL11.glGetInteger(34229);
         remoteSavedDepth = GL11.glIsEnabled(2929);
         remoteSavedBlend = GL11.glIsEnabled(3042);
         remoteSavedCull = GL11.glIsEnabled(2884);
         remoteSavedDepthMask = GL11.glGetBoolean(2930);
         remoteSavedActiveTexture = GL11.glGetInteger(34016);
         GL13.glActiveTexture(33984);
         remoteSavedTexture0 = GL11.glGetInteger(32873);
         GL13.glActiveTexture(33985);
         remoteSavedTexture1 = GL11.glGetInteger(32873);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         GL11.glEnable(3042);
         GL11.glBlendFunc(1, 1);
         GL11.glDisable(2884);
         GL30.glBindVertexArray(vao);
         return true;
      }
   }

   public static void endRemotePass() {
      if (remotePassActive) {
         remotePassActive = false;
         remoteOverdrivePalette = false;
         GL13.glActiveTexture(33985);
         GL11.glBindTexture(3553, remoteSavedTexture1);
         GL13.glActiveTexture(33984);
         GL11.glBindTexture(3553, remoteSavedTexture0);
         GL13.glActiveTexture(remoteSavedActiveTexture);
         GL20.glUseProgram(remoteSavedProgram);
         GL30.glBindVertexArray(remoteSavedVao);
         GL11.glDepthMask(remoteSavedDepthMask);
         if (remoteSavedDepth) {
            GL11.glEnable(2929);
         } else {
            GL11.glDisable(2929);
         }

         if (remoteSavedBlend) {
            GL11.glEnable(3042);
         } else {
            GL11.glDisable(3042);
         }

         if (remoteSavedCull) {
            GL11.glEnable(2884);
         } else {
            GL11.glDisable(2884);
         }

         RenderSystem.setShader(() -> (ShaderInstance)null);
      }
   }

   public static boolean drawRemoteFx(
      Minecraft mc,
      Vec3 camPos,
      double px,
      double py,
      double pz,
      Quaternionf attitude,
      float plumeStrength,
      float revealStrength,
      float mach,
      boolean overdrive,
      Vector3f worldForward,
      Vector3f worldUp,
      Vector3f worldRight,
      double time
   ) {
      if (mc.level == null || attitude == null) {
         return false;
      } else if (plumeStrength < 0.01F && revealStrength < 0.01F) {
         return false;
      } else if (!ensureInitialized()) {
         return false;
      } else {
         Quaternionf rot = new Quaternionf(attitude)
            .mul(new Quaternionf().rotationY((float) Math.PI))
            .mul(new Quaternionf().rotationX((float)Math.toRadians(-90.0)));
         Quaternionf inv = new Quaternionf(rot).conjugate();
         Vec3 camRel = new Vec3(camPos.x - px, camPos.y - py, camPos.z - pz);
         Vec3 frameCamPos = rotateVec(camRel, inv);
         Vec3 frameOrigin = Vec3.ZERO;
         Vec3 frameNormal = new Vec3(0.0, 1.0, 0.0);
         Vec3 frameRight = new Vec3(1.0, 0.0, 0.0);
         Vec3 frameUp = new Vec3(0.0, 0.0, 1.0);
         Vector3f camForward = toVector(rotateVec(new Vec3(worldForward.x, worldForward.y, worldForward.z), inv));
         Vector3f camUp = toVector(rotateVec(new Vec3(worldUp.x, worldUp.y, worldUp.z), inv));
         Vector3f camRight = toVector(rotateVec(new Vec3(worldRight.x, worldRight.y, worldRight.z), inv));
         Vec3 afterburnerOffset = EffectOffsets.raw("afterburner");
         Vec3 plumeOrigin = frameOrigin.add(frameRight.scale(afterburnerOffset.x))
            .add(frameNormal.scale(afterburnerOffset.y))
            .add(frameUp.scale(afterburnerOffset.z));
         Vec3 packOffset = EffectOffsets.raw("thruster");
         Vec3 thrusterOrigin = frameOrigin.add(frameRight.scale(packOffset.x))
            .add(frameNormal.scale(packOffset.y))
            .add(frameUp.scale(packOffset.z));
         Vec3 bodySpine = frameOrigin.add(frameRight.scale(packOffset.x))
            .add(frameNormal.scale(packOffset.y))
            .add(frameUp.scale(packOffset.z - 0.16));
         Vec3 bodyHip = bodySpine.add(frameNormal.scale(-0.2));
         Vec3 bodyChest = bodySpine.add(frameNormal.scale(0.55));
         Vec3 legFoot = bodySpine.add(frameNormal.scale(-1.1));
         Vec3 legKnee = bodySpine.add(frameNormal.scale(-0.2));
         float light = 0.92F;
         double sunAngle = mc.level.getTimeOfDay((float)(time - mc.level.getGameTime())) * Math.PI * 2.0;
         Vec3 sunWorld = new Vec3(Math.sin(sunAngle), Math.max(Math.cos(sunAngle), 0.22), 0.0).normalize();
         double savedPlume = plume;
         double savedScale = thrusterScale;
         int savedSceneDepth = passSceneDepth;
         int savedPlumeDepth = passPlumeDepth;
         int savedScreenW = bodyDepthScreenW;
         int savedScreenH = bodyDepthScreenH;
         double savedMach = passMach;
         Vec3 savedLightDir = passLightDir;
         Vec3 savedSkyDir = passSkyDir;
         boolean savedPalette = remoteOverdrivePalette;

         boolean var65;
         try {
            plume = plumeStrength;
            float shellReveal = overdrive || !jetpackVisualsEnabled() ? 0.0F : revealStrength;
            thrusterScale = EffectOffsets.scale("thruster");
            passSceneDepth = remoteSceneDepth;
            passPlumeDepth = remoteSceneDepth;
            if (remoteSceneDepth > 0) {
               bodyDepthScreenW = remoteSceneWidth;
               bodyDepthScreenH = remoteSceneHeight;
            }

            passMach = mach;
            passLightDir = rotateVec(sunWorld, inv);
            passSkyDir = rotateVec(new Vec3(0.0, 1.0, 0.0), inv);
            remoteOverdrivePalette = overdrive;
            if (shellReveal > 0.01F && thrusterProgram > 0) {
               drawThruster(
                  shellReveal,
                  frameCamPos,
                  thrusterOrigin,
                  frameNormal.scale(-1.0),
                  frameRight,
                  frameUp,
                  camForward,
                  camUp,
                  camRight,
                  time,
                  light,
                  bodyHip,
                  bodyChest,
                  legFoot,
                  legKnee
               );
            }

            double effectivePlume = overdrive ? 1.0 : plume;
            plume = effectivePlume;
            if (effectivePlume > 0.01) {
               double halfSpacing = EffectOffsets.spacing("afterburner") * 0.5;
               Vec3 sideOffset = frameRight.scale(halfSpacing);
               drawPlume(
                  frameCamPos,
                  plumeOrigin.subtract(sideOffset),
                  frameNormal.scale(-1.0),
                  frameRight,
                  frameUp,
                  camForward,
                  camUp,
                  camRight,
                  time,
                  bodyHip,
                  bodyChest,
                  legFoot,
                  legKnee,
                  effectivePlume
               );
               drawPlume(
                  frameCamPos,
                  plumeOrigin.add(sideOffset),
                  frameNormal.scale(-1.0),
                  frameRight,
                  frameUp,
                  camForward,
                  camUp,
                  camRight,
                  time,
                  bodyHip,
                  bodyChest,
                  legFoot,
                  legKnee,
                  effectivePlume
               );
            }

            var65 = true;
         } finally {
            plume = savedPlume;
            thrusterScale = savedScale;
            passSceneDepth = savedSceneDepth;
            passPlumeDepth = savedPlumeDepth;
            bodyDepthScreenW = savedScreenW;
            bodyDepthScreenH = savedScreenH;
            passMach = savedMach;
            passLightDir = savedLightDir;
            passSkyDir = savedSkyDir;
            remoteOverdrivePalette = savedPalette;
         }

         return var65;
      }
   }

   public static void onBoostKeyPress() {
      boostSequence = true;
      boostFired = false;
      boostSequenceTicks = 0;
      boostBurstDelayTicks = 0;
      boostFlameTicks = 0;
   }

   private static void fireBoostBurst() {
      if (!boostFired) {
         boostFired = true;
         boostSequenceTicks = 0;
         reveal = 1.0;
         plume = 1.0;
         boostFlameTicks = 14;
         ClientFxHandler.triggerBoostBoom();
         ThrusterEngineAudio.boostBurst();
         MachProbe.event("thruster_boost", "shell locked - boom + vapour + full flame");
      }
   }

   private static float thrusterGain() {
      return !FxConfig.SPEC.isLoaded() ? 1.0F : (float)((Double)FxConfig.JETPACK_BUILD_VOLUME.get() * (Double)FxConfig.MASTER_VOLUME.get());
   }

   private static void playThrusterSound(SoundEvent event, float volume, float pitch) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && event != null) {
         mc.getSoundManager()
            .play(
               new SimpleSoundInstance(
                  event.getLocation(), SoundSource.PLAYERS, volume, pitch, RandomSource.create(), false, 0, Attenuation.NONE, 0.0, 0.0, 0.0, true
               )
            );
      }
   }

   private static void buildThrusterMesh() {
      float[] solid = null;
      float[] wire = null;

      thrusterMeshNeedsReload = false;
      try (BufferedReader reader = Minecraft.getInstance().getResourceManager().openAsReader(JETPACK_MESH)) {
         ArrayList<Float> sv = new ArrayList<>(16384);
         ArrayList<Float> wv = new ArrayList<>(16384);

         String line;
         while ((line = reader.readLine()) != null) {
            String text = line.trim();
            if (!text.isEmpty() && text.charAt(0) != '#') {
               String[] parts = text.split("\\s+");
               if (text.charAt(0) == 'v' && parts.length >= 13) {
                  for (int i = 1; i <= 12; i++) {
                     sv.add(Float.parseFloat(parts[i]));
                  }
               } else if (text.charAt(0) == 'e' && parts.length >= 7) {
                  for (int i = 1; i <= 6; i++) {
                     wv.add(Float.parseFloat(parts[i]));
                  }
               }
            }
         }

         if (sv.size() >= 36 && sv.size() % 36 == 0 && wv.size() >= 6 && wv.size() % 6 == 0) {
            solid = new float[sv.size()];

            for (int i = 0; i < solid.length; i++) {
               solid[i] = sv.get(i);
            }

            wire = new float[wv.size()];

            for (int i = 0; i < wire.length; i++) {
               wire[i] = wv.get(i);
            }
         } else {
            LOG.warn("[projectmach] Invalid thruster mesh {}. Using fallback geometry.", JETPACK_MESH);
         }
      } catch (IOException | NumberFormatException error) {
         LOG.warn("[projectmach] Could not load thruster mesh {}. Using fallback geometry.", JETPACK_MESH, error);
         solid = null;
         wire = null;
      }

      thrusterMeshTextured = solid != null;
      if (thrusterMeshTextured) {
         // Resolve the atlas before the raw GL passes change active texture units.
         int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         try {
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(JETPACK_TEXTURE);
            texture.setFilter(false, false);
            jetpackTextureId = texture.getId();
         } finally {
            RenderSystem.bindTexture(previousTexture);
         }
      }
      if (solid == null) {
         int boxes = THRUSTER_BOXES.length / 11;
         solid = new float[boxes * 36 * 12];
         wire = new float[boxes * 24 * 3];
         int sp = 0;
         int wp = 0;
         float[] px = new float[8];
         float[] py = new float[8];
         float[] pz = new float[8];
         int[][] faces = new int[][]{{1, 5, 7, 3}, {0, 2, 6, 4}, {2, 3, 7, 6}, {0, 4, 5, 1}, {4, 6, 7, 5}, {0, 1, 3, 2}};
         float[][] normals = new float[][]{
            {1.0F, 0.0F, 0.0F}, {-1.0F, 0.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {0.0F, -1.0F, 0.0F}, {0.0F, 0.0F, 1.0F}, {0.0F, 0.0F, -1.0F}
         };
         int[][] edges = new int[][]{{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

         for (int b = 0; b < boxes; b++) {
            int o = b * 11;
            float x0 = THRUSTER_BOXES[o];
            float y0 = THRUSTER_BOXES[o + 1];
            float z0 = THRUSTER_BOXES[o + 2];
            float x1 = THRUSTER_BOXES[o + 3];
            float y1 = THRUSTER_BOXES[o + 4];
            float z1 = THRUSTER_BOXES[o + 5];
            double rot = Math.toRadians(THRUSTER_BOXES[o + 6]);
            float ox = THRUSTER_BOXES[o + 7];
            float oy = THRUSTER_BOXES[o + 8];
            float kind = THRUSTER_BOXES[o + 10];
            float ca = (float)Math.cos(rot);
            float sa = (float)Math.sin(rot);

            for (int i = 0; i < 8; i++) {
               float x = (i & 1) != 0 ? x1 : x0;
               float y = (i & 2) != 0 ? y1 : y0;
               float z = (i & 4) != 0 ? z1 : z0;
               float rx = x - ox;
               float ry = y - oy;
               px[i] = (ox + rx * ca - ry * sa) * 0.0625F;
               py[i] = (oy + rx * sa + ry * ca) * 0.0625F;
               pz[i] = z * 0.0625F;
            }

            for (int f = 0; f < 6; f++) {
               float nx = normals[f][0];
               float ny = normals[f][1];
               float nz = normals[f][2];
               float rnx = nx * ca - ny * sa;
               float rny = nx * sa + ny * ca;
               int[] q = faces[f];
               int[] tri = new int[]{q[0], q[1], q[2], q[0], q[2], q[3]};

               for (int t = 0; t < 6; t++) {
                  int ci = tri[t];
                  solid[sp++] = px[ci];
                  solid[sp++] = py[ci];
                  solid[sp++] = pz[ci];
                  solid[sp++] = rnx;
                  solid[sp++] = rny;
                  solid[sp++] = nz;
                  solid[sp++] = rnx;
                  solid[sp++] = rny;
                  solid[sp++] = nz;
                  solid[sp++] = 0.0F;
                  solid[sp++] = 0.0F;
                  solid[sp++] = kind;
               }
            }

            for (int e = 0; e < 12; e++) {
               for (int t = 0; t < 2; t++) {
                  int ci = edges[e][t];
                  wire[wp++] = px[ci];
                  wire[wp++] = py[ci];
                  wire[wp++] = pz[ci];
               }
            }
         }

         thrusterSolidVerts = sp / 12;
         thrusterWireVerts = wp / 3;
      } else {
         thrusterSolidVerts = solid.length / 12;
         thrusterWireVerts = wire.length / 3;
         MachProbe.event("thruster_mesh", "baked jetpack tris=" + thrusterSolidVerts / 3 + (thrusterMeshTextured ? " textured" : ""));
      }

      thrusterSolidCpu = solid;
      thrusterTriangles = thrusterSolidVerts / 3;
      thrusterSortBuffer = BufferUtils.createFloatBuffer(solid.length);
      int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
      try {
         if (thrusterVaoSolid == -1) {
            thrusterVaoSolid = GL30.glGenVertexArrays();
            thrusterVboSolid = GL15.glGenBuffers();
         }
         GL30.glBindVertexArray(thrusterVaoSolid);
         GL15.glBindBuffer(34962, thrusterVboSolid);
         FloatBuffer sb = BufferUtils.createFloatBuffer(solid.length);
         sb.put(solid).flip();
         GL15.glBufferData(34962, sb, 35048);
         int stride = 48;
         int aPos = GL20.glGetAttribLocation(thrusterProgram, "aPos");
         int aNormal = GL20.glGetAttribLocation(thrusterProgram, "aNormal");
         int aSmooth = GL20.glGetAttribLocation(thrusterProgram, "aSmooth");
         int aUv = GL20.glGetAttribLocation(thrusterProgram, "aUv");
         int aKind = GL20.glGetAttribLocation(thrusterProgram, "aKind");
         if (aPos >= 0) {
            GL20.glEnableVertexAttribArray(aPos);
            GL20.glVertexAttribPointer(aPos, 3, 5126, false, stride, 0L);
         }

         if (aNormal >= 0) {
            GL20.glEnableVertexAttribArray(aNormal);
            GL20.glVertexAttribPointer(aNormal, 3, 5126, false, stride, 12L);
         }

         if (aSmooth >= 0) {
            GL20.glEnableVertexAttribArray(aSmooth);
            GL20.glVertexAttribPointer(aSmooth, 3, 5126, false, stride, 24L);
         }

         if (aUv >= 0) {
            GL20.glEnableVertexAttribArray(aUv);
            GL20.glVertexAttribPointer(aUv, 2, 5126, false, stride, 36L);
         }

         if (aKind >= 0) {
            GL20.glEnableVertexAttribArray(aKind);
            GL20.glVertexAttribPointer(aKind, 1, 5126, false, stride, 44L);
         }

         if (thrusterVaoWire == -1) {
            thrusterVaoWire = GL30.glGenVertexArrays();
            thrusterVboWire = GL15.glGenBuffers();
         }
         GL30.glBindVertexArray(thrusterVaoWire);
         GL15.glBindBuffer(34962, thrusterVboWire);
         FloatBuffer wb = BufferUtils.createFloatBuffer(wire.length);
         wb.put(wire).flip();
         GL15.glBufferData(34962, wb, 35044);
         if (aPos >= 0) {
            GL20.glEnableVertexAttribArray(aPos);
            GL20.glVertexAttribPointer(aPos, 3, 5126, false, 0, 0L);
         }
      } finally {
         GL30.glBindVertexArray(previousVao);
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
      }
   }

   private static Quaternionf modelAnchorDelta(Vector3f camRight, Vector3f camUp, Vector3f camForward) {
      if (!ModelAnchor.fresh()) {
         return null;
      } else {
         Matrix4f captured = ModelAnchor.matrix();
         Matrix3f model = new Matrix3f();

         for (int column = 0; column < 3; column++) {
            Vector3f axis = captured.getColumn(column, new Vector3f());
            if (axis.lengthSquared() < 1.0E-8F) {
               return null;
            }

            model.setColumn(column, axis.normalize());
         }

         Quaternionf modelRotation = new Quaternionf().setFromNormalized(model);
         Matrix3f expected = new Matrix3f();
         expected.setRow(0, new Vector3f(camRight));
         expected.setRow(1, new Vector3f(camUp));
         expected.setRow(2, new Vector3f(-camForward.x, -camForward.y, -camForward.z));
         Quaternionf expectedRotation = new Quaternionf().setFromNormalized(expected);
         Quaternionf deltaCamera = new Quaternionf(modelRotation).mul(new Quaternionf(expectedRotation).conjugate());
         float angle = Math.abs(deltaCamera.angle());
         if (angle > Math.PI) {
            angle = (float)((Math.PI * 2) - angle);
         }

         long now = System.nanoTime();
         boolean probe = now - lastAnchorProbeNanos > 2000000000L;
         if (probe) {
            lastAnchorProbeNanos = now;
         }

         if (angle > MODEL_ANCHOR_LIMIT) {
            if (probe) {
               MachProbe.event("model_anchor", String.format("delta=%.1f deg ignored", Math.toDegrees(angle)));
            }

            return null;
         } else {
            if (probe) {
               MachProbe.event("model_anchor", String.format("delta=%.1f deg applied", Math.toDegrees(angle)));
            }

            return new Quaternionf(expectedRotation).conjugate().mul(deltaCamera).mul(expectedRotation);
         }
      }
   }

   private static Vec3 rotateVec(Vec3 vector, Quaternionf rotation) {
      Vector3f v = new Vector3f((float)vector.x, (float)vector.y, (float)vector.z);
      v.rotate(rotation);
      return new Vec3(v.x, v.y, v.z);
   }

   private static float worldLight(Minecraft mc, LocalPlayer player) {
      if (mc.level != null && player != null) {
         BlockPos pos = player.blockPosition();
         DimensionType type = mc.level.dimensionType();
         int block = mc.level.getBrightness(LightLayer.BLOCK, pos);
         int sky = mc.level.getBrightness(LightLayer.SKY, pos);
         float skyBrightness = mc.level.getSkyDarken(1.0F);
         float skyTerm = LightTexture.getBrightness(type, sky) * (skyBrightness * 0.95F + 0.05F) * (0.65F * skyBrightness + 0.35F);
         float blockTerm = LightTexture.getBrightness(type, block) * 1.35F;
         return Math.max(0.0F, Math.min(1.0F, (blockTerm + skyTerm) / 1.15F));
      } else {
         return 1.0F;
      }
   }

   private static void destroyBodyDepth() {
      if (bodyDepthFbo != -1) {
         GL30.glDeleteFramebuffers(bodyDepthFbo);
         bodyDepthFbo = -1;
      }

      if (bodyDepthTex != -1) {
         GL11.glDeleteTextures(bodyDepthTex);
         bodyDepthTex = -1;
      }

      bodyDepthWidth = 0;
      bodyDepthHeight = 0;
   }

   private static boolean ensureBodyDepthTarget(int width, int height) {
      if (bodyDepthFbo != -1 && bodyDepthWidth == width && bodyDepthHeight == height) {
         return true;
      } else {
         destroyBodyDepth();
         bodyDepthWidth = width;
         bodyDepthHeight = height;
         bodyDepthTex = GL11.glGenTextures();
         bodyDepthFbo = GL30.glGenFramebuffers();
         int status = EffectDepthTarget.initialize(bodyDepthTex, bodyDepthFbo, width, height);
         if (status != 36053) {
            destroyBodyDepth();
            bodyDepthError = "target incomplete " + status;
            return false;
         } else {
            return true;
         }
      }
   }

   public static void capturePilotDepth(Minecraft mc, float partial) {
      try {
         if (Stage3Sequence.isBurning() && Stage3Sequence.modelWireProgress(partial) < 0.0F) {
            pilotDepthReady = false;
            pilotDepthStampMs = 0L;
         } else {
            int[] viewport = new int[4];
            GL11.glGetIntegerv(2978, viewport);
            int width = viewport[2] > 0 ? viewport[2] : mc.getWindow().getWidth();
            int height = viewport[3] > 0 ? viewport[3] : mc.getWindow().getHeight();
            if (width <= 0 || height <= 0) {
               pilotDepthReady = false;
            } else if (!ensureBodyDepthTarget(width, height)) {
               pilotDepthReady = false;
            } else {
               bodyDepthScreenW = width;
               bodyDepthScreenH = height;
               int drawFbo = GL11.glGetInteger(36006);
               if (drawFbo < 0 || drawFbo == bodyDepthFbo) {
                  pilotDepthReady = false;
               } else {
                  int previousRead = GL11.glGetInteger(36010);
                  int previousDraw = GL11.glGetInteger(36006);

                  try {
                     GL30.glBindFramebuffer(36008, drawFbo);
                     GL30.glBindFramebuffer(36009, bodyDepthFbo);
                     GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, 256, 9728);
                     if (GL11.glGetError() != 0) {
                        pilotDepthReady = false;
                        bodyDepthError = "blit failed";
                        return;
                     }
                  } finally {
                     GL30.glBindFramebuffer(36008, previousRead);
                     GL30.glBindFramebuffer(36009, previousDraw);
                  }

                  Matrix4f projection = RenderSystem.getProjectionMatrix();
                  float m22 = projection.m22();
                  float m32 = projection.m32();
                  boolean nearSeen = false;
                  double expectedEyeDistance = Double.NaN;
                  int probeX = width / 2;
                  int probeY = height / 2;
                  boolean eyeOnScreen = false;

                  try {
                     Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
                     Vec3 eye = mc.player.getEyePosition(partial);
                     expectedEyeDistance = cameraPos.distanceTo(eye);
                     Matrix3f inverseView = new Matrix3f().rotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
                     Vector3f forward = inverseView.transform(new Vector3f(0.0F, 0.0F, -1.0F));
                     Vector3f camUp = inverseView.transform(new Vector3f(0.0F, 1.0F, 0.0F));
                     Vector3f camRight = inverseView.transform(new Vector3f(1.0F, 0.0F, 0.0F));
                     Vec3 rel = eye.subtract(cameraPos);
                     float alongForward = (float)(rel.x * forward.x + rel.y * forward.y + rel.z * forward.z);
                     if (alongForward > 0.2F) {
                        Vector4f clip = projection.transform(
                           new Vector4f(
                              (float)(rel.x * camRight.x + rel.y * camRight.y + rel.z * camRight.z),
                              (float)(rel.x * camUp.x + rel.y * camUp.y + rel.z * camUp.z),
                              -alongForward,
                              1.0F
                           ),
                           new Vector4f()
                        );
                        if (clip.w > 1.0E-4F) {
                           float ndcX = clip.x / clip.w;
                           float ndcY = clip.y / clip.w;
                           if (Math.abs(ndcX) < 1.1F && Math.abs(ndcY) < 1.1F) {
                              probeX = (int)((ndcX * 0.5F + 0.5F) * width);
                              probeY = (int)((ndcY * 0.5F + 0.5F) * height);
                              eyeOnScreen = true;
                           }
                        }
                     }
                  } catch (Throwable var39) {
                     eyeOnScreen = false;
                  }

                  GL30.glBindFramebuffer(36008, bodyDepthFbo);

                  try {
                     FloatBuffer pixel = BufferUtils.createFloatBuffer(1);
                     int span = eyeOnScreen ? 3 : 2;
                     int stepX = Math.max(1, width / 64);
                     int stepY = Math.max(1, height / 64);

                     for (int row = -span; row <= span && !nearSeen; row++) {
                        for (int column = -span; column <= span && !nearSeen; column++) {
                           int x = Math.max(0, Math.min(width - 1, probeX + column * stepX));
                           int y = Math.max(0, Math.min(height - 1, probeY + row * stepY));
                           pixel.clear();
                           GL11.glReadPixels(x, y, 1, 1, 6402, 5126, pixel);
                           float sample = pixel.get(0);
                           if (!(sample >= 0.99999F)) {
                              float zNdc = sample * 2.0F - 1.0F;
                              float denominator = zNdc + m22;
                              if (!(Math.abs(denominator) < 1.0E-6F)) {
                                 double distance = m32 / denominator;
                                 if (Double.isNaN(expectedEyeDistance)) {
                                    nearSeen = distance > 0.3 && distance < 16.0;
                                 } else {
                                    nearSeen = distance > 0.3 && Math.abs(distance - expectedEyeDistance) < 3.0;
                                 }
                              }
                           }
                        }
                     }
                  } finally {
                     GL30.glBindFramebuffer(36008, previousRead);
                  }

                  if (nearSeen) {
                     pilotDepthStampMs = System.currentTimeMillis();
                  }

                  pilotDepthReady = nearSeen;
                  long now = System.currentTimeMillis();
                  if (now - bodyDepthLogMs > 15000L) {
                     bodyDepthLogMs = now;
                     MachProbe.event(
                        "pilot_depth", (nearSeen ? "on" : "empty") + " " + width + "x" + height + (bodyDepthError.isEmpty() ? "" : " err=" + bodyDepthError)
                     );
                  }
               }
            }
         }
      } catch (Throwable var42) {
         bodyDepthError = String.valueOf(var42);
         pilotDepthReady = false;
      }
   }

   public static int takePilotDepth() {
      int id = -1;
      if (bodyDepthTex > 0) {
         if (pilotDepthReady) {
            id = bodyDepthTex;
         } else if (System.currentTimeMillis() - pilotDepthStampMs < 250L) {
            id = bodyDepthTex;
         }
      }

      pilotDepthReady = false;
      return id;
   }

   private static int writeShellDepth(
      Vec3 camPos, Vec3 origin, Vec3 axis, Vec3 right, Vec3 up, float scale, boolean clearFirst, Vector3f camForward, Vector3f camUp, Vector3f camRight
   ) {
      if (gearDepthProgram > 0 && bodyDepthFbo != -1) {
         int width = bodyDepthWidth;
         int height = bodyDepthHeight;
         if (width > 0 && height > 0) {
            int previousProgram = GL11.glGetInteger(35725);
            int previousVao = GL11.glGetInteger(34229);
            int previousFbo = GL11.glGetInteger(36006);
            int[] viewport = new int[4];
            GL11.glGetIntegerv(2978, viewport);
            ByteBuffer previousColorMask = BufferUtils.createByteBuffer(4);
            GL11.glGetBooleanv(3107, previousColorMask);
            boolean depthTest = GL11.glIsEnabled(2929);
            boolean depthMask = GL11.glGetBoolean(2930);
            int depthFunc = GL11.glGetInteger(2932);
            boolean blend = GL11.glIsEnabled(3042);

            byte var22;
            try {
               GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, bodyDepthFbo);
               GL11.glViewport(0, 0, width, height);
               if (clearFirst) {
                  GL11.glDepthMask(true);
                  GL11.glClear(256);
               }

               GL11.glEnable(2929);
               GL11.glDepthMask(true);
               GL11.glDepthFunc(515);
               GL11.glColorMask(false, false, false, false);
               GL11.glDisable(3042);
               GL20.glUseProgram(gearDepthProgram);
               GL20.glUniform1f(gearScale, scale);
               GL20.glUniform3f(gearCamPos, (float)camPos.x, (float)camPos.y, (float)camPos.z);
               GL20.glUniform3f(gearCamRight, camRight.x, camRight.y, camRight.z);
               GL20.glUniform3f(gearCamUp, camUp.x, camUp.y, camUp.z);
               GL20.glUniform3f(gearCamForward, camForward.x, camForward.y, camForward.z);
               GL20.glUniform3f(gearOrigin, (float)origin.x, (float)origin.y, (float)origin.z);
               GL20.glUniform3f(gearRight, (float)right.x, (float)right.y, (float)right.z);
               GL20.glUniform3f(gearUp, (float)up.x, (float)up.y, (float)up.z);
               GL20.glUniform3f(gearAxis, (float)axis.x, (float)axis.y, (float)axis.z);
               gearProjBuffer.clear();
               RenderSystem.getProjectionMatrix().get(gearProjBuffer);
               GL20.glUniformMatrix4fv(gearProj, false, gearProjBuffer);
               GL30.glBindVertexArray(thrusterVaoSolid);
               GL11.glDrawArrays(4, 0, thrusterSolidVerts);
               return bodyDepthTex;
            } catch (Throwable var26) {
               var22 = -1;
            } finally {
               GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousFbo);
               GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
               GL11.glColorMask(previousColorMask.get(0) != 0, previousColorMask.get(1) != 0, previousColorMask.get(2) != 0, previousColorMask.get(3) != 0);
               GL11.glDepthMask(depthMask);
               GL11.glDepthFunc(depthFunc);
               if (depthTest) {
                  GL11.glEnable(2929);
               } else {
                  GL11.glDisable(2929);
               }

               if (blend) {
                  GL11.glEnable(3042);
               } else {
                  GL11.glDisable(3042);
               }

               GL20.glUseProgram(previousProgram);
               GL30.glBindVertexArray(previousVao);
            }

            return var22;
         } else {
            return -1;
         }
      } else {
         return -1;
      }
   }

   private static void drawThruster(
      float shellReveal,
      Vec3 camPos,
      Vec3 origin,
      Vec3 axis,
      Vec3 right,
      Vec3 up,
      Vector3f camForward,
      Vector3f camUp,
      Vector3f camRight,
      double time,
      float worldLight,
      Vec3 bodyA,
      Vec3 bodyB,
      Vec3 legA,
      Vec3 legB
   ) {
      GL20.glUseProgram(thrusterProgram);
      RawMeteorRenderer.uploadCameraBasis(camForward, camUp, camRight, thrCamRight, thrCamUp, thrCamFwd, thrTan, thrAspect, Minecraft.getInstance());
      GL20.glUniform3f(thrCamPos, (float)camPos.x, (float)camPos.y, (float)camPos.z);
      GL20.glUniform3f(thrOrigin, (float)origin.x, (float)origin.y, (float)origin.z);
      GL20.glUniform3f(thrRight, (float)right.x, (float)right.y, (float)right.z);
      GL20.glUniform3f(thrUp, (float)up.x, (float)up.y, (float)up.z);
      GL20.glUniform3f(thrAxis, (float)axis.x, (float)axis.y, (float)axis.z);
      GL20.glUniform1f(thrReveal, shellReveal);
      GL20.glUniform1f(thrTime, (float)(time * 0.05));
      GL20.glUniform1f(thrScale, (float)thrusterScale);
      GL20.glUniform1f(thrLight, worldLight);
      GL20.glUniform3f(thrTint, SceneTint.red(), SceneTint.green(), SceneTint.blue());
      GL20.glUniform3f(thrBodyA, (float)bodyA.x, (float)bodyA.y, (float)bodyA.z);
      GL20.glUniform3f(thrBodyB, (float)bodyB.x, (float)bodyB.y, (float)bodyB.z);
      GL20.glUniform3f(thrLegA, (float)legA.x, (float)legA.y, (float)legA.z);
      GL20.glUniform3f(thrLegB, (float)legB.x, (float)legB.y, (float)legB.z);
      thrProjBuffer.clear();
      RenderSystem.getProjectionMatrix().get(thrProjBuffer);
      GL20.glUniformMatrix4fv(thrProj, false, thrProjBuffer);
      GL13.glActiveTexture(33984);
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, thrusterMeshTextured ? jetpackTextureId : 0);
      GL20.glUniform1i(thrTex, 0);
      GL20.glUniform1i(thrUseTex, thrusterMeshTextured ? 1 : 0);
      GL13.glActiveTexture(33985);
      GL11.glBindTexture(3553, passSceneDepth > 0 ? passSceneDepth : 0);
      GL20.glUniform1i(thrDepthTex, 1);
      GL20.glUniform1i(thrUseDepth, passSceneDepth > 0 ? 1 : 0);
      GL20.glUniform2f(thrScreen, bodyDepthScreenW, bodyDepthScreenH);
      GL20.glUniform3f(thrLightDir, (float)passLightDir.x, (float)passLightDir.y, (float)passLightDir.z);
      GL20.glUniform3f(thrSkyDir, (float)passSkyDir.x, (float)passSkyDir.y, (float)passSkyDir.z);
      GL20.glUniform1f(thrMach, (float)passMach);
      sortThrusterTriangles(camPos, camForward, origin, axis, right, up, thrusterScale);
      if (shellReveal < 0.999F) {
         GL20.glUniform1i(thrWire, 1);
         GL11.glBlendFunc(1, 1);
         GL30.glBindVertexArray(thrusterVaoWire);
         GL11.glDrawArrays(1, 0, thrusterWireVerts);
      }

      GL20.glUniform1i(thrWire, 0);
      GL11.glBlendFunc(770, 771);
      GL30.glBindVertexArray(thrusterVaoSolid);
      GL11.glDrawArrays(4, 0, thrusterSolidVerts);
      GL30.glBindVertexArray(vao);
      GL11.glBlendFunc(1, 1);
   }

   private static void sortThrusterTriangles(Vec3 camPos, Vector3f camForward, Vec3 origin, Vec3 axis, Vec3 right, Vec3 up, double scale) {
      int triangles = thrusterTriangles;
      if (triangles > 0) {
         if (thrusterSortKeys.length != triangles) {
            thrusterSortKeys = new long[triangles];
         }

         for (int tri = 0; tri < triangles; tri++) {
            int base = tri * 36;
            double cx = (thrusterSolidCpu[base] + thrusterSolidCpu[base + 12] + thrusterSolidCpu[base + 24]) / 3.0;
            double cy = (thrusterSolidCpu[base + 1] + thrusterSolidCpu[base + 13] + thrusterSolidCpu[base + 25]) / 3.0;
            double cz = (thrusterSolidCpu[base + 2] + thrusterSolidCpu[base + 14] + thrusterSolidCpu[base + 26]) / 3.0;
            double wx = origin.x + scale * (right.x * cx + up.x * cy + axis.x * cz);
            double wy = origin.y + scale * (right.y * cx + up.y * cy + axis.y * cz);
            double wz = origin.z + scale * (right.z * cx + up.z * cy + axis.z * cz);
            double depth = (wx - camPos.x) * camForward.x + (wy - camPos.y) * camForward.y + (wz - camPos.z) * camForward.z;
            int bits = Float.floatToIntBits((float)(-depth));
            int sortable = bits ^ ((bits >> 31) & Integer.MAX_VALUE);
            thrusterSortKeys[tri] = ((long)sortable << 32) | Integer.toUnsignedLong(tri);
         }

         Arrays.sort(thrusterSortKeys);
         thrusterSortBuffer.clear();

         for (int i = 0; i < triangles; i++) {
            int tri = (int)thrusterSortKeys[i];
            int base = tri * 36;

            for (int k = 0; k < 36; k++) {
               thrusterSortBuffer.put(thrusterSolidCpu[base + k]);
            }
         }

         thrusterSortBuffer.flip();
         int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, thrusterVboSolid);
         GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, thrusterSortBuffer);
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
      }
   }

   private static String fmt(double value) {
      return String.format("%.2f", value);
   }

   private static int link(String vertex, String fragment) {
      int vs = compile(35633, vertex);
      int fs = compile(35632, fragment);
      int program = GL20.glCreateProgram();
      GL20.glAttachShader(program, vs);
      GL20.glAttachShader(program, fs);
      // Both shell passes use the same position attribute in the solid VAO.
      GL20.glBindAttribLocation(program, 0, "aPos");
      GL20.glLinkProgram(program);
      if (GL20.glGetProgrami(program, 35714) == 0) {
         throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(program));
      } else {
         GL20.glDeleteShader(vs);
         GL20.glDeleteShader(fs);
         return program;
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

   private static int location(int program, String name) {
      return GL20.glGetUniformLocation(program, name);
   }
}
