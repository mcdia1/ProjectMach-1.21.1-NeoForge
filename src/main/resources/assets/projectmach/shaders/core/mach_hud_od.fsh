#version 150

// OVERDRIVE status meter: a thin rounded border that opens sideways around the status word, plus a fill bar
// that loads from the centre outwards (charge) and retracts back towards the centre (release).

uniform vec2 Center;
uniform vec2 HalfSize;      // outer half width / half height of the frame, GUI px
uniform vec4 Color;         // border colour
uniform vec4 FillColor;     // fill colour, its alpha is the fill strength
uniform float BorderWidth;  // border thickness, GUI px
uniform float Radius;       // corner radius, GUI px
uniform float Fill;         // 0..1 how far the bar has loaded (mirrored around the centre)
uniform float Open;         // 0..1 sideways opening of the frame
uniform float BorderAlpha;  // 0..1 border strength (used for the ready blink)
uniform vec2 Slide;         // frame shake offset, GUI px
uniform float SuperFlow;
uniform float Redness;
uniform float OverGlitch;
uniform float Warp;
uniform float Time;
uniform float Offline; // dead core: 0 alive, breathing red weight when OFFLINE

in vec2 local;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float lightBand(float x, float t, float speedPx, float wavelengthPx, float corePx, float tailPx) {
    float phase = fract((x - t * speedPx) / wavelengthPx);
    float distToBand = min(phase, 1.0 - phase) * wavelengthPx;
    return 1.0 - smoothstep(corePx, tailPx, distToBand);
}

// Two quick flashes with a pause: the same alarm rhythm the text, the instruments and the bar use.
float warningBeat(float t) {
    float p = fract(t * 0.8);
    float first = smoothstep(0.000, 0.018, p) * (1.0 - smoothstep(0.120, 0.165, p));
    float second = smoothstep(0.220, 0.238, p) * (1.0 - smoothstep(0.330, 0.395, p));
    return max(first, second);
}

void main() {
    vec2 p = local - Slide;
    float open = clamp(Open, 0.0, 1.0);
    float halfW = max(0.8, HalfSize.x * open);
    float halfH = max(0.8, HalfSize.y);
    float border = max(0.8, BorderWidth);

    // Border: a thin rounded rectangle outline. Only the outline, never a filled box.
    vec2 extent = vec2(halfW, halfH) - vec2(border * 0.5);
    float d = sdRoundBox(p, max(extent, vec2(0.1)), min(Radius, min(halfW, halfH)));
    float aa = max(fwidth(d), 0.6);
    float outline = 1.0 - smoothstep(border * 0.5 - aa, border * 0.5 + aa, abs(d));

    // Fill bar: mirrored around the centre, so it loads towards both sides at once.
    float innerW = max(0.0, halfW - border * 2.2);
    float innerH = max(0.0, halfH - border * 2.2 - 0.6);
    float barHalf = innerW * clamp(Fill, 0.0, 1.0);
    float insideY = 1.0 - smoothstep(innerH * 0.5 - aa, innerH * 0.5 + aa, abs(p.y));
    float bar = insideY * (1.0 - smoothstep(barHalf - aa, barHalf + aa, abs(p.x)));

    // The loaded span is a live energy strip, not a flat bar: a mirrored pulse runs from the centre out
    // to the loading edge, the edge itself is white hot, and the strip has a fine scanline grain.
    float live = step(0.004, barHalf);
    float pulseHead = barHalf * fract(Time * 1.45);
    float pulse = (1.0 - smoothstep(0.0, 5.2, abs(abs(p.x) - pulseHead))) * insideY * live;
    float edge = (1.0 - smoothstep(0.0, 2.6, abs(abs(p.x) - barHalf))) * insideY * live;
    float grain = 0.88 + 0.12 * hash21(vec2(floor(p.x * 0.8), floor(Time * 26.0)));
    float scan = 0.90 + 0.10 * sin(p.y * 5.5 + Time * 30.0);

    float outlineAlpha = outline * Color.a * clamp(BorderAlpha, 0.0, 1.0);
    float fillAlpha = clamp(bar * 0.95 + pulse * 0.75 + edge * 1.0, 0.0, 1.0) * FillColor.a * open;
    float alpha = max(outlineAlpha, fillAlpha);
    if (alpha < 0.002) {
        discard;
    }

    // Overdrive style glitch: horizontal slices drop out and shift.
    if (OverGlitch > 0.001) {
        float slice = floor(p.y / 3.0);
        float h = hash21(vec2(slice, floor(Time * 26.0)));
        if (h > 1.0 - 0.32 * OverGlitch) {
            discard;
        }
        p.x += (h - 0.5) * 5.0 * OverGlitch;
    }

    vec3 fillCol = FillColor.rgb * grain * scan;
    fillCol = mix(fillCol, vec3(1.0), 0.65 * pulse);
    fillCol = mix(fillCol, vec3(1.0), 0.90 * edge);
    vec3 col = mix(fillCol, Color.rgb, outline);
    float warm = clamp(Redness, 0.0, 1.0);
    float flow = clamp(SuperFlow, 0.0, 1.0);
    // Frame wide supersonic palette: deep blue to pale blue plus a white sheen band running across the
    // frame, exactly like the text and the two instruments, so the frames react together with them.
    if (flow > 0.001) {
        vec3 flowCol = mix(vec3(0.14, 0.36, 0.68), vec3(0.78, 0.93, 1.0),
                0.5 + 0.5 * sin(p.x * 0.12 + Time * 7.0));
        float sheen = lightBand(Center.x + p.x, Time, 1750.0, 1500.0, 12.0, 105.0);
        col = mix(col, mix(flowCol, vec3(1.0), sheen * 0.90), 0.85 * flow);
    }
    // Red warning: the same double flash and white hot sweep the readouts use, so the frames do not just
    // sit there tinted while the text is screaming.
    if (warm > 0.001) {
        float beatCycle = fract(Time * 0.8);
        float sweepPhase = clamp((beatCycle - 0.50) / 0.45, 0.0, 1.0);
        float sweepHead = mix(-160.0, 960.0, sweepPhase);
        float sweepWindow = smoothstep(0.50, 0.55, beatCycle) * (1.0 - smoothstep(0.91, 0.95, beatCycle));
        float sweep = (1.0 - smoothstep(14.0, 140.0, abs((Center.x + p.x) - sweepHead))) * sweepWindow;
        float hot = clamp(sweep * 0.60 + warningBeat(Time) * 0.80, 0.0, 1.0) * smoothstep(0.05, 0.60, warm);
        col = mix(col, vec3(1.0), hot);
        col = mix(col, vec3(1.0, 0.15, 0.06), 0.85 * warm * (1.0 - hot));
    }

    float g = col.r * 0.299 + col.g * 0.587 + col.b * 0.114;
    col = mix(col, vec3(g), clamp(Warp, 0.0, 1.0));
    // Dead core: flat red blinking to transparent. Only the alpha blinks; the colour is one solid red.
    float off = clamp(Offline, 0.0, 1.0);
    float offOn = step(0.001, off);
    col = mix(col, vec3(1.0, 0.03, 0.02), offOn);
    alpha *= mix(1.0, off, offOn);
    fragColor = vec4(col, alpha);
}
