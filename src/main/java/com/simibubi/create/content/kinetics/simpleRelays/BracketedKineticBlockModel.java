package com.simibubi.create.content.kinetics.simpleRelays;

import java.util.List;

import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import net.createmod.catnip.impl.neoforge.render.VirtualRenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders the attached bracket instead of the block's own model, except for "virtual" (contraption /
 * schematic / ponder) renders, which fall back to the plain model.
 */
public class BracketedKineticBlockModel extends WrappedBlockModel {

	public BracketedKineticBlockModel(BlockStateModel template) {
		super(template);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		if (VirtualRenderHelper.isVirtual(level.getModelData(pos))) {
			original.collectParts(level, pos, state, random, output);
			return;
		}

		BracketedBlockEntityBehaviour attachmentBehaviour =
			BlockEntityBehaviour.get(level, pos, BracketedBlockEntityBehaviour.TYPE);
		BlockState bracket = attachmentBehaviour == null ? null : attachmentBehaviour.getBracket();
		if (bracket == null) {
			// No bracket: fall back to the block's own model (cogwheel, shaft, ...).
			original.collectParts(level, pos, state, random, output);
			return;
		}

		Minecraft.getInstance()
			.getModelManager()
			.getBlockStateModelSet()
			.get(bracket)
			.collectParts(level, pos, bracket, random, output);
	}

}
