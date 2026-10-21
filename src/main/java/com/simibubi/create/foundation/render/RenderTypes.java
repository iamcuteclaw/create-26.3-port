package com.simibubi.create.foundation.render;

import java.util.function.BiFunction;
import java.util.function.Function;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.simibubi.create.Create;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * 26.3 起 {@link RenderType} 不再是 "顶点格式 + 一堆 RenderStateShard" 的组合体，
 * 也没有 {@code solid() / cutout() / cutoutMipped() / translucent()} 这类全局静态实例：
 * 每个 RenderType 必须显式绑定 Sampler0 纹理并关联一条 {@link RenderPipeline}。
 *
 * 这里集中提供 Create 需要的等价物，让调用侧无需改动。
 */
public class RenderTypes {
	private static final String BLOCK_ATLAS_SAMPLER = "Sampler0";

	// 用于替换已删除的 RenderType.solid() / cutout() / cutoutMipped() / translucent()
	private static final RenderType SOLID = blockType(RenderPipelines.SOLID_BLOCK, "solid", false, false);
	private static final RenderType CUTOUT = blockType(RenderPipelines.CUTOUT_BLOCK, "cutout", false, true);
	private static final RenderType CUTOUT_MIPPED = blockType(RenderPipelines.CUTOUT_BLOCK, "cutout_mipped", false, true);
	private static final RenderType TRANSLUCENT =
		blockType(RenderPipelines.TRANSLUCENT_BLOCK, "translucent", true, true);

	// Create 自身的自定义 RenderType
	private static final RenderType ENTITY_SOLID_BLOCK_MIPPED =
		entityType(RenderPipelines.ENTITY_SOLID, "entity_solid_block_mipped", false);
	private static final RenderType ENTITY_CUTOUT_BLOCK_MIPPED =
		entityType(RenderPipelines.ENTITY_CUTOUT, "entity_cutout_block_mipped", false);
	private static final RenderType ENTITY_TRANSLUCENT_BLOCK_MIPPED =
		entityType(RenderPipelines.ENTITY_TRANSLUCENT, "entity_translucent_block_mipped", true);

	// TODO(mc26.3): glowing_shader 目前仍需自定义 shader state，这里先退化为标准实体管线。
	private static final RenderType ITEM_GLOWING_SOLID = entityType(RenderPipelines.ENTITY_SOLID, "item_glowing_solid", false);
	private static final RenderType ITEM_GLOWING_TRANSLUCENT =
		entityType(RenderPipelines.ENTITY_TRANSLUCENT, "item_glowing_translucent", true);

	private static final RenderType ADDITIVE = createAdditive();

	/**
	 * 链传动的链条。
	 *
	 * <p>它用的是**独立贴图**（{@code textures/block/iron_chain.png}），不在方块图集里，
	 * 所以不能用 {@link #blockType}（那个把 Sampler0 绑到方块图集，并**忽略**传入的
	 * location）—— 否则等于拿图集去采样一张不在图集里的图，结果只剩几条线。
	 *
	 * <p>用实体管线 + 独立贴图，等价于 1.21.1 的
	 * {@code RenderType.entityCutoutNoCull(location)} 那一套。
	 */
	private static final Function<Identifier, RenderType> CHAIN = Util.memoize(RenderTypes::createChain);

	private static RenderType createChain(Identifier texture) {
		// ⚠️ 必须 **REPEAT**：链条的 V 坐标是 `animation .. animation + length`，
		// length 单位是方块（可以几十），靠纹理重复来铺满整条链。
		// 之前照搬图集那套用 CLAMP_TO_EDGE ⇒ V 超出 1 之后全被钳到边缘那一行，
		// 整条链变成几条细线，只有长度 < 1 的一小段看着正常。
		RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(RenderPipelines.ENTITY_CUTOUT)
			.withTexture(BLOCK_ATLAS_SAMPLER, texture, () -> RenderSystem.getSamplerCache()
				.getSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.NEAREST,
					true))
			.useLightmap()
			.useOverlay();
		return RenderType.create(
			Create.asResource("chain_conveyor_chain_" + texture.getNamespace() + "_"
				+ texture.getPath()
					.replace('/', '_')
					.replace(".png", ""))
				.toString(),
			setup.createRenderSetup());
	}

	public static final BiFunction<Identifier, Boolean, RenderType> TRAIN_MAP = Util.memoize(RenderTypes::getTrainMap);

	public static RenderType solid() {
		return SOLID;
	}

	public static RenderType cutout() {
		return CUTOUT;
	}

	public static RenderType cutoutMipped() {
		return CUTOUT_MIPPED;
	}

	public static RenderType translucent() {
		return TRANSLUCENT;
	}

	/// 替代已删除的 {@code RenderType.chunkBufferLayers()}：方块层只剩三档。
	public static java.util.List<RenderType> blockLayers() {
		return java.util.List.of(SOLID, CUTOUT_MIPPED, TRANSLUCENT);
	}

	/// 方块模型四边形的 {@link net.minecraft.client.renderer.chunk.ChunkSectionLayer} 与实际 RenderType 的映射。
	public static net.minecraft.client.renderer.chunk.ChunkSectionLayer sectionLayer(RenderType type) {
		if (type == TRANSLUCENT)
			return net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRANSLUCENT;
		if (type == CUTOUT || type == CUTOUT_MIPPED)
			return net.minecraft.client.renderer.chunk.ChunkSectionLayer.CUTOUT;
		return net.minecraft.client.renderer.chunk.ChunkSectionLayer.SOLID;
	}

	public static RenderType entitySolidBlockMipped() {
		return ENTITY_SOLID_BLOCK_MIPPED;
	}

	public static RenderType entityCutoutBlockMipped() {
		return ENTITY_CUTOUT_BLOCK_MIPPED;
	}

	public static RenderType entityTranslucentBlockMipped() {
		return ENTITY_TRANSLUCENT_BLOCK_MIPPED;
	}

	public static RenderType itemGlowingSolid() {
		return ITEM_GLOWING_SOLID;
	}

	public static RenderType itemGlowingTranslucent() {
		return ITEM_GLOWING_TRANSLUCENT;
	}

	public static RenderType additive() {
		return ADDITIVE;
	}

	public static RenderType chain(Identifier location) {
		return CHAIN.apply(location);
	}

	private static RenderType blockType(RenderPipeline pipeline, String name, boolean sortOnUpload, boolean mipmaps) {
		RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline)
			.withTexture(BLOCK_ATLAS_SAMPLER, TextureAtlas.LOCATION_BLOCKS, () -> RenderSystem.getSamplerCache()
				.getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
					mipmaps ? FilterMode.LINEAR : FilterMode.NEAREST,
					// **放大必须用 NEAREST**（最近邻）。
					//
					// mc26.3：原版给方块图集生成的 sampler 是
					//   缩小 LINEAR / 放大 NEAREST（见 ReloadableTexture#setSampler：
					//   缩小用 LINEAR，TextureContents.blur() 决定放大用 LINEAR 还是 NEAREST，
					//   而方块图集不是 blur 的 ⇒ 放大 = NEAREST）。
					//
					// 端口之前在这里写死「放大也用 LINEAR」⇒ 像素 art 被线性插值 ⇒
					// 直角变圆角 + 精灵边缘出现裂缝（相邻像素互相渗色）。
					// 这与游戏设置里的「纹理过滤 / RGSS」无关 —— 那是**图集烘焙期**的
					// 处理，这里是**采样期**的放大过滤，所以关掉 RGSS 也救不回来。
					FilterMode.NEAREST,
					mipmaps))
			.useLightmap()
			.useOverlay()
			.affectsCrumbling()
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE);
		if (sortOnUpload)
			setup.sortOnUpload();
		return RenderType.create(Create.asResource(name)
			.toString(), setup.createRenderSetup());
	}

	private static RenderType entityType(RenderPipeline pipeline, String name, boolean sortOnUpload) {
		RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline)
			.withTexture(BLOCK_ATLAS_SAMPLER, TextureAtlas.LOCATION_BLOCKS, () -> RenderSystem.getSamplerCache()
				.getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
					// 缩小 LINEAR / 放大 NEAREST —— 与原版方块图集一致（见 blockType 的说明）
					FilterMode.LINEAR, FilterMode.NEAREST,
					true))
			.useLightmap()
			.useOverlay()
			.affectsCrumbling()
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE);
		if (sortOnUpload)
			setup.sortOnUpload();
		return RenderType.create(Create.asResource(name)
			.toString(), setup.createRenderSetup());
	}

	// TODO(mc26.3): 26.3 的 additive 混合需要注册一条自定义 RenderPipeline，这里先退化为半透明方块管线。
	private static RenderType createAdditive() {
		return blockType(RenderPipelines.TRANSLUCENT_BLOCK, "additive", true, false);
	}

	private static RenderType getTrainMap(Identifier locationIn, boolean linearFiltering) {
		return RenderType.create(Create.asResource("train_map")
			.toString(), RenderSetup.builder(RenderPipelines.GUI_TEXTURED)
				.withTexture(BLOCK_ATLAS_SAMPLER, locationIn, () -> RenderSystem.getSamplerCache()
					.getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
						linearFiltering ? FilterMode.LINEAR : FilterMode.NEAREST,
						linearFiltering ? FilterMode.LINEAR : FilterMode.NEAREST, false))
				.createRenderSetup());
	}
}
