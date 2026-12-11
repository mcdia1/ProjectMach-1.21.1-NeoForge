#version 150

uniform sampler2D Sampler0;
uniform vec4 AtlasUV;      // u0, v0, u1, v1 (the glyph cell inside the MSDF atlas)
uniform vec2 ScreenOrigin;
uniform vec2 ScreenSize;
uniform vec4 Color;
uniform float Mode;        // 1 ripple, 2 burning, 3 chromatic glitch
uniform float Strength;
uniform float Time;

in vec2 local;
in vec2 uvNorm;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    float strength = clamp(Strength, 0.0, 1.0);
    if (strength < 0.01) {
        discard;
    }
    vec2 atlasUv = mix(AtlasUV.xy, AtlasUV.zw, uvNorm);
    float sd = texture(Sampler0, atlasUv).a;
    float outside = clamp((0.5 - sd) * 2.0, 0.0, 1.0);   // 0 inside the glyph, 1 far outside
    float nearOutline = 1.0 - smoothstep(0.0, 0.35, abs(sd - 0.5) * 2.0);
    float mode = floor(Mode + 0.5);
    vec2 px = local;

    if (mode < 1.5) {
        // Ripple rings radiate out of the real glyph outline.
        float dist = outside * 26.0 + (1.0 - nearOutline) * 2.0;
        float phase = fract(dist / 18.0 - Time * 1.9);
        float band = smoothstep(0.02, 0.28, phase) * (1.0 - smoothstep(0.55, 0.95, phase));
        float fade = 1.0 - smoothstep(0.15, 1.0, outside);
        float alpha = band * fade * strength * 0.75 * Color.a;
        vec3 rgb = mix(Color.rgb, vec3(1.0), 0.4);
        if (alpha < 0.004) {
            discard;
        }
        fragColor = vec4(rgb, alpha);
    } else if (mode < 2.5) {
        // Burning sparks: only spawn on the outline of the glyph (the distance field tells us where it is).
        float n = hash21(floor(px * 1.6) + vec2(floor(Time * 30.0), 3.0));
        float live = step(0.86, n) * nearOutline;
        // cells travel outwards with the field distance and drift a little
        vec2 dir = normalize(px - mix(ScreenOrigin, ScreenOrigin + ScreenSize, 0.5) + vec2(0.001));
        float travel = outside * 1.0;
        float alpha = live * (1.0 - outside) * strength * 1.1 * Color.a;
        vec3 rgb = mix(vec3(1.0, 0.85, 0.45), vec3(1.0, 0.30, 0.08), outside);
        alpha *= smoothstep(0.0, 0.15, outside);
        if (alpha < 0.004) {
            discard;
        }
        fragColor = vec4(rgb, clamp(alpha, 0.0, 0.95));
    } else {
        // Chromatic glitch banding locked to the glyph edge.
        float band = floor(local.y / 4.0 + floor(Time * 24.0));
        float r = hash21(vec2(band, floor(Time * 19.0)));
        float on = step(0.55, r) * nearOutline;
        float shift = (r - 0.5) * 14.0;
        float sdR = texture(Sampler0, atlasUv + vec2(shift / 512.0, 0.0)).a;
        float sdB = texture(Sampler0, atlasUv - vec2(shift / 512.0, 0.0)).a;
        float er = 1.0 - smoothstep(0.0, 0.20, abs(sdR - 0.5) * 2.0);
        float eb = 1.0 - smoothstep(0.0, 0.20, abs(sdB - 0.5) * 2.0);
        vec3 rgb = vec3(1.0, 0.28, 0.22) * er + vec3(0.25, 0.55, 1.0) * eb;
        float alpha = max(er, eb) * on * strength * 0.85 * Color.a;
        if (alpha < 0.004) {
            discard;
        }
        fragColor = vec4(rgb, clamp(alpha, 0.0, 1.0));
    }
}
