#version 150

// Fuel gauge: a thin circular instrument with the remaining fuel drawn as an arc from 12 o'clock
// clockwise. Same frame wide effects as the rest of the HUD.

uniform vec2 Center;
uniform vec2 HalfSize;       // half width / height, GUI px
uniform vec4 Color;          // ring colour
uniform vec4 RingColor;      // fuel arc colour
uniform float Thickness;     // ring thickness, GUI px
uniform float ArcThickness;  // arc thickness, GUI px
uniform float Fill;          // 0..1 remaining fuel (liquid body)
uniform float ArcFill;       // 0..1 outer arc: the heat / temperature bar
uniform vec4 ArcColor;       // outer arc colour
uniform vec2 Slide;          // frame shake, GUI px
uniform float SuperFlow;
uniform float Redness;
uniform float OverGlitch;
uniform float Warp;
uniform float Heat;
uniform float HeatAlpha;
uniform float Time;
uniform float Offline; // dead core: 0 alive, breathing red weight when OFFLINE

in vec2 local;

out vec4 fragColor;

const float TAU = 6.28318530718;
const vec3 ACCENT_BLUE = vec3(0.498, 0.788, 1.000);
const vec3 WARN_RED = vec3(1.000, 0.150, 0.060);

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float lightBand(float x, float t, float speedPx, float wavelengthPx, float corePx, float tailPx) {
    float phase = fract((x - t * speedPx) / wavelengthPx);
    float distToBand = min(phase, 1.0 - phase) * wavelengthPx;
    return 1.0 - smoothstep(corePx, tailPx, distToBand);
}

float warningBeat(float t) {
    float p = fract(t * 0.8);
    float first = smoothstep(0.000, 0.018, p) * (1.0 - smoothstep(0.120, 0.165, p));
    float second = smoothstep(0.220, 0.238, p) * (1.0 - smoothstep(0.330, 0.395, p));
    return max(first, second);
}

void main() {
    vec2 p = local - Slide;
    float radius = max(4.0, min(HalfSize.x, HalfSize.y));
    float thick = max(0.6, Thickness);
    float arcThick = max(thick, ArcThickness);
    float d = length(p) - radius;
    float aa = max(fwidth(d), 0.6);

    // Thin ring outline.
    float ring = 1.0 - smoothstep(thick * 0.5 - aa, thick * 0.5 + aa, abs(d));

    // Fuel arc: 12 o'clock, clockwise, fraction of the tank. Sits on the ring band.
    float band = 1.0 - smoothstep(arcThick * 0.5 - aa, arcThick * 0.5 + aa, abs(d));
    float ang = atan(p.x, -p.y);                 // 0 at 12 o'clock, positive clockwise
    float fromTop = fract(ang / TAU);
    float arc = band * step(fromTop, clamp(ArcFill, 0.0, 1.0));

    // Fixed notch at 12 o'clock so the arc start is readable.
    float notch = (1.0 - smoothstep(thick * 0.5 - aa, thick * 0.5 + aa, abs(p.x)))
                * smoothstep(radius - 5.0, radius - 4.0, -p.y)
                * (1.0 - smoothstep(radius - 1.4, radius - 0.9, -p.y));

    // Fluid body: the remaining fuel pools INSIDE the ring and rises with Fill, with two slow waves on the
    // surface so the gauge reads as a liquid column instead of a flat bar. The surface line is a brighter
    // meniscus; the body darkens towards the bottom of the tank.
    float innerR = max(2.0, radius - arcThick * 0.5 - 1.4);
    float innerMask = 1.0 - smoothstep(innerR - aa, innerR + aa, length(p));
    float fillFrac = clamp(Fill, 0.0, 1.0);
    float surfaceY = innerR - 2.0 * innerR * fillFrac;
    float wave = sin(p.x * 0.135 + Time * 1.90) * 1.35 + sin(p.x * 0.048 - Time * 1.23) * 0.95;
    float surface = surfaceY + wave;
    float liquid = innerMask * smoothstep(-1.2, 1.2, p.y - surface);
    float surfaceLine = innerMask * (1.0 - smoothstep(0.0, 1.8, abs(p.y - surface))) * step(0.02, fillFrac);
    float liquidAlpha = liquid * (0.26 + 0.32 * surfaceLine) * RingColor.a;
    float depth = clamp((p.y - surface) / max(1.0, innerR * 2.0), 0.0, 1.0);
    vec3 liquidRgb = mix(RingColor.rgb, RingColor.rgb * 0.55, depth * 0.85);
    liquidRgb = mix(liquidRgb, vec3(1.0), surfaceLine * 0.72);

    float ringAlpha = ring * Color.a;
    float arcAlpha = max(arc, notch * 0.9) * ArcColor.a;
    float alpha = max(max(ringAlpha, arcAlpha), liquidAlpha);
    if (alpha < 0.002) {
        discard;
    }

    // Frame wide effects, same palette and order as the stick indicator / attitude indicator.
    vec3 ringRgb = Color.rgb;
    vec3 arcRgb = ArcColor.rgb;
    float flow = clamp(SuperFlow, 0.0, 1.0);
    float warm = clamp(Redness, 0.0, 1.0);
    if (flow > 0.001) {
        float breath = smoothstep(0.22, 0.78, 0.5 + 0.5 * sin(Time * 1.95));
        vec3 palette = mix(vec3(1.0), ACCENT_BLUE, breath);
        float grain = hash21(vec2(floor(Time * 24.0), floor(Center.x)));
        vec3 warn = mix(WARN_RED * (0.70 + 0.30 * grain), vec3(1.0), warningBeat(Time));
        vec3 tintColor = mix(palette, warn, smoothstep(0.05, 0.80, warm));
        float sheen = lightBand(Center.x + p.x, Time, 1750.0, 1500.0, 12.0, 105.0);
        ringRgb = mix(ringRgb, tintColor, 0.85 * flow);
        arcRgb = mix(arcRgb, tintColor, 0.55 * flow);
        arcRgb = mix(arcRgb, vec3(1.0), sheen * 0.90 * flow);
        liquidRgb = mix(liquidRgb, tintColor, 0.45 * flow);
    }
    if (warm > 0.001) {
        float beatCycle = fract(Time * 0.8);
        float sweepPhase = clamp((beatCycle - 0.50) / 0.45, 0.0, 1.0);
        float sweepHead = mix(-160.0, 960.0, sweepPhase);
        float sweepWindow = smoothstep(0.50, 0.55, beatCycle) * (1.0 - smoothstep(0.91, 0.95, beatCycle));
        float sweep = (1.0 - smoothstep(14.0, 140.0, abs((Center.x + p.x) - sweepHead))) * sweepWindow;
        float hot = clamp(sweep * 0.60 + warningBeat(Time) * 0.80, 0.0, 1.0) * smoothstep(0.05, 0.60, warm);
        ringRgb = mix(ringRgb, vec3(1.0), hot);
        arcRgb = mix(arcRgb, vec3(1.0), hot);
        float redWeight = 0.85 * warm * (1.0 - hot);
        ringRgb = mix(ringRgb, WARN_RED, redWeight);
        arcRgb = mix(arcRgb, WARN_RED, redWeight);
        liquidRgb = mix(liquidRgb, WARN_RED, redWeight);
    }
    if (OverGlitch > 0.001) {
        float slice = floor(p.y / 3.0);
        float h = hash21(vec2(slice, floor(Time * 26.0)));
        if (h > 1.0 - 0.32 * clamp(OverGlitch, 0.0, 1.0)) {
            discard;
        }
    }

    vec3 color = (ringRgb * ringAlpha + arcRgb * arcAlpha + liquidRgb * liquidAlpha) / max(alpha, 1.0e-4);
    float g = dot(color, vec3(0.299, 0.587, 0.114));
    g = clamp(g * 1.12 + 0.02, 0.0, 1.0);
    color = mix(color, vec3(g), clamp(Warp, 0.0, 1.0));
    color = mix(color, vec3(1.0, 0.55, 0.06), clamp(Heat, 0.0, 1.0));
    alpha *= mix(1.0, clamp(HeatAlpha, 0.0, 1.0), clamp(Heat, 0.0, 1.0));
    // Dead core: flat red blinking to transparent. Only the alpha blinks; the colour is one solid red, so
    // the readout cannot be mistaken for a tinted warning of the normal palette.
    float off = clamp(Offline, 0.0, 1.0);
    float offOn = step(0.001, off);
    color = mix(color, vec3(1.0, 0.03, 0.02), offOn);
    alpha *= mix(1.0, off, offOn);
    fragColor = vec4(color, clamp(alpha, 0.0, 1.0));
}
