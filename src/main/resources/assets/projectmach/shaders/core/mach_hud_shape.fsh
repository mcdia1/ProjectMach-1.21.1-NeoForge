#version 150

uniform vec4 FillColor;
uniform vec4 StrokeColor;
uniform vec4 GlowColor;
uniform vec2 HalfSize;
uniform vec2 Center;
uniform float Radius;
uniform float StrokeThickness;
uniform float GlowWidth;
uniform float Progress;
uniform float ProgressSoftness;
uniform float SweepAmount;
uniform float SweepSpeed;
uniform float SweepWidth;
uniform float Time;
uniform float DebugMode;
uniform float Offline; // dead core: 0 alive, breathing red weight when OFFLINE

in vec2 local;

out vec4 fragColor;

float sdRoundedBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float sanitize(float v) {
    return (v == v) ? clamp(v, 0.0, 1.0) : 0.0;
}

void main() {
    vec2 dLocalX = dFdx(local);
    vec2 dLocalY = dFdy(local);
    float radius = max(Radius, 0.0);
    float halfStroke = max(StrokeThickness, 0.0) * 0.5;
    float d = sdRoundedBox(local, HalfSize, radius);
    float aa = max(fwidth(d), 1.0e-4) * 0.25;

    // 4x4 sub sampled coverage for both the panel body and the outline.
    float fillCoverage = 0.0;
    float strokeCoverage = 0.0;
    for (int i = 0; i < 4; i++) {
        for (int j = 0; j < 4; j++) {
            vec2 offset = (vec2(float(i), float(j)) + 0.5) * 0.25 - 0.5;
            float sampleDistance = sdRoundedBox(local + offset.x * dLocalX + offset.y * dLocalY, HalfSize, radius);
            fillCoverage += 1.0 - smoothstep(-aa, aa, sampleDistance);
            if (halfStroke > 0.0) {
                strokeCoverage += 1.0 - smoothstep(halfStroke - aa, halfStroke + aa, abs(sampleDistance));
            }
        }
    }
    fillCoverage = sanitize(fillCoverage * (1.0 / 16.0));
    strokeCoverage = sanitize(strokeCoverage * (1.0 / 16.0));

    // Progress clipping: fills from the left edge, soft edge so the cutoff stays smooth.
    float progress = sanitize(Progress);
    float fillMask = 1.0;
    if (progress < 0.999) {
        float edgeX = -HalfSize.x + progress * (HalfSize.x * 2.0);
        float soft = max(ProgressSoftness, 0.5);
        fillMask = 1.0 - smoothstep(edgeX - soft, edgeX + soft, local.x);
    }

    // Light travelling around the perimeter (only relevant to outlines / marquees).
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

    // Soft glow outside the box.
    float glowDistance = max(abs(d) - halfStroke, 0.0);
    float glow = (GlowWidth > 0.001) ? (1.0 - smoothstep(0.0, GlowWidth, glowDistance)) : 0.0;
    glow = sanitize(glow);

    float fillAlpha = fillCoverage * fillMask * FillColor.a;
    float strokeAlpha = strokeCoverage * StrokeColor.a;
    float glowAlpha = glow * GlowColor.a;
    vec3 strokeRgb = mix(StrokeColor.rgb, vec3(1.0), light);
    float strokeAlphaFinal = strokeAlpha * sanitize(StrokeColor.a > 0.001 ? 1.0 : 0.0) + light * strokeCoverage * 0.0;

    // Composite: glow, then body, then outline on top.
    vec3 color = GlowColor.rgb;
    float alpha = glowAlpha;
    if (fillAlpha > 0.001) {
        color = mix(color, FillColor.rgb, fillAlpha / max(fillAlpha + alpha, 1.0e-4));
        alpha = fillAlpha + alpha * (1.0 - fillAlpha);
    }
    float strokeMix = strokeAlphaFinal > 0.001 ? strokeAlphaFinal : strokeAlpha;
    if (strokeMix > 0.001) {
        color = mix(color, strokeRgb, strokeMix / max(strokeMix + alpha, 1.0e-4));
        alpha = strokeMix + alpha * (1.0 - strokeMix);
    }
    if (light > 0.001 && strokeCoverage > 0.001) {
        float lightAlpha = light * strokeCoverage * 0.9;
        color = mix(color, vec3(1.0), 0.85 * light);
        alpha = max(alpha, lightAlpha);
    }

    alpha = sanitize(alpha);
    if (alpha < 0.002) {
        discard;
    }
    // Dead core: flat red blinking to transparent. Only the alpha blinks; the colour is one solid red.
    float off = clamp(Offline, 0.0, 1.0);
    float offOn = step(0.001, off);
    color = mix(color, vec3(1.0, 0.03, 0.02), offOn);
    alpha *= mix(1.0, off, offOn);
    fragColor = vec4(color, alpha);
}
