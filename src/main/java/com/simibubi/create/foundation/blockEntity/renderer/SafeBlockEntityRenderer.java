package com.simibubi.create.foundation.blockEntity.renderer;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.CachedRenderBBBlockEntity;
import com.simibubi.create.foundation.render.DeferredBufferSource;

import net.createmod.ponder.api.client.level.PonderLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 26.3 的 {@link BlockEntityRenderer} 拆成了 extract/submit 两段（<em>render state</em> 架构）。
 * <p>
 * Create 的渲染器有一百多个，逐个拆状态类是巨大工作量，且绘制逻辑本身没有变化。
 * 这里做一层桥接：{@link State} 记住方块实体与 partialTick，真正的绘制仍然在
 * {@link #renderSafe} 里完成（延迟到 submit 阶段），顶点经由 {@link DeferredBufferSource}
 * 收集后一次性提交。
 */
public abstract class SafeBlockEntityRenderer<T extends BlockEntity>
	implements BlockEntityRenderer<T, SafeBlockEntityRenderer.State<T>> {

	/** 桥接用的渲染状态：只携带原版渲染器需要的最小上下文。 */
	public static class State<T extends BlockEntity> extends BlockEntityRenderState {
		public @Nullable T blockEntity;
		public float partialTicks;
		public Vec3 cameraPosition = Vec3.ZERO;
	}

	@Override
	public State<T> createRenderState() {
		return new State<>();
	}

	@Override
	public void extractRenderState(T be, State<T> state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderState.extractBase(be, state, breakProgress);
		state.blockEntity = be;
		state.partialTicks = partialTicks;
		state.cameraPosition = cameraPosition;
	}

	@Override
	public final void submit(State<T> state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		T be = state.blockEntity;
		if (be == null || isInvalid(be))
			return;
		// Vulkan 实例化路径接管：旋转运动学家族的 BER 在这里统一让位（见 VulkanProbe#prepareFrame
		// 的 handledPositions）。放在基类比 per-renderer mixin 覆盖面大，且 Ponder / contraption
		// 的虚拟世界本来就不进 VulkanProbe 的扫描（它只看 LevelRenderState），互不干扰。
		if (com.simibubi.create.compat.vulkan.VulkanProbe.handles(be))
			return;
		DeferredBufferSource bufferSource = new DeferredBufferSource();
		renderSafe(be, state.partialTicks, ms, bufferSource, state.lightCoords, OverlayTexture.NO_OVERLAY);
		bufferSource.submit(collector, ms);
	}

	protected abstract void renderSafe(T be, float partialTicks, PoseStack ms, DeferredBufferSource bufferSource,
		int light, int overlay);

	public boolean isInvalid(T be) {
		return !be.hasLevel() || be.getBlockState()
			.getBlock() == Blocks.AIR;
	}

	public boolean shouldCullItem(Vec3 itemPos, Level level) {
		if (level instanceof PonderLevel)
			return false;

		// mc26.3: frustum management moved from LevelRenderer to Camera, which exposes it publicly
		// via Camera#getCapturedFrustum() / Camera#getCullFrustum() -- LevelRendererAccessor is gone.
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		Frustum frustum = camera.getCapturedFrustum() != null ?
			camera.getCapturedFrustum() :
			camera.getCullFrustum();

		AABB itemBB = new AABB(
			itemPos.x - 0.25,
			itemPos.y - 0.25,
			itemPos.z - 0.25,
			itemPos.x + 0.25,
			itemPos.y + 0.25,
			itemPos.z + 0.25
		);

		return !frustum.isVisible(itemBB);
	}

	@Override
	public @NotNull AABB getRenderBoundingBox(@NotNull T blockEntity) {
		if (blockEntity instanceof CachedRenderBBBlockEntity cbe)
			return cbe.getRenderBoundingBox();

		return BlockEntityRenderer.super.getRenderBoundingBox(blockEntity);
	}
}
