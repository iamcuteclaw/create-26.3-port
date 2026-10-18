package com.simibubi.create.foundation.data.recipe;


import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.api.data.recipe.ItemApplicationRecipeGen;

import net.minecraft.advancements.Advancement;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;

import net.neoforged.neoforge.common.Tags;

/**
 * Create's own Data Generation for Item Application recipes
 * @see ItemApplicationRecipeGen
 */
@SuppressWarnings("unused")
public final class CreateItemApplicationRecipeGen extends ItemApplicationRecipeGen {

	GeneratedRecipe

	BOUND_CARDBOARD_BLOCK = create("bound_cardboard_inworld",
		b -> b.require(AllBlocks.CARDBOARD_BLOCK.asItem())
			.require(Tags.Items.STRINGS)
		// mc26.3: output(ItemLike) builds the ProcessingOutput directly; asStack() would need
		// bound data components, which datagen does not have
		.output(AllBlocks.BOUND_CARDBOARD_BLOCK.asItem())),

	ANDESITE = woodCasing("andesite", CreateRecipeProvider.I::andesiteAlloy, CreateRecipeProvider.I::andesiteCasing),
	COPPER = woodCasingTag("copper", CreateRecipeProvider.I::copper, CreateRecipeProvider.I::copperCasing),
	BRASS = woodCasingTag("brass", CreateRecipeProvider.I::brass, CreateRecipeProvider.I::brassCasing),
	RAILWAY = create("railway_casing", b -> b.require(CreateRecipeProvider.I.brassCasing())
		.require(CreateRecipeProvider.I.sturdySheet())
		.output(CreateRecipeProvider.I.railwayCasing()));


	public CreateItemApplicationRecipeGen(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
		super(recipes, advancements, Create.ID);
	}
}
