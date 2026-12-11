#version 150

// Control panel instruments: one analytic distance field draw that can produce
//   * an annulus arc with a two colour gradient and an unfilled track,
//   * a ring of tick marks (repeating angular pattern inside the same band),
//   * the filled centre disc with a radial gradient and an inner stroke.
// One shader for all three keeps the panel antialiasing identical to the HUD and the MSDF text,
// and the small panel screen never has to upload a mesh per arc segment.

uniform vec2 Center;
uniform vec2 HalfSize;
uniform float Radius;
uniform float Thickness;
uniform float Fill;
uniform vec4 ColorA;
uniform vec4 ColorB;
uniform vec4 TrackColor;
uniform float Ticks;
uniform float TickWidth;
uniform vec4 TickColor;
uniform float DiscRadius;
uniform vec4 DiscColorA;
uniform vec4 DiscColorB;
uniform vec4 DiscStroke;
uniform float DiscStrokeWidth;
uniform float Time;

in vec2 local;

out vec4 fragColor;

const float TAU = 6.28318530718;
const float RAD_TO_DEG = 57.295779513;
const float PI = 3.14159265359;

void main() {
    vec2 p = local;
    float r = length(p);
    float aa = max(fwidth(r), 0.6);
    float edgeAA = max(aa, 0.75);

    float alpha = 0.0;
    vec3 color = vec3(0.0);

    // 12 o'clock is turn 0, clockwise grows to 1. Same convention as the HUD fuel gauge.
    float turn = fract(atan(p.x, -p.y) / TAU);
    float angularAA = edgeAA / max(Radius, 1.0) / TAU;

    float band = 0.0;
    if (Thickness > 0.01) {
        band = 1.0 - smoothstep(Thickness * 0.5 - edgeAA, Thickness * 0.5 + edgeAA, abs(r - Radius));
    }

    if (band > 0.002) {
        float fill = clamp(Fill, 0.0, 1.0);
        float arc = 0.0;
        if (fill > 0.999) {
            arc = 1.0;
        } else if (fill > 0.001) {
            arc = 1.0 - smoothstep(fill - angularAA, fill + angularAA, turn);
        }
        float track = 1.0 - arc;

        float arcAlpha = arc * band * ColorA.a;
        vec3 gradient = mix(ColorA.rgb, ColorB.rgb, clamp(turn / max(fill, 0.001), 0.0, 1.0));

        float trackAlpha = track * band * TrackColor.a;

        float tickAlpha = 0.0;
        vec3 tickRGB = TickColor.rgb;
        if (Ticks > 0.5 && TickColor.a > 0.001) {
            float step = 1.0 / Ticks;
            float cell = fract(turn / step + 0.5);
            float degrees = abs(cell - 0.5) * step * 360.0;
            float halfWidth = max(TickWidth, 0.15) * 0.5;
            float angularEdge = max(angularAA * 360.0, 1.0e-4);
            float tick = 1.0 - smoothstep(halfWidth - angularEdge, halfWidth + angularEdge, degrees);
            tickAlpha = tick * band * TickColor.a;
        }

        color += gradient * arcAlpha;
        color += TrackColor.rgb * trackAlpha;
        color += tickRGB * tickAlpha;
        alpha += arcAlpha + trackAlpha + tickAlpha;
    }

    if (DiscRadius > 0.5) {
        float cover = 1.0 - smoothstep(DiscRadius - edgeAA, DiscRadius + edgeAA, r);
        float t = clamp(r / max(DiscRadius, 1.0), 0.0, 1.0);
        vec3 discRGB = mix(DiscColorA.rgb, DiscColorB.rgb, t * t);
        // Faint inner shading towards the rim, the browser design's inset shadow.
        discRGB *= 1.0 - 0.06 * smoothstep(DiscRadius - 12.0, DiscRadius - 1.0, r);
        float discAlpha = cover * DiscColorA.a;
        float strokeWidth = max(DiscStrokeWidth, 0.6);
        float stroke = 1.0 - smoothstep(strokeWidth * 0.5 - edgeAA, strokeWidth * 0.5 + edgeAA,
                abs(r - (DiscRadius - strokeWidth * 0.5)));
        float strokeAlpha = stroke * DiscStroke.a;
        color += discRGB * discAlpha;
        color += DiscStroke.rgb * strokeAlpha;
        alpha += discAlpha + strokeAlpha;
    }

    if (alpha < 0.002) {
        discard;
    }
    fragColor = vec4(color / max(alpha, 1.0e-4), clamp(alpha, 0.0, 1.0));
}
