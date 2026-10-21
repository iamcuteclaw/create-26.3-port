#version 450

// 26.3 原生约定：ModelViewMat/ModelOffset 来自 dynamictransforms.glsl，
// ProjMat 来自 projection.glsl，由 RenderSystem.bindDefaultUniforms 绑定的默认 UBO 提供。
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// slot 0：每顶点（stepRate = 0）
layout(location = 0) in vec3 Position;
layout(location = 1) in vec3 Normal;
layout(location = 2) in vec2 UV0;

// slot 1：每实例（stepRate = 1，divisor = 1）
layout(location = 3) in vec3 InstancePos;
layout(location = 4) in vec4 InstanceQuat;

layout(location = 0) out vec2 vUV;
layout(location = 1) out vec3 vNormal;

// 四元数旋转向量（q = (x, y, z, w)）
vec3 rotateByQuat(vec3 v, vec4 q) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v);
}

void main() {
    // 实例变换：先绕自身原点旋转，再平移到实例位置（相机相对坐标）
    vec3 local = rotateByQuat(Position, InstanceQuat);
    vec3 world = local + InstancePos;

    gl_Position = ProjMat * ModelViewMat * vec4(world + ModelOffset, 1.0);
    vUV = UV0;
    // 法线**不**随实例旋转：假方向光本该烘焙在面上（和原版方块光照一样），
    // 跟着转的话每个面在旋转过程中会周期性地明暗闪烁 —— 就是「构件旋转时光照不对」。
    vNormal = Normal;
}
