package com.simibubi.create.content.kinetics.speedController;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import com.simibubi.create.foundation.render.CreateBuffers;
import net.createmod.catnip.api.client.render.CachedBuffers;
import com.simibubi.create.foundation.render.CreateBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import com.simibubi.create.foundation.render.DeferredBufferSource;
import com.simibubi.create.foundation.render.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.simibubi.create.foundation.render.LightHelper;

public class SpeedControllerRenderer extends SmartBlockEntityRenderer<SpeedControllerBlockEntity> {

	public SpeedControllerRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void renderSafe(SpeedControllerBlockEntity blockEntity, float partialTicks, PoseStack ms,
		DeferredBufferSource buffer, int light, int overlay) {
		super.renderSafe(blockEntity, partialTicks, ms, buffer, light, overlay);

		// mc26.3: Sheets.solidBlockSheet() was removed, RenderTypes.solid() is Create's replacement
		VertexConsumer builder = buffer.getBuffer(RenderTypes.solid());
		if (!VisualizationManager.supportsVisualization(blockEntity.getLevel())) {
			KineticBlockEntityRenderer.renderRotatingBuffer(blockEntity, getRotatedModel(blockEntity), ms, builder, light);
		}

		if (!blockEntity.hasBracket)
			return;

		BlockPos pos = blockEntity.getBlockPos();
		Level world = blockEntity.getLevel();
		BlockState blockState = blockEntity.getBlockState();
		boolean alongX = blockState.getValue(SpeedControllerBlock.HORIZONTAL_AXIS) == Axis.X;

		CreateBuffer bracket = CreateBuffers.partial(AllPartialModels.SPEED_CONTROLLER_BRACKET, blockState);
		bracket.translate(0, 1, 0);
		bracket.rotateCentered(
				(float) (alongX ? Math.PI : Math.PI / 2), Direction.UP);
		bracket.light(LightHelper.getLightColor(world, pos.above()));
		bracket.renderInto(ms, builder);
	}

	private CreateBuffer getRotatedModel(SpeedControllerBlockEntity blockEntity) {
		return CreateBuffers.wrap(CachedBuffers.block(KineticBlockEntityRenderer.KINETIC_BLOCK,
			KineticBlockEntityRenderer.shaft(KineticBlockEntityRenderer.getRotationAxisOf(blockEntity))));
	}

}
