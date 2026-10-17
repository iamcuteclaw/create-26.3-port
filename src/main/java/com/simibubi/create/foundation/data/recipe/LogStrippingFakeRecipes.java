package com.simibubi.create.foundation.data.recipe;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe;
import com.simibubi.create.infrastructure.config.AllConfigs;

import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;

/**
 * Just in case players don't know about that vanilla feature
 */
public class LogStrippingFakeRecipes {

	public static List<RecipeHolder<ManualApplicationRecipe>> createRecipes() {
		List<RecipeHolder<ManualApplicationRecipe>> recipes = new ArrayList<>();
		if (!AllConfigs.server().recipes.displayLogStrippingRecipes.get())
			return recipes;

		// 26.3: Ingredient is backed by a HolderSet<Item> and can no longer carry per-stack components
		// (the "any axe" custom name + stripped attribute modifiers the old recipe used). These fake
		// recipes only exist for the recipe book, so requiring the vanilla axes tag is equivalent there.
		Ingredient axe = Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(ItemTags.AXES));
		BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.LOGS)
				.forEach(stack -> process(stack.value(), recipes, axe));
		return recipes;
	}

	private static void process(Item item, List<RecipeHolder<ManualApplicationRecipe>> list, Ingredient axe) {
		if (!(item instanceof BlockItem blockItem))
			return;
		Block block = blockItem.getBlock();
		Block stripped = strippedBlockOf(block);
		if (stripped == null)
			return;
		Item resultItem = stripped.asItem();
		if (resultItem == null)
			return;
		list.add(create(item, resultItem, axe));
	}

	/**
	 * 26.3 removed {@code AxeItem#getAxeStrippingState}: axe stripping is now data-driven through the
	 * {@code minecraft:axe} {@link net.minecraft.core.component.BlockTransformer}, whose rules are
	 * {@link net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate}s that can only be evaluated
	 * against a live {@link net.minecraft.world.level.LevelAccessor}.
	 * <p>
	 * These fake recipes are generated purely for the recipe book and never run against a world, so resolve
	 * the mapping by the vanilla naming convention ({@code x_log} / {@code x_wood} →
	 * {@code stripped_x_log} / {@code stripped_x_wood}) instead. Modded logs that do not follow the
	 * convention simply produce no fake recipe.
	 */
	private static Block strippedBlockOf(Block block) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(block);
		if (id == null)
			return null;
		return BuiltInRegistries.BLOCK.getValue(
			Identifier.fromNamespaceAndPath(id.getNamespace(), "stripped_" + id.getPath()));
	}

	private static RecipeHolder<ManualApplicationRecipe> create(Item fromItem, Item toItem, Ingredient axe) {
		Identifier rn = RegisteredObjectsHelper.getKeyOrThrow(toItem);
		Identifier id = Identifier.fromNamespaceAndPath(rn.getNamespace(), rn.getPath() + "_via_vanilla_stripping");
		ManualApplicationRecipe recipe = new ItemApplicationRecipe.Builder<>(ManualApplicationRecipe::new, id)
				.require(fromItem)
				.require(axe)
				.output(toItem)
				.build();

		return new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id), recipe);
	}

}