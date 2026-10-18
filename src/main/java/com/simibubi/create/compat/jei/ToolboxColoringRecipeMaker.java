package com.simibubi.create.compat.jei;

import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import com.simibubi.create.foundation.recipe.CreateIngredients;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllTags;
import com.simibubi.create.Create;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;

import net.neoforged.neoforge.common.crafting.CompoundIngredient;

import java.util.Arrays;
import java.util.stream.Stream;

public final class ToolboxColoringRecipeMaker {

	// From JEI's ShulkerBoxColoringRecipeMaker
	public static Stream<RecipeHolder<CraftingRecipe>> createRecipes() {
		String group = "create.toolbox.color";
		ItemStack baseShulkerStack = AllBlocks.TOOLBOXES.get(DyeColor.BROWN)
			.asStack();
		Ingredient baseShulkerIngredient = Ingredient.of(baseShulkerStack.getItem());

		return Arrays.stream(DyeColor.values())
			.filter(dc -> dc != DyeColor.BROWN)
			.map(color -> {
				ItemStack dyeStack = dyeStackFor(color);
				TagKey<Item> colorTag = color.getTag();
				Ingredient colorIngredient = CompoundIngredient.of(Ingredient.of(dyeStack.getItem()),
					Ingredient.of(AllTags.namedItems(colorTag)));
				NonNullList<Ingredient> inputs =
					NonNullList.of(CreateIngredients.EMPTY, baseShulkerIngredient, colorIngredient);
				Block coloredShulkerBox = AllBlocks.TOOLBOXES.get(color)
					.get();
				ItemStack output = new ItemStack(coloredShulkerBox);
				ShapelessRecipe recipe = new ShapelessRecipe(new Recipe.CommonInfo(true),
			new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, group),
			ItemStackTemplate.fromStack(output), inputs);
				return new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, Create.asResource(group + "/" + color)), recipe);
			});
	}

	private ToolboxColoringRecipeMaker() {}


	/// 26.3 的染料颜色改为数据组件（DataComponents.DYE），不再有 DyeItem.byColor。
	private static ItemStack dyeStackFor(DyeColor color) {
		for (Item item : BuiltInRegistries.ITEM) {
			if (item.components()
				.get(DataComponents.DYE) == color)
				return new ItemStack(item);
		}
		return ItemStack.EMPTY;
	}
}
