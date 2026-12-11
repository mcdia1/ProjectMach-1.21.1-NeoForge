#version 150

uniform vec4 BaseColor;
uniform vec2 HalfSize;
uniform float Radius;
uniform float Thickness;
uniform float Time;
uniform float SweepAmount;
uniform float SweepSpeed;
uniform float SweepWidth;
uniform float DebugMode;
uniform float Offline; // dead core: 0 alive, breathing red weight when OFFLINE

in vec2 local;

out vec4 fragColor;

float sdRoundedBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float sanitize(float v) {
    // NaN written to the framebuffer turns into white on many drivers; never let that happen.
    return (v == v) ? clamp(v, 0.0, 1.0) : 0.0;
}

void main() {
    vec2 dLocalX = dFdx(local);
    vec2 dLocalY = dFdy(local);
    float radius = max(Radius, 0.0);
    float halfThickness = max(Thickness, 0.5) * 0.5;
    float d = sdRoundedBox(local, HalfSize, radius);
    float aa = max(fwidth(d), 1.0e-4) * 0.25;

    // 4x4 sub samples per pixel: each sample thresholds the distance field with a very tight ramp, so the
    // average is a true area coverage (16 level supersampling) exactly like the text shader.
    float coverageSum = 0.0;
    for (int i = 0; i < 4; i++) {
        for (int j = 0; j < 4; j++) {
            vec2 offset = (vec2(float(i), float(j)) + 0.5) * 0.25 - 0.5;
            float sampleDistance = sdRoundedBox(local + offset.x * dLocalX + offset.y * dLocalY, HalfSize, radius);
            coverageSum += 1.0 - smoothstep(halfThickness - aa, halfThickness + aa, abs(sampleDistance));
        }
    }
    float coverage = sanitize(coverageSum * (1.0 / 16.0));

    // Soft glow straight from the distance field (no extra geometry, no render target).
    float glowDistance = max(abs(d) - halfThickness, 0.0);
    float glow = (1.0 - smoothstep(0.0, 3.0, glowDistance)) * 0.16;

    // Comet light along the perimeter in box-normalised space: the wide number box becomes an equivalent square,
    // so the light travels around the perimeter instead of lighting a whole long edge at once.
    vec2 normalised = local / max(HalfSize, vec2(1.0e-3));
    float len = length(normalised);
    float angle = (len > 1.0e-4) ? (atan(normalised.y, normalised.x) / 6.2831853) : 0.0;
    float p = angle - Time * SweepSpeed;
    p = p - floor(p);
    if (p != p) {
        p = 0.0;
    }
    float tailLength = clamp(SweepWidth, 0.02, 0.5);
    float head = smoothstep(0.0, 0.010, p);
    float behind = clamp((p - 0.010) / tailLength, 0.0, 1.0);
    float tail = head * (1.0 - behind) * (1.0 - behind);
    float light = sanitize(tail * SweepAmount);

    float baseAlpha = sanitize(BaseColor.a);
    float alpha = sanitize(max(coverage, glow) * sanitize(baseAlpha + light));
    if (alpha < 0.002) {
        discard;
    }
    vec3 color = mix(BaseColor.rgb, vec3(1.0), light);
    // Dead core: flat red blinking to transparent. Only the alpha blinks; the colour is one solid red, so
    // the readout cannot be mistaken for a tinted warning of the normal palette.
    float off = clamp(Offline, 0.0, 1.0);
    float offOn = step(0.001, off);
    color = mix(color, vec3(1.0, 0.03, 0.02), offOn);
    alpha *= mix(1.0, off, offOn);
    fragColor = vec4(color, alpha);
}
