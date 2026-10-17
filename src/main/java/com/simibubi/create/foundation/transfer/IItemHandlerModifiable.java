package com.simibubi.create.foundation.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * An {@link IItemHandler} whose slots can be written to directly.
 */
public interface IItemHandlerModifiable extends IItemHandler {
	/**
	 * Replaces the contents of the given slot.
	 *
	 * <p>Unlike {@link #insertItem(int, ItemStack, boolean)} this is not a transfer: the previous contents
	 * are discarded, and no validity checks are performed.
	 */
	void setStackInSlot(int slot, ItemStack stack);
}
