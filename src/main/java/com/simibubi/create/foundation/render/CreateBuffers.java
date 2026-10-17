package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 26.3 的 {@link CachedBuffers} 只剩 {@code block}/{@code blockStateModel} 两个入口，
 * Create 里大量使用的 {@code partial}/{@code partialFacing} 在这里补齐。
 * <p>
 * 朝向旋转现在必须写进缓冲区自带的 {@link PoseStack}（{@code getTransforms()}），
 * 因为 {@link SuperByteBuffer} 已不再提供 {@code rotateToFace} 之类的链式方法。
 */
public class CreateBuffers {

	public static CreateBuffer partial(PartialModel model, BlockState referenceState) {
		return wrap(CachedBuffers.blockStateModel(model.get(), referenceState));
	}

	public static CreateBuffer block(BlockState state) {
		return wrap(CachedBuffers.block(state));
	}

	public static CreateBuffer blockStateModel(BlockStateModel model, BlockState referenceState) {
		return wrap(CachedBuffers.blockStateModel(model, referenceState));
	}

	public static CreateBuffer partialFacing(PartialModel model, BlockState referenceState, Direction facing) {
		return rotateToFace(partial(model, referenceState), facing, 0);
	}

	public static CreateBuffer partialFacingVertical(PartialModel model, BlockState referenceState, Direction facing) {
		return rotateToFace(partial(model, referenceState), facing, 90);
	}

	public static CreateBuffer rotateToFace(CreateBuffer buffer, Direction facing, float extraVertical) {
		PoseStack transforms = buffer.getTransforms();
		transforms.translate(0.5, 0.5, 0.5);
		transforms.rotateDegrees(Axis.YP, AngleHelper.horizontalAngle(facing));
		transforms.rotateDegrees(Axis.XP, AngleHelper.verticalAngle(facing) + extraVertical);
		transforms.translate(-0.5, -0.5, -0.5);
		return buffer;
	}

	public static CreateBuffer wrap(SuperByteBuffer buffer) {
		return buffer instanceof CreateBuffer createBuffer ? createBuffer : new CreateBuffer(buffer);
	}

}
