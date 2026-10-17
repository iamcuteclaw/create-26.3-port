package com.simibubi.create.foundation.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * Presents a container as both a slot-oriented item handler and a {@link RecipeInput}, which is what Create's
 * processing recipes are matched against.
 */
public class RecipeWrapper extends InvWrapper implements RecipeInput {
	public RecipeWrapper(Container inventory) {
		super(inventory);
	}

	@Override
	public ItemStack getItem(int index) {
		return getStackInSlot(index);
	}

	@Override
	public int size() {
		return getSlots();
	}

	@Override
	public boolean isEmpty() {
		for (int slot = 0; slot < getSlots(); slot++)
			if (!getStackInSlot(slot).isEmpty())
				return false;
		return true;
	}
}
