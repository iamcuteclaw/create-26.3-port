package com.simibubi.create.content.decoration.copycat;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.SimpleModelPart;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

/**
 * Base for the copycat family: renders the "material" block state stored on the block entity instead of the
 * copycat's own geometry, cropped to the copycat shape.
 * <p>
 * 26.3 removed {@code BakedModel#getModelData}. The world-dependent inputs (material, occlusion, neighbour
 * filter) are gathered in {@link #collectParts(BlockAndTintGetter, BlockPos, BlockState, RandomSource, List)},
 * and material geometry is baked by calling {@code collectParts} on the material's model with a filtered
 * world view.
 */
public abstract class CopycatModel extends WrappedBlockModel {

	public static final ModelProperty<BlockState> MATERIAL_PROPERTY = new ModelProperty<>();

	public CopycatModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		if (!(state.getBlock() instanceof CopycatBlock copycatBlock)) {
			original.collectParts(level, pos, state, random, output);
			return;
		}

		BlockState material = getMaterial(level, pos);
		OcclusionData occlusionData = new OcclusionData();
		gatherOcclusionData(level, pos, state, material, occlusionData, copycatBlock);

		BlockAndTintGetter materialLevel = new FilteredBlockAndTintGetter(level,
			targetPos -> copycatBlock.canConnectTexturesToward(level, pos, targetPos, state));

		boolean emissive = material.emissiveRendering(level, pos);

		List<BakedQuad> unculled = new ArrayList<>(getCroppedQuads(state, null, random, material, materialLevel, pos));
		Map<Direction, List<BakedQuad>> culled = new EnumMap<>(Direction.class);

		for (Direction side : Iterate.directions) {
			List<BakedQuad> quads;
			if (copycatBlock.shouldFaceAlwaysRender(state, side)) {
				// Rubidium/Embeddium render these during the unculled pass, to avoid being culled away
				quads = List.of();
				unculled.addAll(getCroppedQuads(state, side, random, material, materialLevel, pos));
			} else if (occlusionData.isOccluded(side)) {
				quads = getBaseQuads(level, pos, state, random, side);
			} else {
				quads = getCroppedQuads(state, side, random, material, materialLevel, pos);
			}
			culled.put(side, quads);
		}

		if (emissive) {
			unculled = emissive(unculled);
			culled.replaceAll((side, quads) -> emissive(quads));
		}

		output.add(SimpleModelPart.of(unculled, culled, useAmbientOcclusionForMaterials(),
			particleMaterial(level, pos, state)));
	}

	private static List<BakedQuad> emissive(List<BakedQuad> quads) {
		List<BakedQuad> result = new ArrayList<>(quads.size());
		for (BakedQuad quad : quads)
			result.add(BakedQuadHelper.withMaxEmissivity(quad));
		return result;
	}

	private List<BakedQuad> getBaseQuads(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		@Nullable Direction side) {
		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : collectOriginal(level, pos, state, random))
			quads.addAll(part.getQuads(side));
		return quads;
	}

	/** Ambient occlusion flag used for the rebuilt part; {@link CopycatBarsModel} turns it off. */
	protected boolean useAmbientOcclusionForMaterials() {
		return true;
	}

	@Override
	public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
		return particleMaterialOf(getMaterial(level, pos), level, pos);
	}

	@Override
	public Material.Baked particleMaterial() {
		return particleMaterialOf(AllBlocks.COPYCAT_BASE.getDefaultState(), null, null);
	}

	protected Material.Baked particleMaterialOf(BlockState material, @Nullable BlockAndTintGetter level,
		@Nullable BlockPos pos) {
		BlockStateModel model = getModelOf(material);
		return level == null || pos == null ? model.particleMaterial()
			: model.particleMaterial(level, pos, material);
	}

	private void gatherOcclusionData(BlockAndTintGetter level, BlockPos pos, BlockState state, BlockState material,
		OcclusionData occlusionData, CopycatBlock copycatBlock) {
		MutableBlockPos mutablePos = new MutableBlockPos();
		for (Direction face : Iterate.directions) {

			// Rubidium: Run an additional IForgeBlock.hidesNeighborFace check because it
			// seems to be missing in Block.shouldRenderFace
			MutableBlockPos neighbourPos = mutablePos.setWithOffset(pos, face);
			BlockState neighbourState = level.getBlockState(neighbourPos);
			if (state.supportsExternalFaceHiding()
				&& neighbourState.hidesNeighborFace(level, neighbourPos, state, face.getOpposite())) {
				occlusionData.occlude(face);
				continue;
			}

			if (!copycatBlock.canFaceBeOccluded(state, face))
				continue;
			if (!Block.shouldRenderFace(level, pos, material, neighbourState, face))
				occlusionData.occlude(face);
		}
	}

	/**
	 * Collects the geometry of the block state this copycat is imitating, for a single face.
	 */
	protected List<BakedQuad> materialQuads(BlockState material, @Nullable Direction side, RandomSource rand,
		BlockAndTintGetter level, BlockPos pos) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		getModelOf(material).collectParts(level, pos, material, rand, parts);
		if (parts.isEmpty())
			return List.of();
		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : parts)
			quads.addAll(part.getQuads(side));
		return quads;
	}

	/**
	 * The returned list must not be mutated.
	 */
	protected abstract List<BakedQuad> getCroppedQuads(BlockState state, @Nullable Direction side, RandomSource rand,
		BlockState material, BlockAndTintGetter level, BlockPos pos);

	@NotNull
	public static BlockState getMaterial(@Nullable BlockAndTintGetter level, BlockPos pos) {
		if (level != null && pos != null) {
			ModelData data = level.getModelData(pos);
			BlockState material = data.get(MATERIAL_PROPERTY);
			if (material != null)
				return material;
		}
		return AllBlocks.COPYCAT_BASE.getDefaultState();
	}

	public static BlockStateModel getModelOf(BlockState state) {
		return Minecraft.getInstance()
			.getModelManager()
			.getBlockStateModelSet()
			.get(state);
	}

	private static class OcclusionData {
		private final boolean[] occluded;

		public OcclusionData() {
			occluded = new boolean[6];
		}

		public void occlude(Direction face) {
			occluded[face.get3DDataValue()] = true;
		}

		public boolean isOccluded(@Nullable Direction face) {
			return face != null && occluded[face.get3DDataValue()];
		}
	}

}
