#version 450

// 方块图集：vanilla 把所有命名空间的 textures/block/*.png 拼进这张图集
uniform sampler2D DiffuseTexture;

layout(location = 0) in vec2 vUV;
layout(location = 1) in vec3 vNormal;
layout(location = 2) in vec2 vLightUV;

layout(location = 0) out vec4 fragColor;

void main() {
    // 强制 mip 0：图集是打包纹理，远 mip 会让 16x16 方块贴图串包
    vec4 tex = textureLod(DiffuseTexture, vUV, 0.0);
    // cutout：方块模型带透明像素，必须丢弃（不用混合、直接弃）
    if (tex.a < 0.5)
        discard;

    // lightmap：block/天空光亮度近似（1.0 = 全亮）
    float lightLevel = max(vLightUV.x, vLightUV.y * 0.9);
    float light = mix(0.15, 1.0, lightLevel);

    // 方向光近似：比纯固定 shade 好，比采样真正的 lightmap 差（硬伤仍记录在案）
    float shade = 0.45 + 0.55 * clamp(dot(normalize(vNormal), normalize(vec3(0.4, 0.9, 0.3))), 0.0, 1.0);

    fragColor = vec4(tex.rgb * shade * light, 1.0);
}
