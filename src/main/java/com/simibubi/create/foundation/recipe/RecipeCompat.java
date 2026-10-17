package com.simibubi.create.foundation.recipe;

import java.util.List;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * 26.3 里 vanilla {@link Recipe} 只保留 {@code matches / assemble / getSerializer / getType / placementInfo / display}，
 * 历史常用的 {@code getIngredients() / getResultItem()} 与 {@code Ingredient#getItems()} 都被删除。
 *
 * Create 自己的 {@link ProcessingRecipe} 仍保留了这些方法，这里统一做一层兼容分发，
 * 让调用点不需要区分「Create 配方」还是「原版配方」。
 */
public class RecipeCompat {

	/** {@code Ingredient#getItems()} 的等价实现（26.3 起 {@code items()} 返回 Holder 流）。 */
	public static ItemStack[] stacks(Ingredient ingredient) {
		return ingredient.items()
			.map(holder -> new ItemStack(holder))
			.toArray(ItemStack[]::new);
	}

	/**
	 * Create 配方走自己的 {@code getIngredients()}，原版配方退化为
	 * {@code placementInfo().ingredients()}（等价度最高的一组配料）。
	 */
	public static List<Ingredient> ingredients(Recipe<?> recipe) {
		if (recipe instanceof ProcessingRecipe<?, ?> processingRecipe)
			return processingRecipe.getIngredients();
		return recipe.placementInfo()
			.ingredients();
	}

	/**
	 * Create 配方走自己的 {@code getResultItem()}；原版配方在没有输入的前提下拿不到产物，
	 * 这里返回空栈作为兜底（JEI / 图鉴排序等场景退化为「无产物」而不是崩溃）。
	 */
	public static ItemStack result(Recipe<?> recipe) {
		if (recipe instanceof ProcessingRecipe<?, ?> processingRecipe)
			return processingRecipe.getResultItem();
		return ItemStack.EMPTY;
	}

	/**
	 * 26.3 起 {@code getRemainingItems} 只保留在 {@link CraftingRecipe} 上；对 Create 配方
	 * 退化为「无剩余物」，与旧版 {@code Recipe#getRemainingItems} 的默认实现一致。
	 */
	public static NonNullList<ItemStack> remainingItems(Recipe<?> recipe, CraftingInput input) {
		if (recipe instanceof CraftingRecipe craftingRecipe)
			return craftingRecipe.getRemainingItems(input);
		return NonNullList.withSize(input.size(), ItemStack.EMPTY);
	}
}
