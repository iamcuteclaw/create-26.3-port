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
		// 旋转轴由 KineticBlockEntityRenderer 统一决定：
		//   曲柄手柄是 partialFacing 出来的（模型自身轴 = +Z = SOUTH），
		//   动画必须在**模型空间**绕该轴转（见 KineticBlockEntityRenderer#kineticRotationTransform）。
		// 这里不要再传额外的 rotationDirection 覆盖它。
		kineticRotationTransform(be.getRenderedHandle(), be, facing.getAxis(),
			AngleHelper.rad(be.getIndependentAngle(partialTicks)), light)
			.renderInto(ms, buffer.getBuffer(RenderTypes.solid()));
	}

}
