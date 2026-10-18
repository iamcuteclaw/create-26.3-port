package com.simibubi.create.content.logistics.funnel;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.data.SpecialBlockStateGen;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

import com.simibubi.create.foundation.data.BlockStateGen;
import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.ModelDraft;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class FunnelGenerator extends SpecialBlockStateGen {

	private String type;
	private Identifier blockTexture;
	private boolean hasFilter;

	public FunnelGenerator(String type, boolean hasFilter) {
		this.type = type;
		this.hasFilter = hasFilter;
		this.blockTexture = Create.asResource("block/" + type + "_block");
	}

	@Override
	protected int getXRotation(BlockState state) {
		return state.getValue(FunnelBlock.FACING) == Direction.DOWN ? 180 : 0;
	}

	@Override
	protected int getYRotation(BlockState state) {
		return horizontalAngle(state.getValue(FunnelBlock.FACING)) + 180;
	}

	@Override
	public <T extends Block> MultiVariant getModel(DataGenContext<Block, T> c, RegistrateBlockModelGenerator p,
		BlockState s) {
		String prefix = "block/funnel/";
		String powered = s.getValue(FunnelBlock.POWERED) ? "_powered" : "_unpowered";
		String closed = s.getValue(FunnelBlock.POWERED) ? "_closed" : "_open";
		String extracting = s.getValue(FunnelBlock.EXTRACTING) ? "_push" : "_pull";
		Direction facing = s.getValue(FunnelBlock.FACING);
		boolean horizontal = facing.getAxis()
			.isHorizontal();
		String parent = horizontal ? "horizontal" : hasFilter ? "vertical" : "vertical_filterless";

		ModelDraft model = BlockStateGen.models(p)
			.withExistingParent("block/" + type + "_funnel_" + parent + extracting + powered,
				p.modLoc(prefix + "block_" + parent))
			.texture("particle", blockTexture)
			.texture("base", p.modLoc(prefix + type + "_funnel"))
			.texture("redstone", p.modLoc(prefix + type + "_funnel" + powered))
			.texture("direction", p.modLoc(prefix + type + "_funnel" + extracting));

		if (horizontal)
			return model.texture("block", blockTexture)
				.build();

		return model.texture("frame", p.modLoc(prefix + type + "_funnel_frame"))
			.texture("open", p.modLoc(prefix + "funnel" + closed))
			.build();
	}

	public static NonNullBiConsumer<DataGenContext<Item, FunnelItem>, RegistrateItemModelGenerator> itemModel(
		String type) {
		String prefix = "block/funnel/";
		Identifier blockTexture = Create.asResource("block/" + type + "_block");
		return (c, p) -> {
			AssetLookup.itemDraft(p, "item/" + type + "_funnel")
				.parent(p.modLoc("block/funnel/item"))
				.texture("particle", blockTexture)
				.texture("block", blockTexture)
				.texture("base", p.modLoc(prefix + type + "_funnel"))
				.texture("direction", p.modLoc(prefix + type + "_funnel_neutral"))
				.texture("redstone", p.modLoc(prefix + type + "_funnel_unpowered"))
				.build(c.getEntry());
		};
	}

}
