#version 150

// Stick indicator for the HUD. One analytic distance field draws the whole thing: the indicator outline
// (diamond or circle), a small round marquee light with a trail running around that outline, and a dot
// that sits where the control stick is pushed. It eats the same frame wide effects as the rest of the HUD
// (supersonic palette, red warning strobe, overdrive glitch), so it never looks like a foreign sticker.

uniform vec2 Center;
uniform vec2 HalfSize;      // half width / half height of the indicator, GUI px
uniform vec4 Color;         // outline colour, alpha is its strength
uniform vec4 RingColor;     // marquee light colour
uniform float Thickness;    // outline thickness, GUI px
uniform float Phase;        // marquee phase in turns, integrated by the renderer so speed changes never jump
uniform float Round;        // 0 = diamond, 1 = circle
uniform vec2 Stick;         // -1..1 stick position: x = roll, y = pitch (up is positive)
uniform float DotSize;      // stick dot radius, GUI px
uniform float Progress;     // 0 hidden, 1 fully working
uniform vec2 Slide;         // frame shake, GUI px
uniform float SuperFlow;
// BORDER DASH: >0 grades the indicator to black and white.
uniform float Warp;    // supersonic palette weight
uniform float Redness;      // red warning weight
uniform float OverGlitch;   // overdrive glitch weight
// OVERHEAT alarm: red-orange tint + the shared 9 Hz strobe.
uniform float Heat;
uniform float HeatAlpha;
uniform float Time;
uniform float Offline; // dead core: 0 alive, breathing red weight when OFFLINE

in vec2 local;

out vec4 fragColor;

const vec3 ACCENT_BLUE = vec3(0.498, 0.788, 1.000);
const vec3 WARN_RED = vec3(1.000, 0.150, 0.060);
const float TAU = 6.2831853;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// Wide white band travelling along x, same shape the text shader uses for its sheen.
float lightBand(float x, float t, float speedPx, float wavelengthPx, float corePx, float tailPx) {
    float phase = fract((x - t * speedPx) / wavelengthPx);
    float distToBand = min(phase, 1.0 - phase) * wavelengthPx;
    return 1.0 - smoothstep(corePx, tailPx, distToBand);
}

// Two quick flashes with a pause: the same alarm rhythm the numbers use near the ceiling.
float warningBeat(float t) {
    float p = fract(t * 0.8);
    float first = smoothstep(0.000, 0.018, p) * (1.0 - smoothstep(0.120, 0.165, p));
    float second = smoothstep(0.220, 0.238, p) * (1.0 - smoothstep(0.330, 0.395, p));
    return max(first, second);
}

float diamondDistance(vec2 p, vec2 extent) {
    float hx = max(extent.x, 1.0e-3);
    float hy = max(extent.y, 1.0e-3);
    // L1 diamond, converted back to GUI pixels so the outline keeps a constant width.
    return (abs(p.x) / hx + abs(p.y) / hy - 1.0) * (hx * hy) / sqrt(hx * hx + hy * hy);
}

// Perimeter parameter of the diamond, 0..4 clockwise from the bottom vertex, equal speed on every edge.
float diamondPerimeter(vec2 q) {
    if (q.x >= 0.0) {
        return q.y >= 0.0 ? q.x : 2.0 - q.x;
    }
    return q.y >= 0.0 ? 3.0 + q.y : 2.0 - q.x;
}

void main() {
    float progress = clamp(Progress, 0.0, 1.0);
    if (progress <= 0.001) {
        discard;
    }
    vec2 shaken = local - Slide;
    float hx = max(HalfSize.x, 1.0e-3);
    float hy = max(HalfSize.y, 1.0e-3);
    float thickness = max(Thickness, 0.6);
    bool roundShape = Round > 0.5;

    // Overdrive tearing: thin horizontal slices get dropped, the same idea as the text glitch expressed as
    // a dropout mask so the outline itself never turns into mush.
    float glitch = clamp(OverGlitch, 0.0, 1.0);
    float sliceOn = 1.0;
    if (glitch > 0.001) {
        float bandH = 9.0;
        float bi = floor((Center.y + shaken.y + 200.0) / bandH);
        float tick = floor(Time * 11.0);
        float burst = smoothstep(0.55, 0.85, hash21(vec2(floor(Time * 1.7), 5.0)));
        float keep = hash21(vec2(bi, tick));
        sliceOn = mix(1.0, step(0.16 + 0.30 * (1.0 - burst), keep), glitch);
    }

    // Shape, marquee head position and the distance along the outline behind that head.
    float d;
    float perimeter;
    vec2 headPos;
    float behind;
    if (roundShape) {
        float radius0 = min(hx, hy);
        d = length(shaken) - radius0;
        perimeter = TAU * radius0;
        float angle = atan(shaken.y, shaken.x) / TAU + 0.5;         // 0..1, increasing = clockwise on screen
        float head01 = fract(Phase);
        behind = fract(head01 - angle) * perimeter;
        // The head position has to use the SAME angle mapping as the trail. Forgetting the -0.5 offset put
        // the light point half a turn away from its own trail, which looked like two marquee dots.
        float headAngle = (head01 - 0.5) * TAU;
        headPos = vec2(cos(headAngle), sin(headAngle)) * radius0;
    } else {
        d = diamondDistance(shaken, HalfSize);
        perimeter = 4.0 * sqrt(hx * hx + hy * hy);
        // Take the perimeter parameter from the pixel's perpendicular FOOT on the diamond: the raw parameter
        // drifts with the distance from the edge, which would tilt the trail away from the outline.
        vec2 gradDir = vec2(sign(shaken.x) / hx, sign(shaken.y) / hy);
        gradDir = length(gradDir) > 1.0e-4 ? normalize(gradDir) : vec2(0.0, 1.0);
        vec2 foot = shaken - d * gradDir;
        float u01 = fract(diamondPerimeter(foot / vec2(hx, hy)) / 4.0);
        float head01 = fract(-Phase);                    // head runs towards smaller u
        behind = fract(u01 - head01) * perimeter;
        float headU = head01 * 4.0;
        float headSeg = floor(headU);
        float headT = headU - headSeg;
        vec2 segA;
        vec2 segB;
        if (headSeg < 0.5) {
            segA = vec2(0.0, hy);
            segB = vec2(hx, 0.0);
        } else if (headSeg < 1.5) {
            segA = vec2(hx, 0.0);
            segB = vec2(0.0, -hy);
        } else if (headSeg < 2.5) {
            segA = vec2(0.0, -hy);
            segB = vec2(-hx, 0.0);
        } else {
            segA = vec2(-hx, 0.0);
            segB = vec2(0.0, hy);
        }
        headPos = mix(segA, segB, headT);
    }

    float aa = max(fwidth(d), 1.0e-4) * 0.5;
    float outline = 1.0 - smoothstep(thickness * 0.5 - aa, thickness * 0.5 + aa, abs(d));

    // Marquee: ONE round light point orbiting clockwise, with a comet trail behind it. The head is a plain
    // Euclidean circle in screen space, so it stays round wherever it is on the outline.
    float headDist = length(shaken - headPos);
    float radius = max(thickness * 1.55, 1.9);
    float point = 1.0 - smoothstep(radius * 0.70, radius * 1.15, headDist);
    float halo = 1.0 - smoothstep(radius * 1.1, radius * 2.8, headDist);
    float trailFade = pow(clamp(1.0 - behind / 32.0, 0.0, 1.0), 1.4);
    float trailBand = 1.0 - smoothstep(thickness * 0.8, thickness * 2.2, abs(d));
    float trail = trailFade * trailBand;

    // Stick dot: the point the control column is actually pushed to, inside the indicator.
    vec2 dotPos = vec2(Stick.x * hx * 0.52, -Stick.y * hy * 0.52);
    float dotRadius = max(DotSize, 0.8);
    float dot = 1.0 - smoothstep(dotRadius * 0.72, dotRadius * 1.28, length(shaken - dotPos));
    float restRing = 1.0 - smoothstep(dotRadius * 0.20, dotRadius * 0.55, length(shaken));

    // Frame wide effects, in the same order and with the same palette as the text shader.
    vec3 base = Color.rgb;
    vec3 ring = RingColor.rgb;
    float flow = clamp(SuperFlow, 0.0, 1.0);
    float warm = clamp(Redness, 0.0, 1.0);
    if (flow > 0.001) {
        float breath = smoothstep(0.22, 0.78, 0.5 + 0.5 * sin(Time * 1.95));
        vec3 palette = mix(vec3(1.0), ACCENT_BLUE, breath);
        float grain = hash21(vec2(floor(Time * 24.0), floor(Center.x)));
        vec3 warn = mix(WARN_RED * (0.70 + 0.30 * grain), vec3(1.0), warningBeat(Time));
        vec3 tintColor = mix(palette, warn, smoothstep(0.05, 0.80, warm));
        base = mix(base, tintColor, 0.96 * flow);
        ring = mix(ring, mix(vec3(1.0), tintColor, 0.55), 0.70 * flow);
        float sheen = lightBand(Center.x + shaken.x, Time, 1750.0, 1500.0, 12.0, 105.0);
        base = mix(base, vec3(1.0), sheen * 0.95 * flow);
    }
    if (glitch > 0.001) {
        float flicker = hash21(vec2(floor(Time * 30.0), 11.0));
        base = mix(base, vec3(1.0), glitch * (0.18 + 0.22 * flicker));
        ring = mix(ring, vec3(1.0, 0.45, 0.35), glitch * 0.35);
    }
    // Red warning sweep: the same timeline the text uses (sweep at 0.55..0.90 of the 1.25 s beat cycle),
    // so the indicator lights up together with every other element instead of staying dark.
    if (warm > 0.001) {
        float beatCycle = fract(Time * 0.8);
        float sweepPhase = clamp((beatCycle - 0.50) / 0.45, 0.0, 1.0);
        float sweepHead = mix(-160.0, 960.0, sweepPhase);
        float sweepWindow = smoothstep(0.50, 0.55, beatCycle) * (1.0 - smoothstep(0.91, 0.95, beatCycle));
        float sweep = (1.0 - smoothstep(14.0, 140.0, abs((Center.x + shaken.x) - sweepHead))) * sweepWindow;
        float sweepWhite = sweep * 0.60 * smoothstep(0.05, 0.60, warm);
        base = mix(base, vec3(1.0), sweepWhite);
        ring = mix(ring, vec3(1.0), sweepWhite);
        // The two warning beats hit the indicator as well, so the whole HUD flashes as one readout.
        float beatWhite = warningBeat(Time) * 0.85 * smoothstep(0.05, 0.60, warm);
        base = mix(base, vec3(1.0), beatWhite);
        ring = mix(ring, vec3(1.0), beatWhite);
        // Base red tint between the beats, so the indicator reads as part of the same red alarm
        // instead of only flashing white while everything else is red.
        float redTint = 0.85 * warm * (1.0 - clamp(sweepWhite + beatWhite, 0.0, 1.0) * 0.55);
        base = mix(base, WARN_RED, redTint);
        ring = mix(ring, WARN_RED, redTint);
    }

    vec3 color = base;
    float alpha = outline * Color.a;
    // The orbiting light point + its trail ride on the outline itself.
    color = mix(color, ring, clamp(max(point, trail), 0.0, 1.0));
    alpha = max(alpha, point * RingColor.a);
    alpha = max(alpha, trail * RingColor.a);
    alpha = max(alpha, halo * 0.25 * RingColor.a);
    // Dot fades in once the entrance is essentially done, so the indicator "starts working" afterwards.
    float working = smoothstep(0.55, 0.95, progress);
    float dotAlpha = dot * working;
    color = mix(color, mix(vec3(1.0), base, 0.35), dotAlpha);
    alpha = max(alpha, dotAlpha);
    alpha = max(alpha, restRing * outline * 0.35 * working);

    alpha *= mix(0.0, 1.0, clamp(progress * 1.25, 0.0, 1.0)) * sliceOn;
    if (alpha < 0.002) {
        discard;
    }
    float g = color.r * 0.299 + color.g * 0.587 + color.b * 0.114;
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
