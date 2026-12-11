#version 150

uniform sampler2D Sampler0;
uniform vec4 BaseColor;
uniform float FlowTime;
uniform float FlowAmount;
uniform float MarqueeAmount;
uniform float RimAmount;
uniform float FlowScale;
uniform float EffectMode;
uniform float StageEnabled;
uniform float StageLevel;
uniform float StagePulse;
uniform float StageSoft;
uniform float EffectSeed;
// Supersonic overlay: blue-white flowing gradient plus white glints and flashes (all text elements).
uniform float SuperFlow;
uniform float FlowPhase;
// BORDER DASH: >0 grades the whole readout to black and white.
uniform float Warp;
// 0 well below the LIMIT ceiling, 1 at it: the whole readout slowly turns red, colour only.
uniform float Redness;
// OVERDRIVE: 0..1. The whole HUD text switches to the glitch look (tear bands, dropped blocks,
// chromatic ghosts, white-hot flash frames, irregular flicker). Shake is done CPU side via Slide.
uniform float OverGlitch;
// OVERHEAT alarm: Heat tints every glyph red-orange, HeatAlpha is the shared 9 Hz strobe multiplier
// (1.0 outside the alarm). Redness and SuperFlow are switched off while the alarm runs.
uniform float Heat;
uniform float HeatAlpha;
// Dead core: pure red mask over every glyph, weight breathes slowly. Applied last, so it owns the text.
uniform float Offline;
// Thin white outline around every glyph: width in GUI pixels and the GUI scale used to convert it.
uniform float OutlineWidth;
uniform float PixelScale;
// Stage word swap: a left to right wipe with a white leading edge.
uniform vec2 WipeRange;
uniform float Wipe;
uniform float WipeFlash;

in vec2 uv;
in vec2 pos;

out vec4 fragColor;

vec3 rainbow(float hueDegrees) {
    float h = hueDegrees / 360.0;
    float r = 0.5 + 0.62 * cos(6.2831853 * (h + 0.0));
    float g = 0.5 + 0.62 * cos(6.2831853 * (h + 0.3333));
    float b = 0.5 + 0.62 * cos(6.2831853 * (h + 0.6667));
    return clamp(vec3(r, g, b), 0.0, 1.0);
}

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// A wide, smooth white band travelling along x. Constant width in GUI pixels (no pow of sine), so it
// never aliases into blinking: the previous narrow sin^24 peaks jumped several pixels per frame and read
// as a stutter.
float lightBand(float x, float t, float speedPx, float wavelengthPx, float corePx, float tailPx) {
    float phase = fract((x - t * speedPx) / wavelengthPx);
    float distToBand = min(phase, 1.0 - phase) * wavelengthPx;
    return 1.0 - smoothstep(corePx, tailPx, distToBand);
}

// Cheap 2D value noise: smooth, organic, and it never repeats in a straight line, so the colour flow
// drifts randomly instead of sliding left to right.
float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// Warning strobe rhythm: two quick flashes, then a long dark-ish gap (da-DA ... pause). A plain square
// blink has no tension; the double beat reads as an alarm and the pause keeps it from being a strobe.
float warningBeat(float t) {
    float p = fract(t * 0.8);                      // 1.25 s cycle
    float first = smoothstep(0.000, 0.018, p) * (1.0 - smoothstep(0.120, 0.165, p));
    float second = smoothstep(0.220, 0.238, p) * (1.0 - smoothstep(0.330, 0.395, p));
    return max(first, second);
}

// Supersonic look. Below the ceiling: the two base colours (white and the HUD accent blue) breathe slowly
// between each other while a fast white light band sweeps across the HUD. Near the ceiling it hands over
// to a red / white warning strobe.
// Black and white grade used by the border dash; 0 leaves the colour untouched.
vec3 warpGrade(vec3 c) {
    float g = dot(c, vec3(0.299, 0.587, 0.114));
    g = clamp(g * 1.12 + 0.02, 0.0, 1.0);
    return mix(c, vec3(g), clamp(Warp, 0.0, 1.0));
}

// OVERHEAT: the whole readout is pulled into one red-orange alarm colour.
vec3 overheatTint(vec3 c) {
    return mix(c, vec3(1.0, 0.55, 0.06), clamp(Heat, 0.0, 1.0));
}

float overheatAlpha(float a) {
    return a * mix(1.0, clamp(HeatAlpha, 0.0, 1.0), clamp(Heat, 0.0, 1.0));
}

vec3 superTint(vec3 color, float t, float sd, vec2 grad) {
    float flowWeight = clamp(SuperFlow, 0.0, 1.0);
    float warm = clamp(Redness, 0.0, 1.0);
    // The red warning is a HUD wide warning level, so it also applies to elements that opt out of the blue
    // supersonic flow (brake, vertical speed, charge status). Those pass SuperFlow = 0 but keep Redness.
    if (flowWeight < 0.001 && warm < 0.001) {
        return color;
    }

    // LAYER 1: one complete supersonic flow. The cycle is deep blue -> grey blue -> pale blue -> white and
    // back, all as a single travelling band. The phase is integrated by the renderer (FlowPhase, in turns)
    // and sped up with airspeed, so the flow accelerates without ever jumping. A noise warp bends the bands
    // so they read as light moving over the glyphs rather than a printed gradient.
    vec3 deepBlue = vec3(0.14, 0.36, 0.68);
    vec3 greyBlue = vec3(0.42, 0.56, 0.70);
    vec3 paleBlue = vec3(0.78, 0.93, 1.00);
    float tp = FlowPhase;
    float warp = vnoise(vec2(pos.x * 0.035 - tp * 2.26, pos.y * 0.020 + tp * 0.52)) * 30.0;
    float band = fract((pos.x + pos.y * 0.30 + warp) / 150.0 - tp);
    // White inside the flow fades away as the warning takes over, so the only whites in the red band are
    // the linked beat flashes below.
    vec3 whiteTone = mix(vec3(1.0), paleBlue, smoothstep(0.05, 0.45, warm));
    vec3 flow;
    if (band < 0.25) {
        flow = mix(deepBlue, greyBlue, smoothstep(0.02, 0.24, band));
    } else if (band < 0.50) {
        flow = mix(greyBlue, paleBlue, smoothstep(0.27, 0.49, band));
    } else if (band < 0.75) {
        flow = mix(paleBlue, whiteTone, smoothstep(0.52, 0.74, band));
    } else {
        flow = mix(whiteTone, deepBlue, smoothstep(0.78, 0.99, band));
    }
    // Fine grain: keeps the flats from looking like a soft print.
    flow *= 0.90 + 0.16 * vnoise(vec2(pos.x * 0.22, pos.y * 0.26) + vec2(tp * 1.91, -tp * 0.96));

    // LAYER 2: red warning strobe. The dark phase is not a flat red - it carries a fast grain and a
    // rolling scanline, so it reads as a live panel driven hard. One 1.25 s cycle is ordered strictly:
    // two white flashes at the start (0.00..0.165 and 0.22..0.395), then quiet, then the white sweep
    // (0.55..0.86). The sweep is completely gone before the next cycle's first flash, so the flash can
    // never start on top of it.
    float beatCycle = fract(t * 0.8);
    float beat = warningBeat(t);
    float warnGrain = vnoise(vec2(pos.x * 0.34, pos.y * 0.20) + vec2(t * 11.0, t * 4.0));
    float scan = 0.90 + 0.10 * sin(pos.y * 1.15 - t * 46.0);
    vec3 redPhase = vec3(1.00, 0.15, 0.06) * (0.70 + 0.30 * warnGrain) * scan;
    float sweepPhase = clamp((beatCycle - 0.50) / 0.45, 0.0, 1.0);
    // Travel the whole screen, not just the left column: the HUD sits around GUI x 250..600 and the sweep
    // has to cross every element, including the stick indicator and the altitude block on the right.
    float sweepHead = mix(-160.0, 960.0, sweepPhase);
    float sweepWindow = smoothstep(0.50, 0.55, beatCycle) * (1.0 - smoothstep(0.91, 0.95, beatCycle));
    float sweep = (1.0 - smoothstep(14.0, 140.0, abs(pos.x - sweepHead))) * sweepWindow;
    vec3 warn = mix(redPhase, vec3(1.0), beat);
    warn = mix(warn, vec3(1.0), sweep * 0.60 * smoothstep(0.05, 0.60, warm));

    // The flow fades into the strobe across almost the whole red band, so the hand over walks instead of
    // snapping. The crossover is short enough that the two never mix into magenta.
    // Weight: the blue flow fades in with SuperFlow, while the red warning reaches full strength on its own
    // so elements that skip the flow still get the warning level.
    float weight = max(flowWeight, smoothstep(0.05, 0.60, warm));
    color = mix(color, mix(flow, warn, smoothstep(0.05, 0.80, warm)), 0.96 * weight);
    return color;
}

// Symmetric wipe: Wipe = 1 shows the whole run, smaller values keep only a band around the centre,
// so the word closes in from both sides (or opens out from the middle when Wipe grows).
float wipeMask(float x, out float edgeGlow) {
    edgeGlow = 0.0;
    float span = max(WipeRange.y - WipeRange.x, 1.0);
    float tx = clamp((x - WipeRange.x) / span, 0.0, 1.0);
    float halfBand = clamp(Wipe, 0.0, 1.0) * 0.5;
    float d = abs(tx - 0.5);
    edgeGlow = exp(-abs(d - halfBand) * 18.0) * WipeFlash;
    return step(d, halfBand);
}

// OVERDRIVE: a slow random gate. Most of the time it is quiet, then a burst tears the whole HUD apart
// for a fraction of a second. One coherent burst reads as a real fault; constant noise reads as mush.
float glitchBurst(float t) {
    return smoothstep(0.54, 0.86, vnoise(vec2(t * 1.9, 7.1)));
}

// OVERDRIVE tearing: thin horizontal slices pulled sideways. Each slice keeps a constant offset for a
// few frames, so the readout visibly breaks apart instead of shimmering. Returns a GUI pixel offset.
// Offsets stay tiny between bursts: these glyph strokes are only two or three pixels wide, so a large
// shift outside a burst would just thin the text out and make the whole HUD look dim.
float glitchSlicePx(vec2 p, float t, float burst) {
    float bandH = 13.0;
    float wobble = sin(p.x * 0.019 + t * 1.9) * 3.5;   // the cuts drift slowly across the word
    float bi = floor((p.y + wobble) / bandH);
    float tick = floor(t * 9.0);
    float on = step(0.86 - 0.56 * burst, hash21(vec2(bi, tick)));
    float amp = hash21(vec2(bi + 19.0, tick)) - 0.5;
    // Now and then a single slice is ripped much further out: that is the hit the eye catches.
    float big = step(0.975, hash21(vec2(bi + 7.0, tick)));
    return on * amp * (3.0 + burst * (8.0 + big * 10.0));
}

// OVERDRIVE look shared by every text element: hot pixels, tape style dropouts, a white-hot flash frame
// now and then and an irregular flicker. Colour and alpha only; the tearing is a uv displacement in
// main() and the channel split is done with coverage samples.
vec3 overdriveGlitch(vec3 color, inout float alpha, float cov, float burst) {
    float overW = clamp(OverGlitch, 0.0, 1.0);
    if (overW < 0.001) {
        return color;
    }
    // White-hot base: the glitch licks at the text instead of eating it, so it stays readable.
    color = mix(color, vec3(1.0), overW * (0.16 + 0.14 * burst));
    // Fine 12x4 GUI px cells. Small enough to read as broken bits, not as pasted rectangles.
    vec2 cell = floor(pos.xy / vec2(12.0, 4.0));
    float tick = floor(FlowTime * 16.0);
    float cn = hash21(cell + tick * 0.41);
    if (cn > 0.970) {
        alpha *= 1.0 - 0.75 * overW * (0.15 + 0.85 * burst);   // tape dropout
    } else if (cn > 0.84) {
        color = mix(color, vec3(1.0), 0.55 * overW * cov);     // hot pixel cluster
    }
    // Fast irregular flicker, but never dark enough to lose the number.
    float flick = 0.88 + 0.12 * step(0.30, hash21(vec2(floor(FlowTime * 31.0), 9.3)));
    alpha *= mix(1.0, flick, overW);
    // A white-hot frame during a burst: the readout loses sync for an instant.
    float flash = step(0.90, hash21(vec2(floor(FlowTime * 23.0), 4.7))) * burst;
    color = mix(color, vec3(1.0), flash * overW * 0.60);
    return color;
}

// 4x4 sub sampled coverage: sixteen tight thresholded samples averaged, i.e. true area coverage.
float coverageAt(vec2 uvBase) {
    vec2 uvStepX = dFdx(uv);
    vec2 uvStepY = dFdy(uv);
    float sdCenter = texture(Sampler0, uvBase).a;
    float aa = max(fwidth(sdCenter), 1.0e-5) * 0.25;
    float acc = 0.0;
    for (int i = 0; i < 4; i++) {
        for (int j = 0; j < 4; j++) {
            vec2 offset = (vec2(float(i), float(j)) + 0.5) * 0.25 - 0.5;
            float sampleDistance = texture(Sampler0, uvBase + offset.x * uvStepX + offset.y * uvStepY).a;
            acc += clamp((sampleDistance - 0.5) / aa + 0.5, 0.0, 1.0);
        }
    }
    return acc * (1.0 / 16.0);
}

void main() {
    float mode = floor(EffectMode + 0.5);
    float seed = EffectSeed;
    float t = FlowTime + seed * 0.37;
    float sdCenter = texture(Sampler0, uv).a;
    // Thin white stroke: one smooth band just outside the glyph edge, always pure white.
    float outlineUnits = OutlineWidth * max(PixelScale, 1.0) * max(fwidth(sdCenter), 1.0e-6);
    float outlineMask = 0.0;
    if (OutlineWidth > 0.001 && sdCenter > 0.5) {
        outlineMask = 1.0 - smoothstep(outlineUnits * 0.45, outlineUnits, sdCenter - 0.5);
    }

    float stageL = clamp(StageLevel, 0.0, 4.0);
    float stageW2 = max(0.0, 1.0 - abs(stageL - 2.0));
    float stageW3 = max(0.0, 1.0 - abs(stageL - 3.0));
    float stageW4 = max(0.0, 1.0 - abs(stageL - 4.0));
    vec2 uvWarp = uv;
    if (StageEnabled > 0.5) {
        if (StagePulse > 0.001) {
            float shake = clamp(StagePulse, 0.0, 1.0);
            float stepTime = floor(FlowTime * 72.0);
            float shakeX = hash21(vec2(stepTime, 7.0)) - 0.5;
            float shakeY = hash21(vec2(stepTime, 13.0)) - 0.5;
            uvWarp += vec2(shakeX, shakeY) * (0.018 * shake);
        }
        // PUSH: high frequency, low amplitude jitter (the glyph itself must stay readable).
        float jitterStep = floor(FlowTime * 88.0);
        float jitterX = hash21(vec2(jitterStep, 3.0)) - 0.5;
        float jitterY = hash21(vec2(jitterStep, 9.0)) - 0.5;
        uvWarp += vec2(jitterX, jitterY) * (0.0024 * stageW2);
        // LIMIT: no distortion at all any more - it signals itself with a fast flicker instead.
        // OVERDRIVE tearing is handled below, for every element and not only the stage word.
    }
    float overW = clamp(OverGlitch, 0.0, 1.0);
    // 0 when the HUD is clean, 1 during a fault burst. Everything OVERDRIVE does is scaled by this, so
    // the readout stays readable between bursts and the burst itself is unmistakable.
    float burst = glitchBurst(FlowTime);
    // uv shift per GUI pixel along x: lets every offset below be written in GUI pixels and land the
    // same size in the game and in the browser preview (which render at different framebuffer scales).
    float uvPerGuiPx = dFdx(uv).x / max(dFdx(pos.x), 1.0e-4);
    // OVERDRIVE: sliced tearing, applied to every text element so the whole readout breaks up at once.
    if (overW > 0.001) {
        float sliceGain = overW * (0.10 + 0.90 * burst);
        uvWarp.x += glitchSlicePx(pos, FlowTime, burst) * sliceGain * uvPerGuiPx;
    }
    if (abs(mode - 2.0) < 0.5) {
        // Liquid wobble: shift the sampling position horizontally with a travelling sine.
        uvWarp.x += sin(pos.y * 0.22 + FlowTime * 3.0 + seed) * 0.0016;
    }
    float coverage = coverageAt(uvWarp);

    // OVERDRIVE: the channels come apart along x. Sampled once here and reused by both colour paths;
    // only the part that sticks out past the body is tinted, so the fill keeps its own brightness.
    float fringeR = 0.0;
    float fringeB = 0.0;
    if (overW > 0.001) {
        float chromaPx = (0.6 + 1.0 * burst) * overW * (1.0 + 2.0 * clamp(StagePulse, 0.0, 1.0));
        vec2 uvStep = vec2(uvPerGuiPx * chromaPx, 0.0);
        fringeR = max(coverageAt(uvWarp + uvStep) - coverage, 0.0);
        fringeB = max(coverageAt(uvWarp - uvStep) - coverage, 0.0);
    }

    // Stage driven art text: white-blue flow (hover/cruise), flame flow (push), burning + sparks (limit),
    // white hot glitch (overdrive). Weights blend the stages so any transition stays silky, and the outward
    // layers live in the padded part of the glyph quads.
    if (StageEnabled > 0.5) {
        float L = stageL;
        float w0 = max(0.0, 1.0 - abs(L - 0.0));
        float w1 = max(0.0, 1.0 - abs(L - 1.0));
        float w2 = max(0.0, 1.0 - abs(L - 2.0));
        float w3 = stageW3;
        float w4 = stageW4;
        float wsum = max(0.0001, w0 + w1 + w2 + w3 + w4);
        float softFactor = 1.0 - 0.55 * clamp(StageSoft, 0.0, 1.0);

        // Palette: white to light blue only. No stage ever leaves this hue band, stages differ by
        // how much blue they carry and by brightness - never by hue.
        float flowHover = 0.5 + 0.5 * sin(pos.x * 0.030);
        float flowCruise = 0.5 + 0.5 * sin(pos.x * 0.052);
        // Uniform tint per stage (no gradient inside the word), so the four steps are read at a glance:
        // HOVER clearly blue, then lighter and lighter until LIMIT is near white.
        float tintPulse = 0.94 + 0.06 * sin(FlowTime * 1.2);
        vec3 tintBlue = vec3(0.24, 0.58, 1.00);
        vec3 hoverBase = mix(vec3(1.0), tintBlue, 0.95 * tintPulse);
        vec3 cruiseBase = mix(vec3(1.0), tintBlue, 0.70 * tintPulse);
        vec3 pushBase = mix(vec3(1.0), tintBlue, 0.46 * tintPulse);
        vec3 limitBase = pushBase;   // LIMIT shares the PUSH look; only the red warning tells them apart
        vec3 overBase = vec3(1.00);
        vec3 stageColor = (w0 * hoverBase + w1 * cruiseBase + w2 * pushBase + w3 * limitBase + w4 * overBase) / wsum;

        // No fibres, no flowing light: every stage except OVERDRIVE is a still colour.

        float rimWidth = (0.060 + 0.045 * L) * (1.0 - 0.30 * clamp(StageSoft, 0.0, 1.0));
        float rim = 1.0 - smoothstep(0.0, rimWidth, abs(sdCenter - 0.5));
        vec3 stageRgb = mix(stageColor, vec3(1.0), rim * (0.16 + 0.12 * L));
        stageRgb *= 1.0 + 0.06 * L;
        float stageAlpha = coverage;

        // LIMIT: fast flicker, the only motion this stage is allowed.
        float limitShare = clamp(w3 / wsum, 0.0, 1.0);
        float limitFlicker = 0.68 + 0.32 * step(0.5, fract(FlowTime * 7.5));
        stageAlpha *= mix(1.0, limitFlicker, limitShare * 0.85);

        // Soft static halo outside the glyphs: only a quiet blue breath, no sparks and no sweeps.
        float outside = clamp((sdCenter - 0.10) / 0.40, 0.0, 1.0);
        float glowHover = outside * (w0 * 0.45 + w1 * 0.40) / wsum;
        float haloAlpha = glowHover * 0.22;
        vec3 haloRgb = vec3(0.58, 0.80, 1.00);
        float innerAlpha = stageAlpha;
        float combinedAlpha = max(innerAlpha, haloAlpha);
        stageRgb = mix(stageRgb, haloRgb, clamp(haloAlpha / max(combinedAlpha, 0.0001), 0.0, 1.0));
        stageAlpha = combinedAlpha;

        // OVERDRIVE: white hot body with split channels on top of it. The slicing already happened in
        // uvWarp, so this only has to colour the fringe.
        float overWeight = clamp(w4 / wsum, 0.0, 1.0);
        if (overWeight > 0.001) {
            stageRgb = mix(stageRgb, vec3(1.0, 0.30, 0.24), fringeR * overWeight * 0.90);
            stageRgb = mix(stageRgb, vec3(0.30, 0.62, 1.0), fringeB * overWeight * 0.90);
            stageAlpha = max(stageAlpha, max(fringeR, fringeB) * overWeight * 0.90);
        }

        // Transition: CPU only raises StagePulse when climbing into OVERDRIVE, so nothing else ever strobes.
        float pulse = clamp(StagePulse, 0.0, 1.0);
        if (pulse > 0.001) {
            float strobe = step(0.45, fract(FlowTime * 62.0));
            float punch = pulse * pulse;
            stageRgb = mix(stageRgb, vec3(1.0), pulse * 0.95 + punch * 0.30);
            stageAlpha *= 1.0 - punch * 0.60 * strobe;
            stageAlpha = max(stageAlpha, (pulse * 0.9 + punch * 0.4) * coverage);
            float covX = coverageAt(uvWarp + vec2(uvPerGuiPx * (1.5 + 3.5 * punch), 0.0));
            stageRgb = mix(stageRgb, vec3(0.75, 0.88, 1.0), covX * pulse * 0.45);
        }

        stageAlpha = clamp(stageAlpha, 0.0, 1.0) * BaseColor.a;
        if (stageAlpha < 0.002) {
            discard;
        }
        float stageEdge;
        float stageMask = wipeMask(pos.x, stageEdge);
        stageRgb = superTint(stageRgb, FlowTime, sdCenter, vec2(dFdx(sdCenter), dFdy(sdCenter)));
        stageRgb = mix(stageRgb, vec3(1.0, 0.18, 0.10), clamp(Redness, 0.0, 1.0) * 0.85 * (1.0 - SuperFlow));
        stageRgb = overdriveGlitch(stageRgb, stageAlpha, coverage, burst);
        stageRgb = mix(stageRgb, vec3(1.0), stageEdge);
        stageAlpha *= stageMask;
        if (stageAlpha < 0.002) {
            discard;
        }
        stageRgb = warpGrade(stageRgb);
        stageRgb = overheatTint(stageRgb);
        stageAlpha = overheatAlpha(stageAlpha);
        float offStage = clamp(Offline, 0.0, 1.0);
        float offStageOn = step(0.001, offStage);
        stageRgb = mix(stageRgb, vec3(1.0, 0.03, 0.02), offStageOn);
        stageAlpha *= mix(1.0, offStage, offStageOn);
        fragColor = vec4(stageRgb, stageAlpha);
        return;
    }

    float hue = pos.x * 0.9 + pos.y * 0.35 + FlowTime * 60.0;
    vec3 color = mix(BaseColor.rgb, rainbow(hue), FlowAmount);
    float alpha = coverage;

    if (abs(mode - 1.0) < 0.5) {
        // Hue cycling with a breathing brightness.
        color = rainbow(pos.x * 0.8 + t * 120.0 + seed * 24.0);
        alpha *= 0.75 + 0.25 * sin(t * 2.4);
    } else if (abs(mode - 3.0) < 0.5) {
        // A bright wave travelling vertically through the stroke.
        float wave = 0.5 + 0.5 * sin(pos.y * 0.055 - t * 5.0);
        color = mix(color, vec3(1.0), 0.30 * wave);
        alpha *= 0.40 + 0.60 * wave;
    } else if (abs(mode - 4.0) < 0.5) {
        // Outline glow breathing from the distance field itself.
        float rim = 1.0 - smoothstep(0.0, 0.11, abs(sdCenter - 0.5));
        color = mix(color, vec3(1.0), rim * 0.85);
        alpha *= 0.65 + 0.35 * sin(t * 3.0);
    } else if (abs(mode - 5.0) < 0.5) {
        // Horizontal scanlines travelling down the glyph.
        float stripe = 0.5 + 0.5 * sin(pos.y * 0.95 - t * 9.0);
        float line = smoothstep(0.15, 0.85, stripe);
        alpha *= 0.30 + 0.70 * line;
        color *= 0.65 + 0.35 * line;
    } else if (abs(mode - 6.0) < 0.5) {
        // Pixel dissolve cycling through the glyph.
        float n = hash21(floor(pos.xy * 0.45) + seed * 13.0);
        float cut = fract(t * 0.22);
        alpha *= smoothstep(cut - 0.10, cut + 0.02, n);
    } else if (abs(mode - 7.0) < 0.5) {
        // White light running along the outline from bottom to top.
        float rim = 1.0 - smoothstep(0.0, 0.09, abs(sdCenter - 0.5));
        float p = fract(pos.y * 0.0075 - t * 0.55);
        float band = smoothstep(0.0, 0.03, p) * (1.0 - smoothstep(0.05, 0.13, p));
        color = mix(color, vec3(1.0), rim * band);
    } else if (abs(mode - 8.0) < 0.5) {
        // Diagonal white band sweeping across the glyph fill.
        float p = fract((pos.x + pos.y) * 0.0060 - t * 0.65);
        float band = smoothstep(0.40, 0.47, p) * (1.0 - smoothstep(0.47, 0.55, p));
        color = mix(color, vec3(1.0), band * 0.95);
    } else if (abs(mode - 9.0) < 0.5) {
        // Interlace shutter at high frequency.
        float stripe = 0.5 + 0.5 * sin(pos.y * 1.7 - t * 14.0);
        alpha *= 0.20 + 0.80 * step(0.5, stripe);
    } else if (abs(mode - 10.0) < 0.5) {
        // Chromatic aberration: coverage sampled left and right of the centre.
        float covLeft = coverageAt(uvWarp + vec2(0.0022, 0.0));
        float covRight = coverageAt(uvWarp - vec2(0.0022, 0.0));
        float spread = max(coverage, max(covLeft, covRight));
        color = clamp(vec3(covLeft, coverage, covRight) * 1.15, 0.0, 1.0);
        color = mix(color, rainbow(pos.x * 1.5 + t * 90.0), 0.35);
        alpha = spread;
    }

    if (abs(mode) < 0.5) {
        // Default behaviour: the prismatic flow and marquees used by the real HUD numbers.
        float phase = fract(pos.x / FlowScale - FlowTime * 0.55);
        float band = smoothstep(0.44, 0.5, phase) * (1.0 - smoothstep(0.5, 0.56, phase));
        color = mix(color, vec3(1.0), band * MarqueeAmount);
        float rim = 1.0 - smoothstep(0.0, 0.07, abs(sdCenter - 0.5));
        float rimPhase = fract((pos.x + pos.y * 0.35) / FlowScale - FlowTime * 0.9);
        float rimSweep = smoothstep(0.0, 0.04, rimPhase) * (1.0 - smoothstep(0.08, 0.14, rimPhase));
        color = mix(color, vec3(1.0), rim * rimSweep * RimAmount);
    }

    float plainEdge;
    float plainMask = wipeMask(pos.x, plainEdge);
    color = superTint(color, FlowTime, sdCenter, vec2(dFdx(sdCenter), dFdy(sdCenter)));
    color = mix(color, vec3(1.0, 0.18, 0.10), clamp(Redness, 0.0, 1.0) * 0.85 * (1.0 - SuperFlow));
    // Red band alarm is HUD wide: the flow-carrying readouts get the beats from the flow, everything that
    // opts out of the flow (status words, chips, idle chrome) still has to blink with the same rhythm.
    float redWarn = clamp(Redness, 0.0, 1.0) * (1.0 - clamp(SuperFlow, 0.0, 1.0));
    if (redWarn > 0.001) {
        color = mix(color, vec3(1.0), warningBeat(FlowTime) * 0.90 * redWarn);
    }
    color = mix(color, vec3(1.0), outlineMask);
    alpha = max(alpha, outlineMask);
    // OVERDRIVE: split channels, so the whole readout breaks up and not just the stage word.
    if (overW > 0.001) {
        color = mix(color, vec3(1.0, 0.30, 0.24), fringeR * overW * 0.90);
        color = mix(color, vec3(0.30, 0.62, 1.0), fringeB * overW * 0.90);
        alpha = max(alpha, max(fringeR, fringeB) * overW * 0.90);
    }
    color = overdriveGlitch(color, alpha, coverage, burst);
    color = mix(color, vec3(1.0), plainEdge);
    alpha *= plainMask;
    alpha = clamp(alpha, 0.0, 1.0) * BaseColor.a;
    if (alpha < 0.002) {
        discard;
    }
    color = warpGrade(color);
    color = overheatTint(color);
    alpha = overheatAlpha(alpha);
    // OFFLINE: the whole readout goes red and breathes. Last, so it wins over the heat tint and over the red
    // band's white beats - a dead core has to read as one unmistakable state.
    float offText = clamp(Offline, 0.0, 1.0);
    float offOn = step(0.001, offText);
    color = mix(color, vec3(1.0, 0.03, 0.02), offOn);
    alpha *= mix(1.0, offText, offOn);
    fragColor = vec4(color, alpha);
}
