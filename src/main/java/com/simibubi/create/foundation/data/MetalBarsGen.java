package com.simibubi.create.foundation.data;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST;

import java.util.function.Supplier;

import com.simibubi.create.AllTags.AllBlockTags;
import com.simibubi.create.Create;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.util.DataIngredient;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;


public class MetalBarsGen {

	public static <P extends IronBarsBlock> NonNullBiConsumer<DataGenContext<Block, P>, RegistrateBlockModelGenerator> barsBlockState(
		String name, boolean specialEdge) {
		return (c, p) -> {

			MultiVariant post_ends = barsSubModel(p, name, "post_ends", specialEdge);
			MultiVariant post = barsSubModel(p, name, "post", specialEdge);
			MultiVariant cap = barsSubModel(p, name, "cap", specialEdge);
			MultiVariant cap_alt = barsSubModel(p, name, "cap_alt", specialEdge);
			MultiVariant side = barsSubModel(p, name, "side", specialEdge);
			MultiVariant side_alt = barsSubModel(p, name, "side_alt", specialEdge);

			// 26.3: multipart models are a flat list of (optional condition, variants) entries
			// instead of the old builder-with-parts() chain. Rotations become VariantMutators.
			MultiPartGenerator parts = BlockStateGen.multipart(p, c.get())
				.with(post_ends)
				.with(BlockStateGen.condition(p).term(NORTH, false).term(EAST, false)
					.term(SOUTH, false).term(WEST, false), post)
				.with(BlockStateGen.condition(p).term(NORTH, true).term(EAST, false)
					.term(SOUTH, false).term(WEST, false), cap)
				.with(BlockStateGen.condition(p).term(NORTH, false).term(EAST, true)
					.term(SOUTH, false).term(WEST, false), BlockStateGen.rotateY(cap, 90))
				.with(BlockStateGen.condition(p).term(NORTH, false).term(EAST, false)
					.term(SOUTH, true).term(WEST, false), cap_alt)
				.with(BlockStateGen.condition(p).term(NORTH, false).term(EAST, false)
					.term(SOUTH, false).term(WEST, true), BlockStateGen.rotateY(cap_alt, 90))
				.with(BlockStateGen.condition(p).term(NORTH, true), side)
				.with(BlockStateGen.condition(p).term(EAST, true), BlockStateGen.rotateY(side, 90))
				.with(BlockStateGen.condition(p).term(SOUTH, true), side_alt)
				.with(BlockStateGen.condition(p).term(WEST, true), BlockStateGen.rotateY(side_alt, 90));

			BlockStateGen.accept(p, c.get(), parts);
		};
	}

	private static MultiVariant barsSubModel(RegistrateBlockModelGenerator p, String name, String suffix,
										  boolean specialEdge) {
		Identifier barsTexture = p.modLoc("block/bars/" + name + "_bars");
		Identifier edgeTexture = specialEdge ? p.modLoc("block/bars/" + name + "_bars_edge") : barsTexture;
		return BlockStateGen.models(p)
			.withExistingParent(name + "_" + suffix, p.modLoc("block/bars/" + suffix))
			.texture("bars", barsTexture)
			.texture("particle", barsTexture)
			.texture("edge", edgeTexture).build();
	}

	public static BlockEntry<IronBarsBlock> createBars(String name, boolean specialEdge,
													   Supplier<DataIngredient> ingredient, MapColor color) {
		return Create.registrate().block(name + "_bars", IronBarsBlock::new)
			.initialProperties(() -> Blocks.IRON_BARS)
			.properties(p -> p.sound(SoundType.COPPER)
				.mapColor(color))
			.tag(AllBlockTags.WRENCH_PICKUP.tag)
			.tag(AllBlockTags.FAN_TRANSPARENT.tag)
			.transform(TagGen.pickaxeOnly())
			.blockstate(() -> barsBlockState(name, specialEdge))
			.item()
			.model(() -> (c, p) -> {
				Identifier barsTexture = p.modLoc("block/bars/" + name + "_bars");
				// 26.3: ItemModelGenerators has no generated(...); the old call produced a flat
				// item-inventory model using the given texture as layer 0.
				p.generateFlatItem(c.get(), new Material(barsTexture));
			})
			.recipe((c, p) -> p.stonecutting(ingredient.get(), RecipeCategory.DECORATIONS, c::get, 4))
			.build()
			.register();
	}

}
