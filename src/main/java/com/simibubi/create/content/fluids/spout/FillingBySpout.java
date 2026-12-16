package com.simibubi.create.content.fluids.spout;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.recipe.CreateRecipeAccess;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public class FillingBySpout {

	public static boolean canItemBeFilled(Level world, ItemStack stack) {
		SingleRecipeInput input = new SingleRecipeInput(stack);

		Optional<RecipeHolder<FillingRecipe>> assemblyRecipe =
			SequencedAssemblyRecipe.getRecipe(world, input, AllRecipeTypes.FILLING.getType(), FillingRecipe.class);
		if (assemblyRecipe.isPresent())
			return true;

		if (AllRecipeTypes.FILLING.find(input, world)
			.isPresent())
			return true;
		return GenericItemFilling.canItemBeFilled(world, stack);
	}

	public static int getRequiredAmountForItem(Level world, ItemStack stack, FluidStack availableFluid) {
		SingleRecipeInput input = new SingleRecipeInput(stack);

		Optional<RecipeHolder<FillingRecipe>> assemblyRecipe = SequencedAssemblyRecipe.getRecipe(world, input,
			AllRecipeTypes.FILLING.getType(), FillingRecipe.class, matchItemAndFluid(world, availableFluid, input));
		if (assemblyRecipe.isPresent()) {
			SizedFluidIngredient requiredFluid = assemblyRecipe.get().value()
				.getRequiredFluid();
			if (requiredFluid.ingredient().test(availableFluid))
				return requiredFluid.amount();
		}

		return matchingRecipes(world, input)
			.map(recipe -> recipe.value().getRequiredFluid())
			.filter(requiredFluid -> requiredFluid.ingredient().test(availableFluid))
			.findFirst()
			.map(SizedFluidIngredient::amount)
			.orElseGet(() -> GenericItemFilling.getRequiredAmountForItem(world, stack, availableFluid));
	}

	public static ItemStack fillItem(Level level, int requiredAmount, ItemStack stack, FluidStack availableFluid) {
		FluidStack toFill = availableFluid.copy();
		toFill.setAmount(requiredAmount);

		SingleRecipeInput input = new SingleRecipeInput(stack);

		RecipeHolder<FillingRecipe> fillingRecipe = SequencedAssemblyRecipe
			.getRecipe(level, input, AllRecipeTypes.FILLING.getType(), FillingRecipe.class,
				matchItemAndFluid(level, availableFluid, input))
			.filter(fr -> fr.value().getRequiredFluid()
					.test(toFill))
			.or(() -> matchingRecipes(level, input)
				.filter(recipe -> recipe.value().getRequiredFluid().test(toFill))
				.findFirst())
			.orElse(null);

		if (fillingRecipe != null) {
			List<ItemStack> results = fillingRecipe.value().rollResults(level.getRandom());
			availableFluid.shrink(requiredAmount);
			stack.shrink(1);
			return results.isEmpty() ? ItemStack.EMPTY : results.get(0);
		}

		return GenericItemFilling.fillItem(level, requiredAmount, stack, availableFluid);
	}

	private static Predicate<RecipeHolder<FillingRecipe>> matchItemAndFluid(Level world, FluidStack availableFluid, SingleRecipeInput input) {
		return r -> r.value().matches(input, world) && r.value().getRequiredFluid()
			.test(availableFluid);
	}

	private static Stream<RecipeHolder<FillingRecipe>> matchingRecipes(Level level, SingleRecipeInput input) {
		return CreateRecipeAccess.of(level).recipeMap().getRecipesFor(AllRecipeTypes.FILLING.getType(), input, level);
	}

}
