package com.simibubi.create.content.processing.recipe;

import com.simibubi.create.foundation.recipe.CreateIngredients;
import java.util.ArrayList;
import java.util.List;

import com.google.common.base.Joiner;
import com.simibubi.create.Create;
import com.simibubi.create.api.data.recipe.DatagenMod;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe.Factory;
import com.simibubi.create.foundation.data.SimpleDatagenIngredient;
import com.simibubi.create.foundation.fluid.FluidHelper;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.ModLoadedCondition;
import net.neoforged.neoforge.common.conditions.NotCondition;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public abstract class ProcessingRecipeBuilder<P extends ProcessingRecipeParams, R extends ProcessingRecipe<?, P>, S extends ProcessingRecipeBuilder<P, R, S>> {
	protected Identifier recipeId;
	protected Factory<P, R> factory;
	protected P params;
	protected List<ICondition> recipeConditions;

	public ProcessingRecipeBuilder(Factory<P, R> factory, Identifier recipeId) {
		this.recipeId = recipeId;
		this.factory = factory;
		this.params = createParams();
		this.recipeConditions = new ArrayList<>();
	}

	protected abstract P createParams();

	public abstract S self();

	public S withItemIngredients(Ingredient... ingredients) {
		return withItemIngredients(NonNullList.of(CreateIngredients.EMPTY, ingredients));
	}

	public S withItemIngredients(NonNullList<Ingredient> ingredients) {
		params.ingredients = ingredients;
		return self();
	}

	public S withSingleItemOutput(ItemStack output) {
		return withItemOutputs(new ProcessingOutput(output, 1));
	}

	public S withItemOutputs(ProcessingOutput... outputs) {
		return withItemOutputs(NonNullList.of(ProcessingOutput.EMPTY, outputs));
	}

	public S withItemOutputs(NonNullList<ProcessingOutput> outputs) {
		params.results = outputs;
		return self();
	}

	public S withFluidIngredients(SizedFluidIngredient... ingredients) {
		return withFluidIngredients(NonNullList.of(SizedFluidIngredient.of(Fluids.WATER, 1000), ingredients));
	}

	public S withFluidIngredients(NonNullList<SizedFluidIngredient> ingredients) {
		params.fluidIngredients = ingredients;
		return self();
	}

	public S withFluidOutputs(FluidStack... outputs) {
		return withFluidOutputs(NonNullList.of(FluidStack.EMPTY, outputs));
	}

	public S withFluidOutputs(NonNullList<FluidStack> outputs) {
		params.fluidResults = outputs;
		return self();
	}

	public S duration(int ticks) {
		params.processingDuration = ticks;
		return self();
	}

	public S averageProcessingDuration() {
		return duration(100);
	}

	public S requiresHeat(HeatCondition condition) {
		params.requiredHeat = condition;
		return self();
	}

	public R build() {
		return factory.create(params);
	}

	public void build(RecipeOutput consumer) {
		R recipe = build();
		IRecipeTypeInfo recipeType = recipe.getTypeInfo();
		Identifier typeId = recipeType.getId();
		Identifier id = recipeId.withPrefix(typeId.getPath() + "/");
		var errors = recipe.validate();
		if (!errors.isEmpty()) {
			errors.add(recipe.getClass().getSimpleName() + "with id " + id + " failed validation:");
			Create.LOGGER.warn(Joiner.on('\n').join(errors));
		}
		consumer.accept(ResourceKey.create(Registries.RECIPE, id), recipe, null, recipeConditions.toArray(new ICondition[0]));
	}

	// Datagen shortcuts

	public S require(TagKey<Item> tag) {
		return require(CreateIngredients.of(tag));
	}

	public S require(ItemLike item) {
		return require(Ingredient.of(item));
	}

	public S require(Ingredient ingredient) {
		params.ingredients.add(ingredient);
		return self();
	}

	// TODO
	public S require(ICustomIngredient ingredient) {
		params.ingredients.add(ingredient.toVanilla());
		return self();
	}

	public S require(DatagenMod mod, String id) {
		params.ingredients.add(SimpleDatagenIngredient.of(mod, id));
		return self();
	}

	public S require(FlowingFluid fluid, int amount) {
		return require(SizedFluidIngredient.of(fluid.getSource(), amount));
	}

	public S require(TagKey<Fluid> fluidTag, int amount) {
		return require(CreateIngredients.fluidOf(fluidTag, amount));
	}

	public S require(SizedFluidIngredient ingredient) {
		params.fluidIngredients.add(ingredient);
		return self();
	}

	public S output(ItemLike item) {
		return output(item, 1);
	}

	public S output(float chance, ItemLike item) {
		return output(chance, item, 1);
	}

	public S output(ItemLike item, int amount) {
		return output(1, item, amount);
	}

	public S output(float chance, ItemLike item, int amount) {
		// mc26.3: describe the output directly. Building an ItemStack here fails during data
		// generation because a freshly registered item's components are not bound yet.
		return output(new ProcessingOutput(item.asItem(), amount, DataComponentPatch.EMPTY, chance));
	}

	public S output(ItemStack output) {
		return output(1, output);
	}

	public S output(float chance, ItemStack output) {
		return output(new ProcessingOutput(output, chance));
	}

	public S output(float chance, DatagenMod mod, String id, int amount) {
		return output(new ProcessingOutput(mod.asResource(id), amount, chance));
	}

	public S output(Identifier id) {
		return output(1, id, 1);
	}

	public S output(DatagenMod mod, String id) {
		return output(1, mod.asResource(id), 1);
	}

	public S output(float chance, Identifier registryName, int amount) {
		return output(new ProcessingOutput(registryName, amount, chance));
	}

	public S output(ProcessingOutput output) {
		params.results.add(output);
		return self();
	}

	public S output(Fluid fluid, int amount) {
		fluid = FluidHelper.convertToStill(fluid);
		if (CreateIngredients.isDatagen()) {
			// !!! DATA LOSS - READ BEFORE SHIPPING !!!
			// 26.3's FluidStack has no way to be constructed without bound data components:
			//   FluidStack(Fluid, int) -> (Fluid, int, EMPTY patch) -> (Holder<Fluid>, int, patch)
			//   -> PatchedDataComponentMap.fromPatch(fluid.components(), patch)  <-- NPE during datagen
			// The only exception is the Void sentinel used for FluidStack.EMPTY, which is useless
			// here because a real fluid result is wanted.
			//
			// The item side solves this with ProcessingOutput.datagenOutput (an Identifier that
			// replaces the Item until the JSON is written); the fluid side has no equivalent yet.
			// As a stop-gap the fluid result is simply omitted from the generated JSON.
			//
			// TODO(mc26.3): give fluid results a datagen representation symmetric to
			// ProcessingOutput.datagenOutput, then delete this early return. Until then, generated
			// recipes are missing their fluid outputs - do not mistake this for a working recipe.
			return self();
		}
		return output(new FluidStack(fluid, amount));
	}

	public S output(FluidStack fluidStack) {
		params.fluidResults.add(fluidStack);
		return self();
	}

	//

	public S whenModLoaded(String modid) {
		return withCondition(new ModLoadedCondition(modid));
	}

	public S whenModMissing(String modid) {
		return withCondition(new NotCondition(new ModLoadedCondition(modid)));
	}

	public S withCondition(ICondition condition) {
		recipeConditions.add(condition);
		return self();
	}

}
