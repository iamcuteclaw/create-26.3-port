#version 330
#extension GL_ARB_separate_shader_objects : require

// 26.3 原生约定：ModelViewMat/ModelOffset/ProjMat 来自这两个 include，
// 由 RenderSystem.bindDefaultUniforms(pass) 绑定的默认 UBO 提供。
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec4 vColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position + ModelOffset, 1.0);
    vColor = Color;
}
