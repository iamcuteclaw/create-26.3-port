package com.simibubi.create.foundation.recipe;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

public class CreateIngredients {
	public static final Ingredient EMPTY = Ingredient.of(new ItemLike[0]);

	public static boolean isEmpty(Ingredient ingredient) {
		return ingredient.isEmpty();
	}
}
