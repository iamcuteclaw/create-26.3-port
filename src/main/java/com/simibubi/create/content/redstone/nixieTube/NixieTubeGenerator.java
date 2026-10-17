package com.simibubi.create.content.redstone.nixieTube;

import com.simibubi.create.content.redstone.nixieTube.DoubleFaceAttachedBlock.DoubleAttachFace;
import com.simibubi.create.foundation.data.SpecialBlockStateGen;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;

import com.simibubi.create.foundation.data.BlockStateGen;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class NixieTubeGenerator extends SpecialBlockStateGen {

	@Override
	protected int getXRotation(BlockState state) {
		return state.getValue(NixieTubeBlock.FACE)
			.xRot();
	}

	@Override
	protected int getYRotation(BlockState state) {
		DoubleAttachFace face = state.getValue(NixieTubeBlock.FACE);
		return horizontalAngle(state.getValue(NixieTubeBlock.FACING))
			+ (face == DoubleAttachFace.WALL || face == DoubleAttachFace.WALL_REVERSED ? 180 : 0);
	}

	@Override
	public <T extends Block> MultiVariant getModel(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		BlockState state) {
		return BlockStateGen.models(prov)
			.withExistingParent(ctx.getName(), prov.modLoc("block/nixie_tube/block")).build();
	}

}
