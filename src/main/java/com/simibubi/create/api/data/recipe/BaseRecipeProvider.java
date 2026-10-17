package com.simibubi.create.api.data.recipe;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.recipe.CreateIngredients;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluid;

/**
 * A class containing some basic setup for other recipe generators to use.
 * Addons should extend this if they add a custom recipe type that is not
 * a processing recipe type and want to use Create's helpers.
 * For processing recipes extend {@link StandardProcessingRecipeGen}.
 * <p>
 * 26.3 起配方改为数据包注册表，数据生成通过
 * {@link BootstrapContext} 完成，而不是旧的 {@code RecipeOutput + PackOutput}。
 */
public abstract class BaseRecipeProvider extends RecipeProvider {
	protected final String modid;
	protected final List<GeneratedRecipe> all = new ArrayList<>();
	private final HolderGetter<Fluid> fluids;

	public BaseRecipeProvider(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements,
							  String defaultNamespace) {
		super(recipes, advancements);
		this.modid = defaultNamespace;
		this.fluids = recipes.lookup(Registries.FLUID);
	}

	/**
	 * 26.3 requires an explicit {@code HolderGetter<Item>} when building shaped/shapeless recipes;
	 * the base {@link RecipeProvider} exposes it as {@code items}.
	 */
	protected HolderGetter<Item> itemLookup() {
		return items;
	}

	/**
	 * 26.3 removed {@code Ingredient.of(TagKey)}; resolve the tag through the datagen item lookup instead.
	 */
	protected Ingredient tag(TagKey<Item> tag) {
		return Ingredient.of(items.getOrThrow(tag));
	}

	protected Identifier asResource(String path) {
		return Identifier.fromNamespaceAndPath(modid, path);
	}

	protected GeneratedRecipe register(GeneratedRecipe recipe) {
		all.add(recipe);
		return recipe;
	}

	/**
	 * Gets a display name for this recipe generator, only used for logging.
	 */
	public String getName() {
		return modid + "'s recipes";
	}

	@Override
	protected void buildRecipes() {
		CreateIngredients.runWithDatagenLookups(items, fluids, () -> all.forEach(c -> c.register(output)));
		Create.LOGGER.info("{} registered {} recipe{}", getName(), all.size(), all.size() == 1 ? "" : "s");
	}

	@FunctionalInterface
	public interface GeneratedRecipe {
		void register(RecipeOutput recipeOutput);
	}
}
