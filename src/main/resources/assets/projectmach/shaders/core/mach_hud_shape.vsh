#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 Center;
uniform vec2 HalfSize;

out vec2 local;

void main() {
    local = Position.xy - Center;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
