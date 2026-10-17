package com.simibubi.create.content.trains.track;

import java.util.List;
import java.util.function.UnaryOperator;

import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.SimpleModelPart;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.model.data.ModelData;

/**
 * Tilts the track geometry when the block entity sits on an ascending slope.
 */
public class TrackModel extends WrappedBlockModel {

	public TrackModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		ModelData data = level.getModelData(pos);
		if (!data.has(TrackBlockEntityTilt.ASCENDING_PROPERTY)) {
			super.collectParts(level, pos, state, random, output);
			return;
		}

		double angleIn = data.get(TrackBlockEntityTilt.ASCENDING_PROPERTY);
		double angle = Math.abs(angleIn);
		boolean flip = angleIn < 0;

		TrackShape trackShape = state.getValue(TrackBlock.SHAPE);
		double hAngle = switch (trackShape) {
			case XO -> 0;
			case PD -> 45;
			case ZO -> 90;
			case ND -> 135;
			default -> 0;
		};

		Vec3 verticalOffset = new Vec3(0, -0.25, 0);
		Vec3 diagonalRotationPoint =
			(trackShape == TrackShape.ND || trackShape == TrackShape.PD) ? new Vec3((Mth.SQRT_OF_TWO - 1) / 2, 0, 0)
				: Vec3.ZERO;

		UnaryOperator<Vec3> transform = v -> {
			v = v.add(verticalOffset);
			v = VecHelper.rotateCentered(v, hAngle, Axis.Y);
			v = v.add(diagonalRotationPoint);
			v = VecHelper.rotate(v, angle, Axis.Z);
			v = v.subtract(diagonalRotationPoint);
			v = VecHelper.rotateCentered(v, -hAngle + (flip ? 180 : 0), Axis.Y);
			v = v.subtract(verticalOffset);
			return v;
		};

		for (BlockStateModelPart part : collectOriginal(level, pos, state, random))
			output.add(SimpleModelPart.transform(part, quad -> transform(quad, transform)));
	}

	private static BakedQuad transform(BakedQuad quad, UnaryOperator<Vec3> transform) {
		Vec3[] positions = new Vec3[BakedQuadHelper.VERTEX_COUNT];
		for (int i = 0; i < BakedQuadHelper.VERTEX_COUNT; i++)
			positions[i] = transform.apply(BakedQuadHelper.getVec3(quad, i));
		return BakedQuadHelper.withPositions(quad, positions);
	}

}
