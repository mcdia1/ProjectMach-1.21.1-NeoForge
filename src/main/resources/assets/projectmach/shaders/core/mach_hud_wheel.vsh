#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 Center;

out vec2 local;

void main() {
    // GUI space vector from the wheel centre: both the radial distance and the polar angle are evaluated
    // per pixel from this, so the wedge stays analytic at any GUI scale.
    local = Position.xy - Center;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
