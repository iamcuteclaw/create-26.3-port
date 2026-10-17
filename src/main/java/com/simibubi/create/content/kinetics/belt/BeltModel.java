package com.simibubi.create.content.kinetics.belt;

import java.util.List;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity.CasingType;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.SimpleModelPart;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

public class BeltModel extends WrappedBlockModel {

	public static final ModelProperty<CasingType> CASING_PROPERTY = new ModelProperty<>();
	public static final ModelProperty<Boolean> COVER_PROPERTY = new ModelProperty<>();

	private static final SpriteShiftEntry SPRITE_SHIFT = AllSpriteShifts.ANDESIDE_BELT_CASING;

	public BeltModel(BlockStateModel template) {
		super(template);
	}

	@Override
	public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
		CasingType type = casingType(level, pos);
		if (type == null || type == CasingType.NONE || type == CasingType.BRASS)
			return super.particleMaterial(level, pos, state);
		return new Material.Baked(AllSpriteShifts.ANDESITE_CASING.getOriginal(), false);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		List<BlockStateModelPart> base = collectOriginal(level, pos, state, random);
		CasingType type = casingType(level, pos);
		boolean cover = Boolean.TRUE.equals(level.getModelData(pos)
			.get(COVER_PROPERTY));

		boolean brassCasing = type == CasingType.BRASS;
		if (type == null || type == CasingType.NONE || brassCasing && !cover) {
			output.addAll(base);
			return;
		}

		if (!brassCasing) {
			for (BlockStateModelPart part : base)
				output.add(SimpleModelPart.transform(part, BeltModel::shiftSprite));
		} else {
			output.addAll(base);
		}

		if (cover) {
			boolean alongX = state.getValue(BeltBlock.HORIZONTAL_FACING)
				.getAxis() == Axis.X;
			BlockStateModel coverModel =
				(brassCasing ? alongX ? AllPartialModels.BRASS_BELT_COVER_X : AllPartialModels.BRASS_BELT_COVER_Z
					: alongX ? AllPartialModels.ANDESITE_BELT_COVER_X : AllPartialModels.ANDESITE_BELT_COVER_Z).get();
			coverModel.collectParts(level, pos, state, random, output);
		}
	}

	private static CasingType casingType(BlockAndTintGetter level, BlockPos pos) {
		ModelData data = level.getModelData(pos);
		return data.get(CASING_PROPERTY);
	}

	private static BakedQuad shiftSprite(BakedQuad quad) {
		if (BakedQuadHelper.getSprite(quad) != SPRITE_SHIFT.getOriginal())
			return quad;
		return BakedQuadHelper.shift(quad, SPRITE_SHIFT);
	}

}
