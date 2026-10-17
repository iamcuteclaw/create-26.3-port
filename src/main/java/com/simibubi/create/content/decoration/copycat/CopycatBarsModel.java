package com.simibubi.create.content.decoration.copycat;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.foundation.model.BakedQuadHelper;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

public class CopycatBarsModel extends CopycatModel {

	public CopycatBarsModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	protected boolean useAmbientOcclusionForMaterials() {
		return false;
	}

	@Override
	protected List<BakedQuad> getCroppedQuads(BlockState state, @Nullable Direction side, RandomSource rand,
		BlockState material, BlockAndTintGetter level, BlockPos pos) {
		List<BakedQuad> superQuads = new ArrayList<>();
		for (BlockStateModelPart part : collectOriginal(level, pos, state, rand))
			superQuads.addAll(part.getQuads(side));

		TextureAtlasSprite targetSprite = particleMaterialOf(material, level, pos).sprite();

		boolean vertical = state.getValue(CopycatPanelBlock.FACING)
			.getAxis() == Axis.Y;

		if (side != null && (vertical || side.getAxis() == Axis.Y)) {
			for (BakedQuad quad : materialQuads(material, null, rand, level, pos)) {
				if (quad.direction() != Direction.UP)
					continue;
				targetSprite = BakedQuadHelper.getSprite(quad);
				break;
			}
		}

		if (targetSprite == null)
			return superQuads;

		List<BakedQuad> quads = new ArrayList<>(superQuads.size());
		for (BakedQuad quad : superQuads)
			quads.add(BakedQuadHelper.swapSprite(quad, BakedQuadHelper.getSprite(quad), targetSprite));

		return quads;
	}

}
