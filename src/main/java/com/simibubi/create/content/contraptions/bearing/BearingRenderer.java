package com.simibubi.create.content.contraptions.bearing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.math.AngleHelper;
import com.simibubi.create.foundation.render.CreateBuffers;
import com.simibubi.create.foundation.render.CreateBuffer;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.simibubi.create.foundation.render.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public class BearingRenderer<T extends KineticBlockEntity & IBearingBlockEntity> extends KineticBlockEntityRenderer<T> {

	public BearingRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(T be, float partialTicks, PoseStack ms, DeferredBufferSource buffer,
		int light, int overlay) {

		if (VisualizationManager.supportsVisualization(be.getLevel())) return;

		super.renderSafe(be, partialTicks, ms, buffer, light, overlay);

		final Direction facing = be.getBlockState()
				.getValue(BlockStateProperties.FACING);
		PartialModel top =
				be.isWoodenTop() ? AllPartialModels.BEARING_TOP_WOODEN : AllPartialModels.BEARING_TOP;
		CreateBuffer superBuffer = CreateBuffers.partial(top, be.getBlockState());

		float interpolatedAngle = be.getInterpolatedAngle(partialTicks - 1);
		kineticRotationTransform(superBuffer, be, facing.getAxis(), (float) (interpolatedAngle / 180 * Math.PI), light);

		if (facing.getAxis()
				.isHorizontal())
			superBuffer.rotateCentered(
					AngleHelper.rad(AngleHelper.horizontalAngle(facing.getOpposite())), Direction.UP);
		superBuffer.rotateCentered(AngleHelper.rad(-90 - AngleHelper.verticalAngle(facing)), Direction.EAST);
		superBuffer.renderInto(ms, buffer.getBuffer(RenderTypes.solid()));
	}

	@Override
	protected CreateBuffer getRotatedModel(KineticBlockEntity be, BlockState state) {
		// 上游 1.21.1：BearingRenderer 用的是
		//   CachedBuffers.partialFacing(SHAFT_HALF, state, state.getValue(FACING).getOpposite())
		// 也就是说**轴指向 FACING 的反方向**。
		// （之前"统一去掉 getOpposite"的改动把这里改反了 —— 那是照着
		//   「模型几何伸出方向 = +Z」硬推的结论，但上游的 catnip partialFacing
		//   本身就含这层反向语义，不能凭几何另立标准。）
		return CreateBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state,
			state.getValue(BearingBlock.FACING)
				.getOpposite());
	}

}
