#version 150

/* Screen space stage effects for the stage label, drawn in a box that is larger than the text.
 *
 * Mode 2 (LIMIT): burning sparks sprayed to the left and right. Particles are spawned on the two side
 * edges of the text box and fly outwards horizontally with gravity, stretched into short streaks, so
 * the fire reads as two sideways jets instead of something running along the glyph outlines.
 *
 * Mode 3 (OVERDRIVE): irregular blocky glitch. Random rectangles of random size flicker over the text
 * area, displaced horizontally and split into red/blue ghosts, with white-hot flash frames and tears.
 * Nothing is locked to the glyphs, so it looks broken rather than decorative.
 */

in vec2 local;

uniform vec2 Center;
uniform vec2 HalfSize;
uniform vec4 Color;
uniform float Mode;
uniform float Strength;
uniform float Time;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

vec2 hash22(vec2 p) {
    return vec2(hash21(p), hash21(p + 19.19));
}

void main() {
    float strength = clamp(Strength, 0.0, 1.0);
    if (strength < 0.01) {
        discard;
    }
    float mode = floor(Mode + 0.5);
    vec2 hs = max(HalfSize, vec2(1.0));
    // The vertex shader already made `local` relative to the text box centre.
    vec2 p = local;

    if (mode < 2.5) {
        // -------- LIMIT: sideways spark jets --------
        float acc = 0.0;
        vec3 sum = vec3(0.0);
        float frame = floor(Time * 26.0) * 0.37;
        for (int i = 0; i < 56; i++) {
            float fi = float(i);
            vec2 seed = hash22(vec2(fi * 1.71, frame + fi * 0.13));
            float life = fract(Time * (1.1 + seed.x * 1.2) + seed.y);
            float side = seed.y > 0.5 ? 1.0 : -1.0;
            // born right on the left / right edge of the text, spread along its height
            vec2 spawn = vec2(side * hs.x * (0.95 + seed.x * 0.10),
                              (seed.y * 2.0 - 1.0) * hs.y * (0.75 + seed.x * 0.45));
            // fast outward velocity, a little vertical spread, then gravity
            vec2 velocity = vec2(side * (95.0 + seed.x * 120.0), (seed.x - 0.5) * 34.0);
            vec2 particle = spawn + velocity * life + vec2(0.0, life * life * 42.0);
            float size = mix(1.7, 0.45, life);
            // stretched horizontally: each spark is a short streak
            vec2 q = (p - particle) / vec2(size * 4.0, size);
            float glow = smoothstep(1.0, 0.0, length(q));
            float fade = 1.0 - life;
            fade *= fade;
            acc += glow * fade;
            vec3 spark = mix(vec3(1.0, 0.98, 0.85), vec3(1.0, 0.42, 0.08), min(1.0, life * 1.6));
            spark = mix(spark, vec3(0.95, 0.16, 0.05), smoothstep(0.55, 1.0, life));
            sum += glow * fade * spark;
        }
        // hot band hugging the two side edges of the text, the source of the jets
        float edgeX = abs(abs(p.x) - hs.x * 0.98);
        float sideBand = (1.0 - smoothstep(0.0, 5.0, edgeX)) * (1.0 - smoothstep(hs.y * 0.8, hs.y * 1.15, abs(p.y)));
        sideBand *= 0.55;
        acc += sideBand;
        sum += sideBand * vec3(1.0, 0.62, 0.20);
        float alpha = acc * strength * 1.05 * Color.a;
        if (alpha < 0.004) {
            discard;
        }
        vec3 rgb = sum / max(acc, 0.0001);
        fragColor = vec4(rgb, clamp(alpha, 0.0, 0.98));
    } else {
        // -------- OVERDRIVE: irregular blocky glitch --------
        // Independent layers of random blocks, each with its own block size, so the tear pattern never
        // repeats and never lines up with the glyphs.
        float t = floor(Time * 19.0);
        float flick = 0.70 + 0.30 * hash21(vec2(t, 3.7));
        vec3 col = vec3(0.0);
        float a = 0.0;
        for (int layer = 0; layer < 3; layer++) {
            float fl = float(layer);
            float blockW = 9.0 + fl * 15.0;
            float blockH = 4.5 + fl * 4.5;
            vec2 cell = floor(p / vec2(blockW, blockH));
            vec2 seed = hash22(cell + vec2(t * 1.37, t * 0.71) + fl * 11.0);
            // a decent share of the cells glitch in any given frame
            float on = step(0.70, seed.x);
            // random sub rectangle inside the cell, in a random size
            vec2 lo = cell * vec2(blockW, blockH) + seed * vec2(blockW, blockH) * 0.55;
            vec2 size = vec2(blockW, blockH) * (0.25 + 0.75 * hash21(cell + fl * 3.3 + t));
            vec2 hi = lo + size;
            float inside = step(lo.x, p.x) * step(p.x, hi.x) * step(lo.y, p.y) * step(p.y, hi.y);
            // keep the glitch near the text, fading out with distance
            float near = 1.0 - smoothstep(0.0, 1.0, (abs(p.x) / hs.x + abs(p.y) / hs.y) * 0.5);
            float contribution = on * inside * near;
            vec3 tint = mix(vec3(1.0, 0.30, 0.26), vec3(0.30, 0.62, 1.0), seed.y);
            // a share of the blocks burns out to white
            tint = mix(tint, vec3(1.0), step(0.80, hash21(cell + t * 5.1)));
            col = mix(col, tint, clamp(contribution, 0.0, 1.0));
            a = max(a, contribution);
        }
        // red / blue ghost blocks shifted horizontally next to the glitch blocks
        vec2 ghostCell = floor(vec2((p.x - 3.5) / 13.0, p.y / 5.0));
        float ghostR = step(0.80, hash21(ghostCell + t * 0.9)) * (1.0 - smoothstep(hs.x * 1.25, hs.x * 1.6, abs(p.x)));
        vec2 ghostCellB = floor(vec2((p.x + 3.5) / 11.0, p.y / 6.0));
        float ghostB = step(0.80, hash21(ghostCellB + t * 1.3)) * (1.0 - smoothstep(hs.x * 1.25, hs.x * 1.6, abs(p.x)));
        ghostR *= (1.0 - smoothstep(hs.y * 0.9, hs.y * 1.25, abs(p.y)));
        ghostB *= (1.0 - smoothstep(hs.y * 0.9, hs.y * 1.25, abs(p.y)));
        col = mix(col, vec3(1.0, 0.22, 0.22), ghostR * 0.65);
        col = mix(col, vec3(0.30, 0.62, 1.0), ghostB * 0.5);
        a = max(a, max(ghostR, ghostB) * 0.5);
        // white-hot horizontal tears crossing the text
        float row = floor(p.y / 3.0);
        float tearSeed = hash21(vec2(row, t));
        float tearOn = step(0.93, tearSeed);
        float tearWidth = 0.8 + 2.2 * hash21(vec2(t, row));
        float tearBand = (1.0 - smoothstep(0.0, tearWidth, abs(p.y - (row + 0.5) * 3.0))) * tearOn;
        tearBand *= (1.0 - smoothstep(hs.x * 1.2, hs.x * 1.6, abs(p.x)));
        col = mix(col, vec3(1.0), tearBand * 0.9);
        a = max(a, tearBand * 0.8);
        // short white-hot flash frames
        float flash = step(0.90, hash21(vec2(t, 9.1)));
        col = mix(col, vec3(1.0), flash * 0.35);
        a = max(a, flash * 0.30);
        a *= strength * flick * Color.a;
        if (a < 0.004) {
            discard;
        }
        fragColor = vec4(col, clamp(a, 0.0, 1.0));
    }
}
