package com.simibubi.create.api.data.recipe;


import com.simibubi.create.AllRecipeTypes;

import com.simibubi.create.content.kinetics.mixer.CompactingRecipe;

import net.minecraft.advancements.Advancement;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;

/**
 * The base class for Compacting recipe generation.
 * Addons should extend this and use the {@link ProcessingRecipeGen#create} methods
 * to make recipes.
 * For an example of how you might do this, see Create's implementation: {@link com.simibubi.create.foundation.data.recipe.CreateCompactingRecipeGen}.
 * Needs to be added to a registered recipe provider to do anything, see {@link com.simibubi.create.foundation.data.recipe.CreateRecipeProvider}
 */
public abstract class CompactingRecipeGen extends StandardProcessingRecipeGen<CompactingRecipe> {

	public CompactingRecipeGen(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements, String defaultNamespace) {
		super(recipes, advancements, defaultNamespace);
	}

	@Override
	protected AllRecipeTypes getRecipeType() {
		return AllRecipeTypes.COMPACTING;
	}

}
