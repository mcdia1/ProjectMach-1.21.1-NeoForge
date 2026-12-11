#version 150

// Full screen pass vertex stage for the sonic boom post effect. Mirrors vanilla's blit convention:
// the post quad arrives in PIXEL coordinates, so the position must go through ProjMat and the UV is
// derived from the pixel position divided by the output size. The matching program definition
// (efx_sonic_boom.json) declares ProjMat, OutSize, the Position attribute and the DiffuseSampler.

in vec4 Position;

uniform mat4 ProjMat;
uniform vec2 OutSize;

out vec2 texCoord;

void main() {
    vec4 outPos = ProjMat * vec4(Position.xy, 0.0, 1.0);
    gl_Position = vec4(outPos.xy, 0.2, 1.0);
    texCoord = Position.xy / OutSize;
}
