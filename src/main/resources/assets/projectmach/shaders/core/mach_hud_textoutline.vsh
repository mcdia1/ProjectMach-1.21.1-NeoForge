#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 local;

void main() {
    // Position is already in GUI pixels, the same space the glyph rect uniforms use.
    local = Position.xy;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
