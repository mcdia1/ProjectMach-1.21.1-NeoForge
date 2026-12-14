#version 150

uniform vec4 ColorModulator;
uniform float GameTime;
uniform vec3 SkyTint;
uniform vec4 Params;

in vec2 uv;
in vec4 vColor;
out vec4 fragColor;

float hash(vec2 cell) {
    vec3 p = fract(cell.xyx * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise2d(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x),
               mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float turbulence(vec2 p) {
    float value = 0.0;
    float amplitude = 0.5;
    for (int i = 0; i < 4; i++) {
        value += amplitude * noise2d(p);
        p = p * 2.03 + vec2(7.7, 3.4);
        amplitude *= 0.5;
    }
    return value;
}

void main() {
    float age = clamp(uv.y, 0.0, 1.0);
    float edge = abs(uv.x);
    // A common seed along each continuous strip prevents seams between samples.
    float phase = vColor.r * 50.0;
    float drift = sin(GameTime * 1256.63706 + phase) * 0.24;
    vec2 p = vec2(uv.x * 3.7 + phase, age * 12.0 * Params.z + phase + drift);
    float wisps = turbulence(p);
    float erosion = (wisps - 0.44) * age * Params.x;
    float softness = clamp(mix(0.08, 0.68, age) * Params.y, 0.01, 1.0);
    softness = max(softness, min(0.82, 0.65 * fwidth(uv.x)));
    float d = edge + 1.45 * erosion;
    float density = 1.0 - smoothstep(1.0 - softness, 1.0, d);
    density *= 1.0 - smoothstep(0.92, 1.0, edge);
    density *= clamp(1.0 - 0.4 * age * edge - erosion, 0.0, 1.0);
    float fade = 1.0 - smoothstep(0.28, 1.0, age);
    float alpha = density * fade * vColor.a * ColorModulator.a;
    if (alpha < 0.004) discard;
    vec3 tint = mix(vec3(1.0), SkyTint, age * 0.66);
    fragColor = vec4(tint * Params.w * ColorModulator.rgb, alpha);
}
