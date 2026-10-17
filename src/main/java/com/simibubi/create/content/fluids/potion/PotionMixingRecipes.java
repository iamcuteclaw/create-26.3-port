package com.simibubi.create.content.fluids.potion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.simibubi.create.Create;
import com.simibubi.create.content.fluids.potion.PotionFluid.BottleType;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe.Builder;
import com.simibubi.create.foundation.recipe.CreateRecipeAccess;
import com.simibubi.create.foundation.recipe.RecipeCompat;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.predicates.PotionsPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PotionIngredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public class PotionMixingRecipes {

	public static final List<Item> SUPPORTED_CONTAINERS = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);

	private static List<RecipeHolder<MixingRecipe>> RECIPES;
	private static Map<Item, List<MixingRecipe>> SORTED;

	private static boolean alreadyGenerated = false;
	private static boolean alreadySorted = false;

	public static List<RecipeHolder<MixingRecipe>> createRecipes(Level level) {
		if (!alreadyGenerated) {
			RECIPES = createRecipesImpl(level);
			alreadyGenerated = true;
		}

		return RECIPES;
	}

	public static Map<Item, List<MixingRecipe>> sortRecipesByItem(Level level) {
		if (!alreadySorted) {
			SORTED = sortRecipesByItem(createRecipes(level));
			alreadySorted = true;
		}

		return SORTED;
	}

	/**
	 * 26.3 移除了硬编码的 {@code PotionBrewing}，酿造配方改为数据包驱动的
	 * {@link BrewingRecipe}（{@link RecipeType#BREWING}）。这里遍历所有已加载的酿造配方，
	 * 将其转换为搅拌器使用的 {@link MixingRecipe}。
	 */
	private static List<RecipeHolder<MixingRecipe>> createRecipesImpl(Level level) {
		List<RecipeHolder<MixingRecipe>> mixingRecipes = new ArrayList<>();
		List<RecipeHolder<BrewingRecipe>> brewingRecipes = CreateRecipeAccess.allRecipesFor(level, RecipeType.BREWING);
		Registry<Potion> potionRegistry = level.registryAccess()
			.lookupOrThrow(Registries.POTION);
		List<Holder.Reference<Potion>> allPotions = potionRegistry.listElements()
			.toList();

		int recipeIndex = 0;

		for (RecipeHolder<BrewingRecipe> holder : brewingRecipes) {
			BrewingRecipe recipe = holder.value();
			PotionIngredient input = recipe.getInput();
			PotionIngredient reagent = recipe.getReagent();

			ItemStack outputStack = recipe.getOutput()
				.create();
			if (!SUPPORTED_CONTAINERS.contains(outputStack.getItem()))
				continue;

			FluidStack toFluid = PotionFluidHandler.getFluidFromPotionItem(outputStack);
			toFluid.setAmount(1000);

			for (Item container : SUPPORTED_CONTAINERS) {
				if (!input.ingredient()
					.test(new ItemStack(container)))
					continue;

				BottleType bottleType = PotionFluidHandler.bottleTypeFromItem(container);

				for (Holder<Potion> potion : candidatePotions(input.potions(), allPotions)) {
					ItemStack inputStack = PotionContents.createItemStack(container, potion);
					if (!input.test(inputStack))
						continue;

					FluidStack fromFluid = PotionFluidHandler.getFluidFromPotion(new PotionContents(potion), bottleType, 1000);
					mixingRecipes.add(createRecipe("potion_mixing_" + recipeIndex++, reagent.ingredient(), fromFluid, toFluid));
				}
			}
		}

		return mixingRecipes;
	}

	private static List<Holder<Potion>> candidatePotions(Optional<PotionsPredicate> predicate, List<Holder.Reference<Potion>> allPotions) {
		if (predicate.isPresent() && predicate.get()
			.potions()
			.isPresent())
			return new ArrayList<>(predicate.get()
				.potions()
				.get()
				.stream()
				.toList());
		return new ArrayList<>(allPotions);
	}

	private static RecipeHolder<MixingRecipe> createRecipe(String id, Ingredient ingredient, FluidStack fromFluid, FluidStack toFluid) {
		Identifier recipeId = Create.asResource(id);
		MixingRecipe recipe = new Builder<>(MixingRecipe::new, recipeId)
				.require(ingredient)
			.require(new SizedFluidIngredient(DataComponentFluidIngredient.of(false, fromFluid), fromFluid.getAmount()))
				.output(toFluid)
				.requiresHeat(HeatCondition.HEATED)
				.build();

		return new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, recipeId), recipe);
	}

	private static Map<Item, List<MixingRecipe>> sortRecipesByItem(List<RecipeHolder<MixingRecipe>> all) {
		Map<Item, List<MixingRecipe>> byItem = new HashMap<>();
		Set<Item> processedItems = new HashSet<>();
		for (RecipeHolder<MixingRecipe> recipe : all) {
			for (Ingredient ingredient : RecipeCompat.ingredients(recipe.value())) {
				for (ItemStack itemStack : RecipeCompat.stacks(ingredient)) {
					Item item = itemStack.getItem();
					if (processedItems.add(item)) {
						byItem.computeIfAbsent(item, i -> new ArrayList<>())
							.add(recipe.value());
					}
				}
			}
			processedItems.clear();
		}
		return byItem;
	}

}
