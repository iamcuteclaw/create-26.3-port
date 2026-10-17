package com.simibubi.create.content.fluids;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes.ComponentPartials;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.model.SimpleModelPart;
import com.simibubi.create.foundation.model.WrappedBlockModel;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Appends rim attachments, the casing and the bracket to a fluid pipe's geometry.
 * <p>
 * The attachment layout used to travel through {@code ModelData}; on 26.3 it is recomputed directly from the
 * block entity inside {@code collectParts}.
 */
public class PipeAttachmentModel extends WrappedBlockModel {

	private final boolean ao;

	public static PipeAttachmentModel withAO(BlockStateModel template) {
		return new PipeAttachmentModel(template, true);
	}

	public static PipeAttachmentModel withoutAO(BlockStateModel template) {
		return new PipeAttachmentModel(template, false);
	}

	public PipeAttachmentModel(BlockStateModel template, boolean ao) {
		super(template);
		this.ao = ao;
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> output) {
		List<BlockStateModelPart> collected = new java.util.ArrayList<>();
		original.collectParts(level, pos, state, random, collected);

		FluidTransportBehaviour transport = BlockEntityBehaviour.get(level, pos, FluidTransportBehaviour.TYPE);
		BracketedBlockEntityBehaviour bracket = BlockEntityBehaviour.get(level, pos, BracketedBlockEntityBehaviour.TYPE);

		if (bracket != null) {
			BlockState bracketState = bracket.getBracket();
			if (bracketState != null)
				modelOf(bracketState).collectParts(level, pos, bracketState, random, collected);
		}

		if (transport != null) {
			for (Direction d : Iterate.directions) {
				AttachmentTypes type = transport.getRenderedRimAttachment(level, pos, state, d);
				for (ComponentPartials partial : type.partials)
					AllPartialModels.PIPE_ATTACHMENTS.get(partial)
						.get(d)
						.get()
						.collectParts(level, pos, state, random, collected);
			}
		}

		if (FluidPipeBlock.shouldDrawCasing(level, pos, state))
			AllPartialModels.FLUID_PIPE_CASING.get()
				.collectParts(level, pos, state, random, collected);

		for (BlockStateModelPart part : collected)
			output.add(ao ? SimpleModelPart.withAmbientOcclusion(part, true) : part);
	}

	private static BlockStateModel modelOf(BlockState state) {
		return Minecraft.getInstance()
			.getModelManager()
			.getBlockStateModelSet()
			.get(state);
	}

}
