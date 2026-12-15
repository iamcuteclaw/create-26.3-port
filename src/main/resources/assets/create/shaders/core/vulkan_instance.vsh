#version 450

// 26.3 原生约定：ModelViewMat/ModelOffset 定义在 dynamictransforms.glsl，
// ProjMat 定义在 projection.glsl，由 RenderSystem.bindDefaultUniforms 绑定的默认 UBO 提供。
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// slot 0：每顶点（stepRate = 0）
layout(location = 0) in vec3 Position;
layout(location = 1) in vec3 Normal;
layout(location = 2) in vec2 UV0;

// slot 1：每实例（stepRate = 1，divisor = 1）
layout(location = 3) in vec3 InstancePos;
layout(location = 4) in vec4 InstanceQuat;
layout(location = 5) in int  InstanceLight;

layout(location = 0) out vec2 vUV;
layout(location = 1) out vec3 vNormal;
layout(location = 2) out vec2 vLightUV;

// 四元数旋转向量：q = (x, y, z, w)
vec3 rotateByQuat(vec3 v, vec4 q) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v);
}

void main() {
    // 实例变换：先按四元数旋转，再平移到实例位置（相机相对坐标）
    vec3 local = rotateByQuat(Position, InstanceQuat);
    vec3 world = local + InstancePos;

    gl_Position = ProjMat * ModelViewMat * vec4(world + ModelOffset, 1.0);
    vUV = UV0;
    // 法线**不**随实例旋转：每个实例旋转时法线会跟着变（光照闪烁）。
    // 用固定法线的近似在旋转对称几何（齿轮/轴）上完全够用。
    vNormal = Normal;

    // packed light（block 光 4bit | 天空光 4bit | ...）→ lightmap UV
    int blockLight = (InstanceLight >> 4) & 0xF;
    int skyLight   = (InstanceLight >> 20) & 0xF;
    vLightUV = vec2(float(blockLight) / 15.0, float(skyLight) / 15.0);
}
