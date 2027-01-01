#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform Scene {
    mat4 ViewProj;
    mat4 Model;
    vec4 Light;
    vec4 Ambient;
    vec4 Sun;
    vec4 Fog;
    vec4 Extra;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Normal;
layout(location = 2) in vec2 UV0;
layout(location = 3) in vec4 Color;
layout(location = 4) in vec2 Kind;

layout(location = 0) out vec3 point;
layout(location = 1) out vec3 normal;
layout(location = 2) out vec2 uv;
layout(location = 3) out vec4 tint;
layout(location = 4) flat out vec2 kind;

void main() {
    vec4 view = Model * vec4(Position, 1.0);
    gl_Position = ViewProj * view;
    point = view.xyz;
    normal = mat3(Model) * Normal.xyz;
    uv = UV0;
    tint = Color;
    kind = Kind;
}
