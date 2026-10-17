package com.simibubi.create.foundation.data;

import com.simibubi.create.Create;
import com.tterrag.registrate.builders.ItemBuilder;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullFunction;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

public class ModelGen {

	public static MultiVariant createOvergrown(DataGenContext<Block, ? extends Block> ctx,
		RegistrateBlockModelGenerator prov, Identifier block, Identifier overlay) {
		return createOvergrown(ctx, prov, block, block, block, overlay);
	}

	public static MultiVariant createOvergrown(DataGenContext<Block, ? extends Block> ctx,
		RegistrateBlockModelGenerator prov, Identifier side, Identifier top, Identifier bottom, Identifier overlay) {
		return BlockStateGen.model(() -> prov, ctx.getName())
			.parent(Create.asResource("block/overgrown"))
			.texture("particle", side)
			.texture("side", side)
			.texture("top", top)
			.texture("bottom", bottom)
			.texture("overlay", overlay)
			.build();
	}

	public static <I extends BlockItem, P> NonNullFunction<ItemBuilder<I, P>, P> customItemModel() {
		return b -> b.model(() -> AssetLookup::customItemModel)
			.build();
	}

	public static <I extends BlockItem, P> NonNullFunction<ItemBuilder<I, P>, P> customItemModel(String... path) {
		return b -> b.model(() -> AssetLookup.customBlockItemModel(path))
			.build();
	}

}
