package com.simibubi.create.content.redstone.diodes;

import java.util.ArrayList;
import java.util.List;

import com.tterrag.registrate.providers.DataGenContext;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ToggleLatchGenerator extends AbstractDiodeGenerator {

	@Override
	protected <T extends Block> List<MultiVariant> createModels(DataGenContext<Block, T> ctx, com.simibubi.create.foundation.data.ModelProvider prov) {
		String name = ctx.getName();
		List<MultiVariant> models = new ArrayList<>(4);
		Identifier off = existing("latch_off");
		Identifier on = existing("latch_on");

		models.add(prov.getExistingFile(off));
		models.add(prov.withExistingParent(name + "_off_powered", off)
			.texture("top", texture(ctx, "powered")).build());
		models.add(prov.getExistingFile(on));
		models.add(prov.withExistingParent(name + "_on_powered", on)
			.texture("top", texture(ctx, "powered_powering")).build());

		return models;
	}

	@Override
	protected int getModelIndex(BlockState state) {
		return (state.getValue(ToggleLatchBlock.POWERING) ? 2 : 0) + (state.getValue(ToggleLatchBlock.POWERED) ? 1 : 0);
	}

}
