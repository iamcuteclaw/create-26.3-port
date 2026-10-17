package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

/// 26.3 删除了 {@code BakedModel} / {@code BlockRenderDispatcher} / {@code ModelBlockRenderer#tesselateBlock}
/// 的旧签名：现在模型按状态烘焙成 {@link BlockStateModel}，几何体通过
/// {@code ModelBlockRenderer#tesselateBlock(BlockQuadOutput, ...)} 以「四边形 + QuadInstance」输出。
///
/// Create 的 contraption / schematic / 对称预览都需要把一批方块写进同一个缓冲区，
/// 这里把四边形转成 {@link VertexConsumer#putBakedQuad} 写出去，并按
/// {@link ChunkSectionLayer} 过滤（等价于旧版「按 RenderType 逐层 tessellate」）。
public final class BlockModelBufferer {

	private static final ThreadLocal<ModelBlockRenderer> RENDERER = ThreadLocal.withInitial(
		() -> new ModelBlockRenderer(true, true, Minecraft.getInstance()
			.getBlockColors()));

	/// 回放用的临时 pose：输出回调只给顶点坐标，需要自己叠加方块的平移。
	private static final ThreadLocal<PoseStack> SCRATCH = ThreadLocal.withInitial(PoseStack::new);

	private BlockModelBufferer() {
	}

	public static void bufferBlock(BlockAndLightGetter level, BlockPos pos, BlockState state, BlockStateModel model,
		PoseStack ms, VertexConsumer out, ChunkSectionLayer layer, long seed) {
		BlockAndTintGetter tintGetter = tintGetter(level);
		PoseStack scratch = SCRATCH.get();
		scratch.last()
			.set(ms.last());
		RENDERER.get()
			.tesselateBlock((x, y, z, quad, instance) -> {
				if (layer != null && quad.materialInfo()
					.layer() != layer)
					return;
				scratch.pushPose();
				scratch.translate(x, y, z);
				out.putBakedQuad(scratch.last(), quad, instance);
				scratch.popPose();
			}, 0, 0, 0, tintGetter, pos, state, model, seed);
	}

	public static BlockStateModel model(BlockState state) {
		return Minecraft.getInstance()
			.getModelManager()
			.getBlockStateModelSet()
			.get(state);
	}

	/// 26.3 的模型烘焙需要 {@link BlockAndTintGetter}（取染色/环境光），但 {@code Level} 本身只实现了
	/// {@link BlockAndLightGetter}；客户端世界是前者，虚拟世界/蓝图世界是后者。这里补一层适配。
	public static BlockAndTintGetter tintGetter(BlockAndLightGetter level) {
		if (level instanceof BlockAndTintGetter tintGetter)
			return tintGetter;
		return new TintGetterAdapter(level);
	}

	private record TintGetterAdapter(BlockAndLightGetter level) implements BlockAndTintGetter {
		@Override
		public CardinalLighting cardinalLighting() {
			return CardinalLighting.DEFAULT;
		}

		@Override
		public int getBlockTint(BlockPos pos, ColorResolver color) {
			return -1;
		}

		@Override
		public LevelLightEngine getLightEngine() {
			return level.getLightEngine();
		}

		@Override
		public int getHeight() {
			return level.getHeight();
		}

		@Override
		public int getMinY() {
			return level.getMinY();
		}

		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return level.getBlockEntity(pos);
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return level.getBlockState(pos);
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return level.getFluidState(pos);
		}
	}
}
