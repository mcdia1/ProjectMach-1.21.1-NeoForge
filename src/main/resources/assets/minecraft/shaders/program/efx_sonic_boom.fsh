#version 150

// Sonic boom screen pass: a high frequency shake while the throttle is open, plus a radial split of the
// colour channels around the centre of the screen.
//
// Written from scratch for this mod. The behaviour is the same class of effect a speed post-process
// usually does, but the implementation here is independent: the shake uses two incommensurate sine
// frequencies so the motion never repeats on a short cycle, and the chromatic offset grows with the square
// of the distance from centre rather than linearly, which keeps the middle of the screen sharp for longer.

uniform sampler2D DiffuseSampler;

uniform float Throttle;
uniform float RippleTime;
uniform float Time;
uniform float TakeoffShake;
// Per stage multiplier for the speed shake: PUSH is already a very stable phase and its buzz was the
// loudest thing on screen, so the handler scales it down there.
uniform float ShakeScale;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 uv = texCoord;
    vec2 centre = vec2(0.5, 0.5);

    float throttle = clamp(Throttle, 0.0, 1.0);

    // --- screen shake -------------------------------------------------------
    // Two sine terms at irrational ratios: the sum never settles into a visible loop.
    float shake = 0.0;
    // Fall back to full strength if the uniform was not registered by the post chain json: losing all shake
    // silently is worse than losing the per stage scaling.
    float speedScale = ShakeScale > 0.001 ? clamp(ShakeScale, 0.0, 2.0) : 1.0;
    if (throttle > 0.6) {
        shake = (throttle - 0.6) * 0.0032 * speedScale;
    }
    // Preserve a little shake at very low throttle, which is where the airframe is least stable.
    if (throttle > 0.0 && throttle < 0.18) {
        shake += (0.18 - throttle) * 0.0045 * speedScale;
    }
    if (TakeoffShake > 0.0) {
        shake += sin(Time * 137.0) * 0.018 * TakeoffShake;
    }
    uv.x += sin(Time * 61.3) * shake;
    uv.y += cos(Time * 83.7) * shake;

    // --- radial chromatic split ---------------------------------------------
    float sonic = max(0.0, (throttle - 0.6) / 0.4);
    float fade = max(0.0, 1.0 - RippleTime);
    float radius = distance(uv, centre);

    if (sonic > 0.0 && radius > 0.002) {
        vec2 dir = normalize(uv - centre);
        // Square the radius so the split stays near zero in the middle and bites at the edges.
        float offset = 0.0065 * sonic * fade * radius * radius * 4.0;
        float r = texture(DiffuseSampler, uv + dir * offset).r;
        float g = texture(DiffuseSampler, uv).g;
        float b = texture(DiffuseSampler, uv - dir * offset).b;
        fragColor = vec4(r, g, b, 1.0);
    } else {
        fragColor = vec4(texture(DiffuseSampler, uv).rgb, 1.0);
    }
}
