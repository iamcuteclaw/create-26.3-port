package com.simibubi.create.foundation.data;

import org.jetbrains.annotations.ApiStatus.Internal;

import com.simibubi.create.api.data.recipe.DatagenMod;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Builds datagen ingredients referencing items that are not present during datagen, such as
 * items from compat mods that are not loaded. These ingredients serialize as a plain item id
 * and are only ever resolved once the owning mod is loaded.
 */
@Internal
public class SimpleDatagenIngredient {
	public static Ingredient of(DatagenMod mod, String id) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, mod.asResource(id));
		return Ingredient.of(HolderSet.direct(Holder.Reference.createStandAlone(null, key)));
	}
}
