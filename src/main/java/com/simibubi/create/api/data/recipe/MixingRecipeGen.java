package com.simibubi.create.api.data.recipe;


import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;

import net.minecraft.advancements.Advancement;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluids;

/**
 * The base class for Mixing recipe generation.
 * Addons should extend this and use the {@link ProcessingRecipeGen#create} methods
 * to make recipes.
 * For an example of how you might do this, see Create's implementation: {@link com.simibubi.create.foundation.data.recipe.CreateMixingRecipeGen}.
 * Needs to be added to a registered recipe provider to do anything, see {@link com.simibubi.create.foundation.data.recipe.CreateRecipeProvider}
 */
public abstract class MixingRecipeGen extends StandardProcessingRecipeGen<MixingRecipe> {

	protected GeneratedRecipe moddedMud(DatagenMod mod, String name) {
		String mud = name + "_mud";
		return create(mod.recipeId(mud), b -> b.require(Fluids.WATER, 250)
			.require(mod, name + "_dirt")
			.output(mod, mud)
			.whenModLoaded(mod.getId()));
	}

	public MixingRecipeGen(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements, String defaultNamespace) {
		super(recipes, advancements, defaultNamespace);
	}

	@Override
	protected AllRecipeTypes getRecipeType() {
		return AllRecipeTypes.MIXING;
	}

}
