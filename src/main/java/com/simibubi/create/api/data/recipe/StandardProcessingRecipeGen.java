package com.simibubi.create.api.data.recipe;

import com.simibubi.create.AllRecipeTypes;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;

import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe.Builder;

import net.minecraft.advancements.Advancement;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Recipe;

/**
 * A base class for {@link StandardProcessingRecipe}, containing helper methods
 * for datagenning processing recipes.
 * <p>
 * Addons should extend this for custom processing recipe that extends {@link StandardProcessingRecipe},
 * and return the recipe type in {@link #getRecipeType()}.
 */
public abstract class StandardProcessingRecipeGen<R extends StandardProcessingRecipe<?>> extends ProcessingRecipeGen<ProcessingRecipeParams, R, StandardProcessingRecipe.Builder<R>> {
	public StandardProcessingRecipeGen(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements,
									   String defaultNamespace) {
		super(recipes, advancements, defaultNamespace);
	}

	/**
	 * 26.3 起 {@code RecipeSerializer} 只是 codec 记录，取不到 Create 的工厂，
	 * 因此直接从配方类型上取回创建工厂。
	 */
	@SuppressWarnings("unchecked")
	protected StandardProcessingRecipe.Factory<R> getFactory() {
		if (getRecipeType() instanceof AllRecipeTypes type && type.processingFactory instanceof StandardProcessingRecipe.Factory<?> factory)
			return (StandardProcessingRecipe.Factory<R>) factory;
		throw new IllegalStateException("Not a processing recipe type: " + getRecipeType().getId());
	}

	@Override
	protected Builder<R> getBuilder(Identifier id) {
		return new StandardProcessingRecipe.Builder<>(getFactory(), id);
	}
}
