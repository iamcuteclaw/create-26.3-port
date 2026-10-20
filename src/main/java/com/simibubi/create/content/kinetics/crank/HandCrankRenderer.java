package com.simibubi.create.content.kinetics.crank;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.math.AngleHelper;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.simibubi.create.foundation.render.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

public class HandCrankRenderer extends KineticBlockEntityRenderer<HandCrankBlockEntity> {

	public HandCrankRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(HandCrankBlockEntity be, float partialTicks, PoseStack ms, DeferredBufferSource buffer,
		int light, int overlay) {
		if (be.shouldRenderShaft())
			super.renderSafe(be, partialTicks, ms, buffer, light, overlay);

		if (VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		Direction facing = be.getBlockState()
			.getValue(FACING);
		// 旋转轴必须用**轴的正方向**：
		// - Flywheel 路径（HandCrankVisual）转的是 Direction.get(POSITIVE, facing.getAxis())
		// - 端口在 KineticBlockEntityRenderer 里新增的 getRotationDirection 会优先返回
		//   方块的 facing（可能是 DOWN/WEST），于是 facing 为负方向时整个旋转轴反了
		//   → **手柄的渲染方向与实际旋转方向相反**。
		// 这里显式指定正方向，与 Flywheel 路径保持一致（网络转向也以正方向为基准）。
		kineticRotationTransform(be.getRenderedHandle(), be, facing.getAxis(),
			AngleHelper.rad(be.getIndependentAngle(partialTicks)), light,
			Direction.get(Direction.AxisDirection.POSITIVE, facing.getAxis()))
			.renderInto(ms, buffer.getBuffer(RenderTypes.solid()));
	}

}
