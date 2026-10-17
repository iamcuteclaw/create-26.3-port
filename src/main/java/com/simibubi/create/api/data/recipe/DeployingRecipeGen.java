package com.simibubi.create.api.data.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe.Builder;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipeParams;
import com.simibubi.create.foundation.block.CopperBlockSet;
import com.simibubi.create.foundation.block.CopperBlockSet.Variant;

import net.minecraft.advancements.Advancement;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.WeatheringCopperCollection;

/**
 * The base class for Deploying recipe generation.
 * Addons should extend this and use the {@link ProcessingRecipeGen#create} methods
 * or the helper methods contained in this class to make recipes.
 * For an example of how you might do this, see Create's implementation: {@link com.simibubi.create.foundation.data.recipe.CreateDeployingRecipeGen}.
 * Needs to be added to a registered recipe provider to do anything, see {@link com.simibubi.create.foundation.data.recipe.CreateRecipeProvider}
 */
public abstract class DeployingRecipeGen extends ProcessingRecipeGen<ItemApplicationRecipeParams, DeployerApplicationRecipe, ItemApplicationRecipe.Builder<DeployerApplicationRecipe>> {

	public GeneratedRecipe copperChain(CopperBlockSet set) {
		for (Variant<?> variant : set.getVariants()) {
			List<Supplier<ItemLike>> chain = new ArrayList<>(4);
			List<Supplier<ItemLike>> waxedChain = new ArrayList<>(4);

			for (WeatheringCopper.WeatherState state : WeatheringCopper.WeatherState.values()) {
				waxedChain.add(set.get(variant, state, true)::get);
				chain.add(set.get(variant, state, false)::get);
			}

			oxidizationChain(chain, waxedChain);
		}
		return null;
	}

	/**
	 * 26.3 turned the copper block families into {@link WeatheringCopperCollection}s;
	 * this overload unwraps them into the plain oxidation/waxing chains.
	 */
	public GeneratedRecipe oxidizationChain(WeatheringCopperCollection<Block> copper) {
		List<Supplier<ItemLike>> chain = new ArrayList<>(4);
		List<Supplier<ItemLike>> waxedChain = new ArrayList<>(4);
		copper.weathering()
			.forEach(block -> chain.add(() -> block));
		copper.waxed()
			.forEach(block -> waxedChain.add(() -> block));
		return oxidizationChain(chain, waxedChain);
	}

	public GeneratedRecipe addWax(Supplier<ItemLike> waxed, Supplier<ItemLike> nonWaxed) {
		createWithDeferredId(idWithSuffix(nonWaxed, "_from_removing_wax"), b -> b.require(waxed.get())
			.require(ItemTags.AXES)
			.toolNotConsumed()
			.output(nonWaxed.get()));

		return createWithDeferredId(idWithSuffix(waxed, "_from_adding_wax"), b -> b.require(nonWaxed.get())
			.require(Items.HONEYCOMB_BLOCK)
			.toolNotConsumed()
			.output(waxed.get()));
	}

	public GeneratedRecipe oxidizationChain(List<Supplier<ItemLike>> chain, List<Supplier<ItemLike>> waxedChain) {
		for (int i = 0; i < chain.size() - 1; i++) {
			Supplier<ItemLike> to = chain.get(i);
			Supplier<ItemLike> from = chain.get(i + 1);
			createWithDeferredId(idWithSuffix(to, "_from_deoxidising"), b -> b.require(from.get())
				.require(ItemTags.AXES)
				.toolNotConsumed()
				.output(to.get()));
		}

		for (int i = 0; i < chain.size(); i++)
			addWax(waxedChain.get(i), chain.get(i));

		return null;
	}

	public DeployingRecipeGen(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements, String defaultNamespace) {
		super(recipes, advancements, defaultNamespace);
	}

	@Override
	protected AllRecipeTypes getRecipeType() {
		return AllRecipeTypes.DEPLOYING;
	}

	@Override
	protected Builder<DeployerApplicationRecipe> getBuilder(Identifier id) {
		return new Builder<>(DeployerApplicationRecipe::new, id);
	}
}
