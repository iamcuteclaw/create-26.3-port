package com.simibubi.create.content.logistics.tableCloth;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.SimpleModelPart;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Appends fabric corner pieces to a table cloth and culls the sides that neighbour a solid block.
 */
public class TableClothModel extends WrappedBlockModel {

	private static final Map<TableClothBlock, List<List<BakedQuad>>> CORNERS = new HashMap<>();

	public TableClothModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	public static void reload() {
		CORNERS.clear();
	}

	@Override
	public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
		return original.particleMaterial(level, pos, state);
	}

	private List<BakedQuad> getCorner(TableClothBlock block, int corner, RandomSource rand,
		TextureAtlasSprite targetSprite) {
		if (!CORNERS.containsKey(block)) {
			List<List<BakedQuad>> list = new ArrayList<>();
			for (PartialModel pm : List.of(AllPartialModels.TABLE_CLOTH_SW, AllPartialModels.TABLE_CLOTH_NW,
				AllPartialModels.TABLE_CLOTH_NE, AllPartialModels.TABLE_CLOTH_SE))
				list.add(getCornerQuads(rand, targetSprite, pm));
			CORNERS.put(block, list);
		}
		return CORNERS.get(block)
			.get(corner);
	}

	private List<BakedQuad> getCornerQuads(RandomSource rand, TextureAtlasSprite targetSprite, PartialModel pm) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		pm.get()
			.collectParts(rand, parts);

		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : parts) {
			for (BakedQuad quad : part.getQuads(null))
				quads.add(BakedQuadHelper.swapSprite(quad, BakedQuadHelper.getSprite(quad), targetSprite));
		}
		return quads;
	}

	private static EnumSet<Direction> culledSides(BlockAndTintGetter level, BlockPos pos, BlockState state) {
		EnumSet<Direction> culled = EnumSet.noneOf(Direction.class);
		for (Direction side : Iterate.horizontalDirections) {
			BlockPos neighbourPos = pos.relative(side);
			if (!Block.shouldRenderFace(level, pos, state, level.getBlockState(neighbourPos), side))
				culled.add(side);
		}
		return culled;
	}

	@Nullable
	private static TableClothBlock clothBlock(BlockState state) {
		return state != null && state.getBlock() instanceof TableClothBlock dcb ? dcb : null;
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		List<BlockStateModelPart> base = collectOriginal(level, pos, state, random);
		EnumSet<Direction> culled = culledSides(level, pos, state);
		TableClothBlock clothBlock = clothBlock(state);
		TextureAtlasSprite targetSprite = original.particleMaterial(level, pos, state)
			.sprite();

		List<BakedQuad> unculled = new ArrayList<>();
		for (BlockStateModelPart part : base)
			unculled.addAll(part.getQuads(null));

		Map<Direction, List<BakedQuad>> culledQuads = new EnumMap<>(Direction.class);
		for (Direction side : Iterate.directions) {
			List<BakedQuad> quads = new ArrayList<>();
			for (BlockStateModelPart part : base)
				quads.addAll(part.getQuads(side));

			if (side.getAxis() != Axis.Y && clothBlock != null && !culled.contains(side.getClockWise()))
				quads.addAll(getCorner(clothBlock, side.get2DDataValue(), random, targetSprite));

			culledQuads.put(side, quads);
		}

		output.add(SimpleModelPart.of(unculled, culledQuads, false,
			original.particleMaterial(level, pos, state)));
	}

}
