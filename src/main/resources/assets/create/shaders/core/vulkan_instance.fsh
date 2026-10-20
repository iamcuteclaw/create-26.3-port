#version 450

// 方块图集（vanilla 把所有命名空间的 textures/block/*.png 都拼进这张图集）
uniform sampler2D DiffuseTexture;

layout(location = 0) in vec2 vUV;
layout(location = 1) in vec3 vNormal;

layout(location = 0) out vec4 fragColor;

void main() {
    // 强制 mip 0：图集是大纹理，自动 mip 会把 16x16 的方块贴图糊掉
    vec4 tex = textureLod(DiffuseTexture, vUV, 0.0);
    // cutout：齿轮纹理有透明区域，必须丢弃，否则会画出整个方块
    if (tex.a < 0.5)
        discard;
    // 简易方向光：用模型法线做一个假的漫反射，代替完整的 lightmap
    float shade = 0.45 + 0.55 * clamp(dot(normalize(vNormal), normalize(vec3(0.4, 0.9, 0.3))), 0.0, 1.0);
    fragColor = vec4(tex.rgb * shade, 1.0);
}
