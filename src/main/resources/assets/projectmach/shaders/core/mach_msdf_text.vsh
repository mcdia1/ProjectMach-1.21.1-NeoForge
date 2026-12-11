#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 Slide;   // small offset used by the stage word swap animation

out vec2 uv;
out vec2 pos;

void main() {
    vec2 offset = Position.xy + Slide;
    uv = UV0;
    pos = Position.xy;
    gl_Position = ProjMat * ModelViewMat * vec4(offset, Position.z, 1.0);
}
