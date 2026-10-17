package com.simibubi.create.foundation.block.connected;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.simibubi.create.content.decoration.copycat.CopycatBlock;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour.CTContext;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.SimpleModelPart;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Rewrites quad sprites according to {@link ConnectedTextureBehaviour}.
 * <p>
 * On 26.3 the world-dependent part (which CT variant applies to which face) is no longer smuggled through
 * {@code ModelData}; it is recomputed in {@link #collectParts(BlockAndTintGetter, BlockPos, BlockState,
 * RandomSource, List)}, which already receives level, pos and state.
 */
public class CTModel extends WrappedBlockModel {

	private final ConnectedTextureBehaviour behaviour;

	public CTModel(BlockStateModel originalModel, ConnectedTextureBehaviour behaviour) {
		super(originalModel);
		this.behaviour = behaviour;
	}

	public ConnectedTextureBehaviour getBehaviour() {
		return behaviour;
	}

	protected CTData createCTData(BlockAndTintGetter world, BlockPos pos, BlockState state) {
		CTData data = new CTData();
		MutableBlockPos mutablePos = new MutableBlockPos();
		for (Direction face : Iterate.directions) {
			BlockState actualState = world.getBlockState(pos);
			if (!behaviour.buildContextForOccludedDirections()
				&& !Block.shouldRenderFace(world, pos, state, world.getBlockState(mutablePos.setWithOffset(pos, face)),
					face)
				&& !(actualState.getBlock()instanceof CopycatBlock ufb && !ufb.canFaceBeOccluded(actualState, face)))
				continue;
			CTType dataType = behaviour.getDataType(world, pos, state, face);
			if (dataType == null)
				continue;
			CTContext context = behaviour.buildContext(world, pos, state, face, dataType.getContextRequirement());
			data.put(face, dataType.getTextureIndex(context));
		}
		return data;
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		List<BlockStateModelPart> base = collectOriginal(level, pos, state, random);
		if (base.isEmpty())
			return;

		CTData data = createCTData(level, pos, state);
		for (BlockStateModelPart part : base)
			output.add(SimpleModelPart.transform(part, quad -> applyCT(quad, state, random, data)));
	}

	protected BakedQuad applyCT(BakedQuad quad, BlockState state, RandomSource random, CTData data) {
		int index = data.get(quad.direction());
		if (index == -1)
			return quad;

		CTSpriteShiftEntry spriteShift = behaviour.getShift(state, random, quad.direction(),
			BakedQuadHelper.getSprite(quad));
		if (spriteShift == null)
			return quad;
		if (BakedQuadHelper.getSprite(quad) != spriteShift.getOriginal())
			return quad;

		return BakedQuadHelper.shift(quad, spriteShift, index);
	}

	protected static class CTData {
		private final int[] indices;

		public CTData() {
			indices = new int[6];
			Arrays.fill(indices, -1);
		}

		public void put(Direction face, int texture) {
			indices[face.get3DDataValue()] = texture;
		}

		public int get(Direction face) {
			return face == null ? -1 : indices[face.get3DDataValue()];
		}
	}

	/** Exposes the base geometry (without CT rewrite) for subclasses that want to append their own quads. */
	protected List<BakedQuad> collectBaseQuads(BlockAndTintGetter level, BlockPos pos, BlockState state,
		RandomSource random) {
		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : collectOriginal(level, pos, state, random))
			for (Direction direction : Iterate.directions)
				quads.addAll(part.getQuads(direction));
		return quads;
	}

}
