package com.simibubi.create.foundation.recipe;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;

import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public class CreateIngredients {
	public static final Ingredient EMPTY = Ingredient.of(new ItemLike[0]);

	/**
	 * During datagen, tags are not bound to the built-in registries and have to be resolved
	 * through the lookups provided by the data generation framework instead.
	 */
	private static final ThreadLocal<HolderGetter<Item>> ITEM_LOOKUP = new ThreadLocal<>();
	private static final ThreadLocal<HolderGetter<Fluid>> FLUID_LOOKUP = new ThreadLocal<>();

	public static boolean isEmpty(Ingredient ingredient) {
		return ingredient.isEmpty();
	}

	/**
	 * 26.3 removed {@code Ingredient.of(TagKey)}; resolve the tag through the active
	 * datagen lookup when available and through the built-in registry otherwise.
	 */
	public static Ingredient of(TagKey<Item> tag) {
		return Ingredient.of(itemsOf(tag));
	}

	public static HolderSet.Named<Item> itemsOf(TagKey<Item> tag) {
		return getItemLookup().getOrThrow(tag);
	}

	public static SizedFluidIngredient fluidOf(TagKey<Fluid> tag, int amount) {
		return new SizedFluidIngredient(FluidIngredient.of(getFluidLookup().getOrThrow(tag)), amount);
	}

	private static HolderGetter<Item> getItemLookup() {
		HolderGetter<Item> lookup = ITEM_LOOKUP.get();
		return lookup != null ? lookup : BuiltInRegistries.ITEM;
	}

	private static HolderGetter<Fluid> getFluidLookup() {
		HolderGetter<Fluid> lookup = FLUID_LOOKUP.get();
		return lookup != null ? lookup : BuiltInRegistries.FLUID;
	}

	/**
	 * Makes the given datagen lookups available to tag based ingredient construction for the
	 * duration of the action.
	 */
	public static void runWithDatagenLookups(HolderGetter<Item> items, HolderGetter<Fluid> fluids, Runnable action) {
		ITEM_LOOKUP.set(items);
		FLUID_LOOKUP.set(fluids);
		try {
			action.run();
		} finally {
			ITEM_LOOKUP.remove();
			FLUID_LOOKUP.remove();
		}
	}
}
