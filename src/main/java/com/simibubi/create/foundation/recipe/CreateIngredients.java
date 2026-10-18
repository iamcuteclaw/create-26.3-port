package com.simibubi.create.foundation.recipe;

import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;

import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public class CreateIngredients {
	/**
	 * mc26.3: {@code Ingredient} can no longer be empty - its constructor throws on an empty
	 * HolderSet and {@code Ingredient.of(...)} refuses placeholder values, so 1.21's
	 * {@code Ingredient.EMPTY} has no direct replacement. Create still needs a "matches nothing"
	 * value for NonNullList fill slots and for optional recipe inputs, which is expressed here as
	 * a custom ingredient whose {@code test} always fails and whose {@code items()} is empty.
	 *
	 * <p>{@code getType()} is only touched during serialisation, which never happens for this
	 * sentinel, but it still needs a registered type to stay honest.
	 */
	private static final ICustomIngredient EMPTY_INGREDIENT = new ICustomIngredient() {
		@Override
		public boolean test(ItemStack stack) {
			return false;
		}

		@Override
		public Stream<Holder<Item>> items() {
			return Stream.empty();
		}

		@Override
		public boolean isSimple() {
			return false;
		}

		@Override
		public IngredientType<?> getType() {
			return NeoForgeMod.COMPOUND_INGREDIENT_TYPE.get();
		}
	};

	public static final Ingredient EMPTY = new Ingredient(EMPTY_INGREDIENT);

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

	/**
	 * mc26.3: {@code Ingredient}'s constructor now rejects an empty/unresolved holder set, and
	 * {@code HolderGetter#getOrThrow} throws "Missing tag" when the tags have not been bound yet -
	 * which is exactly the situation during mod construction (e.g. TrackMaterial's static fields).
	 * An unnamed {@link HolderSet.Named} is not "immediately resolvable", so the constructor skips
	 * validation and the set resolves normally once the tag data is loaded.
	 */
	public static HolderSet.Named<Item> itemsOf(TagKey<Item> tag) {
		return getItemLookup().get(tag)
			.orElseGet(() -> HolderSet.emptyNamed(BuiltInRegistries.ITEM, tag));
	}

	public static SizedFluidIngredient fluidOf(TagKey<Fluid> tag, int amount) {
		HolderSet.Named<Fluid> set = getFluidLookup().get(tag)
			.orElseGet(() -> HolderSet.emptyNamed(BuiltInRegistries.FLUID, tag));
		return new SizedFluidIngredient(FluidIngredient.of(set), amount);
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
	 * True while {@link #runWithDatagenLookups} is active, i.e. while recipes are being generated.
	 * Used to skip work that can only be done once the registries are live (building ItemStacks or
	 * FluidStacks requires bound data components, which datagen does not have).
	 */
	public static boolean isDatagen() {
		return ITEM_LOOKUP.get() != null;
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
