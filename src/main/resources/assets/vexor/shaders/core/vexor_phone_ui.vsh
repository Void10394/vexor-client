#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec2 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec2 Local;
layout(location = 4) in vec4 Shape;
layout(location = 5) in vec2 Kind;

layout(location = 0) out vec2 uv;
layout(location = 1) out vec4 tint;
layout(location = 2) out vec2 local;
layout(location = 3) flat out vec4 shape;
layout(location = 4) flat out vec2 kind;

void main() {
    gl_Position = ProjMat * vec4(Position, 0.0, 1.0);
    uv = UV0;
    tint = Color;
    local = Local;
    shape = Shape;
    kind = Kind;
}
