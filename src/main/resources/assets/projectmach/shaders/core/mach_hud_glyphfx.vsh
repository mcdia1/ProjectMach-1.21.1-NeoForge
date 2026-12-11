#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 ScreenOrigin;
uniform vec2 ScreenSize;

out vec2 local;
out vec2 uvNorm;

void main() {
    local = Position.xy;
    uvNorm = vec2((Position.x - ScreenOrigin.x) / max(ScreenSize.x, 1.0),
                  (Position.y - ScreenOrigin.y) / max(ScreenSize.y, 1.0));
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
