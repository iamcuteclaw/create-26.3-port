package com.simibubi.create.content.decoration.bracket;

import com.simibubi.create.foundation.data.DirectionalAxisBlockStateGen;
import com.tterrag.registrate.builders.ItemBuilder;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullFunction;

import java.util.Optional;

import com.simibubi.create.foundation.data.BlockStateGen;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class BracketGenerator extends DirectionalAxisBlockStateGen {

	private String material;

	public BracketGenerator(String material) {
		this.material = material;
	}

	@Override
	public <T extends Block> String getModelPrefix(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		BlockState state) {
		return "";
	}

	@Override
	public <T extends Block> MultiVariant getModel(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov,
		BlockState state) {
		String type = state.getValue(BracketBlock.TYPE)
			.getSerializedName();
		boolean vertical = state.getValue(BracketBlock.FACING)
			.getAxis()
			.isVertical();

		String path = "block/bracket/" + type + "/" + (vertical ? "ground" : "wall");

		return BlockStateGen.models(prov)
			.withExistingParent(path + "_" + material, prov.modLoc(path))
			.texture("bracket", prov.modLoc("block/bracket_" + material))
			.texture("plate", prov.modLoc("block/bracket_plate_" + material)).build();
	}

	public static <I extends BlockItem, P> NonNullFunction<ItemBuilder<I, P>, P> itemModel(String material) {
		// mc26.3: ItemModelGenerators no longer exposes withExistingParent; generate the model through a
		// ModelTemplate (parent + textures) and point the item at it.
		return b -> b.model(() -> (c, p) -> {
			TextureSlot bracketSlot = TextureSlot.create("bracket");
			TextureSlot plateSlot = TextureSlot.create("plate");
			Identifier location = ModelLocationUtils.getModelLocation(c.get());
			new ModelTemplate(Optional.of(p.modLoc("block/bracket/item")), Optional.empty(), bracketSlot, plateSlot)
				.create(location, new TextureMapping()
					.put(bracketSlot, new Material(p.modLoc("block/bracket_" + material)))
					.put(plateSlot, new Material(p.modLoc("block/bracket_plate_" + material))), p.modelOutput);
			p.createWithExistingModel(c.get(), location);
		})
			.build();
	}

}
